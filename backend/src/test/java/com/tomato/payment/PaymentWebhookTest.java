package com.tomato.payment;

import com.tomato.ApiTest;
import com.tomato.Race;
import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderItem;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.order.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentWebhookTest extends ApiTest {

    @Autowired
    private OrderRepository orders;

    private final String eventId = "evt_" + UUID.randomUUID();
    private Long orderId;

    @BeforeEach
    void createOrder() {
        List<OrderItem> items = List.of(new OrderItem("Dosa", 2, new BigDecimal("125.00")));
        orderId = orders.save(new Order(newUser(Role.CUSTOMER).id(), newRestaurant().id(), items,
                new GeoPoint(12.98, 77.60), "key", "hash")).getId();
    }

    @Test
    void aSignedEventMarksTheOrderPaid() throws Exception {
        send(event("250"), now(), WEBHOOK_SECRET)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("PROCESSED"));
        assertThat(paymentStatus()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void aRepeatedEventHasNoFurtherEffect() throws Exception {
        send(event("250"), now(), WEBHOOK_SECRET);
        send(event("250"), now(), WEBHOOK_SECRET)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("DUPLICATE"));
    }

    @Test
    void simultaneousCopiesOfAnEventAreProcessedOnce() throws Exception {
        Callable<String> sendEvent = () -> read(send(event("250"), now(), WEBHOOK_SECRET), "$.result");

        List<String> results = Race.run(Collections.nCopies(10, sendEvent));

        assertThat(results).containsOnlyOnce("PROCESSED");
        assertThat(Collections.frequency(results, "DUPLICATE")).isEqualTo(9);
    }

    @Test
    void forgedEventsAreRejected() throws Exception {
        send(event("250"), now(), "wrong-secret")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_SIGNATURE"));

        String signatureOfAnotherBody = signature(event("1"), now(), WEBHOOK_SECRET);
        sendWithHeader(event("250"), signatureOfAnotherBody).andExpect(status().isUnauthorized());
        sendWithHeader(event("250"), "nonsense").andExpect(status().isUnauthorized());
        postJson("/api/payments/webhook", event("250")).andExpect(status().isUnauthorized());

        assertThat(paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void anOldEventReplayedLaterIsRejected() throws Exception {
        send(event("250"), now() - 600, WEBHOOK_SECRET)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("SIGNATURE_EXPIRED"));
    }

    @Test
    void payingTheWrongAmountIsRejected() throws Exception {
        send(event("1"), now(), WEBHOOK_SECRET)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AMOUNT_MISMATCH"));
        assertThat(paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void anEventWeDoNotUseIsAcknowledgedAndIgnored() throws Exception {
        send(event("250").replace("payment.succeeded", "payment.refunded"), now(), WEBHOOK_SECRET)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("IGNORED"));
        assertThat(paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void payingACancelledOrderIsRejected() throws Exception {
        Order order = orders.findById(orderId).orElseThrow();
        ReflectionTestUtils.setField(order, "status", OrderStatus.CANCELLED);
        orders.save(order);

        send(event("250"), now(), WEBHOOK_SECRET)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ORDER_CANCELLED"));
        assertThat(paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void aRejectedEventCanBeSentAgainCorrectly() throws Exception {
        send(event("1"), now(), WEBHOOK_SECRET).andExpect(status().isBadRequest());
        send(event("250"), now(), WEBHOOK_SECRET).andExpect(jsonPath("$.result").value("PROCESSED"));
    }

    @Test
    void signedEventsThatMakeNoSenseAreRejected() throws Exception {
        String unknownOrder = event("250").replace("\"order_id\": " + orderId, "\"order_id\": 999999999");
        send(unknownOrder, now(), WEBHOOK_SECRET).andExpect(status().isNotFound());
        send("not json", now(), WEBHOOK_SECRET).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
        send("{\"id\": \"evt_1\"}", now(), WEBHOOK_SECRET).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    // --- helpers ---

    private String event(String amount) {
        return """
                {"id": "%s", "type": "payment.succeeded", "data": {"order_id": %d, "amount": %s}}
                """.formatted(eventId, orderId, amount);
    }

    private ResultActions send(String body, long timestamp, String secret) throws Exception {
        return sendWithHeader(body, signature(body, timestamp, secret));
    }

    private ResultActions sendWithHeader(String body, String signature) throws Exception {
        return mvc.perform(post("/api/payments/webhook").header("X-Signature", signature)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Written separately from the real code, following the brief, so both must agree. */
    private String signature(String body, long timestamp, String secret) throws Exception {
        Mac hmac = Mac.getInstance("HmacSHA256");
        hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = hmac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(digest);
    }

    private long now() {
        return Instant.now().getEpochSecond();
    }

    private PaymentStatus paymentStatus() {
        return orders.findById(orderId).orElseThrow().getPaymentStatus();
    }
}
