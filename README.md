# CommerceFlow

CommerceFlow is a production-style distributed backend learning project.

Goal:
Build a realistic backend system using Java, Spring Boot, Spring Cloud,
PostgreSQL, Kafka, Redis, observability, security, testing and containerization.

The project will be built incrementally.

Initial phases:
1. Config Server
2. Eureka Discovery Server
3. API Gateway
4. Product Service
5. Inventory Service
6. Order Service
7. Resilience
8. Authentication
9. Payment
10. Kafka and event-driven flows

Current implementation: Git-backed Config Server with branch/tag/commit labels,
shared/application/profile configuration, Actuator health, and HTTP integration tests.

See [Config Server learning guide](docs/config-server.md) for setup, runtime flow,
configuration precedence, failure scenarios, and interview discussion points.

Service discovery: standalone Eureka Server on port `8761`, with dashboard,
health, and HTTP registration lifecycle tests. Config Server is not registered
with Eureka; both infrastructure applications start independently.
See [Eureka learning guide](docs/eureka-server.md) for startup and design decisions.

API Gateway: WebFlux/Netty gateway on port `8080`, loading shared configuration
from Config Server and using Eureka with Spring Cloud LoadBalancer for the explicit
`/api/products/**` route. See the [API Gateway learning guide](docs/api-gateway.md).

Product Service owns the PostgreSQL catalog and supports product creation, lookup,
and paginated listing through the gateway. See the
[Product Service guide](docs/product-service.md) for local setup and verification.

Inventory Service owns stock per SKU in its own PostgreSQL database and is exposed
through the gateway at `/api/inventory/**`. See the
[Inventory Service guide](docs/inventory-service.md).

Order Service prices orders through a load-balanced call to Product Service and stores
them, with a price snapshot, in its own database; it is exposed at `/api/orders/**`.
Stock is not reserved yet. See the [Order Service guide](docs/order-service.md).

All schema changes and their verification status are tracked in
[Database changes](docs/database-changes.md).
