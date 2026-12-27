package com.tomato.order;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.order.OrderDtos.ChangeStatusRequest;
import com.tomato.order.OrderDtos.CreateOrderRequest;
import com.tomato.order.OrderDtos.OrderList;
import com.tomato.order.OrderDtos.OrderResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final int MAX_KEY_LENGTH = 255;

    private final OrderService orderService;
    private final IdempotentOrderCreator orderCreator;

    public OrderController(OrderService orderService, IdempotentOrderCreator orderCreator) {
        this.orderService = orderService;
        this.orderCreator = orderCreator;
    }

    /** Returns 201 for a new order, or 200 with the original order when the request is a retry. */
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<OrderResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                @RequestHeader("Idempotency-Key") String idempotencyKey,
                                                @Valid @RequestBody CreateOrderRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw ApiException.badRequest("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must be 1 to 255 characters");
        }
        var result = orderCreator.create(CurrentUser.from(jwt).id(), idempotencyKey, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.order());
    }

    /** Your 50 newest orders: as a customer, restaurant or rider. Admins see everyone's. */
    @GetMapping
    public OrderList list(@AuthenticationPrincipal Jwt jwt) {
        return orderService.list(CurrentUser.from(jwt));
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.get(CurrentUser.from(jwt), id);
    }

    @PostMapping("/{id}/status")
    public OrderResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @Valid @RequestBody ChangeStatusRequest request) {
        return orderService.changeStatus(CurrentUser.from(jwt), id, request.status());
    }
}
