# Order Service

Order Service accepts orders, prices them from Product Service, and stores them in its own
PostgreSQL database. It runs on port `8083`; Gateway exposes it at `/api/orders/**`.

| Request | Response |
| --- | --- |
| `POST /api/orders` with `{"items":[{"sku":"BOOK-001","quantity":2}]}` | `201 Created`, relative `Location`, order with lines and total |
| `GET /api/orders/{id}` | `200 OK`, or `404` Problem Detail |

| Error | Status |
| --- | --- |
| Invalid JSON, 0 or more than 20 items, quantity outside 1–1000, bad SKU format | `400` |
| Same SKU on two lines | `400` |
| SKU unknown to Product Service (`unknownSkus` lists them) | `422` |
| Product Service down, timing out, or not registered | `503` |

Every order is `PENDING` in this increment: it is priced and stored, but no stock is
reserved yet. Reservation is increment 6b.

## Design decisions

**Server-side pricing.** Requests carry only SKUs and quantities. Prices come from Product
Service; a client-supplied price would let anyone choose what they pay.

**Price snapshot.** `order_lines` copies `product_name` and `unit_price`. A later price
change in the catalog never rewrites an existing order.

**One batch call.** `ProductClient` calls `GET /api/products/by-sku?skus=...` once per
order instead of once per line.

**No network call inside a database transaction.** `OrderService.place` is not
`@Transactional`. The Product call can take up to the read timeout; inside a transaction
it would hold a pooled connection for that long, and a slow dependency could exhaust the
pool. The single write (`repository.save`) runs in its own short transaction.

**Client-side load balancing.** The `@LoadBalanced RestClient.Builder` lets Spring Cloud
LoadBalancer resolve `http://product-service` to an instance from Eureka's registry.

**Timeouts.** Connect `2s`, read `3s` (`commerceflow.product-service.*`). Without them, a
hung Product Service would block Order request threads indefinitely.

**Failure mapping.** 5xx, connection failures, timeouts and "no instance" become `503`:
the dependency failed, not the client, and a retry may succeed. A 4xx from Product means
Order sent a bad request (a bug), so it is a `500`, not a misleading `503`.

**Tolerant reader.** `ProductSnapshot` ignores unknown JSON fields, so Product Service can
add fields without breaking Order.

**Aggregate.** `Order` owns its `OrderLine`s (`cascade = ALL`); the total is computed by
`Order.place`, never accepted from outside. `GET` uses an `@EntityGraph` to load order and
lines in one query instead of a lazy second query.

## Runtime flow

```text
POST /api/orders -> Gateway -> lb://order-service -> OrderController (@Valid)
  -> OrderService.place
       1. reject duplicate SKUs                      (no remote call yet)
       2. ProductClient.findBySkus -> lb://product-service/api/products/by-sku
       3. unknown SKUs -> 422
       4. Order.place: lines, snapshot prices, total
       5. repository.save (one short transaction: orders + order_lines inserts)
  -> 201 Created
```

## Run locally

Create an empty `commerceflow_order` database, then:

```powershell
$env:ORDER_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_order'
$env:ORDER_DB_USERNAME = 'commerceflow_order'
mvn -pl services/order-service -am package
java -jar services/order-service/target/order-service-0.0.1-SNAPSHOT.jar
```

Start Config Server, Eureka, Gateway and Product Service first, create a product, then:

```powershell
$body = @{ items = @(@{ sku = 'BOOK-001'; quantity = 2 }) } | ConvertTo-Json -Depth 3
Invoke-RestMethod http://localhost:8080/api/orders -Method Post -ContentType 'application/json' -Body $body
```

Stop Product Service and repeat: the response is `503` and no order is stored.

## Tests

| Test | Needs DB | Covers |
| --- | --- | --- |
| `OrderServiceTest` | No | Total calculation, duplicate/unknown SKUs, nothing saved on failure, timestamp precision |
| `ProductClientTest` | No | HTTP contract, unknown JSON fields, 5xx/timeout → unavailable, 4xx → bug |
| `OrderControllerTest` | No | Status codes and Problem Details |
| `OrderIT` | Yes | Flyway, mapping, save and read back unchanged |
| `ProductLookupIT` | Yes | Real `@LoadBalanced` client via discovery, read timeout → `503` |

DB tests run with `-Ppostgres-it` and `ORDER_IT_DB_URL`, `ORDER_IT_DB_USERNAME`,
`ORDER_IT_DB_PASSWORD`. See [Database changes](database-changes.md).

## Failure scenarios and limitations

- Product Service unavailable: no order can be placed (temporal coupling). Retries and
  circuit breakers belong to the Resilience phase.
- Price can change between lookup and save; the order keeps the price it was quoted.
- No stock check or reservation yet, so an order may exceed available stock.
- A client retrying a POST after a lost response creates a second order; idempotency keys
  arrive with reservations in 6b.
- Single currency; no customers, authentication, listing, or cancellation.
