export interface AuthEnv {
  googleWebClientId: string;
  googleAndroidClientId: string;
  databaseUrl: string;
  accessTokenSecret: string;
  refreshTokenSecret: string;
  nodeEnv: "development" | "production" | "test";
  accessTokenTtlSeconds: number;
  refreshTokenTtlSeconds: number;
  rateLimitMaxPerMinute: number;
  tokenIssuer: string;
  tokenAudience: string;
}

const PLACEHOLDER_FRAGMENTS = [
  "replace-with",
  "your-web-client-id",
  "your-android-client-id",
  "change_this",
  "secret_default",
];

function looksLikePlaceholder(value: string): boolean {
  const lower = value.toLowerCase();
  return PLACEHOLDER_FRAGMENTS.some((frag) => lower.includes(frag));
}

function parsePositiveInt(raw: string | undefined, fallback: number, name: string): number {
  if (!raw) return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed) || parsed <= 0) {
    throw new Error(`Invalid positive integer for ${name}`);
  }
  return parsed;
}

/**
 * Validates required environment variables strictly.
 * Fails closed in production if any secret is missing, short, identical, or placeholder text.
 */
export function loadEnv(source: NodeJS.ProcessEnv = process.env): AuthEnv {
  const rawEnv = (source.NODE_ENV ?? "development").toLowerCase();
  const nodeEnv: AuthEnv["nodeEnv"] =
    rawEnv === "production" ? "production" : rawEnv === "test" ? "test" : "development";

  const required: Array<[string, string | undefined]> = [
    ["GOOGLE_WEB_CLIENT_ID", source.GOOGLE_WEB_CLIENT_ID],
    ["GOOGLE_ANDROID_CLIENT_ID", source.GOOGLE_ANDROID_CLIENT_ID],
    ["DATABASE_URL", source.DATABASE_URL],
    ["ACCESS_TOKEN_SECRET", source.ACCESS_TOKEN_SECRET],
    ["REFRESH_TOKEN_SECRET", source.REFRESH_TOKEN_SECRET],
  ];

  const missing = required.filter(([, val]) => !val || val.trim().length === 0).map(([k]) => k);
  if (missing.length > 0) {
    throw new Error(`Missing required environment variables: ${missing.join(", ")}`);
  }

  const googleWebClientId = source.GOOGLE_WEB_CLIENT_ID!.trim();
  const googleAndroidClientId = source.GOOGLE_ANDROID_CLIENT_ID!.trim();
  const databaseUrl = source.DATABASE_URL!.trim();
  const accessTokenSecret = source.ACCESS_TOKEN_SECRET!.trim();
  const refreshTokenSecret = source.REFRESH_TOKEN_SECRET!.trim();

  if (accessTokenSecret.length < 32) {
    throw new Error("ACCESS_TOKEN_SECRET must be at least 32 characters.");
  }
  if (refreshTokenSecret.length < 32) {
    throw new Error("REFRESH_TOKEN_SECRET must be at least 32 characters.");
  }
  if (accessTokenSecret === refreshTokenSecret) {
    throw new Error("ACCESS_TOKEN_SECRET and REFRESH_TOKEN_SECRET must be distinct.");
  }

  if (nodeEnv === "production") {
    for (const [key, val] of required) {
      if (val && looksLikePlaceholder(val)) {
        throw new Error(`Production environment variable ${key} contains a placeholder value.`);
      }
    }
    if (!databaseUrl.startsWith("postgres://") && !databaseUrl.startsWith("postgresql://")) {
      throw new Error("DATABASE_URL must be a valid PostgreSQL connection string.");
    }
  }

  return {
    googleWebClientId,
    googleAndroidClientId,
    databaseUrl,
    accessTokenSecret,
    refreshTokenSecret,
    nodeEnv,
    accessTokenTtlSeconds: parsePositiveInt(source.ACCESS_TOKEN_TTL_SECONDS, 900, "ACCESS_TOKEN_TTL_SECONDS"),
    refreshTokenTtlSeconds: parsePositiveInt(
      source.REFRESH_TOKEN_TTL_SECONDS,
      2_592_000,
      "REFRESH_TOKEN_TTL_SECONDS",
    ),
    rateLimitMaxPerMinute: parsePositiveInt(source.RATE_LIMIT_MAX_PER_MINUTE, 30, "RATE_LIMIT_MAX_PER_MINUTE"),
    tokenIssuer: (source.TOKEN_ISSUER ?? "ansh-auth-backend").trim() || "ansh-auth-backend",
    tokenAudience: (source.TOKEN_AUDIENCE ?? "com.ansh.ai").trim() || "com.ansh.ai",
  };
}
