import { Router } from "express";
import { verifyJWT } from "../middlewares/auth.middleware.js";
import {
  listFiles,
  registerFile,
  updateFile,
  deleteFile,
  shareFile,
  getFileDownloadUrl,
  getDashboardStats,
  getUploadHistory
} from "../controllers/file.controller.js";

const router = Router();
router.use(verifyJWT);

router.get("/dashboard", getDashboardStats);
router.get("/history", getUploadHistory);
router.get("/", listFiles);
router.post("/", registerFile);
router.patch("/:fileId", updateFile);
router.delete("/:fileId", deleteFile);
router.post("/:fileId/share", shareFile);
router.get("/:fileId/download-url", getFileDownloadUrl);

export default router;
