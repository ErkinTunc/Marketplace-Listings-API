# Marketplace Listings API

A Java backend for a classifieds marketplace. Buyers can send questions even when RabbitMQ is temporarily unavailable. Sellers manage their listings and read conversations when they return.

M1 Middleware, UCA / ISIMA | [Erkin Tunc Boya](https://github.com/ErkinTunc) and [Oumaima Bougrine](https://github.com/oumaima-bougrine)

**Stack:** Java 27, Spring Boot 4.1.1, PostgreSQL 16, RabbitMQ 4.2, Liquibase, Docker, JUnit, Bruno.

## What we built

- **Messaging during outages:** accept messages, store them in PostgreSQL and retry automatically when the broker returns.
- **Secure APIs:** protect listing ownership, private fields and conversations.
- **API evolution:** support V1 and V2 without breaking existing clients or losing old data.
- **Search:** filter, sort and paginate listings; find nearby items and keep saving listings when geocoding fails.

## Our contributions

| Developer | Listings API | Asynchronous Messaging |
|---|---|---|
| Erkin | Listing creation, search, access control, database migrations, metrics, geocoding | Message producer, REST API, conversation security, error handling, transactional outbox, concurrency control |
| Oumaima | User accounts, CRUD, JSON/XML, API versioning, distance search | RabbitMQ configuration, message consumer, dead-letter queues, idempotency, message redelivery |
| Together | Integration and functional testing | Integration testing, code review, smoke tests and documentation |

Separate branches, code review and CORE before BONUS. [Task allocation and Git evidence](docs/team-contributions.md).

Selected PRs: [Producer](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/10) · [Conversation](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/11) · [Outbox](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/13) · [Poller](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/14)

## See it working

```mermaid
flowchart LR
    A[POST message] --> B[(PostgreSQL: PENDING)]
    B --> C{Publish}
    C -->|Success| D[RabbitMQ]
    C -->|Success| S[202 SENT]
    C -->|Failure| E[202 PENDING]
    B -->|Pending retry| F[Outbox poller]
    F --> D
    D --> H[Consumer: DELIVERED]
```

[Try the outage and recovery demo](docs/testing-guide.md#87-outbox-steps-8a-8b). Local outage, duplicate and recovery checks were reported as passing.

<details>
<summary>TP1 demo: creating a listing in Swagger</summary>

![Local Swagger demo showing HTTP 201 and a Location header](docs/images/listing-creation.png)

[XML response example](docs/images/content-negotiation-xml.png)

</details>

## Run locally

Docker and Compose required. From the repository root:

```bash
docker compose up -d --wait rabbitmq
docker compose up -d --build --wait
curl -fsS http://localhost:8080/actuator/health
```

[Swagger](http://localhost:8080/swagger-ui.html) · [RabbitMQ](http://localhost:15673) · [Adminer](http://localhost:8082)

Tests: `mvn clean verify` (JDK 27, Maven 3.9+, PostgreSQL running). Open `bruno/` for TP1 or `bruno-messaging/` for TP2.

## Messaging decision log

**Topology.** Java declares the exchanges, bindings and durable quorum queue so the broker configuration is reproducible.

**Identity.** The application generates a UUID before publication. Retries reuse it, and the unique constraint and consumer check prevent extra rows from repeated deliveries.

**Dead letters.** A separate exchange routes invalid messages to the DLQ without requeueing them into normal traffic.

**Outbox.** The original 503 and compensating deletion became 202 PENDING. PostgreSQL retains the message until retry; the 503 handler remains as a safety net.

**Atomic claim.** The poller changes PENDING to SENT before publishing. Only one poller can claim a row at a time. A crash before publication can strand it, and the producer can race with the poller. Exactly-once delivery is not guaranteed.

**Delivery tracking.** Messages have independent `sent_at` and `delivered_at` timestamps rather than changing the listing's lifecycle.

## Learn more

[Architecture and API examples](docs/developer-guide.md) · [Testing guide](docs/testing-guide.md) · [Java and Spring basics](docs/java-spring-basics.md) · [Team contributions](docs/team-contributions.md)

**Status:** Features merged through PR #14. Messaging smoke test, final clean-checkout run and optional multi-instance publication check are pending. Local academic project, not a production deployment.

Course references: [TP1](https://github.com/vincentimes42/middleware-listings-tp) · [TP2](https://github.com/vincentimes42/middleware-messaging-tp). We use one repository and Compose stack instead of the original two-repository layout; submission format needs confirmation.

AI assistance was used for learning, implementation guidance and documentation. The team is responsible for reviewing, testing and explaining the work.

## AI Usage

We used AI as a learning and development assistant throughout the project.

- **Planning:** Understanding requirements and organizing implementation steps.
- **Implementation and refactoring:** Exploring solutions, reviewing Java code and generating code examples.
- **Testing and debugging:** Writing JUnit test examples, identifying edge cases and investigating technical issues.
- **Documentation:** Drafting and improving the README, technical guides, diagrams and decision log.

We used and adapted AI-generated code and suggestions during development, simplified them when needed, and verified the implemented changes through local testing.

We take responsibility for our implementation and technical decisions.