# Developer Guide - Marketplace Listings API

[Project overview](../README.md) | [Exercise](../exercise.md) | [Verification](testing-guide.md) | [Team contributions](team-contributions.md) | [Java and Spring basics](java-spring-basics.md)

This guide explains how the API works, why we made certain choices and how to run it. It follows `main` at [1e46797](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1e467973a98e51f3299305db64ae58c601712abb), 15 December 2026. Geocoding is still on a separate branch.

## 1. Architecture

```mermaid
flowchart TD
    C[HTTP client] --> F[Spring Security]
    F --> W[Controller / request DTO]
    W --> S[Application service]
    S --> R[JPA repository]
    R --> D[(PostgreSQL)]
    S --> M[Micrometer counter]
    L[Liquibase at startup] --> D
    W --> O[Response DTO: JSON / XML]
    W -. MVC errors .-> E[GlobalExceptionHandler]
```

This is one Spring Boot application with a PostgreSQL database. The layers have different jobs:

| Layer | Responsibility | Start reading here |
|---|---|---|
| Configuration | Security and versioning | [SecurityConfig](../src/main/java/com/app/listings/config/SecurityConfig.java), [ApiVersioningConfig](../src/main/java/com/app/listings/config/ApiVersioningConfig.java) |
| Web | HTTP requests, validation and responses | [ListingController](../src/main/java/com/app/listings/web/controller/ListingController.java), [AuthController](../src/main/java/com/app/listings/web/controller/AuthController.java) |
| Application | Business rules and transactions | [ListingServiceImpl](../src/main/java/com/app/listings/application/service/ListingServiceImpl.java), [UserServiceImpl](../src/main/java/com/app/listings/application/service/UserServiceImpl.java) |
| Persistence | Entities and queries | [Listing](../src/main/java/com/app/listings/domain/entity/Listing.java), [ListingRepository](../src/main/java/com/app/listings/domain/repository/ListingRepository.java) |
| Error handling | HTTP error responses | [GlobalExceptionHandler](../src/main/java/com/app/listings/web/advice/GlobalExceptionHandler.java) |

The controller handles HTTP details. The service decides what is allowed and what needs to be saved. The repository deals with persistence. Keeping these responsibilities separate lets us change an API response without changing the database model.

## 2. Run locally

You need Docker with Compose. For running Maven on the host, you also need JDK 27 and Maven 3.9+. The commands assume Bash on Linux or WSL2. Run them from the repository root, where `pom.xml` and `docker-compose.yml` are located.

```bash
docker compose up -d --build
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

Wait until the API reports `UP`. If you want to debug Java from your IDE instead, stop the API container and run:

```bash
docker compose stop listings-api
docker compose up -d listings-postgres
mvn spring-boot:run
```

Both modes use port 8080, so run only one API instance.

```mermaid
flowchart LR
    H[Host / WSL] -->|8080| A[listings-api]
    H -->|8082| B[Adminer]
    H -->|5435| D[(PostgreSQL)]
    subgraph N[Docker network: middleware]
        A -->|5432| D
        B -->|5432| D
    end
    D --- V[(Persistent volume)]
```

| Tool | Address |
|---|---|
| Swagger | [localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| Health | [localhost:8080/actuator/health](http://localhost:8080/actuator/health) |
| Metrics | [localhost:8080/actuator/metrics](http://localhost:8080/actuator/metrics) |
| Migrations | [localhost:8080/actuator/liquibase](http://localhost:8080/actuator/liquibase) |
| Adminer | [localhost:8082](http://localhost:8082) |

From the host, PostgreSQL is at `localhost:5435`. Inside Docker, the API connects to `listings-postgres:5432`. In Adminer, select PostgreSQL and use server `listings-postgres`; the database name, user and password are all `listings` in the local Compose setup. These are teaching defaults, not production credentials.

The [configuration](../src/main/resources/application.yml) contains the database, Liquibase, Jackson and Actuator settings. See [docker-compose.yml](../docker-compose.yml) for container settings.

## 3. Try the API

| Method | Path | Success | Access |
|---|---|---|---|
| POST | `/auth/register` | 201 | Public |
| GET | `/auth/me` | 200 | Authenticated |
| POST | `/listings` | 201 | Seller |
| GET | `/listings` | 200 | Public, visibility rules apply |
| GET | `/listings/{id}` | 200 | Public if active; hidden only to owner |
| PUT | `/listings/{id}` | 200 | Owner seller |
| DELETE | `/listings/{id}` | 204 | Owner seller |

These examples use V1 unless specified. Expected status codes are comments, not test results. Create a fresh local demo account first:

```bash
BASE=http://localhost:8080
DEMO_EMAIL="demo-$(date +%s)@example.org"
DEMO_PASSWORD='demo-local-123'
AUTH="$DEMO_EMAIL:$DEMO_PASSWORD"

