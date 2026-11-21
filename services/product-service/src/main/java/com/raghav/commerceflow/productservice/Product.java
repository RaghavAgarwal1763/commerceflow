package com.raghav.commerceflow.productservice;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = 64)
    String sku;

    @Column(nullable = false, length = 200)
    String name;

    @Column(nullable = false, precision = 12, scale = 2)
    BigDecimal price;

    protected Product() {
    }

    Product(String sku, String name, BigDecimal price) {
        this.sku = sku;
        this.name = name;
        this.price = price.setScale(2, RoundingMode.UNNECESSARY);
    }
}
