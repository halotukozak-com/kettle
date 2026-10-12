---
phase: 81-json-any-candidate-completion-crash-fix
plan: 03
subsystem: mapper/emitter
tags: [kotlin, scala3, tasty, http4k, jackson, companion, any-candidate-completion, module-facade]

# Dependency graph
requires:
  - phase: 81-02
    provides: "SPIKE VERDICT: candidate A confirmed (companion type-handle synthesis)"
provides:
  - "Every top-level Kotlin class/interface/data class with a companion maps to a Scala companion object that declares a member-less nested class named after the Kotlin companion plus a field-backed val of that type, so Owner.Companion resolves in both type and value position and erases to the real Owner$Companion"
  - "Two previously-unknown runtime-backing gaps found and fixed while flipping the real-JVM acceptance tests: a data class's companion handle had no field-forwarder wiring on CaseClassRuntimeBacking's module class, and ModuleFacadeRuntimeBacking's super-init resolution could be shadowed by either a kotlinc default-arg-dispatch sibling ctor or Kettle's own CtorDefaultForwarderRuntimeBacking-patched reduced-arity ctor"
  - "The 81-01 RED acceptance tests (JsonCompletionConsumerProofTest's 3 real-http4k tests, CompanionFixtureTest's WitnessProbe) are GREEN on both Scala matrix legs with assertion strings unchanged"
affects: [81-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A super-init candidate scan over a real parent class's accessible <init> methods must treat BOTH kotlinc's own default-arg-dispatch sibling ctor AND any Kettle-synthesized CtorDefaultForwarderRuntimeBacking reduced-arity ctor as non-competing siblings of the one real full-arity ctor, not as independent ambiguous candidates -- the real ctor is identified by matching 'params + (int, DefaultConstructorMarker)' against a genuinely-declared dispatch sibling, never by guessing."
    - "A companion's field-backed type-handle val needs explicit fieldForwarders wiring on EVERY module-class-building runtime backing that can host a companion (CaseClassRuntimeBacking as well as ModuleFacadeRuntimeBacking's existing CompanionFieldRuntimeBacking) -- adding a new objectDef.values entry is necessary but not sufficient without that wiring."

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionHandleMappingTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt

key-decisions:
  - "The companion type-handle mechanism (withCompanionHandle) is the single fix for both the type-position (json(WsMessage$Companion) signature completion) and value-position (WsMessage.Companion as an expression) halves of the bug, confirming Plan 02's spike verdict (candidate A) end to end on a real JVM."
  - "Open Question 1 (RESEARCH.md) resolved YES: the literal .Companion-suffixed spelling works for BOTH type and value position, not just the bare-module-object spelling -- confirmed by CompanionValueProbe's real-JVM `ws=true|body=true` (reference equality against the real Kotlin companion instance)."
  - "Open Question 2 (the real cross-unit module-type-reference TASTY shape) resolved empirically: the nested-class-plus-field-backed-val shape round-trips correctly through real dotc pickling/unpickling with zero special-casing beyond withCompanionHandle; no separate TASTY-pickler change was needed."
  - "Open Question 3 (whether CompanionFieldRuntimeBacking's existing field-read mechanism needed extension) resolved: the mechanism itself needed NO change for plain-class/interface companions, but an entirely separate module-class builder (CaseClassRuntimeBacking, used for data-class companions) was missing the equivalent fieldForwarders wiring -- found and fixed as its own bug, not an extension of CompanionFieldRuntimeBacking."

requirements-completed: []

# Metrics
duration: ~5h (includes two full root-cause investigations into real-JVM NoSuchMethodError failures not anticipated by the plan)
completed: 2026-10-12
---

# Phase 81 Plan 03: Companion Type-Handle Mapper Fix Summary

**Mapper now synthesizes a member-less nested class + field-backed val for every Kotlin companion, letting `Owner.Companion` resolve in both type and value position on a real JVM -- flipping all 4 real-http4k/synthetic RED acceptance tests GREEN on both Scala 3.9.0/3.3.8 legs, after finding and fixing two previously-unknown runtime-backing gaps (case-class companion field-forwarder wiring, and Kettle's own ctor-default-forwarder patch shadowing module-facade super-init resolution).**

## Performance

- **Duration:** ~5h across two executor sessions (first session hit a rate limit mid-Task-3; this session resumed, found the real-JVM run still failing on a previously-undiscovered bug, root-caused and fixed it, then completed verification)
- **Completed:** 2026-10-12
- **Tasks:** 3 (all complete)
- **Files modified:** 7 (1 created, 6 modified)

## Accomplishments

- `KotlinToScala3Mapper.withCompanionHandle` declares, inside every top-level class/interface/data-class
  companion's Scala object, a member-less nested class named after the Kotlin companion (owner = the outer
  class) plus a `val` of that type backed by the real static companion field -- wired into
  `mapTopLevelClass`'s CLASS/INTERFACE branch after the existing nested-class/sealed-child copy.
- `CompanionHandleMappingTest.kt` pins the handle shape for plain class, interface, data class, a class with
  both a nested class and a companion, a custom-named companion (`Factory`), and the two negative cases
  (no companion; nested-classes-but-no-companion) -- all GREEN, zero edits needed after Task 2's fix landed.
- `Scala3TypeMappingTest` gained a GREEN-first pin confirming `KTypeRef("...", "WsMessage.Companion").toScala3()`
  already produces the correct owner-qualified shape, unchanged by this plan.
- `NestedClassMappingTest`'s companion-routing pin was updated (the plan's own anticipated, intentional
  change) from asserting an empty `nestedClasses` to asserting exactly one member-less `Companion` handle.
