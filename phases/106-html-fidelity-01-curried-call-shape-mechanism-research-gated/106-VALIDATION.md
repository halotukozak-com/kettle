---
phase: 106
slug: html-fidelity-01-curried-call-shape-mechanism-research-gated
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-25
---

# Phase 106 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Gradle `test` task per module) |
| **Config file** | none — standard Gradle Kotlin JVM test setup, per-module `build.gradle.kts` |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | ~20s (unit) + ~5 min (full 7-module suite, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun` (the two
  modules either candidate mechanism touches)
- **After every plan wave:** full 7-module suite, cache-cleared (`rm -rf ~/.kettle/consumer-cache` first)
- **Before `/gsd:verify-work`:** full suite green (or every deviation individually attributed, per this
  project's own `*-GATE-EVIDENCE.md` convention)
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

> Superseded by planning-time measurement (2026-10-25): the research-transcribed map assumed a
> two-plan structure and an unfixable `html` collision. The map below follows the four real plans (see the
> dated note at the top of `106-RESEARCH.md`; plan objectives, not the research file, are authoritative).

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 106-01-01 | 01 | 1 | HTMLDSL-04 | mapper unit (RED-first trailing-block overloads + controls) | `./gradlew :kettle-mapper:test --tests "*DefaultArgumentMappingTest*" --rerun` | ✅ extended | ⬜ pending |
| 106-01-02 | 01 | 1 | HTMLDSL-04 | whole-jar gate (RED-first block-only host methods; FIDELITY-01 count stays 2) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ extended | ⬜ pending |
| 106-02-01 | 02 | 1 | HTMLDSL-04 | synthetic plain-kotlinc fixture + consumer folder (RED-first generality probe) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (folder `trailing-block-omitted-leading-defaults`) | ❌ W1 creates | ⬜ pending |
| 106-02-02 | 02 | 1 | HTMLDSL-04 | kotlinx-html consumer folders (RED-first SC2 nested bare chain; lone-null ambiguity pin) | same runner, folders `kotlinx-html-nested-bare-block-chain`, `kotlinx-html-lone-null-leading-default` | ❌ W1 creates | ⬜ pending |
| 106-03-01 | 03 | 2 | HTMLDSL-04 | mapper fix GREEN, zero assertion edits, stash re-proof | `./gradlew :kettle-mapper:test --rerun` | ✅ | ⬜ pending |
| 106-03-02 | 03 | 2 | HTMLDSL-04 | tripwire flips + new folders GREEN on the real jar and a real JVM | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` and `--tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ | ⬜ pending |
| 106-04-01 | 04 | 3 | HTMLDSL-04 (SC1, SC4) | fresh cache-cleared module gate + base-vs-HEAD reach diff | per-module `./gradlew :<module>:test --rerun --continue` (9 tasks) | ✅ | ⬜ pending |
| 106-04-02 | 04 | 3 | HTMLDSL-04 (SC3, SC5) | disclosure docs + bookkeeping | `git show HEAD:docs/FEATURE_PARITY.md \| grep -cF "div(classes = null)"` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/src/trailingBlockFixture/` source set plus three new consumer folders, created RED-first by
  106-02 (wave 1); no new framework or harness wiring beyond the standard probe-jar wiring.

Research originally said: None — every test file this phase needs already exists (`ConsumerFixtureFactoryTest`,
`KotlinxHtmlRealLibraryConsumerProofTest`, the three tripwire fixtures, the full `*ProofTest*` sweep). The
plan adds new fixture folders/assertions as needed (RED-first for the tripwire-flip tests, since they target
unmodified-today behavior) but needs no new framework or harness wiring.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + consumer-fixture + whole-jar-gate
integration).*

---

## Validation Sign-Off

- [ ] All tasks have an automated verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (none expected)
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending — research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`; the
planner must confirm/correct the Per-Task map above against its own real plan structure (and its own
fix/narrow/disclose verdict) before this is marked `nyquist_compliant: true`.
