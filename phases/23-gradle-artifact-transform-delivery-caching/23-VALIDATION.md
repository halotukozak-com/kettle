---
phase: 23
slug: gradle-artifact-transform-delivery-caching
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-06
---

# Phase 23 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`junit-jupiter` 5.14.4, `junit-platform-launcher` 1.14.4) driven via Gradle's `GradleRunner` (`gradleTestKit()`) for real nested Gradle builds |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts` (`useJUnitPlatform()`, existing) |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "*Consumer*"` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test :kettle-consumer:test` then both Scala matrix legs (`-PscalaTestVersion=3.3.8` then `3.8.4`, strictly sequential) |
| **Estimated runtime** | Nested `GradleRunner` builds are slow (real kotlinc + real scalac + real jar); budget several minutes per acceptance test class per leg |

---

## Sampling Rate

- **After every task commit:** the single new/changed test class's own Gradle invocation
  (`--tests "*ClassName*"`), `--offline` where feasible once dependencies are cached.
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test :kettle-consumer:test`.
- **Phase gate (closing plan):** full suite green, both Scala matrix legs run strictly sequentially
  — this phase's own tests run NESTED `GradleRunner` builds, so the concurrent-Gradle-build hazard
  is doubly important here (never run two plans' Gradle-invoking tests at once).
- **Max feedback latency:** several minutes (nested real-build tests are inherently slower than the
  unit-level quick runs of prior phases — still well under a watch-mode threshold).

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs.*

| Req ID | Behaviour | Test Type | Automated Command | File Exists | Status |
|---|---|---|---|---|---|
| DELIVER-01 | Real Scala 3 Gradle consumer, `dev.kettle.consumer` applied + normal `implementation(...)`, `compileScala` + real JVM execution succeed, both legs, no manual step | integration (`GradleRunner`, nested build) | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransform*Acceptance*"` | ❌ W0 | ⬜ pending |
| DELIVER-01 (mechanism) | Transform actually substitutes (not prepends); loaded class carries `TASTY` attribute | integration | same test class, additional assertion | ❌ W0 | ⬜ pending |
| DELIVER-02 | Second consecutive build: transform not re-run | integration (`GradleRunner`, isolated `withTestKitDir`) | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformCaching*"` | ❌ W0 | ⬜ pending |
| DELIVER-02 | Unchanged dependency does not regenerate; a Kotlin-dep version bump invalidates exactly that one derived jar | integration | same test class | ❌ W0 | ⬜ pending |
| DELIVER-02 | Scala-version parameter bump regenerates every derived jar | integration | same test class | ❌ W0 | ⬜ pending |
| DELIVER-03 | `kettle-consumer` stays headless — no `org.gradle` dependency | unit (classpath-artifact scan, mirrors `checkFrontendPurity`/`checkModelPurity`) | `./gradlew :kettle-consumer:checkConsumerPurity` (new task) | ❌ W0 — task doesn't exist yet | ⬜ pending |
| ROADMAP criterion 4 | Both `compileClasspath` and `runtimeClasspath` substituted; original jar transitively present too, derived wins | integration (dependency-substitution negative control, mirrors `ScalaConsumerDependencyTest`'s `stripTasty`) | same acceptance test class | ❌ W0 | ⬜ pending |
| (supporting, not a named req) | Dependency-verification-enabled consumer build is unaffected by the derived jar | integration | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformVerification*"` | ❌ W0 (recommended permanent regression guard for this phase's own measured Q5 finding) | ⬜ pending |
| regression | 0 `src/main` changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` (except the standing 22-02 pickler-boundary exception, unchanged this phase) | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A consumer-path sample-project fixture (`KettleConsumerSampleProject` or similar, mirroring
  `KettleSampleProject`) — a plain-kotlinc-built (NOT Kettle-built) toy Kotlin jar, a Scala 3
  consumer project applying `dev.kettle.consumer` + `scala { scalaVersion }` +
  `java.toolchain.languageVersion = 21` (measured this phase as required for the 3.8.4 leg).
- [ ] `KettleConsumerGradlePlugin` + `KettleDerivedJarTransform` + `Parameters` — none of this
  production code exists yet (`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` currently
  has only `KettleGradlePlugin.kt`).
- [ ] `kettle-gradle-plugin/build.gradle.kts`'s `kettleTestRepoPublishTasks` list — add
  `:kettle-consumer` (currently absent).
- [ ] A `checkConsumerPurity`-style task on `kettle-consumer/build.gradle.kts` (currently no such
  guard — DELIVER-03's "no `org.gradle` dependency" bar is true by inspection today but not
  enforced by an automated gate).
- [ ] The caching test's isolated Gradle user home helper (`GradleRunner.withTestKitDir`) — not used
  anywhere in this module's existing tests yet; needed so a warm machine cache can't mask a broken
  cache key.
- [ ] A cheap combined sanity probe applying BOTH `scala { scalaVersion }` AND the real
  `kettleDerived` transform in one project (research measured the two mechanisms separately for
  speed; do one combined check early in execution before building the full acceptance suite on
  top of an unverified combination).

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit purity gate + integration/rung-3
acceptance via real nested Gradle builds).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 items above
  enumerate every net-new fixture/plugin/task the planner must schedule before dependent tasks.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags — confirmed.
- [x] Feedback latency: nested-build tests are slower than prior phases' unit quick-runs but still
  bounded and non-interactive; acceptable for this phase's integration-heavy nature.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-06 (derived directly from `23-RESEARCH.md`'s Validation Architecture
section; research confidence HIGH — all 5 open questions resolved by real measurement against this
repo's actual Gradle version, one genuine gotcha found — the 3.8.4-leg toolchain requirement — and
folded into the Wave 0 fixture spec above)
