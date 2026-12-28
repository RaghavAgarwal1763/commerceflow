package com.raghav.commerceflow.inventoryservice;

public record StockResponse(String sku, int quantity) {
    static StockResponse from(InventoryItem item) {
        return new StockResponse(item.sku, item.quantity);
    }
}
