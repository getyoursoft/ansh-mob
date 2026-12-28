import type { VercelRequest, VercelResponse } from "@vercel/node";
import { getAuthEnv } from "../../lib/bootstrap.js";
import { pingDatabase } from "../../lib/db.js";
import { applyCors, applySecurityHeaders } from "../../lib/http.js";

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  applySecurityHeaders(res);
  if (applyCors(req, res)) return;
  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    res.status(405).json({ error: "method_not_allowed" });
    return;
  }

  let dbHealthy = false;
  try {
    const env = getAuthEnv();
    dbHealthy = await pingDatabase(env.databaseUrl);
  } catch {
    res.status(503).json({ status: "unavailable", service: "ansh-auth-backend" });
    return;
  }

  res.status(dbHealthy ? 200 : 503).json({
    status: dbHealthy ? "ok" : "degraded",
    service: "ansh-auth-backend",
    timestamp: new Date().toISOString(),
  });
}