- Two real, previously-unknown bugs found and fixed while validating the fix against the real http4k jars:
  1. `CaseClassRuntimeBacking.moduleClass` never read `RuntimeBackingSpec.fieldForwarders`, so a data
     class's companion handle val typechecked but had no runtime backing at all.
  2. `ModuleFacadeRuntimeBacking.getterSourcedSuperInit`'s candidate-ctor scan could be shadowed by TWO
     different kinds of non-primary sibling constructor -- kotlinc's own default-arg-dispatch ctor (fixed
     first, `7d6d92c3`) and, discovered only once that fix was in place and the REAL http4k-format-jackson
     jar was derived end to end, Kettle's OWN `CtorDefaultForwarderRuntimeBacking`-patched reduced-arity
     ctor on the very same parent class (fixed second, `5ea3983f`). Both silently degraded the super-init
     resolution to `java.lang.Object`, dropping `ConfigurableJackson`'s entire inherited
     `AutoMarshallingJson` surface (`parse`, `json`, ...) from `Jackson`'s module facade -- a real
     `NoSuchMethodError: org.http4k.format.Jackson$.parse(String)` at the consumer's runtime, invisible to
     any skip-list diagnostic (resolveSuperInit declines silently, with no tracked skip reason).
- `JsonCompletionConsumerProofTest`'s 4 tests (1 Jackson-free control + the 3 formerly-RED tests) and
  `CompanionFixtureTest`'s `WitnessProbe` test are ALL GREEN on both Scala matrix legs, with every
  assertion string from 81-01 byte-for-byte unchanged (`git diff b97df0ab..HEAD -- JsonCompletionConsumerProofTest.kt`
  is empty).
- Nearest-regression suite (Arrow/RequestBody/Http4k/OkHttp consumer proofs, 31 tests) is fully green on
  both legs -- no regression from either fix.

## Task Commits

1. **Task 1: RED mapper unit tests for the companion handle + GREEN-first reference-side pin** - `498d1e53` (test)
2. **Task 2: GREEN -- synthesize the companion handle; triage existing mapper tests** - `9d019eec` (feat)
   - Real bug found validating Task 2: `dedb6b23` (test, RED pin) + `89afc16a` (fix) -- case-class companion
     field-forwarder wiring missing on `CaseClassRuntimeBacking`.
3. **Task 3: Flip the real-JVM acceptance tests GREEN + nearest regressions**
   - Real bug #1 found running the real acceptance suite: `7d6d92c3` (fix + RED pin in the same commit) --
     kotlinc's own default-arg-dispatch sibling ctor shadowing super-init resolution.
   - Real bug #2 found re-running the real acceptance suite after bug #1's fix: `5ea3983f` (fix + RED pin in
     the same commit) -- Kettle's own `CtorDefaultForwarderRuntimeBacking`-patched reduced-arity ctor
     ALSO shadowing super-init resolution, on the exact same real-world class (`ConfigurableJackson`).
   - No test-call-shape adjustment was needed once both production bugs were fixed: the plan's allowed
     Task-3-step-2 deviation path was never exercised.

**Plan metadata:** (this commit, below)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `withCompanionHandle`
  extension + wiring into `mapTopLevelClass`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionHandleMappingTest.kt` - new, 8 tests pinning
  the handle shape
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - GREEN-first reference-side pin
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt` - companion-routing pin updated
  (intentional, plan-anticipated)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` -
  `moduleClass` now reads `spec.fieldForwarders`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt` - RED pin for the
  above, now green
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` -
  `getterSourcedSuperInit` no longer shadowed by a kotlinc default-arg-dispatch ctor OR a Kettle-patched
  reduced-arity ctor
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` - two RED pins
  for the above (one per bug), now green

