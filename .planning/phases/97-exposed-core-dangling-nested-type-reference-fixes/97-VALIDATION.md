---
phase: 97
slug: exposed-core-dangling-nested-type-reference-fixes
status: blocked
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-22
---

# Phase 97 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; kctfork in-process kotlinc for synthetic mapper/metadata-frontend fixtures; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the exposed-core real-library proof |
| **Config file** | None dedicated; `configureKettlePluginTest()` in `kettle-compiler-plugin/build.gradle.kts:293`; the `exposedCoreProbe` configuration in `kettle-testkit/build.gradle.kts:969-970,1103-1104` |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*" --tests "*NestedClass*" --rerun` (Fix 1) / `./gradlew :kettle-mapper:test --tests "*NestedClass*" --tests "*Visibility*" --rerun` (Fix 2) / `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` (both, real-jar proof) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: a few minutes each. Full suite: comparable to Phase 95/96's measured ~15 minutes. |

---

## Sampling Rate

- **After every task commit:** Run the quick run command for the fix the task touches.
- **After every plan wave:** Run both quick commands, plus `:kettle-mapper:test` in full.
- **Before `/gsd:verify-work`:** Full suite (fresh/cache-cleared `~/.kettle/consumer-cache`) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 97-01-xx | 01 | 0 | EXPOSED-01 | unit | `./gradlew :kettle-mapper:test --tests "*NestedTypeReferenceRefusalAcceptanceTest*"` | ✅ | ✅ green |
| 97-02-xx | 02 | 0 | EXPOSED-02 | unit | `./gradlew :kettle-mapper:test --tests "*InternalNestedInterfaceAcceptanceTest*"` | ✅ | ✅ green |
| 97-04-xx | 04 | 3 | EXPOSED-01 | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (flipped to value assertions) | ✅ green |
| 97-04-xx | 04 | 3 | EXPOSED-02 | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (flipped to value assertions) | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; this table mirrors 97-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps" sections.)*

---

## Wave 0 Requirements

- [x] New `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (`NestedTypeReferenceRefusalAcceptanceTest.kt`) — Fix 1's RED-first contract: a same-class synthetic fixture with a refused nested enum referenced by one sibling function's parameter; asserts the whole referencing function is refused while an unrelated sibling function stays mapped. Landed RED in 97-01, GREEN since 97-03.
- [x] New `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (`InternalNestedInterfaceAcceptanceTest.kt`) — Fix 2's RED-first contract: an internal nested interface implemented by a public sibling class maps cleanly (positive case); an internal nested `object` stays excluded (negative control, mirroring `Op.NULL`). Landed RED in 97-02, GREEN since 97-03.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Scope Decision

Out-of-scope items measured by `97-RESEARCH.md` and deliberately not touched by this phase's fixes, each
disclosed in `docs/FEATURE_PARITY.md`'s "Known gaps" section:

- `ForUpdateOption`'s sealed hierarchy with unemittable nested children — a different "nested type inside a
  class body" shape, unmeasured carrier, not this phase's scope.
- The delegated-property DSL (`var name by Users.name`) — requires `exposed-dao`/a live transaction,
  explicitly out of scope per Phase 90's own evidence file.
- The remaining `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations with no other live carrier — Fix 1
  is general but has nothing else to fix within this phase's own smoke surface; a future real-library sweep
  finding a second carrier would be a generality confirmation, not new scope.
- `REIFIED_TYPE_PARAMETER`/`BOUNDS-02` residuals already present in exposed-core's own `mapperUnsupported`
  list — pre-existing, already out of this milestone's scope per `REQUIREMENTS.md`.

## Gate Verdict — BLOCKED, not closed

`97-GATE-EVIDENCE.md`'s fresh, cache-cleared full-suite gate reads `PHASE97-GATE: FAIL`: two confirmed
regressions (`SealedHierarchyAcceptanceTest`, `Http4kConsumerProofTest`), neither reproducing on the
pre-phase base, both traced to `KotlinToScala3Mapper.kt`'s widened `nestedDecls` visibility filter (97-03's
Fix 2). Every row in the Per-Task Verification Map above — the phase's own literal EXPOSED-01/EXPOSED-02
scope (SC1/SC2/SC3/SC5 against the real `exposed-core:1.6.0` jar) — is green; the regressions are outside
this phase's own measured call shapes but inside the same production function this phase's fix touches, so
the phase cannot close on a red blanket gate per `kettle-gsd-phase-workflow`'s own rule ("a red blanket gate
does not block a tick when every success criterion passes and each gate failure reproduces on the pre-phase
commit" — these two do NOT reproduce on the pre-phase commit, so that exception does not apply).

Per the closing plan's own explicit instruction for this case, EXPOSED-01/EXPOSED-02 stay `Pending` in
`REQUIREMENTS.md` (unticked by this plan), and ROADMAP.md's Phase 97 checkboxes/Progress row and STATE.md's
"complete" framing are likewise NOT written by this plan — a dedicated fix plan for the two regressions
(and a re-run gate) must land first.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** NOT approved — blocked 2026-10-22 on two confirmed regressions (see "Gate Verdict" above);
`97-GATE-EVIDENCE.md` is the primary evidence. The phase's own literal success criteria are measured green;
closure is blocked only by the out-of-scope regression this phase's fix caused elsewhere, which must be
fixed and re-gated before approval.
