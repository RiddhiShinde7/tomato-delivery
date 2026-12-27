package com.tomato.delay;

import com.tomato.common.ApiException;
import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DelayService {

    private static final List<OrderStatus> IN_PROGRESS =
            List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY, OrderStatus.PICKED_UP);

    public record LateOrder(Long orderId, OrderStatus status, DelayReason reason, long minutesLate) {
    }

    public record LateOrders(Map<DelayReason, Long> countByReason, List<LateOrder> orders) {
    }

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final DelayAnalyzer analyzer;

    public DelayService(OrderRepository orders, RestaurantRepository restaurants, DelayAnalyzer analyzer) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.analyzer = analyzer;
    }

    @Transactional(readOnly = true)
    public DelayReport report(Long orderId) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order " + orderId + " does not exist"));
        GeoPoint restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow().getLocation();
        return analyzer.analyze(order, restaurant, Instant.now());
    }

    /** The oldest 500 orders in progress, keeping only the late ones, latest first. */
    @Transactional(readOnly = true)
    public LateOrders findLateOrders() {
        List<Order> inProgress = orders.findTop500ByStatusInOrderById(IN_PROGRESS);
        Map<Long, GeoPoint> locations = restaurants
                .findAllById(inProgress.stream().map(Order::getRestaurantId).distinct().toList()).stream()
                .collect(Collectors.toMap(Restaurant::getId, Restaurant::getLocation));
        Instant now = Instant.now();

        List<LateOrder> late = inProgress.stream()
                .map(order -> {
                    DelayReport report = analyzer.analyze(order, locations.get(order.getRestaurantId()), now);
                    return new LateOrder(order.getId(), order.getStatus(), report.reason(), report.minutesLate());
                })
                .filter(order -> order.reason() != DelayReason.ON_TIME)
                .sorted(Comparator.comparing(LateOrder::minutesLate).reversed())
                .toList();
        return new LateOrders(late.stream().collect(Collectors.groupingBy(LateOrder::reason, Collectors.counting())),
                late);
    }
}
