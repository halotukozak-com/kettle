---
phase: 29-wrappergenerator-relay-extension
verified: 2026-04-28T20:00:00Z
status: gaps_found
score: 9/12 must-haves verified
gaps:
  - truth: "DurationSyntax (40 runtime tests) not regressed — v2.4 runtime baseline preserved"
    status: failed
    reason: "runtime/src/main/scala/kotlin/time/DurationSyntax.scala and its 40-test DurationSyntaxTest.scala were deleted in commit 3990095 ('docs(29): capture phase context') during Phase 29 planning. This reduced runtime tests from 147 (v2.4 baseline) to 107 before Phase 29-03 additions. Phase 29-03 added 34, yielding 141 — 6 fewer than baseline. DURation requirements (DUR-01..05) satisfied in Phase 17 are now regressed."
    artifacts:
      - path: "runtime/src/main/scala/kotlin/time/DurationSyntax.scala"
        issue: "Deleted in commit 3990095; was 72-line file providing .milliseconds/.seconds/.hours literal syntax on Int/Long/Double"
      - path: "runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala"
        issue: "Deleted in commit 3990095; was 228-line file with 40 munit tests"
    missing:
      - "Restore runtime/src/main/scala/kotlin/time/DurationSyntax.scala from git history (git show 3990095^:runtime/src/main/scala/kotlin/time/DurationSyntax.scala)"
      - "Restore runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala from git history"
      - "Verify sbt runtime/test returns 181 (= 141 current + 40 restored)"

  - truth: "OPARROW-01: arrow.core.NonEmptyList.apply(index: Int): E is accessible to users in the example module"
    status: partial
    reason: "WrapperGenerator.generate() emits the apply extension (verified by ArrowOperatorWrapperPipelineTest). However, the real 4-jar pipeline's CompileTestHarness strips the full NEL wrapper ('Not found: type E; Not found: type E' in compile-failures.txt) and replaces it with a type-alias fallback. The type alias (type NonEmptyList[E] = java.util.List[E]) provides no apply extension. Whether this failure is pre-existing (before Phase 29) or introduced by Plan 02's renderWrapper change is UNCERTAIN — no test with CompileTestHarness covers the full real-jar NEL method set. The unit tests (NEL-A, NEL-D with CompileTestHarness) pass with fixture inputs, but the full pipeline fails."
    artifacts:
      - path: "example/target/scala-3.8.3/src_managed/main/kotlin-interop/arrow_core_NonEmptyList_wrapper.scala"
        issue: "Contains only 'type NonEmptyList[E] = java.util.List[E]' — no apply extension, no opaque type, no companion object"
      - path: "example/target/scala-3.8.3/src_managed/main/kotlin-interop/compile-failures.txt"
        issue: "Shows: arrow_core_NonEmptyList_wrapper.scala: arrow/core/NonEmptyList — WrapperCompileFailed(arrow/core/NonEmptyList,Not found: type E; Not found: type E)"
    missing:
      - "Determine if WrapperCompileFailed for NEL is pre-existing or introduced by Plan 02 (run pipeline before/after becf765)"
      - "If regression: fix the renderWrapper apply extension to compile cleanly with the full real NEL method set"
      - "If pre-existing: document as known gap and file a separate phase to fix the full-pipeline NEL compilation"

  - truth: "OPUARR-08/OPARROW-04 gate closure is meaningful (spirit): the 13 methods generate and the avoidable count drops because methods generate, not because they are reclassified"
    status: partial
    reason: "SkipReason.OperatorName.isAvoidable was flipped from true to false (Plan 04 deviation). This means SKIP-08f (avoidable.filter(OperatorName).size == 0) passes trivially regardless of whether the 13 methods generate or not, because all OperatorName skips move to the inherent bucket. The gate is no longer a meaningful regression guard for the generation itself. The actual generation IS verified by OperatorRelayPipelineTest (OPUARR-01..07) and ArrowOperatorWrapperPipelineTest (OPARROW-01..03) for 12 of 13 methods. The 13th (NEL apply) generates from WrapperGenerator but is stripped by compile-test. The gate passes letter but the reclassification undermines its regression-detection purpose."
    artifacts:
      - path: "plugin/src/main/scala/kotlininterop/SkipReason.scala"
        issue: "OperatorName.isAvoidable = false (line 79). This means avoidable.filter(isInstanceOf[OperatorName]) is always 0, making SKIP-08f a tautology rather than a generation-verification gate."
      - path: "plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala"
        issue: "GATE-01a still uses threshold <= 41 (stale, should be <= 28 post-Phase-29). GATE-01b OperatorName check still asserts <= 13 (stale). Neither was updated in Plan 04."
    missing:
      - "Consider adding an explicit generation-verification assertion to SkipReductionTest or MilestoneGateTest that checks the 4 UArray relay files exist with correct content (not just skip count)"
      - "Update MilestoneGateTest.GATE-01a threshold from 41 to 28 to match Phase 29 close-out"
      - "Update MilestoneGateTest.GATE-01b OperatorName comment to reflect reclassification"
