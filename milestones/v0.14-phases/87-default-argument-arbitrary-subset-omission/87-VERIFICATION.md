---
phase: 87-default-argument-arbitrary-subset-omission
verified: 2026-10-17T00:00:00Z
status: passed
score: 3/3 success criteria verified
---

# Phase 87: Default-Argument Arbitrary-Subset Omission Verification Report

**Phase Goal:** An arbitrary, non-trailing, multi-parameter subset of a method or constructor's
default-valued parameters can be omitted via Scala named-argument syntax from a real Scala 3 caller —
extending the default-argument-forwarding mechanism Phase 82 fixed a bug in.
**Verified:** 2026-10-17
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth (SC) | Status | Evidence |
|---|------------|--------|----------|
| 1 | SC1: A real Scala 3 consumer omits an arbitrary, non-trailing, multi-parameter subset (not just trailing-run/single-non-trailing-drop) via named-argument syntax, executing correctly on a real JVM through a real forwarder | ✓ VERIFIED | Fresh re-run of `DefaultArgumentAcceptanceTest` (21/21 pass) and `ConstructorDefaultAcceptanceTest` (9/9 pass), `--rerun`, matches gate-evidence counts exactly. Inspected two new test bodies directly (`two non-adjacent non-trailing defaults can be omitted together by name`, `three non-trailing defaults can be omitted together...`) — real, non-vacuous assertions against actual computed strings (e.g. `"1,true,x,2.5,9"`), proving real defaults were substituted by a real forwarder on a real JVM. RED evidence in 87-02-SUMMARY.md (reverted mapper → scalac `[E134]` overload-resolution failure) corroborates these are genuinely new, not pre-existing, passing cases. |
| 2 | SC2: Zero regression to trailing-run, single-non-trailing-drop, and `copy()` partial-application mechanisms | ✓ VERIFIED | Fresh re-run: `CopyPartialApplicationAcceptanceTest` 7/7 pass. `git diff --stat 100ab3c1..HEAD -- kettle-mapper/.../CaseClassSynthesis.kt kettle-tasty-emitter/src/main/` is empty — zero byte touched in `copy()`'s own mechanism or the whole bytecode-emission/runtime-backing layer. `CopyPartialApplicationAcceptanceTest.kt` itself is byte-identical to the phase base (confirmed via diff --stat, empty). `kettle-mapper:test` full module (`DefaultArgumentMappingTest` 16/16, `ConstructorDefaultMappingTest` 8/8) green. |
| 3 | SC3: Arrow's `MemoizedDeepRecursiveFunction` fix (v0.13 Phase 82) stays green under the same mechanism | ✓ VERIFIED | Fresh re-run with `~/.kettle/consumer-cache` cleared: `ArrowConsumerProofTest` 15/15 pass, including both `MemoizedDeepRecursiveFunction`-named test cases, matching gate-evidence exactly. |

**Score:** 3/3 success criteria verified.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Generalized subset-enumeration for function/method + constructor paths, `MAX_DEFAULT_SUBSET_CANDIDATES` budget, generalized `directBridgeParamIndices` reindex | ✓ VERIFIED | Read the actual diff. `defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)` shared helper correctly implements power-set-of-non-trailing-indices unioned with trailing suffixes, with a `(2^D - 1) * suffixes.size > 64` budget check falling back to size-1-subsets-only (matches old behavior exactly, confirmed by hand-tracing the "wide"/"atBudget" fixture math against the formula). `directBridgeParamIndices` reindex correctly generalized from single-index clamp to `filter { it !in dropped }.map { i -> i - dropped.count { it < i } }`. Not a stub — substantive, correct logic. |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt`, `ConstructorDefaultMappingTest.kt` | New/updated unit cases pinning the subset contract | ✓ VERIFIED | Fresh run 16/16 and 8/8 pass; the updated `clash`/`Clash` collision-tripwire tests still assert the original collision-refusal behavior plus the new correctly-surviving sibling — not weakened. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt` | Real kotlinc→Kettle→scalac→JVM multi-drop proof | ✓ VERIFIED | Fresh run 21/21 and 9/9 pass; inspected test bodies directly, real JVM-executed assertions, not placeholders. |
| `docs/FEATURE_PARITY.md`, `docs/SUPPORT.md` | Narrowed wording distinguishing the fixed function/ctor mechanism from `copy()`'s still-restricted mechanism | ✓ VERIFIED | Read both files. `FEATURE_PARITY.md` line 106 states the new capability; line 246 (Deferred table) explicitly lists `copy()`'s own unchanged trailing+single-drop scope as residual (1) of 4, with the other three residuals (non-suffix trailing-run subsets, budget fallback, erasure collisions) also honestly disclosed, including "no real-library instance found." `SUPPORT.md` lines 59/196 mirror this correctly — does not over-claim `copy()` was fixed. |
| `.planning/phases/87-.../87-GATE-EVIDENCE.md` | Single-leg closing gate, PASS verdict, 5 disclosed pre-existing failures | ✓ VERIFIED | Read in full. Verdict `PHASE87-GATE: PASS (disclosed: 5 pre-existing failure clusters...)`. All 5 failure signatures cross-checked against Phase 86's own `86-GATE-EVIDENCE.md` — identical test names and error text (`kettle-runtime:compileTestScala` Continuation mismatch, `KettleKmpGroundTruthDualTargetTest`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`, Mill/Sbt Arrow validation sha256 mismatch). Genuinely pre-existing, not phase-87-introduced. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| Mapper subset enumeration | Runtime bytecode forwarder | `Scala3DefaultForward(droppedParams, mask)` shape (unchanged) | WIRED | `git diff` confirms zero changes to `kettle-tasty-emitter/src/main/` — the existing mask-generic `DefaultForwarderRuntimeBacking`/`RuntimeBackingSpec` consume the generalized mask/droppedParams exactly as before; proven end-to-end by the real JVM execution results above (SC1). |
| New overload siblings | `resolveDefaultOverloadCollisions` | Erasure-collision dedupe (unchanged) | WIRED | The `clash`/`Clash` collision tripwire tests still correctly refuse a colliding synthesized overload while admitting the new non-colliding one — confirmed by fresh test pass and by reading the updated test expectations (not weakened). |
| `directBridgeParamIndices` | `kotlin.Result`-direct-position bridge index | Multi-index reindex | WIRED | Pinned by a mapper-level unit case (`bridged` fixture in `DefaultArgumentMappingTest`), confirmed passing; `87-VALIDATION.md`'s "Result-reindex note" honestly records this as a substitution for an originally-planned acceptance fixture, with sound reasoning (pure index arithmetic, zero emission-layer interaction). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| DEFARG-06 | 87-01, 87-02, 87-03 | Arbitrary non-empty subset of non-trailing defaults (+ optional trailing suffix) omittable from Scala by name or position | ✓ SATISFIED | All 3 success criteria independently re-verified fresh (above); `REQUIREMENTS.md` ticked `[x]`, traceability row `Complete`, coverage footer `6/8` — all textually accurate against what shipped. |

