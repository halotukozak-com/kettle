---
phase: 127-remaining-requirenotnull-invariant-fixes
plan: 04
subsystem: mapper
tags: [kotlin, deeprecursivefunction, requirenotnull, invariant-sealed-hierarchy, kettle-mapper]

requires:
  - phase: 127-remaining-requirenotnull-invariant-fixes
    provides: "Plans 01-03's own fixes in Scala3TastyEmitter.kt, NestedClassRouting.kt, VarargOverloadDisambiguation.kt (no file overlap with this plan)"
provides:
  - "Scala3TypeMapping.UnrepresentableInfo(construct, reason) data class and the single unrepresentableInfo DeepRecursiveFunction that replaces the two parallel unrepresentableConstruct/unrepresentableReason vals"
  - "Zero bare !! left in FunctionMapping.kt and KotlinToScala3Mapper.kt for this unwrap"
  - "Measured evidence (not assumption) that the two old functions never disagreed on nullness, closing Open Question 1 from the Phase 127 research"
affects: [kettle-mapper]

tech-stack:
  added: []
  patterns:
    - "kotlin-invariant-sealed-hierarchy: merge two functions that must agree on nullness into one function returning both payloads together, so the unwrap/assert disappears instead of being asserted."

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt

key-decisions:
  - "Took Path A (non-null UnrepresentableInfo.construct by construction), not Path B's nullable-construct-plus-requireNotNull design, because the probe measured zero disagreement between the two old functions on 9 representative shapes plus the full targeted/suite run, so fallbackConstruct became genuinely dead and was removed rather than kept as a defensive requireNotNull."
  - "Kept unrepresentableReason/unrepresentableConstruct as thin one-line delegating funs over unrepresentableInfo rather than sweeping all ~30 existing test call sites onto the new name, matching the Phase 125 compatibility-factory precedent."

requirements-completed: []

duration: 25min
completed: 2026-11-06
---

# Phase 127 Plan 04: Merge unrepresentableReason/Construct into unrepresentableInfo Summary

**Merged Scala3TypeMapping's two parallel `DeepRecursiveFunction`s (`unrepresentableConstruct`/`unrepresentableReason`) into one `unrepresentableInfo` returning `UnrepresentableInfo(construct, reason)?`, removing both bare `!!` call sites that relied on the two functions silently agreeing on nullness.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-11-06
- **Tasks:** 2 (probe + merge)
- **Files modified:** 4 (Scala3TypeMapping.kt, FunctionMapping.kt, KotlinToScala3Mapper.kt, ModuleMapping.kt)

## Accomplishments

- Probed the old code's nullness-mismatch premise on unmodified code with a detached worktree, instrumentation markers, and a dedicated 9-shape probe test — found zero disagreement, deciding Path A over the research's more defensive Path B.
- One `DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?>` now computes construct and reason together; every leaf branch builds a non-null `UnrepresentableInfo`, so `construct` is non-null by construction and no unwrap is needed.
- Both bare `!!` sites (`FunctionMapping.kt`, `KotlinToScala3Mapper.kt`) are gone, replaced by reading `.construct`/`.reason` off one captured `UnrepresentableInfo`.
- `fallbackConstruct` (parameter, call-site argument, and its stale 2-line comment) removed as dead code, confirmed dead by the probe.
- All ~30 existing test call sites and reason-only production callers keep compiling unchanged through the two one-line delegate functions.

## Task Commits

1. **Task 1: Baseline counts and probe the construct/reason nullness-mismatch premise** - no commit (probe-only; scratch worktree/instrumentation/test cleaned up, nothing landed in the main tree)
2. **Task 2: Merge into unrepresentableInfo, rewrite the two `!!` call sites, verify and commit** - `7d1f5e81` (refactor)

