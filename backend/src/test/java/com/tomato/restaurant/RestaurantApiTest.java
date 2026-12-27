package com.tomato.restaurant;

import com.tomato.ApiTest;
import com.tomato.auth.Role;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RestaurantApiTest extends ApiTest {

    @Test
    void customersSeeRestaurantsTheyCanOrderFrom() throws Exception {
        Actor testOnly = newRestaurant(); // nobody can sign in to it

        getAs(newUser(Role.CUSTOMER), "/api/restaurants").andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurants[*].name").value(hasItem("Dosa Corner")))
                .andExpect(jsonPath("$.restaurants[*].id").value(not(hasItem(testOnly.id().intValue()))))
                .andExpect(jsonPath("$.restaurants[0].surge").value("NORMAL"))
                .andExpect(jsonPath("$.restaurants[0].extra_minutes").value(0));
    }

    @Test
    void listingNeedsAToken() throws Exception {
        mvc.perform(get("/api/restaurants")).andExpect(status().isUnauthorized());
    }
}
