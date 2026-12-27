package com.tomato.support;

import com.tomato.auth.Role;
import com.tomato.order.Order;
import com.tomato.order.OrderStatus;
import com.tomato.order.PaymentStatus;

import java.math.BigDecimal;

/**
 * What support may say about a cancelled order.
 *
 * @param cancelledBy empty for orders cancelled before this was recorded
 * @param refund      empty if the customer had not paid
 */
public record Cancellation(Role cancelledBy, BigDecimal refund) {

    static final String REFUND_TIME = "5 to 7 business days";

    /** @return null if the order is not cancelled */
    static Cancellation of(Order order) {
        if (order.getStatus() != OrderStatus.CANCELLED) {
            return null;
        }
        return new Cancellation(order.getCancelledBy(),
                order.getPaymentStatus() == PaymentStatus.PAID ? order.getTotal() : null);
    }

    String describeRefund() {
        return refund == null
                ? "You had not paid, so you were not charged."
                : "Your refund of ₹" + refund + " goes back to the payment method you used, within " + REFUND_TIME + ".";
    }
}
