package com.tomato.dispatch;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** One order offered to one rider for a limited time. */
@Entity
@Table(name = "offers")
public class Offer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;

    private Long riderId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OfferStatus status = OfferStatus.PENDING;

    private Instant expiresAt;

    private Instant createdAt = Instant.now();

    protected Offer() {
    }

    public Offer(Long orderId, Long riderId, Instant expiresAt) {
        this.orderId = orderId;
        this.riderId = riderId;
        this.expiresAt = expiresAt;
    }

    public boolean isPending() {
        return status == OfferStatus.PENDING;
    }

    public boolean isPastDeadline() {
        return !Instant.now().isBefore(expiresAt);
    }

    public void setStatus(OfferStatus status) {
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Long getRiderId() {
        return riderId;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
