package com.tomato.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** The "app" section of application.yml. */
@ConfigurationProperties("app")
public record AppProperties(Jwt jwt, Admin admin, Payment payment, Location location, Dispatch dispatch,
                            Support support, RateLimit rateLimit) {

    public record Jwt(String secret, Duration expiresIn) {

        private static final int MIN_SECRET_LENGTH = 32;

        public Jwt {
            if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
                throw new IllegalArgumentException("JWT_SECRET must be at least 32 characters");
            }
        }
    }

    public record Admin(String email, String password) {
    }

    public record Payment(String webhookSecret) {

        public Payment {
            if (webhookSecret == null || webhookSecret.isBlank()) {
                throw new IllegalArgumentException("WEBHOOK_SECRET must be set");
            }
        }
    }

    public record Location(Duration offlineAfter) {
    }

    /**
     * @param radiusKm       how far from the restaurant to look for riders
     * @param batchDropoffKm how close two customers must be for one rider to take both orders
     * @param offerTimeout   how long a rider has to accept
     * @param retryDelay     how long an order waits before searching again when no rider is free
     * @param workers        how many threads read the queue; 0 turns dispatch off
     * @param surgeRefresh   how often to compare waiting orders with free riders
     */
    public record Dispatch(double radiusKm, double batchDropoffKm, Duration offerTimeout, Duration retryDelay,
                           int workers, Duration surgeRefresh) {
    }

    /**
     * @param apiKey  empty turns AI off
     * @param baseUrl any API in the OpenAI chat completions format
     */
    public record Support(String apiKey, String model, String baseUrl) {
    }

    /** Requests allowed per minute, per user (or per IP address before login). */
    public record RateLimit(int perUser, int support, int auth) {
    }
}
