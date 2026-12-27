package com.tomato.support;

import com.tomato.auth.Role;
import com.tomato.delay.DelayReason;
import com.tomato.delay.DelayReport;
import com.tomato.order.OrderStatus;
import com.tomato.tracking.TrackingUpdate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateAnswersTest {

    private static final DelayReport ON_TIME = new DelayReport(DelayReason.ON_TIME, 0);

    private final TemplateAnswers templates = new TemplateAnswers();

    @ParameterizedTest(name = "{0} with rider {1}")
    @CsvSource({
            "PLACED, , waiting for the restaurant",
            "ACCEPTED, , being prepared",
            "READY, , finding a rider",
            "READY, 7, a rider is on the way",
            "PICKED_UP, 7, on its way to you",
    })
    void saysWhatIsHappeningAndWhenItArrives(OrderStatus status, Long riderId, String expected) {
        assertThat(answer(status, riderId, 12L, ON_TIME, null)).contains("#5", expected, "about 12 min");
    }

    @Test
    void aFinishedOrderHasNoArrivalTime() {
        assertThat(answer(OrderStatus.DELIVERED, 7L, null, ON_TIME, null))
                .contains("has been delivered").doesNotContain("null", "min");
    }

    @Test
    void explainsADelay() {
        assertThat(answer(OrderStatus.ACCEPTED, null, 12L, new DelayReport(DelayReason.KITCHEN_SLOW, 8), null))
                .contains("8 min late", "kitchen");
    }

    @Test
    void aCancelledOrderSaysWhatHappensToTheMoney() {
        var paid = new Cancellation(Role.RESTAURANT, new BigDecimal("260.00"));
        assertThat(answer(OrderStatus.CANCELLED, null, null, ON_TIME, paid))
                .contains("was cancelled", "₹260.00", "5 to 7 business days");

        assertThat(answer(OrderStatus.CANCELLED, null, null, ON_TIME, new Cancellation(Role.CUSTOMER, null)))
                .contains("not charged").doesNotContain("refund");
    }

    private String answer(OrderStatus status, Long riderId, Long eta, DelayReport delay, Cancellation cancellation) {
        var tracking = new TrackingUpdate(5L, status, riderId, null, eta, eta == null ? null : eta * 60, Instant.now());
        return templates.answer(new OrderFacts(tracking, delay, cancellation));
    }
}
