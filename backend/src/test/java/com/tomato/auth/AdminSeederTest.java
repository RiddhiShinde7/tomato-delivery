package com.tomato.auth;

import com.tomato.ApiTest;
import com.tomato.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AdminSeederTest extends ApiTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void createsTheAdminOnceHoweverOftenTheAppStarts() {
        String email = "boss-" + UUID.randomUUID() + "@example.com";
        long before = users.count();

        seed(email.toUpperCase(), "a-long-password");
        seed(email, "another-password");

        User admin = users.findByEmail(email).orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(passwordEncoder.matches("a-long-password", admin.getPasswordHash())).isTrue();
        assertThat(users.count()).isEqualTo(before + 1);
    }

    @Test
    void doesNothingWithoutBothSettings() {
        long before = users.count();
        seed("", "");
        seed("half@example.com", "");
        assertThat(users.count()).isEqualTo(before);
    }

    private void seed(String email, String password) {
        var settings = new AppProperties(null, new AppProperties.Admin(email, password), null, null, null, null, null);
        new AdminSeeder(settings, users, passwordEncoder).run(null);
    }
}
