package com.quickbite.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT settings shared by every DemandBite service.
 *
 * <p>The signing secret must be identical in AUTH-SERVICE (which creates the token),
 * API-GATEWAY and the protected microservices (which verify it).</p>
 */
@Component
@ConfigurationProperties(prefix = "quickbite.jwt")
public class JwtProperties {

    /** HMAC-SHA256 signing secret. Must be at least 32 characters long. */
    private String secret = "quickbite-dev-secret-key-please-change-in-production-2026";

    /** Token validity in milliseconds (default 24 hours - development value). */
    private long expirationMs = 86_400_000L;

    /** Issuer claim written into the token. */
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
