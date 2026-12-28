import assert from "node:assert/strict";
import crypto from "node:crypto";
import { describe, it } from "node:test";
import { AuthService } from "../lib/authService.ts";
import { loadEnv } from "../lib/env.ts";
import type { GoogleTokenVerifier, VerifiedGoogleIdentity } from "../lib/google.ts";
import { AuthHttpError } from "../lib/http.ts";
import type { AuthRepository, SessionRecord, UserProfile } from "../lib/repository.ts";
import { signAccessToken, type TokenConfig } from "../lib/tokens.ts";

class InMemoryAuthRepository implements AuthRepository {
  users = new Map<string, UserProfile>();
  googleIndex = new Map<string, string>(); // sub -> userId
  sessions = new Map<string, SessionRecord>();
  auditLogs: Array<{ userId: string | null; event: string; result: string }> = [];
  buckets = new Map<string, number>();
  failNextDbCall = false;

  private guard(): void {
    if (this.failNextDbCall) {
      this.failNextDbCall = false;
      throw new Error("Simulated PostgreSQL connection failure");
    }
  }

  async findOrCreateGoogleUser(input: {
    googleSub: string;
    displayName: string;
    email: string | null;
    emailVerified: boolean;
  }): Promise<{ user: UserProfile; created: boolean }> {
    this.guard();
    const existingId = this.googleIndex.get(input.googleSub);
    if (existingId) {
      const user = this.users.get(existingId)!;
      return { user, created: false };
    }
    const id = crypto.randomUUID();
    const user: UserProfile = {
      id,
      displayName: input.displayName,
      email: input.emailVerified ? input.email : null,
      emailVerified: input.emailVerified,
      provider: "google",
      status: "active",
      createdAt: new Date().toISOString(),
    };
    this.users.set(id, user);
    this.googleIndex.set(input.googleSub, id);
    return { user, created: true };
  }

