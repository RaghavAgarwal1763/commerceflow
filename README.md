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
`/api/products/**` route. Product Service is not implemented yet, so this route
returns `503` until an instance is registered. See the
[API Gateway learning guide](docs/api-gateway.md) for setup, routing, and tests.