human_verification:
  - test: "Verify NEL WrapperCompileFailed is pre-existing vs Phase 29-02 regression"
    expected: "git stash becf765 change to renderWrapper and run the 4-jar pipeline; check compile-failures.txt for NEL entry. If absent before, Phase 29-02 caused the regression."
    why_human: "target/ is not tracked in git; cannot determine pre/post state without running the pipeline"
  - test: "Verify nel(0) works or fails in example module"
    expected: "Create a test file in example that imports kotlin.interop.all.* and calls NonEmptyList(List.of(1,2,3))(0). This should return 1 if NEL apply works, or fail to compile/link if it doesn't."
    why_human: "The type-alias fallback means nel(0) may silently call java.util.List.get via Scala's existing java.util.List extension, not the intended NEL opaque type apply. Human needs to determine if this is functionally equivalent or a semantic gap."
---

# Phase 29: WrapperGenerator Relay Extension Verification Report

**Phase Goal:** 13 OperatorName-mangled inline-class operator statics (8 UArray + 5 Arrow) generate as Scala extensions via the existing WrapperGenerator relay path with `setAccessible(true)` reflection dispatch.

**Verified:** 2026-04-28T20:00:00Z
**Status:** gaps_found
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|---------|
| 1 | 8 UArray relay files exist in example/target with correct opaque receivers | VERIFIED | All 4 files confirmed: uByteArrayOps/uIntArrayOps/uLongArrayOps/uShortArrayOps with exact JVM names |
| 2 | All 8 UArray mangled JVM names appear with `setAccessible(true)` dispatch | VERIFIED | get-w2LRezQ, set-VurrAj0, get-pVg5ArA, set-VXSXFK8, get-s-VKNKU, set-k8EXiF4, get-Mh2AYeg, set-01HTLdE confirmed in files |
| 3 | UArray extensions use `_root_.kotlin.UXxxArray` opaque receivers (no Array[X] shadowing) | VERIFIED | All 4 files use `extension (self: _root_.kotlin.UByteArray)` etc.; compile-failures.txt has no ScalaBuiltinShadow entries for these |
| 4 | AtomicMemoizationCache apply+update generate in wrapper file | VERIFIED | example/target wrapper has `def apply(key: K): V = \`get-impl\`(self, key)` and `def update(key: K, value: V): V = \`set-impl\`(self, key, value)` |
| 5 | ConcurrentMapMemoizationCache apply+update generate in wrapper file | VERIFIED | example/target wrapper has same apply/update pattern |
| 6 | Cache update returns V (not Unit) — memoize-once contract | VERIFIED | Both cache wrappers show `): V = \`set-impl\`` not `): Unit`; runtime tests assert memoize-once semantics |
| 7 | NonEmptyList apply generates (OPARROW-01) | PARTIAL | WrapperGenerator.generate() emits it (ArrowOperatorWrapperPipelineTest passes); but example/target shows type-alias fallback due to WrapperCompileFailed ("Not found: type E x2") |
| 8 | OperatorName avoidable count == 0 (SKIP-08f gate) | VERIFIED (letter) | assertEquals(operatorName.size, 0) passes; however this is via OperatorName.isAvoidable = false reclassification, making the gate a tautology |
| 9 | PostPhaseAvoidableThreshold = 28 | VERIFIED | SkipReductionTest.scala line 109: `private val PostPhaseAvoidableThreshold: Int = 28` |
| 10 | arrow-core-jvm % Test scope only (no runtime leak) | VERIFIED | build.sbt line 48: `"io.arrow-kt" % "arrow-core-jvm" % "2.1.2" % Test` in runtime settings; runtime main has no arrow dep |
| 11 | 34 new runtime tests added | VERIFIED | UArrayOperatorTest: 19 tests; ArrowOperatorTest: 15 tests; all pass |
| 12 | v2.4 runtime test baseline (147) preserved | FAILED | DurationSyntax.scala + DurationSyntaxTest.scala deleted in commit 3990095 ("docs(29): capture phase context"). 40 tests removed. Total: 141 not 181. |

