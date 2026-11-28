package com.quickbite.gateway.filter;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.quickbite.gateway.security.AuthenticatedUser;
import com.quickbite.gateway.security.JwtTokenValidator;
import com.quickbite.gateway.security.JwtValidationException;
import reactor.core.publisher.Mono;

/**
 * Edge security filter of the DemandBite API Gateway.
 *
 * <pre>
 * Client --(Authorization: Bearer JWT)--> API Gateway --> JwtAuthenticationFilter --> Microservice
 *                                                  |
 *                                        missing / invalid token
 *                                                  |
 *                                                  v
 *                                           401 Unauthorized
 * </pre>
 *
 * <p>Public (unauthenticated) endpoints are listed in {@link #PUBLIC_ENDPOINTS}. Everything else
 * under {@code /api/**} requires a valid JWT. On success the user information is forwarded
 * downstream as {@code X-Auth-UserId}, {@code X-Auth-User} and {@code X-Auth-Role} headers so the
 * microservices do not have to parse the token again.</p>
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final String BEARER_PREFIX = "Bearer ";

    /** Endpoints that are reachable without a JWT (register + login must stay open). */
    private static final List<String> PUBLIC_ENDPOINTS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/health");

    /** Prefix of API traffic that is protected by default. */
    private static final String PROTECTED_PREFIX = "/api/";

    private final JwtTokenValidator jwtTokenValidator;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtTokenValidator jwtTokenValidator, ObjectMapper objectMapper) {
        this.jwtTokenValidator = jwtTokenValidator;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // CORS pre-flight requests never carry an Authorization header.
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        // Non-API traffic (actuator, gateway health) and the public auth endpoints pass through.
        if (!path.startsWith(PROTECTED_PREFIX) || isPublic(path)) {
            return chain.filter(exchange);
        }

        String authorizationHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            log.warn("401 Unauthorized -> {} {} (no bearer token supplied)", request.getMethod(), path);
            return writeUnauthorized(exchange,
                    "Access denied: a valid JWT is required. Send header 'Authorization: Bearer <token>'.");
        }

        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            log.warn("401 Unauthorized -> {} {} (empty bearer token)", request.getMethod(), path);
            return writeUnauthorized(exchange, "Access denied: the bearer token is empty.");
        }

        try {
            AuthenticatedUser user = jwtTokenValidator.validate(token);
            log.info("JWT accepted for user '{}' (id={}, role={}) -> {} {}",
                    user.email(), user.userId(), user.role(), request.getMethod(), path);

            ServerHttpRequest authenticatedRequest = request.mutate()
                    .header("X-Auth-User", user.email())
                    .header("X-Auth-UserId", user.userId() == null ? "" : String.valueOf(user.userId()))
                    .header("X-Auth-Role", user.role())
                    .build();

            return chain.filter(exchange.mutate().request(authenticatedRequest).build());
        } catch (JwtValidationException ex) {
            log.warn("401 Unauthorized -> {} {} ({})", request.getMethod(), path, ex.getMessage());
            return writeUnauthorized(exchange, ex.getMessage());
        }
    }

    private boolean isPublic(String path) {
        return PUBLIC_ENDPOINTS.stream().anyMatch(path::equals);
    }

    private Mono<Void> writeUnauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", HttpStatus.UNAUTHORIZED.value());
        body.put("error", "Unauthorized");
        body.put("message", message);
        body.put("path", exchange.getRequest().getURI().getPath());

        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException ex) {
            payload = "{\"status\":401,\"error\":\"Unauthorized\"}".getBytes(StandardCharsets.UTF_8);
        }
        return response.writeWith(Mono.just(response.bufferFactory().wrap(payload)));
    }

    @Override
    public int getOrder() {
        // Run before the routing filter so an unauthenticated request never reaches a service.
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
