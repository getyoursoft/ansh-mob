import type { GoogleTokenVerifier } from "./google.js";
import { AuthHttpError } from "./http.js";
import type { AuthRepository, UserProfile } from "./repository.js";
import {
  generateRefreshToken,
  hashRefreshToken,
  signAccessToken,
  type TokenConfig,
  verifyAccessToken,
} from "./tokens.js";

export interface SessionBundle {
  accessToken: string;
  accessTokenExpiresAt: number;
  refreshToken: string;
  refreshTokenExpiresAt: number;
  user: UserProfile;
  isNewAccount: boolean;
}

export class AuthService {
  private readonly repo: AuthRepository;
  private readonly googleVerifier: GoogleTokenVerifier;
  private readonly tokenCfg: TokenConfig;
  private readonly rateLimitMaxPerMinute: number;
  private readonly nowMs: () => number;

  constructor(deps: {
    repo: AuthRepository;
    googleVerifier: GoogleTokenVerifier;
    tokenCfg: TokenConfig;
    rateLimitMaxPerMinute: number;
    nowMs?: () => number;
  }) {
    this.repo = deps.repo;
    this.googleVerifier = deps.googleVerifier;
    this.tokenCfg = deps.tokenCfg;
    this.rateLimitMaxPerMinute = deps.rateLimitMaxPerMinute;
    this.nowMs = deps.nowMs ?? (() => Date.now());
  }

  async enforceRateLimit(key: string): Promise<void> {
    const allowed = await this.repo.consumeRateLimit(key, this.rateLimitMaxPerMinute);
    if (!allowed) {
      throw new AuthHttpError(429, "rate_limited", "Too many requests. Please wait a minute.");
    }
  }

  async loginWithGoogle(idToken: string, deviceLabel: string): Promise<SessionBundle> {
    let identity;
    try {
      identity = await this.googleVerifier.verify(idToken);
    } catch (err) {
      await this.safeAudit(null, "google_login", "failure");
      throw err;
    }

    const { user, created } = await this.repo.findOrCreateGoogleUser({
      googleSub: identity.sub,
      displayName: identity.displayName,
      email: identity.email,
      emailVerified: identity.emailVerified,
    });

    if (user.status !== "active") {
      await this.safeAudit(user.id, "google_login_blocked", "failure");
      throw new AuthHttpError(403, "account_inactive", "This account is not active.");
    }

    const now = this.nowMs();
    const rawRefresh = generateRefreshToken();
    const refreshHash = hashRefreshToken(rawRefresh, this.tokenCfg.refreshTokenSecret);
    const refreshExpiresAt = new Date(now + this.tokenCfg.refreshTokenTtlSeconds * 1000);

    const session = await this.repo.createSession({
      userId: user.id,
      refreshTokenHash: refreshHash,
      deviceLabel: deviceLabel.trim().slice(0, 120) || "Android device",
      expiresAt: refreshExpiresAt,
    });

    const access = signAccessToken(user.id, session.id, this.tokenCfg, Math.floor(now / 1000));
    await this.safeAudit(user.id, created ? "account_created_google" : "google_login", "success");

    return {
      accessToken: access.token,
      accessTokenExpiresAt: access.expiresAt,
      refreshToken: rawRefresh,
      refreshTokenExpiresAt: refreshExpiresAt.getTime(),
      user,
      isNewAccount: created,
    };
  }

  async getAuthenticatedUser(accessToken: string): Promise<{ user: UserProfile; sessionId: string }> {
    const nowSec = Math.floor(this.nowMs() / 1000);
    const payload = verifyAccessToken(accessToken, this.tokenCfg, nowSec);
    if (!payload) {
      throw new AuthHttpError(401, "invalid_session", "Authentication required.");
    }

    const session = await this.repo.findSessionById(payload.sid);
    if (!session || session.userId !== payload.sub || session.revokedAt !== null || session.expiresAt.getTime() <= this.nowMs()) {
      throw new AuthHttpError(401, "session_revoked", "Session expired or revoked.");
    }

    const user = await this.repo.findUserProfileById(payload.sub);
    if (!user || user.status !== "active") {
      throw new AuthHttpError(401, "account_inactive", "Authentication required.");
    }

    return { user, sessionId: session.id };
  }