No orphaned requirements found for Phase 87 in `REQUIREMENTS.md`.

### Anti-Patterns Found

None. Scanned the full production diff (`KotlinToScala3Mapper.kt`, 142 lines changed) for TODO/FIXME/XXX/HACK/placeholder/stub patterns — zero hits. No empty-body handlers, no `return null`-as-stub, no console-log-only implementations. The two corrected KDoc/comment blocks (removing the now-false "needs real Scala default-getters... deferred v2+" claims) are a legitimate documentation fix, not a new stub.

### Documentation Discrepancy (non-blocking, recorded finding)

`87-01-SUMMARY.md`'s "Final production diff" section claims `git diff --stat 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- '*/src/main/*'` showed **117 lines changed (85 insertions, 32 deletions)** after Task 3's commit (`cde81a0d`). Independently re-running this exact command against the actual repository at `cde81a0d` (and at current `HEAD`, which has no further production changes — confirmed via `git diff --stat cde81a0d..HEAD -- KotlinToScala3Mapper.kt` being empty) shows **142 lines changed (99 insertions, 43 deletions)**. The 117/85/32 figure instead exactly matches the diff at `ecee5f7f` (end of Task 2, function-path only, *before* Task 3's constructor-path change was included). This means 87-01-SUMMARY.md's "Final production diff" snippet was almost certainly captured before Task 3's commit landed, then left stale in the final SUMMARY text, rather than re-run at the point the SUMMARY claims.

This is purely a documentation/record-keeping inaccuracy in one historical SUMMARY's prose — it does not affect correctness of the shipped code, and every *other* citation of this diff (87-02-SUMMARY.md, 87-03-SUMMARY.md, and `87-GATE-EVIDENCE.md` itself) correctly states 142 lines / one file. `87-GATE-EVIDENCE.md`'s own number (142 lines) is independently confirmed correct by this verification's fresh re-run. No code or test fix needed; left as a recorded finding per the task's own instruction rather than hand-edited, since altering a historical SUMMARY's narrative after the fact would itself be a bookkeeping change outside this verification's scope.

### Human Verification Required

None. Every success criterion and every key claim in this phase is checked by automated real kotlinc→Kettle→scalac→JVM execution (not a mock or simulation), and this verification independently re-ran the relevant test suites fresh rather than trusting SUMMARY prose.

### Gaps Summary

No gaps found. All 3 ROADMAP success criteria are genuinely met:

- SC1 is proven by real, non-vacuous, freshly-re-run end-to-end tests exercising functions, an instance method, and a primary constructor, each omitting a genuinely non-trailing, multi-parameter, non-contiguous subset of defaults by name and by position.
- SC2 is proven by an empty diff on `CaseClassSynthesis.kt`/`kettle-tasty-emitter/src/main/` (the `copy()` and bytecode-emission mechanisms), plus a fresh 7/7 pass of `CopyPartialApplicationAcceptanceTest` and full regression sweeps across `DefaultArgumentMappingTest`/`ConstructorDefaultMappingTest`/`AbstractMemberDefaultArgumentAcceptanceTest`/`ExpectActualDefaultAcceptanceTest`.
- SC3 is proven by a fresh, cache-cleared 15/15 pass of `ArrowConsumerProofTest` including both `MemoizedDeepRecursiveFunction` test cases.

The production code change itself (`KotlinToScala3Mapper.kt`'s `defaultOverloadDroppedIndexSets` helper and its two call sites) was read and hand-traced against the claimed budget/ordering/reindex semantics and found correct — not a stub, not a mock. Docs (`FEATURE_PARITY.md`/`SUPPORT.md`) accurately distinguish the fixed mechanism from `copy()`'s still-restricted one, disclosing residuals honestly rather than over-claiming. The 5 disclosed gate failures are confirmed genuinely pre-existing (identical signatures in Phase 86's own gate evidence). `STATE.md` grew monotonically, no `gsd-tools` state-mutating subcommand appears in any Phase 87 commit, and `git status --short` shows only the five pre-existing untracked phase directories this verification was instructed not to touch.

One minor, non-blocking documentation discrepancy was found and recorded above (a stale diff-stat number quoted in `87-01-SUMMARY.md`'s prose, superseded correctly everywhere else) — it does not affect the phase's goal achievement.

---

*Verified: 2026-10-17*
*Verifier: Claude (gsd-verifier)*
