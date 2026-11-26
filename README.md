# Goose

Startmal for en liten PWA i Kotlin: **Ktor (CIO) + htmx + kotlinx.html**, pakket som container.
Inneholder et enkelt notat-eksempel som viser htmx-mønsteret (POST/DELETE som returnerer HTML-fragmenter).

## Kjør lokalt

Krever Docker (Postgres lokalt og Testcontainers i testene).

```sh
docker compose up -d db   # Postgres 17 på localhost:5432
./gradlew run             # http://localhost:8080
./gradlew test            # starter (eller gjenbruker) en Postgres-container
```

Testene går mot ekte Postgres. For at containeren skal gjenbrukes mellom kjøringer, sett
`testcontainers.reuse.enable=true` i `~/.testcontainers.properties`. Hver test kjører i en
transaksjon som rulles tilbake. Mistenker du at test-containeren er forurenset, fjern den:

```sh
docker rm -f $(docker ps -q --filter label=org.testcontainers.hash --filter ancestor=postgres:17-alpine)
```

Med Docker:

```sh
docker build -t goose .
docker run --rm -p 8080:8080 goose
```

## Struktur

```
src/main/kotlin/goose/
  Application.kt   ruter, oppstart, PWA-endepunkter
  Views.kt         HTML med kotlinx.html (hele siden + htmx-fragmenter)
  NoteStore.kt     NoteStore-grensesnittet
  PostgresNoteStore.kt, ConnectionSource.kt, Database.kt, DatabaseConfig.kt, Migrations.kt
                   lagring: Postgres via JDBC, pool, oppkobling og Liquibase
src/main/resources/
  db/changelog/    Liquibase-changelog (én chg-NNN-mappe per feature)
  pwa/             manifest.webmanifest og sw.js (serveres fra roten)
  static/          css, js (htmx er vendret inn), ikoner
```

## Database

Postgres via ren JDBC med en liten HikariCP-pool. Tilkoblingen leses fra `DATABASE_URL`
(`postgres://bruker:passord@vert:port/db`), og lokalt er standarden databasen fra
`docker compose up -d db`.

Skjemaet migreres med Liquibase ved oppstart. Changeloggen ligger i
`src/main/resources/db/changelog/`: `db-changelog-master.xml` inkluderer én
`chg-NNN/chg-NNN-<feature>.xml` per feature, og changesetene der peker på `.sql`-filer.
Se `.claude/rules/shared/liquibase.md` og skillet `new-changeset`.

PWA-krav: appen må serveres over HTTPS (localhost er unntatt) for at service workeren
skal registreres og appen kan installeres. Både Fly.io og Caddy gir deg det automatisk.

## Deploy alternativ 1: Fly.io

```sh
fly launch --no-deploy   # bruk eksisterende fly.toml, velg unikt appnavn
fly mpg create --region arn          # Fly Managed Postgres (betalt, alltid på)
fly mpg attach <cluster-id> -a <app> # setter DATABASE_URL som secret
fly deploy
```

`fly.toml` er satt opp med 512 MB og auto-stopp, så maskinen sover når ingen bruker appen.
Første forespørsel etter dvale tar noen sekunder (JVM-oppstart).

## Deploy alternativ 2: Egen VPS med Docker Compose + Caddy

På serveren (med Docker installert og DNS pekt mot den):

```sh
git clone git@github.com:eirikma/goose.git && cd goose
cp .env.example .env     # sett DOMAIN
docker compose up -d
```

CI (`.github/workflows/ci.yml`) bygger og pusher `ghcr.io/eirikma/goose:latest` ved push til `main`.
Deretter er oppdatering `docker compose pull && docker compose up -d`, eventuelt automatisk
via deploy-jobben som ligger kommentert ut i workflowen.

## Neste steg

- Husk å øke `CACHE`-navnet i `sw.js` når statiske filer endres.
