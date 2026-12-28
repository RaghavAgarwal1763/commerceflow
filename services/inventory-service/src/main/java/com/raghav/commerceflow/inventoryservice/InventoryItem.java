package com.raghav.commerceflow.inventoryservice;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_items")
class InventoryItem {
    // Assigned business key: the SKU comes from the client, not from a database sequence.
    @Id
    @Column(length = 64)
    String sku;

    @Column(nullable = false)
    int quantity;

    protected InventoryItem() {
    }
}
