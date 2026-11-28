package com.quickbite.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Feign client used to read the restaurant name from RESTAURANT-SERVICE (resolved via Eureka).
 */
@FeignClient(name = "RESTAURANT-SERVICE")
public interface RestaurantClient {

    @GetMapping("/api/restaurants/{id}")
    RestaurantClientResponse getRestaurant(@PathVariable("id") Long id);

    @GetMapping("/api/restaurants/{id}/ownership-check")
    RestaurantOwnershipResponse checkOwnership(@PathVariable("id") Long id);
}
