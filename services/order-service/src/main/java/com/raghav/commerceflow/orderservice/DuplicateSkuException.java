package com.raghav.commerceflow.orderservice;

class DuplicateSkuException extends RuntimeException {
    DuplicateSkuException(String sku) {
        super("SKU " + sku + " appears more than once; send one line per SKU.");
    }
}
