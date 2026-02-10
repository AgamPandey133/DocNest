import path from "path";
import fs from "fs/promises";
import { v4 as uuidv4 } from "uuid";
import { ApiError } from "../utils/ApiError.js";
import { ApiResponse } from "../utils/ApiResponse.js";
import { asyncHandler } from "../utils/asyncHandler.js";
import {
  isCloudinaryConfigured,
  uploadToCloudinary,
  buildTransformedCloudinaryUrl
} from "../utils/cloudinary.js";
import { uploadFileToS3, createPresignedGetUrl } from "../utils/s3.js";
import { FileItem } from "../models/fileItem.model.js";
import { UploadHistory } from "../models/uploadHistory.model.js";

export const uploadMedia = asyncHandler(async (req, res) => {
  if (!req.file) {
    throw ApiError.badRequest("Media file is required");
  }

  const { folderId = null, organizationId = null } = req.body || {};
  const originalName = req.file.originalname || "media-file";
  const mimeType = req.file.mimetype || "application/octet-stream";
  const size = req.file.size || 0;

  let storageProvider = "CLOUDINARY";
  let cloudinaryUrl = null;
  let cloudinaryPublicId = null;
  let s3Key = null;

  if (isCloudinaryConfigured) {
    const uploaded = await uploadToCloudinary(req.file.path, "docnest/media");
    cloudinaryUrl = uploaded.url;
    cloudinaryPublicId = uploaded.publicId;
  } else {
    storageProvider = "LOCAL";
    s3Key = `media/${req.user._id}/${uuidv4()}/${originalName}`;
    await uploadFileToS3(req.file.path, s3Key, mimeType);
    await fs.unlink(req.file.path).catch(() => {});
    const baseUrl = `${req.protocol}://${req.get("host")}`;
    cloudinaryUrl = await createPresignedGetUrl(s3Key, 3600, baseUrl);
  }

  const category = mimeType.startsWith("image/") ? "IMAGE" : "MEDIA";
  const file = await FileItem.create({
    name: originalName,
    originalName,
    mimeType,
    size,
    category,
    storageProvider,
    s3Key,
    cloudinaryUrl,
    cloudinaryPublicId,
    thumbnailUrl: cloudinaryUrl,
    folderId: folderId || null,
    ownerId: req.user._id,
    organizationId: organizationId || null,
    lastOperation: "UPLOAD"
  });

  await UploadHistory.create({
    userId: req.user._id,
    fileId: file._id,
    fileName: file.name,
    fileSize: file.size,
    mimeType: file.mimeType,
    operation: "UPLOAD",
    status: "COMPLETED",
    storageProvider,
    s3Key
  });

  return ApiResponse.success({ file }, "Media uploaded successfully", 201).withRequest(req).send(res);
});

export const transformMedia = asyncHandler(async (req, res) => {
  const { publicId, width, height, crop, angle, effect, quality, format } = req.body || {};
  if (!publicId) {
    throw ApiError.badRequest("publicId is required for Cloudinary transformation");
  }
  if (!isCloudinaryConfigured) {
    throw ApiError.badRequest("Cloudinary is not configured on this server");
  }
  const transformedUrl = buildTransformedCloudinaryUrl(publicId, {
    width,
    height,
    crop,
    angle,
    effect,
    quality,
    format
  });
  return ApiResponse.success({ transformedUrl }, "Transformation URL generated", 200).withRequest(req).send(res);
});
