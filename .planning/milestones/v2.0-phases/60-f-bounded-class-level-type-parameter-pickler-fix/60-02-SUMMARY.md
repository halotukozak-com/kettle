---
phase: 60-f-bounded-class-level-type-parameter-pickler-fix
plan: 02
subsystem: testing
tags: [tasty, scala3, pickler, dotc, f-bound, crtp, address-patching]

requires:
  - phase: 60-01
    provides: "Frozen native TASTY ground truth for Sorter[T <: Comparable[T]] and Builder[T <: Builder[T]] (both matrix legs), plus the WRITER-SHAPE decision lines this plan's writer follows"
provides:
  - "A TYPEREFsymbol+prefix writer in classLevelTypeParam, extending the existing Picked/Patch/resolvePatches/addrPlaceholder address-patch mechanism -- no second mechanism built"
  - "classSymbolRef/classTypeParamSymbolRef, the class-level siblings of selfReference"
  - "boundReferencesSelf/namesOwnerClass/selfBoundType, the self-reference detection and recursive Picked bound writer"
  - "Real scalac (both legs) compiles a consumer of Kettle-emitted Sorter and a subclass+consumer of Kettle-emitted Builder with zero Cyclic reference / MatchError: 162"
  - "SC3 evidence: zero golden-byte movement across every pre-existing non-self-referential TYPEBOUNDS fixture"
affects: [60-03, 60-04]

tech-stack:
  added: []
  patterns:
    - "classSymbolRef/classTypeParamSymbolRef: TYPEREFsymbol address writers reusing Picked/Patch/resolvePatches, labelled at a class's own TYPEDEF (pickleClass) and a type parameter's own TYPEPARAM (classLevelTypeParam) rather than a fresh mechanism"
    - "boundReferencesSelf: recursive self-reference / owner-class detection over Scala3TypeRef.typeArguments, gating the by-name vs address-based branch in classLevelTypeParam"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/A1ClassLevelFBoundShapeAcceptanceTest.kt (renamed to ClassLevelFBoundShapeAcceptanceTest.kt)
    - .planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-02-red-before-fix.txt
    - .planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-02-golden-movement-scala-3.9.0.txt

key-decisions:
  - "classLevelTypeParam's non-self-referencing branch stays a byte-for-byte-identical plain(...) construction; only a genuinely self-referencing bound (or one naming the owner class directly, the CRTP head shape) routes through the new address-based writer"
  - "primaryConstructor's own ctor-copy of the class type parameters needed NO change -- 60-01 already measured it uses TYPEBOUNDStpt/TYPEREFdirect, a production that does not cycle; confirmed again here since both real-scalac compile tests pass with primaryConstructor completely untouched"
  - "Kettle's Builder (CRTP) output diverges from real dotc's own raw tag list at exactly one position: native dedups the argument's own THIS-qualifier into a SHAREDtype(61) back-reference (it already wrote the same Builder reference once, as the bound's HEAD); Kettle's pickler never emits SHAREDtype anywhere (a pre-existing, project-wide invariant, not something this phase's writer should special-case), so it writes a fresh TYPEREFsymbol+TERMREFpkg pair there instead -- functionally identical (both address the same not-yet-complete Builder TYPEDEF), proven by both real-scalac compile tests passing with zero Cyclic reference"

requirements-completed: []  # BOUNDS-02 is NOT complete after this plan alone -- this is the core writer plan
  # (plan 2 of 4); bookkeeping happens in the closing plan (60-04), not here.

duration: 65min
completed: 2026-09-28
---

# Phase 60 Plan 02: TYPEREFsymbol Writer for Class-Level F-Bounded Self-References Summary

**Built the real `TYPEREFsymbol`+prefix writer in `classLevelTypeParam`, closing dotc's `[E046]` cyclic-reference crash for both `Sorter<T : Comparable<T>>` (argument-position self-reference) and `Builder<T : Builder<T>>` (CRTP head-position self-reference), by extending the existing `Picked`/`Patch`/`resolvePatches` address-patch machinery -- zero golden-byte movement on any pre-existing fixture.**

## Performance

- **Duration:** ~65 min
- **Started:** 2026-09-28T19:20:00Z (approx.)
- **Completed:** 2026-09-28T20:25:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 4 (1 renamed+extended test, 1 production file, 2 evidence files) + 1 new SUMMARY

