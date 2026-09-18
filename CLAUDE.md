# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository policy (from AGENTS.md)

- Write all Markdown documents, design docs, specs, and implementation plans in Korean. Code, commands, file paths, API names, identifiers, and proper nouns that would lose meaning in translation may stay in their original language.
- Never commit automatically, even after finishing a requested task (design, implementation, tests, etc.). Only commit when the user has reviewed the result and explicitly asks for a commit.

## Build, run, test

- Run the app: `mvn spring-boot:run`, or double-click/run `third.bat` (sets UTF-8 code page first).
- Run all tests: `mvn test`
- Run a single test class: `mvn test -Dtest=PokedexServiceTransactionTest`
- Run a single test method: `mvn test -Dtest=PokedexServiceTransactionTest#methodName`
- Package: `mvn package` (produces `target/third.jar`; Lombok is excluded from the fat jar via the `spring-boot-maven-plugin` config in `pom.xml`)
- Java 21, Spring Boot 3.3.4, MyBatis (via `mybatis-spring-boot-starter`), Lombok. No frontend build step — Thymeleaf templates and static CSS are served directly from `src/main/resources`.
- **All tests are plain unit tests** — none use `@SpringBootTest`/`@WebMvcTest`/a real Spring context. Mappers and other collaborators are mocked with Mockito; transactional behavior (`@Transactional` rollback) is tested by wrapping the real service in a Spring AOP `ProxyFactory` + `TransactionInterceptor` with a mocked `PlatformTransactionManager` (see `PogoServiceTransactionTest`, `PokedexServiceTransactionTest`). This means `mvn test` does **not** require a live MariaDB instance.
- Running the app for real, however, needs a MariaDB instance reachable at the URL in `application.yml` (`jdbc:mariadb://localhost:3306/third`, user `scott`/`tiger`) with the `third` schema and MyBatis tables already created — there is no embedded/test DB and no schema migration tool in this repo.

## Architecture

Package root: `ordinal.third`. Two independent feature domains live side by side, each following the same layering: `controller` → `service` → `mapper` (interface) + matching MyBatis XML under `src/main/resources/mapper/**`, with request/response shapes in `vo`.

- **`coin`** — a simple read-only catalog (continent → country → coin) rendered via Thymeleaf (`coinList.html`). `CoinService` fetches flat lists from two mappers and assembles them into a nested `CoinContVO → CoinCtryVO → CoinVO` tree in Java (no SQL joins for the grouping).
- **`pogo`** — Pokémon GO tooling, split into sub-packages:
  - `table` — CRUD list screens for hand-maintained tables `POGO_5F`/`POGO_5S`/`POGO_5T` (`PogoService`/`Pogo5TableMapper`) and a read-only evolution list `5de`. The three table names are selected by a `"5f"|"5s"|"5t"` path segment matched via `@GetMapping("/pogo/{tbl:5[fst]}")`; `tableName()` maps it to the real table. Insert/delete also renumber a sequence column (`updateInc`/`updateDec`) in the same transaction as the row change — both mapper calls must stay inside `@Transactional` or the sequence gets out of sync.
  - `excel` — generates `.xlsx` reports (`Pogo5pcExcelService`, `Pogo5yExcelService`) with Apache POI, plus an HTML preview (`PogoExcelPreviewBuilder`/`pogoExcelPreview.html`) rendered from the same in-memory workbook before it's offered for download. Styling/coloring rules (red/orange/yellow/gray highlighting, hidden columns, merged summary cells) are intentionally dense business logic — read the whole method before changing column indices.
  - `pokedex` + `calcydex` — a multi-step batch pipeline (see below) that populates the DB from external Pokémon data sources, driven by `PokedexController` → `PokedexService`.
  - `data` — `PogoDataProperties`/`PogoDataFileStore`: resolves all external data file paths under the configurable `pogo.data.directory` root (see below) and guards against path traversal (`safeRelativePath` rejects absolute or `..`-escaping paths).

### Pokédex/CalcyDex update pipeline

`PokedexController#update` runs a subset of `PokedexUpdateStep` (STEP1, STEP1_5, STEP1_6, STEP2, STEP2_5, STEP3, STEP3_1, MOVE_SETS) selected by the request, in enum order, short-circuiting on first failure. Each step is a separate `PokedexService` method guarded by a shared `ReentrantLock` (so steps never overlap) and returns a `PokedexStepResult` with human-readable Korean progress `details` (these are shown to the user in the UI, not just logs):
1. **STEP1** downloads/refreshes `pokedex.json` (conditional GET via stored ETag/Last-Modified) and reloads the `pokedex_json` table.
2. **STEP1_5** computes derived stats (max CP, Zygarde 10%-form stat copy) in Java and updates `pokedex_json`.
3. **STEP1_6** runs a raw SQL script (`sql/runtime/스텝1.6.sql`) via `ResourceDatabasePopulator`.
4. **STEP2** downloads/refreshes `pokemon_species.csv` and loads `pokemon_species_csv`.
5. **STEP2_5** derives evolution chain info from the species CSV and batch-updates it.
6. **STEP3** ranks base-form Pokémon by max CP and upserts the `pokedex` table.
7. **STEP3_1** copies species/gender-rate info onto `pokedex`.
8. **MOVE_SETS** (opt-in, not selected by default) recomputes CalcyDex move-set combinations for the top-ranked Pokémon and replaces the `calcydex` table.

`PokedexUpdateException` carries the failing `PokedexUpdateStep` plus accumulated details back to the controller so partial progress is still visible on failure.

### External data files (`pogo.data.directory`)

Real Pokédex/CalcyDex source files are resolved through `PogoDataFileStore`, not hardcoded paths — the root directory comes from `pogo.data.directory` (currently `src/main/resources/data`, overridable via env var `THIRD_DATA_DIR`; `application.yml` also has a commented-out `Documents/정진우/data` default from before data files were moved into the repo — see `src/main/resources/data/README.md` for the historical/manual-refresh version of this doc, which is now partly stale since the files it describes as external are currently tracked in-repo). `PogoDataFileStore#prepare` auto-migrates a legacy flat-layout file (same filename, no subdirectory) into the new nested path (`pokedex/…`, `calcydex/…`) the first time it's requested.
- CalcyDex TSVs (`calcydex/normal-forms-00.tsv` … `-10.tsv`) are regenerated from the Calcy IV Android app's bundled `gamestats.db` (SQLite) — see `CalcyDexTsvUpdater`/`CalcyDexSourceClient` for the XAPK download/version-check flow and `src/main/resources/data/README.md` for the source URLs.

### MyBatis wiring

- Mapper interfaces live under `ordinal.third.**.mapper`; their XML lives under `src/main/resources/mapper/**` with a parallel path structure (`mapper-locations: classpath:mapper/**/*.xml` in `application.yml`). `MapperResourceContractTest` enforces that every mapper XML's `namespace` resolves to an existing interface — keep that test's map updated when adding a new mapper.
- `SqlLogInterceptor` (a MyBatis `Interceptor` bean) logs every executed statement with bound parameters inlined and timing, under the `QUERY_LOG` logger — useful for debugging mapper SQL without a separate profiler.
- `src/main/resources/sql/` splits into `runtime` (executed by the app itself, e.g. the STEP1_6 script — renaming/moving these requires updating the Java reference) and `manual` (DB-admin/one-off scripts never auto-run; see `sql/README.md`).
