package com.tomato.ops;

import com.tomato.common.GeoPoint;
import com.tomato.location.LocationStore;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderRepository.StatusCount;
import com.tomato.order.OrderStatus;
import com.tomato.rider.RiderRepository;
import com.tomato.surge.BusyArea;
import com.tomato.surge.SurgeMonitor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
public class OpsController {

    public record OnlineRider(Long id, GeoPoint location, int activeOrders, int capacity) {
    }

    /** @param ordersByStatus orders placed in the last 24 hours */
    public record Overview(Map<OrderStatus, Long> ordersByStatus, List<OnlineRider> onlineRiders,
                           Collection<BusyArea> busyAreas) {
    }

    private final OrderRepository orders;
    private final RiderRepository riders;
    private final LocationStore locations;
    private final SurgeMonitor surge;

    public OpsController(OrderRepository orders, RiderRepository riders, LocationStore locations,
                         SurgeMonitor surge) {
        this.orders = orders;
        this.riders = riders;
        this.locations = locations;
        this.surge = surge;
    }

    /** What the city looks like right now, for the operations map. */
    @GetMapping("/api/ops/overview")
    @PreAuthorize("hasRole('ADMIN')")
    public Overview overview() {
        Map<OrderStatus, Long> counts = orders.countByStatusSince(Instant.now().minus(Duration.ofHours(24))).stream()
                .collect(Collectors.toMap(StatusCount::getStatus, StatusCount::getTotal));
        Map<Long, GeoPoint> positions = locations.findAllOnline();
        List<OnlineRider> online = riders.findAllById(positions.keySet()).stream()
                .map(rider -> new OnlineRider(
                        rider.getId(), positions.get(rider.getId()), rider.getActiveOrders(), rider.getCapacity()))
                .toList();
        return new Overview(counts, online, surge.findBusyAreas());
    }
}
