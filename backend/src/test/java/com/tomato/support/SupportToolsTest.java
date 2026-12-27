package com.tomato.support;

import com.tomato.TestOrders;
import com.tomato.auth.CurrentUser;
import com.tomato.auth.Role;
import com.tomato.common.ApiException;
import com.tomato.delay.DelayReason;
import com.tomato.delay.DelayReport;
import com.tomato.delay.DelayService;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.order.PaymentStatus;
import com.tomato.tracking.TrackingService;
import com.tomato.tracking.TrackingUpdate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The facts the AI is given. If one is unclear here, the AI will explain it wrongly to customers. */
class SupportToolsTest {

    private static final CurrentUser CUSTOMER = new CurrentUser(1L, Role.CUSTOMER);

    private final TrackingService tracking = mock(TrackingService.class);
    private final DelayService delays = mock(DelayService.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final SupportTools tools = new SupportTools(tracking, delays, orders);

    @BeforeEach
    void anOrderExists() {
        when(orders.findById(5L)).thenReturn(Optional.of(TestOrders.placed(1L, 2L)));
    }

    @ParameterizedTest(name = "{0} with rider {1}")
    @CsvSource({
            "PLACED, , Cooking has not started",
            "ACCEPTED, , is cooking",
            "READY, , finding a rider",
            "READY, 7, on the way to the restaurant",
            "PICKED_UP, 7, on the way to the customer",
            "DELIVERED, 7, was delivered",
            "CANCELLED, , will not be delivered",
    })
    void everyStatusIsExplained(OrderStatus status, Long riderId, String expected) {
        when(tracking.currentState(5L))
                .thenReturn(new TrackingUpdate(5L, status, riderId, null, null, null, Instant.now()));

        var facts = tools.run(SupportTools.ORDER_STATUS, 5L, CUSTOMER);

        assertThat(facts.get("status_meaning").toString()).contains(expected);
        assertThat(facts).containsEntry("rider_assigned", riderId != null).containsEntry("payment_status",
                PaymentStatus.UNPAID);
    }

    @Test
    void aDelayComesWithItsReasonInWords() {
        when(delays.report(5L)).thenReturn(new DelayReport(DelayReason.KITCHEN_SLOW, 8));
        assertThat(tools.run(SupportTools.DELAY_REASON, 5L, CUSTOMER))
                .containsEntry("minutes_late", 8L)
                .containsEntry("explanation", DelayReason.KITCHEN_SLOW.description());
    }

    @Test
    void nothingIsReadUntilAccessIsChecked() {
        doThrow(ApiException.forbidden("Not yours")).when(tracking).checkCanTrack(CUSTOMER, 5L);
        assertThatThrownBy(() -> tools.run(SupportTools.DELAY_REASON, 5L, CUSTOMER)).hasMessage("Not yours");
        verifyNoInteractions(delays, orders);
    }

    @Test
    void aToolTheAiMadeUpIsRefused() {
        assertThatThrownBy(() -> tools.run("refund_order", 5L, CUSTOMER)).hasMessageContaining("refund_order");
    }
}
