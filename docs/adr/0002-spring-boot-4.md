# 2. Spring Boot 4.2 instead of 3.5

Date: 2026-12-20. Status: accepted

## Context

The project was planned with Java 21 and Spring Boot 3. Free support for the last 3.x line (3.5) ended on 2026-06-30, so it no longer receives free security fixes. The app will be publicly reachable and will have a login.

## Options

1. **Spring Boot 3.5.16**: matches the plan and most tutorials, but is unpatched from day one and needs a migration later.
2. **Spring Boot 4.2**: supported until the end of 2027 and runs on Java 21, but many examples online still show version 3.

## Decision

Option 2. Java stays at 21, a long-term support release.

## Consequences

- Security fixes arrive as patch releases (4.2.x) and need only a version bump.
- Version 3 examples need translating, for instance `spring-boot-starter-web` is now `spring-boot-starter-webmvc`, and Flyway needs its own starter.
