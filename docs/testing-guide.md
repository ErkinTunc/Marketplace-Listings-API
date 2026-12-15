# Testing and verification guide

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Exercise](../exercise.md)

Use this guide to reproduce the course acceptance checks. Section numbers match the original verification guide.

## Current verification status

Status after PR #7, 15 December 2026:

| Check | Result recorded |
|---|---|
| Docker build, Spring Boot startup and Actuator health | HTTP 200, UP |
| Bruno Steps 3, 6b, 7 (real geocoder), 8 and 9 | Passed in the developer's integration run |
| Source stub/TODO grep on updated main | No matching lines |
| Dedicated slow-geocoder test and WARN evidence | Not recorded |
| Full fresh-database regression and final Maven build | Not recorded |

These are local reported results, not CI results. Earlier screenshots illustrate individual requests. Do not treat them as proof that the full suite passed.

## Before testing

From the repository root:

```bash
docker compose up -d --build --wait
docker compose ps
curl -fsS http://localhost:8080/actuator/health
```

Wait for `UP`. Open `bruno/`, select the `local` environment and run `Setup - accounts` once per fresh database. Use demo accounts and non-sensitive addresses only. Adminer: [localhost:8082](http://localhost:8082), PostgreSQL server `listings-postgres`, local database/user/password `listings`.

## 1. Bruno in a terminal (optional)

The desktop app or IDE extension is sufficient. With Node.js installed, a single folder can also be run through the CLI:

```bash
cd bruno
npx @usebruno/cli run "Step 2a - Create" --env local
cd ..
```

Run selected folders rather than the entire collection recursively. The slow-geocoder folder requires a separate configuration from the normal Nominatim test.

## 2. Step 5: migrate an existing database

Use a database containing pre-migration records to verify that the additive changes preserve them. Do not delete the volume.

```bash
docker compose up -d --build --wait listings-api
```

Run Steps 2a-3 again. In Adminer verify the old records and seven new nullable columns in `listing`. Check `/actuator/liquibase` for the migration history. A clean database alone cannot prove that an existing database was migrated correctly.

## 3. Step 7: geocoding timeout (bonus)

The adapter has local HTTP-server tests for success, an empty result and HTTP errors:

```bash
mvn -Dtest=NominatimGeocodingAdapterTest test
grep -n 'Timeout' src/main/java/com/app/listings/infrastructure/geo/*.java
```

Run the normal Bruno folder `Step 7 - Geolocation (bonus)` separately. For the timeout case, the course uses a local server that accepts a connection but never answers:

```bash
docker run -d --rm --name slow-geo --network middleware alpine:3.16.3 \
  sh -c 'nc -lk -p 80 -e sleep 3600'
```

Temporarily add this environment variable to the `listings-api` service in `docker-compose.yml`:

```yaml
LISTINGS_GEO_ENDPOINT: "http://slow-geo"
```

Apply the configuration and run `Step 7 - Geolocation timeout (bonus, needs slow-geo)`:

```bash
docker compose up -d --wait listings-api
```

Expected: HTTP 200, roughly three seconds (Bruno checks 2500-4000 ms), absent coordinates and a WARN with the address and `Read timed out`.

```bash
docker compose logs --since 2m listings-api | grep 'Geocoding failed'
```

Remove the temporary environment variable, restore the API and stop the test server:

```bash
docker compose up -d --wait listings-api
docker rm -f slow-geo
git diff -- docker-compose.yml
```

Do not commit the temporary endpoint. Follow the [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/) for real-geocoder checks. Do not repeatedly send automated requests to the public endpoint.

Additional useful service checks: a V2 update without optional fields preserves existing values; no street in the request means no external call; failure clears both coordinates even if coordinates were supplied. Use controlled local responses or a mock for these cases.

## 4. Step 8: counter after a restart

```bash
docker compose restart listings-api
```

Check health until `UP`. Before creating any listings, send `Step 8 - Metrics` > `Counter exists` in Bruno. Expect HTTP 200 and COUNT `0.0`. Then run the full folder. A valid creation increases the count once; rejected requests do not. V2 uses the same counter.

## 5. Step 10: final delivery

First check the current database and source:

```bash
mvn clean verify
grep -rnE 'TODO|Not implemented|UnsupportedOperationException' src/main/java
docker compose logs listings-api | grep -E ' ERROR '
```

Expect `BUILD SUCCESS` and no matching stubs or ERROR lines from the current boot. Host Maven needs JDK 27, Maven 3.9+ and PostgreSQL on port 5435. See the [Docker-only build](developer-guide.md#8-testing-and-debugging) if necessary.

**The following reset deletes Compose volumes, including database data.** Only use it with a disposable database or after backing up data and agreeing to the reset. Do not run it on shared or valuable data.

```bash
docker compose down -v
docker compose up -d --build --wait
curl -fsS http://localhost:8080/actuator/health
```

Run `Setup - accounts`, then the following folders in order. The timeout folder is run separately using section 3; restore the normal endpoint before continuing.

| Step | Bruno folder |
|---|---|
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

Final acceptance:

- [ ] All core and implemented bonus folders pass on a fresh database.
- [ ] Slow-geocoder response and WARN meet Step 7 criteria.
- [ ] `mvn clean verify` succeeds.
- [ ] Adminer shows `app_user`, `listing`, `databasechangelog` and `databasechangeloglock`.
- [ ] No remaining TODO/stub matches or ERROR lines since the last boot.
- [ ] Both OpenAPI groups work and Swagger sends normal `page`, `size`, `sort` parameters.
- [ ] README setup, endpoint examples and design decisions match the implementation.

Record the actual results after completing these checks. Do not mark the delivery complete just because all features have been merged.

## 6. Stop the local stack

```bash
docker compose down # stops containers, keeps database data
```

Use `down -v` only for an intentional reset as described in section 5.

## 7. Common issues

| Symptom | First check |
|---|---|
| Connection reset after container start | Wait for Spring Boot health to report UP; inspect logs |
| Authenticated requests return 401 | Demo accounts and credentials |
| Anonymous GET returns 401 | Public-read rules and running image |
| Wrong 403/404 response | Check visibility before ownership |
| 500 instead of a client error | Server exception and exception handler |
| Liquibase checksum mismatch | Restore the applied changeset and add a new migration |
| V2 shows only V1 fields | Version mapping and response DTO |
| GPS missing with a supplied address | Check geocoder response, configured endpoint and WARN log |
| Metric missing | Constructor registration and Actuator |
| XML request returns 415 | Jackson 3 XML module and Content-Type |
| Java changes are not visible | Rebuild the API image |
| Swagger sends a JSON-encoded sort value | Check `@ParameterObject` and the actual URL (`sort=price,asc`) |

The Swagger mapping has been corrected in both list methods. Recheck the UI rather than assuming the earlier issue is resolved in every client.
