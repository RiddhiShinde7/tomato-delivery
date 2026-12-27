package com.tomato.config;

import com.tomato.ApiTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpenApiDocsTest extends ApiTest {

    @Test
    void docsShowTheSameFieldNamesAsTheApi() throws Exception {
        String schema = "$.components.schemas.CreateOrderRequest.properties";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(schema + ".restaurant_id").exists())
                .andExpect(jsonPath(schema + ".restaurantId").doesNotExist());
    }
}
