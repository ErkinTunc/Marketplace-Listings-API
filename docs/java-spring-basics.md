# Java and Spring basics

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Testing guide](testing-guide.md)

**Quick links:** [Maven](#1-maven-build-the-application) | [Spring Boot](#2-spring-boot-connect-the-pieces) | [Testing](#4-choose-the-right-test) | [RabbitMQ](#5-rabbitmq-asynchronous-communication) | [Outbox](#6-transactions-identity-and-the-outbox)

Read this guide if you want to understand the tools and concepts before reading the application code. It covers both the listings API and the messaging extension.

## 1. Maven: build the application

Maven reads `pom.xml`, resolves dependencies and runs the build lifecycle. Spring Boot's dependency management supplies compatible library versions, so the project does not specify a separate version for each starter.

```mermaid
flowchart LR
    A[pom.xml and Java] --> B[Compile]
    B --> C[Test]
    C --> D[Package JAR]
    D --> E[Verify]
```

| Command | What it does |
| --- | --- |
| `mvn spring-boot:run` | Starts the application locally on port 8080 |
| `mvn test` | Compiles and runs tests |
| `mvn clean verify` | Removes old build output, compiles, tests, packages and verifies |

Run commands from the repository root. Full integration tests require PostgreSQL. Mockito service tests do not require Spring, PostgreSQL or RabbitMQ.

## 2. Spring Boot: connect the pieces

```mermaid
flowchart LR
    A[HTTP request] --> C[Controller]
    C --> S[Service]
    S --> R[Repository]
    R --> D[(PostgreSQL)]
    S --> Q[RabbitTemplate]
    Q --> B[RabbitMQ]
    B --> L[Listener]
    L --> R
```

| Annotation | Role in this project |
| --- | --- |
| `@RestController` | Exposes HTTP endpoints |
| `@Service` | Holds application logic and business rules |
| `@Component` | Registers managed classes such as the listener, resolver and poller |
| `@Entity` | Maps a Java class to database data |
| `@Configuration` / `@Bean` | Defines configuration and managed objects |
| `@Transactional` | Defines the database transaction boundary |
| `@Valid` | Triggers request DTO validation |
| `@RabbitListener` | Receives messages from a queue |
| `@Modifying` | Marks JPQL update or delete queries |
| `@Scheduled` | Runs a method periodically when scheduling is enabled |

Spring creates and connects objects through dependency injection. Constructor parameters make dependencies visible. The `MessageServiceImpl` receives the recipient resolver, repository, RabbitTemplate, JsonMapper and listing service. Spring Data supplies repository implementations. Liquibase applies migrations at startup.

## 3. Libraries and reference documentation

These are the course project's versions or reference families, not a list of the newest releases. Check [pom.xml](../pom.xml) for configured dependencies.

| Library | Version / family | Reference |
| --- | --- | --- |
| Spring Boot | 4.1.1 | [Reference](https://docs.spring.io/spring-boot/4.1/reference/index.html) |
| Spring Framework | 7.0 | [Spring MVC](https://docs.spring.io/spring-framework/reference/7.0/web/webmvc.html) |
| Spring Security | 7.1 | [Reference](https://docs.spring.io/spring-security/reference/7.1/index.html) |
| Spring Data JPA | 4.1 | [Reference](https://docs.spring.io/spring-data/jpa/reference/4.1/index.html) |
| Spring AMQP | 4.1 | [Reference](https://docs.spring.io/spring-amqp/reference/4.1/index.html) |
| Jackson | 3.1 | [Project](https://github.com/FasterXML/jackson) |
| springdoc-openapi | 3.1.1 | [Reference](https://springdoc.org/) |
| RabbitMQ | 4.2 | [Documentation](https://www.rabbitmq.com/docs) |

### XML dependency (TP1 Step 4)

```xml
<dependency>
    <groupId>tools.jackson.dataformat</groupId>
    <artifactId>jackson-dataformat-xml</artifactId>
</dependency>
```

Jackson 3 uses `tools.jackson.*` packages for its core and dataformat libraries; annotations still use `com.fasterxml.jackson.annotation`. Spring Framework 7 provides native API versioning through `WebMvcConfigurer.configureApiVersioning`. The project configures this in `ApiVersioningConfig`.

### AMQP dependency (TP2)

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
</dependency>
```

The starter supplies the Spring AMQP integration. Both dependencies above are already present; do not add duplicates.

## 4. Choose the right test

| Test level | What it checks | Starts Spring? |
| --- | --- | --- |
| Unit | One class with controlled dependencies | No |
| Web slice | Controller, request validation and error mapping | Partial context |
| Integration | Real interactions such as JPA and PostgreSQL | Often |
| Smoke | Context starts and key beans are registered | Yes |
| HTTP API (Bruno) | The running application's public contract | Running application |

`MessageServiceTest` checks validation, persistence and publication order. `MessageRecipientResolverTest` checks recipient rules. `MessageRepositoryTest` uses database persistence and checks conditional updates. `MessageOutboxTest` checks claim, skip and failure handling. The TP1 adapter tests use a local HTTP server for geocoding responses.

A Mockito test is not evidence that the broker received a message. A database integration test of a conditional UPDATE is not a two-instance concurrency test. A smoke test checks wiring, not all business rules. The course requires a TP1 smoke test and a messaging smoke test; the latter should not depend on a live broker.

## 5. RabbitMQ: asynchronous communication

HTTP requests usually wait for a response. Messaging lets a producer hand work to a broker and a consumer process it separately. The buyer and seller do not have to be online at the same time. Here the consumer updates a stored conversation record; it does not push a notification to the seller's browser.

| Term | In this project |
| --- | --- |
| Producer | `MessageServiceImpl` or `MessageOutbox` |
| Exchange | `listings.direct`, routes by exact routing key |
| Routing key | `listings.messages` |
| Queue | `listings.messages`, durable quorum queue |
| Consumer | `MessageListener` |
| DLX / DLQ | Separate exchange and queue for rejected messages |
| RabbitAdmin | Declares topology defined in Java |
| RabbitTemplate | Sends a JSON envelope |

```mermaid
flowchart LR
    P[Producer] --> E[Direct exchange]
    E --> Q[Main queue]
    Q --> C[Consumer]
    Q --> X[Dead-letter exchange]
    X --> D[Dead-letter queue]
```

An exchange routes; a queue stores pending deliveries. A consumer acknowledgment is a broker-side signal that delivery processing completed. The listener uses automatic acknowledgment mode rather than issuing manual acknowledgments. Invalid JSON or missing required fields are rejected without requeueing. The delivery limit bounds repeated deliveries on the quorum queue. See the [RabbitMQ dead-letter documentation](https://www.rabbitmq.com/docs/dlx) for the distinction between exchanges and queues.

## 6. Transactions, identity and the outbox

A PostgreSQL transaction cannot automatically commit or roll back a separate RabbitMQ network call. Saving a row and publishing it are two operations with a failure window. Step 6 initially deleted the saved row when publication failed and returned 503. Step 8a keeps the record PENDING and returns 202. Step 8b retries pending rows.

`message_id` is the UUID generated by the application before saving or publishing. It stays the same through retries, unlike a new HTTP submission. The database's internal numeric `id` is a different identifier. The unique constraint and already-DELIVERED check make sequential duplicate deliveries safe at the row level.

| State | Meaning |
| --- | --- |
| PENDING | Stored, awaiting successful publication or a retry |
| SENT | Fast-path publication returned or a poller has claimed the row |
| DELIVERED | Consumer has stored the delivered state |

SENT is not a broker delivery receipt; a poller marks it before publication. A fast consumer can change a row to DELIVERED before the producer's final update. A conditional UPDATE prevents the producer from regressing the state.

Two pollers can read the same PENDING row. The database evaluates the status guard when they try to update it. Only one can change that row from PENDING to SENT while it remains claimed. An update count of zero means the poller should skip it. The failure path reverts only rows still SENT.

JPQL bulk UPDATE bypasses managed entity synchronization. A Java entity can keep an old status even after the database changed. Repository integration tests clear the persistence context before reading the new state. See [the implementation walkthrough](developer-guide.md#10-messaging).

## 7. Scheduling and recovery

`@EnableScheduling` activates `@Scheduled` methods. The poller uses fixed delay, so the next run begins after the previous run completes and the configured delay elapses. With fixed rate, starts are scheduled against a periodic clock. They are not the same when work takes time.

The default delay is 5000 ms. Reducing the delay may improve recovery latency but increases database polling load. The actual recovery time depends on processing time, broker availability and backlog size.

The claim-before-publish approach prevents two pollers from claiming the same PENDING row at once. It does not provide exactly-once delivery: a process can crash before publication, a network failure can leave publication ambiguous, and the synchronous producer can race with the poller. These are engineering trade-offs, not reasons to hide the implementation's limits.
