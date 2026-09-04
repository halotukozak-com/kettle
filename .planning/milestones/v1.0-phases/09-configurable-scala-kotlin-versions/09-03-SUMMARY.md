---
phase: 09-configurable-scala-kotlin-versions
plan: 03
subsystem: build-and-ci
tags: [gradle, github-actions, version-configuration]
dependency-graph:
  requires: ["09-01", "09-02"]
  provides: ["printResolvedVersions Gradle task", "generated CI Scala 3 matrix", "anti-hardcode CI guard"]
  affects: ["09-04"]
tech-stack:
  added: []
  patterns:
    - "cross-project version resolution via a real Gradle task dependency (helper task owned by the resolving project, output written to a file) instead of raw cross-project Configuration access, required by Gradle 9's parallel-safe project locking"
    - "GitHub Actions matrix-generator job (id: gen, GITHUB_OUTPUT) consumed by a downstream job via needs + fromJson"
key-files:
  created: []
  modified:
    - build.gradle.kts
    - .github/workflows/ci.yml
    - README.md
    - docs/tasty-version-target.md
    - kettle-tasty-emitter/build.gradle.kts
decisions:
  - "printResolvedVersions resolves :kettle-model's kotlin-stdlib version via a helper task OWNED by :kettle-model (resolves its own compileClasspath, safe under its own project lock) that writes the value to a build/ file; the root task depends on it and reads the file. A direct cross-project Configuration.incoming.resolutionResult call from the root task -- at either configuration or execution time -- is rejected outright by Gradle 9.6.1 under this repo's org.gradle.parallel=true with 'Resolution of the configuration ... was attempted without an exclusive lock.'"
  - "CI's anti-hardcode guard step is copied from the plan verbatim; kettle-tasty-emitter/build.gradle.kts's tasty-core dependency comment (which embedded the literal '3.8.4', tastyCore's own independently-pinned production version) tripped it, so the comment was reworded to point at gradle/libs.versions.toml instead of embedding the numeral."
metrics:
  tasks_completed: 3
  tasks_total: 3
  files_changed: 5
  completed: 2026-08-28
---

# Phase 9 Plan 3: CI Matrix Generation and Version Echo Task Summary

Replaced CI's hardcoded Scala 3 matrix and its now-stale `libs.versions.toml` pinned-version guard with a
generated matrix (read from `gradle.properties` at run time) and an anti-hardcode guard, plus a new
`printResolvedVersions` Gradle task that proves the Kotlin/Scala versions a given invocation actually resolved.

## What was built

**Task 1 — `printResolvedVersions` (`build.gradle.kts`).** A new `help`-group task prints four `key=value`
lines: `kettleKotlinVersion`, `kettleKotlinGradlePluginStdlib`, `kettleScalaTestVersion`, `kettleScalaLtsVersion`.
The load-bearing one is `kettleKotlinGradlePluginStdlib`: it reads the `kotlin-stdlib` version that the
*applied* Kotlin Gradle Plugin put on `:kettle-model`'s `compileClasspath` — the only observable proof from
inside the build that `settings.gradle.kts`'s `pluginManagement` version override (09-02) actually took effect,
since a plugin's own version is not visible in any dependency report.

**Task 2 — generated CI matrix + anti-hardcode guard (`.github/workflows/ci.yml`).** A new `matrix` job reads
`kettleScalaLtsVersion`/`kettleScalaLatestVersion` from `gradle.properties` and emits them as a JSON array via
`GITHUB_OUTPUT`; the `build` job's `strategy.matrix.scala3-version` is `fromJson(needs.matrix.outputs.scala3-versions)`.
The old "Assert pinned versions" step (which asserted `gradle/libs.versions.toml` still pinned
`kotlin`/`scala3Lts`/`scala3Latest` — untrue since 09-01/09-02) is replaced by "Assert no Kotlin or Scala 3
version literal is hardcoded outside gradle.properties", which greps the three `gradle.properties` values
across every build file, the catalog, and `ci.yml` itself, excepting only `tastyCore`'s own independent pin. A
new "Assert the requested Kotlin version is actually resolved" step runs `printResolvedVersions` and a real
`:kettle-compiler-plugin:dependencies` grep.

**Task 3 — docs (`README.md`, `docs/tasty-version-target.md`).** The "Toolchain and pinned versions" paragraph
now names `gradle.properties` as the Kotlin/Scala version source of truth, with a table of the three properties,
what each drives, and its override flag; the "Running the build" block gained `-PkotlinVersion` and
`printResolvedVersions` examples; the CI paragraph documents the generated matrix and guard.
`docs/tasty-version-target.md`'s LTS-bump instruction now points at `kettleScalaLtsVersion` in
`gradle.properties` instead of `scala3Lts` in `gradle/libs.versions.toml`. (The README's link to
`docs/version-configuration.md` is a deliberate forward reference — that file is created by 09-04, per
09-04-PLAN.md's own Task 3.)

## Verification

- Every task's own `<verify>`/`<acceptance_criteria>` command passed (grep counts, YAML parse, guard offender
  list empty, `printResolvedVersions` output matching `gradle.properties` with and without `-P` overrides).
- `git diff --stat` across this plan's three commits touches exactly the four planned files plus the one
  documented deviation file (`kettle-tasty-emitter/build.gradle.kts`) — no `src/` file changed.
- `./gradlew build --continue -PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4` both ran to completion;
  `:kettle-compiler-plugin:test` had 11 pre-existing/concurrent failures unrelated to this plan (see Deviations).
  Every other module across both legs was green.
