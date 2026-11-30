# #1 – Switch from SQLite to Fly Managed Postgres with Liquibase

Status: **all phases done – awaiting PR (merge requires DATABASE_URL in Fly first)**

## Goal
Replace SQLite with Fly Managed Postgres (MPG). Schema changes are managed by Liquibase
Community using XML changelogs: one `chg-NNN` folder per feature, whose change sets include
plain SQL files (same pattern as dibber-api). All tests run against a real Postgres started by
a `TestEnvironment` with Testcontainers.

## Decisions (agreed)
- Provider: Fly Managed Postgres in `arn`. The app reads `DATABASE_URL`, which `fly mpg attach`
  sets as a secret.
- Existing SQLite data is discarded. No data migration.
- All tests use Postgres. `InMemoryNoteStore` is removed.
- The change-set convention is documented in a path-scoped shared rule
  (`.claude/rules/shared/liquibase.md`) plus a project skill (`new-changeset`).

## Proposed design (to confirm)
- **Dependencies** (new, so a design decision): `org.postgresql:postgresql`,
  `com.zaxxer:HikariCP` (small pool, max 3, since Postgres is a network service, unlike
  SQLite), `org.liquibase:liquibase-core`, and for tests `org.testcontainers:postgresql`.
- **Migrations run at startup** through the Liquibase Java API (`Migrations.apply(dataSource)`),
  before the server accepts traffic. No Gradle plugin and no separate migration job.
