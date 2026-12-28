package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(long id, String status, BigDecimal totalAmount, Instant createdAt, List<Line> lines) {

    public record Line(String sku, String productName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    static OrderResponse from(Order order) {
        List<Line> lines = order.lines.stream()
                .map(line -> new Line(line.sku, line.productName, line.unitPrice, line.quantity, line.lineTotal()))
                .toList();
        return new OrderResponse(order.id, order.status.name(), order.totalAmount, order.createdAt, lines);
    }
}
