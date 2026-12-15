# Java and Spring basics

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Testing guide](testing-guide.md)

Read this first if you are new to Maven or Spring Boot. For the actual API contract, use the [exercise](../exercise.md).

## 1. Maven: build the application

Maven reads `pom.xml` to resolve dependencies and run the build lifecycle. Add libraries as dependencies instead of manually copying JAR files.

```mermaid
flowchart LR
    A[pom.xml + Java code] --> B[Compile]
    B --> C[Test]
    C --> D[Package JAR]
    D --> E[Verify]
```

| Command | What it does |
|---|---|
| `mvn spring-boot:run` | Starts the application locally on port 8080 |
| `mvn test` | Compiles and runs tests |
| `mvn clean verify` | Removes previous build output, compiles, tests, packages and verifies |

Run commands from the repository root. The full Spring context smoke test needs PostgreSQL; see the [testing guide](testing-guide.md).

## 2. Spring Boot: connect the pieces

```mermaid
flowchart TD
    A[HTTP request] --> C[RestController]
    C --> S[Service]
    S --> R[Repository]
    R --> D[(PostgreSQL)]
    E[Entity mapping] -.-> R
    F[Configuration + application.yml] -.-> C
    F -.-> S
    F -.-> R
```

| Annotation | Role in this project |
|---|---|
| `@RestController` | Exposes HTTP endpoints and maps responses |
| `@Service` | Holds application logic and business rules |
| `@Repository` | Identifies a persistence component; Spring Data also creates implementations of repository interfaces |
| `@Entity` | Maps a Java class to database data |
| `@Configuration` | Defines configuration and Spring beans |
| `@Transactional` | Defines a transaction boundary around service work |
| `@Valid` | Triggers request DTO validation |

Spring creates and connects managed components through dependency injection. For example, `ListingServiceImpl` receives repositories and a `MeterRegistry` through its constructor. The configuration file supplies database settings and other properties; Liquibase runs migrations at startup.

## 3. Libraries and reference documentation

These are the versions used in the course project, not a list of the newest releases. Check [pom.xml](../pom.xml) for the actual dependency configuration.

| Library | Version | Documentation |
|---|---|---|
| Spring Boot | 4.1.1 | [Reference](https://docs.spring.io/spring-boot/4.1/reference/index.html) |
| Spring Framework | 7.0 | [Spring MVC](https://docs.spring.io/spring-framework/reference/7.0/web/webmvc.html) |
| Spring Security | 7.1 | [Reference](https://docs.spring.io/spring-security/reference/7.1/index.html) |
| Spring Data JPA | 4.1 | [Reference](https://docs.spring.io/spring-data/jpa/reference/4.1/index.html) |
| Jackson | 3.1 | [Jackson project](https://github.com/FasterXML/jackson) |
| springdoc-openapi | 3.1.1 | [Reference](https://springdoc.org/) |

### XML dependency (Step 4)

The course skeleton includes the core dependencies. JSON/XML support adds the following dependency, already part of the current implementation:

```xml
<dependency>
    <groupId>tools.jackson.dataformat</groupId>
    <artifactId>jackson-dataformat-xml</artifactId>
</dependency>
```

Spring Boot manages its version. Jackson 3 uses `tools.jackson.*` rather than the Jackson 2 dataformat coordinates. Do not add a duplicate dependency.

Spring Framework 7 also provides native API versioning through `WebMvcConfigurer.configureApiVersioning`. The project configures this in `ApiVersioningConfig`.

## 4. Choose the right test

| Test level | What it checks | Starts Spring? |
|---|---|---|
| Unit | One class with controlled dependencies | No |
| Web slice | Controller, request validation and error mapping | Partial context |
| Integration | Real interactions between components, such as JPA and PostgreSQL | Often |
| HTTP API (Bruno) | The running application's public contract | Application must run |

Use unit tests for business decisions, integration tests for persistence and the Spring context, and Bruno for HTTP status codes and response fields. The geocoding adapter's local HTTP-server tests check actual HTTP response parsing without the public Nominatim service. Mock external dependencies in automated service tests. The course's explicit real-Nominatim Bruno check is a separate manual acceptance test.

The course does not require additional Java unit tests as a deliverable. They are useful when they make a specific behavior easier to verify. Keep tests small and readable rather than adding extra layers just for testing.