- **Changelog layout**
  ```
  src/main/resources/db/changelog/
    db-changelog-master.xml          <include file="db/changelog/chg-001/chg-001-notes.xml"/>
    chg-001/chg-001-notes.xml        <changeSet id="001.1" author="…"><sqlFile path="…"/></changeSet>
    chg-001/notes-table.sql          CREATE TABLE notes (id BIGINT GENERATED ALWAYS AS IDENTITY …)
  ```
  Paths are always classpath-relative without a leading `/`. (dibber-api mixes both, and
  Liquibase uses the path as part of a change set's identity.) Change set ids are `NNN.k`.
- **Connection config**: a pure function `DatabaseConfig.fromUrl("postgres://u:p@host:5432/db?sslmode=…")`
  → JDBC URL, user and password, unit-tested table-driven. Local default:
  `postgres://goose:goose@localhost:5432/goose`.
- **`ConnectionSource`** (small interface): `suspend fun <T> transaction(block: (Connection) -> T): T`.
  - `PooledConnectionSource(dataSource)` (production): borrows a connection from Hikari, runs
    the block in a transaction, commits (or rolls back on an exception) and returns the
    connection to the pool.
  - `RollbackConnectionSource` (test source set): one connection with `autoCommit = false`.
    `transaction` runs the block on that connection and never commits. `rollbackAndClose()`
    undoes everything after the test.
- **`PostgresNoteStore(connections: ConnectionSource)`** implements `NoteStore`. JDBC stays
  blocking on `Dispatchers.IO`, uses `prepareStatement` and `RETURNING id`.
- **`TestEnvironment`** (test source set): a Kotlin `object`, so there is exactly one instance
  per test JVM.
  - On first use it starts **one** `postgres:17-alpine` container with `withReuse(true)` and
    runs Liquibase once. On a reused container that run is a no-op.
  - Reuse needs `testcontainers.reuse.enable=true` in `~/.testcontainers.properties` (already
    set on the human's machine). In CI it is unset, so CI gets a normal, throw-away container.
  - Gradle keeps the default of a single test JVM (no `forkEvery`, `maxParallelForks = 1`) and
    JUnit parallel execution stays off, so the container starts at most once per test run.
  - The container is never stopped by the tests: Ryuk does not reap reusable containers.
- **Transactional tests with automatic rollback**: `TestEnvironment.rollbackTransaction()`
  returns a fresh `RollbackConnectionSource`. A test helper `withRollback { connections -> … }`
  rolls back in `finally`, so no test changes the database.
  - Route tests: `module(PostgresNoteStore(connections))` inside the same `withRollback`.
  - Identity sequences are not rolled back. Tests assert relative ids (for example, a new id is
    greater than a removed one), never absolute values.
- **Tests that cannot run in a rolled-back transaction** (Liquibase commits itself, so
  "migrate an empty database" is one) create their own scratch database and drop it in an
  `@AfterTest` method.
- **Polluted container**: if failures look like leftover state or a changed change set
  (checksum error), kill the container (`docker rm -f` the container labelled
  `org.testcontainers.reuse=true` for postgres) and re-run. This is documented in the testing
  rule.
- **Target**: after the first start, the integration tests run at close to unit-test speed.
  The evidence is Gradle's test report timings on a second run.
- **Local dev**: a `db` service (postgres:17-alpine) in `docker-compose.yml`.
  `docker compose up -d db && ./gradlew run`.

## Phases
Each phase leaves `./gradlew build` green and ends with a commit (Tidy First: structural before
behavioural).

### Phase 1 – Conventions (docs)
- `.claude/rules/shared/liquibase.md` (English, `paths: src/main/resources/db/**`): layout,
  numbering, one feature per `chg-NNN`, never edit a deployed change set, SQL in `.sql` files,
  `<sql endDelimiter>` for plpgsql functions, preconditions, rollback policy.
- `.claude/skills/new-changeset/SKILL.md`: creates the next `chg-NNN` folder, XML, SQL and the
  master include.
- Commit: `docs: add liquibase rule and changeset skill`.

### Phase 2 – Expand: Postgres alongside SQLite
- Add dependencies. Write the tests first:
  - `DatabaseConfigTest` (table-driven: URL → JDBC URL/user/password, sslmode passthrough).
  - `TestEnvironment`, `RollbackConnectionSource` and `withRollback`.
  - `MigrationsTest` (an empty scratch database is migrated and a second run is a no-op; the
    scratch database is dropped in `@AfterTest`).
  - `PostgresNoteStoreTest` with rollback (add/all/remove, a new id is greater than a removed
    one, and a second store on the same connection source sees the data).
  - `PooledConnectionSourceTest`: commit on success, rollback on exception. These tests commit
    by nature, so they clean up in `@AfterTest`.
- Implement `DatabaseConfig`, `ConnectionSource`/`PooledConnectionSource`, `Migrations`,
  `PostgresNoteStore` and changelog `chg-001`.
- Extend `.claude/rules/shared/testing.md` with the database test pattern: one shared
  `TestEnvironment`, a reused container, rollback by default, `@AfterTest` cleanup only when
  rollback is impossible, and killing the container when it is polluted.
- The app still runs on SQLite. Nothing changes in production.

### Phase 3 – Migrate: the app uses Postgres
- `defaultNoteStore()` → Hikari + `Migrations.apply` + `PostgresNoteStore` from `DATABASE_URL`.
  The pool is closed on `ApplicationStopped`.
- `ApplicationTest` runs each test inside `withRollback { connections -> … }` with
  `module(PostgresNoteStore(connections))`.
- `docker-compose.yml`: add a `db` service and give `app` a `DATABASE_URL`.
- ⚠️ **Production impact**: from this phase on, a merge requires `DATABASE_URL` in Fly. The
  human does this **before merging** (agents do not touch production):
  `fly mpg create --region arn …` and `fly mpg attach <cluster> -a goose-eirikma`.
  MPG is a paid, always-on cluster: check the price.

### Phase 4 – Contract: remove SQLite
- Delete `SqliteNoteStore`, `InMemoryNoteStore`, `SqliteNoteStoreTest` and the `sqlite-jdbc`
  dependency.
- `fly.toml`: remove `DB_PATH` and `[[mounts]]`. `Dockerfile`: remove `/data`, `VOLUME` and
  `DB_PATH`. (The `goose_data` volume can be deleted by hand later.)
- Replace `.claude/rules/shared/sqlite-jdbc.md` with `postgres-jdbc.md`. Update
  `project/overview.md` (code map, migrations now under `db/changelog`),
  `project/build-and-deploy.md` (MPG, DATABASE_URL, Docker needed for tests) and the README.
- CI: `ubuntu-latest` has Docker, so Testcontainers works without changes to `ci.yml`.

## Acceptance criteria / evidence
- `./gradlew build` green without warnings (output pasted).
- Testcontainers logs show the migrations running against `postgres:17`.
- `docker compose up -d db && ./gradlew run`, then a note created and listed with `curl`
  against `localhost:8080`.
- Production is verified by the human after provisioning MPG and merging (`/health` and one
  note).

## Prerequisites
- Docker must be running locally (it currently is not) for the Phase 2+ tests.

## Log
- 2026-11-26: Plan drafted. Issue #1 created. Branch `1-postgres-liquibase` from `agent-rules`.
- 2026-11-26: Test setup revised after review. Instead of a fresh database per test: one
  shared `TestEnvironment`, a reused container, and transactional tests with automatic
  rollback. `@AfterTest` cleanup only where rollback is impossible.
- 2026-11-26: Phase 1 done: `shared/liquibase.md` and the `new-changeset` skill. Also added a
  pointer to `.claude/skills/` in AGENTS.md so other agents find the skill. Deviations from
  dibber-api: `dbchangelog-latest.xsd` instead of 3.8, paths always without a leading `/`,
  forward-only and no test data in the changelog. `./gradlew build` green.
- 2026-11-26: Phase 2 done. Liquibase 5.0.4 chosen (FSL-1.1-ALv2, agreed). Other versions:
  postgresql 42.7.15, HikariCP 7.1.0, Testcontainers 2.0.5 (`testcontainers-postgresql`).
  Liquibase analytics is turned off in `Migrations`. Deviations:
  - The "a second store on the same connection source sees the data" test was dropped (it
    proved nothing beyond the first test). Instead, `RollbackConnectionSourceTest` proves
    that changes from one test are gone in the next, and that each transaction is a savepoint.
  - `DatabaseConfigTest` is plain `@Test`s: the `tabletest` skill is not installed in this
    environment.
  - Reused containers carry the label `org.testcontainers.hash` (not `…reuse=true`). The
    kill command in the skill was fixed.
  - Evidence: after a reuse, `./gradlew test --rerun` takes 2 s for 21 tests. The DB tests
    take about 10 ms each, and `MigrationsTest` takes 1.25 s (the first touch of the
    environment plus 2 migrations of a scratch database). Kill and re-run creates a new
    container and the next run reuses it.
- 2026-11-26: Phase 3 done. `module()` now defaults to `postgresNoteStore(databaseUrlFromEnvironment())`
  (`Database.kt`): Hikari (max 3), Liquibase at startup, and the pool closed on
  `ApplicationStopped`. Deviations and additions:
  - The README's run and database sections were updated already in this phase, because
    `./gradlew run` now needs `docker compose up -d db`. The project rules still follow in
    phase 4.
  - A new read-only wiring test: the app starts from a `postgres://` URL against the shared
    test database and serves `/`.
  - Compose: a `db` service (postgres:17-alpine, `127.0.0.1:5432`, volume `goose-pgdata`,
    healthcheck), and `app` gets `DATABASE_URL` plus `depends_on: service_healthy`.
    `POSTGRES_PASSWORD` was added to `.env.example`.
  - Evidence: `./gradlew build` green (22 tests). After the route tests, `notes` in the test
    container is empty, so rollback works through `testApplication`. A local
    `./gradlew run` against compose-db: Liquibase ran `001.1`, `/health` returned `ok`, and
    `POST /notes` saved the note (row in `notes`).
  - Risk for production: if Fly's `DATABASE_URL` points at PgBouncer in transaction mode,
    pgjdbc's server-side prepared statements can fail. Check the logs on the first deploy.
    The fix is `prepareThreshold=0` in the URL.
- 2026-11-26: Phase 4 done. SQLite, `InMemoryNoteStore`, `SqliteNoteStoreTest` and
  `sqlite-jdbc` were removed. `/data`, `DB_PATH` and `VOLUME` were removed from the
  `Dockerfile`, `fly.toml` and compose. `sqlite-jdbc.md` was replaced by `postgres-jdbc.md`.
  `project/overview.md`, `project/build-and-deploy.md`, `shared/ktor.md` and
  `shared/testing.md` were updated. Deviations:
  - `data/` stays in `.gitignore`: the old local SQLite folder still exists, and removing the
    line would make it show up as untracked.
  - Evidence: `./gradlew build` green (21 tests). The Docker image was built and started
    against compose-db with only `DATABASE_URL`: `/health` returned `ok` and the front page
    showed the existing note.
  - Production impact on the first deploy: the machine is started without the `goose_data`
    mount. The volume is left behind unused and can be deleted with `fly volumes destroy`
    by the human.
