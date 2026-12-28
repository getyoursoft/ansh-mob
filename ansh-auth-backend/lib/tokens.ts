import crypto from "node:crypto";

export interface AccessTokenPayload {
  sub: string;
  sid: string;
  typ: "access";
  iss: string;
  aud: string;
  iat: number;
  exp: number;
}

export interface TokenConfig {
  accessTokenSecret: string;
  refreshTokenSecret: string;
  accessTokenTtlSeconds: number;
  refreshTokenTtlSeconds: number;
  issuer: string;
  audience: string;
}

function b64urlEncode(input: string | Buffer): string {
  return Buffer.from(input).toString("base64url");
}

function b64urlDecode(input: string): string {
  return Buffer.from(input, "base64url").toString("utf8");
}

export function signAccessToken(
  userId: string,
  sessionId: string,
  cfg: TokenConfig,
  nowSeconds: number = Math.floor(Date.now() / 1000),
): { token: string; expiresAt: number } {
  const header = b64urlEncode(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const exp = nowSeconds + cfg.accessTokenTtlSeconds;
  const payloadObj: AccessTokenPayload = {
    sub: userId,
    sid: sessionId,
    typ: "access",
    iss: cfg.issuer,
    aud: cfg.audience,
    iat: nowSeconds,
    exp,
  };
  const payload = b64urlEncode(JSON.stringify(payloadObj));
  const data = `${header}.${payload}`;
  const sig = crypto.createHmac("sha256", cfg.accessTokenSecret).update(data).digest("base64url");
  return { token: `${data}.${sig}`, expiresAt: exp * 1000 };
}

export function verifyAccessToken(
  token: string,
  cfg: TokenConfig,
  nowSeconds: number = Math.floor(Date.now() / 1000),
): AccessTokenPayload | null {
  if (!token || typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerPart, payloadPart, sigPart] = parts;
  if (!headerPart || !payloadPart || !sigPart) return null;

  let header: { alg?: string; typ?: string };
  try {
    header = JSON.parse(b64urlDecode(headerPart)) as { alg?: string; typ?: string };
  } catch {
    return null;
  }
  if (header.alg !== "HS256" || header.typ !== "JWT") return null;

  const data = `${headerPart}.${payloadPart}`;
  const expectedSig = crypto.createHmac("sha256", cfg.accessTokenSecret).update(data).digest();
  let providedSig: Buffer;
  try {
    providedSig = Buffer.from(sigPart, "base64url");
  } catch {
    return null;
  }
  if (providedSig.length !== expectedSig.length) return null;
  if (!crypto.timingSafeEqual(providedSig, expectedSig)) return null;

  let payload: Partial<AccessTokenPayload>;
  try {
    payload = JSON.parse(b64urlDecode(payloadPart)) as Partial<AccessTokenPayload>;
  } catch {
    return null;
  }

  if (
    payload.typ !== "access" ||
    typeof payload.sub !== "string" ||
    payload.sub.length === 0 ||
    typeof payload.sid !== "string" ||
    payload.sid.length === 0 ||
    payload.iss !== cfg.issuer ||
    payload.aud !== cfg.audience ||
    typeof payload.exp !== "number" ||
    typeof payload.iat !== "number"
  ) {
    return null;
  }

  if (nowSeconds >= payload.exp) return null;
  return payload as AccessTokenPayload;
}

export function generateRefreshToken(): string {
  return crypto.randomBytes(32).toString("base64url");
}

/** Keyed HMAC-SHA256 digest so raw refresh tokens are never stored in PostgreSQL. */
export function hashRefreshToken(rawToken: string, refreshSecret: string): string {
  return crypto.createHmac("sha256", refreshSecret).update(rawToken).digest("hex");
}
