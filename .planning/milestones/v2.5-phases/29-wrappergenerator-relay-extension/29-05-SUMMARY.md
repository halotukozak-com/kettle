---
phase: 29-wrappergenerator-relay-extension
plan: 05
subsystem: test-gate
tags: [kotlin-interop, test-gate, MilestoneGateTest, gap-closure, GATE-01c, regression-guard]

requires:
  - phase: 29-wrappergenerator-relay-extension
    plan: 04
    provides: PostPhaseAvoidableThreshold=28, SkipReason.OperatorName.isAvoidable=false

provides:
  - GATE-01a threshold updated 41 → 28 (post-Phase-29 close-out)
  - GATE-01b OperatorName branch updated assert(<=13) → assertEquals(==0) with reclassification rationale
  - GATE-01c new test: generation-verification assertion for 12 confirmed Phase 29 operator extensions (8 UArray + 4 Arrow cache)
  - pipelineFiles lazy val extended to include wrapperFiles + opaqueOpRelayFiles for complete coverage
  - MilestoneGateTest: 7 tests (was 6), all pass; full plugin suite: 323 tests, 0 failures

affects:
  - Phase 30 (avoidable floor is 23, MilestoneGateTest correctly reflects this post-Phase-29 state)

tech-stack:
  added: []
  patterns:
    - "Gap-closure test update: stale threshold flip + strict-zero upgrade + new file-content assertion"
    - "pipelineFiles augmentation: include wrapperResult.wrapperFiles + opaqueOpRelayResult.files for relay/wrapper content assertions"

key-files:
  created: []
  modified:
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala

key-decisions:
  - "pipelineFiles lazy val extended (Rule 1 auto-fix): plan's interface block claimed relay/wrapper keys were already in pipelineFiles, but generationResult.files only contains _extensions.scala from CodeGenerator; extended to also include wrapperResult.wrapperFiles and opaqueOpRelayResult.files so GATE-01c can assert relay/wrapper file content"
  - "GATE-01c uses for-comprehension with braceless syntax and flatMap for shadow offenders; no new isInstanceOf introduced (all assertions use .contains on string content)"

patterns-established:
  - "Phase close-out gate update: three-part pattern — threshold flip + category strict-zero upgrade + file-content regression guard"

requirements-completed:
  - OPUARR-08
  - OPARROW-04

duration: 5min
completed: 2026-04-29
---

# Phase 29 Plan 05: MilestoneGateTest Gap Closure Summary

**Three surgical changes to MilestoneGateTest close Gap B from 29-VERIFICATION.md: GATE-01a threshold updated to 28, GATE-01b OperatorName branch tightened to strict-zero with reclassification rationale, GATE-01c added to assert actual relay/wrapper file content for 12 confirmed Phase 29 operator extensions**

## Performance

- **Duration:** ~5 min
- **Started:** 2026-04-29T11:29:36Z
- **Completed:** 2026-04-29T11:34:23Z
- **Tasks:** 3 (Task 1: GATE-01a; Task 2: GATE-01b; Task 3: GATE-01c + lazy val extension)
- **Files modified:** 1

## Accomplishments

### Task 1: GATE-01a threshold 41 → 28

- Test name and assertion updated from `<= 41 (post-phase-19.1 floor)` to `<= 28 (post-Phase-29 floor)`
- Comment block updated: `NullableReceiver:16 + OperatorName:0 + MissingFacadeMethod:7 = 23 floor + 5 tolerance`
- Cross-reference to `SkipReductionTest.PostPhaseAvoidableThreshold = 28` added for cross-file sync visibility
- Commit: `78ee997`

### Task 2: GATE-01b OperatorName branch strict-zero upgrade

- Replaced `assert(operatorName.size <= 13, ...)` with `assertEquals(operatorName.size, 0, ...)`
- Added 7-line comment block naming Plans 29-01/02/04 and the reclassification mechanism
- Added cross-reference to GATE-01c so future maintainers understand the gate is supplemented
- Commit: `d7c0cb5`

### Task 3: GATE-01c generation-verification assertion + lazy val extension

- Extended `pipelineFiles` lazy val to include `wrapperResult.wrapperFiles ++ opaqueOpRelayResult.files` (see Deviations)
- New test `GATE-01c` asserts:
  - 4 UArray relay file keys present in pipelineFiles
  - Each relay file contains both mangled JVM literals (`get-w2LRezQ`/`set-VurrAj0` etc. — 8 total)
  - Each relay file has `def apply(i: Int)` and `def update(i: Int, v:` extensions
  - Each relay file has `extension (self: _root_.kotlin.UXxxArray)` opaque receiver
  - 2 Arrow cache wrapper file keys present in pipelineFiles
  - Each cache wrapper has `def apply(key: K): V = \`get-impl\`(self, key)` and `def update(key: K, value: V): V = \`set-impl\`(self, key, value)`
  - Negative: no `extension (self: Array[Byte/Int/Long/Short])` in UArray relay files (shadow-prevention regression guard)
- NEL exclusion intentional: NEL apply fails compile-test in real 4-jar pipeline (Gap A from 29-VERIFICATION.md, addressed by Plan 29-06)
- Commit: `f6e1f98`

## Edited Assertion Sites

