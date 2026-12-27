package com.tomato.order;

import com.tomato.auth.Role;
import com.tomato.common.ApiException;
import com.tomato.common.GeoPoint;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long customerId;

    private Long restaurantId;

    /** Empty until a rider accepts the order. */
    private Long riderId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrderStatus status = OrderStatus.PLACED;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @ElementCollection
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    @BatchSize(size = 100) // loads the items of a whole list of orders together
    private List<OrderItem> items = new ArrayList<>();

    private BigDecimal total;

    @Embedded
    @AttributeOverride(name = "lat", column = @Column(name = "dropoff_lat"))
    @AttributeOverride(name = "lng", column = @Column(name = "dropoff_lng"))
    private GeoPoint dropoff;

    private String idempotencyKey;

    /** Fingerprint of the original request, to spot a key being reused for a different order. */
    @JdbcTypeCode(SqlTypes.CHAR)
    private String requestHash;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = createdAt;

    // When each step happened; empty for steps the order has not reached.
    private Instant paidAt;
    private Instant acceptedAt;
    private Instant readyAt;
    private Instant assignedAt;
    private Instant pickedUpAt;
    private Instant deliveredAt;
    private Instant cancelledAt;

    /** Empty unless the order was cancelled. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Role cancelledBy;

    protected Order() {
    }

    public Order(Long customerId, Long restaurantId, List<OrderItem> items, GeoPoint dropoff,
                 String idempotencyKey, String requestHash) {
        this.customerId = customerId;
        this.restaurantId = restaurantId;
        this.items = new ArrayList<>(items);
        this.total = items.stream().map(OrderItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        this.dropoff = dropoff;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    /** The only way to change the status, so an illegal transition can never be saved. */
    public void moveTo(OrderStatus next) {
        if (!status.canMoveTo(next)) {
            throw ApiException.conflict("ILLEGAL_TRANSITION",
                    "An order cannot go from " + status + " to " + next);
        }
        if (next == OrderStatus.ACCEPTED && paymentStatus != PaymentStatus.PAID) {
            throw ApiException.conflict("PAYMENT_REQUIRED", "The order cannot be accepted before it is paid");
        }
        if (next == OrderStatus.PICKED_UP && riderId == null) {
            throw ApiException.conflict("RIDER_REQUIRED", "The order cannot be picked up before a rider accepts it");
        }
        this.status = next;
        this.updatedAt = Instant.now();
        switch (next) {
            case ACCEPTED -> acceptedAt = updatedAt;
            case READY -> readyAt = updatedAt;
            case PICKED_UP -> pickedUpAt = updatedAt;
            case DELIVERED -> deliveredAt = updatedAt;
            case CANCELLED -> cancelledAt = updatedAt;
            default -> {
                // PLACED is createdAt.
            }
        }
    }

    public void cancel(Role by) {
        moveTo(OrderStatus.CANCELLED);
        this.cancelledBy = by;
    }

    public void assignRider(Long riderId) {
        if (status != OrderStatus.READY || this.riderId != null) {
            throw ApiException.conflict("ORDER_NOT_AVAILABLE", "This order no longer needs a rider");
        }
        this.riderId = riderId;
        this.updatedAt = Instant.now();
        this.assignedAt = updatedAt;
    }

    public void markPaid() {
        if (paymentStatus == PaymentStatus.PAID) {
            return;
        }
        this.paymentStatus = PaymentStatus.PAID;
        this.updatedAt = Instant.now();
        this.paidAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Long getRestaurantId() {
        return restaurantId;
    }

    public Long getRiderId() {
        return riderId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public GeoPoint getDropoff() {
        return dropoff;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getReadyAt() {
        return readyAt;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getPickedUpAt() {
        return pickedUpAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public Role getCancelledBy() {
        return cancelledBy;
    }
}
