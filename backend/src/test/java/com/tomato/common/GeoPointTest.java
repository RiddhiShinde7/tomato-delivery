package com.tomato.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoPointTest {

    private static final GeoPoint BENGALURU = new GeoPoint(12.9716, 77.5946);
    private static final GeoPoint CHENNAI = new GeoPoint(13.0827, 80.2707);

    @Test
    void measuresKnownDistances() {
        assertThat(BENGALURU.distanceKmTo(CHENNAI)).isCloseTo(290, within(3.0));
        assertThat(new GeoPoint(0.0, 0.0).distanceKmTo(new GeoPoint(1.0, 0.0))).isCloseTo(111.2, within(0.1));
    }

    @Test
    void theDistanceIsTheSameBothWaysAndZeroToItself() {
        assertThat(BENGALURU.distanceKmTo(CHENNAI)).isCloseTo(CHENNAI.distanceKmTo(BENGALURU), within(1e-9));
        assertThat(BENGALURU.distanceKmTo(BENGALURU)).isZero();
    }
}
