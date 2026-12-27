package com.tomato.payment;

import com.tomato.common.ApiException;
import com.tomato.payment.PaymentDtos.PaymentEvent;
import com.tomato.payment.PaymentDtos.WebhookResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Validator;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@SecurityRequirements // trusted because of its signature, not a token
public class PaymentWebhookController {

    private final WebhookSignature signature;
    private final PaymentService paymentService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    public PaymentWebhookController(WebhookSignature signature, PaymentService paymentService,
                                    JsonMapper jsonMapper, Validator validator) {
        this.signature = signature;
        this.paymentService = paymentService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Takes the raw bytes, because the signature covers the body exactly as it was sent. */
    @PostMapping("/api/payments/webhook")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
            mediaType = "application/json", schema = @Schema(implementation = PaymentEvent.class)))
    public WebhookResponse receive(@RequestHeader(value = "X-Signature", required = false) String signatureHeader,
                                   @RequestBody byte[] rawBody) {
        signature.verify(signatureHeader, rawBody);
        return new WebhookResponse(paymentService.process(parse(rawBody)));
    }

    private PaymentEvent parse(byte[] rawBody) {
        PaymentEvent event;
        try {
            event = jsonMapper.readValue(rawBody, PaymentEvent.class);
        } catch (JacksonException e) {
            throw ApiException.badRequest("INVALID_JSON", "The event is not valid JSON");
        }
        if (event == null || !validator.validate(event).isEmpty()) {
            throw ApiException.badRequest("VALIDATION_FAILED", "The event needs id, type, data.order_id and data.amount");
        }
        return event;
    }
}
