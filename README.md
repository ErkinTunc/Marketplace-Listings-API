# Marketplace Listings API

A Java backend for a classifieds marketplace. Sellers can publish and manage their own listings, while anyone can browse active listings by category and price.

M1 Computer Science, UCA / ISIMA | Team project | Local Docker demo

## Architecture

```mermaid
flowchart LR
    C[API client] <-->|REST: JSON / XML| A[Spring Boot API]
    A <-->|Spring Data JPA| D[(PostgreSQL)]
    L[Liquibase] -->|Schema migrations| D
    A --> M[Actuator metrics]
```

Java 27 | Spring Boot 4.1.1 | PostgreSQL 16 | Spring Security | Liquibase | Micrometer | Docker

## Team contributions

Developed by **[Erkin Tunc Boya](https://github.com/ErkinTunc)** and **[Oumaima Bougrine](https://github.com/oumaima-bougrine)** as part of our M1 Middleware course at UCA / ISIMA.

| Contribution                              | Developer                                      | Pull Request / Commit                                                                                                                                                                                                                     |
| ----------------------------------------- | ---------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| User accounts and database setup          | [Oumaima](https://github.com/oumaima-bougrine) | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/6a886c0d1857393cdf6e6d295a6f5d6a9d683c95)                                                                                                                           |
| Listing creation and validation           | [Erkin](https://github.com/ErkinTunc)          | [PR #1](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/1)                                                                                                                                                                     |
| Listing retrieval, update and deletion    | [Oumaima](https://github.com/oumaima-bougrine) | [Read](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/b0696ff66da0afafd6c968778745ab69890c63e5), [Update/Delete](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/d9b47e45ae40efb268a7fb33627cd38cd0a2ac97)     |
| Search, filtering and pagination          | [Erkin](https://github.com/ErkinTunc)          | [PR #2](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/2)                                                                                                                                                                     |
| Authorization and ownership rules         | [Erkin](https://github.com/ErkinTunc)          | [PR #3](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/3)                                                                                                                                                                     |
| JSON/XML content negotiation              | [Oumaima](https://github.com/oumaima-bougrine) | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/c3f64370849ed3cb5c07ea1db8705d0be0db08ff)                                                                                                                           |
| Database schema evolution                 | [Erkin](https://github.com/ErkinTunc)          | [PR #4](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/4)                                                                                                                                                                     |
| API versioning and backward compatibility | [Oumaima](https://github.com/oumaima-bougrine) | [Versioning](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/3f096940f66a5706da4e75a75150cd62b86d2650), [V2 contract](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1e467973a98e51f3299305db64ae58c601712abb) |
| Business metrics and observability        | [Erkin](https://github.com/ErkinTunc)          | [PR #5](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/5)                                                                                                                                                                     |

We share responsibility for code reviews, testing and final integration.

See [Team contributions](docs/team-contributions.md) for the full task distribution and ongoing work.

## See it working

![Local Swagger response showing HTTP 201 and the new listing](docs/images/listing-creation.png)

An actual V1 request created listing 9 and returned HTTP 201 with its `Location` header.

Start the API from the repository root:

```bash
docker compose up -d --build
curl -fsS http://localhost:8080/actuator/health
```

Once it is running: [Swagger UI](http://localhost:8080/swagger-ui.html) | [Listings](http://localhost:8080/listings) | [Creation counter](http://localhost:8080/actuator/metrics/listings.creations)

## Documentation and status

[Developer guide](docs/developer-guide.md) - Architecture, API examples and design decisions.

[Testing guide](docs/testing-guide.md) | [Java and Spring basics](docs/java-spring-basics.md) | [Team contributions](docs/team-contributions.md)

All five contributions above are merged. V2 code is on `main`, with final tests still pending. The geocoding adapter is on a separate branch; integration is not finished. RabbitMQ messaging and distance search are planned, not implemented on `main`.

Based on the [course TP1 skeleton](https://github.com/vincentimes42/middleware-listings-tp). This is an academic project, not a production deployment.
