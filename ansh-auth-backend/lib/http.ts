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

const DEFAULT_ALLOWED_ORIGINS = ["https://ansh-ai.page.gd"];

function getAllowedOrigins(): Set<string> {
  const raw = process.env.ALLOWED_WEB_ORIGINS;
  const set = new Set(DEFAULT_ALLOWED_ORIGINS);
  if (raw) {
    raw.split(",").forEach((entry) => {
      const cleaned = entry.trim().replace(/\/+$/, "");
      if (cleaned) set.add(cleaned);
    });
  }
  return set;
}

export function applyCors(req: VercelRequest, res: VercelResponse): boolean {
  const origin = req.headers.origin;
  if (typeof origin === "string" && origin.length > 0) {
    const clean = origin.trim().replace(/\/+$/, "");
    const allowed = getAllowedOrigins();
    const isLocalDev =
      (process.env.NODE_ENV ?? "development") !== "production" &&
      (clean.startsWith("http://localhost:") || clean.startsWith("http://127.0.0.1:"));
    if (allowed.has(clean) || isLocalDev) {
      res.setHeader("Access-Control-Allow-Origin", clean);
      res.setHeader("Vary", "Origin");
      res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
      res.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
      res.setHeader("Access-Control-Max-Age", "86400");
    }
  }
  if (req.method === "OPTIONS") {
    applySecurityHeaders(res);
    res.status(204).end();
    return true;
  }
  return false;
}

export function requireMethod(req: VercelRequest, res: VercelResponse, method: string): boolean {
  applySecurityHeaders(res);
  if (applyCors(req, res)) return false;
  if (req.method !== method) {
    res.setHeader("Allow", `${method}, OPTIONS`);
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
