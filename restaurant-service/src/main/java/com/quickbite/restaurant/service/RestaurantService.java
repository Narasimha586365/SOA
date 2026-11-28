package com.quickbite.restaurant.service;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.quickbite.restaurant.dto.MenuItemRequest;
import com.quickbite.restaurant.dto.MenuItemResponse;
import com.quickbite.restaurant.dto.OwnershipCheckResponse;
import com.quickbite.restaurant.dto.RestaurantOwnerAssignmentRequest;
import com.quickbite.restaurant.dto.RestaurantOwnerAssignmentResponse;
import com.quickbite.restaurant.dto.RestaurantDetail;
import com.quickbite.restaurant.dto.RestaurantSummary;
import com.quickbite.restaurant.entity.MenuItem;
import com.quickbite.restaurant.entity.Restaurant;
import com.quickbite.restaurant.exception.ResourceNotFoundException;
import com.quickbite.restaurant.exception.RestaurantAccessDeniedException;
import com.quickbite.restaurant.repository.MenuItemRepository;
import com.quickbite.restaurant.repository.RestaurantRepository;
import com.quickbite.restaurant.security.AuthenticatedUser;

/**
 * Business logic for restaurants and menus.
 */
@Service
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;

    public RestaurantService(RestaurantRepository restaurantRepository, MenuItemRepository menuItemRepository) {
        this.restaurantRepository = restaurantRepository;
        this.menuItemRepository = menuItemRepository;
    }

    /** Listing used by the React "Restaurants" page, optionally filtered by search text / cuisine. */
    @Transactional(readOnly = true)
    public List<RestaurantSummary> listRestaurants(String search, String cuisine) {
        List<Restaurant> restaurants;
        if (search != null && !search.isBlank()) {
            String term = search.trim();
            restaurants = restaurantRepository
                    .findByNameContainingIgnoreCaseOrCuisineContainingIgnoreCase(term, term);
        } else {
            restaurants = restaurantRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        }

        String cuisineFilter = cuisine == null ? "" : cuisine.trim().toLowerCase(Locale.ROOT);
        return restaurants.stream()
                .filter(Restaurant::isActive)
                .filter(restaurant -> cuisineFilter.isEmpty()
                        || restaurant.getCuisine().toLowerCase(Locale.ROOT).contains(cuisineFilter))
                .map(restaurant -> RestaurantSummary.of(restaurant,
                        menuItemRepository.countByRestaurantId(restaurant.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public RestaurantDetail getRestaurant(Long id) {
        Restaurant restaurant = requireRestaurant(id);
        List<MenuItemResponse> menu = menu(id);
        return new RestaurantDetail(
                restaurant.getId(),
                restaurant.getName(),
                restaurant.getTagline(),
                restaurant.getDescription(),
                restaurant.getCuisine(),
                restaurant.getCity(),
                restaurant.getAddressLine(),
                restaurant.getPhone(),
                restaurant.getRating(),
                restaurant.getDeliveryTimeMinutes(),
                restaurant.getPriceForTwo(),
                restaurant.getImageUrl(),
                restaurant.getImageKeyword(),
                menu);
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> menu(Long restaurantId) {
        requireRestaurant(restaurantId);
        return menuItemRepository.findByRestaurantIdOrderByCategoryAscNameAsc(restaurantId)
                .stream()
                .map(MenuItemResponse::from)
                .toList();
    }

    @Transactional
    public MenuItemResponse addMenuItem(Long restaurantId, MenuItemRequest request, AuthenticatedUser caller) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        requireOwnerOrAdmin(restaurant, caller);

        MenuItem item = new MenuItem(request.name().trim(), request.category(), request.price(),
                request.vegetarian(), restaurant);
        item.setDescription(request.description());
        item.setAvailable(request.available() == null || request.available());

        return MenuItemResponse.from(menuItemRepository.save(item));
    }

    @Transactional
    public MenuItemResponse updateMenuItem(Long restaurantId, Long itemId, MenuItemRequest request,
                                           AuthenticatedUser caller) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        requireOwnerOrAdmin(restaurant, caller);
        MenuItem item = menuItemRepository.findByIdAndRestaurantId(itemId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Menu item " + itemId + " not found for restaurant " + restaurantId));

        item.setName(request.name().trim());
        item.setDescription(request.description());
        item.setCategory(request.category());
        item.setPrice(request.price());
        item.setVegetarian(request.vegetarian());
        if (request.available() != null) {
            item.setAvailable(request.available());
        }

        return MenuItemResponse.from(menuItemRepository.save(item));
    }

    @Transactional
    public void deleteMenuItem(Long restaurantId, Long itemId, AuthenticatedUser caller) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        requireOwnerOrAdmin(restaurant, caller);
        MenuItem item = menuItemRepository.findByIdAndRestaurantId(itemId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Menu item " + itemId + " not found for restaurant " + restaurantId));
        menuItemRepository.delete(item);
    }

    /** Lists only the restaurants assigned to the authenticated owner. */
    @Transactional(readOnly = true)
    public List<RestaurantSummary> restaurantsForOwner(AuthenticatedUser caller) {
        requireRole(caller, "RESTAURANT_OWNER");
        return restaurantRepository.findByOwnerUserIdOrderByIdAsc(caller.userId()).stream()
                .map(restaurant -> RestaurantSummary.of(restaurant,
                        menuItemRepository.countByRestaurantId(restaurant.getId())))
                .toList();
    }

    /** ADMIN-only assignment of an Auth Service user id to a restaurant. */
    @Transactional
    public RestaurantOwnerAssignmentResponse assignOwner(Long restaurantId,
                                                         RestaurantOwnerAssignmentRequest request,
                                                         AuthenticatedUser caller) {
        requireRole(caller, "ADMIN");
        Restaurant restaurant = requireRestaurant(restaurantId);
        restaurant.setOwnerUserId(request.ownerUserId());
        Restaurant saved = restaurantRepository.save(restaurant);
        return new RestaurantOwnerAssignmentResponse(saved.getId(), saved.getOwnerUserId());
    }

    /** Returns success only when the JWT caller owns the restaurant or is an ADMIN. */
    @Transactional(readOnly = true)
    public OwnershipCheckResponse checkOwnership(Long restaurantId, AuthenticatedUser caller) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        requireOwnerOrAdmin(restaurant, caller);
        return new OwnershipCheckResponse(restaurantId, true);
    }

    private void requireOwnerOrAdmin(Restaurant restaurant, AuthenticatedUser caller) {
        if (caller != null && "ADMIN".equals(caller.role())) {
            return;
        }
        if (caller == null || !"RESTAURANT_OWNER".equals(caller.role())
                || caller.userId() == null || !caller.userId().equals(restaurant.getOwnerUserId())) {
            throw new RestaurantAccessDeniedException("You are not authorized to manage this restaurant.");
        }
    }

    private void requireRole(AuthenticatedUser caller, String requiredRole) {
        if (caller == null || !requiredRole.equals(caller.role())) {
            throw new RestaurantAccessDeniedException("This endpoint requires the " + requiredRole + " role.");
        }
    }

    private Restaurant requireRestaurant(Long restaurantId) {
        return restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id " + restaurantId));
    }
}
