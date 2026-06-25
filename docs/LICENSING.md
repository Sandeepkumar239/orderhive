# Licensing audit

OrderHive itself is released under the **Apache License 2.0** (see [`../LICENSE`](../LICENSE)).
Everything below is an audit of the runtime / dev-time dependencies brought in by the parent POM
and `docker-compose.yml`, with a short note on each license.

All choices in this stack are deliberately FOSS (Apache-2.0, MIT, EPL-2.0, BSD, MPL-2.0, PostgreSQL),
so the project can be built, run, distributed, and forked without any commercial restrictions.

## Maven / runtime dependencies

| Component | Version | License | Notes |
|---|---|---|---|
| Spring Boot (starter-parent, web, data-jpa, validation, actuator, mail, test) | 3.3.5 | Apache-2.0 | Brings in Tomcat (Apache-2.0), Hibernate Validator (Apache-2.0), Logback (EPL-1.0 / LGPL-2.1), Jackson (Apache-2.0). |
| Spring Kafka / spring-kafka-test | (managed by Boot) | Apache-2.0 | |
| Apache Kafka client | (managed by Boot) | Apache-2.0 | |
| PostgreSQL JDBC driver | (managed by Boot) | BSD-2-Clause | |
| Flyway core + `flyway-database-postgresql` | 10.20.1 | Apache-2.0 | Community edition only. |
| Micrometer + `micrometer-registry-prometheus` | (managed by Boot) | Apache-2.0 | |
| Resilience4j (Boot 3 starter) | 2.2.0 | Apache-2.0 | |
| springdoc-openapi-starter-webmvc-ui | 2.6.0 | Apache-2.0 | Bundles Swagger-UI (Apache-2.0). |
| Project Lombok | (managed by Boot) | MIT | Compile-time only (`provided` scope). |
| Jackson (databind + jsr310) | (managed by Boot) | Apache-2.0 | |
| JUnit 5 / JUnit Platform | (managed by Boot) | EPL-2.0 | Test scope only. |
| AssertJ | (managed by Boot) | Apache-2.0 | Test scope only. |
| Mockito | (managed by Boot) | MIT | Test scope only. |
| Testcontainers (junit-jupiter, postgresql, kafka) | 1.20.3 | MIT | Test scope only. |
| OpenTelemetry API/SDK | 1.42.1 (declared) | Apache-2.0 | Used in Week 3+ wiring. |
| Micrometer Tracing | 1.3.5 (declared) | Apache-2.0 | Used in Week 3+ wiring. |

## Container images (docker-compose)

| Image | License | Notes |
|---|---|---|
| `postgres:16-alpine` | PostgreSQL License (BSD-style) + Alpine (MIT) | |
| `apache/kafka:3.8.0` (KRaft) | Apache-2.0 | Single broker, dev only. |
| `apicurio/apicurio-registry-mem:2.6.4.Final` | Apache-2.0 | Optional schema registry. |
| `debezium/connect:2.7` | Apache-2.0 | CDC profile, Week 2+. |
| `prom/prometheus:v2.55.0` | Apache-2.0 | |
| `grafana/grafana-oss:11.3.0` | AGPL-3.0 (OSS edition) | The **OSS** image is AGPL-3.0; we do not modify it, only run it as a separate service connected over a network — this is the standard "aggregate" usage permitted by AGPL §13. If you need to ship Grafana embedded in a closed product, switch to a different dashboarding stack. |
| `mailhog/mailhog:v1.0.1` | MIT | Dev-only SMTP sink. |
| `quay.io/keycloak/keycloak:25.0` | Apache-2.0 | Optional `auth` profile. |
| `eclipse-temurin:17-jre-alpine` (service images) | GPL-2.0-with-Classpath-Exception (OpenJDK) + Alpine (MIT) | The Classpath Exception explicitly permits linking with non-GPL code. |

## License compatibility summary

| Combination | Verdict |
|---|---|
| Apache-2.0 (OrderHive) + Apache-2.0 deps | ✅ Compatible, no extra obligations beyond the NOTICE-style attribution Apache already requires. |
| Apache-2.0 + MIT / BSD / PostgreSQL deps | ✅ Compatible; permissive deps can be freely combined. |
| Apache-2.0 + EPL-2.0 (JUnit, Logback) | ✅ Test/runtime use only; EPL-2.0 is compatible when EPL-licensed binaries are unmodified and redistributed under their own terms. |
| Apache-2.0 + AGPL-3.0 (Grafana OSS image) | ⚠️ We do **not** ship Grafana inside OrderHive artifacts. It is consumed as a separate networked service (compose profile `obs`), which is the standard AGPL aggregation pattern. |
| Apache-2.0 + GPLv2-with-Classpath-Exception (OpenJDK / Temurin) | ✅ The Classpath Exception explicitly allows linking application code into the JRE. |

## Where licenses live

- Source headers: not required by Apache-2.0; the top-level `LICENSE` file is sufficient.
- A `NOTICE` file is **not** currently required (no third-party NOTICE content has been embedded
  into the build artifacts). If we ever shade in a NOTICE-bearing dependency, we must propagate it.

## How to regenerate this audit

The dependency tree per module:

```bash
./mvnw -pl order-service dependency:tree
./mvnw -pl payment-service dependency:tree
# …etc.
```

For a machine-readable license report (Week 4 ships this in CI):

```bash
./mvnw org.codehaus.mojo:license-maven-plugin:2.4.0:aggregate-add-third-party
# Output: target/generated-sources/license/THIRD-PARTY.txt
```
