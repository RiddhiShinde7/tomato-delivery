package com.tomato.dispatch;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;

/**
 * A queue stored in MySQL. A job means "look at this order at this time".
 *
 * <p>Keeping it in the same database means an order becoming READY and its job are saved in one
 * transaction, so an order can never be ready without being queued.
 */
@Component
public class DispatchQueue {

    /** If a worker crashes, its job becomes visible to the others again after this long. */
    private static final Duration LEASE = Duration.ofSeconds(5);

    private final JdbcClient jdbc;

    public DispatchQueue(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Adds the order to the queue, or moves its existing job to a new time. */
    @Transactional
    public void schedule(Long orderId, Duration delay) {
        jdbc.sql("""
                        INSERT INTO dispatch_jobs (order_id, run_at)
                        VALUES (:orderId, UTC_TIMESTAMP(6) + INTERVAL :micros MICROSECOND)
                        ON DUPLICATE KEY UPDATE run_at = UTC_TIMESTAMP(6) + INTERVAL :micros MICROSECOND
                        """)
                .param("orderId", orderId)
                .param("micros", delay.toNanos() / 1000)
                .update();
    }

    /** Takes the next job that is due. SKIP LOCKED makes parallel workers take different jobs. */
    @Transactional
    public Optional<Long> claimNext() {
        Optional<Long> orderId = jdbc.sql("""
                        SELECT order_id FROM dispatch_jobs
                        WHERE run_at <= UTC_TIMESTAMP(6)
                        ORDER BY run_at LIMIT 1
                        FOR UPDATE SKIP LOCKED
                        """)
                .query(Long.class)
                .optional();
        orderId.ifPresent(id -> schedule(id, LEASE));
        return orderId;
    }

    @Transactional
    public void remove(Long orderId) {
        jdbc.sql("DELETE FROM dispatch_jobs WHERE order_id = :orderId").param("orderId", orderId).update();
    }
}