# Register (201)
curl -i -X POST "$BASE/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$DEMO_EMAIL\",\"username\":\"Demo\",\"password\":\"$DEMO_PASSWORD\"}"

# Current account (200)
curl -fsS -u "$AUTH" "$BASE/auth/me"

# Counter before creation
curl -fsS "$BASE/actuator/metrics/listings.creations"

# Create a listing (201)
curl -i -u "$AUTH" -X POST "$BASE/listings?version=1" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS"}'

# Search without authentication (200)
curl -fsS -H 'Accept: application/json' \
  "$BASE/listings?category=SPORTS&maxPrice=400&page=0&size=5&sort=price,asc"

# Counter should have increased by one if there were no other writes
curl -fsS "$BASE/actuator/metrics/listings.creations"
```

Set `ID` to the ID returned by your POST before running these requests:

```bash
# Replace 123 with your actual listing ID
ID=123

# Read in JSON and XML (200)
curl -fsS -H 'Accept: application/json' "$BASE/listings/$ID"
curl -fsS -H 'Accept: application/xml' "$BASE/listings/$ID"

# Update (200)
curl -i -u "$AUTH" -X PUT "$BASE/listings/$ID" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":320,"category":"SPORTS","active":true}'

# Invalid input (422)
curl -i -u "$AUTH" -X POST "$BASE/listings" \
  -H 'Content-Type: application/json' \
  -d '{"title":"","price":0,"category":"SPORTS"}'

# Delete (204)
curl -i -u "$AUTH" -X DELETE "$BASE/listings/$ID"
```

### Actual local results

![Swagger creation response with status 201](images/listing-creation.png)

The V1 demo created a MacBook Pro listing with ID 9, price 850 and category ELECTRONICS. The response includes the creation timestamp, `Location` header and V1 deprecation headers.

![Filtered XML response with page information](images/content-negotiation-xml.png)

The XML screenshot shows the result of a direct search for electronics priced at most 1000, with page 0 and size 5. There was one matching listing. It demonstrates retrieval, pagination metadata and XML output, but not the ordering of multiple records. The screenshot does not show the HTTP status.

Use the `Accept` header to choose JSON or XML. The server returns the same resource in a different format. Do not publish generated Curl blocks containing Authorization headers.

## 4. Creating a listing

```mermaid
sequenceDiagram
    participant C as Client
    participant F as Security
    participant W as Controller
    participant S as Service
    participant D as Database
    C->>F: POST /listings
    F->>W: Authenticated seller
    W->>W: Validate request DTO
    W->>S: create(ownerId, dto)
    S->>D: Save listing
    D-->>S: Saved entity
    S->>S: Increment counter
    S-->>W: Listing
    W-->>C: 201 + Location + response DTO
```

The owner is resolved from the authenticated account, not supplied by the client. The application generates the ID and creation date. New listings are active.

The DTO validates a nonblank title (up to 120 characters), a positive price, a category and an optional description (up to 2000 characters). `BigDecimal` matches the database's `NUMERIC(10,2)` price column better than floating-point arithmetic. The timestamp is truncated to microseconds. Database constraints still matter even when the DTO passes validation.

## 5. Search and access rules

```mermaid
flowchart LR
    Q[Category / price / caller] --> F[Database filters]
    F --> V[Visible listings]
    V --> P[Sort and paginate]
    P --> D[Response DTOs + page metadata]
