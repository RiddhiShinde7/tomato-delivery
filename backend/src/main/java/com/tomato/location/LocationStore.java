package com.tomato.location;

import com.tomato.common.GeoPoint;
import com.tomato.config.AppProperties;
import org.springframework.data.domain.Sort;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands.GeoLocation;
import org.springframework.data.redis.connection.RedisGeoCommands.GeoSearchCommandArgs;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The latest position of every rider, kept only in Redis.
 *
 * <p>A ping overwrites two small entries in memory and never touches MySQL, which is what lets
 * thousands of riders ping every 5 seconds.
 */
@Component
public class LocationStore {

    /** Redis GEO set: rider id and position. */
    private static final String POSITIONS = "riders:positions";
    /** Redis sorted set: rider id, scored by the time of their last ping in milliseconds. */
    private static final String LAST_SEEN = "riders:last-seen";

    /** Enough to find a free rider without reading the whole city. */
    private static final int MAX_NEARBY = 200;

    private final StringRedisTemplate redis;
    private final Duration offlineAfter;

    public LocationStore(StringRedisTemplate redis, AppProperties properties) {
        this.redis = redis;
        this.offlineAfter = properties.location().offlineAfter();
    }

    public void save(Long riderId, GeoPoint position) {
        save(riderId, position, Instant.now());
    }

    void save(Long riderId, GeoPoint position, Instant seenAt) {
        String id = riderId.toString();
        redis.opsForGeo().add(POSITIONS, new Point(position.lng(), position.lat()), id);
        redis.opsForZSet().add(LAST_SEEN, id, seenAt.toEpochMilli());
    }

    /** Riders inside the radius who are online, nearest first. */
    public List<Long> findOnlineNear(GeoPoint centre, double radiusKm) {
        GeoResults<GeoLocation<String>> nearby = redis.opsForGeo().search(POSITIONS,
                GeoReference.fromCoordinate(centre.lng(), centre.lat()),
                new Distance(radiusKm, Metrics.KILOMETERS),
                GeoSearchCommandArgs.newGeoSearchArgs().sort(Sort.Direction.ASC).limit(MAX_NEARBY));
        if (nearby == null || nearby.getContent().isEmpty()) {
            return List.of();
        }
        List<String> ids = nearby.getContent().stream().map(result -> result.getContent().getName()).toList();
        List<Double> lastSeen = redis.opsForZSet().score(LAST_SEEN, ids.toArray());

        double oldestOnlineTime = oldestOnlineTime();
        return IntStream.range(0, ids.size())
                .filter(i -> lastSeen.get(i) != null && lastSeen.get(i) >= oldestOnlineTime)
                .mapToObj(i -> Long.valueOf(ids.get(i)))
                .toList();
    }

    public Optional<GeoPoint> find(Long riderId) {
        List<Point> positions = redis.opsForGeo().position(POSITIONS, riderId.toString());
        if (positions == null || positions.isEmpty() || positions.get(0) == null) {
            return Optional.empty();
        }
        Point point = positions.get(0);
        return Optional.of(new GeoPoint(point.getY(), point.getX()));
    }

    /** Every online rider's position, for the operations map. */
    public Map<Long, GeoPoint> findAllOnline() {
        Set<String> online = redis.opsForZSet().rangeByScore(LAST_SEEN, oldestOnlineTime(), Double.MAX_VALUE);
        if (online == null || online.isEmpty()) {
            return Map.of();
        }
        List<String> ids = List.copyOf(online);
        List<Point> points = redis.opsForGeo().position(POSITIONS, ids.toArray(String[]::new));
        Map<Long, GeoPoint> positions = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            if (points.get(i) != null) {
                positions.put(Long.valueOf(ids.get(i)), new GeoPoint(points.get(i).getY(), points.get(i).getX()));
            }
        }
        return positions;
    }

    /** Forgets riders who went silent, so the nearest-rider search stays small. */
    public void removeOffline() {
        Set<String> offline = redis.opsForZSet().rangeByScore(LAST_SEEN, 0, oldestOnlineTime() - 1);
        if (offline != null && !offline.isEmpty()) {
            redis.opsForZSet().remove(POSITIONS, offline.toArray());
            redis.opsForZSet().remove(LAST_SEEN, offline.toArray());
        }
    }

    private double oldestOnlineTime() {
        return Instant.now().minus(offlineAfter).toEpochMilli();
    }
}
