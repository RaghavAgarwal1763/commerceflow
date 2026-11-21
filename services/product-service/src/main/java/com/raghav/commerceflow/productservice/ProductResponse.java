package com.raghav.commerceflow.productservice;

import java.math.BigDecimal;

public record ProductResponse(long id, String sku, String name, BigDecimal price) {
    static ProductResponse from(Product product) {
        return new ProductResponse(product.id, product.sku, product.name, product.price);
    }
}
