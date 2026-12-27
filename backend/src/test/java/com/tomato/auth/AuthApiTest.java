package com.tomato.auth;

import com.tomato.ApiTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import java.time.Duration;
import java.time.Instant;
import com.tomato.rider.RiderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends ApiTest {

    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private RiderRepository riders;

    private final String email = UUID.randomUUID() + "@example.com";

    @Test
    void registersThenLogsIn() throws Exception {
        register("CUSTOMER")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        login("password123").andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        login("wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void anEmailCanBeRegisteredOnce() throws Exception {
        register("CUSTOMER");
        register("RIDER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("EMAIL_TAKEN"));
    }

    @Test
    void nobodyCanRegisterAsAdmin() throws Exception {
        register("ADMIN").andExpect(status().isForbidden());
    }

    @Test
    void restaurantsMustGiveALocation() throws Exception {
        register("RESTAURANT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("LOCATION_REQUIRED"));
    }

    @Test
    void aForgedTokenIsRejectedInTheStandardFormat() throws Exception {
        mvc.perform(get("/api/orders/1").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void ridersCanSayHowManyOrdersTheyCarry() throws Exception {
        assertThat(capacityOf(register("RIDER"))).isEqualTo(2);

        String body = """
                {"name": "Van", "email": "van-%s", "password": "password123", "role": "RIDER", "rider_capacity": 5}
                """.formatted(email);
        assertThat(capacityOf(postJson("/api/auth/register", body))).isEqualTo(5);
    }

    private int capacityOf(ResultActions registered) throws Exception {
        Integer id = read(registered, "$.id");
        return riders.findById(id.longValue()).orElseThrow().getCapacity();
    }

    @Test
    void emailsIgnoreCapitalLettersAndSpaces() throws Exception {
        register("CUSTOMER");
        postJson("/api/auth/login", """
                {"email": " %s ", "password": "password123"}
                """.formatted(email.toUpperCase())).andExpect(status().isOk());
    }

    @Test
    void anUnknownEmailLooksTheSameAsAWrongPassword() throws Exception {
        register("CUSTOMER");
        String wrongPassword = read(login("wrong-password"), "$.error.message");
        String unknownEmail = read(postJson("/api/auth/login",
                "{\"email\": \"nobody@example.com\", \"password\": \"password123\"}"), "$.error.message");
        assertThat(unknownEmail).isEqualTo(wrongPassword); // so nobody can find out who has an account
    }

    @Test
    void passwordsAreStoredHashed() throws Exception {
        register("CUSTOMER");
        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash())
                .startsWith("$2").doesNotContain("password123");
    }

    @Test
    void anExpiredTokenIsRejected() throws Exception {
        Instant yesterday = Instant.now().minus(Duration.ofDays(1));
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().subject("1").claim("role", "ADMIN")
                        .issuedAt(yesterday).expiresAt(yesterday.plusSeconds(60)).build())).getTokenValue();

        mvc.perform(get("/api/orders").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions register(String role) throws Exception {
        return postJson("/api/auth/register", """
                {"name": "Asha", "email": "%s", "password": "password123", "role": "%s"}
                """.formatted(email, role));
    }

    private ResultActions login(String password) throws Exception {
        return postJson("/api/auth/login", """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password));
    }
}
