# Marketplace Listings API

A Java backend for a classifieds marketplace. Sellers manage their own listings; buyers browse active listings by category, price or distance. The API keeps private listing details visible only to their owners and saves listings even when the external geocoder fails.

M1 Middleware | UCA / ISIMA | Two-person academic project

Java 27 · Spring Boot 4.1.1 · PostgreSQL 16 · Spring Security · Liquibase · Docker

## What the backend does

| Problem | Solution |
|---|---|
| Sellers must not edit another seller's listing | Authentication, ownership checks and visibility rules |
| Older clients must keep working as the API evolves | V1/V2 DTOs and additive database migrations |
| An external geocoder may be slow or unavailable | Configurable timeouts, WARN log and a save without GPS coordinates |
| Buyers need to find nearby listings | V2 distance search using Haversine, with filtering before pagination |
| Operators need to observe listing creation | Micrometer counter exposed through Actuator |

## Our contributions

| Developer | Main contributions |
|---|---|
| [Erkin Tunc Boya](https://github.com/ErkinTunc) | Listing creation, search and pagination, access control, V2 schema migration, metrics, geocoding and service refactoring |
| [Oumaima Bougrine](https://github.com/oumaima-bougrine) | Accounts, initial listing model, read/update/delete, JSON/XML, API versioning, V2 contract and distance search |

[Individual tasks, pull requests and commit links](docs/team-contributions.md)

## See it working

![Swagger response showing a listing created with HTTP 201 and a Location header](docs/images/listing-creation.png)

Actual local V1 creation: a MacBook Pro listing returned HTTP 201 and its resource location. [XML example](docs/images/content-negotiation-xml.png) shows a filtered listing page.

## Run locally

With Docker and Compose installed, run from the repository root:

```bash
docker compose up -d --build --wait
curl -fsS http://localhost:8080/actuator/health
```

Once health reports `UP`, open [Swagger UI](http://localhost:8080/swagger-ui.html), [the public listings](http://localhost:8080/listings) or [the creation counter](http://localhost:8080/actuator/metrics/listings.creations). Use local demo accounts and addresses only.

For Maven tests, install JDK 27 and Maven 3.9+, keep PostgreSQL running, then execute `mvn clean verify`. See the [testing guide](docs/testing-guide.md) for the Docker-only alternative and Bruno collection.

## API at a glance

V1 is the default. Add `?version=2` for V2, including optional address fields and distance search. Both versions use the same database.

| Method | Example | Access |
|---|---|---|
| POST | `/auth/register` | Public |
| GET | `/auth/me` | Authenticated |
| POST | `/listings?version=2` | Seller |
| GET | `/listings?category=SPORTS&maxPrice=400&page=0&size=5` | Public |
| GET | `/listings/1?version=2` | Visible listing |
| PUT | `/listings/1?version=2` | Owner |
| DELETE | `/listings/1` | Owner |
| GET | `/listings?version=2&lat=48.86&lng=2.35&radius=5` | Public |

[Runnable examples for every endpoint, including JSON and XML](docs/developer-guide.md#3-try-the-api) · [Versioning](docs/developer-guide.md#6-database-and-api-versions) · [GPS fallback and metrics](docs/developer-guide.md#7-metrics-and-geocoding)

## Architecture

```mermaid
flowchart LR
    C[API client] <-->|REST JSON / XML| W[Spring Security and controllers]
    W --> S[Application service]
    S --> R[JPA repository]
    R --> D[(PostgreSQL)]
    L[Liquibase] --> D
    S --> M[Micrometer]
    S --> P[Geocoding port]
    P --> N[Nominatim adapter]
```

Controllers handle HTTP, services enforce business rules and repositories handle persistence. A geocoding port separates the external HTTP client from listing logic. [Design decisions and trade-offs](docs/developer-guide.md#9-design-decisions).

### Distance search: implementation and trade-offs

The V2 distance search uses the Haversine formula, implemented in Java. This approach keeps the solution simple, database-independent and easy to test, without requiring PostGIS.

The service filters listings by visibility, category and price, excludes those without coordinates, then calculates distances, keeps nearby results and applies pagination.

This is suitable for a small dataset, but requires loading matching listings into memory. For larger datasets, a SQL-based calculation or PostGIS with a spatial index would be more efficient.

## Verification and status

TP1 core features and all three bonus features are merged into `main`. During geocoding integration, local Bruno runs were reported as passing for access rules, V2 contract, geolocation, metrics and distance search. The final clean-database regression run and dedicated slow-geocoder check are not yet recorded.

- [Developer guide](docs/developer-guide.md): examples, architecture and technical choices.
- [Testing guide](docs/testing-guide.md): JUnit, Bruno, timeout and delivery checks.
- [Java and Spring basics](docs/java-spring-basics.md): background for working on the project.

Based on the [course TP1 skeleton](https://github.com/vincentimes42/middleware-listings-tp). This is a local academic implementation, not a production deployment. RabbitMQ messaging is a separate follow-up exercise and is not included in this TP1 snapshot.
