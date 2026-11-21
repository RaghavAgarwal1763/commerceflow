# Config Server

## Purpose and scope

Centralized configuration separates environment settings from service binaries.
Future services can fetch settings over HTTP rather than duplicate them in each JAR.
This increment implements only the server; Product Service files are sample client
configuration, not an implemented business service.

The server uses Spring Cloud Config's **Git backend**. By default it clones this
project's existing origin, `https://github.com/RaghavAgarwal1763/commerceflow.git`,
and searches `config-repository/` on `main`. This reuses the current repository;
a separate configuration repository can be selected through environment variables.
Git supplies revision history and branch/tag/commit selection. The trade-off is
repository access, credentials when private, and a local writable clone/cache.

## Build and run

Prerequisites: Java 21, Maven, and access to the configured Git repository.
**The configuration files must be committed and pushed to that repository first.**
The server cannot read uncommitted local files through its GitHub URL. This change
does not commit or push anything, so the remote may not contain the sample files yet.

From the repository root in PowerShell:

```powershell
mvn clean verify
java -jar infrastructure/config-server/target/config-server-0.0.1-SNAPSHOT.jar
```

The default port is `8888`. No repository path depends on the process working
directory when using the default HTTPS URL. To use a different remote:

```powershell
$env:CONFIG_GIT_URI = 'https://github.com/your-account/commerceflow-config.git'
$env:CONFIG_GIT_LABEL = 'main'
$env:CONFIG_GIT_SEARCH_PATHS = '.' # If configuration files are at the repository root
mvn -pl infrastructure/config-server spring-boot:run
```

Supported environment variables:

| Variable | Default / purpose |
| --- | --- |
| `PORT` | `8888` |
| `CONFIG_GIT_URI` | Existing CommerceFlow GitHub origin |
| `CONFIG_GIT_LABEL` | `main` |
| `CONFIG_GIT_SEARCH_PATHS` | `config-repository` |
| `CONFIG_GIT_USERNAME` | Empty; HTTPS username for a private repository |
| `CONFIG_GIT_PASSWORD` | Empty; HTTPS token/password for a private repository |

For a private GitHub repository, supply a username and a token with read access
through the environment. Do not embed credentials in the URI or commit them.
JGit performs repository access; command-line Git credentials may not be reused.
Remove any previously configured `SPRING_PROFILES_ACTIVE=native`: this setup no
longer uses the native backend. `CONFIG_REPOSITORY` is no longer used.

For offline local learning, `CONFIG_GIT_URI` can be the absolute `file:///C:/.../`
URI of a real Git repository with commits, and the search path must match its
layout. Unlike an HTTPS remote, a `file:` repository is used directly by Spring;
it is intended for local development/testing and may involve checking out labels
in that repository. Prefer a disposable clone rather than your active workspace.

```powershell
Invoke-RestMethod http://localhost:8888/product-service/default | ConvertTo-Json -Depth 10
Invoke-RestMethod http://localhost:8888/product-service/dev | ConvertTo-Json -Depth 10
Invoke-RestMethod http://localhost:8888/product-service/dev/main | ConvertTo-Json -Depth 10
Invoke-RestMethod http://localhost:8888/actuator/health
```

Once the sample files are pushed, the first request includes page size `20`; the
second includes `5`. Responses also contain the selected Git revision in `version`.
HTTP integration tests run on random ports against temporary local Git repositories:
they commit copies of the real sample files, create a `release` branch and `v1` tag,
and verify defaults, profile overrides, Git revision metadata, branch/tag/commit
selection, missing labels, health, and a committed repository with no configuration.
They do not access GitHub or change this project's Git history. The test-only JGit
helper uses the JGit library already supplied by the Config Server dependency.
For IDE test runs, use `infrastructure/config-server` as the working directory.

## Runtime flow and precedence

1. `main()` starts Spring Boot. `@SpringBootApplication` enables auto-configuration
   and component scanning; `@EnableConfigServer` registers Config Server functionality.
