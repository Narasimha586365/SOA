package com.quickbite.order.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import com.quickbite.order.client.PaymentClient;
import com.quickbite.order.client.RestaurantClient;
import com.quickbite.order.client.RestaurantClientResponse;
import com.quickbite.order.client.RestaurantOwnershipResponse;
import com.quickbite.order.dto.PaymentResponse;
import com.quickbite.order.entity.Order;
import com.quickbite.order.entity.OrderStatus;
import com.quickbite.order.entity.PaymentMethod;
import com.quickbite.order.repository.OrderRepository;
import com.quickbite.order.security.AuthenticatedUser;

class OrderAuthorizationTest {

    private final Map<Long, Order> orders = new HashMap<>();
    private final Map<Long, Boolean> restaurantAccess = new HashMap<>();
    private OrderService service;
    private int paymentCalls;

    @BeforeEach
    void setUp() {
        Order customerOrder = order(1L, 11L, 51L, "ORD-10001", OrderStatus.PAYMENT_PENDING);
        orders.put(customerOrder.getId(), customerOrder);
        Order otherOrder = order(2L, 22L, 52L, "ORD-10002", OrderStatus.PAID);
        orders.put(otherOrder.getId(), otherOrder);
        restaurantAccess.put(51L, true);

        PaymentClient paymentClient = (PaymentClient) Proxy.newProxyInstance(PaymentClient.class.getClassLoader(),
                new Class<?>[]{PaymentClient.class}, (proxy, method, args) -> {
                    if (method.getName().equals("processPayment")) {
                        paymentCalls++;
                        var request = (com.quickbite.order.dto.PaymentRequest) args[0];
                        return new PaymentResponse("PAY-10001", request.orderId(), request.userId(), request.amount(),
                                request.method(), "SUCCESS", "TXN-TEST", "ok", Instant.now());
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        RestaurantClient restaurantClient = (RestaurantClient) Proxy.newProxyInstance(
                RestaurantClient.class.getClassLoader(), new Class<?>[]{RestaurantClient.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "checkOwnership" -> new RestaurantOwnershipResponse((Long) args[0],
                            Boolean.TRUE.equals(restaurantAccess.get(args[0])));
                    case "getRestaurant" -> new RestaurantClientResponse((Long) args[0], "Test Restaurant", "Indian", "Test City");
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        service = new OrderService(orderRepository(), paymentClient, restaurantClient);
    }

    @Test
    void allOrdersAreAdminOnly() {
        assertThrows(AccessDeniedException.class, () -> service.allOrders(user(11L)));
        assertEquals(2, service.allOrders(admin()).size());
    }

    @Test
    void customerReadsOnlyOwnOrdersAndOwnerReadsAssignedRestaurantOrders() {
        assertEquals("ORD-10001", service.getOrder("1", user(11L)).orderCode());
        assertThrows(AccessDeniedException.class, () -> service.getOrder("2", user(11L)));

        assertThrows(AccessDeniedException.class, () -> service.getOrder("2", owner(700L)));
        restaurantAccess.put(52L, true);
        assertEquals("ORD-10002", service.getOrder("2", owner(700L)).orderCode());
        restaurantAccess.put(52L, false);
        assertThrows(AccessDeniedException.class, () -> service.getOrder("2", owner(701L)));
    }

    @Test
    void ownerRestaurantListChecksAssignmentBeforeQuerying() {
        assertEquals(1, service.ordersOfRestaurant(51L, owner(700L)).size());
        assertThrows(AccessDeniedException.class, () -> service.ordersOfRestaurant(52L, owner(700L)));
        assertEquals(1, service.ordersOfRestaurant(52L, admin()).size());
        assertThrows(AccessDeniedException.class, () -> service.ordersOfRestaurant(51L, user(11L)));
    }

    @Test
    void ownerStatusDecisionUsesRestaurantIdStoredOnOrderAndAllowsOnlyAcceptOrReject() {
        orders.get(1L).setStatus(OrderStatus.PAID);
        assertEquals(OrderStatus.ACCEPTED.name(), service.updateStatus("1", OrderStatus.ACCEPTED, owner(700L)).status());
        assertThrows(AccessDeniedException.class,
                () -> service.updateStatus("2", OrderStatus.REJECTED, owner(700L)));
        assertThrows(AccessDeniedException.class,
                () -> service.updateStatus("1", OrderStatus.CONFIRMED, owner(700L)));
        assertThrows(AccessDeniedException.class,
                () -> service.updateStatus("1", OrderStatus.REJECTED, user(11L)));
        assertEquals(OrderStatus.REJECTED.name(), service.updateStatus("2", OrderStatus.REJECTED, admin()).status());
    }

    @Test
    void paymentRetryRemainsAvailableOnlyToOrderCustomerOrAdmin() {
        assertThrows(AccessDeniedException.class, () -> service.payOrder("1", user(22L)));
        assertEquals(0, paymentCalls);

        assertEquals(OrderStatus.PAID.name(), service.payOrder("1", user(11L)).status());
        assertEquals(1, paymentCalls);
        orders.get(2L).setStatus(OrderStatus.PAYMENT_PENDING);
        assertEquals(OrderStatus.PAID.name(), service.payOrder("2", admin()).status());
        assertEquals(2, paymentCalls);
    }

    @Test
    void userOrderListRemainsScopedToCaller() {
        assertEquals(1, service.ordersOfUser(11L, user(11L)).size());
        assertThrows(AccessDeniedException.class, () -> service.ordersOfUser(22L, user(11L)));
        assertEquals(1, service.ordersOfUser(22L, admin()).size());
    }

    private static Order order(Long id, Long userId, Long restaurantId, String code, OrderStatus status) {
        Order order = new Order();
        order.setId(id);
        order.setUserId(userId);
        order.setRestaurantId(restaurantId);
        order.setOrderCode(code);
        order.setCustomerName("Customer");
        order.setRestaurantName("Test Restaurant");
        order.setDeliveryAddress("12 Test Street, Test City");
        order.setPaymentMethod(PaymentMethod.CARD);
        order.setPaymentId("PAY-10001");
        order.setTotalAmount(new BigDecimal("100.00"));
        order.setStatus(status);
        return order;
    }

    private static AuthenticatedUser user(Long id) {
        return new AuthenticatedUser(id, "customer@example.test", "Customer", "USER");
    }

    private static AuthenticatedUser owner(Long id) {
        return new AuthenticatedUser(id, "owner@example.test", "Owner", "RESTAURANT_OWNER");
    }

    private static AuthenticatedUser admin() {
        return new AuthenticatedUser(1L, "admin@example.test", "Admin", "ADMIN");
    }

    private OrderRepository orderRepository() {
        AtomicLong ids = new AtomicLong(10);
        return (OrderRepository) Proxy.newProxyInstance(OrderRepository.class.getClassLoader(),
                new Class<?>[]{OrderRepository.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(orders.get(args[0]));
                    case "findByOrderCodeIgnoreCase" -> orders.values().stream()
                            .filter(order -> order.getOrderCode().equalsIgnoreCase((String) args[0])).findFirst();
                    case "findByUserIdOrderByCreatedAtDesc" -> orders.values().stream()
                            .filter(order -> args[0].equals(order.getUserId())).toList();
                    case "findAllByOrderByCreatedAtDesc" -> List.copyOf(orders.values());
                    case "findByRestaurantIdOrderByCreatedAtDesc" -> orders.values().stream()
                            .filter(order -> args[0].equals(order.getRestaurantId())).toList();
                    case "save" -> {
                        Order order = (Order) args[0];
                        if (order.getId() == null) order.setId(ids.incrementAndGet());
                        orders.put(order.getId(), order);
                        yield order;
                    }
                    case "toString" -> "InMemoryOrderRepository";
                    default -> throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                });
    }
}
