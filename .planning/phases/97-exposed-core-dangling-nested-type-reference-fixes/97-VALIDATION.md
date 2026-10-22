---
phase: 97
slug: exposed-core-dangling-nested-type-reference-fixes
status: closed
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-22
closed: 2026-10-22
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

## Gate Verdict — PASS, phase closed

`97-GATE-EVIDENCE.md`'s first fresh, cache-cleared full-suite gate (97-05) read `PHASE97-GATE: FAIL`: two
confirmed regressions (`SealedHierarchyAcceptanceTest`, `Http4kConsumerProofTest`), neither reproducing on
the pre-phase base, both traced to `KotlinToScala3Mapper.kt`'s widened `nestedDecls` visibility filter
(97-03's Fix 2). 97-06 fixed Regression 1 (a genuine boolean-precedence bug in that filter) and investigated
Regression 2, finding it was never caused by the filter at all: `Http4kConsumerProofTest`'s own premise that
`org.http4k.lens.ParamMeta` is a sealed data-object hierarchy was always false (confirmed via `javap` against
the real jar — `ParamMeta` is an ordinary `open class`), a pre-existing test-oracle defect unmasked, not
introduced, by 97-03's own correct `declarationName`-qualification fix. 97-07 corrected the test (dropping
`ParamMeta` from its assertion's named set) and re-ran the fresh, cache-cleared full-suite gate: `97-
GATE-EVIDENCE.md` (rewritten by 97-07, superseding the FAIL record) now reads `PHASE97-GATE: PASS`. Every row
in the Per-Task Verification Map above — the phase's own literal EXPOSED-01/EXPOSED-02 scope (SC1/SC2/SC3/
SC4/SC5 against the real `exposed-core:1.6.0` jar) — is green; both `SealedHierarchyAcceptanceTest` and
`Http4kConsumerProofTest` are now green too; the only 3 remaining gate failures
(`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`)
reproduce byte-for-byte on the pre-phase base, confirmed via a fresh disposable detached worktree in 97-07 —
the standing, pre-existing baseline cluster already disclosed by every gate since Phase 93.

Per the closing plan's own explicit instruction, EXPOSED-01/EXPOSED-02 are ticked `[x]` in
`REQUIREMENTS.md`, and `ROADMAP.md`'s Phase 97 checkboxes/Progress row and `STATE.md`'s "complete" framing
are written by 97-07.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter
- [x] `PHASE97-GATE: PASS` confirmed in `97-GATE-EVIDENCE.md` (97-07's fresh, cache-cleared re-run)
- [x] EXPOSED-01/EXPOSED-02 ticked in `REQUIREMENTS.md`, traceability rows `Complete`

**Approval:** APPROVED 2026-10-22 — `97-GATE-EVIDENCE.md` (97-07's fresh, cache-cleared re-run) is the
primary evidence: `PHASE97-GATE: PASS`. The phase's own literal success criteria are measured green, the two
regressions 97-05's gate found are both resolved (one genuinely fixed by 97-06, the other reattributed to a
pre-existing test-oracle defect and corrected by 97-07), and only the standing pre-existing baseline cluster
remains red, confirmed non-reproducing-as-new via a disposable detached worktree.
