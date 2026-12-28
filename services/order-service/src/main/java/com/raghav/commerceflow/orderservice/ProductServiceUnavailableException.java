package com.raghav.commerceflow.orderservice;

class ProductServiceUnavailableException extends RuntimeException {
    ProductServiceUnavailableException(Throwable cause) {
        super("Product Service is unavailable; try again later.", cause);
    }
}
