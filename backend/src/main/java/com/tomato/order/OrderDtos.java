package com.tomato.order;

import com.tomato.auth.Role;
import com.tomato.common.GeoPoint;
import com.tomato.restaurant.Restaurant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request and response bodies for the order endpoints. */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotNull Long restaurantId,
            @NotEmpty @Size(max = 50) List<@Valid @NotNull ItemRequest> items,
            @NotNull @Valid GeoPoint dropoff) {
    }

    public record ItemRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @Min(1) @Max(100) Integer quantity,
            @NotNull @DecimalMin("0.01") @Digits(integer = 5, fraction = 2) BigDecimal price) {
    }

    public record ChangeStatusRequest(@NotNull OrderStatus status) {
    }

    public record OrderResponse(
            Long id,
            OrderStatus status,
            BigDecimal total,
            PaymentStatus paymentStatus,
            Long customerId,
            Long restaurantId,
            String restaurantName,
            GeoPoint pickup,
            Long riderId,
            List<OrderItem> items,
            GeoPoint dropoff,
            Role cancelledBy,
            Timeline timeline,
            Instant createdAt,
            Instant updatedAt) {

        /** Must be called inside a transaction, because items are loaded when first read. */
        static OrderResponse from(Order order, Restaurant restaurant) {
            return new OrderResponse(order.getId(), order.getStatus(), order.getTotal(), order.getPaymentStatus(),
                    order.getCustomerId(), restaurant.getId(), restaurant.getName(), restaurant.getLocation(),
                    order.getRiderId(), List.copyOf(order.getItems()), order.getDropoff(), order.getCancelledBy(),
                    Timeline.of(order),
                    order.getCreatedAt(), order.getUpdatedAt());
        }
    }

    public record OrderList(List<OrderResponse> orders) {
    }

    /** When each step happened; empty for steps the order has not reached. */
    public record Timeline(Instant paidAt, Instant acceptedAt, Instant readyAt, Instant assignedAt,
                           Instant pickedUpAt, Instant deliveredAt, Instant cancelledAt) {

        static Timeline of(Order order) {
            return new Timeline(order.getPaidAt(), order.getAcceptedAt(), order.getReadyAt(), order.getAssignedAt(),
                    order.getPickedUpAt(), order.getDeliveredAt(), order.getCancelledAt());
        }
    }
}
