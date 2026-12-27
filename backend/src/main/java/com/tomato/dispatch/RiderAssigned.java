package com.tomato.dispatch;

/** Published when a rider accepts an order. The order stays READY until it is picked up. */
public record RiderAssigned(Long orderId) {
}
