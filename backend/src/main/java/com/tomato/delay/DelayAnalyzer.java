package com.tomato.delay;

import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderStatus;
import com.tomato.tracking.TravelTime;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Works out why an order is late by comparing each step with the time it usually takes.
 *
 * <p>These are plain rules rather than AI, so the same order always gets the same answer and every
 * answer can be explained.
 */
@Component
public class DelayAnalyzer {

    private record Step(DelayReason reason, Instant start, Instant end, Duration usual) {

        /** How far this step ran over. A step still in progress is measured up to now. */
        Duration overrun(Instant now) {
            if (start == null) {
                return Duration.ZERO;
            }
            Duration over = Duration.between(start, end == null ? now : end).minus(usual);
            return over.isNegative() ? Duration.ZERO : over;
        }
    }

    public DelayReport analyze(Order order, GeoPoint restaurant, Instant now) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return new DelayReport(DelayReason.ON_TIME, 0);
        }
        Duration trip = TravelTime.between(restaurant, order.getDropoff()).plusMinutes(10);
        List<Step> steps = List.of(
                new Step(DelayReason.PAYMENT_PENDING, order.getCreatedAt(), order.getPaidAt(), minutes(5)),
                new Step(DelayReason.RESTAURANT_SLOW_TO_ACCEPT, order.getPaidAt(), order.getAcceptedAt(), minutes(5)),
                new Step(DelayReason.KITCHEN_SLOW, order.getAcceptedAt(), order.getReadyAt(), minutes(20)),
                new Step(DelayReason.WAITING_FOR_RIDER, order.getReadyAt(), order.getAssignedAt(), minutes(3)),
                new Step(DelayReason.RIDER_SLOW_TO_PICK_UP, order.getAssignedAt(), order.getPickedUpAt(), minutes(10)),
                new Step(DelayReason.RIDER_SLOW_TO_DELIVER, order.getPickedUpAt(), order.getDeliveredAt(), trip));

        Duration total = steps.stream().map(step -> step.overrun(now)).reduce(Duration.ZERO, Duration::plus);
        if (total.isZero()) {
            return new DelayReport(DelayReason.ON_TIME, 0);
        }
        Step worst = steps.stream().max(Comparator.comparing(step -> step.overrun(now))).orElseThrow();
        return new DelayReport(worst.reason(), (long) Math.ceil(total.toSeconds() / 60.0));
    }

    private static Duration minutes(long minutes) {
        return Duration.ofMinutes(minutes);
    }
}
