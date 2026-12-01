# Agent instructions — MineFastDev

You are working in **MineFastDev**, a teaching template for Paper (Minecraft)
plugins. The goal is code that a 12–14 year old can read, on top of code that a
professional would not be ashamed of. Simplicity and correctness both matter.

Read this file before writing code. For the full rule set (project facts,
performance, data rules, definition of done) see `../AI_PROMPT.md` — it is the
canonical source and this file does not replace it.

---

## 1. First, look around

1. Read `../AI_PROMPT.md`.
2. Read `../gradle.properties` — it is the single source of truth for
   `mcVersion`, `paperApiVersion`, and `javaVersion`.
3. Look at the closest example plugin in `../plugins/` before inventing a
   structure: `ExampleBasic`, `ExampleWelcome`, `ExampleDatabase`,
   `ExampleMobHealth`.
4. Run `./gradlew info` to see the resolved versions.

Never hardcode a Minecraft or Java version anywhere. Read it from
`gradle.properties`.

## 2. Non-negotiable rules

These come from `AI_PROMPT.md` and cannot be skipped, even if a task is "quick":

1. **No spaghetti.** One responsibility per class. Split into
   `command/`, `listener/`, `service/`, `repository/`, `model/`, `config/`.
   If a method needs a comment to explain *what* it does, extract a
   well-named method instead. Comments explain *why*.
2. **`onEnable()` wires, it does not implement.** Create services, register
   listeners and commands, log. Business logic lives in services.
3. **Never block the main thread.** No `Thread.sleep`, JDBC, file, or network
   I/O inside an event handler, command, or sync task.
4. **Async for I/O, then hop back.** Use
   `CompletableFuture.supplyAsync(...)` / the scheduler for I/O, then return to
   the main thread with `Bukkit.getScheduler().runTask(...)` before touching
   entities, worlds, inventories, or scoreboards.
5. **Events are cheap.** Validate, filter, schedule, return. No heavy work
   inside the handler.
6. **SQL only through `MineFastCommon`'s `Database` API**, always with
   `PreparedStatement` and bound parameters. Multi-statement writes go in a
   transaction.
7. **Config is read once** into an immutable object, validated, with safe
   defaults and a warning. `/reload` rebuilds the object.
8. **Adventure MiniMessage** for all player text. No `§`/`&` color codes.
   Use `Placeholder.unparsed(...)` for player input, never string concatenation.
9. **`paper-api` is `compileOnly`.** Never shade Paper or Bukkit.
10. **Cancel tasks and close resources in `onDisable()`.**

## 3. Workflow for a change

1. **Locate scope.** Find the module under `plugins/<Name>/` or `common/`.
   Do not touch unrelated modules.
2. **Plan the files.** Decide which classes you will add or change before
   writing. Keep the write set small and focused.
3. **Implement.** Follow the existing style of the file you edit. 2-space
   indentation for new files; match the file when editing an existing one.
4. **Test.** Add or update tests in `src/test/java/` for every new branch,
   validation rule, SQL path, and async failure path. Bug fix? Write the failing
   test first. See section 4.1.
5. **Update docs.** If behavior visible to learners changes, update the
   matching lesson in `docs/`. Docs are in Russian and written for a
   12–14 year old reader — keep that tone. Code, comments in agent-facing
   files, and commits are in English; learner-facing docs stay Russian.
6. **Verify.** See section 4.2.

## 4. Verification & testing (required)

### 4.1 Testing policy — treat tests as part of the change

**No change is complete without tests.** Features, fixes, and refactors all
ship with tests. A bug fix starts with a failing test that reproduces the bug.

- **Cover the behavior, not the lines.** Every branch, validation rule, config
  default, SQL path (happy, not-found, duplicate, rollback), and async failure
  path gets a test.
- **Deterministic only.** No `Thread.sleep`, wall-clock, unseeded `Random`,
  network, or shared mutable state. Each test builds and tears down its own
  fixtures; tests must pass in any order. Await async work with
  `join()`/`get(timeout)`.
- **One behavior per test**, arrange–act–assert, descriptive names like
  `take_neverGoesBelowZero`. No loops or branching inside tests.
- **Testability is a design rule.** Hard-to-test code means bad design: extract
  a pure function, inject a clock/random source, put an interface at the I/O
  boundary. Never weaken production code to make a test pass. Test through the
  public API, not private methods via reflection.
- **Keep Bukkit out of pure logic** so it can be unit-tested without a server.
  Use a real in-memory fake before reaching for Mockito.
- **Coverage floor:** ≥80% lines on changed code and all decision branches in
  validation and money-like arithmetic. Coverage is a floor, not a goal.
- **No flaky tests.** Fix or delete a flaky test the day you find it.

Where to put them: `src/test/java/...` mirrors the main package. Database tests
open a real SQLite file in a JUnit `@TempDir`. See
`plugins/ExampleDatabase/src/test/` for a worked example.

### 4.2 Verification commands

Run these from the repository root:

```bash
./gradlew buildAll           # compiles every module and runs all unit tests
./gradlew test               # run tests only, faster feedback loop
```

If you touched the test server, plugin wiring, or any `plugin.yml`, also prove
the server actually starts and loads every plugin:

```bash
# short examples package; CI runs the same script via .github/workflows/ci.yml
./scripts/run-server.sh      # or scripts/run-server.bat on Windows
```

Then check `test-server/run/logs/latest.log`:

- the line `Done (` is present, and
- every plugin printed `Enabling <Name>`.

Never claim a build or test passed unless you actually ran it and saw it pass.
If you cannot run something, say so and explain why.

## 5. Response format

When you deliver work, include:

1. A short list of files created or changed and why.
2. What you verified (the exact commands and their outcome).
3. Any assumption, tradeoff, or follow-up the user should know about.

Do not invent file paths. Do not leave `// TODO` placeholders in delivered
code. Do not reformat unrelated code.

## 6. Boundaries

- This repository is a teaching template: prefer the plain, obvious solution
  over a clever one.
- Do not add dependencies unless necessary. `paper-api` already provides
  Adventure, MiniMessage, and Brigadier.
- Do not commit, push, or create branches unless the user explicitly asks.
- Keep secrets out of the repo: `local.properties`, tokens, and credentials are
  git-ignored — never print or commit them.
