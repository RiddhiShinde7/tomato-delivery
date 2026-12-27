package com.tomato.order;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.order.OrderDtos.CreateOrderRequest;
import com.tomato.order.OrderDtos.OrderList;
import com.tomato.order.OrderDtos.OrderResponse;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final OrderAccess access;
    private final ApplicationEventPublisher events;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, OrderAccess access,
                        ApplicationEventPublisher events) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.access = access;
        this.events = events;
    }

    @Transactional
    public OrderResponse create(Long customerId, String idempotencyKey, String requestHash,
                                CreateOrderRequest request) {
        Restaurant restaurant = restaurants.findById(request.restaurantId()).orElseThrow(() ->
                ApiException.notFound("Restaurant " + request.restaurantId() + " does not exist"));
        List<OrderItem> items = request.items().stream()
                .map(item -> new OrderItem(item.name(), item.quantity(), item.price()))
                .toList();
        Order order = new Order(customerId, request.restaurantId(), items, request.dropoff(),
                idempotencyKey, requestHash);
        return OrderResponse.from(orders.saveAndFlush(order), restaurant);
    }

    /** Finds the order already created with this key, if there is one. */
    @Transactional(readOnly = true)
    public Optional<OrderResponse> findExisting(Long customerId, String idempotencyKey, String requestHash) {
        Optional<Order> existing = orders.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent() && !existing.get().getRequestHash().equals(requestHash)) {
            throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was already used for a different order");
        }
        return existing.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(CurrentUser user, Long orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> orderNotFound(orderId));
        access.checkCanView(user, order);
        return toResponse(order);
    }

    /** The user's 50 newest orders. What counts as theirs depends on their role. */
    @Transactional(readOnly = true)
    public OrderList list(CurrentUser user) {
        List<Order> found = switch (user.role()) {
            case CUSTOMER -> orders.findTop50ByCustomerIdOrderByIdDesc(user.id());
            case RESTAURANT -> orders.findTop50ByRestaurantIdOrderByIdDesc(user.id());
            case RIDER -> orders.findTop50ByRiderIdOrderByIdDesc(user.id());
            case ADMIN -> orders.findTop50ByOrderByIdDesc();
        };
        Map<Long, Restaurant> restaurantsById = restaurants
                .findAllById(found.stream().map(Order::getRestaurantId).distinct().toList()).stream()
                .collect(Collectors.toMap(Restaurant::getId, Function.identity()));
        return new OrderList(found.stream()
                .map(order -> OrderResponse.from(order, restaurantsById.get(order.getRestaurantId())))
                .toList());
    }

    @Transactional
    public OrderResponse changeStatus(CurrentUser user, Long orderId, OrderStatus next) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow(() -> orderNotFound(orderId));
        access.checkCanView(user, order);
        // An impossible step is a 409 for everyone; a possible step by the wrong role is a 403.
        if (order.getStatus().canMoveTo(next)) {
            access.checkCanMoveTo(user, order, next);
        }
        if (next == OrderStatus.CANCELLED) {
            order.cancel(user.role());
        } else {
            order.moveTo(next);
        }
        events.publishEvent(new OrderStatusChanged(order.getId(), next));
        return toResponse(order);
    }

    private OrderResponse toResponse(Order order) {
        return OrderResponse.from(order, restaurants.findById(order.getRestaurantId()).orElseThrow());
    }

    private ApiException orderNotFound(Long orderId) {
        return ApiException.notFound("Order " + orderId + " does not exist");
    }
}
