import crypto from "crypto";
import { FileItem } from "../models/fileItem.model.js";
import { UploadHistory } from "../models/uploadHistory.model.js";
import { User } from "../models/user.model.js";
import { ApiError } from "../utils/ApiError.js";
import { ApiResponse } from "../utils/ApiResponse.js";
import { asyncHandler } from "../utils/asyncHandler.js";
import { createPresignedGetUrl, isS3Configured } from "../utils/s3.js";
import { canAccessFile, getUserOrgRole, hasMinimumRole } from "../middlewares/rbac.middleware.js";

function inferCategory(mimeType = "", fileName = "") {
  const mime = mimeType.toLowerCase();
  const ext = fileName.toLowerCase().split(".").pop();
  if (mime === "application/pdf" || ext === "pdf") return "PDF";
  if (mime.startsWith("image/") || ["png", "jpg", "jpeg", "webp", "gif", "bmp"].includes(ext)) {
    return "IMAGE";
  }
  if (
    mime.includes("word") ||
    mime.includes("presentation") ||
    mime.includes("spreadsheet") ||
    mime.startsWith("text/") ||
    ["doc", "docx", "ppt", "pptx", "xls", "xlsx", "txt", "csv"].includes(ext)
  ) {
    return "DOCUMENT";
  }
  if (mime.startsWith("video/") || mime.startsWith("audio/") || ["mp4", "mov", "mp3", "wav"].includes(ext)) {
    return "MEDIA";
  }
  return "OTHER";
}

export const listFiles = asyncHandler(async (req, res) => {
  const { folderId, category, search, starred, organizationId, sharedWithMe } = req.query;
  const userId = req.user._id;
  const userEmail = req.user.email?.toLowerCase();

  const filter = {};

  if (sharedWithMe === "true") {
    filter.$or = [
      { "sharedWith.userId": userId },
      ...(userEmail ? [{ "sharedWith.email": userEmail }] : [])
    ];
  } else if (organizationId) {
    const access = await getUserOrgRole(organizationId, userId, userEmail);
    if (!access) {
      throw ApiError.forbidden("You do not have access to this organization");
    }
    filter.organizationId = organizationId;
  } else {
    filter.ownerId = userId;
  }

  if (folderId === "root") {
    filter.folderId = null;
  } else if (folderId) {
    filter.folderId = folderId;
  }

  if (category && category !== "ALL") {
    filter.category = category.toUpperCase();
  }

  if (starred === "true") {
    filter.isStarred = true;
  }

  if (search && String(search).trim()) {
    filter.name = { $regex: String(search).trim(), $options: "i" };
  }

  const files = await FileItem.find(filter).sort({ updatedAt: -1 }).limit(200);
  return ApiResponse.success({ files }, "Files fetched successfully", 200).withRequest(req).send(res);
});

export const registerFile = asyncHandler(async (req, res) => {
  const {
    name,
    originalName,
    mimeType = "application/octet-stream",
    size = 0,
    category,
    storageProvider,
    s3Key,
    cloudinaryUrl,
    cloudinaryPublicId,
    thumbnailUrl,
    folderId,
    organizationId,
    tags = [],
    lastOperation = "UPLOAD",
    jobId
  } = req.body || {};

  if (!name && !originalName) {
    throw ApiError.badRequest("File name is required");
  }

  if (organizationId) {
    const access = await getUserOrgRole(organizationId, req.user._id, req.user.email);
    if (!access || !hasMinimumRole(access.role, ["OWNER", "ADMIN", "EDITOR"])) {
      throw ApiError.forbidden("You do not have permission to upload to this organization");
    }
  }

  const resolvedName = name || originalName;
  const resolvedCategory = category || inferCategory(mimeType, resolvedName);
  const resolvedProvider = storageProvider || (cloudinaryUrl ? "CLOUDINARY" : isS3Configured ? "S3" : "LOCAL");

  const file = await FileItem.create({
    name: resolvedName,
    originalName: originalName || resolvedName,
    mimeType,
    size: Number(size) || 0,
    category: resolvedCategory,
    storageProvider: resolvedProvider,
    s3Key: s3Key || null,
    cloudinaryUrl: cloudinaryUrl || null,
    cloudinaryPublicId: cloudinaryPublicId || null,
    thumbnailUrl: thumbnailUrl || cloudinaryUrl || null,
    folderId: folderId || null,
    ownerId: req.user._id,
    organizationId: organizationId || null,
    tags: Array.isArray(tags) ? tags : [],
    lastOperation,
    jobId: jobId || null
  });

  await UploadHistory.create({
    userId: req.user._id,
    fileId: file._id,
    fileName: file.name,
    fileSize: file.size,
    mimeType: file.mimeType,
    operation: lastOperation,
    status: "COMPLETED",
    storageProvider: resolvedProvider,
    jobId: jobId || null,
    s3Key: s3Key || null
  });

  await User.findByIdAndUpdate(req.user._id, {
    $inc: {
      "usage.totalFilesProcessed": 1,
      "usage.totalOperations": 1,
      "usage.totalDataProcessed": Number(((Number(size) || 0) / (1024 * 1024)).toFixed(3))
    }
  });

  return ApiResponse.success({ file }, "File registered successfully", 201).withRequest(req).send(res);
});

