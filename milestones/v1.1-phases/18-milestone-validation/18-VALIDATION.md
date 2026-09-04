---
phase: 18
slug: milestone-validation
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-04
---

# Phase 18 — Validation Strategy

Derived from `18-RESEARCH.md` § Validation Architecture.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) via Gradle across 6 modules (existing suite, unchanged) + the showcase's own `scala-cli run` exit code (Main.scala `assert(...)` calls — not JUnit) |
| **Config file** | none — standard per-module Gradle `test` tasks; matrix leg via `-PscalaTestVersion` |
| **Quick run** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Test>' -PscalaTestVersion=3.8.4` (single class, fast leg, if any test-level guard is touched) |
| **Full suite** | `./gradlew build --continue -PscalaTestVersion=<3.3.8\|3.8.4>` — run on BOTH legs, sequentially, by the phase-gate plan |
| **Showcase check** | `cd examples/feature-showcase && ./run.sh` (3.3.8 leg) + `scala-cli run scala-consumer/Main.scala --scala 3.8.4` (3.8.4 leg); same pattern for `examples/arrow-showcase` |
| **Estimated runtime** | ~8-12 min per full-gate leg (extrapolated from Phase 16/17 gate-evidence); showcase runs ~1-2 min each |

Phase 18 adds NO new JUnit test classes in the ordinary sense. Its "tests" are (a) the showcase's own
`assert(...)` calls verified by `scala-cli run` exit code, and (b) the EXISTING acceptance-test suite
(Phases 12-17) re-run on the 3.3.8 leg for the first time this milestone.

## Sampling Rate

- **After every task commit** (showcase-extension plan): `scala-cli run scala-consumer/Main.scala` locally
  (no full Gradle rebuild needed unless `kotlin-lib` sources changed — re-run `run.sh` step 2 if so).
- **After every plan wave**: the showcase-extension plan touches only `examples/**` (no Gradle-tested
  module code) — verified by the showcase run itself, not a module test re-run. The CI-wiring plan touches
  only `.github/workflows/ci.yml` — `scala-cli` commands are dry-run locally; the real check is a CI run.
- **Phase gate (dedicated gate/evidence plan)**: the full both-legs gate — `./gradlew build --continue` on
  BOTH legs sequentially, the full mandatory regression guard on BOTH legs (`--rerun`, byte-checked), both
  showcases rebuilt on both consumer legs — is THE phase-close verification, batched here per the
  milestone's own locked "both-legs gate at Phase 18" decision (STATE.md).
- **Max feedback latency:** ~12 min (one full-gate leg run).

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 18-01-* | 01 | 1 | VALID-01 | integration (showcase) | `scala-cli run examples/feature-showcase/scala-consumer/Main.scala` (assert exit code) | ❌ Wave 0 — new `.kt` fixtures + `Main.scala` assertions | ⬜ pending |
| 18-02-* | 02 | 2 | VALID-01 (CI) | CI workflow | GitHub Actions `build` job, matrixed `scala-cli run ... --scala ${{ matrix.scala3-version }}` | ❌ Wave 0 — `.github/workflows/ci.yml` needs a `scala-cli` setup step + showcase-run steps | ⬜ pending |
| 18-03-* | 03 | 3 | VALID-01 (both-legs gate) | integration (JUnit, both legs) | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `3.8.4`; full regression guard `--rerun`; both showcases rebuilt both legs | ✅ all tests exist | ⬜ pending |
| 18-04-* | 04 | 4 (last) | VALID-01 | bookkeeping | tick VALID-01 + finalize REQUIREMENTS.md/FEATURE-PARITY.md/STATE.md/ROADMAP.md | ✅ n/a (docs) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

## Wave 0 Requirements

- [ ] `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/ValueClasses.kt` (new) — VALCLASS-01/02 fixtures
- [ ] `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/TypeAliases.kt` (new) — TYPEALIAS-01/02 fixtures
- [ ] `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InterfaceDelegation.kt` (new, or extend `Delegated.kt`) — DELEG-01 fixture
- [ ] `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/InnerClasses.kt` (new) — INNER-01 fixture
- [ ] `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Defaults.kt` (extend) — DEFARG-01/02/03 gaps
- [ ] `examples/feature-showcase/scala-consumer/Main.scala` (extend) — assertion-bearing consumer additions for all 9 constructs; remove the stale GENINFER-02 workaround (lines 56-59)
- [ ] `.github/workflows/ci.yml` (extend) — `scala-cli` setup step (e.g. `VirtusLab/scala-cli-setup@main`) + matrixed showcase-run steps for both showcases
- [ ] Framework install: none — JUnit 5/Gradle/scala-cli already used elsewhere; only the CI image needs `scala-cli` added

## Manual-Only Verifications

None — every behavior is either a `scala-cli run` exit-code assertion, an existing JUnit rung-3 acceptance
test re-run on both legs, or a CI workflow step whose real verification is a CI run (not locally
reproducible in full, but every command is dry-runnable locally first).

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 12 min (single full-gate leg — the largest unit of feedback in this phase)
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-04 (orchestrator — derived from 18-RESEARCH.md § Validation Architecture)
