# CommerceFlow Agent Instructions

This repository is a learning-oriented production-style backend project.

Learning context:
- The developer has around 2.5 years of experience and is preparing to move
  from a service-based company to a product-based company.
- Explain implementation decisions, failure modes, and interview-relevant
  concepts alongside incremental working code.

Primary stack:
- Java 21
- Spring Boot
- Spring Cloud
- Maven
- PostgreSQL
- Git

Learning rules:
- Before making significant changes, explain:
  - the problem being solved
  - the concept involved
  - the proposed design
  - important trade-offs
  - files that will be changed

- Do not implement large features blindly.
- Prefer small, incremental changes.
- Do not introduce a technology unless it solves a current problem.
- Do not over-engineer.

Code quality:
- Prefer constructor injection.
- Keep layers clean.
- Do not expose JPA entities directly through REST APIs.
- Use DTOs where appropriate.
- Use Flyway for schema changes.
- Use meaningful exception handling.
- Keep code production-oriented.

Testing:
- Run the build after meaningful changes.
- Do not bypass failing tests.
- Add tests for important behavior.

After implementation:
- list all changed files
- explain the runtime flow
- explain important annotations/classes
- mention failure scenarios
- mention assumptions and limitations

This repository is also for learning.
Do not just generate code; help explain what is being built and why.
