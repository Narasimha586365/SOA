package com.quickbite.restaurant.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Verifies the JWT that the API gateway forwards with every protected request.
 *
 * <p>The verification class is deliberately kept inside each microservice (instead of a
 * shared jar) so that every service can independently reject an unauthenticated request
 * - a defence-in-depth approach that also keeps the college demo easy to explain.</p>
 */
@Component
public class JwtTokenValidator {

    private final SecretKey signingKey;

    public JwtTokenValidator(@Value("${quickbite.jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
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
        Long userId = claims.get("uid") instanceof Number number ? number.longValue() : null;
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
}
