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
