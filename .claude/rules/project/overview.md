# Goose – prosjektoversikt

Goose er en liten PWA i Kotlin: **Ktor (CIO) + kotlinx.html + htmx**, med Postgres som lagring
(Fly Managed Postgres i produksjon), pakket som container. Foreløpig inneholder den et
notat-eksempel som viser htmx-mønsteret.

## Kodekart
```
src/main/kotlin/goose/
  Application.kt         main(), Application.module(store), ruter, PWA-endepunkter
  Views.kt               kotlinx.html-visninger: hele siden + htmx-fragmenter
  NoteStore.kt           Note og NoteStore-grensesnittet
  PostgresNoteStore.kt   NoteStore mot Postgres via ConnectionSource
  ConnectionSource.kt    én transaksjon per kall; PooledConnectionSource for produksjon
  Database.kt            postgresNoteStore(url): pool, migrering, lukking ved stopp
  DatabaseConfig.kt      DATABASE_URL (postgres://) → JDBC-innstillinger
  Migrations.kt          kjører Liquibase-changeloggen
src/main/resources/
  db/changelog/          Liquibase: master-XML + chg-NNN/ per feature (XML + SQL)
  pwa/                   sw.js og manifest.webmanifest (serveres fra roten)
  static/                css, js (htmx er vendret inn), ikoner
src/test/kotlin/goose/
  TestEnvironment.kt            delt, gjenbrukt Postgres-container + withRollback { }
  RollbackConnectionSource.kt   én tilkobling som alltid rulles tilbake
  ApplicationTest.kt            HTTP-tester mot module(PostgresNoteStore(connections))
  *Test.kt                      store-, migrerings-, pool- og konfig-tester
```

## Domenespråk
- **Notat** (`Note`): en kort tekst (maks 500 tegn) med id.

## Språkkonvensjoner
- Identifikatorer (klasser, funksjoner, variabler) skrives på **engelsk**.
- Kommentarer, KDoc, testnavn, feilmeldinger til brukeren og all tekst i UI skrives på
  **norsk** (bokmål).
- README og prosjektregler (`.claude/rules/project/`) skrives på norsk. Gjenbrukbare regler
  (`.claude/rules/shared/`) skrives på engelsk.
- `<html lang="no">`.

## Prosjektspesifikke valg
- Database: `DATABASE_URL` (secret i Fly, satt av `fly mpg attach`). Lokalt er standarden
  `postgres://goose:goose@localhost:5432/goose` fra `docker compose up -d db`.
- Skjemaendringer er nye Liquibase-changesets under `src/main/resources/db/changelog/`. Bruk
  skillet `new-changeset`. Endre aldri et changeset som er deployet (merget til `main`).
- Endres noe under `static/`, skal `CACHE` i `src/main/resources/pwa/sw.js` økes (`goose-vN`).
