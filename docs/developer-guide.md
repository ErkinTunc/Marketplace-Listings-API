# Developer guide

[Project overview](../README.md) | [Testing guide](testing-guide.md) | [Team contributions](team-contributions.md)

**Quick links:** [Setup](#2-run-locally) | [API examples](#3-try-the-api) | [Database and versions](#6-database-and-api-versions) | [Messaging](#10-messaging) | [Design decisions](#9-design-decisions)

This guide explains how the listings API (TP1) and the messaging extension (TP2) fit together. The examples describe expected behavior and can be run locally; they are not new test results.

## 1. Architecture

```mermaid
flowchart TD
    C[HTTP client] --> F[Spring Security]
    F --> W[Controllers and DTOs]
    W --> L[Listing and user services]
    W --> S[Message service]
    L --> R[JPA repositories]
    S --> R
    R --> D[(PostgreSQL)]
    L --> G[Geocoding port and adapter]
    L --> M[Micrometer]
    S --> Q[RabbitMQ]
    D --> O[Message outbox]
    O --> Q
    Q --> U[Message listener]
    U --> R
    Q --> X[DLQ]
```

| Layer | Responsibility | Main source |
| --- | --- | --- |
| Configuration | Authentication and API versioning | [SecurityConfig](../src/main/java/com/app/listings/config/SecurityConfig.java), [ApiVersioningConfig](../src/main/java/com/app/listings/config/ApiVersioningConfig.java) |
| Web | HTTP contract, validation and errors | [Controllers](../src/main/java/com/app/listings/web/controller), [GlobalExceptionHandler](../src/main/java/com/app/listings/web/advice/GlobalExceptionHandler.java) |
| Application | Listing business logic and transactions | [ListingServiceImpl](../src/main/java/com/app/listings/application/service/ListingServiceImpl.java) |
| Persistence | Entity mapping and queries | [Repositories](../src/main/java/com/app/listings/domain/repository) |
| Infrastructure | External geocoding | [GeocodingPort](../src/main/java/com/app/listings/application/port/GeocodingPort.java), [NominatimGeocodingAdapter](../src/main/java/com/app/listings/infrastructure/geo/NominatimGeocodingAdapter.java) |
| Messaging | Conversation REST API, producer, consumer and outbox | [Messaging package](../src/main/java/com/app/listings/messaging) |

Controllers handle HTTP. Services enforce business rules. Repositories handle persistence. DTOs separate the external contract from JPA entities. The system is one application with a broker, not a collection of independently deployed microservices.

## 2. Run locally

Use Docker with Compose. Host builds require JDK 27 and Maven 3.9+. Run commands from the repository root in Bash or WSL2.

```bash
docker compose up -d --wait rabbitmq
docker compose up -d --build --wait
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

For IDE development instead of the API container:

```bash
docker compose stop listings-api
docker compose up -d --wait listings-postgres rabbitmq
mvn spring-boot:run
```

| Service | Address |
| --- | --- |
| Swagger | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:8080/actuator/health |
| Metrics | http://localhost:8080/actuator/metrics |
| Migrations | http://localhost:8080/actuator/liquibase |
| Adminer | http://localhost:8082 |
| RabbitMQ management | http://localhost:15673 |
| PostgreSQL | Host `localhost:5435`, Docker `listings-postgres:5432` |
| AMQP | Host `localhost:5673`, Docker `rabbitmq:5672` |

Adminer: select PostgreSQL, server `listings-postgres`, database/user/password `listings`. RabbitMQ management uses the demo account `listings` / `listings`. These credentials are for the local lab only. All containers share the `middleware` network. Database and RabbitMQ data use named volumes.

From inside a container, localhost refers to that container, not the host. This is why the API uses `rabbitmq:5672` in Compose. Host Maven uses the published port 5673. See [application.yml](../src/main/resources/application.yml) and [docker-compose.yml](../docker-compose.yml). The application reads `RABBITMQ_USERNAME` and `RABBITMQ_PASSWORD`; when changing demo credentials, pass the same values to both the broker and API containers. The current Compose API service sets host and port and uses the application defaults for credentials unless they are supplied separately.

## 3. Try the API

### Accounts, creation and search

```bash
BASE=http://localhost:8080
DEMO_EMAIL="demo-$(date +%s)@example.org"
DEMO_PASSWORD='demo-local-123'
AUTH="$DEMO_EMAIL:$DEMO_PASSWORD"

curl -i -X POST "$BASE/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$DEMO_EMAIL\",\"username\":\"Demo\",\"password\":\"$DEMO_PASSWORD\"}"
curl -fsS -u "$AUTH" "$BASE/auth/me"
curl -i -u "$AUTH" -X POST "$BASE/listings?version=1" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS"}'
curl -fsS "$BASE/listings?category=SPORTS&maxPrice=400&page=0&size=5&sort=price,asc"
```

Registration and listing creation return 201. Creation includes a Location header. Account and search reads return 200. Set `ID` to the actual listing ID from the response.

### Read, update and delete

```bash
ID=123 # replace with the returned ID
curl -fsS "$BASE/listings/$ID"
curl -i -u "$AUTH" -X PUT "$BASE/listings/$ID" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":320,"category":"SPORTS","active":true}'
curl -i -u "$AUTH" -X POST "$BASE/listings" \
  -H 'Content-Type: application/json' \
  -d '{"title":"","price":0,"category":"SPORTS"}'
curl -i -u "$AUTH" -X DELETE "$BASE/listings/$ID"
```

Expected: 200, 200, 422 and 204 respectively. Deleting a listing also deletes its messages because the message migration defines a cascading foreign key. Use a disposable listing for this example.

### XML content negotiation

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings" \
  -H 'Content-Type: application/xml' -H 'Accept: application/xml' \
  -d '<listing><title>Kayak</title><price>500</price><category>SPORTS</category></listing>'
curl -fsS -H 'Accept: application/xml' "$BASE/listings?category=SPORTS"
```

`Content-Type` describes the request. `Accept` selects the response format. Unsupported formats return 415 or 406. The messaging endpoints use JSON.

![Listing creation in Swagger](images/listing-creation.png)

![Filtered XML response](images/content-negotiation-xml.png)

The screenshots are actual TP1 examples, not evidence that every test passed. Do not publish Authorization headers or private data in screenshots.

## 4. Creating a listing

The owner comes from authentication, not the request body. The service sets the date and active state, optionally enriches V2 coordinates, saves the listing and increments the creation counter. The controller returns 201 with a Location header and response DTO.

A listing needs a nonblank title (up to 120 characters), positive price and category. The optional description is limited to 2000 characters. Prices use `BigDecimal` and `NUMERIC(10,2)`. Creation timestamps use microsecond precision.

## 5. Search and access rules

Normal search combines category, maximum price and visibility in the database before applying pagination. This keeps inaccessible records out of the result count. V1 defaults to page size 20 and ID sorting. V2 defaults to size 20 without an explicit normal-search sort. `@ParameterObject` exposes pageable fields in Swagger.

Spring Security uses HTTP Basic, BCrypt and stateless sessions. The service checks ownership separately from the endpoint role restriction.

| Caller | Active read | Hidden read | Update/delete |
| --- | --- | --- | --- |
| Anonymous | 200 | 404 | 401 |
| Other seller | 200 | 404 | 403 if active, 404 if hidden |
| Owner | 200 | 200 | 200 / 204 |

A non-owner receives 404 for a hidden listing. Validation errors return 422, duplicate emails 409, malformed input or unsupported versions 400.

### V2 distance search

```bash
curl -fsS "$BASE/listings?version=2&lat=48.86&lng=2.35&radius=5"
```

All three distance parameters are required together. Latitude is between -90 and 90, longitude between -180 and 180, and radius is a positive integer in kilometers. Invalid or incomplete parameters return 400, as do distance parameters in V1.

The service retrieves visible candidates with normal filters, excludes listings without coordinates, calculates Haversine distance using a 6371 km Earth radius, filters by radius, sorts and paginates. This loads candidates into memory and is suitable for the lab. PostGIS or database-side calculation would be worth considering at larger scale; no benchmark was run.

## 6. Database and API versions

```mermaid
flowchart LR
    A[v1.0] --> B[v1.0.1 Accounts]
    B --> C[v1.0.2 Listings]
    C --> D[v1.1 V2 fields]
    D --> E[v1.2 Messages]
    E --> F[v1.2-2 Delivery timestamp]
```

Liquibase manages schema evolution and Hibernate uses `ddl-auto: none`. Never edit a deployed changeset to add a column. Add a new changeset instead.

V2 adds seven nullable fields: `negotiable`, `street_address`, `city`, `postal_code`, `country`, `latitude`, `longitude`. Both API versions share the same table. V1 is the default and has a configured deprecation date of 1 January 2026 and sunset date of 1 January 2027.

| Fields | V1 | V2 public | V2 owner |
| --- | --- | --- | --- |
| ID, title, description, price, category, creationDate | Yes | Yes | Yes |
| negotiable | No | If non-null | If non-null |
| active, address, GPS | No | No | If non-null |

V1 writes leave V2 fields untouched. V2 updates preserve omitted or null V2-specific values. Jackson omits nulls from responses by default.

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS","negotiable":true,"city":"Clermont-Ferrand"}'
# Replace ID with the new listing ID
curl -fsS -u "$AUTH" "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=2"
curl -fsS "$BASE/listings/$ID?version=1"
curl -i -u "$AUTH" -X PUT "$BASE/listings/$ID?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":320,"category":"SPORTS"}'
```

The V2 owner should still see the city after updating. Anonymous V2 and V1 must not expose it. OpenAPI groups: `/v3/api-docs/listings-v1` and `/v3/api-docs/listings-v2`.

## 7. Metrics and geocoding

### Creation counter

`listings.creations` is registered in the service constructor. Both versions use `saveCreatedListing()`, which increments the counter after the repository save returns.

```bash
curl -fsS "$BASE/actuator/metrics/listings.creations"
```

A valid creation increments the counter; a rejected request does not. This is an in-memory metric that resets on restart. A rollback after increment could make the count inaccurate.

### Geocoding and failure handling

A nonblank street in the V2 request triggers the `GeocodingPort`. The adapter uses `RestClient`, an identifying User-Agent and configurable connection/read timeouts (3000 ms each by default). It parses the first result and rejects invalid coordinates. On failure, the service logs a warning, clears both coordinates and still saves the listing.

If the current request has no street, no lookup happens. Client-supplied coordinates are used and omitted PUT coordinates are preserved. A successful lookup takes precedence over client coordinates.

```bash
curl -i -u "$AUTH" -X POST "$BASE/listings?version=2" \
  -H 'Content-Type: application/json' \
  -d '{"title":"City bike","price":350,"category":"SPORTS","streetAddress":"10 Rue de Rivoli","city":"Paris","country":"France"}'
