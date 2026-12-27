package com.tomato.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Request and response bodies for the payment webhook. */
public final class PaymentDtos {

    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";

    private PaymentDtos() {
    }

    public record PaymentEvent(@NotBlank @Size(max = 255) String id, @NotBlank String type,
                               @NotNull @Valid PaymentData data) {
    }

    public record PaymentData(@NotNull Long orderId, @NotNull BigDecimal amount) {
    }

    public record WebhookResponse(Result result) {
    }

    public enum Result {
        PROCESSED,
        /** We have seen this event before, so nothing changed. */
        DUPLICATE,
        /** An event type we do not use. */
        IGNORED
    }
}
