package com.tomato.order;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public record OrderItem(String name, int quantity, BigDecimal price) {

    public BigDecimal lineTotal() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
