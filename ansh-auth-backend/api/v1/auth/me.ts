import type { VercelRequest, VercelResponse } from "@vercel/node";
import { getAuthService } from "../../../lib/bootstrap.ts";
import { AuthHttpError, getBearerToken, requireMethod, sendError } from "../../../lib/http.ts";

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (!requireMethod(req, res, "GET")) return;

  try {
    const token = getBearerToken(req);
    if (!token) {
      throw new AuthHttpError(401, "missing_token", "Authentication required.");
    }

    const service = getAuthService();
    const { user } = await service.getAuthenticatedUser(token);
    res.status(200).json({ user });
  } catch (err) {
    sendError(res, err);
  }
}
