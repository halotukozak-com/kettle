---
phase: 105
slug: property-function-name-split-resolution-or-disclosure
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 105-01-01 | 01 | 1 | HTMLDSL-05 | unit (mapper), RED-first | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ✅ `CrossFileToplevelMergeTest.kt` (the "left in place and reported" test is replaced by a positive merge test; five new tests: merge, reverse order, `var`, zero-argument clash both orders, defaulted zero-argument overload) | ✅ green |
| 105-01-02 | 01 | 1 | HTMLDSL-05 | consumer fixture (real derive + scalac -Werror + JVM), RED-first | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ✅ `nameSplitFixture` source set + `consumerFixtures/namesplit-property-function-cross-file-merge/` | ✅ green |
| 105-01-03 | 01 | 1 | HTMLDSL-05 | GREEN fix (mapper) + fixture measured value + stash re-proof | `./gradlew :kettle-mapper:test --rerun` then the 105-01-02 command | ✅ after 105-01-01/02, measured `5\|true\|1\|3\|s\|7\|40` | ✅ green |
| 105-02-01 | 02 | 2 | HTMLDSL-05 | fresh gate (9 tasks) + cross-library reach | per-module `./gradlew :<module>:test --rerun --continue` (emitter in a clean worktree) | ✅ 105-GATE-EVIDENCE.md, `PHASE105-GATE: PASS` | ✅ green |
| 105-02-02 | 02 | 2 | HTMLDSL-05 | disclosure + bookkeeping | `grep -n "^PHASE105-GATE: PASS" 105-GATE-EVIDENCE.md` + `git show HEAD:docs/FEATURE_PARITY.md` greps | ✅ FEATURE_PARITY.md limits bullet/table row and SUPPORT.md row both corrected to the measured zero-argument residual | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner-confirmed 2026-10-25 against 105-01/105-02. Originally transcribed from `105-RESEARCH.md`'s own "Phase Requirements → Test Map" on 2026-10-24; the planner
must confirm/correct this against its own real plan structure before `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [x] A regression fixture isolating the genuinely-irreconcilable same-arity (both zero-arg) sub-case — the
  existing `CrossFileToplevelMergeTest.kt:197` test only covered the differently-aritied (fixable) shape;
  105-01 added the zero-argument clash tests (both orders) plus a defaulted-to-zero-arg overload test.
- [x] The real two-file `nameSplitFixture` (plain kotlinc, package `kettle.namesplit`) and its consumer fixture
  folder -- `coreFixture` is not reusable (`MetadataModuleExtractionTest` pins its file count). Shipped in
  105-01, measured end to end against a real `scalac`/JVM run (`5|true|1|3|s|7|40`).
- [x] Corrected `docs/FEATURE_PARITY.md` limits bullet and table row, and `docs/SUPPORT.md` row (all three
  said the pair "still collides"; research's "no entry exists" was wrong), narrowed to the measured
  zero-argument residual by 105-02.

*(Framework itself — JUnit 5 via Gradle — is already fully present repo-wide; no new framework install needed.)*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `docs/FEATURE_PARITY.md` disclosure wording accuracy | HTMLDSL-05 | Doc content, not behavior | Read the new/edited bullet, confirm it states the measured narrow boundary ("identical erased zero-arg signature") rather than the old, measurably-wrong blanket "val vs def" claim |

---

## Scope Decisions

- Zero-argument function overload of a property's name: permanent — identical erased JVM signature `name()`,
  the real Dotty `E120` boundary measured directly; the property is kept and the overload is skipped and
  reported with corrected, located diagnostic text. Measured at real-library scale (`kotlinx-serialization-core`'s
  `EmptySerializersModule`), not only the synthetic fixture.
- Same-file property/function pairing: a single Kotlin file declaring both never reaches the cross-file merge
  pass at all; unmeasured by this phase, not changed.
- Extension-property name matches (`style`/`title`/`form`/`button`/`br` in kotlinx-html): already skipped at
  extraction time, a separate, already-disclosed gap unrelated to this phase's scope.
- Two properties of one name: not producible by valid Kotlin source in the ordinary cross-file shape; stays
  refused, with 105-01's corrected wording naming the real "both getters erase to `name()`" cause.

---

## Validation Sign-Off

- [x] All tasks have an automated verify command or a Wave 0 dependency
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (same-arity fixture, new doc entries)
- [x] No watch-mode flags
- [x] Feedback latency < 240s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-25 — both plans executed, the fresh cache-cleared gate re-confirmed every
success criterion with `PHASE105-GATE: PASS` (`105-GATE-EVIDENCE.md`), and the cross-library reach measurement
confirmed the fix generalizes to two real libraries (`ktor-client-core`'s `SSE`, merged;
`kotlinx-serialization-core`'s `EmptySerializersModule`, narrowed to its genuine zero-argument residual)
beyond the synthetic `nameSplitFixture` control.