**Plan metadata:** this SUMMARY.md (docs commit, separate from the task commit above)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - adds `data class UnrepresentableInfo`, replaces the two `DeepRecursiveFunction` vals with one `unrepresentableInfo`, adds the two one-line delegates
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - extension-receiver refusal reads `receiverInfo.construct`/`.reason` from one captured call, no more `!!`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `refuseAndAbortIfUnrepresentable` reads `info.construct`/`.reason` from one captured call; `fallbackConstruct` parameter and its stale comment removed
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` - drops the now-removed `fallbackConstruct` argument at its only call site (`UnsupportedConstruct` import stays, used elsewhere in the same function)

## Decisions Made

**Path A chosen over Path B, with measured evidence (closes Phase 127 research's Open Question 1):**

- **Static condition check** (unmodified code, before any edit): the 4 `when`-branch conditions in `unrepresentableConstruct` (lines 222-253) and `unrepresentableReason` (lines 269-299) were byte-identical (`diff` empty, 4 lines each); both bodies recursed via `callRecursive(it)` exactly twice.
- **Probe worktree** (`git worktree add --detach`, never touching the main tree): instrumented both call sites with non-throwing markers (`PROBE-FALLBACK-REACHED`, `PROBE-RECEIVER-MISMATCH`) and added a dedicated `UnrepresentableNullnessProbeTest` asserting `(reason == null) == (construct == null)` over 9 representative `KTypeRef` shapes (plain string, generic value class, exempt `kotlin.Result`, higher-kinded type-parameter ref, bare/malformed generic array, non-identifier nested-class dot chain, a type argument needing recursion, and an abbreviation needing recursion into its own type arguments).
  - Marker-file count across every `kettle-mapper` test XML: **0** (neither marker ever fired).
  - Probe test result: `tests=1 failures=0 errors=0`.
  - All 9 `PROBE-SHAPE` lines recorded (Gradle's class-level JUnit5 parallelism scattered them across sibling test classes' own `system-err` capture rather than the probe test's own XML — a known Gradle/JUnit5 concurrent-class output-capture quirk, not data loss; every line was recovered and confirms agreement):
    ```
    PROBE-SHAPE kotlin.String reason=null construct=null
    PROBE-SHAPE kettle.sample.Box<T> reason=non-null construct=VALUE_CLASS
    PROBE-SHAPE kotlin.Result<kotlin.Int> reason=null construct=null
    PROBE-SHAPE F<kotlin.Int> reason=non-null construct=HIGHER_KINDED_TYPE
    PROBE-SHAPE kotlin.Array reason=non-null construct=APPLIED_GENERIC_TYPE
    PROBE-SHAPE kotlin.Array<kotlin.Int, kotlin.Int> reason=non-null construct=APPLIED_GENERIC_TYPE
    PROBE-SHAPE kettle.sample.Outer.1Inner reason=non-null construct=NESTED_TYPE_REFERENCE
    PROBE-SHAPE kotlin.collections.List<kettle.sample.Box<T>> reason=non-null construct=VALUE_CLASS
    PROBE-SHAPE kotlin.String reason=non-null construct=HIGHER_KINDED_TYPE
    ```
  - Full `kettle-mapper` suite in the probe worktree (unmodified production code, probe test added): `tests=446 skipped=0 failures=0 errors=0` (445 pre-existing + 1 new probe test).
- **Conclusion:** the old KDoc/comment claim ("`unrepresentableConstruct(this)` can be null for the type-alias site even though `unrepresentableReason(this)` is not") was found **stale**, not accurate — no triggering ref was found on unmodified code across the probed shapes or the full suite. Task 2 therefore used the non-null-by-construction design (Path A): every `UnrepresentableInfo` built in a leaf branch names its own construct, so `construct` is non-null whenever the result itself is non-null, `fallbackConstruct` is genuinely dead, and it was removed (parameter, call-site argument, stale comment) rather than kept as a defensive `requireNotNull`.
- The probe worktree, its instrumentation, and `UnrepresentableNullnessProbeTest` were entirely scratch: removed with `git worktree remove --force` before Task 2 began; confirmed absent from the main tree (`git worktree list`, `git status --short`, and the 4 target files' `git diff --stat` were all clean before any Task 2 edit).
- The ~30 existing test call sites (`Scala3TypeMappingTest`, `TypeAliasMappingTest`, `AppliedGenericMappingTest`, `PlatformTypeAliasMappingTest`) and the reason-only production callers (`ClassDefMapping.kt`, `CompanionSynthesis.kt`) stay on `unrepresentableReason`/`unrepresentableConstruct`, now thin one-line delegates over `unrepresentableInfo`, so none needed to change.

## Deviations from Plan

None - plan executed exactly as written, including its own named branch point (Task 1's probe decided Path A, as the plan expected as the likely outcome).

## Verification Evidence

**Targeted 6-class counts, baseline (unmodified code) vs. after (post-merge):** identical in every class.

| Class | tests | failures | errors | skipped |
|---|---|---|---|---|
| ExtensionMappingTest | 9 | 0 | 0 | 0 |
| Scala3TypeMappingTest | 75 | 0 | 0 | 0 |
| TypeAliasMappingTest | 7 | 0 | 0 | 0 |
| AppliedGenericMappingTest | 7 | 0 | 0 | 0 |
| PlatformTypeAliasMappingTest | 5 | 0 | 0 | 0 |
| KotlinToScala3MapperTest | 35 | 0 | 0 | 0 |

**Full `:kettle-mapper:test` suite, after the merge:** `tests=445 skipped=0 failures=0 errors=0` (same 445 as the probe worktree's 446 minus its one added probe test).

**Warnings:** `:kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun --no-build-cache` gave `w:` count **6** both before and after (unchanged; all 6 are pre-existing unrelated test-file warnings, none naming a file this plan touched).

**Structural checks on `Scala3TypeMapping.kt`/`FunctionMapping.kt`/`KotlinToScala3Mapper.kt` after the merge:** `drf=1 info=1 cls=1 delegates=2 selfCall=0 recur=2 bangFM=0 bangK2S=0 kdocBang=0 fallback=0` — exactly one `DeepRecursiveFunction`, recursing via `callRecursive` (never a direct self-call), one `UnrepresentableInfo` data class with a non-null `construct`, two delegates, zero `!!` in either call-site file, zero remaining `fallbackConstruct` references.

**Reason-string verbatim check:** all 4 leaf reason-string fragments appear exactly once in both the commit's parent revision and the post-merge working file — every reason string was carried over character-identical.

**Commit:** `7d1f5e81` — `refactor(127-04): merge unrepresentableReason/Construct into one unrepresentableInfo`, touching exactly the 4 planned files, no test file included, zero GSD-style citations in its added lines.

## Issues Encountered

Gradle's class-level JUnit5 parallelism (`kettle-mapper/build.gradle.kts`'s `junit.jupiter.execution.parallel.mode.classes.default=concurrent`) misattributed the probe test's own `System.err` println output to sibling test classes' JUnit XML `system-err` blocks when the whole module ran concurrently, rather than to the probe test's own XML (which came back empty in that mode). Re-running the probe test in isolation (`--tests` naming only it) showed the full, correctly-attributed output. All 9 `PROBE-SHAPE` lines were recovered either way (isolated run, or scattered across sibling XMLs in the concurrent run) — a known Gradle/JUnit5 output-capture quirk under concurrent test-class execution, not a loss of evidence.

## Next Phase Readiness

This plan's wave-1 scope (INVARIANT-05, four files, one commit) is complete and independently verified. Per the orchestrator's instructions, this plan does not touch `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, or `.planning/ROADMAP.md` — Plan 05 (the closing gate) performs all phase-level bookkeeping, including ticking `INVARIANT-05` complete, after all 4 wave-1 plans have landed.

---
*Phase: 127-remaining-requirenotnull-invariant-fixes*
*Completed: 2026-11-06*

## Self-Check: PASSED

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - FOUND
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - FOUND
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - FOUND
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` - FOUND
- Commit `7d1f5e81` - FOUND in `git log --oneline --all`
- `git worktree list` shows no leftover `wt-127-04-probe` entry
- `git status --short` shows no modified/untracked file in `kettle-mapper/src` (only the pre-existing `.metals/`/`.openidea/` IDE scratch and this SUMMARY.md itself, prior to its own commit)
