package com.raghav.commerceflow.productservice;

class ProductNotFoundException extends RuntimeException {
    ProductNotFoundException(long id) {
        super("Product " + id + " was not found.");
    }
}
