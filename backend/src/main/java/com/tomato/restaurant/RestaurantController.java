package com.tomato.restaurant;

import com.tomato.common.GeoPoint;
import com.tomato.surge.SurgeLevel;
import com.tomato.surge.SurgeMonitor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class RestaurantController {

    /** @param extraMinutes how much longer deliveries take right now because riders are short */
    public record RestaurantSummary(Long id, String name, GeoPoint location, SurgeLevel surge, long extraMinutes) {
    }

    public record RestaurantList(List<RestaurantSummary> restaurants) {
    }

    private final RestaurantRepository restaurants;
    private final SurgeMonitor surge;

    public RestaurantController(RestaurantRepository restaurants, SurgeMonitor surge) {
        this.restaurants = restaurants;
        this.surge = surge;
    }

    @GetMapping("/api/restaurants")
    public RestaurantList list() {
        return new RestaurantList(restaurants.findAllRegistered().stream()
                .map(this::summarise)
                .toList());
    }

    private RestaurantSummary summarise(Restaurant restaurant) {
        SurgeLevel level = surge.levelAt(restaurant.getId());
        return new RestaurantSummary(restaurant.getId(), restaurant.getName(), restaurant.getLocation(),
                level, level.extraWait().toMinutes());
    }
}
