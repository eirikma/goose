---
paths:
  - "src/main/resources/db/**"
---

# Liquibase change sets (Community edition, XML + SQL)

Schema changes are managed by Liquibase. The XML files only organise and identify the changes,
and the actual DDL/DML lives in plain `.sql` files. Use the `new-changeset` skill to create a
new one.

## Layout
```
src/main/resources/db/changelog/
  db-changelog-master.xml            only <include>s, one per feature, in order
  chg-001/
    chg-001-<feature>.xml            the change sets for this feature
    <what-it-does>.sql               one SQL file per change set
  chg-002/
    ...
```

## One feature, one `chg-NNN`
- Each feature (or issue) that changes the schema gets its own folder `chg-NNN`. Use the next
  free number, three digits, zero-padded.
- Name the feature file `chg-NNN-<feature>.xml`, with `<feature>` in English kebab-case.
- Append one `<include>` per feature to the bottom of the master. Never reorder or remove
  includes.
- A later feature that alters the same table gets a new `chg-NNN`. Do not reopen an old one.

## Change sets
- Ids are `NNN.k`, numbered from `1` within the feature (`003.1`, `003.2`, …).
- `author` is the `git config user.name` of the person making the change.
- Each change set has a `<comment>` saying *why*, then one `<sqlFile>`.
- One logical change per change set. A change set runs in one transaction and is recorded
  as a unit.
- Name SQL files after what they do (`notes-table.sql`, `notes-created-at-index.sql`).
- Name constraints and indexes explicitly. Do not rely on generated names.
- Put function or procedure bodies (`$$ … $$`) in their own file, included with
  `<sqlFile … splitStatements="false"/>`, so that Liquibase does not split them on `;`.
- Use `<preConditions onFail="MARK_RAN">` only to adopt objects that may already exist
  outside Liquibase.

## Paths and identity
- Liquibase identifies a change set by `id` + `author` + changelog path. Write every path
  classpath-relative and without a leading `/`, for example
  `db/changelog/chg-001/chg-001-notes.xml`, and always in exactly the same form.
- Use the version-less schema location `dbchangelog-latest.xsd`. Liquibase resolves it from
  the jar, so the build does not need network access.

## Never edit a deployed change set
- Liquibase stores a checksum per change set. Editing one that has run in a shared
  environment makes startup fail. Fix it forward with a new change set instead.
- Before deployment you may edit freely. A local, reused test database that already ran the
  old version will then fail with a checksum error, so discard that database and re-run.

## Forward only
- No `<rollback>` blocks. A mistake is corrected by a new change set.
- Never put test data in the changelog. Tests create their own data.

## Templates
Feature file:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<databaseChangeLog
        xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
        xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
        xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog
                      http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-latest.xsd">

    <changeSet id="NNN.1" author="Author Name">
        <comment>Why this change is needed</comment>
        <sqlFile path="db/changelog/chg-NNN/what-it-does.sql"/>
    </changeSet>

</databaseChangeLog>
```

Master include:
```xml
    <include file="db/changelog/chg-NNN/chg-NNN-feature.xml"/>
```
