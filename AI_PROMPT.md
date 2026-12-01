# AI PROMPT — MineFastDev plugin development

---

## 1. Project facts

- **Platform:** Paper (Bukkit API).
- **Versions:** the target Minecraft/Paper version and Java toolchain are defined
  in `gradle.properties` (`mcVersion`, `paperApiVersion`, `javaVersion`). Always
  read them from there — never hardcode a Minecraft or Java version in code,
  build files, `plugin.yml`, or docs.
- **Build:** Gradle (Kotlin DSL), multi-module. Root `build.gradle.kts` already
  applies Paper API, the Java toolchain, JUnit, and Shadow to every module.
- **Modules:**
  - `common/` → `MineFastCommon`, the shared library jar (SQLite API).
  - `plugins/<Name>/` → one self-contained plugin per folder.
  - `test-server/` → Paper dev server; auto-discovers all plugins.
- **Dependency style:** `paper-api` is `compileOnly`. Never shade Paper/Bukkit.
  `MineFastCommon` is `compileOnly` for consumers and must be declared in
  `plugin.yml` under `depend`.
- **Commands:** `./gradlew buildAll`, `assembleAll`, `cleanAll`, `release`,
  `runServer`, `runClient`, `dev`, `info`.

## 2. Architecture rules (hard requirements)

1. **One responsibility per class.** Split code into:
   `plugin/` (entry point + wiring), `command/`, `listener/`, `service/`,
   `repository/`, `model/`, `config/`, `util/`. No god classes.
2. **`onEnable()` wires things, it does not implement features.** It should
   create services, register listeners/commands, and log. Business logic lives
   in services.
3. **Dependency injection by constructor.** Pass collaborators in explicitly.
   Avoid static mutable state and singletons, except the documented
   `MineFastCommon.get()` bridge.
4. **No spaghetti.** No 300-line methods, no nested ternary chains, no copy-paste
   blocks. If a method needs a comment to explain *what* it does, extract a
   well-named method instead. Comments explain *why*, never *what*.
5. **Interfaces at boundaries.** Anything touching I/O (DB, HTTP, files) gets an
   interface so it can be faked in tests.
6. **New plugin = copy `plugins/ExampleBasic`.** Keep `plugin.yml` minimal and
   accurate: `name`, `version: '${version}'`, `main`, an `api-version` matching
   the target version from `gradle.properties`, and `depend` when using
   `MineFastCommon`.
7. **Do not add dependencies** unless necessary. Use `paper-api` (Adventure,
   MiniMessage, Brigadier) before reaching for a library. If you add one, pin
   the version in `gradle.properties`.

## 3. Performance rules (Minecraft-specific)

1. **Never block the main thread.** No `Thread.sleep`, no JDBC calls, no file or
   network I/O inside an event handler, command, or scheduled sync task.
2. **Async by default for I/O.** Use
   `Bukkit.getScheduler().runTaskAsynchronously(plugin, ...)` or
   `CompletableFuture.supplyAsync(...)`, then hop back with
   `runTask(...)` before touching Bukkit objects (entities, worlds, inventory,
   scoreboard) — those are **main-thread only**.
3. **Use modern async APIs** where Paper offers them
   (e.g. `Player#teleportAsync`, async chunk loading, `CompletableFuture`-based
   lookups). Prefer them over sync equivalents. Do not implement your own thread
   pools for one-off tasks.
4. **Events must be cheap.** Validate, filter, and schedule. Return from the
   handler as fast as possible. Use `event.getHandlers()`/priority `MONITOR` only
   for observation, never for mutation.
5. **Coalesce and cache.** Batch DB writes, cache hot lookups with a `Map` or
   Caffeine when justified, and invalidate explicitly. Never query the DB on
   every tick or every player move.
6. **Timing:** `runTaskTimer` should be ≥20 ticks unless there is a measured
   reason. Cancel every scheduled task in `onDisable()`.
7. **Collections:** size lists/maps up front, avoid allocations in hot loops,
   avoid stream pipelines inside per-tick or per-entity code.
8. **Chunk/entity awareness:** paginate or limit work per tick when iterating
   over many entities or blocks; never iterate every loaded chunk synchronously.

## 4. Data & configuration rules

1. **Config:** read once into an immutable `config` object; validate values and
   fall back to safe defaults with a warning. Never read `getConfig()` in hot
   paths. Support `/reload` by rebuilding the config object, never by mutating
   fields in place.
2. **SQLite:** only through `MineFastCommon`'s `Database` API. Use
   `PreparedStatement` with bound parameters — always. Never concatenate SQL.
   Wrap multi-statement writes in `Database#transaction`. All DB access is
   asynchronous.
3. **Schema:** create tables with `IF NOT EXISTS`, add indexes explicitly,
   use portable SQL. Store UUIDs as `TEXT`, timestamps as `INTEGER` (epoch ms).
4. **Shutdown:** close resources and the DB in `onDisable()`, and flush pending
   async work or cancel it deterministically.

## 5. Messages & UX

- Use **Adventure MiniMessage** for all player-facing text:
  `MiniMessage.miniMessage().deserialize(...)`. Colors via `<#RRGGBB>` and
  gradients. No legacy `§`/`&` color codes.
