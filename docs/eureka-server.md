# Eureka service discovery

## Purpose and design

Config Server answers **which settings should a service use?** Eureka answers
**where are the running instances of a service?** Keeping these responsibilities
separate lets each infrastructure application start independently.

This increment adds one standalone Eureka Server. Its startup settings are local;
it does not import configuration from Config Server. Config Server does not register
with Eureka. This avoids making discovery a prerequisite for fetching configuration.
No business service or gateway is implemented by this increment.

Future services can fetch configuration using a configured Config Server URL, then
register with Eureka. Registration alone would not make clients discover Config
Server: discovery-based configuration lookup requires explicit client configuration.
That approach can be added when discovering multiple Config Server instances solves
a real requirement. If Eureka also fetched its configuration through that discovery
path, it would create a startup dependency cycle.

## Build and start

From the repository root, with Java 21 and Maven:

```powershell
mvn clean verify
java -jar infrastructure/eureka-server/target/eureka-server-0.0.1-SNAPSHOT.jar
```

To build only Eureka and its parent:

```powershell
mvn -pl infrastructure/eureka-server -am clean verify
```

Alternatively run `mvn -pl infrastructure/eureka-server spring-boot:run`.
The dashboard is at `http://localhost:8761/` and the registry API is under `/eureka/`.

```powershell
Invoke-RestMethod http://localhost:8761/actuator/health
Invoke-RestMethod -Uri http://localhost:8761/eureka/apps -Headers @{ Accept = 'application/json' }
```

An empty registry is expected initially: neither infrastructure application registers
itself. Config Server and Eureka may be started in either order. When future business
services require configuration at startup, start Config Server and Eureka before them.
`PORT` changes Eureka's port; `EUREKA_HOSTNAME` changes its configured hostname.
Set environment variables per process so both applications do not inherit one port.
Neither setting automatically configures future clients' discovery URLs.

## Important classes and settings

- `@SpringBootApplication` enables Boot configuration and component scanning.
- `@EnableEurekaServer` enables the registry API and dashboard supplied by the starter.
- The child POM inherits Java, Boot, and Spring Cloud versions from the root parent.
- `register-with-eureka=false` and `fetch-registry=false` disable the standalone
  server's own client behavior, not other applications' ability to register or query.
- `eureka.client.service-url.defaultZone` points at this standalone server. Keep
  `defaultZone` camel-cased because it is a case-sensitive map key.
- Self-preservation stays enabled. It protects against mass eviction during a loss
  of heartbeats; a dashboard warning in a small local environment can be expected.
- Actuator exposes `health` and `info`, hiding health details.

## Runtime flow

```text
Future service starts
  -> loads configuration from Config Server's configured URL
  -> registers its application name, instance ID, host, port, and metadata with Eureka
  -> renews its lease through periodic heartbeats

Caller fetches/caches registry
  -> selects an instance (with load balancing configured on the caller)
  -> calls that instance directly
```

Eureka is a registry, not a reverse proxy or gateway. It does not forward business
requests, balance those requests itself, or verify every application operation.
Registration and registry caches converge asynchronously; do not assume instant
visibility across all callers. Graceful shutdown cancels a registration; an abrupt
failure relies on lease expiration/eviction, affected by self-preservation.

## Tests and limits

Three HTTP integration tests run on a random port without Config Server or GitHub.
They check dashboard rendering, health, and a synthetic instance's registration,
individual-instance lookup, heartbeat renewal, cancellation, and subsequent `404`.
The synthetic metadata does not start a business service. These tests do not verify
real client auto-registration, cached discovery propagation, timed eviction, load
balancing, or peer replication. Those belong to later client/availability increments.

The registry is in memory. A restart loses its current registrations; clients must
register again. One server is a single point of failure. Existing clients may use
cached addresses during an outage, but fresh discovery and registrations are affected.
There is no database or Flyway migration for this infrastructure service.

A port conflict prevents startup. Wrong client URLs prevent registration. In a
container, `localhost` refers to that container; use reachable service DNS names and
addresses before container deployment. An `UP` registration is not proof that every
business operation is healthy. No client health propagation is implemented yet.

This is a local learning deployment without authentication or TLS. Keep the registry
on a trusted network; exposed registration APIs allow callers to alter registrations.
Production use needs appropriate access controls and an availability design.

## Interview points

Explain service name versus instance ID, discovery versus routing, lease/heartbeat
versus active health checks, eventual consistency and cached addresses, self-preservation
versus fast failure removal, and why infrastructure bootstrap dependencies matter.

## References

- [Spring Cloud Netflix: Eureka Server and standalone mode](https://docs.spring.io/spring-cloud-netflix/reference/spring-cloud-netflix.html)
- [Config Client: discovery-first lookup](https://docs.spring.io/spring-cloud-config/reference/client.html)
