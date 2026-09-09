---
phase: 25-shared-consumer-support-extraction
plan: 03
subsystem: infra
tags: [gradle, kotlin, jar-classification, delegation, phase-close, requirements]

# Dependency graph
requires:
  - phase: 25-shared-consumer-support-extraction
    provides: "KotlinJarClassifier (25-01) + DerivedJarCache (25-02) in the new kettle-consumer-support module"
provides:
  - "KettleDerivedJarTransform delegates classification to dev.kettle.consumer.support.KotlinJarClassifier — its own private carriesKotlinMetadata/indexOfBytes + companion isKotlinRuntimeJar + 5 denylist constants DELETED (no dead duplicate)"
  - "kettle-gradle-plugin depends on kettle-consumer-support (implementation) + publishes it to the test repo"
  - "25-GATE-EVIDENCE.md — quoted per-command evidence for all 4 Phase-25 ROADMAP success criteria + the frozen-boundary proof"
  - "SHARE-01/02/03 Validated in REQUIREMENTS.md (3 Validated / 10 Pending) — the only requirement tick of Phase 25"
affects: [phase-26, phase-27, phase-28, sbt-delivery, mill-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "delegate-then-delete: wire the consumer to the hoisted shared code, then remove the duplicate in the same plan — no lingering dead copy"
    - "reusability-not-adoption: a shared helper's correctness is proven by its own round-trip test, not by forcing every existing consumer to adopt it when they already have a better native mechanism"
key-files:
  created:
    - .planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md
    - .planning/phases/25-shared-consumer-support-extraction/25-03-SUMMARY.md
  modified:
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/StdlibPassThroughTest.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "SC2's 'cache-key logic' half is satisfied by REUSABILITY (proven by SC4's on-disk round-trip), NOT by Gradle adoption — kettle-gradle-plugin deliberately keeps Gradle's own @CacheableTransform cache; there is no extractable duplicated cache-key code in the transform to replace, and wiring DerivedJarCache in would only risk SHARE-03's zero-regression bar for zero benefit"
  - "kettle-gradle-plugin's dependency on kettle-consumer-support is `implementation`, not `api` — no Gradle-side code exposes kettle-consumer-support types on its own public surface"
  - "StdlibPassThroughTest keeps its `import dev.kettle.gradle.consumer.KettleDerivedJarTransform` — the class KDoc still references [KettleDerivedJarTransform]; only the ~5 in-process isKotlinRuntimeJar call sites moved to KotlinJarClassifier"
  - "All bookkeeping (REQUIREMENTS/ROADMAP/STATE) hand-edited directly; gsd-tools NOT invoked at all — its known STATE/ROADMAP corruption bug (hit on every prior v1.2 phase close, errored on state advance-plan in 25-01/25-02) sidestepped entirely"

patterns-established:
  - "phase-close gate-evidence: one section per ROADMAP success criterion with quoted measured output + a boundary section citing the phase-base commit and an empty git diff --stat"

requirements-completed: [SHARE-01, SHARE-02, SHARE-03]

# Metrics
duration: 15min
completed: 2026-09-07
---

# Phase 25 Plan 03: Shared Consumer-Support Extraction — Close Summary

**`KettleDerivedJarTransform` now delegates all Kotlin-jar classification to the hoisted
`dev.kettle.consumer.support.KotlinJarClassifier` with its 91-line private duplicate deleted; the full
`:kettle-gradle-plugin` test suite passes unmodified (30 tests, 0/0 — SHARE-03 zero regression); the
frozen five-module `src/main` boundary is proven byte-unchanged; SHARE-01/02/03 Validated via
`25-GATE-EVIDENCE.md`.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-09-07T06:37:00Z
- **Completed:** 2026-09-07T06:53:00Z
- **Tasks:** 3
- **Files modified:** 8 (2 created, 6 edited)

## Accomplishments

### Task 1 — delegation + duplicate deletion (`b301ddd`)

- `kettle-gradle-plugin/build.gradle.kts`: `implementation(project(":kettle-consumer-support"))` added
  after `:kettle-model`; `:kettle-consumer-support` added to `kettleTestRepoPublishTasks` after
  `:kettle-metadata-frontend` (the functional tests resolve `dev.kettle` artifacts by coordinate).
- `KettleDerivedJarTransform.kt`: `import dev.kettle.consumer.support.KotlinJarClassifier`; the two
  `transform()` guards now call `KotlinJarClassifier.isKotlinRuntimeJar(input)` /
  `.carriesKotlinMetadata(input)`. DELETED: `private fun carriesKotlinMetadata`, `private fun
  indexOfBytes`, and from the `companion object` the `KOTLIN_METADATA_MARKER` val, the
  `KOTLIN_RUNTIME_JAR_NAME_PREFIXES` list, the 3 manifest/module consts, and `internal fun
  isKotlinRuntimeJar` + its KDoc. The `companion object` keeps ONLY `const val CONSUMER_MAIN_CLASS`.
  `import java.util.zip.ZipFile` removed (only the deleted methods used it). File net −91 lines.
  Two inline comments lightly updated to name `KotlinJarClassifier.carriesKotlinMetadata`.
- `StdlibPassThroughTest.kt`: `import dev.kettle.consumer.support.KotlinJarClassifier`; 5 in-process
  `KettleDerivedJarTransform.isKotlinRuntimeJar(...)` → `KotlinJarClassifier.isKotlinRuntimeJar(...)`. The
  load-bearing nested-`GradleRunner` test (real kotlin-stdlib SHA-256 pass-through) untouched.
- `./gradlew :kettle-gradle-plugin:compileKotlin :kettle-gradle-plugin:compileTestKotlin` exits 0. All 7
  acceptance greps pass (`KotlinJarClassifier` ≥3 in transform, residual duplicate code 0,
  `CONSUMER_MAIN_CLASS` 2, `project(":kettle-consumer-support")` 1, `:kettle-consumer-support` 2,
  `KotlinJarClassifier.isKotlinRuntimeJar` in test 5).

### Task 2 — zero-regression + boundary proof + `25-GATE-EVIDENCE.md` (`f27b92d`)

- `./gradlew :kettle-consumer-support:test :kettle-consumer-support:checkConsumerSupportPurity
  --rerun-tasks` — `BUILD SUCCESSFUL`, forced fresh (5 tasks executed). On-disk XML: `KotlinJarClassifierTest`
  11 / `DerivedJarCacheTest` 8 = **19 tests, 0 failures, 0 errors**.
- `./gradlew :kettle-gradle-plugin:test --rerun` — run STRICTLY alone (no concurrent `./gradlew`),
  `BUILD SUCCESSFUL in 8m 11s`. On-disk XML: **10 classes / 30 tests / 0 failures / 0 errors** —
  `ArrowTransformAcceptanceTest`, `ConsumerTransformAcceptanceTest`, `ConsumerTransformCachingTest` (4),
  `ConsumerTransformSanityProbeTest`, `ConsumerTransformSubstitutionControlTest`,
  `ConsumerTransformVerificationTest`, `KettleGradlePluginFunctionalTest` (5), `KettleGradlePluginTest`
  (5), `ScalaConsumerDependencyTest` (5), `StdlibPassThroughTest` (6). This IS the SHARE-03 bar.
- `./gradlew :kettle-consumer:checkConsumerPurity :kettle-metadata-frontend:checkFrontendPurity
  :kettle-model:checkModelPurity :kettle-consumer-support:checkConsumerSupportPurity --rerun-tasks` —
  `BUILD SUCCESSFUL`, all 4 executed and green. (`kettle-gradle-plugin` has no purity gate — it
  legitimately depends on the Gradle API; there is no `checkGradlePluginPurity` task.)
- **Boundary proof:** `git diff --stat 8645f99..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*' 'kettle-metadata-frontend/src/main/*' 'kettle-consumer/src/main/*'` —
  **COMPLETELY EMPTY**. Phase-base commit `8645f997d9fc69a596c867c2ee1d0bdce04938e1` (`8b13bab^`).
- `25-GATE-EVIDENCE.md` written — 260 lines, one section per SC1-SC4 + a Boundary section, 5 `BUILD
  SUCCESSFUL` quotes, `checkConsumerSupportPurity` referenced 4×.

### Task 3 — the only requirement tick of Phase 25 (`c13ad3e`)

- **Pre-tick proof:** `git log --oneline 8645f99..HEAD -- .planning/REQUIREMENTS.md` empty;
  `grep -c 'requirements: \[\]'` on 25-01-PLAN.md + 25-02-PLAN.md = 1 + 1 = 2.
- `REQUIREMENTS.md`: SHARE-01/02/03 `- [ ]` → `- [x]`, each with a `**Validated** — see 25-GATE-EVIDENCE.md
  (SC ...)` prose line; the 3 Traceability rows `Pending` → `Validated`; new Coverage line
  `- Validated: 3 (SHARE-01/02/03) — Pending: 10` under `Unmapped: 0 ✓` (13 total); footer date updated.
  `git diff -U0` mentions no other requirement ID.
- `ROADMAP.md`: Phase 25 checkbox `[ ]` → `[x]` + `COMPLETE 2026-09-07`; milestone bullet → in progress;
  Progress table row repaired to 5 columns `| v1.3 | 3/3 | Complete | 2026-09-07 |`; v1.3 rollup →
  `1/5 phases, 3 plans complete — IN PROGRESS`, `Next: /gsd:plan-phase 26`.
- `STATE.md`: frontmatter `completed_phases: 1`, `completed_plans: 3`, `percent: 100`, `stopped_at` /
  `last_updated` / `last_activity` refreshed; Current Position → "Phase 25 CLOSED; Phase 26 next"; new
  `### Phase 25 close (25-03, 2026-09-07)` section; Performance Metrics + Session Continuity updated; one
  new decision recorded. YAML parses (`completed_phases: 1`).

## Task Commits

1. **Task 1: delegate KettleDerivedJarTransform to shared KotlinJarClassifier** — `b301ddd` (refactor)
2. **Task 2: add 25-GATE-EVIDENCE for SHARE-01/02/03** — `f27b92d` (docs)
3. **Task 3: tick SHARE-01/02/03 + close Phase 25 bookkeeping** — `c13ad3e` (docs)

**Plan metadata:** (final commit) `docs(25-03): complete Shared Consumer-Support Extraction close plan`

## Decisions Made

- **SC2's cache-key half = reusability, not adoption.** `kettle-gradle-plugin` keeps Gradle's own
  `@CacheableTransform` + `PathSensitivity.NONE` + `@Input` cache. There is no duplicated cache-key code in
  the transform to replace (the machinery is Gradle-internal). `DerivedJarCache`'s correctness as a
  genuinely reusable, build-tool-free format is proven by SC4's real on-disk round-trip test. Wiring it
  into the Gradle path would risk SHARE-03 for zero benefit.
- **`implementation`, not `api`**, for the new `kettle-consumer-support` dependency — no Gradle-side type
  is exposed on `kettle-gradle-plugin`'s own public surface.
- **`gsd-tools` deliberately NOT invoked.** Every prior v1.2 phase close and both 25-01/25-02's `state
  advance-plan` calls hit its STATE/ROADMAP corruption bug. All three bookkeeping files hand-edited and
  `git diff -U0`-reviewed instead. No corruption to repair because no tool ran.

## Deviations from Plan

**None — plan executed exactly as written.**

Minor notes (not behavioural deviations):
- The plan's expected `:kettle-gradle-plugin` test-class list mentioned `ArrowGlueFixtureHygieneTest`; that
  class does not live in `kettle-gradle-plugin` (it is a testkit fixture). The 10 classes that DO exist all
  ran and passed. `ScalaConsumerDependencyTest` has 5 `@Test` methods (a raw `grep -c '@Test'` counts 7
  because two doc-comment lines contain the backticked word `@Test`).
- The plan's Task 2 step 3 lists `checkGradlePluginPurity` / `checkFrontendPurity` as maybe-existing; only
  `checkConsumerPurity`, `checkFrontendPurity`, `checkModelPurity`, `checkConsumerSupportPurity` exist — all
  four run and green, matching the plan's "at minimum the last three, plus checkConsumerPurity".

## Issues Encountered

None. The `:kettle-gradle-plugin:test --rerun` run (8m 11s) completed cleanly in one pass — no
`@TempDir` / results-binary teardown flake this time.

## User Setup Required

None.

## Next Phase Readiness

- Phase 25 CLOSED. `kettle-consumer-support` holds the single canonical `KotlinJarClassifier` + the shared
  `DerivedJarCache`, both with real-jar / real-`@TempDir` tests. `KettleDerivedJarTransform` delegates with
  no duplicate left behind. Frozen five-module `src/main` boundary byte-unchanged the whole phase.
- Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock, TSPIKE-01/02) is next and not yet planned. Run
  `/gsd:plan-phase 26`.
- `DerivedJarCache` and `KotlinJarClassifier` are ready for Phases 27 (sbt) and 28 (Mill) to consume
  directly.

## Self-Check: PASSED

- `.planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` — FOUND (260 lines)
- `.planning/phases/25-shared-consumer-support-extraction/25-03-SUMMARY.md` — FOUND
- Commit `b301ddd` — FOUND
- Commit `f27b92d` — FOUND
- Commit `c13ad3e` — FOUND
- `KettleDerivedJarTransform.kt` residual classifier code — grep count 0
- `:kettle-gradle-plugin:test --rerun` — `BUILD SUCCESSFUL in 8m 11s`, 30 tests, 0/0
- Frozen five-module `src/main` — `git diff --stat 8645f99..HEAD` empty
- REQUIREMENTS.md — SHARE-01/02/03 `[x]`, 3 Traceability rows `Validated`, Coverage `Validated: 3 — Pending: 10`
- STATE.md — YAML parses, `completed_phases: 1`

---
*Phase: 25-shared-consumer-support-extraction*
*Completed: 2026-09-07*
