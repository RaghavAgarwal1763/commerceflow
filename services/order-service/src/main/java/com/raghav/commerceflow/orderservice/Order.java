package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** Aggregate root: lines are created, saved and read only through their order. */
@Entity
@Table(name = "orders") // ORDER is a reserved SQL keyword.
class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // STRING, not ORDINAL: reordering enum constants must never change stored meaning.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    OrderStatus status;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    BigDecimal totalAmount;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    List<OrderLine> lines = new ArrayList<>();

    protected Order() {
    }

    /** Creates a pending order; the total is derived from the lines, never supplied by a client. */
    static Order place(List<PricedLine> pricedLines, Instant createdAt) {
        Order order = new Order();
        order.status = OrderStatus.PENDING;
        order.createdAt = createdAt;
        order.totalAmount = BigDecimal.ZERO.setScale(2);
        for (PricedLine line : pricedLines) {
            OrderLine orderLine = new OrderLine(order, line);
            order.lines.add(orderLine);
            order.totalAmount = order.totalAmount.add(orderLine.lineTotal());
        }
        return order;
    }

    /** A product line after its price has been looked up from Product Service. */
    record PricedLine(String sku, String productName, BigDecimal unitPrice, int quantity) {
    }
}
