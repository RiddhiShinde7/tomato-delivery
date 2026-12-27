package com.tomato.support;

import com.tomato.delay.DelayReason;
import com.tomato.order.OrderStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies for the support endpoint. */
public final class SupportDtos {

    private SupportDtos() {
    }

    /** @param orderId optional; without it, the question is about the customer's latest order */
    public record AskRequest(Long orderId, @NotBlank @Size(max = 1000) String question) {
    }

    /** Status and delay reason always come straight from the database, never from the AI. */
    public record AskResponse(String answer, Long orderId, OrderStatus status, DelayReason delayReason,
                              AnsweredBy answeredBy) {
    }

    public enum AnsweredBy {
        AI,
        TEMPLATE
    }
}
