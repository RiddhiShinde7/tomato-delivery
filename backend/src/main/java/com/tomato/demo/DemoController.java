package com.tomato.demo;

import com.tomato.auth.CurrentUser;
import com.tomato.auth.Role;
import com.tomato.order.OrderDtos.OrderResponse;
import com.tomato.order.OrderService;
import com.tomato.payment.MockPaymentProvider;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** What the website needs to be tried out without real accounts or money. */
@RestController
@ConditionalOnProperty("app.demo.enabled")
public class DemoController {

    public record DemoAccount(Role role, String name, String email) {
    }

    public record DemoInfo(String password, List<DemoAccount> accounts) {
    }

    private final OrderService orders;
    private final MockPaymentProvider paymentProvider;

    public DemoController(OrderService orders, MockPaymentProvider paymentProvider) {
        this.orders = orders;
        this.paymentProvider = paymentProvider;
    }

    @GetMapping("/api/demo")
    @SecurityRequirements // no token needed
    public DemoInfo info() {
        return new DemoInfo(DemoData.PASSWORD, DemoData.ACCOUNTS.stream()
                .map(account -> new DemoAccount(account.role(), account.name(), account.email()))
                .toList());
    }

    /** Pays with pretend money. The order is marked paid by the signed webhook, as with a real provider. */
    @PostMapping("/api/demo/orders/{id}/pay")
    @PreAuthorize("hasRole('CUSTOMER')")
    public OrderResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        CurrentUser user = CurrentUser.from(jwt);
        OrderResponse order = orders.get(user, id);
        paymentProvider.pay(order.id(), order.total());
        return orders.get(user, id);
    }
}
