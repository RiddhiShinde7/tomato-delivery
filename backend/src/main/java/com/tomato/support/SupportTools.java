package com.tomato.support;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.delay.DelayReport;
import com.tomato.delay.DelayService;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.tracking.TrackingService;
import com.tomato.tracking.TrackingUpdate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** The lookups the AI can call. Each checks access again, so it can never read another customer's order. */
@Component
public class SupportTools {

    static final String ORDER_STATUS = "get_order_status";
    static final String DELAY_REASON = "get_delay_reason";

    private final TrackingService tracking;
    private final DelayService delays;
    private final OrderRepository orders;

    public SupportTools(TrackingService tracking, DelayService delays, OrderRepository orders) {
        this.tracking = tracking;
        this.delays = delays;
        this.orders = orders;
    }

    Map<String, Object> run(String tool, Long orderId, CurrentUser user) {
        tracking.checkCanTrack(user, orderId);
        return switch (tool) {
            case ORDER_STATUS -> orderStatus(orderId);
            case DELAY_REASON -> delayReason(orderId);
            default -> throw ApiException.badRequest("UNKNOWN_TOOL", "There is no tool called " + tool);
        };
    }

    OrderFacts readFacts(Long orderId) {
        return new OrderFacts(tracking.currentState(orderId), delays.report(orderId),
                Cancellation.of(findOrder(orderId)));
    }

    private Map<String, Object> orderStatus(Long orderId) {
        TrackingUpdate state = tracking.currentState(orderId);
        Order order = findOrder(orderId);
        Cancellation cancellation = Cancellation.of(order);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("status", state.status());
        result.put("status_meaning", meaningOf(state));
        result.put("rider_assigned", state.riderId() != null);
        result.put("eta_minutes", state.etaMinutes() == null ? "not applicable" : state.etaMinutes());
        result.put("payment_status", order.getPaymentStatus());
        if (cancellation != null) {
            result.put("cancelled_by", cancellation.cancelledBy() == null ? "unknown" : cancellation.cancelledBy());
            result.put("refund", cancellation.describeRefund());
        }
        return result;
    }

    /** Spelled out, because the AI may otherwise take PLACED to mean the food is being cooked. */
    private String meaningOf(TrackingUpdate state) {
        return switch (state.status()) {
            case PLACED -> "Waiting for the restaurant to accept. Cooking has not started.";
            case ACCEPTED -> "The restaurant accepted and is cooking.";
            case READY -> state.riderId() == null
                    ? "The food is ready and we are finding a rider."
                    : "The food is ready and a rider is on the way to the restaurant.";
            case PICKED_UP -> "The rider has the food and is on the way to the customer.";
            case DELIVERED -> "The food was delivered.";
            case CANCELLED -> "The order was cancelled and will not be delivered.";
        };
    }

    private Order findOrder(Long orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order " + orderId + " does not exist"));
    }

    private Map<String, Object> delayReason(Long orderId) {
        DelayReport report = delays.report(orderId);
        return Map.of("order_id", orderId, "reason", report.reason(),
                "explanation", report.reason().description(), "minutes_late", report.minutesLate());
    }
}
