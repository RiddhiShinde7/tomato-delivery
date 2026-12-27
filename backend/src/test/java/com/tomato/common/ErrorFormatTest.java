package com.tomato.common;

import com.tomato.ApiTest;
import com.tomato.auth.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Whatever goes wrong, clients get the same JSON shape. */
class ErrorFormatTest extends ApiTest {

    @Test
    void aMissingTokenIs401() throws Exception {
        mvc.perform(get("/api/orders/1")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.error.message").isNotEmpty())
                .andExpect(jsonPath("$.error.details").isArray());
    }

    @Test
    void anUnknownAddressIs404() throws Exception {
        getAs(newUser(Role.CUSTOMER), "/api/nothing-here").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void theWrongMethodIs405() throws Exception {
        String token = newUser(Role.CUSTOMER).token();
        mvc.perform(delete("/api/orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void anIdThatIsNotANumberIs400() throws Exception {
        getAs(newUser(Role.CUSTOMER), "/api/orders/abc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PARAMETER"));
    }

    @Test
    void brokenJsonIs400() throws Exception {
        postJson("/api/auth/login", "{oops").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
    }

    @Test
    void invalidFieldsAreNamedAsTheyAreInTheJson() throws Exception {
        postJson("/api/auth/register", """
                {"name": "R", "email": "r@example.com", "password": "long-enough", "role": "RIDER", "rider_capacity": 0}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[0].field").value("rider_capacity"));
    }

    @Test
    void anUnexpectedErrorDoesNotRevealItsCause() {
        var response = new GlobalExceptionHandler()
                .handleEverythingElse(new IllegalStateException("password=secret at Database.java:42"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().error().message()).isEqualTo("Something went wrong");
    }
}
