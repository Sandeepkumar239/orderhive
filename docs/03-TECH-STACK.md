# 03 — Tech stack (every piece, in plain English)

This page lists every technology in OrderHive, what it does in normal-person terms, and **why** we picked it. If you want to know what to learn next, this is a good roadmap.

---

## The language and framework

| Tech | What it actually is | Why OrderHive uses it |
|---|---|---|
| **Java 17** | The programming language. The "17" is the version (LTS = Long Term Support, like Windows 10 LTSC — supported for years). | Industry standard for backend; lots of jobs; mature ecosystem. |
| **Spring Boot 3.3** | A "starter kit" for Java backends. It wires up a web server, database access, JSON, and a thousand other things automatically so you write less boilerplate. | The most popular Java framework today. Knowing it pays the bills. |
| **Maven (multi-module)** | The build tool. It downloads libraries, compiles code, runs tests, packages JAR files. Multi-module means one project contains several sub-projects that can depend on each other. | The standard Java build tool. The included `mvnw` script means contributors don't even need Maven installed. |

---

## The data store

| Tech | What it actually is | Why |
|---|---|---|
| **PostgreSQL 16** | An open-source SQL database. Stores rows in tables, supports transactions, indexes, JSON columns. | Industry-standard relational DB. The OSS gold standard. |
| **Flyway** | A tool that runs your SQL "migration" files (V1__init.sql, V2__add_column.sql, ...) in order, the first time the service starts. Keeps schema in sync across all environments. | No more "I forgot to run that script on staging" disasters. |
| **Hibernate / Spring Data JPA** | The mapping between Java objects and database tables. You write `orderRepository.save(order)` instead of raw INSERT statements. | Saves a ton of code; ships with Spring Boot. |

---

## The messaging backbone

| Tech | What it actually is | Why |
|---|---|---|
| **Apache Kafka 3.8 (KRaft mode)** | A distributed "bulletin board" where services post messages on named channels ("topics") and other services subscribe. Highly reliable, can be replayed, scales to billions of messages/day. KRaft means "no ZooKeeper" — runs as a single process. | The de-facto standard for event streaming. |
| **Spring Kafka** | The Spring Boot library that makes Kafka feel like Java methods. `@KafkaListener` annotation turns any method into a consumer. | Removes the low-level boilerplate. |

---

## Cross-cutting concerns

| Tech | What it actually is | Why |
|---|---|---|
| **Lombok** | A library that generates getters, setters, builders, and constructors at compile time from annotations like `@Getter`, `@Builder`. | Less ceremony, smaller files. |
| **Jackson** | Converts Java objects ↔ JSON strings. Used for HTTP responses and for what we put on Kafka. | The default JSON library in Spring Boot. |
| **Hibernate Validator** | Enforces `@NotBlank`, `@Min`, `@Size` etc. on request DTOs and returns a 400 if invalid. | Stops bad data at the front door. |
| **Spring Boot Actuator** | Exposes health, metrics, and other operational endpoints at `/actuator/*`. | Free observability hooks. |
| **Micrometer + Prometheus registry** | A metrics library that records counters/timers in your code and exposes them in Prometheus format at `/actuator/prometheus`. | The standard way to do metrics in JVM apps. |
| **SpringDoc OpenAPI** | Auto-generates an OpenAPI (a.k.a. Swagger) spec and serves a UI at `/swagger-ui.html`. | Free interactive API explorer for your endpoints. |

---

## Containers and orchestration

| Tech | What it actually is | Why |
|---|---|---|
| **Docker** | Packages each service (and Postgres, Kafka, etc.) into a "container" — a self-contained, OS-portable executable. | "Works on my machine" is no longer an excuse. |
| **Docker Compose** | Lets you describe a whole multi-container stack in one `docker-compose.yml` file, with `--profile core`, `--profile app`, etc. to start subsets. | Simplest way to run the whole local environment. |
| **Eclipse Temurin 17 JRE Alpine** | The base image we use for each service. Temurin is the most popular open JDK build; Alpine is a tiny (~5 MB) Linux base. | Small final images (~180 MB each). |

---

## Observability (optional, profile `obs`)

| Tech | What it actually is | Why |
|---|---|---|
| **Prometheus 2.55** | A time-series database that scrapes metrics from every service every 15 seconds. | Industry-standard metrics backend. |
| **Grafana 11** | A dashboard tool that draws charts on top of Prometheus data. Default login `admin / admin`. | Visualisation. |

These are not started by default. You can add them later with `docker compose --profile obs up -d`.

---

## Development infrastructure

| Tech | What it actually is | Why |
|---|---|---|
| **GitHub Actions** (`.github/workflows/ci.yml`) | The CI pipeline. On every push it builds the project, runs unit tests, builds and scans Docker images, pushes to GHCR. | Free CI for open source. |
| **Trivy** | Scans Docker images for known security vulnerabilities (CVEs). Run as part of CI. | Quick supply-chain check. |
| **Apicurio Registry** (optional) | A schema registry — central catalogue of the JSON event shapes. Not yet enforced; runs in `core` profile. | Future-proofing for Week 2+ when we'll use it to version events. |
| **MailHog** | A "fake SMTP server" + web UI that catches outgoing emails on `localhost:8025`. | Lets us test the notification-service email path without spamming real inboxes. |

---

## What we deliberately do NOT use

| We're not using | Why |
|---|---|
| MongoDB / DynamoDB | Stick with one Postgres for the whole project. Saga + Outbox are cleanest on a relational DB. |
| RabbitMQ | Kafka has better replay + retention semantics for event streaming. |
| Eureka / Consul service discovery | Docker Compose DNS + Kubernetes service names cover this without an extra moving part. |
| Spring Cloud Config | Plain env vars (`KAFKA_BOOTSTRAP_SERVERS=…`) are simpler for a local + Helm flow. |
| Heavy mocking frameworks beyond Mockito | KISS. |

---

## Where to go next

- Install the **prerequisites** to run all this → [`04-PREREQUISITES.md`](04-PREREQUISITES.md)
- The full features list, broken down by area → [`06-FEATURES.md`](06-FEATURES.md)
- The license/legal audit for every dependency → [`LICENSING.md`](LICENSING.md)
