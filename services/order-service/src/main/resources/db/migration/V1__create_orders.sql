CREATE TABLE orders (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    -- 19 digits: 20 lines x 1000 units x the largest product price still fits.
    total_amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING')),
    CONSTRAINT ck_orders_total_amount_nonnegative CHECK (total_amount >= 0)
);

-- Product name and price are copied (snapshotted) when the order is placed,
-- so later catalog changes never rewrite an existing order.
CREATE TABLE order_lines (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id BIGINT NOT NULL,
    sku VARCHAR(64) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    quantity INTEGER NOT NULL,
    CONSTRAINT fk_order_lines_order FOREIGN KEY (order_id) REFERENCES orders (id),
    -- Also serves "lines of order X" lookups: order_id is the leading index column.
    -- PostgreSQL does not index foreign-key columns automatically.
    CONSTRAINT uk_order_lines_order_sku UNIQUE (order_id, sku),
    CONSTRAINT ck_order_lines_quantity_positive CHECK (quantity > 0),
    CONSTRAINT ck_order_lines_unit_price_nonnegative CHECK (unit_price >= 0)
);