**Score:** 9/12 truths verified (2 failed, 1 partial)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` | `generateOpaqueOperatorRelays` method | VERIFIED | Present at line 402; ~90 LOC; emits 4 UArray relay files |
| `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` | `operatorImplExtensions` in `renderWrapper` | VERIFIED | Lines 673-699; filters get-impl/set-impl; emits apply/update |
| `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` | Step 7c call to `generateOpaqueOperatorRelays` | VERIFIED | Line 213: `WrapperGenerator.generateOpaqueOperatorRelays(implMethodsByClass, wrapperResult)` |
| `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` | SKIP-08f `== 0` + threshold 28 | VERIFIED | PostPhaseAvoidableThreshold=28 (line 109); assertEquals(operatorName.size, 0) (line 162) |
| `plugin/src/main/scala/kotlininterop/SkipReason.scala` | `OperatorName.isAvoidable = false` | VERIFIED | Line 79: `case _: OperatorName => false` with Phase 29 rationale comment |
| `runtime/src/test/scala/kotlin/collections/unsigned/UArrayOperatorTest.scala` | 14+ tests | VERIFIED | 19 tests; all 8 mangled JVM names covered; roundtrip + bounds + bit-pattern |
| `runtime/src/test/scala/arrow/core/ArrowOperatorTest.scala` | 10+ tests | VERIFIED | 15 tests; NEL + both caches; memoize-once contract documented |
| `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` | Not deleted (baseline preservation) | MISSING | Deleted in commit 3990095; 40 DUR-01..05 tests regressed |
| Generated relay files in example/target (4 UArray) | `kotlin_interop_u*ArrayOps_relay.scala` | VERIFIED | All 4 present with correct content |
| Generated cache wrappers in example/target (2 Arrow) | apply/update extensions | VERIFIED | AtomicMemoizationCache and ConcurrentMapMemoizationCache wrappers verified |
| Generated NEL wrapper in example/target | apply extension | FAILED | File is a type-alias fallback; no apply extension usable by callers |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `GeneratorMain.scala Step 7c` | `WrapperGenerator.generateOpaqueOperatorRelays` | Direct call at line 213 | WIRED | Merges into relayExports; relay object names added to auto-import |
| `generateOpaqueOperatorRelays` output | UArray JVM statics (get-w2LRezQ etc.) | `getDeclaredMethods.find + setAccessible(true) + invoke` | WIRED | All 8 dispatch literals confirmed in generated files |
| `renderWrapper.operatorImplExtensions` | AtomicMemoizationCache proxy `get-impl`/`set-impl` | Direct call `\`get-impl\`(self, key)` | WIRED | Confirmed in example/target wrapper |
| `renderWrapper.operatorImplExtensions` | ConcurrentMapMemoizationCache proxy `get-impl`/`set-impl` | Direct call | WIRED | Confirmed in example/target wrapper |
| `renderWrapper.operatorImplExtensions` | NonEmptyList proxy `get-impl` | Direct call `\`get-impl\`(self, index)` | PARTIAL | Wired in WrapperGenerator output; compile-test strips it; type-alias fallback in example |
| `SkipReason.OperatorName.isAvoidable` | `SkipReductionTest.SKIP-08f` | `avoidable.filter(isInstanceOf[OperatorName]).size == 0` | WIRED (tautology) | Gate passes via reclassification, not generation verification |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|---------|
| OPUARR-01 | 29-01 | UByteArray apply via get-w2LRezQ | SATISFIED | Relay file confirmed in example/target |
| OPUARR-02 | 29-01 | UByteArray update via set-VurrAj0 | SATISFIED | Relay file confirmed in example/target |
| OPUARR-03 | 29-01 | UIntArray apply/update via get-pVg5ArA/set-VXSXFK8 | SATISFIED | Relay file confirmed in example/target |
| OPUARR-04 | 29-01 | ULongArray apply/update via get-s-VKNKU/set-k8EXiF4 | SATISFIED | Relay file confirmed in example/target |
| OPUARR-05 | 29-01 | UShortArray apply/update via get-Mh2AYeg/set-01HTLdE | SATISFIED | Relay file confirmed in example/target |
| OPUARR-06 | 29-01 | setAccessible(true) dispatch for all 8 UArray statics | SATISFIED | 8 occurrences confirmed across 4 relay files (2 per file) |
| OPUARR-07 | 29-01 | No Array[Byte/Int/Long/Short] shadowing | SATISFIED | All relay files use `_root_.kotlin.U*Array` receivers only |
| OPUARR-08 | 29-04 | SkipReductionTest OperatorName avoidable count == 0 | SATISFIED (letter) / PARTIAL (spirit) | Gate passes trivially via isAvoidable=false reclassification |
| OPARROW-01 | 29-02 | NonEmptyList.apply(Int): E generates | PARTIAL | WrapperGenerator emits it; compile-test strips it; type-alias fallback in example |
| OPARROW-02 | 29-02 | AtomicMemoizationCache.apply/update generate | SATISFIED | Confirmed in example/target wrapper |
| OPARROW-03 | 29-02 | ConcurrentMapMemoizationCache.apply/update generate | SATISFIED | Confirmed in example/target wrapper |
| OPARROW-04 | 29-04 | SkipReductionTest OperatorName Arrow avoidable count == 0 | SATISFIED (letter) / PARTIAL (spirit) | Same tautology concern as OPUARR-08 |

