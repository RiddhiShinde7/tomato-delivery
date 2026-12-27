package com.tomato.dispatch;

import com.tomato.common.GeoPoint;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Giving a second order to a rider who is already collecting one from the same restaurant. */
class BatchingTest extends DispatchTestBase {

    private static final GeoPoint CUSTOMER = new GeoPoint(12.980, 77.600);
    private static final GeoPoint NEIGHBOUR = new GeoPoint(12.985, 77.600); // about 0.6 km away
    private static final GeoPoint FAR_CUSTOMER = new GeoPoint(12.950, 77.600); // about 3.3 km away

    @Test
    void aNeighboursOrderGoesToTheRiderAlreadyCollecting() throws Exception {
        Actor collecting = riderCollectingAnOrder(2);
        Actor nearer = newRider(0.001, 2);

        Long second = newReadyOrder(restaurant, NEIGHBOUR);
        worker.processDueJobs();

        openOffers(collecting).andExpect(jsonPath("$.offers[0].order_id").value(second));
        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(0));
    }

    @Test
    void anOrderForACustomerFarAwayGoesToTheNearestRider() throws Exception {
        Actor collecting = riderCollectingAnOrder(2);
        Actor nearer = newRider(0.001, 2);

        newReadyOrder(restaurant, FAR_CUSTOMER);
        worker.processDueJobs();

        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(1));
        openOffers(collecting).andExpect(jsonPath("$.offers.length()").value(0));
    }

    @Test
    void anOrderFromAnotherRestaurantIsNotBatched() throws Exception {
        riderCollectingAnOrder(2);
        Actor nearer = newRider(0.001, 2);

        newReadyOrder(newRestaurant(), NEIGHBOUR);
        worker.processDueJobs();

        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(1));
    }

    @Test
    void aFullRiderIsNeverGivenAnotherOrder() throws Exception {
        Actor full = riderCollectingAnOrder(1);
        Actor nearer = newRider(0.001, 2);

        newReadyOrder(restaurant, NEIGHBOUR);
        worker.processDueJobs();

        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(1));
        assertThat(activeOrders(full)).isEqualTo(1);
    }

    @Test
    void aRiderWhoHasLeftTheRestaurantIsNotSentBack() throws Exception {
        Actor rider = riderCollectingAnOrder(2);
        Long first = orderCarriedBy(rider);
        changeStatus(rider, first, "PICKED_UP").andExpect(status().isOk());
        Actor nearer = newRider(0.001, 2);

        newReadyOrder(restaurant, NEIGHBOUR);
        worker.processDueJobs();

        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(1));
    }

    @Test
    void ifTheCollectingRiderIgnoresTheOfferSomeoneElseIsAsked() throws Exception {
        Actor collecting = riderCollectingAnOrder(2);
        Actor nearer = newRider(0.001, 2);
        newReadyOrder(restaurant, NEIGHBOUR);
        worker.processDueJobs();

        expireAllOffers();
        makeAllJobsDue();
        worker.processDueJobs();

        openOffers(nearer).andExpect(jsonPath("$.offers.length()").value(1));
        openOffers(collecting).andExpect(jsonPath("$.offers.length()").value(0));
    }

    @Test
    void bothBatchedOrdersAreDeliveredAndTheRiderIsFreeAgain() throws Exception {
        Actor rider = riderCollectingAnOrder(2);
        Long first = orderCarriedBy(rider);
        Long second = newReadyOrder(restaurant, NEIGHBOUR);
        worker.processDueJobs();
        accept(rider, firstOffer(rider)).andExpect(status().isOk());
        assertThat(activeOrders(rider)).isEqualTo(2);

        for (Long order : new Long[]{first, second}) {
            changeStatus(rider, order, "PICKED_UP").andExpect(status().isOk());
        }
        for (Long order : new Long[]{first, second}) {
            changeStatus(rider, order, "DELIVERED").andExpect(status().isOk());
        }
        assertThat(activeOrders(rider)).isZero();
    }

    /** About 2 km from the restaurant, so anyone else in these tests is nearer. */
    private Actor riderCollectingAnOrder(int capacity) throws Exception {
        Actor rider = newRider(0.018, capacity);
        newReadyOrder(restaurant, CUSTOMER);
        worker.processDueJobs();
        accept(rider, firstOffer(rider)).andExpect(status().isOk());
        return rider;
    }

    private Long orderCarriedBy(Actor rider) {
        return jdbc.sql("SELECT id FROM orders WHERE rider_id = :id").param("id", rider.id())
                .query(Long.class).single();
    }
}