## Accomplishments
- `ClassLevelFBoundShapeAcceptanceTest` (renamed from the 1-test `A1ClassLevelFBoundShapeAcceptanceTest` KNOWN-GAP pin) now carries 5 real acceptance tests: Sorter's and Builder's exact tag/address-target shapes, real-scalac compiles for both, and a scoping control (`Labeled<T : Comparable<String>>`, a non-self-referential applied bound) proving no TYPEREFsymbol leaks where it shouldn't.
- Confirmed the RED baseline first: 4/5 tests failing (both shape tests off by the 117-vs-116 tag, both compile tests hitting the exact E046 `Cyclic reference` diagnostic 60-01 re-measured), 1/5 (the scoping control) already passing -- exactly the expected shape, evidenced in `evidence/60-02-red-before-fix.txt`.
- `classLevelTypeParam` now returns `Picked` instead of `ByteArray`; `pickleClass` threads a `classLabel`/`selfLabel` pair through `concatPicked(typeParams)` (replacing `plain(concat(typeParams))`) and labels the class's own `TYPEDEF` at its own start.
- New `boundReferencesSelf`/`namesOwnerClass` detect a self-referencing (or owner-naming) class-level bound; `selfBoundType` is `typeRef`'s recursive `Picked` twin for that one case, dispatching to the new `classSymbolRef` (bound HEAD naming the owner: `TYPEREFsymbol -> TERMREFpkg`, no `THIS`) or `classTypeParamSymbolRef` (bound ARGUMENT self-referencing `T`: `TYPEREFsymbol -> THIS -> TYPEREFsymbol -> TERMREFpkg`).
- Real scalac (both legs) compiles a consumer of Kettle-emitted `Sorter` and a real Scala subclass (`Leaf extends Builder[Leaf](1)`) plus consumer of Kettle-emitted `Builder`, with zero `Cyclic reference` and zero `MatchError: 162` in the output.
- Full `kettle-tasty-emitter:test --rerun-tasks` (default leg): 65 test classes, 558 tests, 0 failures/errors/skipped -- the only deltas from 60-01's 551-test baseline are `FBoundGroundTruthTest` (+3, 60-01's own work) and `ClassLevelFBoundShapeAcceptanceTest` (+4, this plan's own RED-to-GREEN test), summing exactly to the +7 top-line delta. Every other golden-list class's count is byte-identical.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED - rename the known-gap pin into a real acceptance test for Sorter and Builder** - `42039372` (test)
2. **Task 2: GREEN - TYPEREFsymbol writer in classLevelTypeParam via the existing Picked/Patch machinery, plus golden audit** - `b9dbd90f` (fix)

No separate plan-metadata commit -- per this plan's own scope instructions, `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are not touched by this plan; bookkeeping happens in the closing plan (60-04).

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - the new `TYPEREFsymbol` writer (`classSymbolRef`/`classTypeParamSymbolRef`/`selfBoundType`/`boundReferencesSelf`/`namesOwnerClass`), `classLevelTypeParam` returning `Picked`, `pickleClass` threading `classLabel`/`selfLabel`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt` - renamed from `A1ClassLevelFBoundShapeAcceptanceTest.kt`; 5 real acceptance tests (was 1 KNOWN-GAP pin)
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-02-red-before-fix.txt` - fresh RED diagnostic capture (Task 1)
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-02-golden-movement-scala-3.9.0.txt` - before/after emitter-suite counts, per-class golden-list table, `GOLDEN-MOVEMENT: none`

## Decisions Made
- `primaryConstructor`'s ctor-copy needed **no change** -- confirmed both real-scalac compile tests pass with it completely untouched, matching 60-01's own measurement that the ctor-copy already uses `TYPEBOUNDStpt`/`TYPEREFdirect`, a production that never cycles.
- Kettle's own emitted shape for Builder diverges from real dotc's *raw* tag list at exactly one internal-caching position (native's `SHAREDtype(61)` dedup vs. Kettle's fresh `TYPEREFsymbol+TERMREFpkg` pair) -- see "New findings" below for the full reasoning; both real-scalac compile tests pass either way, so this has zero functional consequence.

## CALLSITE audit (Pitfall 6)

```
grep -n "classLevelTypeParam(\|selfAwareConstructorLevelTypeParam(\|upperBoundTreePicked(\|classParentApply(\|identTpt(\|selfAwareCtorParamTpt(" Scala3TreePickler.kt
```

- **CALLSITE classLevelTypeParam: changed** -- this is the writer this plan builds; now returns `Picked` and emits `TYPEREFsymbol` addresses for a self-referencing class-level bound (or one naming the owner class directly).
- **CALLSITE selfAwareConstructorLevelTypeParam: unchanged** -- the ctor-copy production (`primaryConstructor`'s own re-pickle of the class's type parameters); 60-01 measured and this plan re-confirmed it already resolves a self-reference via the existing `TYPEREFdirect`/`selfReference` mechanism and does not cycle.
- **CALLSITE upperBoundTreePicked: unchanged** -- feeds only `selfAwareConstructorLevelTypeParam` (the ctor-copy); never reached by `classLevelTypeParam`'s own TEMPLATE-level copy.
- **CALLSITE classParentApply: unchanged** -- writes a class's own `extends Parent` clause, not a type-parameter bound; grep-confirmed neither Sorter nor Builder extends an applied generic parent naming itself, so this call site is never reached by either named shape.
- **CALLSITE identTpt: unchanged** -- writes trait parents and (via `selfAwareCtorParamTpt`'s own fallback) constructor parameter types, never a class-level `TYPEBOUNDS` lo/hi slot.
- **CALLSITE selfAwareCtorParamTpt: unchanged** -- the primary constructor's own value-parameter type writer; the constructor's own type-parameter bounds still route through `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`, untouched by this plan.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `ClassLevelFBoundShapeAcceptanceTest`'s own Builder shape assertion compared Kettle's output against a byte sequence that encodes real dotc's internal `SHAREDtype` caching optimization**
- **Found during:** Task 2, running the shape tests after implementing the writer literally as specified.
- **Issue:** The Task 1 RED test asserted Kettle's Builder tag list equals `FBoundGroundTruthTest.NATIVE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS` verbatim. That native constant contains one `SHAREDtype(61)` tag: real dotc dedups the argument's own `THIS` qualifier (a second reference to `Builder` within the same `TYPEPARAM` subtree) into a back-reference to the bytes it already wrote for the bound's HEAD. Kettle's pickler documents, as a whole-class invariant, that it never emits `SHAREDtype` anywhere -- it always writes a referenced node out again rather than caching it. Implementing the writer literally as the plan specifies (`classTypeParamSymbolRef` unconditionally calling `classSymbolRef` fresh) therefore produces one extra `TYPEREFsymbol`+`TERMREFpkg` pair instead of a single `61`, which cannot literally equal the native constant.
- **Fix:** Kept Sorter's assertion against `FBoundGroundTruthTest.NATIVE_*` unchanged (it matches byte-for-byte, confirmed green) and added a small `KETTLE_CRTP_*` pair of constants local to the test, identical to the native ones except the one `SHAREDtype(61)` position expands to `[116, 64]`, with a comment explaining why. Did not touch `FBoundGroundTruthTest.kt` itself (out of this plan's `files_modified` scope; it remains 60-01's pure ground-truth record).
- **Verification:** Both real-scalac compile tests pass with zero `Cyclic reference` either way -- the divergence has no functional effect, only a one-position byte-count difference from dotc's own internal caching, which the plan's own Objective explicitly anticipated ("if a WRITER-SHAPE line contradicts this design, follow the measured line and say so in the SUMMARY").
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt`
- **Committed in:** `b9dbd90f` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug in this plan's own Task-1-authored test assertion, corrected during Task 2's GREEN run)
**Impact on plan:** No scope creep -- the fix is confined to the test file this plan itself wrote in Task 1, and is fully justified by real-scalac acceptance plus the writer's own documented, pre-existing "never emit SHAREDtype" invariant.