  async createSession(input: {
    userId: string;
    refreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord> {
    this.guard();
    const rec: SessionRecord = {
      id: crypto.randomUUID(),
      userId: input.userId,
      refreshTokenHash: input.refreshTokenHash,
      deviceLabel: input.deviceLabel,
      expiresAt: input.expiresAt,
      revokedAt: null,
    };
    this.sessions.set(rec.id, rec);
    return rec;
  }

  async findSessionById(sessionId: string): Promise<SessionRecord | null> {
    this.guard();
    return this.sessions.get(sessionId) ?? null;
  }

  async findSessionByRefreshHash(refreshTokenHash: string): Promise<SessionRecord | null> {
    this.guard();
    for (const s of this.sessions.values()) {
      if (s.refreshTokenHash === refreshTokenHash) return s;
    }
    return null;
  }

  async rotateSession(input: {
    oldSessionId: string;
    userId: string;
    newRefreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord> {
    this.guard();
    const old = this.sessions.get(input.oldSessionId);
    if (!old || old.revokedAt) throw new Error("session_already_revoked");
    old.revokedAt = new Date();
    return this.createSession({
      userId: input.userId,
      refreshTokenHash: input.newRefreshTokenHash,
      deviceLabel: input.deviceLabel,
      expiresAt: input.expiresAt,
    });
  }

  async revokeSession(sessionId: string, userId: string): Promise<boolean> {
    this.guard();
    const s = this.sessions.get(sessionId);
    if (!s || s.userId !== userId || s.revokedAt) return false;
    s.revokedAt = new Date();
    return true;
  }

  async revokeAllUserSessions(userId: string): Promise<number> {
    this.guard();
    let count = 0;
    for (const s of this.sessions.values()) {
      if (s.userId === userId && !s.revokedAt) {
        s.revokedAt = new Date();
        count += 1;
      }
    }
    return count;
  }

  async findUserProfileById(userId: string): Promise<UserProfile | null> {
    this.guard();
    return this.users.get(userId) ?? null;
  }

  async recordAuditLog(input: {
    userId: string | null;
    event: string;
    result: "success" | "failure" | "warning";
  }): Promise<void> {
    this.auditLogs.push(input);
  }

  async consumeRateLimit(bucketKey: string, limitPerMinute: number): Promise<boolean> {
    const next = (this.buckets.get(bucketKey) ?? 0) + 1;
    this.buckets.set(bucketKey, next);
    return next <= limitPerMinute;
  }
}

class StubGoogleVerifier implements GoogleTokenVerifier {
  tokens = new Map<string, VerifiedGoogleIdentity | Error>();

  async verify(idToken: string): Promise<VerifiedGoogleIdentity> {
    const entry = this.tokens.get(idToken);
    if (!entry) throw new AuthHttpError(401, "invalid_google_token", "Google authentication failed.");
    if (entry instanceof Error) throw entry;
    return entry;
  }
}

const TOKEN_CFG: TokenConfig = {
  accessTokenSecret: "a".repeat(48),
  refreshTokenSecret: "b".repeat(48),
  accessTokenTtlSeconds: 900,
  refreshTokenTtlSeconds: 3600,
  issuer: "ansh-auth-backend",
  audience: "com.ansh.ai",
};

function makeHarness(clockRef = { now: 1_800_000_000_000 }) {
  const repo = new InMemoryAuthRepository();
  const google = new StubGoogleVerifier();
  const service = new AuthService({
    repo,
    googleVerifier: google,
    tokenCfg: TOKEN_CFG,
    rateLimitMaxPerMinute: 3,
    nowMs: () => clockRef.now,
  });
  return { repo, google, service, clockRef };
}

describe("ANSH Google OAuth 2.0 Auth Backend", () => {
  it("creates a new account on first valid Google sign-in and hashes refresh token", async () => {
    const { repo, google, service } = makeHarness();
    google.tokens.set("good-token-1", {
      sub: "google-sub-123",
      email: "ansh@example.com",
      emailVerified: true,
      displayName: "Anshu Dubey",
    });

    const bundle = await service.loginWithGoogle("good-token-1", "Pixel 9");
    assert.equal(bundle.isNewAccount, true);
    assert.equal(bundle.user.email, "ansh@example.com");
    assert.equal(repo.users.size, 1);

    const storedSession = Array.from(repo.sessions.values())[0];
    assert.notEqual(storedSession.refreshTokenHash, bundle.refreshToken);
    assert.equal(storedSession.refreshTokenHash.length, 64);
  });

  it("logs into existing account without creating duplicate users for same Google sub", async () => {
    const { repo, google, service } = makeHarness();
    google.tokens.set("tok", {
      sub: "google-sub-dup",
      email: "user@example.com",
      emailVerified: true,
      displayName: "Ansh",
    });

    const first = await service.loginWithGoogle("tok", "Device A");
    const second = await service.loginWithGoogle("tok", "Device B");
    assert.equal(first.isNewAccount, true);
    assert.equal(second.isNewAccount, false);
    assert.equal(first.user.id, second.user.id);
    assert.equal(repo.users.size, 1);
  });

  it("rejects invalid, expired, wrong-audience, and wrong-issuer Google ID tokens", async () => {
    const { google, service } = makeHarness();
    google.tokens.set("expired", new AuthHttpError(401, "token_expired", "Expired"));
    google.tokens.set("bad-aud", new AuthHttpError(401, "invalid_audience", "Bad aud"));
    google.tokens.set("bad-iss", new AuthHttpError(401, "invalid_issuer", "Bad iss"));

    await assert.rejects(() => service.loginWithGoogle("unknown", "Dev"), /invalid_google_token|Google authentication failed/);
    await assert.rejects(() => service.loginWithGoogle("expired", "Dev"), { code: "token_expired" });
    await assert.rejects(() => service.loginWithGoogle("bad-aud", "Dev"), { code: "invalid_audience" });
    await assert.rejects(() => service.loginWithGoogle("bad-iss", "Dev"), { code: "invalid_issuer" });
  });

  it("rejects expired access tokens", async () => {
    const clock = { now: 1_800_000_000_000 };
    const { google, service } = makeHarness(clock);
    google.tokens.set("tok", { sub: "s1", email: "a@b.com", emailVerified: true, displayName: "A" });
    const bundle = await service.loginWithGoogle("tok", "Phone");

    const ok = await service.getAuthenticatedUser(bundle.accessToken);
    assert.equal(ok.user.id, bundle.user.id);

    clock.now += 901_000;
    await assert.rejects(() => service.getAuthenticatedUser(bundle.accessToken), { code: "invalid_session" });
  });

  it("rotates refresh tokens and revokes ALL sessions on refresh token reuse", async () => {
    const { repo, google, service } = makeHarness();
    google.tokens.set("tok", { sub: "s-rot", email: "r@b.com", emailVerified: true, displayName: "R" });
    const first = await service.loginWithGoogle("tok", "Phone 1");
    const otherDevice = await service.loginWithGoogle("tok", "Phone 2");

    const rotated = await service.refreshSession(first.refreshToken, "Phone 1");
    assert.notEqual(rotated.refreshToken, first.refreshToken);

    // Presenting the old (already rotated) refresh token triggers reuse detection.
    await assert.rejects(() => service.refreshSession(first.refreshToken, "Attacker"), {
      code: "refresh_reuse_detected",
    });

    // Both rotated session AND other device session must now be revoked.
    await assert.rejects(() => service.getAuthenticatedUser(rotated.accessToken), { code: "session_revoked" });
    await assert.rejects(() => service.getAuthenticatedUser(otherDevice.accessToken), { code: "session_revoked" });
    assert.ok(repo.auditLogs.some((l) => l.event === "refresh_token_reuse_detected"));
  });

  it("supports logout (single device) and logout-all (all devices)", async () => {
    const { google, service } = makeHarness();
    google.tokens.set("tok", { sub: "s-out", email: "o@b.com", emailVerified: true, displayName: "O" });
    const d1 = await service.loginWithGoogle("tok", "Device 1");
    const d2 = await service.loginWithGoogle("tok", "Device 2");

    await service.logout(d1.accessToken);
    await assert.rejects(() => service.getAuthenticatedUser(d1.accessToken), { code: "session_revoked" });
    const stillValid = await service.getAuthenticatedUser(d2.accessToken);
    assert.equal(stillValid.user.id, d2.user.id);

    const revoked = await service.logoutAll(d2.accessToken);
    assert.equal(revoked, 1);
    await assert.rejects(() => service.getAuthenticatedUser(d2.accessToken), { code: "session_revoked" });
  });

  it("rejects forged access tokens signed with wrong secret", async () => {
    const { service } = makeHarness();
    const forged = signAccessToken("user-1", "sid-1", { ...TOKEN_CFG, accessTokenSecret: "z".repeat(48) });
    await assert.rejects(() => service.getAuthenticatedUser(forged.token), { code: "invalid_session" });
  });

  it("enforces rate limiting and surfaces DB failure cleanly", async () => {
    const { repo, service } = makeHarness();
    await service.enforceRateLimit("ip:1.2.3.4");
    await service.enforceRateLimit("ip:1.2.3.4");
    await service.enforceRateLimit("ip:1.2.3.4");
    await assert.rejects(() => service.enforceRateLimit("ip:1.2.3.4"), { code: "rate_limited" });

    repo.failNextDbCall = true;
    await assert.rejects(() => service.loginWithGoogle("anything", "Dev"));
  });

  it("fails closed when required env vars are missing or contain placeholders in production", () => {
    assert.throws(() => loadEnv({}), /Missing required environment variables/);
    assert.throws(
      () =>
        loadEnv({
          NODE_ENV: "production",
          GOOGLE_WEB_CLIENT_ID: "your-web-client-id.apps.googleusercontent.com",
          GOOGLE_ANDROID_CLIENT_ID: "real-android.apps.googleusercontent.com",
          DATABASE_URL: "postgresql://u:p@db.example.com/ansh?sslmode=require",
          ACCESS_TOKEN_SECRET: "x".repeat(48),
          REFRESH_TOKEN_SECRET: "y".repeat(48),
        }),
      /placeholder/,
    );
    assert.throws(
      () =>
        loadEnv({
          NODE_ENV: "production",
          GOOGLE_WEB_CLIENT_ID: "web.apps.googleusercontent.com",
          GOOGLE_ANDROID_CLIENT_ID: "android.apps.googleusercontent.com",
          DATABASE_URL: "postgresql://u:p@db.example.com/ansh?sslmode=require",
          ACCESS_TOKEN_SECRET: "same".repeat(12),
          REFRESH_TOKEN_SECRET: "same".repeat(12),
        }),
      /distinct/,
    );
  });
});
