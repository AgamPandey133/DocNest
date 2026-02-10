import { v2 as cloudinary } from "cloudinary";
import fs from "fs/promises";

export const isCloudinaryConfigured = Boolean(
  process.env.CLOUDINARY_CLOUD_NAME &&
  process.env.CLOUDINARY_API_KEY &&
  process.env.CLOUDINARY_API_SECRET
);

if (isCloudinaryConfigured) {
  cloudinary.config({
    cloud_name: process.env.CLOUDINARY_CLOUD_NAME,
    api_key: process.env.CLOUDINARY_API_KEY,
    api_secret: process.env.CLOUDINARY_API_SECRET
  });
}

export async function uploadToCloudinary(localFilePath, folder = "docnest") {
  if (!isCloudinaryConfigured) {
    throw new Error("Cloudinary credentials are not configured");
  }
  try {
    const result = await cloudinary.uploader.upload(localFilePath, {
      folder,
      resource_type: "auto"
    });
    return {
      url: result.secure_url,
      publicId: result.public_id,
      format: result.format,
      width: result.width,
      height: result.height,
      bytes: result.bytes,
      resourceType: result.resource_type
    };
  } finally {
    await fs.unlink(localFilePath).catch(() => {});
  }
}

export function buildTransformedCloudinaryUrl(publicId, options = {}) {
  if (!isCloudinaryConfigured) {
    throw new Error("Cloudinary credentials are not configured");
  }
  const transformation = [];
  if (options.width || options.height) {
    transformation.push({
      width: options.width ? Number(options.width) : undefined,
      height: options.height ? Number(options.height) : undefined,
      crop: options.crop || "limit"
    });
  }
  if (options.angle) {
    transformation.push({ angle: Number(options.angle) });
  }
  if (options.effect) {
    transformation.push({ effect: options.effect });
  }
  if (options.quality) {
    transformation.push({ quality: options.quality });
  }
  return cloudinary.url(publicId, {
    secure: true,
    format: options.format || undefined,
    transformation
  });
}

export async function deleteFromCloudinary(publicId, resourceType = "image") {
  if (!isCloudinaryConfigured || !publicId) return;
  await cloudinary.uploader.destroy(publicId, { resource_type: resourceType });
}
