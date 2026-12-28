package com.raghav.commerceflow.inventoryservice;

class StockNotFoundException extends RuntimeException {
    StockNotFoundException(String sku) {
        super("No stock record exists for SKU " + sku + ".");
    }
}
