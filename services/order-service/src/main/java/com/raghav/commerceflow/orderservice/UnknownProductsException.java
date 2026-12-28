package com.raghav.commerceflow.orderservice;

import java.util.List;

class UnknownProductsException extends RuntimeException {
    private final List<String> skus;

    UnknownProductsException(List<String> skus) {
        super("Unknown product SKUs: " + String.join(", ", skus) + ".");
        this.skus = List.copyOf(skus);
    }

    List<String> skus() {
        return skus;
    }
}
