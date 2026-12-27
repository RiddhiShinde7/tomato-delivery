package com.tomato.order;

import com.tomato.ApiTest;
import com.tomato.Race;
import com.tomato.auth.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderApiTest extends ApiTest {

    @Autowired
    private OrderRepository orders;

    private Actor customer;
    private Actor restaurant;

    @BeforeEach
    void createActors() {
        customer = newUser(Role.CUSTOMER);
        restaurant = newRestaurant();
    }

    // --- creating orders ---

    @Test
    void createsAnOrderAndCalculatesTheTotal() throws Exception {
        placeOrder("key-1", orderBody(2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.payment_status").value("UNPAID"))
                .andExpect(jsonPath("$.total").value(301.0));
    }

    @Test
    void retryingWithTheSameKeyReturnsTheSameOrder() throws Exception {
        Integer firstId = read(placeOrder("key-1", orderBody(1)), "$.id");

        placeOrder("key-1", orderBody(1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstId));
    }

    @Test
    void reusingAKeyForADifferentOrderIsRejected() throws Exception {
        placeOrder("key-1", orderBody(1));

        placeOrder("key-1", orderBody(5))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void simultaneousRequestsWithTheSameKeyCreateOneOrder() throws Exception {
        Callable<Integer> placeOrder = () -> read(placeOrder("same-key", orderBody(1)), "$.id");

        List<Integer> orderIds = Race.run(Collections.nCopies(20, placeOrder));

        assertThat(new HashSet<>(orderIds)).hasSize(1);
    }

    @Test
    void invalidOrdersAreRejected() throws Exception {
        placeOrder("key-1", "{\"restaurant_id\": %d, \"items\": [], \"dropoff\": {\"lat\": 200, \"lng\": 77}}"
                .formatted(restaurant.id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details.length()").value(2));

        postJsonAs(customer, "/api/orders", orderBody(1)) // no Idempotency-Key
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyCustomersCanPlaceOrders() throws Exception {
        postJson("/api/orders", orderBody(1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

        mvc.perform(post("/api/orders").header("Authorization", "Bearer " + restaurant.token())
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody(1)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    // --- reading orders ---

    @Test
    void anOrderIsVisibleOnlyToThePeopleInvolved() throws Exception {
        int orderId = newOrder();

        getAs(customer, "/api/orders/" + orderId).andExpect(status().isOk());
        getAs(restaurant, "/api/orders/" + orderId).andExpect(status().isOk());
        getAs(newUser(Role.ADMIN), "/api/orders/" + orderId).andExpect(status().isOk());
        getAs(newUser(Role.CUSTOMER), "/api/orders/" + orderId).andExpect(status().isForbidden());
        getAs(newUser(Role.RIDER), "/api/orders/" + orderId).andExpect(status().isForbidden());
        getAs(customer, "/api/orders/999999999").andExpect(status().isNotFound());
    }

    // --- changing status ---

    @Test
    void restaurantAcceptsAPaidOrderAndMarksItReady() throws Exception {
        int orderId = newOrder();
        markPaid(orderId);

        changeStatus(restaurant, orderId, "ACCEPTED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        changeStatus(restaurant, orderId, "READY")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));
    }

    @Test
    void anUnpaidOrderCannotBeAccepted() throws Exception {
        changeStatus(restaurant, newOrder(), "ACCEPTED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REQUIRED"));
    }

    @Test
    void skippingAStepIsRejected() throws Exception {
        int orderId = newOrder();

        changeStatus(restaurant, orderId, "DELIVERED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ILLEGAL_TRANSITION"));
        getAs(customer, "/api/orders/" + orderId).andExpect(jsonPath("$.status").value("PLACED"));
    }

    @Test
    void customersCanCancelOnlyBeforeTheRestaurantAccepts() throws Exception {
        changeStatus(customer, newOrder(), "CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        int acceptedOrder = newOrder();
        markPaid(acceptedOrder);
        changeStatus(restaurant, acceptedOrder, "ACCEPTED");
        changeStatus(customer, acceptedOrder, "CANCELLED").andExpect(status().isForbidden());
    }

    @Test
    void theCustomerCanSeeWhoCancelledTheOrderAndWhen() throws Exception {
        int orderId = newOrder();
        getAs(customer, "/api/orders/" + orderId).andExpect(jsonPath("$.cancelled_by").isEmpty());

        changeStatus(restaurant, orderId, "CANCELLED").andExpect(status().isOk());

        getAs(customer, "/api/orders/" + orderId)
                .andExpect(jsonPath("$.cancelled_by").value("RESTAURANT"))
                .andExpect(jsonPath("$.timeline.cancelled_at").isNotEmpty());
    }

    @Test
    void customersCannotAcceptTheirOwnOrder() throws Exception {
        int orderId = newOrder();
        markPaid(orderId);

        changeStatus(customer, orderId, "ACCEPTED").andExpect(status().isForbidden());
    }

    @Test
    void anUnknownStatusIsRejected() throws Exception {
        changeStatus(restaurant, newOrder(), "EATEN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
    }

    // --- helpers ---

    private String orderBody(int quantity) {
        return """
                {
                  "restaurant_id": %d,
                  "items": [{"name": "Paneer roll", "quantity": %d, "price": 150.50}],
                  "dropoff": {"lat": 12.98, "lng": 77.60}
                }
                """.formatted(restaurant.id(), quantity);
    }

    private ResultActions placeOrder(String idempotencyKey, String body) throws Exception {
        return mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + customer.token())
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int newOrder() throws Exception {
        return read(placeOrder(UUID.randomUUID().toString(), orderBody(1)), "$.id");
    }

    private ResultActions changeStatus(Actor actor, int orderId, String status) throws Exception {
        return postJsonAs(actor, "/api/orders/" + orderId + "/status", "{\"status\": \"" + status + "\"}");
    }

    private void markPaid(int orderId) {
        Order order = orders.findById((long) orderId).orElseThrow();
        order.markPaid();
        orders.save(order);
    }
}
