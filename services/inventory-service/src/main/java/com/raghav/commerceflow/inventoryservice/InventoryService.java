package com.raghav.commerceflow.inventoryservice;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryService {
    private final InventoryRepository repository;

    InventoryService(InventoryRepository repository) {
        this.repository = repository;
    }

    /**
     * Sets the absolute on-hand quantity. Last write wins: this is an admin "stock count"
     * operation, not a reservation, so it does not read-modify-write the old value.
     */
    @Transactional
    public StockResponse setStock(String sku, int quantity) {
        repository.upsert(sku, quantity);
        return new StockResponse(sku, quantity);
    }

    @Transactional(readOnly = true)
    public StockResponse find(String sku) {
        return repository.findById(sku).map(StockResponse::from)
                .orElseThrow(() -> new StockNotFoundException(sku));
    }
}
