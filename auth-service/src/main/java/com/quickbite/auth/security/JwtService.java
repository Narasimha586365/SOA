package com.quickbite.auth.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import com.quickbite.auth.config.JwtProperties;
import com.quickbite.auth.entity.User;

/**
 * Creates and verifies DemandBite JWTs (HMAC-SHA256).
 *
 * <p>Claims written into the token:</p>
 * <ul>
 *   <li>{@code sub}  - user email</li>
 *   <li>{@code uid}  - user id</li>
 *   <li>{@code name} - display name</li>
 *   <li>{@code role} - USER / RESTAURANT_OWNER / ADMIN</li>
 *   <li>{@code iss}  - quickbite-auth-service</li>
 *   <li>{@code iat}  - issued at</li>
 *   <li>{@code exp}  - expiry</li>
 * </ul>
 */
@Component
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;
    private final String issuer;

    public JwtService(JwtProperties properties) {
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expirationMs = properties.getExpirationMs();
        this.issuer = properties.getIssuer();
    }

    /** Signs a new JWT for the given user. */
    public IssuedToken issueToken(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusMillis(expirationMs);

        String token = Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("name", user.getName())
                .claim("role", user.getRole().name())
                .issuer(issuer)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new IssuedToken(token, issuedAt, expiresAt);
    }

    /** Verifies signature + expiry and returns the caller information. */
    public AuthenticatedUser parseToken(String token) {
        Claims claims = claimsOf(token);
        String email = claims.getSubject();
        Long userId = claims.get("uid") instanceof Number number ? number.longValue() : null;
        String name = claims.get("name", String.class);
        String role = claims.get("role", String.class);
        return new AuthenticatedUser(userId, email, name, role == null ? "USER" : role);
    }

    private Claims claimsOf(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException ex) {
            throw new JwtValidationException("JWT token has expired, please login again", ex);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new JwtValidationException("Invalid JWT token (signature verification failed)", ex);
        }
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public String getIssuer() {
        return issuer;
    }
}
