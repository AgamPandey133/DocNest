import mongoose, { Schema } from "mongoose";

const uploadHistorySchema = new Schema(
  {
    userId: {
      type: Schema.Types.ObjectId,
      ref: "User",
      required: true,
      index: true
    },
    fileId: {
      type: Schema.Types.ObjectId,
      ref: "FileItem",
      default: null
    },
    fileName: {
      type: String,
      required: true
    },
    fileSize: {
      type: Number,
      default: 0
    },
    mimeType: {
      type: String,
      default: "application/octet-stream"
    },
    operation: {
      type: String,
      enum: [
        "UPLOAD",
        "DOWNLOAD",
        "COMPRESS",
        "MERGE",
        "SPLIT",
        "WATERMARK",
        "PAGE_NUMBERS",
        "ROTATE",
        "PROTECT",
        "UNLOCK",
        "CONVERT",
        "IMAGE_PROCESS"
      ],
      default: "UPLOAD"
    },
    status: {
      type: String,
      enum: ["QUEUED", "PROCESSING", "COMPLETED", "FAILED"],
      default: "COMPLETED"
    },
    storageProvider: {
      type: String,
      enum: ["S3", "CLOUDINARY", "LOCAL"],
      default: "S3"
    },
    jobId: {
      type: String,
      default: null
    },
    s3Key: {
      type: String,
      default: null
    }
  },
  { timestamps: true }
);

uploadHistorySchema.index({ userId: 1, createdAt: -1 });

export const UploadHistory = mongoose.model("UploadHistory", uploadHistorySchema);
