import { OAuth2Client } from "google-auth-library";
import { AuthHttpError } from "./http.ts";

export interface VerifiedGoogleIdentity {
  sub: string;
  email: string | null;
  emailVerified: boolean;
  displayName: string;
}

export interface GoogleTokenVerifier {
  verify(idToken: string): Promise<VerifiedGoogleIdentity>;
}

const VALID_ISSUERS = new Set(["https://accounts.google.com", "accounts.google.com"]);

/**
 * Official Google OAuth 2.0 ID token verifier backed by Google's public JWKS via `google-auth-library`.
 * Validates cryptographic signature, issuer, audience (GOOGLE_WEB_CLIENT_ID), and expiration.
 */
export class OfficialGoogleTokenVerifier implements GoogleTokenVerifier {
  private readonly client: OAuth2Client;
  private readonly webClientId: string;

  constructor(webClientId: string) {
    this.webClientId = webClientId;
    this.client = new OAuth2Client(webClientId);
  }

  async verify(idToken: string): Promise<VerifiedGoogleIdentity> {
    if (!idToken || typeof idToken !== "string" || idToken.trim().length < 20) {
      throw new AuthHttpError(400, "invalid_id_token", "A valid Google ID token is required.");
    }

    let payload;
    try {
      const ticket = await this.client.verifyIdToken({
        idToken: idToken.trim(),
        audience: this.webClientId,
      });
      payload = ticket.getPayload();
    } catch {
      throw new AuthHttpError(401, "invalid_google_token", "Google authentication failed.");
    }

    if (!payload) {
      throw new AuthHttpError(401, "invalid_google_token", "Google authentication failed.");
    }

    if (!payload.iss || !VALID_ISSUERS.has(payload.iss)) {
      throw new AuthHttpError(401, "invalid_issuer", "Google authentication failed.");
    }

    const audMatches =
      payload.aud === this.webClientId ||
      (Array.isArray(payload.aud) && payload.aud.includes(this.webClientId));
    if (!audMatches) {
      throw new AuthHttpError(401, "invalid_audience", "Google authentication failed.");
    }

    if (typeof payload.exp !== "number" || Math.floor(Date.now() / 1000) >= payload.exp) {
      throw new AuthHttpError(401, "token_expired", "Google sign-in token has expired.");
    }

    if (!payload.sub || typeof payload.sub !== "string" || payload.sub.trim().length === 0) {
      throw new AuthHttpError(401, "invalid_subject", "Google authentication failed.");
    }

    const emailVerified = payload.email_verified === true;
    const email = emailVerified && typeof payload.email === "string" ? payload.email.trim().toLowerCase() : null;
    const rawName = typeof payload.name === "string" ? payload.name.trim() : "";
    const displayName = rawName.length > 0 ? rawName.slice(0, 120) : email?.split("@")[0] || "ANSH User";

    return {
      sub: payload.sub.trim(),
      email,
      emailVerified,
      displayName,
    };
  }
}
