package com.tomato.tracking;

import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.dispatch.Offer;
import com.tomato.dispatch.OfferRepository;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrackingApiTest extends ApiTest {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private OfferRepository offers;
    @Autowired
    private RiderRepository riders;

    @Test
    void aCustomerSeesTheWholeDeliveryLive() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Actor rider = newUser(Role.RIDER);
        riders.save(new Rider(rider.id(), 2));
        Long orderId = readyOrder(customer);
        Long offerId = offers.save(new Offer(orderId, rider.id(), Instant.now().plusSeconds(30))).getId();

        MockHttpServletResponse stream = getAs(customer, "/api/orders/" + orderId + "/track")
                .andExpect(status().isOk()).andReturn().getResponse();
        waitFor(stream, "event:status", "\"status\":\"READY\"", "\"eta_minutes\":");

        postJsonAs(rider, "/api/riders/" + rider.id() + "/offers/" + offerId + "/accept", "");
        waitFor(stream, "event:rider_assigned", "\"rider_id\":" + rider.id());

        postJsonAs(rider, "/api/riders/" + rider.id() + "/location", "{\"lat\": 12.971, \"lng\": 77.591}");
        waitFor(stream, "event:location", "\"rider_location\":{\"lat\":12.97");

        changeStatus(rider, orderId, "PICKED_UP");
        waitFor(stream, "\"status\":\"PICKED_UP\"");
        changeStatus(rider, orderId, "DELIVERED");
        waitFor(stream, "\"status\":\"DELIVERED\"");
    }

    @Test
    void strangersCannotTrackAnOrder() throws Exception {
        Long orderId = readyOrder(newUser(Role.CUSTOMER));

        mvc.perform(get("/api/orders/" + orderId + "/track")
                        .header("Authorization", "Bearer " + newUser(Role.CUSTOMER).token())
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    private Long readyOrder(Actor customer) {
        Order order = TestOrders.placed(customer.id(), newRestaurant().id());
        order.markPaid();
        order.moveTo(OrderStatus.ACCEPTED);
        order.moveTo(OrderStatus.READY);
        return orders.save(order).getId();
    }

    private void changeStatus(Actor actor, Long orderId, String status) throws Exception {
        postJsonAs(actor, "/api/orders/" + orderId + "/status", "{\"status\": \"" + status + "\"}")
                .andExpect(status().isOk());
    }

    private void waitFor(MockHttpServletResponse stream, String... expected) {
        await().until(() -> {
            String received = stream.getContentAsString();
            for (String text : expected) {
                if (!received.contains(text)) {
                    return false;
                }
            }
            return true;
        });
    }
}
