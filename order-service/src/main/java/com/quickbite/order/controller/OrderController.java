package com.quickbite.order.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.quickbite.order.dto.OrderResponse;
import com.quickbite.order.dto.PlaceOrderRequest;
import com.quickbite.order.dto.StatusUpdateRequest;
import com.quickbite.order.security.AuthenticatedUser;
import com.quickbite.order.service.OrderService;

/**
 * Order REST API, reachable through the API gateway at
 * {@code http://localhost:8080/api/orders}. All endpoints require a valid JWT.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * POST /api/orders - places an order for the logged-in customer and triggers the payment.
     * The {@code userId} always comes from the JWT.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(@Valid @RequestBody PlaceOrderRequest request,
                                    @AuthenticationPrincipal AuthenticatedUser customer) {
        return orderService.placeOrder(request, customer);
    }

    /** GET /api/orders - all orders (useful for the demo / admin view). */
    @GetMapping
    public List<OrderResponse> allOrders(@AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.allOrders(caller);
    }

    /** GET /api/orders/{id} - accepts the database id (1) or the order code (ORD-10001). */
    @GetMapping("/{id}")
    public OrderResponse getOrder(@PathVariable("id") String id,
                                  @AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.getOrder(id, caller);
    }

    /** GET /api/orders/user/{userId} - orders of one customer. */
    @GetMapping("/user/{userId}")
    public List<OrderResponse> ordersOfUser(@PathVariable("userId") Long userId,
                                            @AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.ordersOfUser(userId, caller);
    }

    /** GET /api/orders/restaurant/{restaurantId} - assigned owner's incoming orders. */
    @GetMapping("/restaurant/{restaurantId}")
    public List<OrderResponse> ordersOfRestaurant(@PathVariable Long restaurantId,
                                                 @AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.ordersOfRestaurant(restaurantId, caller);
    }

    /** PUT /api/orders/{id}/status - restaurant / admin action: ACCEPTED, REJECTED, CONFIRMED ... */
    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable("id") String id,
                                      @Valid @RequestBody StatusUpdateRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.updateStatus(id, request.status(), caller);
    }

    /** POST /api/orders/{id}/pay - retry the payment for an order that is PAYMENT_PENDING. */
    @PostMapping("/{id}/pay")
    public OrderResponse payOrder(@PathVariable("id") String id,
                                  @AuthenticationPrincipal AuthenticatedUser caller) {
        return orderService.payOrder(id, caller);
    }
}