## Decisions Made

See `key-decisions` in frontmatter for the Open-Questions resolutions. Additionally: both production bugs
found during Task 3 were fixed in-band per Rule 1 (auto-fix bugs) with a RED unit pin committed in the SAME
commit as the fix, exactly as the plan's own Task 3 step 3 instructs ("fix in production code ... with a RED
unit pin first, never by weakening assertions") -- no user decision was required for either.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Case-class companion field-forwarder wiring missing on `CaseClassRuntimeBacking`**
- **Found during:** Task 2/3 validation (before the real-http4k run, while sanity-checking the data-class path)
- **Issue:** `CaseClassRuntimeBacking.moduleClass` only emitted `spec.forwarders`/`defaultForwarders`/
  `operatorAliases`, never `spec.fieldForwarders` -- so a data class's companion type-handle `val` (this
  plan's own new mechanism) typechecked but had no real bytecode backing it.
- **Fix:** Wired `fieldForwarders` into `CaseClassRuntimeBacking`'s module-class builder, mirroring
  `ModuleFacadeRuntimeBacking`'s own `CompanionFieldRuntimeBacking.verify`/`emitBody` loop.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt`
- **Verification:** RED unit pin (`dedb6b23`) failed before, passed after (`89afc16a`); full
  `:kettle-tasty-emitter:test` green.
- **Committed in:** `dedb6b23` (RED pin), `89afc16a` (fix)

**2. [Rule 1 - Bug] kotlinc's default-arg-dispatch sibling ctor shadowing `ModuleFacadeRuntimeBacking` super-init**
- **Found during:** Task 3's first real-JVM acceptance run, via `org.http4k.format.ConfigurableJackson(ObjectMapper, ContentType)`
- **Issue:** `getterSourcedSuperInit`'s candidate-ctor scan treated kotlinc's own default-arg-dispatch
  sibling constructor (`<real params>, int, DefaultConstructorMarker`) as a second, ambiguous candidate
  alongside the real one, so `resolveSuperInit` declined to `java.lang.Object` whenever a parent's primary
  ctor had any default-valued parameter -- silently dropping `Jackson`'s whole inherited
  `AutoMarshallingJson` surface.
- **Fix:** Excluded the dispatch-marker-shaped sibling from the candidate pool (already filtered by
  `isKotlinDefaultDispatchCtor`, confirmed correct and left as the first layer of the eventual fix).
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`
- **Verification:** `ModuleFacadeRuntimeBackingTest`'s new `GETTERSOURCED -- a Kotlin default-arg dispatch
  sibling ctor never shadows the real getter-satisfiable one` test, real-JVM invocation included.
- **Committed in:** `7d6d92c3`

**3. [Rule 1 - Bug] Kettle's own `CtorDefaultForwarderRuntimeBacking`-patched reduced-arity ctor ALSO shadowing super-init**
- **Found during:** Task 3's SECOND real-JVM acceptance run (after fix #2 landed, `WsJsonProbe`/`BodyJsonProbe`
  still threw `NoSuchMethodError: org.http4k.format.Jackson$.parse(String)` at execution, despite a clean
  compile and an EMPTY runtime-backing skip list)
- **Issue:** Root-caused via a scratch unit test feeding the real `ConfigurableJackson`/`Jackson` class bytes
  directly into `ModuleFacadeRuntimeBacking.apply` (confirmed super-init resolution succeeds on the
  UNPATCHED real class bytes), then instrumenting the real pipeline (temporary debug `println`s in the
  mapper, `RuntimeBackingSpec.allFor`, and `ModuleFacadeRuntimeBacking.apply`, all reverted before the
  final fix commit) to discover that by the time `ModuleFacadeRuntimeBacking.apply` reads
  `ConfigurableJackson`'s class bytes, `CtorDefaultForwarderRuntimeBacking` has ALREADY patched that same
  real class with an extra, genuinely accessible, reduced-arity `<init>` (one per omittable defaulted
  primary-ctor parameter) -- making `candidateCtorDescriptors.size == 2` again (the real full-arity ctor
  plus Kettle's own patch), so the exact same decline-to-`Object` path fired via a DIFFERENT sibling shape
  than fix #2 excludes. `ConfigurableJackson`'s own `ContentType` primary-ctor parameter has a Kotlin
  default value, making it a real trigger for this interaction.
- **Fix:** `getterSourcedSuperInit` now collects dispatch-marker-shaped siblings separately; when more than
  one non-dispatch candidate exists, it picks the SINGLE one whose own parameter list, with a trailing
  `(int, DefaultConstructorMarker)` appended, matches a genuinely-declared dispatch sibling on the class --
  identifying the real, full-arity kotlinc ctor without guessing, and never picking any OTHER
  (Kettle-synthesized, necessarily sibling-less) reduced-arity candidate. Genuine, unrelated ambiguity
  (no dispatch sibling present at all) still safely declines exactly as before.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`
