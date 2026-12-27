package com.tomato.common;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * A position on the map, used both in JSON and in database tables.
 *
 * <p>Latitude stops at 85 because that is the limit of Redis GEO.
 */
@Embeddable
public record GeoPoint(
        @NotNull @DecimalMin("-85") @DecimalMax("85") Double lat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {

    private static final double EARTH_RADIUS_KM = 6371;

    /** Straight-line distance, using the haversine formula. */
    public double distanceKmTo(GeoPoint other) {
        double latDistance = Math.toRadians(other.lat - lat);
        double lngDistance = Math.toRadians(other.lng - lng);
        double a = Math.pow(Math.sin(latDistance / 2), 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
                * Math.pow(Math.sin(lngDistance / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
