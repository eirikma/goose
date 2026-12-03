---
paths:
  - "**/*.kt"
  - "**/*.sql"
---

# Postgres with plain JDBC

No ORM. A small HikariCP connection pool. Schema migrations are Liquibase change sets (see
`liquibase.md`).

## Access
- Storage sits behind an interface with `suspend` functions. The Postgres implementation
  takes a `ConnectionSource` (one transaction per call), not a `DataSource`, so tests can pass a
  source that is always rolled back.
- Each store operation is one `connections.transaction { c -> … }`, run on `Dispatchers.IO`.
  It commits on success and rolls back on an exception.
- Always `prepareStatement` with `?` parameters. Never build SQL from input strings.
- Wrap every `Statement`, `PreparedStatement` and `ResultSet` in `use { }`.
- Use `INSERT ... RETURNING id` to get generated keys.

## Schema conventions
- Primary keys: `BIGINT GENERATED ALWAYS AS IDENTITY` with a named `…_pk` constraint.
- Timestamps: `TIMESTAMPTZ` with `DEFAULT now()`.
- Match length limits in the schema (`VARCHAR(n)`) to the limits validated at the boundary.

## Configuration
- The connection comes from `DATABASE_URL` in `postgres://user:password@host:port/db?params`
  form. A pure, unit-tested function turns it into a JDBC URL, user and password. The local
  default points at the development database from Docker Compose.
- Never log passwords. A config value's `toString()` masks them.
- Keep the pool small on small machines (`maximumPoolSize` 3) and close it on
  `ApplicationStopped`.
- Run the migrations at startup, before the server accepts requests. A failed migration stops
  startup.
- Behind PgBouncer in transaction mode, add `prepareThreshold=0` to the URL.

## Testing
- Test against a real Postgres from Testcontainers, never an in-memory substitute. Follow
  "Database integration tests" in `testing.md`.
