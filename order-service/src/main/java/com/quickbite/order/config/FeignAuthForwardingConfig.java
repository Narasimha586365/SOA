package com.quickbite.order.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import feign.RequestInterceptor;

/**
 * Forwards the caller's {@code Authorization} header to the downstream service.
 *
 * <p>Without this, PAYMENT-SERVICE and RESTAURANT-SERVICE would reject the Feign call with
 * 401 because they protect their own APIs with the same JWT. This keeps a single identity
 * (the logged-in customer) across the whole call chain: gateway -> order service -> payment
 * service.</p>
 */
@Configuration
public class FeignAuthForwardingConfig {

    private static final String BEARER_PREFIX = "Bearer ";

    @Bean
    public RequestInterceptor jwtForwardingInterceptor() {
        return template -> {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return;
            }
            String authorization = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
                template.header(HttpHeaders.AUTHORIZATION, authorization);
            }
        };
    }
}
