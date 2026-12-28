package com.raghav.commerceflow.inventoryservice;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface InventoryRepository extends JpaRepository<InventoryItem, String> {

    /**
     * Inserts or overwrites stock in one atomic statement. A findById-then-save sequence
     * would let two concurrent first writes for the same SKU both try to INSERT, and one
     * would fail on the primary key. PostgreSQL resolves the conflict inside the database.
     */
    @Modifying
    @Query(value = """
            INSERT INTO inventory_items (sku, quantity) VALUES (:sku, :quantity)
            ON CONFLICT (sku) DO UPDATE SET quantity = EXCLUDED.quantity
            """, nativeQuery = true)
    void upsert(String sku, int quantity);
}
