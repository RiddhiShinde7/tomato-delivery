package com.tomato.demo;

import com.tomato.ApiTest;
import com.tomato.TestOrders;
import com.tomato.auth.Role;
import com.tomato.order.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DemoApiTest extends ApiTest {

    @Autowired
    private OrderRepository orders;

    @Test
    void visitorsCanSignInWithADemoAccount() throws Exception {
        mvc.perform(get("/api/demo")).andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts.length()").value(DemoData.ACCOUNTS.size()));

        postJson("/api/auth/login", """
                {"email": "asha@demo.tomato", "password": "%s"}""".formatted(DemoData.PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Asha"));
    }

    @Test
    void payingMarksTheOrderPaidAndIsSafeToRepeat() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Long orderId = newOrder(customer, newRestaurant());

        String payUrl = "/api/demo/orders/" + orderId + "/pay";
        postJsonAs(customer, payUrl, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.payment_status").value("PAID"))
                .andExpect(jsonPath("$.timeline.paid_at").exists());
        postJsonAs(customer, payUrl, "").andExpect(status().isOk());
    }

    @Test
    void onlyTheCustomerWhoOrderedCanPay() throws Exception {
        Actor customer = newUser(Role.CUSTOMER);
        Actor restaurant = newRestaurant();
        String payUrl = "/api/demo/orders/" + newOrder(customer, restaurant) + "/pay";

        postJsonAs(newUser(Role.CUSTOMER), payUrl, "").andExpect(status().isForbidden());
        postJsonAs(restaurant, payUrl, "").andExpect(status().isForbidden());
    }

    @Test
    void everyWebsiteAddressLoadsTheWebsite() throws Exception {
        mvc.perform(get("/app/customer/orders/5")).andExpect(forwardedUrl("/index.html"));
    }

    private Long newOrder(Actor customer, Actor restaurant) {
        return orders.save(TestOrders.placed(customer.id(), restaurant.id())).getId();
    }
}
