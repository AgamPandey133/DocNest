import { Router } from "express";
import { verifyJWT } from "../middlewares/auth.middleware.js";
import {
  listOrganizations,
  createOrganization,
  addOrUpdateMember,
  removeMember,
  deleteOrganization
} from "../controllers/organization.controller.js";

const router = Router();
router.use(verifyJWT);

router.get("/", listOrganizations);
router.post("/", createOrganization);
router.post("/:orgId/members", addOrUpdateMember);
router.delete("/:orgId/members/:memberId", removeMember);
router.delete("/:orgId", deleteOrganization);

export default router;
