import mongoose, { Schema } from "mongoose";

const folderSchema = new Schema(
  {
    name: {
      type: String,
      required: true,
      trim: true,
      maxlength: 120
    },
    color: {
      type: String,
      default: "#1E88E5"
    },
    category: {
      type: String,
      enum: ["ALL", "PDF", "IMAGE", "DOCUMENT", "MEDIA", "OTHER"],
      default: "ALL"
    },
    parentId: {
      type: Schema.Types.ObjectId,
      ref: "Folder",
      default: null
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
    }
  },
  { timestamps: true }
);

folderSchema.index({ ownerId: 1, parentId: 1, name: 1 });

export const Folder = mongoose.model("Folder", folderSchema);
