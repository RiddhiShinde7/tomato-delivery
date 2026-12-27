package com.tomato.ratelimit;

import com.tomato.common.ApiException;
import com.tomato.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitInterceptorTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final Map<String, Long> counters = new HashMap<>();
    private final RateLimitInterceptor limiter = new RateLimitInterceptor(redis,
            new AppProperties(null, null, null, null, null, null, new AppProperties.RateLimit(5, 2, 3)));

    RateLimitInterceptorTest() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment(anyString())).thenAnswer(call -> counters.merge(call.getArgument(0), 1L, Long::sum));
    }

    @Test
    void theRequestAfterTheLastAllowedOneIsRefused() {
        assertThat(allowedRequests("/api/orders", "1.1.1.1")).isEqualTo(5);
        assertThat(allowedRequests("/api/support/ask", "1.1.1.1")).isEqualTo(2);
        assertThat(allowedRequests("/api/auth/login", "1.1.1.1")).isEqualTo(3);
    }

    @Test
    void oneCallerCannotUseUpAnothersLimit() {
        allowedRequests("/api/orders", "1.1.1.1");
        assertThat(allowedRequests("/api/orders", "2.2.2.2")).isEqualTo(5);
    }

    @Test
    void callersCanSeeHowManyRequestsTheyHaveLeft() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        limiter.preHandle(request("/api/orders", "1.1.1.1"), response, new Object());

        assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("5");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("4");
    }

    @Test
    void theApiKeepsWorkingWhenRedisIsDown() {
        when(values.increment(anyString())).thenThrow(new RedisConnectionFailureException("down"));
        assertThat(limiter.preHandle(request("/api/orders", "1.1.1.1"), new MockHttpServletResponse(), new Object()))
                .isTrue();
    }

    /** Sends requests until one is refused, and says how many were allowed. */
    private int allowedRequests(String path, String ip) {
        int allowed = 0;
        for (int i = 0; i < 100; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            try {
                limiter.preHandle(request(path, ip), response, new Object());
                allowed++;
            } catch (ApiException e) {
                assertThat(e.getCode()).isEqualTo("RATE_LIMITED");
                assertThat(Integer.parseInt(response.getHeader("Retry-After"))).isBetween(1, 60);
                return allowed;
            }
        }
        return allowed;
    }

    private MockHttpServletRequest request(String path, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRemoteAddr(ip);
        return request;
    }
}
