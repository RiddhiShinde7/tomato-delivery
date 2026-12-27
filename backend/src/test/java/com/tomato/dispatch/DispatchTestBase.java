package com.tomato.dispatch;

import com.tomato.ApiTest;
import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import com.tomato.location.LocationStore;
import com.tomato.order.Order;
import com.tomato.order.OrderItem;
import com.tomato.order.OrderRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import com.tomato.surge.SurgeMonitor;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Everything a test needs to run dispatch by hand. The restaurant is at (12.97, 77.59). */
abstract class DispatchTestBase extends ApiTest {

    @Autowired
    protected DispatchWorker worker;
    @Autowired
    protected DispatchService dispatchService;
    @Autowired
    protected OrderRepository orders;
    @Autowired
    protected RiderRepository riders;
    @Autowired
    protected LocationStore locations;
    @Autowired
    protected StringRedisTemplate redis;
    @Autowired
    protected JdbcClient jdbc;
    @Autowired
    protected SurgeMonitor surge;

    protected Actor restaurant;

    @BeforeEach
    void startWithNoRidersAndAnEmptyQueue() {
        redis.delete(redis.keys("riders:*"));
        jdbc.sql("DELETE FROM dispatch_jobs").update();
        // Orders left waiting by other tests would count as demand.
        jdbc.sql("UPDATE orders SET status = 'CANCELLED' WHERE status = 'READY'").update();
        surge.refresh();
        restaurant = newRestaurant();
    }

    /** @param distance how far north of the restaurant, in degrees; 0.01 is about 1.1 km */
    protected Actor newRider(double distance, int capacity) {
        Actor rider = newUser(Role.RIDER);
        riders.save(new Rider(rider.id(), capacity));
        locations.save(rider.id(), new GeoPoint(12.97 + distance, 77.59));
        return rider;
    }

    protected Long newReadyOrder() throws Exception {
        return newReadyOrder(restaurant, new GeoPoint(12.98, 77.60));
    }

    protected Long newReadyOrder(Actor restaurant, GeoPoint dropoff) throws Exception {
        Order order = new Order(newUser(Role.CUSTOMER).id(), restaurant.id(),
                List.of(new OrderItem("Idli", 1, new BigDecimal("60.00"))), dropoff,
                UUID.randomUUID().toString(), "hash");
        order.markPaid();
        Long orderId = orders.save(order).getId();
        changeStatus(restaurant, orderId, "ACCEPTED").andExpect(status().isOk());
        changeStatus(restaurant, orderId, "READY").andExpect(status().isOk());
        return orderId;
    }

    protected Callable<Void> runWorker() {
        return () -> {
            worker.processDueJobs();
            return null;
        };
    }

    protected void makeAllJobsDue() {
        jdbc.sql("UPDATE dispatch_jobs SET run_at = UTC_TIMESTAMP(6)").update();
    }

    protected void expireAllOffers() {
        jdbc.sql("UPDATE offers SET expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND WHERE status = 'PENDING'").update();
    }

    protected ResultActions openOffers(Actor rider) throws Exception {
        return getAs(rider, "/api/riders/" + rider.id() + "/offers").andExpect(status().isOk());
    }

    protected Integer firstOffer(Actor rider) throws Exception {
        return read(openOffers(rider), "$.offers[0].offer_id");
    }

    protected ResultActions accept(Actor rider, Integer offerId) throws Exception {
        return postJsonAs(rider, "/api/riders/" + rider.id() + "/offers/" + offerId + "/accept", "");
    }

    protected ResultActions changeStatus(Actor actor, Long orderId, String status) throws Exception {
        return postJsonAs(actor, "/api/orders/" + orderId + "/status", "{\"status\": \"" + status + "\"}");
    }

    protected int activeOrders(Actor rider) {
        return riders.findById(rider.id()).orElseThrow().getActiveOrders();
    }

    protected List<Long> ordersWithALiveOffer(List<Long> orderIds) {
        return jdbc.sql("SELECT order_id FROM offers WHERE status IN ('PENDING', 'ACCEPTED') AND order_id IN (:ids)")
                .param("ids", orderIds).query(Long.class).list();
    }

    protected int liveOffers(Actor rider) {
        return jdbc.sql("SELECT COUNT(*) FROM offers WHERE status IN ('PENDING', 'ACCEPTED') AND rider_id = :id")
                .param("id", rider.id()).query(Integer.class).single();
    }
}
