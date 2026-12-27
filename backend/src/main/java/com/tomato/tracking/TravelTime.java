package com.tomato.tracking;

import com.tomato.common.GeoPoint;

import java.time.Duration;

/** Estimates how long a rider takes between two points. */
public final class TravelTime {

    private static final double AVERAGE_SPEED_KMH = 25;
    /** Roads are longer than a straight line. */
    private static final double ROAD_FACTOR = 1.3;

    private TravelTime() {
    }

    public static Duration between(GeoPoint from, GeoPoint to) {
        double hours = from.distanceKmTo(to) * ROAD_FACTOR / AVERAGE_SPEED_KMH;
        return Duration.ofSeconds(Math.round(hours * 3600));
    }
}
