package com.tomato.order;

import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderListTest extends ApiTest {

    @Autowired
    private OrderRepository orders;

    @Test
    void customersAndRestaurantsSeeOnlyTheirOwnOrdersNewestFirst() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Actor restaurant = newRestaurant();
        Long older = save(customer, restaurant);
        Long newer = save(customer, newRestaurant());

        getAs(customer, "/api/orders").andExpect(status().isOk())
                .andExpect(jsonPath("$.orders.length()").value(2))
                .andExpect(jsonPath("$.orders[0].id").value(newer))
                .andExpect(jsonPath("$.orders[1].id").value(older))
                .andExpect(jsonPath("$.orders[1].restaurant_name").value("Test restaurant"));
        getAs(restaurant, "/api/orders")
                .andExpect(jsonPath("$.orders.length()").value(1))
                .andExpect(jsonPath("$.orders[0].id").value(older));
        getAs(newUser(Role.CUSTOMER), "/api/orders").andExpect(jsonPath("$.orders.length()").value(0));
    }

    @Test
    void adminsSeeEveryonesOrders() throws Exception {
        Long id = save(newUser(Role.CUSTOMER), newRestaurant());
        getAs(newUser(Role.ADMIN), "/api/orders").andExpect(jsonPath("$.orders[0].id").value(id));
    }

    @Test
    void listingNeedsAToken() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/orders")).andExpect(status().isUnauthorized());
    }

    private Long save(Actor customer, Actor restaurant) {
        return orders.save(TestOrders.placed(customer.id(), restaurant.id())).getId();
    }
}
