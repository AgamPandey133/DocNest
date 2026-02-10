import { Router } from "express";
import { verifyJWT } from "../middlewares/auth.middleware.js";
import {
  listFolders,
  createFolder,
  updateFolder,
  deleteFolder
} from "../controllers/folder.controller.js";

const router = Router();
router.use(verifyJWT);

router.get("/", listFolders);
router.post("/", createFolder);
router.patch("/:folderId", updateFolder);
router.delete("/:folderId", deleteFolder);

export default router;
