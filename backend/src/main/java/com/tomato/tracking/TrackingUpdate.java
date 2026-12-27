package com.tomato.tracking;

import com.tomato.common.GeoPoint;
import com.tomato.order.OrderStatus;

import java.time.Instant;

/**
 * Everything a customer sees about their order right now.
 *
 * @param riderLocation empty until a rider accepts, and after the order is finished
 * @param etaMinutes    empty when the order is finished
 */
public record TrackingUpdate(
        Long orderId,
        OrderStatus status,
        Long riderId,
        GeoPoint riderLocation,
        Long etaMinutes,
        Long etaSeconds,
        Instant sentAt) {

    public boolean orderFinished() {
        return status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED;
    }
}