| Site | File | Change |
|------|------|--------|
| `GATE-01a` test name + assertion | MilestoneGateTest.scala | `<= 41` → `<= 28`; comment updated to Phase 29 |
| `GATE-01a` comment block | MilestoneGateTest.scala | `post-phase-19.1 floor: 36` → `post-Phase-29 floor: 23` |
| `GATE-01b` OperatorName branch | MilestoneGateTest.scala | `assert(<= 13)` → `assertEquals(0)` with Phase 29 rationale |
| `pipelineFiles` lazy val body | MilestoneGateTest.scala | Extended to include wrapperFiles + opaqueOpRelayFiles |
| `GATE-01c` (new test) | MilestoneGateTest.scala | ~85 LOC inserted before GATE-03 |

## Cross-File Invariant: Threshold Sync

```
SkipReductionTest.PostPhaseAvoidableThreshold = 28   (updated in Plan 29-04)
MilestoneGateTest.GATE-01a threshold           = 28   (updated in Plan 29-05)
```

Both must be kept in sync. The cross-reference comment in GATE-01a makes this visible to future maintainers.

## Full Test Suite Results

| Suite | Tests | Status |
|-------|-------|--------|
| `sbt "plugin/testOnly kotlininterop.MilestoneGateTest"` | 7 | All passed |
| `sbt plugin/test` | 323 | All passed |

## Deviations from Plan

### Rule 1 Auto-fix: pipelineFiles did not contain relay/wrapper file keys

- **Found during:** Task 3 — GATE-01c failed immediately with "missing UArray relay file 'kotlin_interop_uByteArrayOps_relay.scala'"
- **Issue:** The plan's `<interfaces>` block stated that `pipelineFiles` contained relay/wrapper file keys. This was incorrect. `pipelineFiles = generationResult.files` which is the output of `CodeGenerator.generateFilesFull` — only `_extensions.scala` files grouped by Kotlin package. Wrapper files (`wrapperResult.wrapperFiles`) and opaque operator relay files (`WrapperGenerator.generateOpaqueOperatorRelays`) are separate outputs that `GeneratorMain` writes to disk but are not in `CodeGenerator`'s return value.
- **Fix:** Extended the lazy val body to call `WrapperGenerator.generateOpaqueOperatorRelays(implMethodsByClass, wrapperResult)` and merge its output with `wrapperResult.wrapperFiles` into `allFiles`. `pipelineFiles` now represents the complete set of generated files.
- **Impact on existing tests:** GATE-03 method count increases slightly (wrapper/relay methods counted); still well above the `>= 1950` floor. All other gates unaffected (they use `fullPipelineSkipped`, not `pipelineFiles`).
- **Files modified:** `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` (lazy val body only)

## Regression-Detection Improvement

Before Plan 29-05:
- Reverting Plans 29-01 or 29-02 would NOT fail GATE-01b (tautological — passes via `OperatorName.isAvoidable = false`)
- GATE-01a threshold was stale (41 not 28)

After Plan 29-05:
- Reverting Plans 29-01 → GATE-01c fails immediately with specific error naming the missing relay file and the responsible plan
- Reverting Plans 29-02 → GATE-01c fails for both cache wrapper files with specific error messages
- GATE-01a correctly reflects Phase 29 close-out floor (23 + 5 tolerance = 28)
- GATE-01b strict-zero catches any future `isAvoidable` flip-back for OperatorName

## NEL Exclusion Rationale

GATE-01c covers 12 of 13 Phase 29 operator extensions (8 UArray + 4 Arrow cache). The 13th — NEL `NonEmptyList.apply(Int): E` — is intentionally excluded:
- WrapperGenerator emits it correctly (ArrowOperatorWrapperPipelineTest verifies this in Plan 29-02)
- The real 4-jar pipeline's CompileTestHarness strips the NEL wrapper to a type-alias fallback due to `WrapperCompileFailed("Not found: type E")
- `pipelineFiles["arrow_core_NonEmptyList_wrapper.scala"]` exists but contains only `type NonEmptyList[E] = java.util.List[E]` — no apply extension
- Plan 29-06 (parallel, Wave 5) investigates Gap A (pre-existing vs Phase 29-02 regression)
- If 29-06 fixes NEL: a one-line addition to GATE-01c's `cacheWrappers` list (or a new NEL-specific assert) can be added

## Hand-off Note

- **Plan 29-06 (parallel, Wave 5):** NEL apply diagnosis — determines if WrapperCompileFailed for NEL is pre-existing or Phase 29-02 regression. Once resolved, GATE-01c can be extended to cover the 13th operator extension.
- **Phase 29 close-out:** Gap B (MilestoneGateTest stale thresholds) is now closed. Gap A (NEL) remains for Plan 29-06. Gap 1 (DurationSyntax regression from commit 3990095) is addressed by a separate plan.

## Self-Check: PASSED

- plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala — FOUND
- Commit 78ee997 (GATE-01a threshold) — FOUND
- Commit d7c0cb5 (GATE-01b reclassification) — FOUND
- Commit f6e1f98 (GATE-01c + lazy val extension) — FOUND

---
*Phase: 29-wrappergenerator-relay-extension*
*Completed: 2026-04-29*
