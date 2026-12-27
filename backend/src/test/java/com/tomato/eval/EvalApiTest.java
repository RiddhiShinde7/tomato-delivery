package com.tomato.eval;

import com.tomato.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EvalApiTest extends ApiTest {

    @Test
    void createsActorsWhoseTokensWork() throws Exception {
        ResultActions result = postJson("/api/eval/actors", """
                {"riders": 3, "restaurants": 1, "customers": 2,
                 "near": {"lat": 12.97, "lng": 77.59}, "rider_capacity": 2}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riders.length()").value(3))
                .andExpect(jsonPath("$.riders[0].capacity").value(2))
                .andExpect(jsonPath("$.restaurants.length()").value(1))
                .andExpect(jsonPath("$.customers.length()").value(2));

        Integer customerId = read(result, "$.customers[0].id");
        String token = read(result, "$.customers[0].token");
        // 404 rather than 401 shows the token was accepted.
        getAs(new Actor(customerId.longValue(), token), "/api/orders/999999999").andExpect(status().isNotFound());
    }

    @Test
    void actorTypesThatAreLeftOutDefaultToNone() throws Exception {
        postJson("/api/eval/actors", "{\"riders\": 1, \"near\": {\"lat\": 12.97, \"lng\": 77.59}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riders[0].capacity").value(2))
                .andExpect(jsonPath("$.customers.length()").value(0));
    }
}