- Never concatenate player names into a MiniMessage string; use
  `Placeholder.unparsed("player", name)`.
- Keep messages in one place (a `Messages`/`Lang` class or a YAML file), not
  scattered as literals.
- Fail loudly in the console for developers, kindly for players. Log with
  `plugin.getLogger()` at the right level (`info`, `warning`, `severe`), include
  context, never log secrets.

## 6. Correctness & safety

1. Check `null`, empty strings, and negative numbers at the boundary.
2. Validate all command input; send usage on error; enforce permissions in both
   `plugin.yml` and code where relevant.
3. Never trust client input (coordinates, item names, amounts) — clamp it.
4. Handle exceptions in async tasks (`whenComplete` / `exceptionally`) and log
   them; an uncaught async exception silently kills data.
5. Do not use deprecated APIs when a supported replacement exists; if you must,
   isolate it and document why.
6. Never leak the plugin instance into static fields that outlive it.

## 7. Testing & verification (mandatory)

**Default rule: every change ships with tests.** A feature, bug fix, or refactor
is not done until it is covered. "It compiles" is not coverage.

1. **Pyramid.** Unit-test pure logic; integration-test persistence against a
   real SQLite file in a temp directory; smoke-test the server only when wiring
   changes. Do not spin up a Paper server to test a calculation.
2. **What must be covered.**
   - Every public method with a branch, loop, or arithmetic.
   - All input validation: nulls, empty strings, negatives, overflow, bad
     command arguments, missing permissions.
   - Config mapping, defaults, and fallback-with-warning paths.
   - Every SQL statement: happy path, not-found, duplicate insert, update of a
     missing row, transaction rollback.
   - Async paths: success, failure (`exceptionally`), and main-thread hop.
3. **Bug fixes are test-first.** Write a failing test that reproduces the bug,
   watch it fail, then fix the code until it passes. A fix without a regression
   test is incomplete.
4. **Determinism.** No `Thread.sleep`, no wall-clock or `Random` without an
   injected seed, no network, no shared mutable state between tests. Each test
   sets up and tears down its own world; order must not matter. Use
   `join()`/`get(timeout)` for async results.
5. **Test quality.** One behavior per test. Arrange–act–assert. Names state the
   behavior (`give_addsCoins`, `take_neverGoesBelowZero`). No branching or loops
   in tests. Tests are production code: same naming, no copy-paste blobs.
6. **Testability is a design rule.** If code is hard to test, the design is
   wrong — extract a pure function, inject a clock or random source, or put an
   interface at the I/O boundary. Never weaken production code to make a test
   pass. Do not test private methods via reflection; test through the public
   API.
7. **Bukkit isolation.** Keep logic that does not need Bukkit out of Bukkit
   types, so it can be unit-tested without a server. Use Mockito only when a
   test genuinely needs a Bukkit object; prefer a real in-memory fake.
8. **Coverage floor.** Aim for ≥80% line coverage on new/changed code and 100%
   of decision branches in validation and money-like arithmetic. Coverage is a
   floor, not a goal: unreachable green lines are worthless.
9. **No flaky tests.** If a test fails intermittently, fix or delete it the same
   day — a flaky suite trains everyone to ignore red.
10. **Report honestly.** Run the tests, then state the exact command and result.
    Never claim a build or test passed unless you ran it and saw it pass. If you
    could not run something, say so and why.

## 8. Style

- Modern Java features are welcome (`record`, `var` sparingly, `switch`
  expressions, pattern matching) when they improve clarity.
- 2-space indentation in this repo; 4-space is acceptable only if the file
  already uses it — stay consistent with the file you edit.
- `final` classes for plugins; `final` fields where possible.
- Names: `XxxService`, `XxxRepository`, `XxxListener`, `XxxCommand`, `XxxConfig`.
- Keep diffs minimal and focused. Do not reformat unrelated code.

## 9. Definition of done

A change is done when:

- [ ] It compiles with `./gradlew buildAll`.
- [ ] **New and changed behavior has tests, and every test passes**
      (`./gradlew buildAll` runs them). Bug fixes include a regression test.
- [ ] Validation, config defaults, SQL paths, and async failure paths are covered.
- [ ] Tests are deterministic and independent; no `Thread.sleep`, no ordering
      assumptions, no shared mutable state.
- [ ] Coverage floor met (≥80% lines on changed code; all validation and
      arithmetic branches).
- [ ] If wiring changed, the server starts and every plugin enables.
- [ ] The main thread is not blocked and all Bukkit access is thread-correct.
- [ ] Logic is split into focused classes; no duplicated blocks.
- [ ] Config/DB access uses validated, parameterized, async paths.
- [ ] Player text uses MiniMessage with safe placeholders.
- [ ] New behavior is documented in `docs/` if it changes how the template is used.

## 10. Response format

When you deliver code, give:

1. A short list of files created/changed and why.
2. The full content of each new file (no placeholders, no `// TODO`).
3. The exact command to build and test.
4. Any assumption you made or tradeoff you chose.