```

`ListingRepository.search()` combines the optional filters with the visibility rule `active = true OR owner.id = requestingUserId`. The filtering happens in the database, not after loading a page into Java. This keeps both the results and total count consistent with the caller's access rights.

`Pageable` handles page size, page number and sorting. Both versions default to size 20. V1 defaults to ID sorting; V2 currently has no explicit default sort. The Spring Data `VIA_DTO` setting provides the `content` and `page` response structure.

Authentication identifies the caller. Authorization checks what they may do. Spring Security uses HTTP Basic, BCrypt password hashes and stateless sessions. The service checks ownership separately from the endpoint role check.

| Caller | Active read | Hidden read | Update/delete |
|---|---|---|---|
| Anonymous | 200 | 404 | 401 |
| Other seller | 200 | 404 | 403 if active, 404 if hidden |
| Owner seller | 200 | 200 | 200 / 204 |

Returning 404 for a hidden listing avoids telling another user whether it exists. V1 response DTOs do not expose internal ownership or visibility fields.

Other expected errors: malformed input or unsupported version returns 400, duplicate email returns 409 and validation failure returns 422. `GlobalExceptionHandler` maps MVC/domain exceptions to problem details. Authentication failures occur before the controller.

For production, Basic authentication needs TLS. Review CSRF, public management endpoints and error responses before exposing this application publicly. The local lab configuration is not a production security design.

## 6. Database and API versions

```mermaid
flowchart LR
    A[v1.0: IDs] --> B[v1.0.1: Accounts]
    B --> C[v1.0.2: V1 listings]
    C --> D[v1.1: Seven nullable V2 fields]
```

Liquibase manages the schema; Hibernate has `ddl-auto: none`. The `databasechangelog` table records applied changesets. Once a migration has been applied, do not edit it. Add a new migration instead.

The `listing.user_id` column maps to the owner through JPA. The ORM relationship is not itself a database foreign-key constraint; inspect the migrations to see which constraints actually exist.

The seven new fields are `negotiable`, `street_address`, `city`, `postal_code`, `country`, `latitude` and `longitude`. They are nullable so old records survive the migration. Java `Boolean` and `Double` wrappers can represent null, unlike primitive types.

### V1 and V2

```mermaid
flowchart TD
    R[Request with version parameter] --> V{API version}
    V -->|1 or default| A[V1 DTO]
    V -->|2| B[V2 DTO]
    A --> S[Shared service rules]
    B --> S
    S --> E[(Shared listing table)]
```

The query parameter `version` selects the API contract. V1 is the default, with deprecation on 1 January 2026 and sunset on 1 January 2027. V2 has its own request and response DTOs. The data remains in the same table.

| Fields | V1 | V2 public | V2 owner |
|---|---|---|---|
| ID, title, description, price, category, creationDate | Yes | Yes | Yes |
| negotiable | No | If non-null | If non-null |
| active, streetAddress, city, postalCode, country, latitude, longitude | No | No | If non-null |

`ListingV2ResponseDto.from(listing, isOwner)` fills private fields only for the owner. Jackson omits null fields. V1 writes do not modify V2 columns.

To try V2 with the demo account from section 3:

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS","negotiable":true,"city":"Clermont-Ferrand"}'

# Set ID to the new V2 listing ID before these requests
curl -fsS -u "$AUTH" "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=1"
```