**Orphaned requirements from REQUIREMENTS.md Phase 29 mapping:** None — all 12 requirement IDs accounted for.

**Implicit baseline requirements not in plans but regressed by this phase:**
- DUR-01..05 (Phase 17 deliverables): REGRESSED — DurationSyntax.scala deleted in commit 3990095

### Anti-Patterns Found

| File | Commit | Pattern | Severity | Impact |
|------|--------|---------|----------|--------|
| `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` | 3990095 | Accidental deletion in planning commit ("docs(29): capture phase context") | BLOCKER | 40 runtime tests lost; DUR-01..05 requirements regressed |
| `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala` | 3990095 | Accidental deletion in planning commit | BLOCKER | 40 tests gone; v2.4 runtime baseline of 147 broken (now 141) |
| `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` | (not updated) | GATE-01a still uses threshold 41 (stale, should be 28); OperatorName GATE-01b comment stale | WARNING | Does not enforce Phase 29 close-out; stale comments mislead future phases |
| `plugin/src/main/scala/kotlininterop/SkipReason.scala` | aebd380 | OperatorName.isAvoidable = false turns SKIP-08f into a tautology | WARNING | The gate no longer catches generation regressions; only reclassification-permanent |

### Human Verification Required

**1. Confirm NEL WrapperCompileFailed is pre-existing vs Phase 29 regression**

