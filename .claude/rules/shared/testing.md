---
paths:
  - "src/test/**"
---

# Testing (Kotlin/JVM)

- TDD: red → green → refactor. Write the failing test first and watch it fail for the right
  reason.
- Use `kotlin.test` on the JUnit 5 platform. Test names are backtick sentences that describe
  behaviour.
- Prefer hand-written fakes (an in-memory implementation of the interface) over mocking
  libraries, except for the database: use the real database (see below).
- Test through public APIs: HTTP via `testApplication`, stores via their interface.
- Each test builds its own fixture. Use temp directories for files. Never share mutable state
  between tests.
- One behaviour per test. Assertions should make a failure self-explanatory (`assertEquals`
  on whole values rather than on a boolean).
- When several tests differ only in input and expected output, propose a table-driven test
  (TableTest) instead of copy-pasting. Invoke the `tabletest` skill before writing one.

## Database integration tests
Goal: integration tests that run at close to unit-test speed.
- One shared test environment per test run (a Kotlin `object`). It starts a single database
  container with `withReuse(true)` and runs the migrations once. Never start a container per
  test class.
- Reuse needs `testcontainers.reuse.enable=true` in `~/.testcontainers.properties`. Without it
  (as in CI), the container is simply created fresh for each run.
- Keep a single test JVM (no `forkEvery`, `maxParallelForks = 1`) and no parallel JUnit
  execution, so the container is started at most once per run.
- **Default: transactional with automatic rollback.** Run each test inside a transaction that is
  always rolled back (`withRollback { connections -> … }`), so tests leave nothing behind.
  Pass the rolled-back connection source to stores and to `module(...)` in route tests.
- Sequences are not rolled back. Assert ids relative to each other (`next.id > removed.id`),
  never absolute values.
- **Exception:** when rollback is impossible (code that must commit, migrations, `CREATE
  DATABASE`), clean up explicitly in `@AfterTest`. Use a unique marker or a scratch database
  so that the cleanup removes only what the test created.
- If failures look like leftover state or a stale migration checksum, remove the reused
  container and re-run. Put the exact command in the test environment's KDoc.