  async refreshSession(rawRefreshToken: string, deviceLabel: string): Promise<SessionBundle> {
    if (!rawRefreshToken || rawRefreshToken.trim().length < 20) {
      throw new AuthHttpError(401, "invalid_refresh_token", "Invalid session credential.");
    }

    const now = this.nowMs();
    const oldHash = hashRefreshToken(rawRefreshToken.trim(), this.tokenCfg.refreshTokenSecret);
    const existing = await this.repo.findSessionByRefreshHash(oldHash);
    if (!existing) {
      throw new AuthHttpError(401, "invalid_refresh_token", "Session expired or invalid.");
    }

    // Reuse detection: presenting an already-revoked refresh token signals theft or replay.
    // Immediately revoke EVERY session for this user.
    if (existing.revokedAt !== null) {
      await this.repo.revokeAllUserSessions(existing.userId);
      await this.safeAudit(existing.userId, "refresh_token_reuse_detected", "warning");
      throw new AuthHttpError(401, "refresh_reuse_detected", "Session invalidated for security. Sign in again.");
    }

    if (existing.expiresAt.getTime() <= now) {
      await this.repo.revokeSession(existing.id, existing.userId);
      await this.safeAudit(existing.userId, "refresh_token_expired", "failure");
      throw new AuthHttpError(401, "session_expired", "Session expired. Please sign in again.");
    }

    const user = await this.repo.findUserProfileById(existing.userId);
    if (!user || user.status !== "active") {
      await this.repo.revokeAllUserSessions(existing.userId);
      throw new AuthHttpError(401, "account_inactive", "Account is not active.");
    }

    const newRawRefresh = generateRefreshToken();
    const newHash = hashRefreshToken(newRawRefresh, this.tokenCfg.refreshTokenSecret);
    const newExpiresAt = new Date(now + this.tokenCfg.refreshTokenTtlSeconds * 1000);

    const newSession = await this.repo.rotateSession({
      oldSessionId: existing.id,
      userId: user.id,
      newRefreshTokenHash: newHash,
      deviceLabel: deviceLabel.trim().slice(0, 120) || existing.deviceLabel,
      expiresAt: newExpiresAt,
    });

    const access = signAccessToken(user.id, newSession.id, this.tokenCfg, Math.floor(now / 1000));
    await this.safeAudit(user.id, "session_refreshed", "success");

    return {
      accessToken: access.token,
      accessTokenExpiresAt: access.expiresAt,
      refreshToken: newRawRefresh,
      refreshTokenExpiresAt: newExpiresAt.getTime(),
      user,
      isNewAccount: false,
    };
  }

  async logout(accessToken: string): Promise<void> {
    const auth = await this.getAuthenticatedUser(accessToken);
    await this.repo.revokeSession(auth.sessionId, auth.user.id);
    await this.safeAudit(auth.user.id, "logout", "success");
  }

  async logoutAll(accessToken: string): Promise<number> {
    const auth = await this.getAuthenticatedUser(accessToken);
    const count = await this.repo.revokeAllUserSessions(auth.user.id);
    await this.safeAudit(auth.user.id, "logout_all", "success");
    return count;
  }

  async logDownloadEvent(userId: string): Promise<void> {
    await this.safeAudit(userId, "apk_download_requested", "success");
  }

  private async safeAudit(userId: string | null, event: string, result: "success" | "failure" | "warning"): Promise<void> {
    try {
      await this.repo.recordAuditLog({ userId, event, result });
    } catch {
      // Never swallow auth failures; audit log failure shouldn't crash an already-failed auth error response.
    }
  }
}
