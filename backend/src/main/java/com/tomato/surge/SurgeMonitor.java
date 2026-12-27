package com.tomato.surge;

import com.tomato.common.GeoPoint;
import com.tomato.config.AppProperties;
import com.tomato.location.LocationStore;
import com.tomato.rider.RiderRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Compares waiting orders with free riders around each restaurant.
 *
 * <p>The result is worked out every few seconds and kept in memory, because it is read for every ETA.
 */
@Component
public class SurgeMonitor {

    private record Demand(Long restaurantId, String name, GeoPoint location, long waiting) {
    }

    private final JdbcClient jdbc;
    private final LocationStore locations;
    private final RiderRepository riders;
    private final double radiusKm;

    /** By restaurant id. Restaurants that are not busy are left out. */
    private volatile Map<Long, BusyArea> busyAreas = Map.of();

    public SurgeMonitor(JdbcClient jdbc, LocationStore locations, RiderRepository riders, AppProperties properties) {
        this.jdbc = jdbc;
        this.locations = locations;
        this.riders = riders;
        this.radiusKm = properties.dispatch().radiusKm();
    }

    public SurgeLevel levelAt(Long restaurantId) {
        BusyArea area = busyAreas.get(restaurantId);
        return area == null ? SurgeLevel.NORMAL : area.level();
    }

    public Collection<BusyArea> findBusyAreas() {
        return busyAreas.values();
    }

    @Scheduled(fixedDelayString = "${app.dispatch.surge-refresh}")
    public void refresh() {
        List<Demand> demand = findDemand();
        busyAreas = demand.stream()
                .map(restaurant -> measure(restaurant, demand))
                .filter(area -> area.level() != SurgeLevel.NORMAL)
                .collect(Collectors.toUnmodifiableMap(BusyArea::restaurantId, Function.identity()));
    }

    private BusyArea measure(Demand restaurant, List<Demand> all) {
        // Nearby restaurants count too, because they compete for the same riders.
        long waiting = all.stream()
                .filter(other -> other.location().distanceKmTo(restaurant.location()) <= radiusKm)
                .mapToLong(Demand::waiting)
                .sum();
        List<Long> nearbyRiders = locations.findOnlineNear(restaurant.location(), radiusKm);
        long free = nearbyRiders.isEmpty() ? 0 : riders.findIdsWithFreeSlot(nearbyRiders).size();
        return new BusyArea(restaurant.restaurantId(), restaurant.name(), restaurant.location(),
                SurgeLevel.of(waiting, free), waiting, free);
    }

    /** Orders that are ready but have no rider, and are not being offered to one. */
    private List<Demand> findDemand() {
        return jdbc.sql("""
                        SELECT r.id, r.name, r.lat, r.lng, COUNT(*) AS waiting
                        FROM orders o JOIN restaurants r ON r.id = o.restaurant_id
                        WHERE o.status = 'READY' AND o.rider_id IS NULL
                          AND NOT EXISTS (SELECT 1 FROM offers f WHERE f.live_order_id = o.id)
                        GROUP BY r.id
                        """)
                .query((row, number) -> new Demand(row.getLong("id"), row.getString("name"),
                        new GeoPoint(row.getDouble("lat"), row.getDouble("lng")), row.getLong("waiting")))
                .list();
    }
}