export const updateFile = asyncHandler(async (req, res) => {
  const { fileId } = req.params;
  const file = await FileItem.findById(fileId);
  if (!file) throw ApiError.notFound("File not found");

  const allowed = await canAccessFile(file, req.user, "EDIT");
  if (!allowed) throw ApiError.forbidden("You do not have edit permission for this file");

  const { name, folderId, category, isStarred, tags } = req.body || {};
  if (name !== undefined) file.name = String(name).trim();
  if (folderId !== undefined) file.folderId = folderId || null;
  if (category !== undefined) file.category = category;
  if (isStarred !== undefined) file.isStarred = Boolean(isStarred);
  if (Array.isArray(tags)) file.tags = tags;

  await file.save();
  return ApiResponse.success({ file }, "File updated successfully", 200).withRequest(req).send(res);
});

export const deleteFile = asyncHandler(async (req, res) => {
  const { fileId } = req.params;
  const file = await FileItem.findById(fileId);
  if (!file) throw ApiError.notFound("File not found");

  const allowed = await canAccessFile(file, req.user, "ADMIN");
  if (!allowed) throw ApiError.forbidden("You do not have delete permission for this file");

  await FileItem.findByIdAndDelete(fileId);
  return ApiResponse.success({}, "File deleted successfully", 200).withRequest(req).send(res);
});

export const shareFile = asyncHandler(async (req, res) => {
  const { fileId } = req.params;
  const { email, permission = "VIEW", isPublicLink } = req.body || {};

  const file = await FileItem.findById(fileId);
  if (!file) throw ApiError.notFound("File not found");

  const allowed = await canAccessFile(file, req.user, "ADMIN");
  if (!allowed) throw ApiError.forbidden("Only owners or admins can share this file");

  if (typeof isPublicLink === "boolean") {
    file.isPublicLink = isPublicLink;
    if (isPublicLink && !file.shareLinkToken) {
      file.shareLinkToken = crypto.randomBytes(16).toString("hex");
    }
  }

  if (email) {
    const normalizedEmail = String(email).trim().toLowerCase();
    const targetUser = await User.findOne({ email: normalizedEmail }).select("_id email");
    const existingIdx = file.sharedWith.findIndex((s) => s.email === normalizedEmail);
    const entry = {
      userId: targetUser?._id || undefined,
      email: normalizedEmail,
      permission: ["VIEW", "EDIT", "ADMIN"].includes(permission) ? permission : "VIEW",
      sharedAt: new Date()
    };
    if (existingIdx >= 0) {
      file.sharedWith[existingIdx] = entry;
    } else {
      file.sharedWith.push(entry);
    }
  }

  await file.save();
  return ApiResponse.success({ file }, "File sharing updated", 200).withRequest(req).send(res);
});

export const getFileDownloadUrl = asyncHandler(async (req, res) => {
  const { fileId } = req.params;
  const file = await FileItem.findById(fileId);
  if (!file) throw ApiError.notFound("File not found");

  const allowed = await canAccessFile(file, req.user, "VIEW");
  if (!allowed) throw ApiError.forbidden("You do not have access to this file");

  let url = file.cloudinaryUrl;
  if (!url && file.s3Key) {
    const baseUrl = `${req.protocol}://${req.get("host")}`;
    url = await createPresignedGetUrl(file.s3Key, 300, baseUrl);
  }
  if (!url) {
    throw ApiError.notFound("No downloadable storage key found for this file");
  }

  return ApiResponse.success({ url, fileName: file.name, mimeType: file.mimeType }, "Download URL generated", 200)
    .withRequest(req)
    .send(res);
});

export const getDashboardStats = asyncHandler(async (req, res) => {
  const userId = req.user._id;
  const user = await User.findById(userId).select("fullName email plan usage profile");

  const recentFiles = await FileItem.find({ ownerId: userId }).sort({ updatedAt: -1 }).limit(10);
  const allUserFiles = await FileItem.find({ ownerId: userId }).select("size category");

  let totalStorageBytes = 0;
  const categoryBreakdown = { PDF: 0, IMAGE: 0, DOCUMENT: 0, MEDIA: 0, OTHER: 0 };
  for (const item of allUserFiles) {
    totalStorageBytes += item.size || 0;
    const cat = categoryBreakdown[item.category] !== undefined ? item.category : "OTHER";
    categoryBreakdown[cat] += 1;
  }

  const quotaBytes =
    user?.plan === "BUSINESS"
      ? 50 * 1024 * 1024 * 1024
      : user?.plan === "PRO"
        ? 10 * 1024 * 1024 * 1024
        : 1024 * 1024 * 1024; // 1 GB FREE

  const uploadHistory = await UploadHistory.find({ userId }).sort({ createdAt: -1 }).limit(20);

  return ApiResponse.success(
    {
      user,
      storage: {
        usedBytes: totalStorageBytes,
        quotaBytes,
        totalFiles: allUserFiles.length,
        categoryBreakdown
      },
      recentFiles,
      uploadHistory
    },
    "Dashboard stats fetched successfully",
    200
  )
    .withRequest(req)
    .send(res);
});

export const getUploadHistory = asyncHandler(async (req, res) => {
  const history = await UploadHistory.find({ userId: req.user._id }).sort({ createdAt: -1 }).limit(50);
  return ApiResponse.success({ history }, "Upload history fetched", 200).withRequest(req).send(res);
});
