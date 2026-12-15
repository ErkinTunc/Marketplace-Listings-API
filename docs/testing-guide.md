# Testing and verification guide

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Exercise](../exercise.md)

Use this guide to reproduce the course checks. The numbered sections match the references in `exercise.md`. Expected results below are acceptance criteria, not a claim that the final suite has already passed.

## Before testing

Run from the repository root in Bash (Linux or WSL2):

```bash
docker compose up -d --build
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

Wait for `UP`. Open the `bruno/` collection in Bruno, choose the `local` environment, and run `Setup - accounts` once per fresh database. Use local demo data only. Adminer is at [localhost:8082](http://localhost:8082); choose PostgreSQL and server `listings-postgres`. The local database, user and password are `listings`.

```mermaid
flowchart LR
    A[Build and start API] --> B[Setup accounts]
    B --> C[Core folders]
    C --> D[Completed bonus folders]
    D --> E[Logs, schema and final build]
```

## 1. Bruno in a terminal (optional)

The desktop app or IDE extension is enough. If you have Node.js, the CLI can run a single folder:

```bash
cd bruno
npx @usebruno/cli run "Step 2a - Create" --env local
cd ..
```

The recursive command `npx @usebruno/cli run -r --env local` runs the whole collection from `bruno/`. Use it only when all included features and special setups are ready. The slow-geocoder folder needs a different endpoint and must be run separately from the real-geocoder folder. Until then, run selected folders.

## 2. Step 5: migrate an existing database

The new migration must preserve records that existed before it. Use a database with pre-migration records to prove this. Do not delete the volume.

```bash
docker compose up -d --build listings-api
```

Run Step 2a through Step 3 again in Bruno. In Adminer, inspect `listing` and confirm that the original records remain and that the seven added columns exist, with null values for untouched pre-migration records. The migration history is also available at `/actuator/liquibase`.

## 3. Step 7: geocoding timeout (bonus)

Run after the V2 geocoding integration is complete. A local server that accepts a connection but never answers exercises the read timeout rather than an immediate connection failure.

```bash
docker run -d --rm --name slow-geo --network middleware alpine:3.16.3 \
  sh -c 'nc -lk -p 80 -e sleep 3600'
```

Temporarily add this line to the `listings-api.environment` block in `docker-compose.yml`:

```yaml
LISTINGS_GEO_ENDPOINT: "http://slow-geo"
```

Apply the changed configuration:

```bash
docker compose up -d listings-api
```

Run `Step 7 - Geolocation timeout (bonus, needs slow-geo)` in Bruno. The update should return HTTP 200 in roughly three seconds (the test checks 2500 to 4000 ms), without coordinates. Check the warning:

```bash
docker compose logs --since 2m listings-api | grep WARN | tail -1
```

Expect the address and the read-timeout reason. Then remove the temporary environment line, restore the normal API configuration and stop the test server:

```bash
docker compose up -d listings-api
docker rm -f slow-geo
```

Run `Step 7 - Geolocation (bonus)` separately with the normal geocoder. Follow the [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/) and use non-sensitive demo addresses. Do not commit the temporary endpoint.

## 4. Step 8: counter after a restart

```bash
docker compose restart listings-api
curl -fsS http://localhost:8080/actuator/health
```

In Bruno, send only `Step 8 - Metrics` > `Counter exists` before creating any listing. Expect HTTP 200 and a COUNT value of `0.0`. Run the full Metrics folder afterwards. Verify one increment per valid creation, no increment for a rejected request, and the same behavior for V2.

## 5. Step 10: final delivery

First run the build and regression checks against existing data:

```bash
mvn clean verify
grep -rnE 'TODO|Not implemented|UnsupportedOperationException' src/main/java
docker compose logs listings-api | grep -E ' ERROR '
```

Expect `BUILD SUCCESS` and no matching stubs or ERROR lines from the current boot. Maven needs JDK 27, Maven 3.9+ and PostgreSQL. The [developer guide](developer-guide.md#8-testing-and-debugging) includes the Docker-only build command.

Next repeat the full test suite from a fresh database. **The following command deletes the project's Compose volumes, including database data.** Only run it on a disposable environment or after backing up data and agreeing to the reset. Do not run it on shared or valuable data.

```bash
docker compose down -v
docker compose up -d --build
curl -fsS http://localhost:8080/actuator/health
```

Run `Setup - accounts`, then the applicable folders in this order:

| Step | Bruno folder | Required |
|---|---|---|
| 1 | Step 1 - Accounts | Core |
| 2a | Step 2a - Create | Core |
| 2b | Step 2b - Read | Core |
| 2c | Step 2c - Update | Core |
| 2d | Step 2d - Delete | Core |
| 2e | Step 2e - Search | Core |
| 3 | Step 3 - Access rules | Core |
| 4 | Step 4 - JSON and XML (bonus) | If implemented |
| 5 | Step 5 - V2 columns | Core |
| 6a | Step 6a - Versioning | Core |
| 6b | Step 6b - V2 contract | Core |
| 7 | Step 7 - Geolocation (bonus) | If implemented |
| 7 | Step 7 - Geolocation timeout (bonus, needs slow-geo) | Separate setup |
| 8 | Step 8 - Metrics | Core |
| 9 | Step 9 - Distance search (bonus) | If implemented |

In Adminer, verify `app_user`, `listing`, `databasechangelog` and `databasechangeloglock`. Check both OpenAPI groups, the updated README, and the Maven build on the fresh setup. Record actual test results before claiming delivery.

## 6. Stop the local stack

```bash
docker compose down  # stops containers, keeps database data
```

Use `down -v` only for an intentional, approved volume reset as described in section 5.

## 7. Common issues

| Symptom | First check |
|---|---|
| Every authenticated request returns 401 | Demo accounts and credentials |
| Bruno cannot resolve `baseUrl` | Select the `local` environment |
| Anonymous GET returns 401 | Public-read rules and the running image |
| Owner receives 403 | Compare the listing owner's ID with the authenticated user's ID |
| Non-owner receives 403 instead of 404 for a hidden listing | Check visibility before ownership |
| 500 instead of a client error | Server logs and the exception handler; do not expose internal details |
| Liquibase checksum mismatch | Restore the applied changeset and add a new migration |
| V2 returns only V1 fields | Version mapping and response DTO |
| Unsupported version lacks `availableVersions` | Version exception handler |
| Metric is missing | Register the counter in the constructor |
| XML request returns 415 | Jackson 3 XML dependency and Content-Type |
| Java changes are not visible | Rebuild the API image |
| Swagger sends a JSON-encoded sort value | Check the actual URL and use `sort=price,asc`; review the Pageable OpenAPI mapping |

The last issue was observed during the local Swagger demo. The direct search URL returned XML with the expected listing and page metadata. The OpenAPI mapping and invalid-sort error handling still need review.
