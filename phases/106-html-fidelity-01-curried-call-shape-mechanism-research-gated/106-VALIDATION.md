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

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 106-01-01 | 01 | 1 | HTMLDSL-04 | consumer fixture (Mechanism 1: bare single-block-arg call) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixture `kotlinx-html-generic-receiver-omitted-default-gap`) | ✅ existing (currently `expect=compile-error`) | ⬜ pending |
| 106-01-02 | 01 | 1 | HTMLDSL-04 | consumer fixture (Mechanism 2: explicit-null-plus-braces two-list call) | same runner, fixture `kotlinx-html-nested-body-toplevel-collision` | ✅ existing (currently `expect=compile-error`) | ⬜ pending |
| 106-01-03 | 01 | 1 | HTMLDSL-04 | whole-jar gate (`html`'s own 2-overload collision count) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ existing (`assertEquals(2, htmlDefaultCollisions.size)`) | ⬜ pending |
| 106-02-01 | 02 | 2 | HTMLDSL-04 (SC4) | real-library proof suite, zero regressions | `./gradlew :kettle-testkit:test --tests "*ProofTest*" --rerun` | ✅ existing suite | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Map transcribed from `106-RESEARCH.md`'s own "Phase Requirements → Test Map" on 2026-10-25; the planner
must confirm/correct this against its own real plan structure (and the fix/narrow/disclose verdict it
reaches) before `nyquist_compliant: true`.*

---

## Wave 0 Requirements

None — every test file this phase needs already exists (`ConsumerFixtureFactoryTest`,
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
