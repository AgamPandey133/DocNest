import { Folder } from "../models/folder.model.js";
import { FileItem } from "../models/fileItem.model.js";
import { ApiError } from "../utils/ApiError.js";
import { ApiResponse } from "../utils/ApiResponse.js";
import { asyncHandler } from "../utils/asyncHandler.js";
import { getUserOrgRole, hasMinimumRole } from "../middlewares/rbac.middleware.js";

export const listFolders = asyncHandler(async (req, res) => {
  const { parentId, organizationId } = req.query;
  const filter = {};

  if (organizationId) {
    const access = await getUserOrgRole(organizationId, req.user._id, req.user.email);
    if (!access) throw ApiError.forbidden("You do not have access to this organization");
    filter.organizationId = organizationId;
  } else {
    filter.ownerId = req.user._id;
    filter.organizationId = null;
  }

  if (parentId === "root") {
    filter.parentId = null;
  } else if (parentId) {
    filter.parentId = parentId;
  }

  const folders = await Folder.find(filter).sort({ name: 1 });
  return ApiResponse.success({ folders }, "Folders fetched successfully", 200).withRequest(req).send(res);
});

export const createFolder = asyncHandler(async (req, res) => {
  const { name, color = "#1E88E5", category = "ALL", parentId = null, organizationId = null } = req.body || {};
  if (!name || !String(name).trim()) {
    throw ApiError.badRequest("Folder name is required");
  }

  if (organizationId) {
    const access = await getUserOrgRole(organizationId, req.user._id, req.user.email);
    if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN", "EDITOR"])) {
      throw ApiError.forbidden("You do not have permission to create folders in this organization");
    }
  }

  const folder = await Folder.create({
    name: String(name).trim(),
    color,
    category,
    parentId: parentId || null,
    ownerId: req.user._id,
    organizationId: organizationId || null
  });

  return ApiResponse.success({ folder }, "Folder created successfully", 201).withRequest(req).send(res);
});

export const updateFolder = asyncHandler(async (req, res) => {
  const { folderId } = req.params;
  const folder = await Folder.findById(folderId);
  if (!folder) throw ApiError.notFound("Folder not found");

  if (String(folder.ownerId) !== String(req.user._id)) {
    if (!folder.organizationId) throw ApiError.forbidden("Forbidden");
    const access = await getUserOrgRole(folder.organizationId, req.user._id, req.user.email);
    if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN", "EDITOR"])) {
      throw ApiError.forbidden("Forbidden");
    }
  }

  const { name, color, category } = req.body || {};
  if (name !== undefined) folder.name = String(name).trim();
  if (color !== undefined) folder.color = color;
  if (category !== undefined) folder.category = category;
  await folder.save();

  return ApiResponse.success({ folder }, "Folder updated successfully", 200).withRequest(req).send(res);
});

export const deleteFolder = asyncHandler(async (req, res) => {
  const { folderId } = req.params;
  const folder = await Folder.findById(folderId);
  if (!folder) throw ApiError.notFound("Folder not found");

  if (String(folder.ownerId) !== String(req.user._id)) {
    if (!folder.organizationId) throw ApiError.forbidden("Forbidden");
    const access = await getUserOrgRole(folder.organizationId, req.user._id, req.user.email);
    if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN"])) {
      throw ApiError.forbidden("Forbidden");
    }
  }

  await FileItem.updateMany({ folderId: folder._id }, { $set: { folderId: null } });
  await Folder.findByIdAndDelete(folderId);

  return ApiResponse.success({}, "Folder deleted successfully", 200).withRequest(req).send(res);
});
