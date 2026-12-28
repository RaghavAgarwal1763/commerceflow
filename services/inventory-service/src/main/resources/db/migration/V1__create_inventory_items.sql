-- One row per SKU. SKU is Product Service's business key, not its database ID.
CREATE TABLE inventory_items (
    sku VARCHAR(64) PRIMARY KEY,
    quantity INTEGER NOT NULL,
    CONSTRAINT ck_inventory_items_quantity_nonnegative CHECK (quantity >= 0)
);