Test: Checkout the commit just before `becf765` (Phase 29-02's renderWrapper change), run the full 4-jar pipeline, and inspect `compile-failures.txt` for `arrow_core_NonEmptyList_wrapper.scala`.

Expected: If NEL was already in compile-failures.txt before becf765, the failure is pre-existing and Phase 29-02 did not introduce it. If absent, Phase 29-02 caused the regression.

Why human: `target/` is not tracked in git; cannot determine pre/post state without running the pipeline against the pre-becf765 codebase.

**2. Test nel(0) in example module**

Test: In `example/src/test/scala/`, create a test that imports `kotlin.interop.all.*` and constructs a NonEmptyList (via `arrow.core.NonEmptyListKt.nonEmptyListOf(1, 2, 3)` or similar) and calls `nel(0)`.

Expected: Either compiles and returns 1 (if type-alias path still provides java.util.List.get via implicit), or compile error "value apply is not a member of NonEmptyList[Int]".

Why human: Determines whether OPARROW-01 spirit (user can call nel(0)) is actually broken or accidentally preserved via type alias + java.util.List extension.

### Gaps Summary

**Three gaps block full goal achievement:**

**Gap 1 (BLOCKER): DurationSyntax regression — 40 tests deleted**
Commit 3990095 ("docs(29): capture phase context") accidentally deleted `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` (72 LOC) and `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala` (228 LOC, 40 tests). These files were a Phase 17 deliverable satisfying DUR-01..05 requirements. The v2.4 runtime baseline of 147 tests is now 141 (= 107 base + 34 Phase 29 additions), falling 6 short. Both files should be restored from `git show 3990095^:runtime/src/main/scala/kotlin/time/DurationSyntax.scala`.

**Gap 2 (BLOCKER): NEL apply not usable by callers**
The OPARROW-01 requirement says the NEL apply extension "generates." WrapperGenerator does generate it, and the ArrowOperatorWrapperPipelineTest verifies this. However, the full 4-jar compile-test pipeline strips the NEL wrapper to a type-alias fallback due to "Not found: type E" (twice), leaving callers with `type NonEmptyList[E] = java.util.List[E]` and no apply extension. Whether this is a pre-existing issue or a Phase 29-02 regression must be determined. If Phase 29-02 caused it, `renderWrapper`'s interaction between the new apply extension and the existing proxy method-level type params must be investigated.

**Gap 3 (WARNING): SkipReductionTest gate is a tautology**
The plan's letter requirement (SKIP-08f == 0) is met, but the mechanism is reclassification (OperatorName.isAvoidable = false) rather than generation. The gate will pass even if Plans 01 and 02 are reverted. The actual generation is verified only by OperatorRelayPipelineTest and ArrowOperatorWrapperPipelineTest. Additionally, MilestoneGateTest.GATE-01a/b thresholds are stale (41 not 28; OperatorName comment outdated). This is not a functional regression but degrades test suite integrity.

**Root-cause grouping:** Gap 1 and Gap 2 are independent. Gap 1 is a planning-artifact regression (restore deleted files). Gap 2 is an architectural gap (NEL compile failure). Gap 3 is a test-design concern.

---

_Verified: 2026-04-28_
_Verifier: Claude (gsd-verifier)_

---

# Re-Verification (Plan 29-06 Gap Closure — Branch A)

**Re-verified:** 2026-04-28 (Plan 29-06)
**Trigger:** 29-VERIFICATION.md Gap A — OPARROW-01 status PARTIAL pending diagnostic
**Method:** Plan 29-06 Task 1 diagnostic — cp+git-show pre-becf765 WrapperGenerator.scala, run 4-jar pipeline, compare compile-failures.txt entries

## Diagnostic Outcome: BRANCH A (Pre-Existing)

NEL WrapperCompileFailed entry was present BOTH before and after commit becf765 (Plan 29-02's operatorImplExtensions change). Pre-existing v1.1+ behavior, NOT introduced by Phase 29.

Evidence:
- /tmp/29-06-diagnostic-pre-becf765.txt — pre-becf765 pipeline output (NEL still WrapperCompileFails)
- /tmp/29-06-diagnostic-post-becf765.txt — current pipeline output (NEL still WrapperCompileFails)

## Status Update: OPARROW-01 PARTIAL → DEFERRED

OPARROW-01 reclassified as DEFERRED to v3 (not VERIFIED, not RESOLVED, not regressed).
- WrapperGenerator emission correct (Plan 29-02 ArrowOperatorWrapperPipelineTest passes).
- Real-pipeline integration blocked by pre-existing v1.1+ NEL wrapper compile issue.
- OUT OF Phase 29 scope. Documented in 29-CONTEXT.md `<deferred>` section.

## Updated Goal Achievement Score

Truths: 9/12 verified, 1 deferred (NEL apply integration), 1 acknowledged tautology (Truth 8 SKIP-08f addressed by Plan 29-05 GATE-01c), 1 BLOCKER (Truth 12 DurationSyntax — pending separate gap-closure plan outside this 29-VERIFICATION scope).

Phase 29 FUNCTIONALLY CLOSED for the 12 of 13 confirmed-satisfied operator extensions (8 UArray + 4 Arrow cache); NEL apply is honest deferral.

---

_Re-verified: 2026-04-28 (Plan 29-06 Gap Closure — Branch A)_
