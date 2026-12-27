package com.tomato.tracking;

import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderStatus;
import com.tomato.surge.SurgeLevel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EtaCalculatorTest {

    private static final GeoPoint RESTAURANT = new GeoPoint(12.97, 77.59);
    private static final GeoPoint CUSTOMER = new GeoPoint(13.00, 77.59); // about 3.3 km north
    private static final GeoPoint HALFWAY = new GeoPoint(12.985, 77.59);

    private final EtaCalculator calculator = new EtaCalculator();

    @Test
    void theEtaShrinksAsTheOrderMovesAlong() {
        Order order = new Order(1L, 2L, List.of(), CUSTOMER, "key", "hash");
        Duration placed = timeLeft(order, null);

        order.markPaid();
        order.moveTo(OrderStatus.ACCEPTED);
        order.moveTo(OrderStatus.READY);
        Duration ready = timeLeft(order, null);

        order.assignRider(3L);
        order.moveTo(OrderStatus.PICKED_UP);
        Duration atRestaurant = timeLeft(order, RESTAURANT);
        Duration halfway = timeLeft(order, HALFWAY);
        Duration arrived = timeLeft(order, CUSTOMER);

        assertThat(List.of(arrived, halfway, atRestaurant, ready, placed)).isSorted();
        assertThat(atRestaurant).isBetween(Duration.ofMinutes(9), Duration.ofMinutes(12));
        assertThat(arrived).isEqualTo(Duration.ofMinutes(1));

        order.moveTo(OrderStatus.DELIVERED);
        assertThat(calculator.timeLeft(order, RESTAURANT, CUSTOMER, SurgeLevel.NORMAL, Instant.now())).isEmpty();
    }

    @Test
    void aShortageOfRidersAddsTimeOnlyUntilARiderIsFound() {
        Order order = readyOrder();
        assertThat(timeLeft(order, null, SurgeLevel.SURGE).minus(timeLeft(order, null)))
                .isEqualTo(SurgeLevel.SURGE.extraWait());

        order.assignRider(3L);
        assertThat(timeLeft(order, HALFWAY, SurgeLevel.SURGE)).isEqualTo(timeLeft(order, HALFWAY));
    }

    @Test
    void cookingTimeCountsDownButNeverBelowZero() {
        Order order = paidOrder();
        order.moveTo(OrderStatus.ACCEPTED);
        Instant accepted = order.getAcceptedAt();

        Duration atFirst = timeLeftAt(order, accepted);
        assertThat(timeLeftAt(order, accepted.plusSeconds(600))).isEqualTo(atFirst.minusMinutes(10));
        assertThat(timeLeftAt(order, accepted.plusSeconds(7200))).isEqualTo(atFirst.minusMinutes(20));
    }

    @Test
    void anEtaIsStillGivenWhenTheRiderGoesOffline() {
        Order order = readyOrder();
        order.assignRider(3L);
        assertThat(timeLeft(order, null)).isPositive();

        order.moveTo(OrderStatus.PICKED_UP);
        assertThat(timeLeft(order, null)).isEqualTo(timeLeft(order, RESTAURANT));
    }

    private Order paidOrder() {
        Order order = new Order(1L, 2L, List.of(), CUSTOMER, "key", "hash");
        order.markPaid();
        return order;
    }

    private Order readyOrder() {
        Order order = paidOrder();
        order.moveTo(OrderStatus.ACCEPTED);
        order.moveTo(OrderStatus.READY);
        return order;
    }

    private Duration timeLeft(Order order, GeoPoint rider) {
        return timeLeft(order, rider, SurgeLevel.NORMAL);
    }

    private Duration timeLeft(Order order, GeoPoint rider, SurgeLevel surge) {
        return calculator.timeLeft(order, RESTAURANT, rider, surge, Instant.now()).orElseThrow();
    }

    private Duration timeLeftAt(Order order, Instant now) {
        return calculator.timeLeft(order, RESTAURANT, null, SurgeLevel.NORMAL, now).orElseThrow();
    }
}
