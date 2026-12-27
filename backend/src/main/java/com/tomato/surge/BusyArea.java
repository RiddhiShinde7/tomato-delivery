package com.tomato.surge;

import com.tomato.common.GeoPoint;

/** A restaurant that is short of riders right now. The counts cover everything within the search radius. */
public record BusyArea(Long restaurantId, String restaurantName, GeoPoint location, SurgeLevel level,
                       long waitingOrders, long freeRiders) {
}
