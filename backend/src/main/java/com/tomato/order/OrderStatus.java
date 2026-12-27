package com.tomato.order;

import java.util.Set;

/**
 * The order state machine:
 * <pre>
 * PLACED -> ACCEPTED -> READY -> PICKED_UP -> DELIVERED
 *    \         |         /
 *     +--> CANCELLED <--+
 * </pre>
 */
public enum OrderStatus {
    PLACED,
    ACCEPTED,
    READY,
    PICKED_UP,
    DELIVERED,
    CANCELLED;

    public boolean canMoveTo(OrderStatus next) {
        return allowedNext().contains(next);
    }

    private Set<OrderStatus> allowedNext() {
        return switch (this) {
            case PLACED -> Set.of(ACCEPTED, CANCELLED);
            case ACCEPTED -> Set.of(READY, CANCELLED);
            case READY -> Set.of(PICKED_UP, CANCELLED);
            case PICKED_UP -> Set.of(DELIVERED);
            case DELIVERED, CANCELLED -> Set.of();
        };
    }
}