2. The default Git repository implementation (`JGitEnvironmentRepository`, selected
   through `MultipleJGitEnvironmentRepository`) uses JGit to access the configured
   remote. `clone-on-start=true` checks repository access during startup.
3. A client calls `/{application}/{profile}[/{label}]`, for example
   `/product-service/dev/main`. Without a label, the configured default is `main`.
4. The backend fetches/checks out the requested Git label, reads matching files,
   and returns ordered property sources plus revision metadata. No custom controller
   is needed. A label can be a branch, tag, or commit SHA. The test fixtures' `release`
   and `v1` labels are examples, not labels created in your GitHub repository.
5. A Config Client would apply these sources to its own Spring Environment. Client
   integration is a later increment; fetching JSON alone does not configure a service.

For the supplied files, highest priority comes first:

```text
product-service-dev.properties  (requested application + profile)
product-service.properties      (requested application defaults)
application.properties          (shared defaults)
```

The requested `dev` profile chooses client settings; the Git label selects a revision
of those files. These are independent concepts. The response lists
property sources rather than flattening them; the first source containing a key wins.
These are repository precedence rules, not a complete description of how a future
client's environment variables, command-line options, and local configuration interact.

The server's own `application.properties` configures its port/backend/management
endpoints. `config-repository/application.properties` supplies client defaults.
Do not move server bootstrap settings into the repository the server itself serves.

## Failures and operational limits

- An inaccessible repository, invalid URI, or invalid credentials can fail startup
  because cloning happens at startup. Git connection timeout is set to 10 seconds;
  it is not a total application startup deadline. The clone/cache requires writable
  local storage; Spring uses a temporary directory by default.
- A repository with no matching configuration produces HTTP `404` because
  `spring.cloud.config.server.accept-empty=false`. A successful clone does not prove
  the search path contains configuration; verify a known configuration key.
- Missing Git labels return `404`. The default branch is `main`; automatic fallback
  to `master` is disabled so a branch configuration mistake is visible.
- Unknown application names still receive shared `application.properties` settings.
  Similarly, a missing profile falls back to available base settings. A `200` response
  is not proof that a service-specific file or profile exists.
- If port `8888` is occupied, startup fails; free it or set `PORT`.
- Malformed configuration or filesystem access failures can prevent retrieval. Health
  is useful, but cannot validate the correctness of every service's required settings.
- For HTTPS remotes, commit and push configuration changes before requesting them.
  With the default refresh rate, the server attempts to refresh Git on requests.
  Branches move; pinning a tag/commit enables reproducibility, and reverting a Git
  commit provides a versioned rollback. A Git outage after startup may permit serving
  cached data, but freshness and availability must not be assumed without testing.
- Already running clients do not automatically refresh after a push; restart/refresh
  strategy is a separate concern.
- This local learning setup has no authentication or TLS. Keep it on a trusted local
  environment; configuration endpoints can reveal configuration. Never commit secrets.
  Management exposure is limited to `health` and `info`, with health details hidden.
- A Config Server outage can affect future clients at startup. Fail-fast, retry, and
  optional imports are client decisions to address when implementing a real client.

## Interview discussion

Be able to explain why centralized configuration helps, why it creates an availability
dependency, how application/profile precedence works, and how deployment differs from
runtime refresh. Explain profiles versus labels, the response's commit SHA, rollback
through Git revert, clone-on-start versus lazy cloning, and stale cache trade-offs.
Compare native storage with Git-backed configuration: simplicity versus remote
versioning and operational requirements. Centralized configuration is not a
substitute for secret management or configuration validation in each consuming service.

## References

- [Spring Cloud Config Server](https://docs.spring.io/spring-cloud-config/reference/server.html)
- [Git backend](https://docs.spring.io/spring-cloud-config/reference/server/environment-repository/git-backend.html)
- [Environment repository](https://docs.spring.io/spring-cloud-config/reference/server/environment-repository.html)
