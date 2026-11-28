package com.quickbite.restaurant.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.quickbite.restaurant.dto.MenuItemRequest;
import com.quickbite.restaurant.dto.MenuItemResponse;
import com.quickbite.restaurant.dto.OwnershipCheckResponse;
import com.quickbite.restaurant.dto.RestaurantOwnerAssignmentRequest;
import com.quickbite.restaurant.dto.RestaurantOwnerAssignmentResponse;
import com.quickbite.restaurant.dto.RestaurantDetail;
import com.quickbite.restaurant.dto.RestaurantSummary;
import com.quickbite.restaurant.service.RestaurantService;
import com.quickbite.restaurant.security.AuthenticatedUser;

/**
 * Restaurant + menu REST API, reachable through the API gateway at
 * {@code http://localhost:8080/api/restaurants}. All endpoints require a valid JWT.
 */
@RestController
@RequestMapping("/api/restaurants")
public class RestaurantController {

    private final RestaurantService restaurantService;

    public RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    /** GET /api/restaurants?search=biryani&cuisine=Hyderabadi */
    @GetMapping
    public List<RestaurantSummary> listRestaurants(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "cuisine", required = false) String cuisine) {
        return restaurantService.listRestaurants(search, cuisine);
    }

    /** GET /api/restaurants/{id} - restaurant details including the full menu. */
    @GetMapping("/{id}")
    public RestaurantDetail getRestaurant(@PathVariable("id") Long id) {
        return restaurantService.getRestaurant(id);
    }

    /** GET /api/restaurants/{id}/menu */
    @GetMapping("/{id}/menu")
    public List<MenuItemResponse> getMenu(@PathVariable("id") Long id) {
        return restaurantService.menu(id);
    }

    /** POST /api/restaurants/{id}/menu - add a dish to the menu. */
    @PostMapping("/{id}/menu")
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItemResponse addMenuItem(@PathVariable("id") Long id,
                                        @Valid @RequestBody MenuItemRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser caller) {
        return restaurantService.addMenuItem(id, request, caller);
    }

    /** PUT /api/restaurants/{id}/menu/{itemId} - update price / availability etc. */
    @PutMapping("/{id}/menu/{itemId}")
    public MenuItemResponse updateMenuItem(@PathVariable("id") Long id,
                                           @PathVariable("itemId") Long itemId,
                                           @Valid @RequestBody MenuItemRequest request,
                                           @AuthenticationPrincipal AuthenticatedUser caller) {
        return restaurantService.updateMenuItem(id, itemId, request, caller);
    }

    /** DELETE /api/restaurants/{id}/menu/{itemId} */
    @DeleteMapping("/{id}/menu/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMenuItem(@PathVariable("id") Long id,
                               @PathVariable("itemId") Long itemId,
                               @AuthenticationPrincipal AuthenticatedUser caller) {
        restaurantService.deleteMenuItem(id, itemId, caller);
    }

    /** GET /api/restaurants/owner/mine - restaurants assigned to this JWT owner. */
    @GetMapping("/owner/mine")
    public List<RestaurantSummary> restaurantsForOwner(
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return restaurantService.restaurantsForOwner(caller);
    }

    /** PUT /api/restaurants/admin/{restaurantId}/owner - assign an Auth Service user id. */
    @PutMapping("/admin/{restaurantId}/owner")
    public RestaurantOwnerAssignmentResponse assignOwner(
            @PathVariable Long restaurantId,
            @Valid @RequestBody RestaurantOwnerAssignmentRequest request,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return restaurantService.assignOwner(restaurantId, request, caller);
    }

    /** GET /api/restaurants/{restaurantId}/ownership-check - success means caller owns it or is ADMIN. */
    @GetMapping("/{restaurantId}/ownership-check")
    public OwnershipCheckResponse checkOwnership(@PathVariable Long restaurantId,
                                                @AuthenticationPrincipal AuthenticatedUser caller) {
        return restaurantService.checkOwnership(restaurantId, caller);
    }
}
