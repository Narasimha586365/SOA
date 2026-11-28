package com.quickbite.gateway.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import com.quickbite.gateway.config.JwtProperties;

/**
 * Verifies the JWT signature / expiry at the gateway and maps the claims to an
 * {@link AuthenticatedUser}. The same HMAC secret used by AUTH-SERVICE is read from
 * {@code quickbite.jwt.secret}.
 */
@Component
public class JwtTokenValidator {

    private final SecretKey signingKey;

    public JwtTokenValidator(JwtProperties properties) {
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param token raw JWT (without the "Bearer " prefix)
     * @return the authenticated caller
     * @throws JwtValidationException when the token is expired, tampered with or missing claims
     */
    public AuthenticatedUser validate(String token) {
        Claims claims = parseClaims(token);
        String email = claims.getSubject();
        if (email == null || email.isBlank()) {
            throw new JwtValidationException("JWT token does not contain a subject (user email)");
        }
        Long userId = readUserId(claims);
        String name = claims.get("name", String.class);
        String role = claims.get("role", String.class);
        return new AuthenticatedUser(userId, email, name == null ? email : name, role == null ? "USER" : role);
    }

    private Claims parseClaims(String token) {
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

    private Long readUserId(Claims claims) {
        Object claim = claims.get("uid");
        if (claim instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}
