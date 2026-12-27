package com.tomato.delay;

import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DelayAnalyzerTest {

    private static final GeoPoint RESTAURANT = new GeoPoint(12.97, 77.59);
    private static final Instant PLACED_AT = Instant.parse("2026-01-01T12:00:00Z");

    private final DelayAnalyzer analyzer = new DelayAnalyzer();
    private Order order;

    @BeforeEach
    void createOrder() {
        order = new Order(1L, 2L, List.of(), new GeoPoint(12.98, 77.59), "key", "hash");
        happened("createdAt", 0);
    }

    @Test
    void anOrderWithinTheUsualTimesIsOnTime() {
        happened("paidAt", 1);
        happened("acceptedAt", 3);

        assertThat(reportAt(20)).isEqualTo(new DelayReport(DelayReason.ON_TIME, 0));
    }

    @Test
    void aStepStillInProgressIsMeasuredUpToNow() {
        happened("paidAt", 1);
        happened("acceptedAt", 2);

        // Cooking usually takes 20 minutes and has taken 28.
        assertThat(reportAt(30)).isEqualTo(new DelayReport(DelayReason.KITCHEN_SLOW, 8));
    }

    @Test
    void theWorstStepIsTheReason() {
        happened("paidAt", 1);
        happened("acceptedAt", 8); // 2 minutes over
        happened("readyAt", 20);

        // Waited 15 minutes for a rider, 12 over.
        assertThat(reportAt(35)).isEqualTo(new DelayReport(DelayReason.WAITING_FOR_RIDER, 14));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "PAYMENT_PENDING, 30, , , , , ",
            "RESTAURANT_SLOW_TO_ACCEPT, 1, 30, , , , ",
            "KITCHEN_SLOW, 1, 2, 60, , , ",
            "WAITING_FOR_RIDER, 1, 2, 10, 40, , ",
            "RIDER_SLOW_TO_PICK_UP, 1, 2, 10, 11, 50, ",
            "RIDER_SLOW_TO_DELIVER, 1, 2, 10, 11, 15, 70",
    })
    void eachSlowStepHasItsOwnReason(DelayReason reason, Long paid, Long accepted, Long ready, Long assigned,
                                     Long pickedUp, Long delivered) {
        String[] fields = {"paidAt", "acceptedAt", "readyAt", "assignedAt", "pickedUpAt", "deliveredAt"};
        Long[] times = {paid, accepted, ready, assigned, pickedUp, delivered};
        long latest = 0;
        for (int i = 0; i < fields.length; i++) {
            if (times[i] != null) {
                happened(fields[i], times[i]);
                latest = times[i];
            }
        }
        assertThat(reportAt(latest).reason()).isEqualTo(reason);
        assertThat(reportAt(latest).minutesLate()).isPositive();
    }

    @Test
    void aCancelledOrderIsNeverLate() {
        order.moveTo(OrderStatus.CANCELLED);
        assertThat(reportAt(500).reason()).isEqualTo(DelayReason.ON_TIME);
    }

    private void happened(String field, long minutesAfterPlacing) {
        ReflectionTestUtils.setField(order, field, PLACED_AT.plus(Duration.ofMinutes(minutesAfterPlacing)));
    }

    private DelayReport reportAt(long minutesAfterPlacing) {
        return analyzer.analyze(order, RESTAURANT, PLACED_AT.plus(Duration.ofMinutes(minutesAfterPlacing)));
    }
}
