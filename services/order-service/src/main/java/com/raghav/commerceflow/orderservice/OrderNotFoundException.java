package com.raghav.commerceflow.orderservice;

class OrderNotFoundException extends RuntimeException {
    OrderNotFoundException(long id) {
        super("Order " + id + " was not found.");
    }
}
