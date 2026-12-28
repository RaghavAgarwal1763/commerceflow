# Database Changes

Every schema or database-configuration change is recorded here, newest last. Each
service owns its own database; no service reads another service's tables.

Code is written on a machine without PostgreSQL. A change stays **Pending** until its
PostgreSQL integration tests pass against a real database (`-Ppostgres-it verify`).

| Status | Meaning |
| --- | --- |
| ✅ Verified | Migration ran and the service's `*IT` tests passed on PostgreSQL |
| ⏳ Pending | Written and compiled; not yet run against PostgreSQL |

## Databases

| Service | Database | Role | Env vars (app / IT) |
| --- | --- | --- | --- |
| product-service | `commerceflow_product` | `commerceflow_product` | `PRODUCT_DB_*` / `PRODUCT_IT_DB_*` |
| inventory-service | `commerceflow_inventory` | `commerceflow_inventory` | `INVENTORY_DB_*` / `INVENTORY_IT_DB_*` |
| order-service | `commerceflow_order` | `commerceflow_order` | `ORDER_DB_*` / `ORDER_IT_DB_*` |

## Changelog

| # | Service | Migration | Change | Why | Status |
| --- | --- | --- | --- | --- | --- |
| 1 | product-service | `V1__create_products.sql` | `products` table: identity `id`, `sku` with `uk_products_sku` unique constraint, `price NUMERIC(12,2)` with `price >= 0` check | Catalog storage; the named unique constraint decides concurrent duplicate SKUs (`409`) | ⏳ Pending |
| 2 | inventory-service | `V1__create_inventory_items.sql` | New database. `inventory_items` table: `sku VARCHAR(64)` primary key, `quantity INTEGER` with `quantity >= 0` check | Stock per SKU; SKU primary key lets `INSERT ... ON CONFLICT` upsert atomically | ⏳ Pending |
| 3 | product-service | — (no migration) | New query `findBySkuIn` (`WHERE sku IN (...)`) | Batch lookup for Order Service; served by the existing `uk_products_sku` index | ⏳ Pending |
| 4 | order-service | `V1__create_orders.sql` | New database. `orders` (identity `id`, `status` check `PENDING`, `total_amount NUMERIC(19,2)`, `created_at TIMESTAMPTZ`) and `order_lines` (FK `fk_order_lines_order`, unique `(order_id, sku)`, snapshot `product_name`/`unit_price`, `quantity > 0`) | Store priced orders; the unique index also serves lookups by `order_id` (PostgreSQL does not index FKs automatically) | ⏳ Pending |

## Verify on a PostgreSQL machine

Create one empty, disposable database per service for tests, then from the repository root:

```powershell
$env:PRODUCT_IT_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_product_it'
$env:PRODUCT_IT_DB_USERNAME = '<role>'
$env:INVENTORY_IT_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_inventory_it'
$env:INVENTORY_IT_DB_USERNAME = '<role>'
$env:ORDER_IT_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_order_it'
$env:ORDER_IT_DB_USERNAME = '<role>'
# Set *_IT_DB_PASSWORD too if the role needs one.
mvn -Ppostgres-it verify
```

Then mark the rows ✅ with the date. Never edit a migration that has run on any
database: Flyway stores a checksum and refuses to start if an applied file changes.
Add a new `V<n>__...sql` file instead.

## Rules

- Schema changes go through Flyway only; Hibernate runs with `ddl-auto=validate`.
- Name constraints explicitly (`uk_`, `ck_`, `fk_`) so error handling can match them.
- Record the change here in the same commit as the migration.
