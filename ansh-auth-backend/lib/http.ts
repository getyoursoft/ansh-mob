import type { VercelRequest, VercelResponse } from "@vercel/node";

export class AuthHttpError extends Error {
  readonly statusCode: number;
  readonly code: string;

  constructor(statusCode: number, code: string, message: string) {
    super(message);
    this.statusCode = statusCode;
    this.code = code;
  }
}

export function applySecurityHeaders(res: VercelResponse): void {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("X-Frame-Options", "DENY");
  res.setHeader("Referrer-Policy", "no-referrer");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("Strict-Transport-Security", "max-age=63072000; includeSubDomains; preload");
}

export function requireMethod(req: VercelRequest, res: VercelResponse, method: string): boolean {
  applySecurityHeaders(res);
  if (req.method !== method) {
    res.setHeader("Allow", method);
    res.status(405).json({ error: "method_not_allowed", message: `Expected ${method}.` });
    return false;
  }
  return true;
}

export function getBearerToken(req: VercelRequest): string | null {
  const header = req.headers.authorization;
  if (typeof header !== "string") return null;
  if (!header.startsWith("Bearer ")) return null;
  const token = header.slice(7).trim();
  return token.length > 0 ? token : null;
}

export function getClientIp(req: VercelRequest): string {
  // Vercel sets x-real-ip / x-vercel-forwarded-for at the edge.
  const vercelIp = req.headers["x-vercel-forwarded-for"];
  if (typeof vercelIp === "string" && vercelIp.trim()) {
    return vercelIp.split(",")[0].trim();
  }
  const realIp = req.headers["x-real-ip"];
  if (typeof realIp === "string" && realIp.trim()) {
    return realIp.trim();
  }
  return req.socket?.remoteAddress ?? "unknown";
}

export function sendError(res: VercelResponse, err: unknown): void {
  if (err instanceof AuthHttpError) {
    res.status(err.statusCode).json({ error: err.code, message: err.message });
    return;
  }
  // Never expose stack traces, SQL errors, or secrets to clients.
  console.error("[ansh-auth] internal_error", err instanceof Error ? err.name : "unknown");
  res.status(500).json({ error: "internal_error", message: "Authentication service error." });
}