```

Expect 201 with coordinates on success or 201 without coordinates on failure. V2 PUT follows the same enrichment rule. Timeouts bound connection and read waits separately, not total request latency. Use public demo addresses and follow the [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/). There is no global rate limiter in the lab.

## 8. Testing and debugging

```bash
mvn clean verify
mvn -Dtest=NominatimGeocodingAdapterTest test
mvn -Dtest=MessageServiceTest,MessageOutboxTest test
```

The Spring context and repository integration tests require PostgreSQL. Mockito tests exercise business decisions and publication order without a real broker. A local HTTP server exercises geocoder parsing. For a Docker-only Maven build:

```bash
docker compose up -d --wait listings-postgres rabbitmq
docker run --rm --network middleware \
  -e DB_HOST=listings-postgres -e DB_PORT=5432 \
  -e RABBITMQ_HOST=rabbitmq -e RABBITMQ_PORT=5672 \
  -v "$PWD":/app -v listings-m2:/root/.m2 -w /app \
  maven:3-eclipse-temurin-27 mvn -B clean verify
```

After Java or resource changes, rebuild the API image and check health:

```bash
docker compose up -d --build --wait listings-api
curl -fsS http://localhost:8080/actuator/health
docker compose logs --tail=100 listings-api
```

If the first request gets a connection reset after startup, check whether Spring is ready. If a Bruno URL still contains `{{listingId}}`, run the request that sets the variable. Inspect the first failure before changing implementation code. See [the testing guide](testing-guide.md) for the sequence.

## 9. Design decisions

| Choice | Reason | Limit |
| --- | --- | --- |
| Separate DTOs | Protect the contract and private data | Mapping to maintain |
| Database-side search | Correct visible counts and paging | Query tuning at scale |
| Service ownership checks | Centralize resource rules | New paths must enforce them |
| Additive migrations | Preserve existing records | New constraints may need backfills |
| Geocoding port and adapter | Separate external HTTP from business logic | External availability and policy |
| In-memory Haversine | Easy to understand and test | Loads all matching candidates |
| Creation counter | Observe creation activity | Not a durable audit counter |
| Outbox in message table | Keep pending data in one place | Crash and publication ambiguity remain |

The [README decision log](../README.md#messaging-decision-log) explains the six messaging design choices.

## 10. Messaging

### HTTP contract and conversation rules

The endpoints are `POST /listings/{id}/messages` and `GET /listings/{id}/messages`. Both require authentication. `MessageController` resolves the authenticated account and delegates to `MessageServiceImpl`. `MessageRecipientResolver` reuses listing visibility, resolves an opening message to the owner and resolves a reply to the referenced sender. A reply must refer to the same listing and the caller must be a participant. Self-messages are rejected.

The listing owner reads the full listing thread; another caller reads only messages they sent or received. A visible listing with no messages for that caller yields an empty list. Messages are sorted by `sentAt`, then database ID. The REST thread DTO includes message identity, participant IDs, body, status and sent time; `delivered_at` is tracked in the database, not exposed by the current thread DTO.

With the Bruno messaging Setup completed, use its listing ID and the demo accounts below:

```bash
BASE=http://localhost:8080
ID=123 # replace with the ID from Alice creates a listing
curl -i -u bob@test.org:secret123 -X POST "$BASE/listings/$ID/messages" \
  -H 'Content-Type: application/json' -d '{"body":"Is the bike available?"}'
