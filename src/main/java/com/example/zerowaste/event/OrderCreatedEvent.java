package com.example.zerowaste.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Published after an order is created. Carries plain values only, so listeners
 * running after the transaction commits do not touch detached JPA entities.
 */
public record OrderCreatedEvent(
        Long orderId,
        LocalDateTime orderDate,
        String buyerEmail,
        String buyerName,
        String sellerEmail,
        String sellerName,
        BigDecimal totalPrice,
        List<Line> items
) {
    public record Line(String productTitle, int quantity, BigDecimal totalPrice) {
    }
}