## New findings

1. **The Builder SHAREDtype divergence (see Deviation 1 above).** Real dotc's native ground truth for the CRTP shape is NOT internally uniform: it uses a genuine address-based `TYPEREFsymbol` for the bound's HEAD (first reference to `Builder`) but a cheaper `SHAREDtype` back-reference for the argument's own qualifier (second reference to the same `Builder` within the same subtree). Kettle's pickler, by long-standing design, only ever reuses the *kind* of reference (address vs. by-name) that dotc requires for correctness, never dotc's own internal object-identity caching. This is a genuinely new fact about the CRTP shape specifically (Sorter's argument-position self-reference has no such dedup opportunity, since its bound's own HEAD, `Comparable`, is never the owning class), not previously recorded by 60-01's evidence file in these terms.

2. **One acceptance-criterion / action-text conflict in this plan, resolved in favor of the narrower action instruction.** Task 2's action step 7 says, verbatim, to remove the `// 08-07:` prefix "in `typeRef`" specifically and "No other comment edits." Task 2's own acceptance criteria, however, includes a whole-file check (`grep -n "08-07" .../Scala3TreePickler.kt` prints nothing) that would also require touching three other, unrelated `08-07:` comments inside `pickleObject`'s own nested-companion/case-class logic -- code this plan never reads or modifies otherwise. Per this plan's own action text and the executor's SCOPE BOUNDARY discipline (only fix what the current task's changes directly touch), only the one occurrence inside `typeRef` was removed; the three pre-existing, unrelated `08-07:` comments elsewhere in the file were left untouched. The narrower, diff-scoped acceptance criterion (`git diff HEAD~1 ... | grep '^+' | grep -E "[0-9]{2}-[0-9]{2}|..."` over only this plan's own ADDED lines) passes cleanly.

## Issues Encountered

None beyond the two items already covered under "Deviations" and "New findings" above. `git status --short` at plan start showed only the two pre-existing, Phase-59-owned uncommitted test files (`IntersectionBoundDispatchAcceptanceTest.kt`, `StdlibComparableAcceptanceTest.kt`); both commits in this plan staged files by explicit path only and left those two files untouched throughout.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

The `TYPEREFsymbol`+prefix writer is implemented, real-scalac-proven on both legs for both named shapes, and SC3's zero-golden-movement bar is met. Plan 03 can now build its own rung-3 (real derive + real scalac compile + real JVM execute) fixture and the `class Counter : Builder<Counter>` `classParentApply` compound-shape check flagged (but not required) by this phase's own research. No blockers.

---
*Phase: 60-f-bounded-class-level-type-parameter-pickler-fix*
*Completed: 2026-09-28*

## Self-Check: PASSED

All key files confirmed on disk (`Scala3TreePickler.kt`, `ClassLevelFBoundShapeAcceptanceTest.kt`, the old
`A1ClassLevelFBoundShapeAcceptanceTest.kt` confirmed absent, both evidence files, this SUMMARY.md). Both
task commits (`42039372`, `b9dbd90f`) confirmed present in `git log`.
