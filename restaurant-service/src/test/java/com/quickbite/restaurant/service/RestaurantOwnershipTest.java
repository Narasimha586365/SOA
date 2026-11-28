package com.quickbite.restaurant.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.quickbite.restaurant.dto.MenuItemRequest;
import com.quickbite.restaurant.dto.RestaurantOwnerAssignmentRequest;
import com.quickbite.restaurant.entity.MenuCategory;
import com.quickbite.restaurant.entity.MenuItem;
import com.quickbite.restaurant.entity.Restaurant;
import com.quickbite.restaurant.exception.RestaurantAccessDeniedException;
import com.quickbite.restaurant.repository.MenuItemRepository;
import com.quickbite.restaurant.repository.RestaurantRepository;
import com.quickbite.restaurant.security.AuthenticatedUser;

class RestaurantOwnershipTest {

    private final Map<Long, Restaurant> restaurants = new HashMap<>();
    private final Map<Long, MenuItem> menuItems = new HashMap<>();
    private RestaurantService service;

    @BeforeEach
    void setUp() {
        Restaurant assigned = new Restaurant("Assigned Restaurant", "Indian");
        assigned.setId(10L);
        assigned.setOwnerUserId(101L);
        restaurants.put(10L, assigned);

        Restaurant unassigned = new Restaurant("Unassigned Restaurant", "Italian");
        unassigned.setId(20L);
        restaurants.put(20L, unassigned);

        MenuItem existing = new MenuItem("Soup", MenuCategory.STARTER, new BigDecimal("8.50"), true, assigned);
        existing.setId(501L);
        menuItems.put(501L, existing);

        service = new RestaurantService(restaurantRepository(), menuItemRepository());
    }

    @Test
    void ownerCanListOnlyAssignedRestaurantsAndPassOwnershipCheck() {
        var owner = owner(101L);

        assertEquals(List.of(10L), service.restaurantsForOwner(owner).stream()
                .map(summary -> summary.id()).toList());
        assertEquals(true, service.checkOwnership(10L, owner).authorized());
        assertThrows(RestaurantAccessDeniedException.class, () -> service.checkOwnership(20L, owner));
    }

    @Test
    void assignedOwnerCanCreateUpdateAndDeleteMenuItems() {
        var owner = owner(101L);
        MenuItemRequest request = request("Rice", "9.25");

        var created = service.addMenuItem(10L, request, owner);
        assertEquals("Rice", created.name());

        var updated = service.updateMenuItem(10L, created.id(), request("Rice Bowl", "10.00"), owner);
        assertEquals("Rice Bowl", updated.name());

        service.deleteMenuItem(10L, created.id(), owner);
        assertEquals(false, menuItems.containsKey(created.id()));
    }

    @Test
    void customerAndDifferentOwnerCannotCreateUpdateOrDeleteMenus() {
        var customer = new AuthenticatedUser(501L, "customer@example.test", "Customer", "USER");
        var otherOwner = owner(202L);
        MenuItemRequest request = request("Rice", "9.25");

        assertThrows(RestaurantAccessDeniedException.class, () -> service.addMenuItem(10L, request, customer));
        assertThrows(RestaurantAccessDeniedException.class, () -> service.updateMenuItem(10L, 501L, request, customer));
        assertThrows(RestaurantAccessDeniedException.class, () -> service.deleteMenuItem(10L, 501L, customer));
        assertThrows(RestaurantAccessDeniedException.class, () -> service.addMenuItem(10L, request, otherOwner));
        assertThrows(RestaurantAccessDeniedException.class, () -> service.updateMenuItem(10L, 501L, request, otherOwner));
        assertThrows(RestaurantAccessDeniedException.class, () -> service.deleteMenuItem(10L, 501L, otherOwner));
    }

    @Test
    void adminCanManageAnyRestaurantAndAssignOwner() {
        var admin = new AuthenticatedUser(1L, "admin@example.test", "Admin", "ADMIN");

        assertEquals("Rice", service.addMenuItem(20L, request("Rice", "9.25"), admin).name());
        var assignment = service.assignOwner(20L, new RestaurantOwnerAssignmentRequest(303L), admin);

        assertEquals(20L, assignment.restaurantId());
        assertEquals(303L, assignment.ownerUserId());
    }

    @Test
    void onlyAdminCanAssignOwner() {
        assertThrows(RestaurantAccessDeniedException.class, () -> service.assignOwner(10L,
                new RestaurantOwnerAssignmentRequest(303L), owner(101L)));
    }

    private static AuthenticatedUser owner(Long id) {
        return new AuthenticatedUser(id, "owner@example.test", "Owner", "RESTAURANT_OWNER");
    }

    private static MenuItemRequest request(String name, String price) {
        return new MenuItemRequest(name, null, MenuCategory.MAIN_COURSE, new BigDecimal(price), true, true);
    }

    private RestaurantRepository restaurantRepository() {
        AtomicLong ids = new AtomicLong(100);
        return (RestaurantRepository) Proxy.newProxyInstance(RestaurantRepository.class.getClassLoader(),
                new Class<?>[]{RestaurantRepository.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(restaurants.get(args[0]));
                    case "findByOwnerUserIdOrderByIdAsc" -> restaurants.values().stream()
                            .filter(restaurant -> args[0].equals(restaurant.getOwnerUserId()))
                            .sorted((left, right) -> left.getId().compareTo(right.getId())).toList();
                    case "save" -> {
                        Restaurant restaurant = (Restaurant) args[0];
                        if (restaurant.getId() == null) restaurant.setId(ids.incrementAndGet());
                        restaurants.put(restaurant.getId(), restaurant);
                        yield restaurant;
                    }
                    case "toString" -> "InMemoryRestaurantRepository";
                    default -> throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                });
    }

    private MenuItemRepository menuItemRepository() {
        AtomicLong ids = new AtomicLong(1000);
        return (MenuItemRepository) Proxy.newProxyInstance(MenuItemRepository.class.getClassLoader(),
                new Class<?>[]{MenuItemRepository.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "countByRestaurantId" -> menuItems.values().stream()
                            .filter(item -> args[0].equals(item.getRestaurant().getId())).count();
                    case "save" -> {
                        MenuItem item = (MenuItem) args[0];
                        if (item.getId() == null) item.setId(ids.incrementAndGet());
                        menuItems.put(item.getId(), item);
                        yield item;
                    }
                    case "findByIdAndRestaurantId" -> menuItems.values().stream()
                            .filter(item -> args[0].equals(item.getId())
                                    && args[1].equals(item.getRestaurant().getId())).findFirst();
                    case "delete" -> {
                        menuItems.remove(((MenuItem) args[0]).getId());
                        yield null;
                    }
                    case "toString" -> "InMemoryMenuItemRepository";
                    default -> throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                });
    }
}
