package com.quickbite.auth.security;

import java.time.Instant;

/**
 * A freshly signed JWT together with the timestamps written into it.
 */
public record IssuedToken(String token, Instant issuedAt, Instant expiresAt) {
}
