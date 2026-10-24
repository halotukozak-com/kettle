---
phase: 105
slug: property-function-name-split-resolution-or-disclosure
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-24
---

# Phase 105 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Kotlin), via Gradle |
| **Config file** | `kettle-mapper/build.gradle.kts` (module-level; no separate test-framework config file) |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-testkit:test --rerun` |
| **Estimated runtime** | ~10s (unit) + ~3 min (full module pair, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun`
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-testkit:test --rerun`
- **Before `/gsd:verify-work`:** Full suite green (both modules), plus a fresh `~/.kettle/consumer-cache` clear
  before any consumer-fixture run, if one is added.
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 105-01-01 | 01 | 1 | HTMLDSL-05 | unit (mapper), RED-first | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ✅ `CrossFileToplevelMergeTest.kt` (the "left in place and reported" test is replaced by a positive merge test; four new tests: reverse order, `var`, zero-argument clash both orders, defaulted zero-argument overload) | ⬜ pending |
| 105-01-02 | 01 | 1 | HTMLDSL-05 | consumer fixture (real derive + scalac -Werror + JVM), RED-first | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ❌ Wave 0: new `nameSplitFixture` source set + `consumerFixtures/namesplit-property-function-cross-file-merge/` | ⬜ pending |
| 105-01-03 | 01 | 1 | HTMLDSL-05 | GREEN fix (mapper) + fixture measured value + stash re-proof | `./gradlew :kettle-mapper:test --rerun` then the 105-01-02 command | ✅ after 105-01-01/02 | ⬜ pending |
| 105-02-01 | 02 | 2 | HTMLDSL-05 | fresh gate (9 tasks) + cross-library reach | per-module `./gradlew :<module>:test --rerun --continue` (emitter in a clean worktree) | ✅ | ⬜ pending |
| 105-02-02 | 02 | 2 | HTMLDSL-05 | disclosure + bookkeeping | `grep -n "^PHASE105-GATE: PASS" 105-GATE-EVIDENCE.md` + `git show HEAD:docs/FEATURE_PARITY.md` greps | ✅ (existing FEATURE_PARITY limits bullet and SUPPORT.md row are corrected; research's "no entry exists" was wrong) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner-confirmed 2026-10-25 against 105-01/105-02. Originally transcribed from `105-RESEARCH.md`'s own "Phase Requirements → Test Map" on 2026-10-24; the planner
must confirm/correct this against its own real plan structure before `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [ ] A regression fixture isolating the genuinely-irreconcilable same-arity (both zero-arg) sub-case — the
  existing `CrossFileToplevelMergeTest.kt:197` test only covers the differently-aritied (fixable) shape.
- [ ] The real two-file `nameSplitFixture` (plain kotlinc, package `kettle.namesplit`) and its consumer fixture
  folder -- `coreFixture` is not reusable (`MetadataModuleExtractionTest` pins its file count).
- [ ] Corrected `docs/FEATURE_PARITY.md` limits bullet and `docs/SUPPORT.md` row (both exist today and say the pair
  "still collides"; research's "no entry exists" was wrong), narrowed to the measured zero-argument residual.

*(Framework itself — JUnit 5 via Gradle — is already fully present repo-wide; no new framework install needed.)*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `docs/FEATURE_PARITY.md` disclosure wording accuracy | HTMLDSL-05 | Doc content, not behavior | Read the new/edited bullet, confirm it states the measured narrow boundary ("identical erased zero-arg signature") rather than the old, measurably-wrong blanket "val vs def" claim |

---

## Validation Sign-Off

- [ ] All tasks have an automated verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (same-arity fixture, new doc entry)
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending — research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`; the
planner must confirm/correct the Per-Task map above against its own real plan structure before this is
marked `nyquist_compliant: true`.
