import mongoose, { Schema } from "mongoose";

const shareEntrySchema = new Schema(
  {
    userId: {
      type: Schema.Types.ObjectId,
      ref: "User"
    },
    email: {
      type: String,
      required: true,
      lowercase: true,
      trim: true
    },
    permission: {
      type: String,
      enum: ["VIEW", "EDIT", "ADMIN"],
      default: "VIEW"
    },
    sharedAt: {
      type: Date,
      default: () => new Date()
    }
  },
  { _id: false }
);

const fileItemSchema = new Schema(
  {
    name: {
      type: String,
      required: true,
      trim: true
    },
    originalName: {
      type: String,
      required: true,
      trim: true
    },
    mimeType: {
      type: String,
      required: true,
      default: "application/octet-stream"
    },
    size: {
      type: Number,
      default: 0
    },
    category: {
      type: String,
      enum: ["PDF", "IMAGE", "DOCUMENT", "MEDIA", "OTHER"],
      default: "OTHER",
      index: true
    },
    storageProvider: {
      type: String,
      enum: ["S3", "CLOUDINARY", "LOCAL"],
      default: "S3"
    },
    s3Key: {
      type: String,
      default: null
    },
    cloudinaryUrl: {
      type: String,
      default: null
    },
    cloudinaryPublicId: {
      type: String,
      default: null
    },
    thumbnailUrl: {
      type: String,
      default: null
    },
    folderId: {
      type: Schema.Types.ObjectId,
      ref: "Folder",
      default: null,
      index: true
    },
    ownerId: {
      type: Schema.Types.ObjectId,
      ref: "User",
      required: true,
      index: true
    },
    organizationId: {
      type: Schema.Types.ObjectId,
      ref: "Organization",
      default: null,
      index: true
    },
    tags: {
      type: [String],
      default: []
    },
    isStarred: {
      type: Boolean,
      default: false
    },
    sharedWith: {
      type: [shareEntrySchema],
      default: []
    },
    shareLinkToken: {
      type: String,
      default: null
    },
    isPublicLink: {
      type: Boolean,
      default: false
    },
    lastOperation: {
      type: String,
      default: "UPLOAD"
    },
    jobId: {
      type: String,
      default: null
    }
  },
  { timestamps: true }
);

fileItemSchema.index({ ownerId: 1, createdAt: -1 });
fileItemSchema.index({ "sharedWith.email": 1 });

export const FileItem = mongoose.model("FileItem", fileItemSchema);
