import { Organization } from "../models/organization.model.js";
import { ApiError } from "../utils/ApiError.js";

const ROLE_RANK = {
  VIEWER: 1,
  EDITOR: 2,
  ADMIN: 3,
  OWNER: 4
};

export async function getUserOrgRole(orgId, userId, userEmail) {
  if (!orgId || !userId) return null;
  const org = await Organization.findById(orgId);
  if (!org) return null;

  if (String(org.ownerId) === String(userId)) {
    return { org, role: "OWNER" };
  }

  const normalizedEmail = userEmail?.toLowerCase();
  const member = org.members.find(
    (m) =>
      (m.userId && String(m.userId) === String(userId)) ||
      (normalizedEmail && m.email === normalizedEmail)
  );

  if (!member) return null;
  return { org, role: member.role };
}

export function hasMinimumRole(actualRole, requiredRoles) {
  if (!actualRole) return false;
  if (Array.isArray(requiredRoles)) {
    return requiredRoles.includes(actualRole);
  }
  return (ROLE_RANK[actualRole] || 0) >= (ROLE_RANK[requiredRoles] || 0);
}

export async function canAccessFile(file, user, requiredPermission = "VIEW") {
  if (!file || !user) return false;
  const userId = String(user._id);
  const userEmail = user.email?.toLowerCase();

  if (String(file.ownerId) === userId) return true;

  if (file.organizationId) {
    const orgAccess = await getUserOrgRole(file.organizationId, userId, userEmail);
    if (orgAccess) {
      if (requiredPermission === "VIEW") return true;
      if (requiredPermission === "EDIT" && hasMinimumRole(orgAccess.role, ["OWNER", "ADMIN", "EDITOR"])) {
        return true;
      }
      if (requiredPermission === "ADMIN" && hasMinimumRole(orgAccess.role, ["OWNER", "ADMIN"])) {
        return true;
      }
    }
  }

  const share = (file.sharedWith || []).find(
    (entry) =>
      (entry.userId && String(entry.userId) === userId) ||
      (userEmail && entry.email === userEmail)
  );
  if (!share) return false;

  const permRank = { VIEW: 1, EDIT: 2, ADMIN: 3 };
  return (permRank[share.permission] || 0) >= (permRank[requiredPermission] || 1);
}

export const requireOrgRole = (allowedRoles = ["OWNER", "ADMIN"]) => {
  return async (req, res, next) => {
    try {
      const orgId = req.params.orgId || req.body?.organizationId || req.query?.organizationId;
      if (!orgId) {
        return next(ApiError.badRequest("Organization ID is required"));
      }
      const access = await getUserOrgRole(orgId, req.user?._id, req.user?.email);
      if (!access || !hasMinimumRole(access.role, allowedRoles)) {
        return next(ApiError.forbidden("Insufficient organization permissions"));
      }
      req.organization = access.org;
      req.orgRole = access.role;
      next();
    } catch (error) {
      next(error);
    }
  };
};
