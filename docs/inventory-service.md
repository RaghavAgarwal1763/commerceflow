# Inventory Service

Inventory Service owns how many units of each SKU are on hand. It has its own
PostgreSQL database and runs on port `8082`. Gateway exposes it at `/api/inventory/**`.

| Request | Response |
| --- | --- |
| `PUT /api/inventory/{sku}` with `{"quantity": 25}` | `200 OK` with `{"sku": "...", "quantity": 25}` |
| `GET /api/inventory/{sku}` | `200 OK` with the stock, or `404` Problem Detail |

`PUT` sets the absolute quantity (a stock count), creating the row if needed. It is
idempotent: sending the same request twice leaves the same state, so a client may retry
it safely. It always returns `200`, whether the row was created or updated.

SKUs use the Product Service format (letters, digits, `.`, `_`, `-`, starting with a
letter or digit, at most 64 characters). Quantity is a whole number `>= 0`; a missing,
negative, or fractional quantity returns `400`.

## Design decisions

**Database per service.** Inventory never reads Product's tables. Each service can
change its schema and scale independently; the cost is that cross-service consistency
is no longer enforced by one database.

**SKU as the reference.** Inventory stores the SKU (a business key), not Product's
database `id`, which is an internal detail of Product Service.

**No product existence check (yet).** Inventory accepts stock for any well-formed SKU,
including one Product Service does not know. A synchronous lookup would couple
Inventory's availability to Product's. This will be revisited either with a resilient
service-to-service call (Resilience phase) or with `ProductCreated` events (Kafka phase).

**Atomic upsert instead of find-then-save.** With `findById` followed by `save`, two
concurrent first writes for a new SKU can both see "no row" and both INSERT; one fails
on the primary key with a `500`. The repository instead runs one PostgreSQL statement:

```sql
INSERT INTO inventory_items (sku, quantity) VALUES (:sku, :quantity)
ON CONFLICT (sku) DO UPDATE SET quantity = EXCLUDED.quantity
```

PostgreSQL serializes the conflict on the key, so both requests succeed and the last one
wins. This is deliberately PostgreSQL-specific SQL.

**No optimistic-lock `version` column (yet).** `PUT` overwrites the value without reading
it first, so there is no read-modify-write to protect. Reservations (Order phase) will
decrement stock, and that change will add the concurrency control, as a new migration.

**Strict JSON numbers.** `spring.jackson.deserialization.accept-float-as-int=false`
rejects `1.5` instead of truncating it to `1`.

## Runtime flow

```text
Client -> Gateway :8080  PUT /api/inventory/BOOK-001
       -> route inventory-service -> LoadBalancer picks an instance from Eureka
       -> InventoryController (validates SKU and body)
       -> InventoryService.setStock (@Transactional)
       -> InventoryRepository.upsert (native INSERT ... ON CONFLICT)
       -> 200 {"sku":"BOOK-001","quantity":25}
```

At startup: Config Client imports configuration, Flyway applies
`V1__create_inventory_items.sql`, Hibernate validates the entity against the table, and
the Eureka client registers `INVENTORY-SERVICE`.

## Run locally

Create an empty `commerceflow_inventory` database owned by a role that can run Flyway:

```powershell
$env:INVENTORY_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_inventory'
$env:INVENTORY_DB_USERNAME = 'commerceflow_inventory'
# Set INVENTORY_DB_PASSWORD if required.
mvn -pl services/inventory-service -am package
java -jar services/inventory-service/target/inventory-service-0.0.1-SNAPSHOT.jar
```

Start Config Server, Eureka and Gateway first. Then, once the service is registered:

```powershell
$body = @{ quantity = 25 } | ConvertTo-Json
Invoke-RestMethod http://localhost:8080/api/inventory/BOOK-001 -Method Put -ContentType 'application/json' -Body $body
Invoke-RestMethod http://localhost:8080/api/inventory/BOOK-001
```

## Tests

- `InventoryControllerTest` (`@WebMvcTest`, runs in the default build): starts only the
  web layer with a mocked service. It covers success responses, validation `400`s, and
  the `404` Problem Detail. It needs no database.
- `InventoryIT` (`-Ppostgres-it`, needs PostgreSQL): covers create/overwrite, idempotent
  repeats, concurrent first writes for one SKU, and unknown SKU. Set
  `INVENTORY_IT_DB_URL`, `INVENTORY_IT_DB_USERNAME` and optionally
  `INVENTORY_IT_DB_PASSWORD`. See [Database changes](database-changes.md).

## Failure scenarios and limitations

- Config Server or PostgreSQL unavailable at startup: the service does not start.
- A database constraint violation that validation missed returns `500`.
- Inventory unregistered in Eureka: Gateway returns `503` for `/api/inventory/**`.
- Stock for a SKU that Product Service does not know is accepted (see above).
- No reservations, decrements, delete, listing, history/audit, or authentication.
