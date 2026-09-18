---
phase: 45
slug: test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-18
---

# Phase 45 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4 (Gradle's `useJUnitPlatform()`) |
| **Config file** | None — all JUnit config lives in per-module `tasks.test { systemProperty(...) }` blocks (no `junit-platform.properties` file exists or is being introduced) |
| **Quick run command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test` (JUnit5-parallel scope) / `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks` (flake-repro scope) |
| **Full suite command** | `scripts/blanket-gate.sh` (Phase 44's real, committed gate — one `./gradlew check --rerun-tasks` per Scala leg) |
| **Estimated runtime** | Quick scopes: minutes each. Full gate: ~1-2h (per Phase 44's measured baseline). |

---

## Sampling Rate

- **After every task commit:** the specific module/scope command for whichever requirement that task addresses (e.g. after the `DerivedTastyLoadSweep` refactor, run `:kettle-tasty-emitter:test :kettle-testkit:test` at least twice before moving on).
- **After every plan wave:** the N-run repeat-execution checks for SPEED-03/SPEED-04, plus a real `--configuration-cache` round-trip for SPEED-05.
- **Before `/gsd:verify-work`:** `scripts/blanket-gate.sh` (both Scala legs) with `--configuration-cache` added to `KETTLE_GATE_GRADLE_ARGS` for at least one phase-gate run — SC3's own wording ("the project's real Gradle invocations") is most convincingly proven by the same command the project actually uses for its real gate, not a synthetic single-task smoke test alone.
- **Max feedback latency:** minutes per task-level check; the full-gate check is phase-gate-only, not per-task.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 45-01-01 | 01 | 1 | SPEED-03 | integration (real Gradle + real dotc reflection) | `for i in $(seq 1 N); do ./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks \|\| break; done` | ✅ — `DerivedTastyLoadSweep.kt`/`TargetNameSpikeTest.kt` already exist | ⬜ pending |
| 45-02-01 | 02 | 2 | SPEED-04 | mechanical config-diff + real timed runs | `git diff --stat -- '*/build.gradle.kts'` (confirms exactly the 3 safe modules touched) + `time ./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test --rerun-tasks` (before/after) + N-run repeat loop | ✅ — no new test files, only `build.gradle.kts` edits + timed/repeated real run | ⬜ pending |
| 45-03-01 | 03 | 3 | SPEED-05 | smoke / real Gradle invocation | `./gradlew --configuration-cache check` then `./gradlew --configuration-cache check` again, grepping for `Reusing configuration cache.` and a `0 problems` count in the configuration-cache report | ✅ — the configuration-cache-report.html Gradle itself generates IS the evidence artifact | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*(Exact task IDs above are illustrative pending the planner's actual plan/task numbering — the requirement→check mapping is what's load-bearing here.)*

---

## Wave 0 Requirements

None — every SC-required behavior is proven by real Gradle invocations against existing test files and existing build scripts; no new test source files or fixtures are needed for this phase. The "test infrastructure" work IS the phase's own implementation (the `DerivedTastyLoadSweep` refactor, the `systemProperty` additions, and the `gradle.properties`/`build.gradle.kts` configuration-cache fixes).

*Existing infrastructure covers all phase requirements.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real Gradle command output, greppable log lines, and the configuration-cache-report.html Gradle itself generates).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify (real Gradle command + grep/diff check) — no Wave 0 dependencies needed
- [x] Sampling continuity: no 3 consecutive tasks without automated verify — every task maps to a real command
- [x] Wave 0 covers all MISSING references — none exist; existing infrastructure is sufficient
- [x] No watch-mode flags — all commands are one-shot Gradle invocations
- [x] Feedback latency < a few minutes for per-task checks; full-gate check is phase-gate-only by design
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