curl -fsS -u bob@test.org:secret123 "$BASE/listings/$ID/messages"
```

Expected POST when the broker is up:

```json
{"messageId":"550e8400-e29b-41d4-a716-446655440000","status":"SENT"}
```

The UUID is illustrative. Use the actual returned UUID for Alice's reply:

```bash
ASK_ID=550e8400-e29b-41d4-a716-446655440000 # replace with actual UUID
curl -i -u alice@test.org:secret123 -X POST "$BASE/listings/$ID/messages" \
  -H 'Content-Type: application/json' \
  -d "{\"body\":\"Yes, it is.\",\"inReplyTo\":\"$ASK_ID\"}"
curl -fsS -u bob@test.org:secret123 "$BASE/listings/$ID/messages"
curl -fsS -u carol@test.org:secret123 "$BASE/listings/$ID/messages"
```

Bob should see his question and reply after delivery. Carol should see `[]` for that new conversation. Unauthenticated requests return 401, unknown or invisible listings 404, and invalid bodies or reply references 422. Broker failure on message submission returns 202 PENDING after Step 8a, not the earlier Step 6 503.

### Topology

| Component | Name / behavior |
| --- | --- |
| Direct exchange | `listings.direct` |
| Main queue | `listings.messages`, durable quorum queue, delivery limit 3 |
| Main routing key | `listings.messages` |
| Dead-letter exchange | `listings.messages.dlx` |
| Dead-letter queue and key | `listings.messages.dlq` |

[RabbitConfig](../src/main/java/com/app/listings/messaging/config/RabbitConfig.java) declares topology and sets the default exchange on `RabbitTemplate`. `RabbitAdmin` declares resources against the broker. The queue is durable; the broker volume retains state across restarts. A queue is not the permanent conversation store.

### Persistence and wire format

The Liquibase `v1.2-messages.yaml` creates `message` and a second changeset adds `delivered_at`. `id` is the internal primary key; `message_id` is the unique business UUID. Listing and user IDs reference their respective tables. `status` is `VARCHAR(16)` mapped to a Java enum. Listing deletion cascades to its messages; the reply UUID is not a foreign key. The schema deliberately does not enforce every conversation rule: the service validates replies.

`MqMessage` contains `messageId`, `listingId`, `fromUserId`, `toUserId`, `inReplyToMessageId`, `body` and `sentAt`. The reply UUID is explicitly null for an opening message. Producer and poller use `MqMessage.fromEntity()` for the same JSON representation. This small factory couples the record to the entity at compile time but avoids duplicate mapping code.

### Producer and consumer

```mermaid
sequenceDiagram
    participant C as Buyer
    participant P as Producer
    participant D as PostgreSQL
    participant R as RabbitMQ
    participant L as Listener
    C->>P: POST message
    P->>D: Save PENDING
    P->>R: Publish envelope
    alt Publication returns normally
        P->>D: Mark SENT if still PENDING
        P-->>C: 202 SENT
        R->>L: Deliver envelope
        L->>D: Save DELIVERED and timestamp
    else AMQP failure
        P-->>C: 202 PENDING
    end
