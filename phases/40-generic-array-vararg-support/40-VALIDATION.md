---
phase: 40
slug: generic-array-vararg-support
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-16
---

# Phase 40 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Gradle `test` task, `useJUnitPlatform()` — already configured project-wide |
| **Config file** | `build.gradle.kts` (root) + per-module `build.gradle.kts` (`libs.junit.jupiter`, `libs.junit.platform.launcher`) |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` |
| **Full suite command** | `./gradlew check` |
| **Estimated runtime** | Quick: <10s. Full: this project's established full-blanket-gate run (historically tens of minutes; see prior phases' evidence files) |

---

## Sampling Rate

- **After every task commit:** Run the targeted unit test (`Scala3TypeMappingTest`) plus, once it exists, the synthetic vararg e2e fixture — both fast.
- **After every plan wave:** Run `Http4kConsumerProofTest`'s full class (real http4k derive, real scalac, real JVM execution — already `@Timeout`-guarded at 20 minutes per real-library test per this file's existing convention).
- **Before `/gsd:verify-work`:** Full `./gradlew check` on both Scala 3 matrix legs (default + LTS floor, per Phase 37/38 closing-plan precedent) — unless explicitly deferred per direct user instruction and disclosed in `deferred-items.md`, mirroring Phase 39's own precedent.
- **Max feedback latency:** ~10s for the fast loop; minutes for the real-library loop (unavoidable — real `scalac` compiles and real JVM execution are load-bearing evidence for this phase's SC1-4, not optional).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 40-00-spike | TBD | 0 | VARARG-01 (Open Question 1) | e2e (synthetic spike) | new minimal vararg fixture: derive → compile → `javap` caller → execute | ❌ W0 | ⬜ pending |
| 40-XX | TBD | TBD | VARARG-01 | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` | ❌ W0 — existing pinning test must flip from negative to positive assertion | ⬜ pending |
| 40-XX | TBD | TBD | VARARG-01 (SC1) | e2e (real library) | new test method on `Http4kConsumerProofTest.kt` — real `routes(vararg RoutingHttpHandler)` via real Scala `T*` syntax | ❌ new method, existing file | ⬜ pending |
| 40-XX | TBD | TBD | VARARG-01 (SC2) | e2e (real library) | new test method on `Http4kConsumerProofTest.kt` — real `routes(vararg Pair<Method, HttpHandler>)` via real Scala `T*` syntax | ❌ new method, existing file | ⬜ pending |
| 40-XX | TBD | TBD | VARARG-01 (SC3) | e2e (real library, both matrix legs) | same tests as SC1/SC2, run on both Scala 3 matrix legs | ❌ | ⬜ pending |
| 40-XX | TBD | TBD | VARARG-01 (SC4) | regression | `Http4kConsumerProofTest`'s existing assertions (`previouslyEnclosingBoundRefused` set, prior passing probes) re-run green | ✅ existing test, must stay green | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Task IDs are TBD until the planner assigns real plan/task numbers — this table's rows are the requirement→test mapping the planner must preserve, not final IDs.*

---

## Wave 0 Requirements

- [ ] A minimal synthetic Kotlin vararg fixture (concrete element type, e.g. `fun echo(vararg s: String): Int`) plus its own derive → compile → `javap`-the-caller → execute spike — resolves Open Question 1 (does dotc erase a `T*` call against a TASTY-only `<repeated>[T]` symbol to a raw array or a `Seq`?) BEFORE the rest of the plan's tasks are finalized. This gates the whole phase's technical approach.
- [ ] `Scala3TypeMappingTest`'s existing pinning test (`generic kotlin Array is deliberately NOT primitive-array-mapped`) needs updating once the generalized mapping lands — it currently asserts the OLD (broken) behavior and must become a positive assertion instead.
- [ ] New test method(s) on `Http4kConsumerProofTest.kt` for SC1/SC2's own real-library `T*` call syntax (none exist today — only the non-vararg workaround is currently tested/documented there).
- [ ] Framework install: none — JUnit 5/Gradle already fully configured project-wide.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit, synthetic e2e spike, and real-library e2e against http4k on both Scala 3 matrix legs).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (spike, pinning-test flip, new e2e test methods)
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s fast loop / minutes for real-library loop (irreducible, load-bearing)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
