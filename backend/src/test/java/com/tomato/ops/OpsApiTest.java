package com.tomato.ops;

import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import com.tomato.location.LocationStore;
import com.tomato.order.OrderRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsApiTest extends ApiTest {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private RiderRepository riders;
    @Autowired
    private LocationStore locations;

    @Test
    void theOverviewShowsOnlineRidersAndOrderCounts() throws Exception {
        orders.save(TestOrders.placed(newUser(Role.CUSTOMER).id(), newRestaurant().id()));
        Actor rider = newUser(Role.RIDER);
        riders.save(new Rider(rider.id(), 2));
        locations.save(rider.id(), new GeoPoint(12.97, 77.59));

        String thisRider = "$.online_riders[?(@.id == %d)]".formatted(rider.id());
        getAs(newUser(Role.ADMIN), "/api/ops/overview").andExpect(status().isOk())
                .andExpect(jsonPath("$.orders_by_status.PLACED").isNumber())
                .andExpect(jsonPath(thisRider + ".capacity").value(2))
                .andExpect(jsonPath(thisRider + ".active_orders").value(0));
    }

    @Test
    void onlyAdminsSeeTheOverview() throws Exception {
        getAs(newUser(Role.CUSTOMER), "/api/ops/overview").andExpect(status().isForbidden());
    }
}