```

`saveAndFlush` runs in the repository transaction before the network call. The service does not wrap both operations in one transaction. If the broker fails, the row is kept. The successful fast path returns SENT even if the listener has already marked the row DELIVERED. The conditional JPQL update avoids regressing that state.

`MessageListener` validates JSON and required fields, rejects malformed envelopes without requeue and uses the UUID to find the stored record. An already DELIVERED row is not saved again. The unique constraint prevents two rows with the same UUID. This is not a general exactly-once guarantee or protection against repeated HTTP POSTs that generate different UUIDs.

### Poller and recovery

`MessageOutbox.publishPendingMessages()` runs with fixed delay from `listings.messaging.outbox.interval-ms`, default 5000 ms, configurable through `LISTINGS_MESSAGING_OUTBOX_INTERVAL_MS`.

1. Load PENDING rows sorted by `sentAt` and ID.
2. Call `markSentIfPending(messageId)`. If the update affects zero rows, skip.
3. Serialize and publish the envelope to the same routing key.
4. On AMQP or JSON serialization failure, call `revertToPendingIfSent(messageId)` and log the UUID and exception class.
5. The listener marks received messages DELIVERED.

```sql
UPDATE message SET status = 'SENT'
WHERE message_id = :messageId AND status = 'PENDING';
```

This is the SQL equivalent of the conditional JPQL claim. A successful claim commits before publication. Revert also has a status guard, so it cannot change an already DELIVERED row back to PENDING.

### Limits worth knowing

The poller claims a batch one row at a time; it does not hold a database transaction during RabbitMQ calls. The delay starts after the cycle ends, so recovery time is not a strict five-second deadline. There is no publisher-confirm based end-to-end guarantee. A broker failure can occur after acceptance but before the producer observes success, which can cause a retry. A crash after claim but before publication can leave SENT rows stranded. The producer's fast path can also race with a poller that sees the newly committed PENDING row. The optional simultaneous two-poller publication check was not completed.

For production, consider publisher confirms, a recoverable claim lease, bounded retries, batching and stronger idempotent consumer transaction handling. These are potential improvements, not features of this repository. A public deployment would also require TLS, secret management and a review of public management endpoints and privacy-sensitive logs.
