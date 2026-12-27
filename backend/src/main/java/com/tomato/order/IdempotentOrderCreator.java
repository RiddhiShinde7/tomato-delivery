package com.tomato.order;

import com.tomato.order.OrderDtos.CreateOrderRequest;
import com.tomato.order.OrderDtos.OrderResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Makes order creation safe to retry: the same Idempotency-Key always returns the same order.
 *
 * <p>This is separate from {@link OrderService} on purpose. When two identical requests race, the
 * database rejects the second insert and rolls back its transaction, so the winner's order must be
 * read in a new transaction.
 */
@Component
public class IdempotentOrderCreator {

    /** @param created false when the order already existed */
    public record Result(OrderResponse order, boolean created) {
    }

    private final OrderService orderService;
    private final JsonMapper jsonMapper;

    public IdempotentOrderCreator(OrderService orderService, JsonMapper jsonMapper) {
        this.orderService = orderService;
        this.jsonMapper = jsonMapper;
    }

    public Result create(Long customerId, String idempotencyKey, CreateOrderRequest request) {
        String requestHash = hash(request);

        Optional<OrderResponse> existing = orderService.findExisting(customerId, idempotencyKey, requestHash);
        if (existing.isPresent()) {
            return new Result(existing.get(), false);
        }

        try {
            return new Result(orderService.create(customerId, idempotencyKey, requestHash, request), true);
        } catch (DataIntegrityViolationException e) {
            // Another request with the same key was saved a moment before this one.
            OrderResponse winner = orderService.findExisting(customerId, idempotencyKey, requestHash)
                    .orElseThrow(() -> e);
            return new Result(winner, false);
        }
    }

    private String hash(CreateOrderRequest request) {
        try {
            byte[] json = jsonMapper.writeValueAsString(request).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in Java", e);
        }
    }
}
