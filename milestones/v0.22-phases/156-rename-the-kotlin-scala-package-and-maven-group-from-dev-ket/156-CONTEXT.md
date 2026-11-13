# Phase 156 context: rename `dev.kettle` (PKG-RENAME-01)

Decisions are in the ROADMAP phase section (user, 2026-11-13): package root `halotukozak.kettle`; Maven group
`com.halotukozak`; Gradle plugin id `com.halotukozak.kettle`; no alias or relocation POM; fixtures follow; unrelated sample
packages (e.g. `kettle.sample`) stay.

## Measured 2026-11-13 (`git grep`, outside `.planning/`)

- 779 files and 4834 occurrences of `dev.kettle` / `dev/kettle` / `dev_kettle` (the 91600 figure in the ROADMAP draft was
  wrong, it counted `.planning/`). 658 `.kt`, 91 `.scala`, 13 `.md`, 6 `.kts`, 5 `.sbt`, 1 `.xml`, 1 `.sh`, 1 `.mill`, 1 `.txt`,
  2 `META-INF/services` files (`CompilerPluginRegistrar`, `CommandLineProcessor`). No tracked binary contains the string.
- By module: kettle-compiler-plugin 191, kettle-testkit 154, kettle-tasty-emitter 149, kettle-mapper 61,
  kettle-gradle-plugin 60, kettle-metadata-frontend 43, kettle-model 30, kettle-util 20, kettle-consumer 14, kettle-runtime 13,
  kettle-consumer-support 11, examples 9, docs 8, kettle-coroutines-runtime 5, kettle-sbt-plugin 3, kettle-mill-plugin 3,
  config 2, README 1, buildSrc 1, root build.gradle.kts 1.
- 665 tracked paths contain `dev/kettle` (42 distinct directories to move).

## One token, three meanings (a blind sed is wrong)

1. **Package / FQN** (`package dev.kettle.x`, imports, FQNs in strings, JVM names `dev/kettle/...`, `Ldev/kettle/...;`)
   -> `halotukozak.kettle`.
2. **Maven group / coordinates** (`group = "dev.kettle"` in root `build.gradle.kts:10`, `"dev.kettle" % "kettle-sbt-plugin"`,
   `"dev.kettle:kettle-consumer:..."`, `~/.m2/repository/dev/kettle` in `MillPluginFixture.kt:164`) -> `com.halotukozak`
   (and path form `com/halotukozak`).
3. **Gradle plugin id / marker** (`id("dev.kettle")`, plugin marker publication) -> `com.halotukozak.kettle`.
   Also check the Kotlin compiler plugin id string in `CommandLineProcessor` and every place a plugin id is compared.

## Hazards

- **Import order:** `halotukozak.*` sorts after `dev.zacsweers.*` (was before, as `dev.kettle`) and before `io.*`; ktlint's
  `import-ordering` will fail on every changed file that also imports `dev.zacsweers`. Run `ktlintFormat` after the rename
  (ktlint 1.8.0, `./gradlew ktlintFormat`). 190 files are unparseable for ktlint (`config/ktlint/unparseable.txt`) and are
  skipped by it: sort their imports with a script. `unparseable.txt` and `config/ktlint/baseline.xml` hold **paths containing
  `dev/kettle`**; update them or the lint job breaks.
- **Emitted names:** Kettle emits TASTy that names runtime types (`dev.kettle.runtime.CoroutineSuspended`, annotations,
  `kettle-consumer-support` helpers). Length-prefixed names, name-table order, and goldens (`expected.check`, TASTy dump
  goldens) change with the rename. Regenerating a golden is allowed only when the diff is exactly the rename.
- **Caches:** `~/.kettle/consumer-cache` (DerivedJarCache) may key on names; clear it before the post-rename test runs.
- **Dirty files in the main tree** (user's uncommitted edits): `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
  SuspendClassMemberRuntimeRoundTripTest.kt` is in rename scope. Do the rename in a worktree branch; the main tree is merged
  only after the user commits or drops that file. `gradle/libs.versions.toml` is also user-dirty (not in scope).
- **Stale branches/worktrees** (`wt-145-05`, `wt-148-04..06`, phase 151 plans) use the old paths; note it, do not fix.
- **Docs/planning:** `.planning/` is out of scope (historical text keeps `dev.kettle`); `docs/`, `README.md`, `examples/` are in.
- CI must stay green: ci.yml only has the push trigger on master/main and `pull_request`, so verify the branch through a PR
  before merging (user preference: CI instead of full local suites; local checks are per-module compile only).
- Self-hosted runners ubuntu-1..3, at most 3 parallel agents, agents pinned to Sonnet, Gradle in agent worktrees with
  `--no-daemon`, never `--stop`.

## Proof required (measurement first)

1. Before/after per-module test counts equal (CI XML counts); the same method as Phase 148 (`148-tools/test-counts.py`,
   `javap-parity.py` with the package rename normalised).
2. `git grep -n 'dev\.kettle\|dev/kettle'` outside `.planning/` is empty except explicitly listed exceptions.
3. Full CI green on the PR, including `test-gradle-plugin`, `showcase` and the `next` leg.
