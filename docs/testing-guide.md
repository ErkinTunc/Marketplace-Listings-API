# Testing and verification guide

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Java and Spring basics](java-spring-basics.md)

**Quick links:** [Results](#current-verification-status) | [TP1 delivery](#5-step-10-final-delivery) | [TP2 tests](#8-tp2-messaging-verification) | [Outbox recovery](#87-outbox-steps-8a-8b) | [Final delivery](#9-tp2-final-delivery)

The repository contains two Bruno collections. TP1 tests the listings API and TP2 tests messaging. Some exercise folders describe intermediate states of the application, not the finished implementation. Run only the folder relevant to the state you are testing.

## Current verification status

The feature code through the outbox poller is merged in [PR #14](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/14). The following results were reported during local development, not independently rerun for this documentation update.

| Check | Status |
| --- | --- |
| TP1 CRUD, ownership, V2, metrics, real geocoder and distance search | Reported passing during TP1 development |
| TP1 dedicated slow-geocoder evidence | Not recorded here |
| Step 6 outage, recovery and durable backlog | Reported passing before the outbox contract change |
| Step 7 repeated envelope checks | Reported passing |
| Step 8a PENDING and Step 8b recovery | Reported passing |
| Maven service and repository tests | Reported passing during feature development; final clean-checkout run pending |
| Step 8b optional multi-instance publication | Two instances started; simultaneous publication check not completed |
| Messaging-specific boot smoke test | Pending at the time of this documentation draft |
| Final fresh-checkout regression | Pending |

Record the actual final results after running the checks. Do not mark the delivery complete on the basis of merged code alone.

## Before testing

```bash
docker compose up -d --wait rabbitmq
docker compose up -d --build --wait
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

Wait for `UP`. Open `bruno/` for TP1 or `bruno-messaging/` for TP2 and select the `local` environment. Run the respective Setup folder first. Adminer is at http://localhost:8082, with PostgreSQL server `listings-postgres` and demo database/user/password `listings`. RabbitMQ management is at http://localhost:15673, with demo credentials `listings` / `listings`.

## 1. Bruno in a terminal (optional)

The desktop app or IDE extension is sufficient. With Node.js installed, a single folder can also be run through the CLI:

```bash
cd bruno
npx @usebruno/cli run "Step 2a - Create" --env local
cd ..
```

For stateful messaging tests, manual requests in one session are easier to troubleshoot than independent CLI runs. Runtime variables must survive between requests. Do not run both collections at once.

## 2. Step 5: migrate an existing database

Use a database containing pre-migration records to prove additive changes preserve them. Do not delete the volume.

```bash
docker compose up -d --build --wait listings-api
```

Run TP1 Steps 2a-3 again. In Adminer verify the old records and seven nullable V2 columns in `listing`. Check `/actuator/liquibase`. The message table and `delivered_at` are additional changesets. A fresh database alone does not prove that existing data was migrated correctly.

## 3. Step 7: geocoding timeout (bonus)

```bash
mvn -Dtest=NominatimGeocodingAdapterTest test
```

The adapter uses a local HTTP server in its automated tests. Run `Step 7 - Geolocation (bonus)` separately for the public geocoder. For the dedicated timeout check, the course uses a local server that accepts a connection but never answers:

```bash
docker run -d --rm --name slow-geo --network middleware alpine:3.16.3 \
  sh -c 'nc -lk -p 80 -e sleep 3600'
```

Temporarily add the following variable under the `listings-api` environment in Compose:

```yaml
LISTINGS_GEO_ENDPOINT: "http://slow-geo"
```

```bash
docker compose up -d --wait listings-api
```

Run `Step 7 - Geolocation timeout (bonus, needs slow-geo)`. Expect 200, absent coordinates and a warning; the original Bruno timing check is 2500-4000 ms. Inspect the log locally without publishing address data:

```bash
docker compose logs --since 2m listings-api | grep 'Geocoding failed'
```

Remove the temporary environment variable, restore the normal API configuration and clean up:

```bash
docker compose up -d --wait listings-api
docker rm -f slow-geo
git diff -- docker-compose.yml
```

Do not commit the temporary endpoint. Follow the [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/) for real-geocoder checks.

## 4. Step 8: counter after a restart

```bash
docker compose restart listings-api
```

Wait for health UP. Before creating new listings, send `Step 8 - Metrics` > `Counter exists`. Expect COUNT 0.0. Then run the full folder. A successful creation increments the counter; rejected requests do not. V2 uses the same counter.

## 5. Step 10: final delivery

```bash
mvn clean verify
grep -rnE 'TODO|Not implemented|UnsupportedOperationException' src/main/java
```

Expect BUILD SUCCESS and no remaining implementation stubs. Inspect logs from the current boot, not old intentional broker-outage drills.

Open `bruno/` with the local environment, run `Setup - accounts`, then the following folders. Run the slow-geocoder folder separately using section 3.

| Step | Folder |
| --- | --- |
| 1 | Step 1 - Accounts |
| 2a | Step 2a - Create |
| 2b | Step 2b - Read |
| 2c | Step 2c - Update |
| 2d | Step 2d - Delete |
| 2e | Step 2e - Search |
| 3 | Step 3 - Access rules |
| 4 | Step 4 - JSON and XML (bonus) |
| 5 | Step 5 - V2 columns |
| 6a | Step 6a - Versioning |
| 6b | Step 6b - V2 contract |
| 7 | Step 7 - Geolocation (bonus) |
| 8 | Step 8 - Metrics |
| 9 | Step 9 - Distance search (bonus) |

Check the OpenAPI groups, V1/V2 visibility, V2 optional-field preservation and normal `page`, `size`, `sort` query parameters in Swagger. Adminer should show `app_user`, `listing` and the Liquibase tables as well as `message`.

A fresh-clone run does not automatically mean a fresh database. Use a disposable database for a clean-schema test, or arrange a backup and explicit reset of the lab volumes. `docker compose down -v` deletes named volumes and their data; do not use it as routine cleanup.

## 6. Stop the local stack

```bash
docker compose down
```

This stops the containers while keeping the data volumes. Add `-v` only when intentionally deleting disposable data.

## 7. Common issues

| Symptom | First check |
| --- | --- |
| Connection reset after start | Wait for Spring Boot startup and inspect logs |
| 401 | Demo credentials and selected environment |
| 400 with literal `{{listingId}}` | Run Setup's listing creation in the same session |
| `JSON.parse(undefined)` in Step 7 | Run Step 4 Bob asks and Bob reads to populate askRow |
| `not a function` in a thread assertion | Inspect the earlier HTTP error instead of treating its body as a list |
| Management request refused | RabbitMQ is stopped or not ready |
| Queue ready count zero | Consumer may already have drained the queue |
| Unexpected 202 PENDING instead of 503 | Final outbox contract replaces the historical Step 6 failure response |
| Aggregate health 503 during broker outage | Expected; liveness should still be 200 |
| Liquibase checksum mismatch | Restore applied changesets and add a new migration |
| GPS missing | Check endpoint, coordinates and warning |
| Java edits not reflected | Rebuild the API image |
| Swagger sends a JSON-encoded sort value | Check `@ParameterObject` and actual URL |

## 8. TP2 messaging verification

Use `bruno-messaging/`, environment `local`, with a healthy broker and API unless a step explicitly requires stopping one. Start with `Setup - accounts and listing`: register Alice, Bob and Carol (201 or 409 for existing demo accounts), then create a listing (201). Use a new listing for an independent conversation test.

### 8.1. Understand runtime variables

| Request | Variable set or used |
| --- | --- |
| Setup / Alice creates a listing | Sets `listingId` |
| Step 4 / Bob asks - 202 | Sets `askId` |
| Step 4 / Bob reads - DELIVERED | Reads `askId`, sets `askRow` |
| Step 4 or 7 / re-publish envelope | Uses `wireEnvelope` or `askRow`, sets `dupId` |
| Step 8a / Bob asks - 202 PENDING | Sets `pendingId` |
| Step 8b / Bob reads - PENDING rows delivered | Uses `pendingId` and `listingId` |

Do not run Setup between dependent requests. An old `wireEnvelope` captured on a different listing takes precedence over `askRow`, so clear that runtime value or start a fresh session before duplicate tests. Do not run the old queue-peeking request just to populate it: the current consumer is active.

### 8.2. Broker and topology (Steps 1-2)

Run `Step 1 - Broker and app`. Expect the management API and app health to succeed, an unauthenticated management request to return 401 and the queues response to be an array. The list is no longer empty because topology has been implemented.

```bash
docker compose exec rabbitmq rabbitmqctl list_queues name messages_ready consumers
```

Check the durable quorum main queue, the dead-letter queue, two direct exchanges and their bindings against `RabbitConfig`. Queue counters can lag behind actual events. Do not require zero consumers in the final stack; that was an intermediate exercise condition.

### 8.3. Conversation (Steps 3-4)

The Step 3a POST, authentication, invalid-body and reply validation checks remain useful. The old `Main queue holds it` and peek assertions assume the consumer has not been installed; do not run them as final regression requirements. Step 3b checks participant access and sorting.

For final delivery, run a new Setup followed by `Step 4 - Consume and reply` in order. Bob asks, Bob reads his DELIVERED question, Alice replies, and Bob reads both turns. The re-publish request uses the same message UUID; `Still one row` checks duplicate handling. If counters have not refreshed, inspect the actual thread and queue before retrying a request that creates data.

### 8.4. Dead-letter handling (Step 5)

With broker and API up, run `Step 5 - Poison to the DLQ`. A malformed envelope should be rejected and reach `listings.messages.dlq`, not create a conversation row. Inspect the queue and warning log without exposing real message bodies. The quorum queue has delivery limit 3. Do not purge queues containing useful messages.

### 8.5. Broker outage and backlog (Step 6)

Step 6 initially required 503 with no new database row on failed publication. That contract was tested before the outbox was added. With the final code, the POST instead returns 202 PENDING. Do not run the old POST-503 and no-new-row assertions as final acceptance tests. Listing reads and liveness still work during outages; aggregate health reports DOWN.

The durable backlog test is different from the outbox test: it stores messages in RabbitMQ while the consumer is stopped. Run `Step 6 - Backlog survives a restart` manually:

1. With API and broker up, run `1 Bob asks - 202`, then `2 Prepare two envelopes`.
2. Stop only the API with `docker compose stop listings-api`.
3. Run `3 Publish backlog 1`, `4 Publish backlog 2`, `5 Main queue holds 2`. Expect at least two ready messages and zero consumers.
4. Stop and start RabbitMQ with `docker compose stop rabbitmq` and `docker compose start rabbitmq`. After it is healthy, run `6 Main queue after the broker restart`. The API must still be stopped.
5. Run `docker compose start listings-api`, wait for health UP and send `7 Backlog delivered`.

### 8.6. Duplicate delivery (Step 7)

With both services up, create a fresh listing, send Step 4 `Bob asks - 202`, then `Bob reads - DELIVERED`. In `Step 7 - Duplicates (bonus)` send `Publish the envelope - 1`, `- 2`, `- 3`, then `One row, DELIVERED`. These requests reuse one UUID. They test repeated delivery, not repeated HTTP submissions with different UUIDs.

Check the `redelivered` log field for broker redelivery experiments separately. Manual re-publication is not necessarily marked as redelivery by RabbitMQ. A crash/ack drill and simultaneous consumer race were not recorded as completed here.

### 8.7. Outbox (Steps 8a-8b)

Start with a healthy stack and a valid `listingId`. With the API still running:

```bash
docker compose stop rabbitmq
```

Send `Step 8a - Outbox PENDING (bonus)` / `Bob asks - 202 PENDING` three times, then `Bob reads - PENDING`. Save the three returned UUIDs. Each POST should return 202 with a distinct ID and PENDING. The database row may briefly show SENT while a poller claims it and attempts to publish before reverting after failure. Verify the messages are stored and not DELIVERED while the broker is down.

```bash
docker compose start rabbitmq
until docker compose ps rabbitmq | grep -q healthy; do sleep 3; done
sleep 15
```

Do not restart the API. Send `Step 8b - Outbox drained (bonus)` / `Bob reads - PENDING rows delivered`. Expect 200, the referenced message DELIVERED and no PENDING rows in that thread. Check all three UUIDs in Adminer, because the Bruno variable `pendingId` only remembers the last POST.

```sql
SELECT message_id, status, sent_at, delivered_at
FROM message
ORDER BY sent_at DESC
LIMIT 3;
```

Match the returned IDs to the test messages. Expect DELIVERED and non-null `delivered_at`. Inspect `Outbox published messageId=` lines:

```bash
docker compose logs --since 5m listings-api | grep 'Outbox published'
```

A timestamp containing `.503` is not an HTTP 503. Check the actual POST response rather than treating an arbitrary grep match as an error.

### 8.8. Optional multi-instance check

The course offers a second API instance drill using the same database, broker and Docker network. This verifies publication logs for a batch of six pending UUIDs. It is not required for the single-instance recovery check. Both instances were started successfully during development, but the six-message simultaneous publication drill was skipped.

To repeat it, start from no pending messages and use the same rebuilt image on a second port. Configure its polling interval to 1000 ms, stop the broker, submit six messages, record their UUIDs and the recovery start time, restart the broker and compare both instances' publication logs with those six IDs. Check that each UUID appears once in successful publication logs and is DELIVERED. Remove the temporary instance after the test. See the [original optional drill](https://github.com/vincentimes42/middleware-messaging-tp/blob/main/docs/verification.md) for the full setup command.

```sql
SELECT message_id, COUNT(*) FROM message
GROUP BY message_id HAVING COUNT(*) > 1;
```

Expect no duplicate rows. The unique constraint makes this check necessary but insufficient to prove that the broker received only one copy. The conditional claim does not eliminate the producer-poller race or the crash window.

## 9. TP2 final delivery

The course expects a clean checkout, a running stack, a decision log and successful Maven and messaging smoke checks. This project integrates the two collections and broker in a single repository rather than the course's two-repository layout. Confirm that this format is accepted for submission.

From an independent checkout of the intended revision, stop any old stack that would occupy the same container names or ports. Do not delete volumes. Start the broker first, rebuild the API, verify health, run Maven and the following checks:

- [ ] `mvn clean verify` passes, including TP1 and messaging boot tests.
- [ ] Setup and Step 1 pass with the final stack.
- [ ] Step 4 passes; Adminer shows both conversation turns DELIVERED.
- [ ] Final outbox recovery checks pass without restarting the API.
- [ ] TP1 regression passes; any missing dedicated checks are recorded accurately.
- [ ] README decision log and contribution links match source code.
- [ ] No real credentials, `.env` files or private message bodies are committed.
- [ ] `git status` is clean and `git log --oneline -10` shows meaningful commits.

Record actual results, revision, commands and any omitted checks. Do not paste raw logs containing message bodies or private information. The oral defense should explain the six README decisions and their limits.
