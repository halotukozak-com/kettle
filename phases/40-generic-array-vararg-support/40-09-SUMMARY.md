---
phase: 40-generic-array-vararg-support
plan: 09
subsystem: compiler-emitter
tags: [scala3, tasty, targetname, vararg, pickler, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 40-generic-array-vararg-support (plan 40-08)
    provides: "VERDICT: @targetName WORKS across separate compilation (both matrix legs), plus the exact
      real TASTY byte shape of @targetName on a DEFDEF for this plan's pickler to mirror"
provides:
  - "VarargOverloadDisambiguation: the one shared, deterministic decision (descriptorsOf/keyOf/targetNames)
    both the pickler and RuntimeBackingSpec's forwarder now consult to decide which same-named vararg
    overloads need a distinct real JVM name"
  - "Scala3TreePickler.targetNameAnnotation: real @scala.annotation.targetName pickling on a DEFDEF, in the
    byte shape plan 40-08 measured from real scalac"
  - "a real-dotc round trip proving Kettle-written TASTY carrying two colliding vararg overloads compiles
    T* on both under -Werror, on both matrix legs, resolving to two distinct real JVM names"
affects: [40-10-PLAN.md, 40-11-PLAN.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "one pure, deterministic decision function living at the module root (dev.kettle.emitter), consulted
      by both dev.kettle.emitter.pickle and dev.kettle.emitter.classfile with neither depending on the
      other -- the shape a shared cross-cutting compile-time decision should take in this codebase"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TargetNameAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "The pickled @targetName annotation shape matched plan 40-08's captured reference in every structural
    respect this pickler's own existing conventions already cover (ANNOTATION -> TYPEREF(targetName) ->
    APPLY -> SELECTin(<init>) -> STRINGconst, built exactly like the pre-existing annotation()/
    constructorApply() pair) -- the one difference the reference dump shows (real scalac's own printer
    displaying the ctor's first NEW-target type tree as an IDENTtpt wrapper, the second as a SHAREDtype
    address back-reference) is real dotc's own address-compression optimization on its OWN output, not a
    grammar requirement; Kettle's pickler already writes every such pair as two literal, non-shared TYPEREF
    occurrences (the pre-existing annotation()/constructorApply() convention, invariant 1), and Task 3's
    real-dotc round trip proves a real dotc reader accepts that literal form unchanged. No adjustment was
    needed beyond following the plan's own sketch."
  - "VARARG-01 is deliberately NOT ticked by this plan, matching plan 40-08's own precedent -- this plan
    closes only the TASTY-emission half (no emitted bytecode changes yet); plan 40-10 owns the
    runtime-backing half, and only plan 40-11 (closing) makes the VARARG-01 bookkeeping call, gated on real
    http4k execution actually passing."

requirements-completed: []  # VARARG-01 deliberately not ticked here -- see key-decisions

# Metrics
duration: ~50min
completed: 2026-09-16
---

# Phase 40 Plan 09: TASTY-Emission Half of @targetName Disambiguation Summary

**One shared `VarargOverloadDisambiguation` decision now drives a real `@scala.annotation.targetName` TASTY annotation, proven end to end against real `dotc` on both matrix legs**

## Performance

- **Duration:** ~50 min
- **Tasks:** 3 completed
- **Files modified:** 2 (production) + 3 (test, one new per task 1/3 plus a shared task-1/2 test file)

## Accomplishments
- `VarargOverloadDisambiguation` (`dev.kettle.emitter` module root): `descriptorsOf`/`keyOf`/`targetNames` -- the descriptor-pair computation moved out of `RuntimeBackingSpec` (now exists exactly once in the repository), plus a deterministic, order-independent collision decision that declines when a proposed disambiguated name would itself collide with a sibling
- `Scala3TreePickler.targetNameAnnotation` + a defaulted `defDef(..., targetName: String? = null)` parameter: a real `@scala.annotation.targetName("...")` `ANNOTATION` written after the flags block (mirroring `pickleClass`'s own flags-then-annotations order), a true no-op (zero extra bytes) when no target name applies
- `pickleObject` computes `VarargOverloadDisambiguation.targetNames(obj.methods)` exactly once per object and looks each method's own entry up by `keyOf` -- the class-member `DEFDEF` path (`cls.methods.map { defDef(it, cls) }`) is untouched
- `TargetNameAcceptanceTest`: a real-`dotc` round trip over a hand-built `$package` facade carrying `merge(String*)`/`merge(Integer*)` (both Seq-shaped-facade-descriptor colliding) -- real `dotc`, on BOTH matrix legs (3.9.0, 3.3.8), accepts the Kettle-written TASTY, compiles a separately-written consumer's `T*` calls to both overloads under `-Werror`, and the consumer's own compiled bytecode references the two distinct real names (`merge$vararg$String` / `merge$vararg$Integer`), never the bare, ambiguous `merge`
- Zero ground-truth test edits anywhere in `kettle-tasty-emitter/src/test` (`git diff --stat` confirms no `*GroundTruthTest.kt` changed), and the full module suite stays green throughout -- the move and the new annotation path are both behaviour-preserving for every non-colliding shape
- Frozen boundary: `git diff --name-only` against the pre-plan commit shows changes ONLY under `kettle-tasty-emitter/`; `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-compiler-plugin`/`kettle-testkit` are all untouched (confirmed empty diff)

## Task Commits

Each task was committed atomically:

1. **Task 1: One shared, deterministic collision decision -- VarargOverloadDisambiguation** - `a4034972` (feat)
2. **Task 2: Pickle @scala.annotation.targetName on a DEFDEF, driven by the shared decision** - `dd6611a9` (feat)
3. **Task 3: Real-dotc round trip over Kettle-written TASTY -- two colliding vararg overloads, both callable with T*** - `639533b1` (test)

**Plan metadata:** (this commit) `docs(40-09): complete TASTY-emission half of @targetName disambiguation`

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` - the shared decision (new file, module root)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - deleted the private `ForwarderDescriptors`/`forwarderDescriptors`, re-pointed both call sites at `VarargOverloadDisambiguation.descriptorsOf`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `targetNameAnnotation`, `defDef`'s new `targetName` parameter, `pickleObject`'s one-per-object `targetNames` computation
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt` - Task 1's behavior-bullet coverage plus Task 2's byte-shape tests (non-colliding no-op, colliding positive)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TargetNameAcceptanceTest.kt` - Task 3's real-dotc round trip (new file)

## Decisions Made
- See frontmatter `key-decisions` for the pickled-shape-matched-the-reference decision and the VARARG-01 bookkeeping decision.
- Task 2's "byte-identical to HEAD" and "positive byte-shape" tests are structural/tag-level checks (determinism plus `TastyFormat.ANNOTATION()`/`STRINGconst()` tag-byte occurrence counts and name-table interning checks) rather than a full TASTY grammar decode -- the authoritative, unambiguous proof that the byte shape is genuinely correct is Task 3's real-`dotc` round trip, which is what actually reads and accepts the bytes.
- The now-unused local `typeParamBounds` val at `RuntimeBackingSpec`'s `methodForwarders` call site was removed entirely (not merely left dead) since `VarargOverloadDisambiguation.descriptorsOf` computes it internally and nothing else in that scope read it -- confirmed by a repo-wide grep before removing it.

## Deviations from Plan

None - plan executed exactly as written. The one thing flagged for possible adjustment (Task 2's action item 1, "if [the byte shape] differs from the sketch below in ANY way, follow the evidence") did not require any adjustment: the plan's own sketch, modeled on the pre-existing `annotation`/`constructorApply` pair, already matches the reference shape's grammar exactly; the only difference in the raw scalac-authored dump (an `IDENTtpt` wrapper on the ctor's first occurrence, a `SHAREDtype` address back-reference on its second) is real dotc's own address-compression choice on ITS OWN output -- not a requirement Kettle's writer must reproduce, since Kettle never writes `SHAREDtype`/`TYPEREFsymbol`/`TERMREFdirect` back-references at all (invariant 1: every such reference is instead written out again, by name, as a plain literal repeat) -- exactly the same substitution the pre-existing `annotation`/`constructorApply` writers already use successfully today.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- **GO for plan 40-10**: the TASTY half of `@targetName` disambiguation is proven end to end against real `dotc` on both matrix legs. Plan 40-10 can now build the runtime-backing half -- making the facade's real forwarder method(s) actually be compiled under the names this TASTY now declares -- reusing `VarargOverloadDisambiguation.targetNames`/`keyOf` as its own single source of truth for which forwarder(s) need renaming, with no new collision-detection logic of its own.
- No emitted-bytecode behaviour changed by this plan: `:kettle-testkit:test --tests "*VarargFixtureTest*"` (the fixture with no colliding overload) stays green, confirming the decision function returns an empty map for it, as expected.
- No blockers.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 6 claimed files found on disk (2 new production/test source files, 1 new acceptance test file, the 2
modified production files, this summary); all 3 claimed task commit hashes (`a4034972`, `dd6611a9`,
`639533b1`) found in `git log`.
