package com.raghav.commerceflow.inventoryservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
class InventoryController {
    // Same SKU format that Product Service accepts.
    static final String SKU_PATTERN = "[A-Za-z0-9][A-Za-z0-9._-]*";

    private final InventoryService service;

    InventoryController(InventoryService service) {
        this.service = service;
    }

    @PutMapping("/{sku}")
    StockResponse setStock(@PathVariable @Size(max = 64) @Pattern(regexp = SKU_PATTERN) String sku,
                           @Valid @RequestBody SetStockRequest request) {
        return service.setStock(sku, request.quantity());
    }

    @GetMapping("/{sku}")
    StockResponse find(@PathVariable @Size(max = 64) @Pattern(regexp = SKU_PATTERN) String sku) {
        return service.find(sku);
    }
}
