import { Router } from "express";
import { verifyJWT } from "../middlewares/auth.middleware.js";
import { upload } from "../middlewares/multer.middleware.js";
import { uploadMedia, transformMedia } from "../controllers/media.controller.js";

const router = Router();
router.use(verifyJWT);

router.post("/upload", upload.single("file"), uploadMedia);
router.post("/transform", transformMedia);

export default router;
