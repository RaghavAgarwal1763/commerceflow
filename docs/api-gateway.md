# API Gateway

## Purpose and scope

The gateway is the HTTP entry point for future commerce APIs. Clients use one address;
the gateway matches a route, discovers an instance, and proxies the request to it.
Config Server supplies settings, Eureka supplies instance locations, and Gateway
forwards traffic. These responsibilities remain separate.

The gateway has explicit business routes:

| Incoming path | Target | Forwarded path |
| --- | --- | --- |
| `/api/products` or `/api/products/**` | `lb://product-service` | Unchanged |
| `/api/inventory/**` | `lb://inventory-service` | Unchanged ([Inventory Service](inventory-service.md)) |
| `/api/orders` or `/api/orders/**` | `lb://order-service` | Unchanged ([Order Service](order-service.md)) |

The gateway preserves the path and query parameters. Product Service exposes
`/api/products` directly. The gateway returns `503` until discovery supplies an
instance. [Product Service setup](product-service.md)

Automatic discovery route generation is disabled. Registering a service in Eureka
does not automatically publish it through the gateway. Neither Config Server nor
Eureka has a public gateway route. This is routing scope, not authentication.

## Design and key classes

`ApiGatewayApplication` needs only `@SpringBootApplication`. The Gateway starter
auto-configures routing; no custom controller, `@EnableEurekaClient`, or gateway
enable annotation is required. Configuration defines a route ID, URI, and predicate.

`Path` is the predicate deciding which requests match. `lb://product-service` is a
logical service address. Spring Cloud LoadBalancer resolves it to a discovered
instance; Gateway's Netty client forwards the request and returns the response.
No custom filter is needed for transparent forwarding in this increment.

We use **Gateway Server WebFlux**, running on Reactor Netty. Do not add Spring MVC's
servlet web starter to this module. Future custom filters must avoid blocking database
calls, blocking HTTP clients, or sleeps on the reactive request threads. Business
logic and persistence belong in business services, not gateway filters.

Routes and connection settings initially live in the gateway's local properties.
The Config Client imports shared settings already committed under
`config-repository/application.properties`. No new remote file needs publishing to
start this increment. Centralizing gateway-specific settings can be a later change
with an explicit rollout/refresh strategy; a Git push alone does not refresh routes.

## Startup and configuration

Start Config Server (`8888`) and Eureka (`8761`), then Gateway (`8080`). Config Server
and Eureka can start in either order. From the repository root:

```powershell
mvn -pl infrastructure/api-gateway -am clean verify
java -jar infrastructure/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar
```

For development, `mvn -pl infrastructure/api-gateway spring-boot:run` also works.
To build the entire repository, use `mvn clean verify`; stop running applications
first if Windows locks their JARs during clean/package.

| Environment variable | Default |
| --- | --- |
| `PORT` | `8080` |
| `CONFIG_SERVER_URL` | `http://localhost:8888` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |

Set variables per process. A shared `PORT` environment variable must not make all
three infrastructure applications bind the same port. In containers, replace
`localhost` with reachable service addresses and advertise reachable instance hosts.

The Config import is required (`configserver:`, without `optional:`). Startup fails
if required configuration cannot be fetched. Eureka's client registers the gateway
and fetches the registry; Eureka registration can retry asynchronously, so startup
is not proof that discovery has synchronized. In contrast to Eureka Server, the
gateway's `register-with-eureka` and `fetch-registry` are both enabled.

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
curl.exe -i http://localhost:8080/api/products
```

The products request returns a catalog page once Product Service is registered and
the gateway has refreshed its registry. The gateway appears as `API-GATEWAY` in
the Eureka dashboard after registration.
There is no dashboard at the gateway's `/` path. Gateway management route listing
and refresh endpoints are not exposed; Actuator exposure is `health` and `info`.

## Request flow

```text
Client -> Gateway /api/products/42
       -> match the product route
       -> LoadBalancer obtains product-service instances from discovery/cache
       -> choose an instance and proxy /api/products/42 to its host and port
       -> return the downstream status, headers, and body to the client
```

Eureka does not receive the business request itself. Registry fetching and client
caches make discovery eventually consistent. Protocol hop-by-hop headers are handled
by Gateway; transparent forwarding does not mean copying every transport header.

## Failure behavior and limitations

- Unknown paths return `404` because no route matches.
- A matched route with no discovered instance returns `503`.
- An upstream `404` remains `404`; the gateway does not turn downstream errors into
  success responses or replace them with fabricated product data.
- Connect timeout is `2000` milliseconds; response timeout is `5s`. A response timeout
  normally produces `504`. Connection failures are separate errors; no custom error
  contract or circuit breaker is implemented. These are HTTP client limits, not a
  total deadline for every possible request/streaming scenario.
- A missing Config Server can prevent gateway startup. A Eureka outage can leave
  cached instance addresses stale, and registrations/fresh discovery are affected.
  The health endpoint is not proof that every downstream service is available.
- No authentication, authorization, rate limiting, retries, or permissive CORS policy
  is added. Keep this deployment on a trusted local network. Future security belongs
  in a deliberate increment; automatic retries of writes require idempotency design.
- There is one gateway instance, no persistence, and no high-availability deployment.
  No database or Flyway migration is needed for this module.

## Verification

HTTP integration tests boot the actual gateway with random ports. A local JDK HTTP
server supplies a Config Server-compatible environment response and a synthetic
Product endpoint. Test discovery uses Spring's SimpleDiscoveryClient instead of
Eureka, but keeps the production `lb://product-service` route and real LoadBalancer.

The fixture starts before Spring Boot because Config Data imports resolve early.
The tests explicitly start/close Boot contexts to control that order; the unavailable
service test starts a context with no discovered Product Service instances.
Blocking JDK HTTP calls exist only in test fixtures, not production reactive filters.

Tests verify remote configuration loading; GET path/query preservation; POST method,
header, body, and status forwarding; upstream error preservation; unconfigured paths;
health; and missing-instance `503`. They do not contact GitHub or an external Eureka.
They do not claim to verify real Eureka auto-registration, propagation delays,
multiple-instance balancing, or timed upstream failures. The Product Service guide
describes how to verify the complete route with the real Eureka server.

## Interview discussion

Explain gateway versus discovery versus configuration, predicates versus filters,
logical `lb://` addresses versus physical host/port, client-side load balancing,
reactive versus servlet execution, failure status distinctions, and why retries,
timeouts, and circuit breakers solve different problems.

## References

- [Gateway WebFlux starter](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/starter.html)
- [Route configuration](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/configuration.html)
- [LoadBalancer and Netty routing filters](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/global-filters.html)
- [Config Client imports](https://docs.spring.io/spring-cloud-config/reference/client.html)
