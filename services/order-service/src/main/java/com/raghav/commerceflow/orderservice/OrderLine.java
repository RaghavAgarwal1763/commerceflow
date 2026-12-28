package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_lines")
class OrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    Order order;

    @Column(nullable = false, length = 64)
    String sku;

    @Column(name = "product_name", nullable = false, length = 200)
    String productName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    BigDecimal unitPrice;

    @Column(nullable = false)
    int quantity;

    protected OrderLine() {
    }

    OrderLine(Order order, Order.PricedLine line) {
        this.order = order;
        this.sku = line.sku();
        this.productName = line.productName();
        // Product Service guarantees at most two decimals; fail loudly if that contract breaks.
        this.unitPrice = line.unitPrice().setScale(2, RoundingMode.UNNECESSARY);
        this.quantity = line.quantity();
    }

    BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
