import type { PoolClient } from "pg";
import { getPool, withTransaction } from "./db.js";

export interface UserProfile {
  id: string;
  displayName: string;
  email: string | null;
  emailVerified: boolean;
  provider: "google";
  status: "active" | "suspended" | "deleted";
  createdAt: string;
}

export interface SessionRecord {
  id: string;
  userId: string;
  refreshTokenHash: string;
  deviceLabel: string;
  expiresAt: Date;
  revokedAt: Date | null;
}

export interface AuthRepository {
  findOrCreateGoogleUser(input: {
    googleSub: string;
    displayName: string;
    email: string | null;
    emailVerified: boolean;
  }): Promise<{ user: UserProfile; created: boolean }>;

  createSession(input: {
    userId: string;
    refreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord>;

  findSessionById(sessionId: string): Promise<SessionRecord | null>;

  findSessionByRefreshHash(refreshTokenHash: string): Promise<SessionRecord | null>;

  rotateSession(input: {
    oldSessionId: string;
    userId: string;
    newRefreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord>;

  revokeSession(sessionId: string, userId: string): Promise<boolean>;

  revokeAllUserSessions(userId: string): Promise<number>;

  findUserProfileById(userId: string): Promise<UserProfile | null>;

  recordAuditLog(input: {
    userId: string | null;
    event: string;
    result: "success" | "failure" | "warning";
  }): Promise<void>;

  consumeRateLimit(bucketKey: string, limitPerMinute: number): Promise<boolean>;
}

interface ProfileRow {
  id: string;
  display_name: string;
  status: "active" | "suspended" | "deleted";
  created_at: Date | string;
  email: string | null;
  email_verified: boolean;
}

interface SessionRow {
  id: string;
  user_id: string;
  refresh_token_hash: string;
  device_label: string;
  expires_at: Date | string;
  revoked_at: Date | string | null;
}

function mapProfile(row: ProfileRow): UserProfile {
  return {
    id: row.id,
    displayName: row.display_name,
    email: row.email,
    emailVerified: row.email_verified,
    provider: "google",
    status: row.status,
    createdAt: row.created_at instanceof Date ? row.created_at.toISOString() : String(row.created_at),
  };
}

function mapSession(row: SessionRow): SessionRecord {
  return {
    id: row.id,
    userId: row.user_id,
    refreshTokenHash: row.refresh_token_hash,
    deviceLabel: row.device_label,
    expiresAt: row.expires_at instanceof Date ? row.expires_at : new Date(row.expires_at),
    revokedAt: row.revoked_at ? (row.revoked_at instanceof Date ? row.revoked_at : new Date(row.revoked_at)) : null,
  };
}

async function queryProfileByGoogleSub(client: PoolClient, googleSub: string): Promise<ProfileRow | null> {
  const res = await client.query<ProfileRow>(
    `SELECT u.id, u.display_name, u.status, u.created_at, ai.email, ai.email_verified
     FROM auth_identities ai
     INNER JOIN users u ON u.id = ai.user_id
     WHERE ai.provider = 'google' AND ai.provider_subject = $1
     LIMIT 1`,
    [googleSub],
  );
  return res.rows[0] ?? null;
}

export class PostgresAuthRepository implements AuthRepository {
  private readonly databaseUrl: string;

  constructor(databaseUrl: string) {
    this.databaseUrl = databaseUrl;
  }

  async findOrCreateGoogleUser(input: {
    googleSub: string;
    displayName: string;
    email: string | null;
    emailVerified: boolean;
  }): Promise<{ user: UserProfile; created: boolean }> {
    return withTransaction(this.databaseUrl, async (client) => {
      const existing = await queryProfileByGoogleSub(client, input.googleSub);
      if (existing) {
        if (input.emailVerified && input.email && input.email !== existing.email) {
          await client.query(
            `UPDATE auth_identities
             SET email = $1, email_verified = TRUE
             WHERE provider = 'google' AND provider_subject = $2`,
            [input.email, input.googleSub],
          );
          existing.email = input.email;
          existing.email_verified = true;
        }
        return { user: mapProfile(existing), created: false };
      }

      // Transaction-safe insert; ON CONFLICT guarantees zero duplicate accounts for the same Google `sub`.
      const userInsert = await client.query<{ id: string; created_at: Date }>(
        `INSERT INTO users (display_name, status)
         VALUES ($1, 'active')
         RETURNING id, created_at`,
        [input.displayName],
      );
      const userId = userInsert.rows[0].id;

      const identityInsert = await client.query(
        `INSERT INTO auth_identities (user_id, provider, provider_subject, email, email_verified)
         VALUES ($1, 'google', $2, $3, $4)
         ON CONFLICT (provider, provider_subject) DO NOTHING
         RETURNING id`,
        [userId, input.googleSub, input.email, input.emailVerified],
      );

      if (identityInsert.rowCount === 0) {
        // Concurrent request inserted the exact same Google subject first — clean up orphan row.
        await client.query("DELETE FROM users WHERE id = $1", [userId]);
        const raced = await queryProfileByGoogleSub(client, input.googleSub);
        if (!raced) throw new Error("Failed to resolve Google identity after conflict.");
        return { user: mapProfile(raced), created: false };
      }

      return {
        user: {
          id: userId,
          displayName: input.displayName,
          email: input.email,
          emailVerified: input.emailVerified,
          provider: "google",
          status: "active",
          createdAt: userInsert.rows[0].created_at.toISOString(),
        },
        created: true,
      };
    });
  }

  async createSession(input: {
    userId: string;
    refreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord> {
    const res = await getPool(this.databaseUrl).query<SessionRow>(
      `INSERT INTO sessions (user_id, refresh_token_hash, device_label, expires_at)
       VALUES ($1, $2, $3, $4)
       RETURNING id, user_id, refresh_token_hash, device_label, expires_at, revoked_at`,
      [input.userId, input.refreshTokenHash, input.deviceLabel.slice(0, 120), input.expiresAt],
    );
    return mapSession(res.rows[0]);
  }

  async findSessionById(sessionId: string): Promise<SessionRecord | null> {
    const res = await getPool(this.databaseUrl).query<SessionRow>(
      `SELECT id, user_id, refresh_token_hash, device_label, expires_at, revoked_at
       FROM sessions
       WHERE id = $1
       LIMIT 1`,
      [sessionId],
    );
    return res.rows[0] ? mapSession(res.rows[0]) : null;
  }

  async findSessionByRefreshHash(refreshTokenHash: string): Promise<SessionRecord | null> {
    const res = await getPool(this.databaseUrl).query<SessionRow>(
      `SELECT id, user_id, refresh_token_hash, device_label, expires_at, revoked_at
       FROM sessions
       WHERE refresh_token_hash = $1
       LIMIT 1`,
      [refreshTokenHash],
    );
    return res.rows[0] ? mapSession(res.rows[0]) : null;
  }

  async rotateSession(input: {
    oldSessionId: string;
    userId: string;
    newRefreshTokenHash: string;
    deviceLabel: string;
    expiresAt: Date;
  }): Promise<SessionRecord> {
    return withTransaction(this.databaseUrl, async (client) => {
      const revoked = await client.query(
        `UPDATE sessions
         SET revoked_at = NOW()
         WHERE id = $1 AND revoked_at IS NULL
         RETURNING id`,
        [input.oldSessionId],
      );
      if (revoked.rowCount === 0) {
        throw new Error("session_already_revoked");
      }
      const created = await client.query<SessionRow>(
        `INSERT INTO sessions (user_id, refresh_token_hash, device_label, expires_at)
         VALUES ($1, $2, $3, $4)
         RETURNING id, user_id, refresh_token_hash, device_label, expires_at, revoked_at`,
        [input.userId, input.newRefreshTokenHash, input.deviceLabel.slice(0, 120), input.expiresAt],
      );
      return mapSession(created.rows[0]);
    });
  }

  async revokeSession(sessionId: string, userId: string): Promise<boolean> {
    const res = await getPool(this.databaseUrl).query(
      `UPDATE sessions
       SET revoked_at = NOW()
       WHERE id = $1 AND user_id = $2 AND revoked_at IS NULL`,
      [sessionId, userId],
    );
    return (res.rowCount ?? 0) > 0;
  }

  async revokeAllUserSessions(userId: string): Promise<number> {
    const res = await getPool(this.databaseUrl).query(
      `UPDATE sessions
       SET revoked_at = NOW()
       WHERE user_id = $1 AND revoked_at IS NULL`,
      [userId],
    );
    return res.rowCount ?? 0;
  }

  async findUserProfileById(userId: string): Promise<UserProfile | null> {
    const res = await getPool(this.databaseUrl).query<ProfileRow>(
      `SELECT u.id, u.display_name, u.status, u.created_at, ai.email, ai.email_verified
       FROM users u
       INNER JOIN auth_identities ai ON ai.user_id = u.id AND ai.provider = 'google'
       WHERE u.id = $1
       LIMIT 1`,
      [userId],
    );
    return res.rows[0] ? mapProfile(res.rows[0]) : null;
  }

  async recordAuditLog(input: {
    userId: string | null;
    event: string;
    result: "success" | "failure" | "warning";
  }): Promise<void> {
    await getPool(this.databaseUrl).query(
      `INSERT INTO audit_logs (user_id, event, result)
       VALUES ($1, $2, $3)`,
      [input.userId, input.event.slice(0, 100), input.result],
    );
  }

  async consumeRateLimit(bucketKey: string, limitPerMinute: number): Promise<boolean> {
    const res = await getPool(this.databaseUrl).query<{ count: number }>(
      `INSERT INTO rate_limit_buckets (bucket_key, count, window_start)
       VALUES ($1, 1, NOW())
       ON CONFLICT (bucket_key) DO UPDATE
       SET count = CASE
             WHEN rate_limit_buckets.window_start < NOW() - INTERVAL '60 seconds' THEN 1
             ELSE rate_limit_buckets.count + 1
           END,
           window_start = CASE
             WHEN rate_limit_buckets.window_start < NOW() - INTERVAL '60 seconds' THEN NOW()
             ELSE rate_limit_buckets.window_start
           END
       RETURNING count`,
      [bucketKey.slice(0, 160)],
    );
    return (res.rows[0]?.count ?? 1) <= limitPerMinute;
  }
}
