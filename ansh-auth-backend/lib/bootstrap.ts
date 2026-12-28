import { AuthService } from "./authService.js";
import { loadEnv, type AuthEnv } from "./env.js";
import { OfficialGoogleTokenVerifier } from "./google.js";
import { PostgresAuthRepository } from "./repository.js";

let cachedEnv: AuthEnv | null = null;
let cachedService: AuthService | null = null;

export function getAuthEnv(): AuthEnv {
  if (!cachedEnv) {
    cachedEnv = loadEnv();
  }
  return cachedEnv;
}

export function getAuthService(): AuthService {
  if (!cachedService) {
    const env = getAuthEnv();
    cachedService = new AuthService({
      repo: new PostgresAuthRepository(env.databaseUrl),
      googleVerifier: new OfficialGoogleTokenVerifier(env.googleWebClientId),
      tokenCfg: {
        accessTokenSecret: env.accessTokenSecret,
        refreshTokenSecret: env.refreshTokenSecret,
        accessTokenTtlSeconds: env.accessTokenTtlSeconds,
        refreshTokenTtlSeconds: env.refreshTokenTtlSeconds,
        issuer: env.tokenIssuer,
        audience: env.tokenAudience,
      },
      rateLimitMaxPerMinute: env.rateLimitMaxPerMinute,
    });
  }
  return cachedService;
}
