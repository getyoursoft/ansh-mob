import type { VercelRequest, VercelResponse } from "@vercel/node";
import { z } from "zod";
import { getAuthService } from "../../../../lib/bootstrap.ts";
import { AuthHttpError, getClientIp, requireMethod, sendError } from "../../../../lib/http.ts";

const verifySchema = z.object({
  idToken: z.string().min(20).max(8192),
  deviceLabel: z.string().min(1).max(120).optional(),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (!requireMethod(req, res, "POST")) return;

  try {
    const parsed = verifySchema.safeParse(req.body);
    if (!parsed.success) {
      throw new AuthHttpError(400, "invalid_request", "A valid Google ID token is required.");
    }

    const service = getAuthService();
    const ip = getClientIp(req);
    await service.enforceRateLimit(`google_verify:${ip}`);

    const session = await service.loginWithGoogle(
      parsed.data.idToken,
      parsed.data.deviceLabel ?? "Android device",
    );

    res.status(200).json({
      accessToken: session.accessToken,
      accessTokenExpiresAt: session.accessTokenExpiresAt,
      refreshToken: session.refreshToken,
      refreshTokenExpiresAt: session.refreshTokenExpiresAt,
      user: session.user,
      isNewAccount: session.isNewAccount,
    });
  } catch (err) {
    sendError(res, err);
  }
}