The owner should see the city in V2. Anonymous V2 and V1 responses should not expose it. The two OpenAPI groups are [listings-v1](http://localhost:8080/v3/api-docs/listings-v1) and [listings-v2](http://localhost:8080/v3/api-docs/listings-v2).

V2 is now on `main`, but acceptance tests are still pending. In the current `updateV2()` code, optional fields are assigned directly, even when null. Step 6b requires absent or null V2 fields to keep their previous values. This needs a fix and a regression test before delivery.

## 7. Metrics and geocoding

The `listings.creations` counter is registered in the service constructor with `MeterRegistry`. Both `create()` and `createV2()` increment it after the repository save. It is available at [the Actuator metric endpoint](http://localhost:8080/actuator/metrics/listings.creations), with the `application=listings` tag.

The counter starts at zero on restart. A valid creation adds one; a rejected request should not increase it. It is an in-memory metric, not a permanent audit log. Because the increment occurs before the transaction commits, a later rollback could produce an inaccurate count. We follow the exercise's save-then-increment approach here.

### Geocoding (work in progress)

```mermaid
flowchart TD
    S[V2 service: planned integration] -.-> P[GeocodingPort]
    P --> A[NominatimGeocodingAdapter]
    A --> N[Nominatim API]
    N --> R{Result}
    R -->|Found| C[Coordinates]
    R -->|Failure / no result| F[Planned WARN + null coordinates]
    C -.-> D[Save listing]
    F -.-> D
```

The [geocoding branch](https://github.com/ErkinTunc/Marketplace-Listings-API/tree/feat/geocoding) contains the port, adapter and JUnit tests. It uses `RestClient`, an identifying User-Agent and configurable connection/read timeouts of 3000 ms each. The adapter parses `lat` and `lon` into a coordinates record. Empty results return `Optional.empty()`; HTTP errors propagate to the caller.

The next step is to connect this to V2 writes with a nonblank street address. An error or empty result should clear coordinates, write a WARN log and still save the listing. Without a street address, there should be no external call. This fallback is not implemented yet. Connect and read timeouts are separate limits, not a guaranteed total request deadline. See [Step 7 verification](testing-guide.md) and review the external service's usage policy before production use.

## 8. Testing and debugging

```bash
mvn clean verify
# Rebuild after Java or resource changes
docker compose up -d --build listings-api
curl -fsS http://localhost:8080/actuator/health
```

The Maven smoke test needs PostgreSQL. Without a host JDK, use the course's Docker build:

```bash
docker compose up -d listings-postgres
docker run --rm --network middleware \
  -e DB_HOST=listings-postgres -e DB_PORT=5432 \
  -v "$PWD":/app -v listings-m2:/root/.m2 -w /app \
  maven:3-eclipse-temurin-27 mvn -B clean verify
```

Open `bruno/`, select the `local` environment and run `Setup - accounts` once per fresh database. Use the folders listed in the [exercise](../exercise.md).

| Step | What to check |
|---|---|
| 1, 2a-2e | Accounts, CRUD, validation, filters and paging |
| 3 | Anonymous reads, ownership, hidden listings |
| 4 | JSON and XML |
| 5 | Migration on existing data, V1 unchanged |
| 6a/6b | Versions, private fields, compatible updates, OpenAPI groups |
| 8 | Counter at startup, +1 on creation, unchanged on invalid request, reset on restart |
| 7 (bonus) | Real geocoder and slow-server fallback after integration |

The geocoding branch also has three local HTTP-server tests for successful coordinates, an empty result and an HTTP error. On that branch, run `mvn -Dtest=NominatimGeocodingAdapterTest test`.

```mermaid
flowchart TD
    A[Unexpected response] --> B{API healthy?}
    B -->|No| L[Check container logs and database]
    B -->|Yes| S{Status or behavior}
    S -->|401 / 403| AU[Check identity and ownership]
    S -->|404| VI[Check ID and visibility]
    S -->|400 / 422| VA[Check input and version]
    S -->|500| EX[Read server exception]
    S -->|Old behavior| IM[Rebuild image]
```

During access-control testing, rebuilding the API image restored the expected results after initial failures. A stale image was suspected, but the original cause was not conclusively established.

```bash
docker compose ps
docker compose logs --tail=100 listings-api
# If the API still appears to use old code
docker compose up -d --build --force-recreate listings-api
```

### Swagger issues found during the demo

The V1 creation returned 201, but Swagger called it undocumented. Swagger also encoded the pageable sort array as a JSON string, which returned 500. The direct URL with `sort=price,asc` worked and returned the XML page in section 3.

Recheck this with the new V1/V2 groups. Possible fixes are `@ParameterObject` on `Pageable`, declaring the 201 response, returning 400 for invalid sort input and avoiding internal exception details in responses. These changes are not implemented yet. Do not weaken JPA sort validation. Use multiple listings to verify sorting in both directions.

### Final delivery

- Run Maven and all completed core and bonus Bruno folders, including the new V2 contract and both versions of the creation counter.
- Verify the migration on existing records, then repeat tests with a fresh disposable database. `docker compose down -v` deletes volumes, so back up anything important or use a separate disposable setup.
- Check Adminer for `app_user`, `listing`, `databasechangelog` and `databasechangeloglock`. Check logs and remove old TODOs/stubs.

```bash
grep -rnE 'TODO|Not implemented|UnsupportedOperationException' src/main/java
docker compose logs listings-api | grep -E ' ERROR '
```

Final integrated test results have not been recorded here. Add actual Bruno and Actuator screenshots when these checks are complete.

## 9. Design decisions

| Choice | Reason | Trade-off |
|---|---|---|
| DTOs separate from entities | Control the public contract | Extra mapping code |
| Database-side paging | Avoid loading all listings; keep visibility and counts consistent | Query/index tuning may be needed at scale |
| Service ownership checks | Keep resource rules in one place | Every new write path must use them |
| Additive migrations | Keep existing data | Future constraints may need backfills |
| Constructor-registered metric | Available before the first write | Resets on restart |
| Port and adapter for geocoding | Test the external dependency separately | Fallback is still to be integrated |

No production deployment, throughput or latency benchmark is claimed. The next steps are V2 acceptance, geocoding integration, final tests and the RabbitMQ extension.
