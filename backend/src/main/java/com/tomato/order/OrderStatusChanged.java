package com.tomato.order;

/** Published inside the transaction that changes the status, so listeners succeed or fail with it. */
public record OrderStatusChanged(Long orderId, OrderStatus status) {
}
