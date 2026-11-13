---
phase: 134
slug: closing-disclosure-full-collision-check-blanket-gate
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-09
---

# Phase 134 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. `nyquist_compliant`,
> `wave_0_complete` and `Approval` are flipped only by the closing plan (134-04) after the gate evidence passes.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (JUnit 5) via Gradle, `kettle-testkit` module; the blanket gate runs the whole repo's mixed suites |
| **Config file** | `kettle-testkit/build.gradle.kts` (nine probe configurations and `tasks.test` system properties); `gradle.properties` (single Scala leg 3.9.0) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Community2AllEightCollisionTest' --rerun --console=plain` (in an own detached worktree only) |
| **Full suite command** | `./gradlew build --continue --console=plain` (the ONE reserved blanket gate, run once, in 134-03) |
| **Estimated runtime** | quick: minutes; full: 50-60 min |

---

## Sampling Rate

- **After every task commit:** the task's own targeted command (grep audit for docs tasks, single-class Gradle run for test tasks); `git diff --cached --name-only` equals the intended list.
- **After every plan wave:** wave 1 (134-01 docs, 134-02 tests) validated separately; wave 2 (134-03) starts only after 134-02's test is green and committed; wave 3 (134-04) only after `BLANKET-GATE:` is written.
- **Before verification:** `PHASE134-GATE:` in `134-GATE-EVIDENCE.md` reads PASS with five sections present (Disclosure, Collision, Blanket, Zero engine fix, Gap pool).
- **Max feedback latency:** the blanket gate (50-60 min); everything else under about 25 min.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 134-01-01 | 01 | 1 | COMMUNITY2-10 (SC1) | T-134-02 | counts sourced from committed evidence | grep audit | `grep -c 'Disclosure re-confirmation' 134-EVIDENCE-disclosure.md` | ✅ | ✅ green |
| 134-01-02 | 01 | 1 | COMMUNITY2-10 (SC1) | T-134-01 | FEATURE_PARITY committed without foreign hunks | grep audit | `for t in 'Ktor.s server routing' 'MockK.s headline' 'clikt.s .by argument' 'arrow-fx-coroutines. .parZip' 'Okio.s primitive' 'SQLDelight.s generic' 'kotest-assertions-core.s reified' 'SUSPEND-02' 'SEALED-01'; do git show HEAD:docs/FEATURE_PARITY.md \| grep -cE "$t"; done` (each >= 1) | ✅ | ✅ green |
| 134-02-01 | 02 | 1 | COMMUNITY2-10 (SC2) | T-134-04 | headline keys filtered; derived-vs-sibling duplicates empty | integration (JUnit) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Community2AllEightCollisionTest' --rerun --console=plain` | ✅ | ✅ green |
| 134-02-02 | 02 | 1 | COMMUNITY2-10 (SC2, D-06) | T-134-05 | kotlinx-io gate non-vacuous | integration | `./gradlew :kettle-testkit:test --tests '*KotlinxIoCoreRealLibraryConsumerProofTest' --rerun` (4/4) + one negative control | ✅ | ✅ green |
| 134-02-03 | 02 | 1 | regression guard | -- | wave tests unchanged and green | integration | `./gradlew :kettle-testkit:test --tests '*Wave1CollisionTest' --tests '*KotestOkioSqldelightKotlinxIoCollisionTest' --rerun` | ✅ | ✅ green |
| 134-03-01 | 03 | 2 | COMMUNITY2-10 (SC3) | T-134-07 | baseline frozen with full names | gate (base worktree) | nine-class `:kettle-testkit:test --rerun` at P134_BASE; extract F_base with python3 -I | ✅ | ✅ green |
| 134-03-02 | 03 | 2 | COMMUNITY2-10 (SC3) | T-134-06 | zero regression vs F_base | gate | `./gradlew build --continue --console=plain` in p134-head; `grep -n '^BUILD'`; F_head vs F_base | ✅ | ✅ green |
| 134-04-01 | 04 | 3 | COMMUNITY2-10 (SC4) | T-134-11 | no engine src/main change in Thread A | git | two-pass path-keyed command from 134-RESEARCH.md (BASE a0b8c9b7) | n/a | ✅ green |
| 134-04-02 | 04 | 3 | COMMUNITY2-10 | T-134-09/10 | ticks only after PASS | grep | `grep -n 'COMMUNITY2-10' .planning/REQUIREMENTS.md` | ✅ | ✅ green |

*Status: ✅ green · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Community2AllEightCollisionTest.kt` (SC2)
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CollisionClasspathHelpers.kt` (distinctly named internal helpers)
- [x] Frozen baseline (widened in 134-03 to every module of the full build, 170 failures at `664e2eea`, full `classname#name` + 160-char message prefix) in `134-EVIDENCE-gate.md` (SC3)
- [x] No framework install needed.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| PARTIAL-library tick convention (COMMUNITY2-05/07/08 ticked `[x]` as "Complete (measured PARTIAL)" although 132-05-PLAN said tick only FULL PASS) | COMMUNITY2-10 | A product decision, not testable | Surfaced to the user in the 134-03 and 134-04 SUMMARYs as an open decision; unresolved by this phase |

---

## Scope Decision

- Verdicts are single Scala leg (3.9.0); a Scala nightly leg is a separate phase and excluded. "Both Scala 3 matrix legs" is never claimed.
- Disclosure only: zero engine `src/main` change in Thread A; the 10 known `:kettle-testkit:test` failures stay unfixed (fix deferred to the last project phase) and form the frozen baseline.
- The older 8 proof tests with the vacuous `declarationNameOf(render())` pattern are recorded, not swept.
- v0.21 is not closed by this phase; Phases 136 and 138-143 remain.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] `nyquist_compliant: true` set in frontmatter (by 134-04 only)

**Approval:** approved 2026-11-10 (PHASE134-GATE: PASS, 134-GATE-EVIDENCE.md)
