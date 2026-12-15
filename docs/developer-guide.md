# Developer guide

[Project overview](../README.md) | [Exercise](../exercise.md) | [Testing guide](testing-guide.md) | [Team contributions](team-contributions.md)

This guide describes the TP1 implementation on `main` after [PR #7](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/7). It explains the request flow, runnable examples and the main design choices.

## 1. Architecture

```mermaid
flowchart TD
    C[HTTP client] --> F[Spring Security]
    F --> W[Controller and request DTO]
    W --> S[Application service]
    S --> R[JPA repository]
    R --> D[(PostgreSQL)]
    S --> P[GeocodingPort]
    P --> A[NominatimGeocodingAdapter]
    A --> N[Nominatim API]
    S --> M[Micrometer counter]
    L[Liquibase at startup] --> D
    W --> O[Response DTO: JSON / XML]
    W -. MVC errors .-> E[GlobalExceptionHandler]
```

| Layer | Responsibility | Source |
|---|---|---|
| Configuration | Security and API versions | [SecurityConfig](../src/main/java/com/app/listings/config/SecurityConfig.java), [ApiVersioningConfig](../src/main/java/com/app/listings/config/ApiVersioningConfig.java) |
| Web | HTTP requests, validation and responses | [ListingController](../src/main/java/com/app/listings/web/controller/ListingController.java), [AuthController](../src/main/java/com/app/listings/web/controller/AuthController.java) |
| Application | Business rules and transactions | [ListingServiceImpl](../src/main/java/com/app/listings/application/service/ListingServiceImpl.java), [UserServiceImpl](../src/main/java/com/app/listings/application/service/UserServiceImpl.java) |
| Persistence | Entity mapping and queries | [Listing](../src/main/java/com/app/listings/domain/entity/Listing.java), [ListingRepository](../src/main/java/com/app/listings/domain/repository/ListingRepository.java) |
| Infrastructure | External geocoding | [GeocodingPort](../src/main/java/com/app/listings/application/port/GeocodingPort.java), [NominatimGeocodingAdapter](../src/main/java/com/app/listings/infrastructure/geo/NominatimGeocodingAdapter.java) |
| Errors | HTTP problem details | [GlobalExceptionHandler](../src/main/java/com/app/listings/web/advice/GlobalExceptionHandler.java) |

One Spring Boot application owns the business logic. DTOs separate the HTTP contract from the JPA entities. The service uses private helpers for creation, ownership, V2 mapping, geocoding and distance search rather than putting these details in controllers.

## 2. Run locally

Docker with Compose is enough to start the application. For host Maven builds use JDK 27 and Maven 3.9+. Commands assume Bash in Linux or WSL2, from the repository root.

```bash
docker compose up -d --build --wait
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

A container marked `Started` may still be initializing. Check health before sending requests. To run the API from an IDE instead:

```bash
docker compose stop listings-api
docker compose up -d --wait listings-postgres
mvn spring-boot:run
```

Run only one API instance on port 8080.

| Service | Address |
|---|---|
| Swagger | [localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| Health | [localhost:8080/actuator/health](http://localhost:8080/actuator/health) |
| Metrics | [localhost:8080/actuator/metrics](http://localhost:8080/actuator/metrics) |
| Migrations | [localhost:8080/actuator/liquibase](http://localhost:8080/actuator/liquibase) |
| Adminer | [localhost:8082](http://localhost:8082) |
| PostgreSQL | Host `localhost:5435`; Docker `listings-postgres:5432` |

In Adminer choose PostgreSQL and server `listings-postgres`. Database, user and password are `listings` in the local setup. These are lab defaults, not production credentials. Containers share the `middleware` network; database data is stored in a volume.

Configuration: [application.yml](../src/main/resources/application.yml) and [docker-compose.yml](../docker-compose.yml).

## 3. Try the API

The examples below are reproducible requests and expected responses, not a record of a new test run. Use the same terminal for the variables and commands. V1 is the default.

### Accounts, creation and search (JSON)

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

# Create a listing (201, Location header)
curl -i -u "$AUTH" -X POST "$BASE/listings?version=1" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS"}'

# Public search (200)
curl -fsS -H 'Accept: application/json' \
  "$BASE/listings?category=SPORTS&maxPrice=400&page=0&size=5&sort=price,asc"
```

### Read, update and delete

Set `ID` to the actual listing ID from the creation response.

```bash
ID=123 # replace with the returned ID

# Read (200)
curl -fsS -H 'Accept: application/json' "$BASE/listings/$ID"

# Update (200)
curl -i -u "$AUTH" -X PUT "$BASE/listings/$ID" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":320,"category":"SPORTS","active":true}'

# Invalid listing (422)
curl -i -u "$AUTH" -X POST "$BASE/listings" \
  -H 'Content-Type: application/json' \
  -d '{"title":"","price":0,"category":"SPORTS"}'

# Delete (204, empty body)
curl -i -u "$AUTH" -X DELETE "$BASE/listings/$ID"
```

### XML content negotiation

Use `Content-Type` to identify a request body and `Accept` to choose the response format. The following XML creation matches the course's Bruno example.

```bash
# XML in, XML out (201)
curl -i -u "$AUTH" -X POST "$BASE/listings" \
  -H 'Content-Type: application/xml' -H 'Accept: application/xml' \
  -d '<listing><title>Kayak</title><price>500</price><category>SPORTS</category></listing>'

# Read the collection in XML (200)
curl -fsS -H 'Accept: application/xml' "$BASE/listings?category=SPORTS"
```

Errors are returned as problem details. Unsupported request content types return 415; unsupported response formats return 406.

### Actual local results

![Swagger creation response with status 201](images/listing-creation.png)

The V1 demo created listing 9, a MacBook Pro priced at 850, and returned its Location and deprecation headers.

![Filtered XML response with page information](images/content-negotiation-xml.png)

The XML screenshot shows an electronics search capped at 1000, with one matching record. It demonstrates XML and page metadata, not ordering across multiple records or the full test suite. Do not publish Authorization headers in screenshots.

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
    W->>W: Validate DTO
    W->>S: create or createV2
    Note over S: Resolve owner, set date and active state
    Note over S: V2 only: enrich GPS if street provided
    S->>D: Save listing
    D-->>S: Saved entity
    S->>S: Increment counter
    S-->>W: Listing
    W-->>C: 201 + Location + response DTO
```

The owner comes from the authenticated account, never the request body. New listings are active. Input validation requires a nonblank title (up to 120 characters), positive price and category; the optional description is limited to 2000 characters. Prices use `BigDecimal` with a `NUMERIC(10,2)` database column. Creation timestamps are truncated to microseconds.

## 5. Search and access rules

`ListingRepository.search()` combines category and maximum-price filters with `active = true OR owner.id = requestingUserId`. Regular search applies these conditions in the database before pagination, so inaccessible rows do not inflate page counts. V1 defaults to page size 20 and ID sorting; V2 defaults to size 20 without an explicit normal-search sort. `@ParameterObject` exposes the pageable parameters in Swagger.

Spring Security uses HTTP Basic, BCrypt password hashes and stateless sessions. The service checks ownership separately from the endpoint role restriction.

| Caller | Active read | Hidden read | Update/delete |
|---|---|---|---|
| Anonymous | 200 | 404 | 401 |
| Other seller | 200 | 404 | 403 if active, 404 if hidden |
| Owner | 200 | 200 | 200 / 204 |

A hidden listing returns 404 to a non-owner rather than revealing its existence. Validation errors return 422, duplicate emails 409, and malformed input or unsupported versions 400. See [the exercise's status-code reference](../exercise.md#appendix-c--status-codes).

### V2 distance search

```bash
curl -fsS "$BASE/listings?version=2&lat=48.86&lng=2.35&radius=5"
```

All three parameters are required together. Latitude is between -90 and 90, longitude between -180 and 180, and radius is a positive integer in kilometers. Incomplete or invalid parameters return 400, as does any distance parameter in V1.

The service retrieves visible candidates with the normal category and price filters, excludes records without GPS coordinates, computes Haversine distances using an Earth radius of 6371 km, filters by radius, sorts closest first and paginates the result. The response still uses the normal V2 visibility rules.

This in-memory approach is straightforward for the lab. It loads all matching candidates and recalculates distances during sorting. Large datasets would need a different approach, such as a database-side geographic query. No scalability benchmark has been run.

## 6. Database and API versions

```mermaid
flowchart LR
    A[v1.0: IDs] --> B[v1.0.1: Accounts]
    B --> C[v1.0.2: V1 listings]
    C --> D[v1.1: Seven nullable V2 fields]
```

Liquibase manages the schema; Hibernate uses `ddl-auto: none`. The new nullable columns are `negotiable`, `street_address`, `city`, `postal_code`, `country`, `latitude` and `longitude`. Old records can remain unchanged. Applied changesets must not be edited: add a new one instead. JPA maps `listing.user_id` to its owner; that mapping alone does not establish a database foreign-key constraint.

V1 is the default version. Its configured deprecation date is 1 January 2026 and sunset date is 1 January 2027. V2 has separate request/response DTOs but uses the same table.

| Fields | V1 | V2 public | V2 owner |
|---|---|---|---|
| ID, title, description, price, category, creationDate | Yes | Yes | Yes |
| negotiable | No | If non-null | If non-null |
| active, address, GPS | No | No | If non-null |

`ListingV2ResponseDto.from(listing, isOwner)` controls private field exposure. Jackson omits nulls. V1 writes leave V2 fields untouched. V2 updates replace base fields but preserve omitted or null V2-specific fields through `applyV2Updates()` and `applyOptionalV2Fields()`.

### Try V2 and compare visibility

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS","negotiable":true,"city":"Clermont-Ferrand"}'

# Set ID to the new V2 listing ID
curl -fsS -u "$AUTH" "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=1"

# Update base fields without erasing negotiable or city
curl -i -u "$AUTH" -X PUT "$BASE/listings/$ID?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":320,"category":"SPORTS"}'
```

The owner should still see the city in V2 after the update. Anonymous V2 and V1 responses must not expose it. OpenAPI groups: [V1](http://localhost:8080/v3/api-docs/listings-v1) and [V2](http://localhost:8080/v3/api-docs/listings-v2).

## 7. Metrics and geocoding

### Creation counter

`listings.creations` is registered in the service constructor, so it exists before the first write. Both creation methods use `saveCreatedListing()`, which increments the counter after the repository save returns.

```bash
curl -fsS "$BASE/actuator/metrics/listings.creations"
```

A successful creation adds one; a rejected request does not. The counter resets on restart. It is an in-memory metric, not an audit log. A rollback after the increment could make the count inaccurate because the increment happens before the transaction commits.

### Geocoding and failure handling

```mermaid
flowchart TD
    V[V2 POST or PUT] --> Q{Nonblank street in request?}
    Q -->|No| D[Keep request or existing GPS]
    Q -->|Yes| P[GeocodingPort]
    P --> A[Nominatim adapter]
    A --> R{Coordinates returned?}
    R -->|Yes| C[Replace GPS coordinates]
    R -->|No or exception| F[WARN and clear GPS]
    D --> S[Save listing]
    C --> S
    F --> S
```

`GeocodingPort` returns optional coordinates. The adapter uses `RestClient`, an identifying User-Agent, and connect/read timeouts from `listings.geo.timeout-ms` (3000 ms each). It parses the first result and rejects missing, nonnumeric, nonfinite or out-of-range coordinates. The service catches `RestClientException`, logs the address and reason, clears both coordinates and still saves the listing.

A nonblank street in the current request triggers the call. City and country come from the updated listing. Without a street in the request, no geocoding call is made; explicitly supplied coordinates are used and omitted PUT coordinates are preserved. A successful lookup takes precedence over client-provided coordinates.

Example using a public address and the demo account:

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS","streetAddress":"10 Rue de Rivoli","city":"Paris","country":"France"}'
```

Expected: 201 with coordinates if the lookup succeeds, or 201 without coordinates if it fails. A V2 PUT follows the same enrichment rule and returns 200 on a successful save.

The timeouts bound connection and read waits separately, not total request latency. The [slow-server test](testing-guide.md#3-step-7-geocoding-timeout-bonus) checks the fallback. The public geocoder has a [usage policy](https://operations.osmfoundation.org/policies/nominatim/); use public demo addresses and avoid sending private data or repeated automated traffic. The current lab implementation does not enforce a global request-rate limit.

## 8. Testing and debugging

```bash
mvn clean verify
mvn -Dtest=NominatimGeocodingAdapterTest test
```

The adapter tests use a local HTTP server to check a successful response, an empty result and an HTTP error. The Spring context test needs PostgreSQL. Without a host JDK, run the Maven build in Docker:

```bash
docker compose up -d --wait listings-postgres
docker run --rm --network middleware \
  -e DB_HOST=listings-postgres -e DB_PORT=5432 \
  -v "$PWD":/app -v listings-m2:/root/.m2 -w /app \
  maven:3-eclipse-temurin-27 mvn -B clean verify
```

After Java or resource changes, rebuild the API image:

```bash
docker compose up -d --build --wait listings-api
curl -fsS http://localhost:8080/actuator/health
docker compose logs --tail=100 listings-api
```

During access-rule testing, rebuilding the image restored the expected results after initial failures. A stale image was suspected, but the original cause was not conclusively established. A startup connection reset also disappeared once Spring Boot was ready.

The initial Swagger demo showed an undocumented 201 response and a JSON-encoded sorting parameter. `@ParameterObject` has since been added to both list methods. Verify the generated Swagger request and multiple-record sorting separately; invalid-sort error handling and explicit OpenAPI 201 documentation are not claimed as fixed.

Use [the testing guide](testing-guide.md) for the complete Bruno sequence and final delivery checks.

## 9. Design decisions

| Choice | Reason | Limit |
|---|---|---|
| Separate request/response DTOs | Protect the API contract and private data | Mapping code to maintain |
| Database-side normal search | Correct visible counts and paging | Query tuning at scale |
| Service ownership checks | One place for resource rules | New write paths must use them |
| Additive Liquibase changes | Preserve old data | Future constraints may require backfills |
| Port and adapter | Keep external HTTP details out of business workflows | External availability and usage limits remain |
| Geocoding fallback | Save a listing without GPS when lookup fails | Missing coordinates exclude it from distance search |
| In-memory Haversine | Simple and explainable distance search | Loads all visible matching candidates |
| Micrometer counter | Observe creation activity | Resets on restart, not transaction-commit accounting |

This is a local academic API. A public deployment would need TLS for Basic authentication, a review of CSRF, management endpoints and error details, and an appropriate geocoding policy. There are no production or performance claims.
