package com.tomato.support;

import com.sun.net.httpserver.HttpServer;
import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.order.OrderRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the AI conversation against a fake API that plays back prepared replies. */
class AiSupportTest extends ApiTest {

    private static final Queue<String> REPLIES = new ConcurrentLinkedQueue<>();
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer FAKE_API = startFakeApi();

    @Autowired
    private OrderRepository orders;

    private Actor customer;
    private Long orderId;

    @DynamicPropertySource
    static void useFakeApi(DynamicPropertyRegistry registry) {
        registry.add("app.support.api-key", () -> "fake-key");
        registry.add("app.support.base-url", () -> "http://localhost:" + FAKE_API.getAddress().getPort());
    }

    @AfterAll
    static void stopFakeApi() {
        FAKE_API.stop(0);
    }

    @BeforeEach
    void createOrder() {
        REPLIES.clear();
        REQUESTS.clear();
        customer = newUser(Role.CUSTOMER);
        orderId = orders.save(TestOrders.placed(customer.id(), newRestaurant().id())).getId();
    }

    @Test
    void theAiAnswersUsingRealOrderData() throws Exception {
        REPLIES.add(callsTool(orderId));
        REPLIES.add(says("Your order is waiting for the restaurant."));

        ask().andExpect(jsonPath("$.answered_by").value("AI"))
                .andExpect(jsonPath("$.answer").value("Your order is waiting for the restaurant."))
                .andExpect(jsonPath("$.status").value("PLACED"));

        // The second request carries the tool's result, read from the database, and returns the signature.
        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.get(1)).contains("\"role\":\"tool\"", "PLACED", "Cooking has not started", "signature-1")
                .doesNotContain("Error:");
    }

    @Test
    void theAiIsToldAboutTheRefundForACancelledOrder() throws Exception {
        var order = orders.findById(orderId).orElseThrow();
        order.markPaid();
        order.cancel(Role.RESTAURANT);
        orders.save(order);
        REPLIES.add(callsTool(orderId));
        REPLIES.add(says("Your refund is on its way."));

        ask().andExpect(jsonPath("$.answered_by").value("AI"));

        assertThat(REQUESTS.get(1)).contains("cancelled_by", "RESTAURANT", "60.00", "5 to 7 business days");
    }

    @Test
    void anAnswerGivenWithoutCheckingTheDataIsNotUsed() throws Exception {
        REPLIES.add(says("It was delivered an hour ago!"));

        ask().andExpect(jsonPath("$.answered_by").value("TEMPLATE"))
                .andExpect(jsonPath("$.status").value("PLACED"));
    }

    @Test
    void theAiCannotReadAnotherCustomersOrder() throws Exception {
        Long otherOrder = orders.save(TestOrders.placed(newUser(Role.CUSTOMER).id(), newRestaurant().id())).getId();
        REPLIES.add(callsTool(otherOrder));
        REPLIES.add(says("That order is on its way."));

        ask().andExpect(jsonPath("$.answered_by").value("TEMPLATE"));
        assertThat(REQUESTS.get(1)).contains("Error:", "does not belong to you");
    }

    @Test
    void aTemplateAnswersWhenTheAiIsDown() throws Exception {
        ask().andExpect(jsonPath("$.answered_by").value("TEMPLATE")); // no replies prepared, so the API returns 500
    }

    @Test
    void anAiThatNeverStopsLookingThingsUpIsCutOff() throws Exception {
        for (int i = 0; i < 10; i++) {
            REPLIES.add(callsTool(orderId));
        }
        ask().andExpect(jsonPath("$.answered_by").value("TEMPLATE"));
        assertThat(REQUESTS).hasSize(4);
    }

    @Test
    void anAnswerThatWasCutShortIsNotShown() throws Exception {
        REPLIES.add(callsTool(orderId));
        REPLIES.add(reply("length", "{\"role\": \"assistant\", \"content\": \"Your order is\"}"));

        ask().andExpect(jsonPath("$.answered_by").value("TEMPLATE"));
    }

    private ResultActions ask() throws Exception {
        return postJsonAs(customer, "/api/support/ask", "{\"question\": \"Where is my order?\"}")
                .andExpect(status().isOk());
    }

    private static String callsTool(Long orderId) {
        return reply("tool_calls", """
                {"role": "assistant", "tool_calls": [{"id": "call_1", "type": "function",
                  "function": {"name": "get_order_status", "arguments": "{\\"order_id\\": %d}"},
                  "extra_content": {"google": {"thought_signature": "signature-1"}}}]}
                """.formatted(orderId));
    }

    private static String says(String text) {
        return reply("stop", "{\"role\": \"assistant\", \"content\": \"%s\"}".formatted(text));
    }

    private static String reply(String finishReason, String message) {
        return "{\"choices\": [{\"index\": 0, \"finish_reason\": \"%s\", \"message\": %s}]}"
                .formatted(finishReason, message);
    }

    private static HttpServer startFakeApi() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/chat/completions", exchange -> {
                REQUESTS.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String reply = REPLIES.poll();
                byte[] body = (reply == null ? "{}" : reply).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(reply == null ? 500 : 200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
