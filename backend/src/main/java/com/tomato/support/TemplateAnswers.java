package com.tomato.support;

import com.tomato.delay.DelayReason;
import com.tomato.delay.DelayReport;
import com.tomato.tracking.TrackingUpdate;
import org.springframework.stereotype.Component;

/** Fixed answers built from the same facts, for when AI is unavailable. */
@Component
public class TemplateAnswers {

    public String answer(OrderFacts facts) {
        return describeStatus(facts.tracking()) + describeCancellation(facts.cancellation())
                + describeDelay(facts.delay());
    }

    private String describeStatus(TrackingUpdate state) {
        String order = "Your order #" + state.orderId();
        String eta = " It should arrive in about " + state.etaMinutes() + " min.";
        return switch (state.status()) {
            case PLACED -> order + " has been placed and is waiting for the restaurant to accept it." + eta;
            case ACCEPTED -> order + " has been accepted and is being prepared." + eta;
            case READY -> state.riderId() == null
                    ? order + " is ready, and we are finding a rider." + eta
                    : order + " is ready, and a rider is on the way to the restaurant." + eta;
            case PICKED_UP -> order + " has been picked up and is on its way to you." + eta;
            case DELIVERED -> order + " has been delivered.";
            case CANCELLED -> order + " was cancelled.";
        };
    }

    private String describeCancellation(Cancellation cancellation) {
        return cancellation == null ? "" : " " + cancellation.describeRefund();
    }

    private String describeDelay(DelayReport delay) {
        if (delay.reason() == DelayReason.ON_TIME) {
            return "";
        }
        return " It is running about " + delay.minutesLate() + " min late because "
                + delay.reason().description() + ".";
    }
}
