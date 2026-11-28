package com.quickbite.order.service;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import feign.FeignException;

import com.quickbite.order.client.PaymentClient;
import com.quickbite.order.client.RestaurantClient;
import com.quickbite.order.client.RestaurantClientResponse;
import com.quickbite.order.client.RestaurantOwnershipResponse;
import com.quickbite.order.dto.OrderResponse;
import com.quickbite.order.dto.PaymentRequest;
import com.quickbite.order.dto.PaymentResponse;
import com.quickbite.order.dto.PlaceOrderRequest;
import com.quickbite.order.entity.Order;
import com.quickbite.order.entity.OrderItem;
import com.quickbite.order.entity.OrderStatus;
import com.quickbite.order.entity.PaymentMethod;
import com.quickbite.order.exception.InvalidOrderStateException;
import com.quickbite.order.exception.ResourceNotFoundException;
import com.quickbite.order.repository.OrderRepository;
import com.quickbite.order.security.AuthenticatedUser;

/**
 * Order orchestration. This is the class that demonstrates inter-service communication:
 * RESTAURANT-SERVICE and PAYMENT-SERVICE are resolved through Eureka (no hardcoded URLs).
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.PENDING, EnumSet.of(OrderStatus.PAID, OrderStatus.ACCEPTED, OrderStatus.REJECTED,
                    OrderStatus.PAYMENT_PENDING, OrderStatus.CONFIRMED),
            OrderStatus.PAYMENT_PENDING, EnumSet.of(OrderStatus.PAID, OrderStatus.REJECTED),
            OrderStatus.PAID, EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.CONFIRMED, OrderStatus.REJECTED),
            OrderStatus.ACCEPTED, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.REJECTED),
            OrderStatus.CONFIRMED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.REJECTED, EnumSet.noneOf(OrderStatus.class));

    private final OrderRepository orderRepository;
    private final PaymentClient paymentClient;
    private final RestaurantClient restaurantClient;

    public OrderService(OrderRepository orderRepository,
                        PaymentClient paymentClient,
                        RestaurantClient restaurantClient) {
        this.orderRepository = orderRepository;
        this.paymentClient = paymentClient;
        this.restaurantClient = restaurantClient;
    }

    /**
     * Places an order: save as PENDING -> call PAYMENT-SERVICE -> update the status.
     * Cash on delivery orders skip the payment call and are confirmed immediately.
     */
    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request, AuthenticatedUser customer) {
        Order order = new Order();
        order.setUserId(customer.userId());
        order.setCustomerName(customer.name());
        order.setRestaurantId(request.restaurantId());
        order.setRestaurantName(resolveRestaurantName(request));
        order.setDeliveryAddress(request.deliveryAddress().trim());
        order.setPaymentMethod(request.paymentMethod());
        order.setStatus(OrderStatus.PENDING);

        request.items().forEach(item -> order.addItem(
                new OrderItem(item.menuItemId(), item.name().trim(), item.price(), item.quantity())));
        order.recalculateTotal();

        Order saved = orderRepository.save(order);
        saved.setOrderCode(orderCode(saved.getId()));
        log.info("Order {} created for user {} - total {} INR, payment mode {}",
                saved.getOrderCode(), saved.getUserId(), saved.getTotalAmount(), saved.getPaymentMethod());

        if (saved.getPaymentMethod() == PaymentMethod.COD) {
            saved.setStatus(OrderStatus.CONFIRMED);
            saved.setUpdatedAt(Instant.now());
            return OrderResponse.from(orderRepository.save(saved));
        }
        return chargeCustomer(saved);
    }

    /** Retries the payment of an order that is still waiting for payment. */
    @Transactional
    public OrderResponse payOrder(String idOrCode, AuthenticatedUser caller) {
        Order order = requireOrder(idOrCode);
        requireCustomerOrAdmin(order, caller);
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING && order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderStateException("Order " + order.getOrderCode() + " is already "
                    + order.getStatus() + " and cannot be paid again");
        }
        return chargeCustomer(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String idOrCode, AuthenticatedUser caller) {
        Order order = requireOrder(idOrCode);
        requireOrderReadAccess(order, caller);
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> ordersOfUser(Long userId, AuthenticatedUser caller) {
        boolean isAdmin = isAdmin(caller);
        if (!isAdmin && (caller == null || caller.userId() == null || !userId.equals(caller.userId()))) {
            throw new AccessDeniedException("You can only view your own orders");
        }
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> allOrders(AuthenticatedUser caller) {
        requireAdmin(caller);
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> ordersOfRestaurant(Long restaurantId, AuthenticatedUser caller) {
        if (!isAdmin(caller)) {
            requireRole(caller, "RESTAURANT_OWNER");
            requireRestaurantOwnership(restaurantId);
        }
        return orderRepository.findByRestaurantIdOrderByCreatedAtDesc(restaurantId).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional
    public OrderResponse updateStatus(String idOrCode, OrderStatus target, AuthenticatedUser caller) {
        Order order = requireOrder(idOrCode);
        if (!isAdmin(caller)) {
            requireRole(caller, "RESTAURANT_OWNER");
            if (target != OrderStatus.ACCEPTED && target != OrderStatus.REJECTED) {
                throw new AccessDeniedException("Restaurant owners may only accept or reject orders");
            }
            requireRestaurantOwnership(order.getRestaurantId());
        }
        if (order.getStatus() == target) {
            return OrderResponse.from(order);
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(order.getStatus(), Set.of()).contains(target)) {
            throw new InvalidOrderStateException(order.getStatus(), target);
        }
        order.setStatus(target);
        order.setUpdatedAt(Instant.now());
        log.info("Order {} status changed to {}", order.getOrderCode(), target);
        return OrderResponse.from(orderRepository.save(order));
    }

    // ------------------------------------------------------------------ internals

    private OrderResponse chargeCustomer(Order order) {
        try {
            PaymentRequest paymentRequest = PaymentRequest.of(order.getOrderCode(), order.getUserId(),
                    order.getTotalAmount(), order.getPaymentMethod().name());
            PaymentResponse payment = paymentClient.processPayment(paymentRequest);

            order.setPaymentId(payment.paymentId());
            if ("SUCCESS".equalsIgnoreCase(payment.status())) {
                order.setStatus(OrderStatus.PAID);
                log.info("Order {} paid successfully with payment {}", order.getOrderCode(), payment.paymentId());
            } else {
                order.setStatus(OrderStatus.PAYMENT_PENDING);
                log.warn("Payment {} for order {} returned status {}",
                        payment.paymentId(), order.getOrderCode(), payment.status());
            }
        } catch (Exception ex) {
            // Graceful degradation: the order is kept and the customer can retry the payment.
            order.setStatus(OrderStatus.PAYMENT_PENDING);
            log.error("PAYMENT-SERVICE could not be reached for order {}: {}",
                    order.getOrderCode(), ex.getMessage());
        }
        order.setUpdatedAt(Instant.now());
        return OrderResponse.from(orderRepository.save(order));
    }

    private String resolveRestaurantName(PlaceOrderRequest request) {
        try {
            RestaurantClientResponse restaurant = restaurantClient.getRestaurant(request.restaurantId());
            if (restaurant != null && restaurant.name() != null && !restaurant.name().isBlank()) {
                log.info("Resolved restaurant {} through Eureka -> '{}'",
                        request.restaurantId(), restaurant.name());
                return restaurant.name();
            }
        } catch (Exception ex) {
            log.warn("RESTAURANT-SERVICE lookup for id {} failed ({}). Using the name sent by the client.",
                    request.restaurantId(), ex.getMessage());
        }
        String fallback = request.restaurantName();
        return (fallback == null || fallback.isBlank())
                ? "Restaurant #" + request.restaurantId()
                : fallback.trim();
    }

    private void requireOrderReadAccess(Order order, AuthenticatedUser caller) {
        if (isAdmin(caller) || (caller != null && caller.userId() != null
                && caller.userId().equals(order.getUserId()))) {
            return;
        }
        if (caller != null && "RESTAURANT_OWNER".equalsIgnoreCase(caller.role())) {
            requireRestaurantOwnership(order.getRestaurantId());
            return;
        }
        throw new AccessDeniedException("You are not authorized to view this order");
    }

    private void requireCustomerOrAdmin(Order order, AuthenticatedUser caller) {
        if (isAdmin(caller) || (caller != null && caller.userId() != null
                && caller.userId().equals(order.getUserId()))) {
            return;
        }
        throw new AccessDeniedException("You can only pay for your own orders");
    }

    private void requireRestaurantOwnership(Long restaurantId) {
        try {
            RestaurantOwnershipResponse response = restaurantClient.checkOwnership(restaurantId);
            if (response == null || !restaurantId.equals(response.restaurantId()) || !response.authorized()) {
                throw new AccessDeniedException("You are not authorized for this restaurant's orders");
            }
        } catch (FeignException.Forbidden ex) {
            throw new AccessDeniedException("You are not authorized for this restaurant's orders", ex);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Restaurant not found with id " + restaurantId);
        }
    }

    private void requireAdmin(AuthenticatedUser caller) {
        if (!isAdmin(caller)) {
            throw new AccessDeniedException("Only administrators may list all orders");
        }
    }

    private void requireRole(AuthenticatedUser caller, String requiredRole) {
        if (caller == null || !requiredRole.equalsIgnoreCase(caller.role())) {
            throw new AccessDeniedException("This operation requires the " + requiredRole + " role");
        }
    }

    private boolean isAdmin(AuthenticatedUser caller) {
        return caller != null && "ADMIN".equalsIgnoreCase(caller.role());
    }

    private Order requireOrder(String idOrCode) {
        if (idOrCode == null || idOrCode.isBlank()) {
            throw new ResourceNotFoundException("Order id is required");
        }
        String value = idOrCode.trim();
        if (value.matches("\\d+")) {
            return orderRepository.findById(Long.valueOf(value))
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + value));
        }
        return orderRepository.findByOrderCodeIgnoreCase(value)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with code " + value));
    }

    /** ORD-10001, ORD-10002 ... derived from the database id. */
    private String orderCode(Long id) {
        return String.format("ORD-%05d", 10_000L + (id == null ? 0L : id));
    }
}
