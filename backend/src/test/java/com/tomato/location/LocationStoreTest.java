package com.tomato.location;

import com.tomato.ApiTest;
import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LocationStoreTest extends ApiTest {

    private static final GeoPoint CENTRE = new GeoPoint(12.97, 77.59);

    @Autowired
    private LocationStore locations;
    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void forgetAllRiders() {
        redis.delete(redis.keys("riders:*"));
    }

    @Test
    void findsRidersInTheRadiusNearestFirst() {
        locations.save(1L, new GeoPoint(12.99, 77.59)); // about 2.2 km away
        locations.save(2L, new GeoPoint(12.975, 77.59)); // about 0.6 km away
        locations.save(3L, new GeoPoint(13.50, 77.59)); // about 59 km away

        assertThat(locations.findOnlineNear(CENTRE, 5)).containsExactly(2L, 1L);
    }

    @Test
    void ridersSilentForAMinuteAreOffline() {
        locations.save(1L, CENTRE, Instant.now().minusSeconds(61));
        locations.save(2L, CENTRE, Instant.now().minusSeconds(50));

        assertThat(locations.findOnlineNear(CENTRE, 5)).containsExactly(2L);

        locations.removeOffline();
        assertThat(locations.find(1L)).isEmpty();
        assertThat(locations.find(2L)).isPresent();
    }

    @Test
    void theLatestPingReplacesTheOneBefore() {
        locations.save(1L, new GeoPoint(13.50, 77.59));
        locations.save(1L, CENTRE);

        assertThat(locations.findOnlineNear(CENTRE, 5)).containsExactly(1L);
        assertThat(locations.find(1L).orElseThrow().distanceKmTo(CENTRE)).isLessThan(0.01);
    }

    @Test
    void theMapOfOnlineRidersLeavesOutSilentOnes() {
        assertThat(locations.findAllOnline()).isEmpty();

        locations.save(1L, CENTRE, Instant.now().minusSeconds(61));
        locations.save(2L, CENTRE);

        assertThat(locations.findAllOnline()).containsOnlyKeys(2L);
        assertThat(locations.find(99L)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"91, 77", "-91, 77", "12, 181", "12, -181"})
    void positionsOffTheMapAreRejected(double lat, double lng) throws Exception {
        Actor rider = newUser(Role.RIDER);
        postJsonAs(rider, "/api/riders/" + rider.id() + "/location", "{\"lat\": %s, \"lng\": %s}".formatted(lat, lng))
                .andExpect(status().isBadRequest());
        assertThat(locations.find(rider.id())).isEmpty();
    }

    @Test
    void aRiderCanOnlyUpdateTheirOwnLocation() throws Exception {
        Actor rider = newUser(Role.RIDER);
        String body = "{\"lat\": 12.97, \"lng\": 77.59}";

        postJsonAs(rider, "/api/riders/" + rider.id() + "/location", body).andExpect(status().isOk());
        assertThat(locations.find(rider.id())).isPresent();

        postJsonAs(rider, "/api/riders/999/location", body).andExpect(status().isForbidden());
        postJsonAs(rider, "/api/riders/" + rider.id() + "/location", "{\"lat\": 12.97}")
                .andExpect(status().isBadRequest());
    }
}
