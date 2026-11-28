package com.quickbite.gateway.controller;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Root endpoint of the DemandBite API Gateway.
 *
 * <p>Opening {@code http://localhost:8080/} used to produce the Spring Boot whitelabel 404 page,
 * because the gateway only defines routes for {@code /api/**} and nothing claims the root path.
 * This controller answers that single request with a small JSON document so that a running gateway
 * can be demonstrated immediately.</p>
 *
 * <p>It is read-only and additive: no route, filter, JWT, CORS or load-balancing configuration is
 * touched. Annotated controllers are matched before the gateway's
 * {@code RoutePredicateHandlerMapping}, and because this mapping claims only {@code /}, every
 * {@code /api/**} request is still resolved through Eureka and routed exactly as before.</p>
 */
@RestController
public class GatewayInfoController {

    private final String serviceName;
    private final int port;

    public GatewayInfoController(@Value("${spring.application.name:API-GATEWAY}") String applicationName,
                                 @Value("${server.port:8080}") int port) {
        // "API-GATEWAY" -> "api-gateway": taken from the configuration instead of being duplicated
        this.serviceName = applicationName.toLowerCase(Locale.ROOT);
        this.port = port;
    }

    /**
     * GET / - demonstration endpoint proving the gateway is running.
     *
     * <pre>
     * {
     *   "application": "DemandBite API Gateway",
     *   "service": "api-gateway",
     *   "status": "UP",
     *   "message": "API Gateway is running",
     *   "port": 8080
     * }
     * </pre>
     */
    @GetMapping("/")
    public Map<String, Object> root() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("application", "DemandBite API Gateway");
        info.put("service", serviceName);
        // Answering at all means the process is up; the real route/JWT checks stay on /api/**.
        info.put("status", "UP");
        info.put("message", "API Gateway is running");
        info.put("port", port);
        return info;
    }
}