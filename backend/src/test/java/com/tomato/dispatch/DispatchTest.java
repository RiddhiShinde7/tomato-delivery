package com.tomato.dispatch;

import com.tomato.Race;
import com.tomato.auth.Role;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The restaurant is at (12.97, 77.59); a smaller distance puts a rider closer to it. */
class DispatchTest extends DispatchTestBase {

    // --- choosing a rider ---

    @Test
    void aReadyOrderIsOfferedToTheNearestRider() throws Exception {
        Actor far = newRider(0.02, 2);
        Actor near = newRider(0.001, 2);
        Long orderId = newReadyOrder();

        worker.processDueJobs();

        openOffers(near).andExpect(jsonPath("$.offers.length()").value(1))
                .andExpect(jsonPath("$.offers[0].order_id").value(orderId));
        openOffers(far).andExpect(jsonPath("$.offers.length()").value(0));
    }

    @Test
    void anOrderWaitsInTheQueueUntilARiderIsFree() throws Exception {
        newReadyOrder();
        worker.processDueJobs();

        Actor rider = newRider(0.001, 1);
        makeAllJobsDue();
        worker.processDueJobs();

        openOffers(rider).andExpect(jsonPath("$.offers.length()").value(1));
    }

    @Test
    void offerDetailsShowWhereToGoAndWhenTheOfferEnds() throws Exception {
        Actor rider = newRider(0.001, 1);
        Long orderId = newReadyOrder();
        worker.processDueJobs();

        String url = "/api/riders/" + rider.id() + "/offers/details";
        getAs(rider, url).andExpect(status().isOk())
                .andExpect(jsonPath("$.offers[0].order_id").value(orderId))
                .andExpect(jsonPath("$.offers[0].pickup.lat").value(12.97))
                .andExpect(jsonPath("$.offers[0].expires_at").exists());
        getAs(newRider(0.002, 1), url).andExpect(status().isForbidden());
    }

    // --- accepting ---

    @Test
    void anAcceptedOrderIsDeliveredAndFreesTheRider() throws Exception {
        Actor rider = newRider(0.001, 1);
        Long orderId = newReadyOrder();
        worker.processDueJobs();

        Integer offerId = firstOffer(rider);
        accept(rider, offerId).andExpect(status().isOk());
        accept(rider, offerId).andExpect(status().isOk()); // a retry is harmless
        assertThat(orders.findById(orderId).orElseThrow().getRiderId()).isEqualTo(rider.id());
        assertThat(activeOrders(rider)).isEqualTo(1);

        changeStatus(rider, orderId, "PICKED_UP").andExpect(status().isOk());
        changeStatus(rider, orderId, "DELIVERED").andExpect(status().isOk());
        assertThat(activeOrders(rider)).isZero();
    }

    @Test
    void acceptingAfterTheTimeoutFailsAndTheNextRiderIsAsked() throws Exception {
        Actor first = newRider(0.001, 2);
        Actor second = newRider(0.002, 2);
        newReadyOrder();
        worker.processDueJobs();
        Integer lateOffer = firstOffer(first);

        expireAllOffers();
        accept(first, lateOffer)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OFFER_EXPIRED"));

        makeAllJobsDue();
        worker.processDueJobs();
        accept(first, lateOffer).andExpect(status().isConflict());
        assertThat(activeOrders(first)).isZero();
        accept(second, firstOffer(second)).andExpect(status().isOk());
    }

    @Test
    void aRiderCannotAcceptSomeoneElsesOffer() throws Exception {
        Actor rider = newRider(0.001, 2);
        Actor other = newRider(0.002, 2);
        newReadyOrder();
        worker.processDueJobs();

        accept(other, firstOffer(rider)).andExpect(status().isNotFound());
    }

    @Test
    void cancellingWithdrawsTheOfferAndFreesTheRider() throws Exception {
        Actor rider = newRider(0.001, 1);
        Long orderId = newReadyOrder();
        worker.processDueJobs();
        Integer offerId = firstOffer(rider);

        changeStatus(newUser(Role.ADMIN), orderId, "CANCELLED").andExpect(status().isOk());

        accept(rider, offerId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OFFER_WITHDRAWN"));
        assertThat(activeOrders(rider)).isZero();
    }

    // --- races ---

    @Test
    void parallelWorkersNeverDoubleAssignOrOverloadARider() throws Exception {
        List<Actor> tenRiders = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            tenRiders.add(newRider(0.001 * i, 2));
        }
        List<Long> thirtyOrders = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            thirtyOrders.add(newReadyOrder());
        }

        Race.run(Collections.nCopies(8, runWorker()));

        // 10 riders with 2 slots each can take exactly 20 of the 30 orders.
        assertThat(tenRiders).allSatisfy(rider -> assertThat(activeOrders(rider)).isEqualTo(2));
        assertThat(ordersWithALiveOffer(thirtyOrders)).hasSize(20).doesNotHaveDuplicates();
    }

    @RepeatedTest(10)
    void acceptingAtTheVeryLastMomentNeverGivesAnOrderToTwoRiders() throws Exception {
        List<Actor> allRiders = new ArrayList<>();
        List<Long> allOrders = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            allRiders.add(newRider(0.001 * i, 2));
            allOrders.add(newReadyOrder());
        }
        worker.processDueJobs();

        // Offers expire a moment from now, while riders accept and workers move orders on.
        jdbc.sql("UPDATE offers SET expires_at = UTC_TIMESTAMP(6) + INTERVAL 40000 MICROSECOND WHERE status = 'PENDING'")
                .update();
        List<Callable<Void>> tasks = new ArrayList<>(Collections.nCopies(4, () -> {
            for (int i = 0; i < 10; i++) {
                allOrders.forEach(dispatchService::process);
            }
            return null;
        }));
        for (Actor rider : allRiders) {
            List<Integer> offerIds = read(openOffers(rider), "$.offers[*].offer_id");
            tasks.add(() -> {
                Thread.sleep(rider.id() % 10 * 8);
                for (Integer offerId : offerIds) {
                    accept(rider, offerId);
                }
                return null;
            });
        }
        Race.run(tasks);

        assertThat(ordersWithALiveOffer(allOrders)).doesNotHaveDuplicates();
        // An order's rider is always the one whose offer was accepted.
        assertThat(jdbc.sql("""
                SELECT COUNT(*) FROM orders o LEFT JOIN offers f ON f.order_id = o.id AND f.status = 'ACCEPTED'
                WHERE o.id IN (:orders) AND NOT (o.rider_id <=> f.rider_id)
                """).param("orders", allOrders).query(Integer.class).single()).isZero();
        // Slots in use always match the offers that are live.
        assertThat(allRiders).allSatisfy(rider ->
                assertThat(activeOrders(rider)).isEqualTo(liveOffers(rider)).isLessThanOrEqualTo(2));
    }
}
