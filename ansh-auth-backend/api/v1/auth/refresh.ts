import type { VercelRequest, VercelResponse } from "@vercel/node";
import { z } from "zod";
import { getAuthService } from "../../../lib/bootstrap.ts";
import { AuthHttpError, getClientIp, requireMethod, sendError } from "../../../lib/http.ts";

const refreshSchema = z.object({
  refreshToken: z.string().min(20).max(512),
  deviceLabel: z.string().min(1).max(120).optional(),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (!requireMethod(req, res, "POST")) return;

  try {
    const parsed = refreshSchema.safeParse(req.body);
    if (!parsed.success) {
      throw new AuthHttpError(400, "invalid_request", "A valid refresh token is required.");
    }

    const service = getAuthService();
    const ip = getClientIp(req);
    await service.enforceRateLimit(`refresh:${ip}`);

    const session = await service.refreshSession(
      parsed.data.refreshToken,
      parsed.data.deviceLabel ?? "Android device",
    );

    res.status(200).json({
      accessToken: session.accessToken,
      accessTokenExpiresAt: session.accessTokenExpiresAt,
      refreshToken: session.refreshToken,
      refreshTokenExpiresAt: session.refreshTokenExpiresAt,
      user: session.user,
    });
  } catch (err) {
    sendError(res, err);
  }
}
