package com.tomato.order;

import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.common.ApiException;
import com.tomato.common.GeoPoint;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rules an order protects by itself, without a database. */
class OrderTest {

    private final Order order = TestOrders.placed(1L, 2L);

    @Test
    void theTotalIsAddedUpExactly() {
        Order threeItems = new Order(1L, 2L, List.of(
                new OrderItem("Naan", 3, new BigDecimal("0.10")),
                new OrderItem("Dal", 1, new BigDecimal("190.00")),
                new OrderItem("Lassi", 2, new BigDecimal("45.25"))), new GeoPoint(12.98, 77.6), "key", "hash");

        assertThat(threeItems.getTotal()).isEqualByComparingTo("280.80"); // 3 x 0.1 is not 0.3 with doubles
    }

    @Test
    void anUnpaidOrderCannotBeAccepted() {
        assertRefused("PAYMENT_REQUIRED", () -> order.moveTo(OrderStatus.ACCEPTED));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
    }

    @Test
    void anOrderCannotBePickedUpWithoutARider() {
        makeReady();
        assertRefused("RIDER_REQUIRED", () -> order.moveTo(OrderStatus.PICKED_UP));
    }

    @Test
    void anOrderNeverChangesHandsOnceItHasARider() {
        makeReady();
        order.assignRider(7L);
        assertRefused("ORDER_NOT_AVAILABLE", () -> order.assignRider(8L));
        assertThat(order.getRiderId()).isEqualTo(7L);
    }

    @Test
    void onlyAReadyOrderCanGetARider() {
        assertRefused("ORDER_NOT_AVAILABLE", () -> order.assignRider(7L));
    }

    @Test
    void payingTwiceKeepsTheFirstPaymentTime() {
        order.markPaid();
        Instant firstTime = order.getPaidAt();
        order.markPaid();
        assertThat(order.getPaidAt()).isSameAs(firstTime);
    }

    @Test
    void everyStepRecordsWhenItHappened() {
        makeReady();
        order.assignRider(7L);
        order.moveTo(OrderStatus.PICKED_UP);
        order.moveTo(OrderStatus.DELIVERED);

        assertThat(List.of(order.getCreatedAt(), order.getPaidAt(), order.getAcceptedAt(), order.getReadyAt(),
                order.getAssignedAt(), order.getPickedUpAt(), order.getDeliveredAt())).isSorted();
        assertThat(order.getCancelledAt()).isNull();
    }

    @Test
    void aCancelledOrderIsFinal() {
        order.cancel(Role.CUSTOMER);
        assertThat(order.getCancelledBy()).isEqualTo(Role.CUSTOMER);
        assertThat(order.getCancelledAt()).isNotNull();

        order.markPaid();
        assertRefused("ILLEGAL_TRANSITION", () -> order.moveTo(OrderStatus.ACCEPTED));
        assertRefused("ILLEGAL_TRANSITION", () -> order.cancel(Role.ADMIN));
        assertThat(order.getCancelledBy()).isEqualTo(Role.CUSTOMER);
    }

    private void makeReady() {
        order.markPaid();
        order.moveTo(OrderStatus.ACCEPTED);
        order.moveTo(OrderStatus.READY);
    }

    private void assertRefused(String code, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(code));
    }
}
