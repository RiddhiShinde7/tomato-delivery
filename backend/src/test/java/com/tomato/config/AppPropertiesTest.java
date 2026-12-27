package com.tomato.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The app refuses to start with unsafe settings, instead of running insecurely. */
class AppPropertiesTest {

    @Test
    void aShortTokenSecretIsRefused() {
        assertThatThrownBy(() -> new AppProperties.Jwt("too-short", Duration.ofHours(1)))
                .hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new AppProperties.Jwt(null, Duration.ofHours(1))).hasMessageContaining("JWT_SECRET");
    }

    @Test
    void aMissingWebhookSecretIsRefused() {
        assertThatThrownBy(() -> new AppProperties.Payment(" ")).hasMessageContaining("WEBHOOK_SECRET");
    }
}
