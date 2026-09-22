package D.A.P.ERP.security;

import java.time.Instant;

/**
 * Values read from a verified access token.
 */
public record TokenClaims(String loginId, String uid, Instant issuedAt) {
}
