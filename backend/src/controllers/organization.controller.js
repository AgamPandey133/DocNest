import { Organization } from "../models/organization.model.js";
import { User } from "../models/user.model.js";
import { ApiError } from "../utils/ApiError.js";
import { ApiResponse } from "../utils/ApiResponse.js";
import { asyncHandler } from "../utils/asyncHandler.js";
import { getUserOrgRole, hasMinimumRole } from "../middlewares/rbac.middleware.js";

export const listOrganizations = asyncHandler(async (req, res) => {
  const userId = req.user._id;
  const userEmail = req.user.email?.toLowerCase();

  const orgs = await Organization.find({
    $or: [
      { ownerId: userId },
      { "members.userId": userId },
      ...(userEmail ? [{ "members.email": userEmail }] : [])
    ]
  }).sort({ updatedAt: -1 });

  const enriched = orgs.map((org) => {
    let myRole = "VIEWER";
    if (String(org.ownerId) === String(userId)) {
      myRole = "OWNER";
    } else {
      const m = org.members.find(
        (item) => (item.userId && String(item.userId) === String(userId)) || item.email === userEmail
      );
      if (m) myRole = m.role;
    }
    return { ...org.toObject(), myRole };
  });

  return ApiResponse.success({ organizations: enriched }, "Organizations fetched successfully", 200)
    .withRequest(req)
    .send(res);
});

export const createOrganization = asyncHandler(async (req, res) => {
  const { name, description = "" } = req.body || {};
  if (!name || !String(name).trim()) {
    throw ApiError.badRequest("Organization name is required");
  }

  const org = await Organization.create({
    name: String(name).trim(),
    description: String(description).trim(),
    ownerId: req.user._id,
    members: [
      {
        userId: req.user._id,
        email: req.user.email.toLowerCase(),
        fullName: req.user.fullName || "",
        role: "OWNER"
      }
    ]
  });

  return ApiResponse.success({ organization: { ...org.toObject(), myRole: "OWNER" } }, "Organization created", 201)
    .withRequest(req)
    .send(res);
});

export const addOrUpdateMember = asyncHandler(async (req, res) => {
  const { orgId } = req.params;
  const { email, role = "VIEWER" } = req.body || {};
  if (!email) throw ApiError.badRequest("Member email is required");
  if (!["ADMIN", "EDITOR", "VIEWER"].includes(role)) {
    throw ApiError.badRequest("Role must be ADMIN, EDITOR, or VIEWER");
  }

  const access = await getUserOrgRole(orgId, req.user._id, req.user.email);
  if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN"])) {
    throw ApiError.forbidden("Only OWNER or ADMIN can manage members");
  }

  const normalizedEmail = String(email).trim().toLowerCase();
  const targetUser = await User.findOne({ email: normalizedEmail }).select("_id fullName email");
  const org = access.org;

  const existing = org.members.find((m) => m.email === normalizedEmail);
  if (existing) {
    if (existing.role === "OWNER") {
      throw ApiError.badRequest("Cannot change the OWNER's role");
    }
    existing.role = role;
    if (targetUser) {
      existing.userId = targetUser._id;
      existing.fullName = targetUser.fullName;
    }
  } else {
    org.members.push({
      userId: targetUser?._id || null,
      email: normalizedEmail,
      fullName: targetUser?.fullName || normalizedEmail.split("@")[0],
      role
    });
  }

  await org.save();
  return ApiResponse.success({ organization: org }, "Organization member updated", 200).withRequest(req).send(res);
});

export const removeMember = asyncHandler(async (req, res) => {
  const { orgId, memberId } = req.params;
  const access = await getUserOrgRole(orgId, req.user._id, req.user.email);
  if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN"])) {
    throw ApiError.forbidden("Only OWNER or ADMIN can remove members");
  }

  const org = access.org;
  const target = org.members.id(memberId);
  if (!target) throw ApiError.notFound("Member not found");
  if (target.role === "OWNER") throw ApiError.badRequest("Cannot remove organization OWNER");

  target.deleteOne();
  await org.save();

  return ApiResponse.success({ organization: org }, "Member removed", 200).withRequest(req).send(res);
});

export const deleteOrganization = asyncHandler(async (req, res) => {
  const { orgId } = req.params;
  const org = await Organization.findById(orgId);
  if (!org) throw ApiError.notFound("Organization not found");
  if (String(org.ownerId) !== String(req.user._id)) {
    throw ApiError.forbidden("Only the organization OWNER can delete it");
  }
  await Organization.findByIdAndDelete(orgId);
  return ApiResponse.success({}, "Organization deleted", 200).withRequest(req).send(res);
});
