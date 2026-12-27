package com.tomato.order;

import com.tomato.ApiTest;
import com.tomato.Race;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

/** Two people changing the same order at the same moment. */
class OrderRaceTest extends ApiTest {

    @Autowired
    private OrderRepository orders;

    @RepeatedTest(10)
    void whenTheCustomerCancelsAsTheRestaurantAcceptsTheOrderEndsUpConsistent() throws Exception {
        Actor buyer = newUser(Role.CUSTOMER);
        Actor restaurant = newRestaurant();
        Long orderId = paidOrder(buyer, restaurant);

        List<Integer> statuses = Race.run(List.of(
                change(buyer, orderId, "CANCELLED"), change(restaurant, orderId, "ACCEPTED")));

        // Exactly one wins: a cancelled order cannot be accepted, nor an accepted one cancelled by the customer.
        assertThat(statuses).containsOnlyOnce(200);
        Order order = orders.findById(orderId).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(
                statuses.get(0) == 200 ? OrderStatus.CANCELLED : OrderStatus.ACCEPTED);
        assertThat(order.getAcceptedAt() == null).isEqualTo(order.getCancelledAt() != null);
    }

    @RepeatedTest(5)
    void pressingAButtonManyTimesChangesTheStatusOnce() throws Exception {
        Actor restaurant = newRestaurant();
        Long orderId = paidOrder(newUser(Role.CUSTOMER), restaurant);

        List<Integer> statuses = Race.run(Collections.nCopies(8, change(restaurant, orderId, "ACCEPTED")));

        assertThat(statuses).containsOnlyOnce(200);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(7);
    }

    private Long paidOrder(Actor buyer, Actor restaurant) {
        Order order = TestOrders.placed(buyer.id(), restaurant.id());
        order.markPaid();
        return orders.save(order).getId();
    }

    private Callable<Integer> change(Actor actor, Long orderId, String status) {
        return () -> postJsonAs(actor, "/api/orders/" + orderId + "/status", "{\"status\": \"" + status + "\"}")
                .andReturn().getResponse().getStatus();
    }
}
