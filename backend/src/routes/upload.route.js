import { Router } from "express";
import fs from "fs/promises";
import { createReadStream, createWriteStream } from "fs";
import path from "path";
import { createPresignedPutUrl, getLocalS3Path, isS3Configured } from "../utils/s3.js";
import { asyncHandler } from "../utils/asyncHandler.js";
import { v4 as uuidv4 } from "uuid";
import { enforceUsageLimits } from "../middlewares/usageLimit.middleware.js";
import { getUserLoggedInOrNot } from "../middlewares/auth.middleware.js";

const router = Router();

router.put("/local", asyncHandler(async (req, res) => {
  if (isS3Configured) {
    return res.status(404).json({ success: false, message: "Local upload disabled when S3 is configured" });
  }
  const key = req.query?.key;
  if (!key || typeof key !== "string") {
    return res.status(400).json({ success: false, message: "key query parameter is required" });
  }
  const localPath = getLocalS3Path(key);
  await fs.mkdir(path.dirname(localPath), { recursive: true });
  await new Promise((resolve, reject) => {
    const writeStream = createWriteStream(localPath);
    req.pipe(writeStream);
    req.on("error", reject);
    writeStream.on("error", reject);
    writeStream.on("finish", resolve);
  });
  const stats = await fs.stat(localPath);
  const contentType = req.get("content-type") || "application/pdf";
  await fs.writeFile(
    `${localPath}.meta.json`,
    JSON.stringify({ contentType, contentLength: stats.size, lastModified: new Date().toISOString() }),
    "utf8"
  );
  return res.status(200).json({ success: true, key });
}));

router.get("/local", asyncHandler(async (req, res) => {
  if (isS3Configured) {
    return res.status(404).json({ success: false, message: "Local download disabled when S3 is configured" });
  }
  const key = req.query?.key;
  if (!key || typeof key !== "string") {
    return res.status(400).json({ success: false, message: "key query parameter is required" });
  }
  const localPath = getLocalS3Path(key);
  await fs.access(localPath);
  let contentType = "application/octet-stream";
  try {
    const meta = JSON.parse(await fs.readFile(`${localPath}.meta.json`, "utf8"));
    if (meta?.contentType) contentType = meta.contentType;
  } catch {}
  res.setHeader("Content-Type", contentType);
  createReadStream(localPath).pipe(res);
}));

router.use(getUserLoggedInOrNot);
router.use(enforceUsageLimits);

router.post("/presign", asyncHandler(async (req, res) => {
  const { fileName, contentType } = req.body || {};
  if (!fileName || !contentType) {
    return res.status(400).json({ success: false, message: "fileName and contentType are required" });
  }
  const userId = (req.user && req.user._id) || "anon";
  const key = `uploads/${userId}/${uuidv4()}/${fileName}`;
  const baseUrl = `${req.protocol}://${req.get("host")}`;
  const url = await createPresignedPutUrl(key, contentType, 300, baseUrl);
  return res.json({ success: true, key, url, expiresIn: 300 });
}));

export default router;



