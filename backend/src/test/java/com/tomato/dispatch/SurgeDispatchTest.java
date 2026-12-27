package com.tomato.dispatch;

import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import com.tomato.surge.SurgeLevel;
import com.tomato.tracking.TrackingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What changes when there are not enough riders. One degree of latitude is about 111 km. */
class SurgeDispatchTest extends DispatchTestBase {

    private static final double SEVEN_KM = 0.063;

    @Autowired
    private TrackingService tracking;

    @Test
    void ordersPilingUpWithNoRidersIsASurge() throws Exception {
        newReadyOrders(2);
        surge.refresh();
        assertThat(surge.levelAt(restaurant.id())).isEqualTo(SurgeLevel.NORMAL);

        newReadyOrders(1);
        surge.refresh();
        assertThat(surge.levelAt(restaurant.id())).isEqualTo(SurgeLevel.SURGE);
    }

    @Test
    void enoughFreeRidersMeansNoSurge() throws Exception {
        newReadyOrders(3);
        newRider(0.001, 1);
        newRider(0.002, 1);
        surge.refresh();
        assertThat(surge.levelAt(restaurant.id())).isEqualTo(SurgeLevel.BUSY);

        newRider(0.003, 1);
        surge.refresh();
        assertThat(surge.levelAt(restaurant.id())).isEqualTo(SurgeLevel.NORMAL);
    }

    @Test
    void ordersAlreadyOfferedToARiderAreNotWaiting() throws Exception {
        for (int i = 1; i <= 3; i++) {
            newRider(0.001 * i, 1);
        }
        newReadyOrders(3);
        worker.processDueJobs();

        surge.refresh();

        assertThat(surge.levelAt(restaurant.id())).isEqualTo(SurgeLevel.NORMAL);
    }

    @Test
    void neighbouringRestaurantsShareTheSameRiders() throws Exception {
        newReadyOrders(2);
        Actor neighbour = newRestaurant();
        newReadyOrder(neighbour, new GeoPoint(12.98, 77.60));

        surge.refresh();

        assertThat(surge.levelAt(neighbour.id())).isEqualTo(SurgeLevel.SURGE);
    }

    @Test
    void ridersFurtherAwayAreAskedOnlyDuringASurge() throws Exception {
        Actor farAway = newRider(SEVEN_KM, 2);
        newReadyOrders(3);
        worker.processDueJobs();
        openOffers(farAway).andExpect(jsonPath("$.offers.length()").value(0));

        surge.refresh();
        makeAllJobsDue();
        worker.processDueJobs();

        openOffers(farAway).andExpect(jsonPath("$.offers.length()").value(2)); // and no more than they can carry
    }

    @Test
    void customersAreToldToExpectALongerWait() throws Exception {
        Long orderId = newReadyOrder();
        Actor admin = newUser(Role.ADMIN);
        int normally = etaMinutes(orderId);

        newReadyOrders(2);
        surge.refresh();

        assertThat(etaMinutes(orderId) - normally).isEqualTo(10);
        getAs(admin, "/api/ops/overview").andExpect(status().isOk())
                .andExpect(jsonPath("$.busy_areas[0].restaurant_id").value(restaurant.id()))
                .andExpect(jsonPath("$.busy_areas[0].level").value("SURGE"))
                .andExpect(jsonPath("$.busy_areas[0].waiting_orders").value(3))
                .andExpect(jsonPath("$.busy_areas[0].free_riders").value(0));
    }

    private void newReadyOrders(int count) throws Exception {
        for (int i = 0; i < count; i++) {
            newReadyOrder();
        }
    }

    private int etaMinutes(Long orderId) {
        return tracking.currentState(orderId).etaMinutes().intValue();
    }}
