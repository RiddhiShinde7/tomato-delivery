package com.tomato.payment;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** A webhook event that has been processed. */
@Entity
@Table(name = "payment_events")
public class PaymentEventRecord {

    @Id
    private String id;

    private Long orderId;

    private BigDecimal amount;

    private Instant createdAt = Instant.now();

    protected PaymentEventRecord() {
    }

    public PaymentEventRecord(String id, Long orderId, BigDecimal amount) {
        this.id = id;
        this.orderId = orderId;
        this.amount = amount;
    }
}
