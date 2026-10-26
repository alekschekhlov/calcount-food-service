# calcount-food-service

Owner of PostgreSQL for the calorie bot: reference foods, search, diary entries, statistics,
token usage, and the clients for Open Food Facts and USDA. Spec: `../spec.md` (food-service and
related sections). Schema: `src/main/resources/db/migration/V1__init.sql`, copied from `../schema.sql`.

## Run and test

- `./gradlew build` needs Java 25 and Docker (Testcontainers starts Postgres 17).
- Local run: start Postgres, then `SPRING_PROFILES_ACTIVE=local ./gradlew bootRun`. The `local`
  profile applies the Flyway migrations at start.
- Defaults: `jdbc:postgresql://localhost:5432/calories`, user and password `calories`. Override with
  `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`.

## API

The REST API is described in OpenAPI 3.1: [docs/openapi.yaml](docs/openapi.yaml). A running instance
serves the same description at `/v3/api-docs` (JSON) and `/v3/api-docs.yaml`; import either into
Postman, Insomnia or a client generator. The description is generated from the controllers
(`@Operation`, `@Schema`), and `OpenApiDocumentTest` fails when the committed file is out of date.
After changing an endpoint or a DTO:

```
./gradlew test --tests '*OpenApiDocumentTest' -Dopenapi.update=true
```

Rules that hold for every endpoint: users are identified by the internal `userId`; POST and PATCH need
an `Idempotency-Key` header (kept 7 days); errors are Problem Details (`application/problem+json`,
`type` = `urn:calcount:problem:<code>`).

## Configuration

| Variable | Source | Meaning |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | Secret | PostgreSQL |
| `USDA_API_KEY` | Secret | USDA FoodData Central key. Blank disables the `usda` and `usda-branded` sources |
| `OFF_USER_AGENT` | ConfigMap | Required by Open Food Facts, e.g. `CalorieBot/1.0 (you@example.com)` |
| `OFF_BASE_URL`, `USDA_BASE_URL` | ConfigMap | Default to the public APIs; tests point them at WireMock |

Source chains per country live in `food-sources` (see `application.yml`); a new country is a config
change. **Quote `"off"`** in YAML: unquoted, YAML 1.1 reads it as the boolean `false`. (`SourceChain`
maps a stray `false` back to `off`, but write it quoted.) `aesan-import` is named in the Spanish
reference chain but not implemented yet: it is skipped with a warning.

An outside source that is down is not "not found": `GET /foods/barcode/{code}` answers 503 when
nothing was found and a source could not answer, so the worker retries instead of asking the user
for a label photo. Circuit breaker and rate limits are per source (`food.clients.*`).

## Migrations

Flyway is off in the service. In Kubernetes the same image runs once as a Job (Argo CD PreSync) with
`SPRING_PROFILES_ACTIVE=migrate`: it applies the migrations and exits without starting a web server.
Schema changes go only through new `V*__*.sql` files; never edit an applied one.

## Notes

- Enum-like columns are lowercase text. Map them with an `AttributeConverter`
  (`LowerCaseEnumConverter`), never `@Enumerated(EnumType.STRING)`.
- Spring's naming strategy gives no underscore before a trailing capital (`servingG` becomes
  `servingg`): name such columns explicitly.
- Probes: `/actuator/health/liveness` (no dependencies), `/actuator/health/readiness` (includes
  the database), `/actuator/prometheus`.
