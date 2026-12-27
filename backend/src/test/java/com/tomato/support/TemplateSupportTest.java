package com.tomato.support;

import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.order.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Support with AI turned off, plus the delay report for ops. */
class TemplateSupportTest extends ApiTest {

    private static final String QUESTION = "{\"question\": \"Why is it late?\"}";

    private static final String REFUND_QUESTION = "{\"question\": \"Where is my refund?\"}";

    @Autowired
    private OrderRepository orders;
    @Autowired
    private JdbcClient jdbc;

    @Test
    void explainsWhyTheLatestOrderIsLate() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Long orderId = lateOrder(customer);

        postJsonAs(customer, "/api/support/ask", QUESTION)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order_id").value(orderId))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.delay_reason").value("RESTAURANT_SLOW_TO_ACCEPT"))
                .andExpect(jsonPath("$.answered_by").value("TEMPLATE"))
                .andExpect(jsonPath("$.answer").value(containsString("waiting for the restaurant")));
    }

    @Test
    void aPaidOrderThatWasCancelledGetsARefundAnswer() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        cancelledOrder(customer, true);
        postJsonAs(customer, "/api/support/ask", REFUND_QUESTION)
                .andExpect(jsonPath("$.answer").value(containsString("refund of ₹60.00")))
                .andExpect(jsonPath("$.answer").value(containsString("5 to 7 business days")));

        cancelledOrder(customer, false);
        postJsonAs(customer, "/api/support/ask", REFUND_QUESTION)
                .andExpect(jsonPath("$.answer").value(containsString("you were not charged")));
    }

    @Test
    void customersCannotAskAboutSomeoneElsesOrder() throws Exception {
        Long orderId = lateOrder(newUser(Role.CUSTOMER));
        Actor stranger = newUser(Role.CUSTOMER);

        postJsonAs(stranger, "/api/support/ask", "{\"order_id\": %d, \"question\": \"Where is it?\"}".formatted(orderId))
                .andExpect(status().isForbidden());
        postJsonAs(stranger, "/api/support/ask", QUESTION).andExpect(status().isNotFound());
    }

    @Test
    void opsSeeLateOrdersAndReasons() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Long orderId = lateOrder(customer);

        getAs(newUser(Role.ADMIN), "/api/ops/delays")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count_by_reason.RESTAURANT_SLOW_TO_ACCEPT").isNumber())
                .andExpect(jsonPath("$.orders[?(@.order_id == %d)].reason".formatted(orderId))
                        .value("RESTAURANT_SLOW_TO_ACCEPT"));
        getAs(customer, "/api/ops/delays").andExpect(status().isForbidden());
    }

    @Test
    void tooManyQuestionsAreRateLimited() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        lateOrder(customer);

        // The limit is 20 a minute. 41 requests must pass it even if a new minute starts halfway.
        int lastStatus = 0;
        for (int i = 0; i < 41 && lastStatus != 429; i++) {
            lastStatus = postJsonAs(customer, "/api/support/ask", QUESTION).andReturn().getResponse().getStatus();
        }
        postJsonAs(customer, "/api/support/ask", QUESTION)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
    }

    private void cancelledOrder(Actor customer, boolean paid) {
        var order = TestOrders.placed(customer.id(), newRestaurant().id());
        if (paid) {
            order.markPaid();
        }
        order.cancel(Role.RESTAURANT);
        orders.save(order);
    }

    /** Paid 30 minutes ago, and the restaurant has still not accepted it. */
    private Long lateOrder(Actor customer) {
        var order = TestOrders.placed(customer.id(), newRestaurant().id());
        order.markPaid();
        Long orderId = orders.save(order).getId();
        jdbc.sql("UPDATE orders SET created_at = created_at - INTERVAL 30 MINUTE, paid_at = paid_at - INTERVAL 30 MINUTE "
                + "WHERE id = :id").param("id", orderId).update();
        return orderId;
    }
}
