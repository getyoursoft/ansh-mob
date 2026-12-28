import type { VercelRequest, VercelResponse } from "@vercel/node";
import { getAuthService } from "../../../lib/bootstrap.js";
import { AuthHttpError, getBearerToken, requireMethod, sendError } from "../../../lib/http.js";

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (!requireMethod(req, res, "POST")) return;

  try {
    const token = getBearerToken(req);
    if (!token) {
      throw new AuthHttpError(401, "missing_token", "Authentication required.");
    }

    const service = getAuthService();
    const revokedSessions = await service.logoutAll(token);
    res.status(200).json({ success: true, revokedSessions });
  } catch (err) {
    sendError(res, err);
  }
}
