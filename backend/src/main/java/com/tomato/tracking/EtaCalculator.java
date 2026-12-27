package com.tomato.tracking;

import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.surge.SurgeLevel;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Estimates the time left until delivery by adding up the steps that are still to come. */
@Component
public class EtaCalculator {

    static final Duration COOKING = Duration.ofMinutes(20);
    static final Duration FINDING_A_RIDER = Duration.ofMinutes(5);
    static final Duration HANDOVER = Duration.ofMinutes(2);
    /** Never promise less than this while the order is on its way. */
    private static final Duration MINIMUM = Duration.ofMinutes(1);

    /**
     * @param rider the rider's position, or null if there is no rider or they are offline
     * @param surge how short of riders the restaurant's area is
     * @return empty when the order is delivered or cancelled
     */
    public Optional<Duration> timeLeft(Order order, GeoPoint restaurant, GeoPoint rider, SurgeLevel surge,
                                       Instant now) {
        Duration restaurantToCustomer = TravelTime.between(restaurant, order.getDropoff());
        Duration findingARider = FINDING_A_RIDER.plus(surge.extraWait());
        Duration left = switch (order.getStatus()) {
            case PLACED -> COOKING.plus(findingARider).plus(restaurantToCustomer);
            case ACCEPTED -> cookingLeft(order, now).plus(findingARider).plus(restaurantToCustomer);
            case READY -> reachRestaurant(order, restaurant, rider, findingARider)
                    .plus(HANDOVER).plus(restaurantToCustomer);
            case PICKED_UP -> rider == null ? restaurantToCustomer : TravelTime.between(rider, order.getDropoff());
            case DELIVERED, CANCELLED -> null;
        };
        return Optional.ofNullable(left).map(time -> time.compareTo(MINIMUM) < 0 ? MINIMUM : time);
    }

    private Duration cookingLeft(Order order, Instant now) {
        if (order.getAcceptedAt() == null) {
            return COOKING;
        }
        Duration left = COOKING.minus(Duration.between(order.getAcceptedAt(), now));
        return left.isNegative() ? Duration.ZERO : left;
    }

    private Duration reachRestaurant(Order order, GeoPoint restaurant, GeoPoint rider,
                                     Duration findingARider) {
        boolean riderOnTheWay = order.getRiderId() != null && rider != null;
        return riderOnTheWay ? TravelTime.between(rider, restaurant) : findingARider;
    }
}
