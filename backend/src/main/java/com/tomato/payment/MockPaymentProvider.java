package com.tomato.payment;

import com.tomato.payment.PaymentDtos.PaymentData;
import com.tomato.payment.PaymentDtos.PaymentEvent;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

/** Stands in for a payment company: signs an event and delivers it to our webhook. */
@Component
public class MockPaymentProvider {

    private final WebhookSignature signature;
    private final PaymentWebhookController webhook;
    private final JsonMapper jsonMapper;

    public MockPaymentProvider(WebhookSignature signature, PaymentWebhookController webhook, JsonMapper jsonMapper) {
        this.signature = signature;
        this.webhook = webhook;
        this.jsonMapper = jsonMapper;
    }

    public void pay(Long orderId, BigDecimal amount) {
        PaymentEvent event = new PaymentEvent("mock_order_" + orderId, PaymentDtos.PAYMENT_SUCCEEDED,
                new PaymentData(orderId, amount));
        byte[] body = jsonMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String header = "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(signature.sign(timestamp, body));

        webhook.receive(header, body);
    }
}