- `VERSCFG-03` remains `[ ]` Pending in `.planning/REQUIREMENTS.md` (confirmed after all three commits) — only
  09-04 may close it, per this plan's own `<success_criteria>`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1/3 - Blocking bug] `printResolvedVersions` as literally specified crashes under Gradle 9's
parallel-safe project locking**

- **Found during:** Task 1
- **Issue:** The plan's literal action text resolves `:kettle-model`'s `compileClasspath` from a `Provider`
  evaluated lazily inside the root task's `doLast`. Under this repo's `org.gradle.parallel=true`
  (`gradle.properties`), Gradle 9.6.1 rejects this outright: `Resolution of the configuration
  ':kettle-model:compileClasspath' was attempted without an exclusive lock. This is unsafe and not allowed.`
  The same error recurred when the resolution was moved to eager root-project configuration time instead — the
  restriction is architectural (a task/script belonging to one project cannot safely resolve a configuration
  owned by a different project), not merely a laziness issue the plan's own contingency note (about
  configuration-cache incompatibility) anticipated.
- **Fix:** Registered a helper task (`resolveKotlinStdlibVersionForVersionCfg`), owned by `:kettle-model`
  itself (so it always executes under `:kettle-model`'s own project lock), that resolves its own
  `compileClasspath` and writes the version to a file under the root build directory.
  `printResolvedVersions` now `dependsOn` that task and reads the file. The stdlib probe itself — the real
  resolved `:kettle-model` `compileClasspath` version — is unchanged; only its cross-project plumbing changed,
  per the plan's own explicit instruction not to eliminate the cross-project resolution.
- **Files modified:** `build.gradle.kts`
- **Commit:** `27c9918`

**2. [Rule 1 - Bug] Anti-hardcode guard trips on `kettle-tasty-emitter`'s own dependency comment**

- **Found during:** Task 2's own `<verify>` command
- **Issue:** `kettle-tasty-emitter/build.gradle.kts` line 29's comment
  (`// org.scala-lang:tasty-core_3:3.8.4 — buffer/tag/hash primitives`) embeds the literal `3.8.4`, which is
  `tastyCore`'s own independently-pinned production version (coincidentally equal to `kettleScalaLatestVersion`
  today) but is NOT excluded by the guard's `grep -v '^gradle/libs.versions.toml:.*tastyCore'` filter, since
  the offending line lives in a different file. Running the plan's own verify command against the real repo
  produced a non-empty offender list, which would fail CI immediately on merge.
- **Fix:** Reworded the comment to reference `gradle/libs.versions.toml`'s `tastyCore` entry instead of
  embedding the version number directly.
- **Files modified:** `kettle-tasty-emitter/build.gradle.kts`
- **Commit:** `2ca84ef`

**3. [Rule 1 - Bug] Plan's own acceptance criterion for `kettleKotlinGradlePluginStdlib` occurrence count in
`ci.yml` didn't match its own literal action text**

- **Found during:** Task 2's acceptance-criteria check
- **Issue:** The plan's acceptance criteria expect `grep -c 'kettleKotlinGradlePluginStdlib' .github/workflows/ci.yml`
  to return 2 ("the comment reference and the grep assertion"), but the plan's own verbatim action text for
  that step's comment block never actually names the string — only the grep assertion line does, yielding 1.
- **Fix:** Added the literal string `kettleKotlinGradlePluginStdlib` to the explanatory comment above the
  "Assert the requested Kotlin version is actually resolved" step, without changing its meaning.
- **Files modified:** `.github/workflows/ci.yml`
- **Commit:** `2ca84ef`

### Deferred (out of scope, not fixed)

**`:kettle-compiler-plugin:test` — 11 failures, both matrix legs, unrelated to this plan.** Running this plan's
own overall `<verification>` gate (`./gradlew build --continue -PscalaTestVersion=3.3.8` /
`-PscalaTestVersion=3.8.4`) surfaced 11 test failures in `ArrowEitherAcceptanceTest`,
`ArrowExtensionFunctionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`, and a new
`FunctionTypeAcceptanceTest` — every one an `E007 Type Mismatch Error` caused by unresolvable
`kotlin.jvm.functions.Function1`/`kotlin.collections.List` references, i.e. FIDELITY-07 (Kotlin function types,
already tracked in `.planning/REQUIREMENTS.md`). These come from concurrent, uncommitted work-in-progress
present in the working tree throughout this plan's execution (`ArrowEitherAcceptanceTest.kt`,
`ArrowExtensionFunctionAcceptanceTest.kt`, `Scala3TypeMapping.kt`, `Scala3TypeMappingTest.kt` modified; a new
`FunctionTypeAcceptanceTest.kt` untracked) — none of these files are in this plan's `files_modified` list or
touched by any of its three tasks. This matches the project's previously-documented "concurrent gradle build
hazard" (see `STATE.md`'s 08-08/08-10 entries). Logged to
`.planning/phases/09-configurable-scala-kotlin-versions/deferred-items.md`; not fixed here.

## Self-Check: PASSED

- FOUND: `printResolvedVersions` task in `build.gradle.kts`
- FOUND: generated-matrix `fromJson(needs.matrix.outputs.scala3-versions)` in `.github/workflows/ci.yml`
- FOUND: `kettleScalaLtsVersion` reference in `docs/tasty-version-target.md`
- FOUND: `.planning/phases/09-configurable-scala-kotlin-versions/deferred-items.md`
- FOUND: commits `27c9918`, `2ca84ef`, `ef0ae06` in git history
