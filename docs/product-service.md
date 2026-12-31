# Product Service

Product Service owns the catalog database. Config Server supplies its default page
size, Eureka advertises its address, and Gateway forwards the public product route.
The service runs on port `8081` by default.

| Request | Successful response |
| --- | --- |
| `POST /api/products` with `sku`, `name`, and numeric `price` | `201 Created` with a relative `Location` and a product DTO |
| `GET /api/products/{id}` | `200 OK` with a product DTO |
| `GET /api/products?page=0&size=20` | `200 OK` with items and pagination metadata |
| `GET /api/products/by-sku?skus=A,B,C` | `200 OK` with the products that exist, sorted by SKU |

The by-SKU lookup is for other services (Order Service) and accepts 1–50 SKUs. Unknown
SKUs are omitted rather than causing an error; the caller decides what a missing SKU
means. One batch call replaces one call per order line (the network form of the N+1
problem). The `WHERE sku IN (...)` query uses the `uk_products_sku` unique index, so no
schema change was needed.

SKUs are case-sensitive and use letters, digits, dots, underscores, or hyphens,
starting with a letter or digit. Prices are nonnegative decimal amounts with up to
two fractional digits. Pagination uses ascending ID, zero-based pages up to
1,000,000, and a size from 1 to 100. Omitting size uses the Config Server value
(20 normally and 5 under the `dev` profile in the supplied Git configuration).
Offset pagination can shift between requests as the catalog changes.

## Run locally

Create an empty PostgreSQL database and a role that owns it and can run Flyway
migrations. Set the following values in the Product Service terminal, using your
local database credentials:

```powershell
$env:PRODUCT_DB_URL = 'jdbc:postgresql://localhost:5432/commerceflow_product'
$env:PRODUCT_DB_USERNAME = 'commerceflow_product'
# Set PRODUCT_DB_PASSWORD in the process environment when the database requires it.
mvn -pl services/product-service -am package
java -jar services/product-service/target/product-service-0.0.1-SNAPSHOT.jar
```

Start [Config Server](config-server.md) and [Eureka](eureka-server.md) first, then
start [Gateway](api-gateway.md) and Product Service. Set `CONFIG_SERVER_URL`,
`EUREKA_URL`, or `PORT` in the Product Service process to override its local URLs
or port. To exercise `dev` settings, set `SPRING_PROFILES_ACTIVE=dev` there.
Wait for `PRODUCT-SERVICE` to appear in Eureka and for the gateway's registry cache
to refresh.

```powershell
$products = 'http://localhost:8080/api/products'
$body = @{ sku = 'BOOK-001'; name = 'Book'; price = 19.95 } | ConvertTo-Json
$created = Invoke-WebRequest $products -Method Post -ContentType 'application/json' -Body $body
$location = [string]$created.Headers.Location
Invoke-RestMethod ("http://localhost:8080" + $location)
Invoke-RestMethod "$($products)?page=0&size=10"
```

Restart Product Service and repeat the GET. Once discovery has refreshed, it returns
the same persisted product. Repeating the POST with the same SKU returns `409`.

## How it works

`@SpringBootApplication` starts Spring Boot. The Config Client imports settings
before startup completes, Flyway runs the SQL migration, and Hibernate validates
the mapping against the schema. Eureka registers the running service. A routed
request reaches the `@RestController`, which validates the input with Jakarta
Validation and calls `ProductService`. The service sets the `@Transactional`
boundary and uses the Spring Data JPA repository. The controller responds with
DTOs, and `@RestControllerAdvice` renders catalog errors as Problem Details.

PostgreSQL's named `uk_products_sku` constraint decides concurrent inserts.
An application-side existence check could pass in both requests before either
commits. Only a violation of this specific unique constraint becomes `409`.
Malformed input returns `400`, and a missing product returns `404`.
An unavailable Config Server or PostgreSQL can prevent startup. Gateway returns
`503` when discovery has no Product Service instance. This increment has no
authentication, stock tracking, product update/delete, or multi-currency support.

## Web-layer tests

`ProductControllerTest` (`@WebMvcTest`) runs in the default build with a mocked
`ProductService`. It covers create, lookup, by-SKU, validation, and Problem Details
without PostgreSQL, Config Server or Eureka.

## PostgreSQL integration tests

Set `PRODUCT_IT_DB_URL`, `PRODUCT_IT_DB_USERNAME`, and, if needed,
`PRODUCT_IT_DB_PASSWORD` for a dedicated test database. Tests run Flyway and insert
products with unique SKUs. Use a disposable database so test data stays separate.

```powershell
mvn -pl services/product-service -am -Ppostgres-it verify
```

The tests start the real HTTP application with PostgreSQL and isolate it from
Config Server and Eureka. They cover create/read, concurrent duplicate SKU,
pagination, by-SKU lookup, validation, and missing products. Without the `postgres-it` profile,
the default Maven build requires no live database.
