import mongoose, { Schema } from "mongoose";

const orgMemberSchema = new Schema(
  {
    userId: {
      type: Schema.Types.ObjectId,
      ref: "User",
      default: null
    },
    email: {
      type: String,
      required: true,
      lowercase: true,
      trim: true
    },
    fullName: {
      type: String,
      default: ""
    },
    role: {
      type: String,
      enum: ["OWNER", "ADMIN", "EDITOR", "VIEWER"],
      default: "VIEWER"
    },
    joinedAt: {
      type: Date,
      default: () => new Date()
    }
  },
  { _id: true }
);

const organizationSchema = new Schema(
  {
    name: {
      type: String,
      required: true,
      trim: true,
      maxlength: 120
    },
    description: {
      type: String,
      default: "",
      maxlength: 500
    },
    ownerId: {
      type: Schema.Types.ObjectId,
      ref: "User",
      required: true,
      index: true
    },
    members: {
      type: [orgMemberSchema],
      default: []
    }
  },
  { timestamps: true }
);

organizationSchema.index({ "members.userId": 1 });
organizationSchema.index({ "members.email": 1 });

export const Organization = mongoose.model("Organization", organizationSchema);
