# Goose – bygg og drift

## Kommandoer
```sh
./gradlew build           # porten: kompilering + tester, må være grønn uten advarsler
./gradlew test            # bare tester
docker compose up -d db   # lokal Postgres, kreves av ./gradlew run
./gradlew run             # http://localhost:8080
docker build -t goose . && docker run --rm -p 8080:8080 goose
```
Java 25 (Temurin) overalt: Gradle-toolchain, CI og Docker-images.

Testene krever Docker (Testcontainers). Lokalt gjenbrukes Postgres-containeren mellom
kjøringer (`testcontainers.reuse.enable=true`). I CI startes en ny for hver kjøring.

## CI og deploy (`.github/workflows/ci.yml`)
- Pull request: `test`.
- Push til `main`: `test` → `image` (pusher `ghcr.io/eirikma/goose:latest` og `:<sha>`) og
  `deploy-fly` (`flyctl deploy --remote-only`).
- **Merge til `main` er det samme som produksjonsdeploy.**
- Hemmeligheter: `FLY_API_TOKEN` (GitHub Actions secret) og `DATABASE_URL` (Fly secret).
  `deploy-vps` er kommentert ut.

## Fly.io (primær drift)
- App `goose-eirikma`, region `arn`, `shared-cpu-1x` / 512 MB, auto-stopp (kald start tar noen
  sekunder).
- Database: Fly Managed Postgres i `arn`, koblet til appen med `fly mpg attach`, som setter
  `DATABASE_URL`. Liquibase migrerer ved oppstart. Helsesjekk: `GET /health`.
- Det gamle volumet `goose_data` brukes ikke lenger og kan slettes manuelt.

## Alternativ: VPS med Docker Compose + Caddy
- `docker-compose.yml` (app + Postgres + Caddy) + `Caddyfile`, `DOMAIN` og
  `POSTGRES_PASSWORD` i `.env` (se `.env.example`).

## Regler for agenter
- Kjør aldri `fly deploy`, `fly volumes …`, `docker compose` mot servere eller noe annet som
  endrer produksjon, uten at mennesket eksplisitt ber om det.
- Endringer i `ci.yml`, `Dockerfile` og `fly.toml` påvirker produksjon. Beskriv konsekvensen i
  planen.
