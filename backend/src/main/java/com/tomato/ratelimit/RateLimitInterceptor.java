package com.tomato.ratelimit;

import com.tomato.common.ApiException;
import com.tomato.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;

/** Counts each caller's requests per minute in Redis, and answers 429 once they pass the limit. */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
    private static final int WINDOW_SECONDS = 60;

    private record Rule(String name, int limit) {
    }

    private final StringRedisTemplate redis;
    private final AppProperties.RateLimit limits;

    public RateLimitInterceptor(StringRedisTemplate redis, AppProperties properties) {
        this.redis = redis;
        this.limits = properties.rateLimit();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Rule rule = ruleFor(request.getRequestURI());
        long now = Instant.now().getEpochSecond();
        String key = "rate:" + rule.name() + ":" + caller(request) + ":" + now / WINDOW_SECONDS;

        long used = count(key);
        response.setHeader("X-RateLimit-Limit", String.valueOf(rule.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, rule.limit() - used)));
        if (used > rule.limit()) {
            response.setHeader("Retry-After", String.valueOf(WINDOW_SECONDS - now % WINDOW_SECONDS));
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many requests, try again soon");
        }
        return true;
    }

    private Rule ruleFor(String path) {
        if (path.startsWith("/api/support/")) {
            return new Rule("support", limits.support()); // each question costs money
        }
        if (path.startsWith("/api/auth/")) {
            return new Rule("auth", limits.auth()); // slows down password guessing
        }
        return new Rule("api", limits.perUser());
    }

    private String caller(HttpServletRequest request) {
        Principal user = request.getUserPrincipal();
        return user != null ? "user-" + user.getName() : "ip-" + request.getRemoteAddr();
    }

    private long count(String key) {
        try {
            Long used = redis.opsForValue().increment(key);
            if (used != null && used == 1) {
                redis.expire(key, Duration.ofSeconds(WINDOW_SECONDS));
            }
            return used == null ? 0 : used;
        } catch (DataAccessException e) {
            // Better to serve requests without a limit than to refuse everyone.
            log.warn("Rate limiting is off because Redis cannot be reached", e);
            return 0;
        }
    }
}
