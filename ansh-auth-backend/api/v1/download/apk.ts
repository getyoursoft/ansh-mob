import type { VercelRequest, VercelResponse } from "@vercel/node";
import { getAuthService } from "../../../lib/bootstrap.js";
import { AuthHttpError, getBearerToken, getClientIp, requireMethod, sendError } from "../../../lib/http.js";

const RELEASES_API = "https://api.github.com/repos/getyoursoft/ansh-mob/releases/latest";

interface GithubAsset {
  name?: string;
  size?: number;
  browser_download_url?: string;
}

interface GithubRelease {
  tag_name?: string;
  assets?: GithubAsset[];
}

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (!requireMethod(req, res, "GET")) return;

  try {
    const token = getBearerToken(req);
    if (!token) {
      throw new AuthHttpError(401, "missing_token", "Sign in with Google to download ANSH APK.");
    }

    const service = getAuthService();
    const { user } = await service.getAuthenticatedUser(token);
    await service.enforceRateLimit(`download:${getClientIp(req)}`);

    const ghRes = await fetch(RELEASES_API, {
      headers: {
        Accept: "application/vnd.github+json",
        "User-Agent": "ansh-auth-backend",
      },
      signal: AbortSignal.timeout(8000),
    });
    if (!ghRes.ok) {
      throw new AuthHttpError(502, "release_lookup_failed", "Could not fetch latest release right now.");
    }

    const rel = (await ghRes.json()) as GithubRelease;
    const apk = rel.assets?.find(
      (a) => typeof a.name === "string" && a.name.endsWith(".apk") && !/unsigned|debug/i.test(a.name),
    );
    if (!apk?.browser_download_url || !apk.name) {
      throw new AuthHttpError(404, "apk_not_found", "No signed APK release is currently available.");
    }

    await service.logDownloadEvent(user.id);

    res.status(200).json({
      downloadUrl: apk.browser_download_url,
      version: rel.tag_name ?? "",
      name: apk.name,
      size: apk.size ?? 0,
    });
  } catch (err) {
    sendError(res, err);
  }
}
