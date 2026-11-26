---
name: new-changeset
description: Create a new Liquibase change set for a database schema change - the next chg-NNN folder with its feature XML, SQL file(s) and the include in db-changelog-master.xml. Use whenever a feature needs a new table, column, index, constraint, function or data fix in the database.
---

# New Liquibase change set

Follow `.claude/rules/shared/liquibase.md`. Read it first if it is not already in context.

## 1. Decide whether to make a new feature folder or add to an existing one
- **New `chg-NNN`** when the schema change belongs to a feature or issue that has no folder
  yet, or when its folder has already been deployed (merged to `main`).
- **A new change set in an existing folder** only when that folder belongs to the same
  feature and has not been deployed yet (`git log main -- <folder>` is empty).
- Never edit a change set that has been deployed.

## 2. Find the next number
```sh
ls src/main/resources/db/changelog | grep '^chg-' | sort | tail -1
```
Add one and pad to three digits. Use `001` if there are none. Use the next `k` in `NNN.k`
when you add to an existing folder.

## 3. Create the files
- `src/main/resources/db/changelog/chg-NNN/chg-NNN-<feature>.xml`, from the template in the
  rule. `<feature>` is English kebab-case. `author` is the output of `git config user.name`.
- One `.sql` file per change set, named after what it does, with only the SQL for that change.
- Function or procedure bodies go in their own file with `splitStatements="false"`.

## 4. Register the feature
Append to the bottom of `src/main/resources/db/changelog/db-changelog-master.xml`:
```xml
    <include file="db/changelog/chg-NNN/chg-NNN-<feature>.xml"/>
```
Skip this when you only add a change set to an existing, already included folder.

## 5. Test
- Write or extend a test that uses the new schema (TDD: the failing test comes first). The test
  `TestEnvironment` runs the migrations against the shared, reused Postgres container.
- Run `./gradlew build`.
- If startup fails with a checksum error because you edited an undeployed change set, the
  reused container still has the old version. Remove it and re-run:
  ```sh
  docker rm -f $(docker ps -q --filter label=org.testcontainers.hash --filter ancestor=postgres:17-alpine)
  ```

## Checklist
- [ ] The folder, file names and ids follow `chg-NNN` / `chg-NNN-<feature>.xml` / `NNN.k`.
- [ ] Every path is classpath-relative without a leading `/`.
- [ ] Each change set has a `<comment>` and one `<sqlFile>`.
- [ ] The master has the new include at the bottom, and no other line has changed.
- [ ] No deployed change set has been modified.
- [ ] No test data is in the changelog.
- [ ] `./gradlew build` is green.
