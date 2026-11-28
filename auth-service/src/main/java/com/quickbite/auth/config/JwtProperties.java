package com.quickbite.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT settings for the auth service. The secret must be identical to the one configured in
 * API-GATEWAY and in every protected microservice, otherwise signature verification fails.
 */
@Component
@ConfigurationProperties(prefix = "quickbite.jwt")
public class JwtProperties {

    /** HMAC-SHA256 signing secret (minimum 32 characters). */
    private String secret = "quickbite-dev-secret-key-please-change-in-production-2026";

    /** Token validity in milliseconds (development value = 24 hours). */
    private long expirationMs = 86_400_000L;

    /** Issuer claim written into every token. */
    private String issuer = "quickbite-auth-service";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public void setExpirationMs(long expirationMs) {
        this.expirationMs = expirationMs;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }
}
