package com.tomato;

import com.tomato.common.GeoPoint;
import com.tomato.order.Order;
import com.tomato.order.OrderItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Builds orders that can be saved straight to the database. */
public final class TestOrders {

    private TestOrders() {
    }

    public static Order placed(Long customerId, Long restaurantId) {
        return new Order(customerId, restaurantId, List.of(new OrderItem("Idli", 1, new BigDecimal("60.00"))),
                new GeoPoint(12.98, 77.60), UUID.randomUUID().toString(), "hash");
    }
}
