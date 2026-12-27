package com.tomato.tracking;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.common.GeoPoint;
import com.tomato.location.LocationStore;
import com.tomato.order.Order;
import com.tomato.order.OrderAccess;
import com.tomato.order.OrderRepository;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.surge.SurgeMonitor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/** Reads the current state of an order for tracking. */
@Service
public class TrackingService {

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final LocationStore locations;
    private final EtaCalculator etaCalculator;
    private final SurgeMonitor surge;
    private final OrderAccess access;

    public TrackingService(OrderRepository orders, RestaurantRepository restaurants, LocationStore locations,
                           EtaCalculator etaCalculator, SurgeMonitor surge, OrderAccess access) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.locations = locations;
        this.etaCalculator = etaCalculator;
        this.surge = surge;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public void checkCanTrack(CurrentUser user, Long orderId) {
        access.checkCanView(user, find(orderId));
    }

    @Transactional(readOnly = true)
    public TrackingUpdate currentState(Long orderId) {
        Order order = find(orderId);
        GeoPoint restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow().getLocation();
        GeoPoint rider = order.getRiderId() == null ? null : locations.find(order.getRiderId()).orElse(null);
        Instant now = Instant.now();
        Duration left = etaCalculator
                .timeLeft(order, restaurant, rider, surge.levelAt(order.getRestaurantId()), now).orElse(null);

        return new TrackingUpdate(orderId, order.getStatus(), order.getRiderId(),
                left == null ? null : rider, // once finished, where the rider goes is private
                left == null ? null : (long) Math.ceil(left.toSeconds() / 60.0),
                left == null ? null : left.toSeconds(),
                now);
    }

    private Order find(Long orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order " + orderId + " does not exist"));
    }
}