- **Verification:** New `ModuleFacadeRuntimeBackingTest` case `GETTERSOURCED -- a Kettle-patched reduced-arity
  ctor sibling never shadows the real full-arity one`, confirmed RED against the pre-fix code (stashed and
  re-applied to prove it), GREEN after; full `:kettle-tasty-emitter:test` (all 30
  `ModuleFacadeRuntimeBackingTest` cases) green; the real `JsonCompletionConsumerProofTest`/
  `CompanionFixtureTest` suite green on both Scala legs; the 4-class regression suite green on both legs.
- **Committed in:** `5ea3983f`

---

**Total deviations:** 3 auto-fixed (all Rule 1 -- real bugs found by genuinely running the acceptance tests,
not by inspection). None were anticipated by the plan's own `<action>` text beyond the general "fix in
production code with a RED pin first" instruction in Task 3 step 3.
**Impact on plan:** All three fixes were necessary for SC1/SC2/SC3 to actually hold on a real JVM, not just
at compile time. No scope creep -- each fix is scoped to the exact mechanism the real measurement implicated,
with a RED unit pin proving the fix and a real-JVM acceptance run proving the end-to-end result.

## Issues Encountered

The second real-JVM acceptance run (Task 3) initially still failed with `NoSuchMethodError` on
`Jackson$.parse` despite an EMPTY runtime-backing skip list -- `resolveSuperInit`'s decline path records no
skip reason at all, so root-causing required direct instrumentation (a scratch unit test reproducing the
exact real class bytes in isolation, then temporary debug `println`s at three points in the real pipeline --
the mapper's `classParent` computation, `RuntimeBackingSpec.allFor`'s `parentInternalName` derivation, and
`ModuleFacadeRuntimeBacking.apply`'s `resolveSuperInit` call -- all reverted via `git diff`-verified clean
reapplication before committing the real fix). This confirmed the class bytes fed to super-init resolution
had already been patched (+109 bytes versus the original jar entry) by `CtorDefaultForwarderRuntimeBacking`
before `ModuleFacadeRuntimeBacking` ever saw them.

## User Setup Required

None.

## Next Phase Readiness

- Plan 81-04 (the closing plan) can now tick `JSONCOMPLETION-01` in `REQUIREMENTS.md` -- this plan
  deliberately left it Pending.
- Every acceptance criterion in the plan is met: both Scala legs, all 4 `JsonCompletionConsumerProofTest`
  tests plus `CompanionFixtureTest`'s `WitnessProbe` green, all 4 required measurement strings
  (`control:...`, `ws={"a":1}`, `body={"a":1}`, `ws=true|body=true`, `took:true|took-string:s|witness-tag`)
  confirmed in the real JUnit/evidence output, zero assertion-string edits, zero regressions across 31
  nearest-regression tests on both legs.
- Scope boundary (per plan): enum-class companions and companions of nested (non-top-level) classes are
  NOT given a handle by this change -- untouched, as scoped.
- Two newly-hardened `ModuleFacadeRuntimeBacking` super-init edge cases (kotlinc default-arg-dispatch ctor,
  Kettle's own ctor-default-forwarder patch) are now permanently regression-pinned and apply to EVERY future
  module-facade derivation whose real parent class has a defaulted primary-ctor parameter, not just Jackson.

---
*Phase: 81-json-any-candidate-completion-crash-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED
- FOUND: .planning/phases/81-json-any-candidate-completion-crash-fix/81-03-SUMMARY.md
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionHandleMappingTest.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
- FOUND commit: 498d1e53 (test: add failing companion type-handle mapping tests)
- FOUND commit: 9d019eec (feat: declare the Kotlin companion's own class and field as a type handle)
- FOUND commit: dedb6b23 (test: pin the missing case-class companion field-forwarder wiring)
- FOUND commit: 89afc16a (fix: wire fieldForwarders into CaseClassRuntimeBacking's module class)
- FOUND commit: 7d6d92c3 (fix: don't let a Kotlin default-arg dispatch ctor shadow the real super-init candidate)
- FOUND commit: 5ea3983f (fix: don't let Kettle's own reduced-arity ctor forwarder shadow the real super-init candidate)
