---
phase: 133
slug: sweep-wave-2-io-structural-dsl-cluster
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-08
---

# Phase 133 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Drafted at plan-phase time, before
> any planner or plan-checker has run. `nyquist_compliant`/`wave_0_complete`/`Approval` are left false/pending
> here — only the plan checker and the closing plan may flip them, per `kettle-gsd-phase-workflow`'s
> self-approval rule.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle's `kettle-testkit` module |
| **Config file** | `kettle-testkit/build.gradle.kts` — all 4 probes (`kotestAssertionsCoreProbe`, `okioProbe`, `sqldelightRuntimeProbe`, `kotlinxIoCoreProbe`) and their system properties already committed in `79b96e15` (Phase 131); no edit expected from this phase's plans |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.<Lib>RealLibraryConsumerProofTest'` (swap class name per library) |
| **Full suite command** | `./gradlew :kettle-testkit:test` |
| **Estimated runtime** | ~20-40s per targeted class; the module's full suite is longer (shared with every other already-landed sweep test) |

---

## Sampling Rate

- **After every task/plan commit:** the single-library quick-run command above for whichever library that plan's work touches.
- **After the wave-1 hand-backs are verified:** `./gradlew :kettle-testkit:test` (full `kettle-testkit` module suite), never the whole monorepo `./gradlew build`.
- **Before phase close:** full `:kettle-testkit:test` green, or every red case an explicitly disclosed, taxonomy-classified PARTIAL/BLOCKED verdict in `{PHASE}-GATE-EVIDENCE.md` — never an unexplained red.
- **Max feedback latency:** well under 60s per targeted class.

---

## Per-Task Verification Map

Plan numbering below is the plan-phase orchestrator's own expected shape (to be confirmed/adjusted by the
planner and plan-checker): one wave-1 plan per library (disjoint new test files, parallelizable), one wave-2
closing plan for the cross-library collision check and bookkeeping.

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 133-01 | 01 | 1 | COMMUNITY2-03 (Kotest) | smoke (real derive+compile+JVM execute) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotestAssertionsCoreRealLibraryConsumerProofTest'` | ✅ exists | ✅ green |
| 133-02 | 02 | 1 | COMMUNITY2-05 (Okio) | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.OkioRealLibraryConsumerProofTest'` | ✅ exists | ✅ green |
| 133-03 | 03 | 1 | COMMUNITY2-07 (SQLDelight) | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.SqldelightRuntimeRealLibraryConsumerProofTest'` | ✅ exists | ✅ green |
| 133-04 | 04 | 1 | COMMUNITY2-09 (kotlinx-io) | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotlinxIoCoreRealLibraryConsumerProofTest'` | ✅ exists | ✅ green |
| 133-05 | 05 | 2 | COMMUNITY2-03/05/07/09 (closing: collision check + docs + bookkeeping) | integration + gate | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.*CollisionTest'` + full `:kettle-testkit:test` | ✅ exists | ✅ green (own tests; the module gate shows 10 failures in other classes, all reproduced on the phase base) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

All 4 library smoke-test files are brand new (confirmed by Glob against `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` during research — no existing file is named for Kotest/Okio/SQLDelight/kotlinx-io). No pre-existing test reaches any of these 4 probes today, so every wave-1 plan starts its own file from a RED (file does not exist) state and lands it GREEN (or an honestly disclosed PARTIAL/BLOCKED per the locked 4-way taxonomy) before that plan's own commit. The wave-2 closing plan's cross-library collision test is likewise new (no existing collision test covers this wave's 4 package roots: `io.kotest.*`, `okio.*`, `app.cash.sqldelight.*`, `kotlinx.io.*`).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| SQLDelight's `SqlDriver`/`SqlCursor` consumer-implements-interface direction either works or is cleanly disclosed as a specific, named PARTIAL/BLOCKED call site (never left as an unexplained red) | COMMUNITY2-07 | Research flagged this as a never-before-exercised harness direction with no existing automated regression to model it on | The owning plan's own executor measures it directly (attempt the stub, read the real `scalac -Werror` and JVM output) and records the taxonomy category in `133-EVIDENCE-sqldelight-runtime.md`; the plan checker confirms the plan's task includes this measurement step, not just an assumption of success |
| Cross-library package-namespace collision (ROADMAP success criterion 5) | COMMUNITY2-03/05/07/09 | Structural property across 4 derived jars loaded together, not a single-library runtime assertion | The closing plan's collision test loads all 4 derived jars (optionally alongside Phase 132's own 4, if that check is not deferred whole to Phase 134) on one classpath and asserts zero Dotty "Toplevel definition ... defined in ... and also in ..." diagnostic and zero duplicate `.class`/`.tasty` entry path, mirroring `AllLibrariesCollisionTest.kt`'s own two checks |

---

## Scope Decision

- The collision check is scoped to this wave's own four libraries (Kotest, Okio, SQLDelight, kotlinx-io). The eight-library cross-wave check combining the neighbouring wave's libraries belongs to the closing phase.
- Kotest: only the matcher DSL is derived and probed; `Spec`-class hierarchies (JUnit5 `TestEngine` discovery) are excluded because they do not fit the oracle's call pattern.
- SQLDelight: DSL construction only; no live database, JDBC or native driver, and no Gradle codegen plugin.
- SQLDelight's measured PARTIAL (generic `QueryResult.Value` refused; a Scala `QueryResult` fails with `$init$` `NoSuchMethodError`; interface vararg `notifyListeners` fails with `NoSuchMethodError`; `addListener`/`removeListener` refused for a non-last vararg) is the correct, honest outcome of this phase, disclosed in the feature-parity doc, not a defect to chase. No engine fix was made.
- Okio's PARTIAL (primitive-vararg `ByteString.of` refused) is likewise disclosed, not fixed.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-09
