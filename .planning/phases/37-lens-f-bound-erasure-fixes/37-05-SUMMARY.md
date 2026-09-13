---
phase: 37-lens-f-bound-erasure-fixes
plan: 05
subsystem: emitter
tags: [erasure, generics, jvm-descriptors, f-bound, kotlinc, javap, runtime-backing]

# Dependency graph
requires:
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-03/37-04's LENS-01 closure freed this plan to work the same pickler/erasure
      territory independently -- no code dependency, just phase sequencing."
provides:
  - "A typeParamBounds: Map<String, Scala3TypeRef> parameter threaded through the documented duplicate
    pair JvmDescriptors.descriptorOf/methodDescriptor and JvmErasure.descriptorOf: a BOUNDED type-parameter
    reference now erases to its first bound's own raw erasure (matching real kotlinc+javap) instead of
    unconditionally to Object, with a proven non-recursion termination rule for a self-referential bound."
  - "RuntimeBackingSpec's module-facade method-forwarder call site (the ONE call site in scope) now supplies
    this map, computed from def.typeParams.associate { it.name to it.upperBound } -- the ctor-descriptor
    call sites and JvmErasure.overloadKey deliberately keep the empty-map default."
  - "Fresh, this-session kotlinc 2.0.21 + javap ground truth for a self-referencing F-bound, an unbounded
    control, and an ordinary non-self-referencing bound control, confirming 37-RESEARCH.md's prior claim
    verbatim, with zero unexpected byte movement across kettle-tasty-emitter."
affects: [37-06, 37-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Non-recursion-by-construction: a recursive erasure lookup passes an EMPTY bounds map to its own
      recursive call rather than threading the same map through, making infinite recursion on a
      self-referential bound (a bound that is itself a bare type-parameter ref) structurally impossible
      without any depth counter or visited-set."
    - "Deliberate, hand-mirrored duplicate pair (JvmDescriptors.kt / JvmErasure.kt) kept in lockstep by
      changing both files identically in the same commit, per each file's own file-KDoc contract."

key-files:
  created:
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-05-golden-movement-scala-3.8.4.txt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt

key-decisions:
  - "The RED test's `comparableOfT` fixture is built directly as `Scala3TypeRef(\"java.lang\", \"Comparable\",
    ...)`, not `Scala3TypeRef(\"kotlin\", \"Comparable\", ...)`. This exercises descriptorOf's own mechanism
    correctly and matches the exact javap-measured target string, but it does NOT reflect what
    KotlinToScala3Mapper.mapTypeParam actually produces today for a real `T : Comparable<T>` bound (see
    Issues Encountered below) -- flagged explicitly for plan 37-06."
  - "Only RuntimeBackingSpec's method-forwarder branch (~line 691) was threaded. The three ctor-descriptor
    call sites (~853/~894/~922) and JvmErasure.overloadKey (the DEFARG-02 collision guard) deliberately keep
    the empty-map default, per 37-RESEARCH.md's own 'Anti-Patterns to Avoid' -- confirmed by
    `grep -c typeParamBounds RuntimeBackingSpec.kt` == 2 (no speculative widening)."
  - "The non-recursion rule is `descriptorOf(bound, emptyMap())` -- the recursive call after a bound lookup
    always passes an EMPTY map, never the original typeParamBounds. This is a structural (not merely
    tested) guarantee: a self-referential bound (a bound that is itself a bare type-parameter ref) can
    resolve at most ONE level before falling through to Object, with no possibility of an infinite loop."

requirements-completed: []

# Metrics
duration: 40min
completed: 2026-09-13
---

# Phase 37 Plan 05: FBOUND-01 bound-aware erasure Summary

**A bounded method type parameter now erases to its first bound's own raw erasure (`Ljava/lang/Comparable;`),
not `Object`, in `JvmDescriptors`/`JvmErasure`'s duplicate erasure table and in `RuntimeBackingSpec`'s
module-facade forwarder descriptor -- with real kotlinc+javap ground truth re-measured this session and zero
unexpected byte movement.**

## Performance

- **Duration:** ~40 min
- **Started:** 2026-09-13
- **Completed:** 2026-09-13
- **Tasks:** 3/3 completed
- **Files modified:** 3 source files (JvmDescriptors.kt, JvmErasure.kt, RuntimeBackingSpec.kt) + 1 test
  file; 2 evidence files created

## Accomplishments

- Re-measured kotlinc 2.0.21 + javap ground truth this session (not cited from 37-RESEARCH.md alone) for
  three probes: a self-referencing F-bound (`T : Comparable<T>` -> `(Ljava/lang/Comparable;...)`), an
  unbounded control (`T` -> `(Ljava/lang/Object;...)`), and an ordinary non-self-referencing bound control
  (`T : Named` -> `(LNamed;)LNamed;`). All three confirm 37-RESEARCH.md's prior claim verbatim -- no
  discrepancy.
- Landed a `typeParamBounds: Map<String, Scala3TypeRef> = emptyMap()` parameter on both halves of the
  documented duplicate pair (`JvmDescriptors.descriptorOf`/`methodDescriptor` and `JvmErasure.descriptorOf`),
  changed byte-for-byte identically in both files (confirmed by direct comparison: same signature, same
  `isTypeParamRef` bound-lookup branch, same nested/primitive/alias/applied branches -- differing only in
  the `require(...)` message text, exactly as the pre-existing duplicate already did).
- Threaded the map into `RuntimeBackingSpec`'s module-facade method-forwarder call site (the ONE call site
  the plan scoped in), via `def.typeParams.associate { it.name to it.upperBound }`. Left every other call
  site (three ctor-descriptor sites, `JvmErasure.overloadKey`) on the empty-map default, confirmed by
  `grep -c typeParamBounds RuntimeBackingSpec.kt == 2`.
- 5 new RED-then-GREEN unit tests in `JvmDescriptorsTest` pin the exact target behavior, including the
  non-recursion termination rule for a self-referential bound (`U`'s own bound is `U`).
- Golden-byte-movement audit: 55 test classes / 446 tests / 0 failures / 0 errors post-fix vs. 55/441/0/0
  pre-fix (37-01's own post-fix baseline) -- the only delta is `tests: +5`, fully accounted for by this
  plan's own new `JvmDescriptorsTest` cases. `UNEXPECTED: 0`.

## Task Commits

Each task was committed atomically:

1. **Task 1: re-measure kotlinc's real erasure, write RED descriptor unit tests** - `e56b1b1` (test)
2. **Task 2: thread typeParamBounds through the duplicate pair and the forwarder call site** - `3dafc81`
   (feat)
3. **Task 3: golden-byte-movement audit** - `41757b8` (docs)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - `descriptorOf`
  and `methodDescriptor` gain a defaulted `typeParamBounds` parameter; a bounded type-parameter ref now
  looks up its bound and re-erases it with an empty map (non-recursion rule); file KDoc updated.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` - the same change mirrored identically;
  `overloadKey` (the DEFARG-02 collision guard) untouched, keeps the empty-map default; file KDoc updated
  to state the new rule and the deliberate `overloadKey` non-widening.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - the
  `facadeForwarders` method-forwarder branch builds `typeParamBounds` from `def.typeParams` and passes it
  to `JvmDescriptors.methodDescriptor`; the three ctor-descriptor call sites are untouched.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` - 5 new test cases pinning
  the bounded/unbounded/ordinary-bound/method-descriptor/non-recursion behaviors.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt` - verbatim
  `kotlinc -version` + three `javap -p -s` probe outputs, this session's own measurement.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-05-golden-movement-scala-3.8.4.txt` - the
  golden-byte-movement audit, `UNEXPECTED: 0`.

## Decisions Made

See `key-decisions` in frontmatter: the `java.lang.Comparable` test-fixture choice (and its documented
divergence from the real mapper output, see Issues Encountered), the single-call-site scoping, and the
`descriptorOf(bound, emptyMap())` non-recursion rule.

## Deviations from Plan

None - plan executed exactly as written. Task 1's RED-signal wording differs slightly from the plan's
illustrative literal text (Kotlin's compiler error for a too-many-arguments call says "Too many arguments
for..." rather than naming the parameter, unless the argument is passed by name) -- resolved by passing the
new argument as a named argument (`typeParamBounds = typeParamBounds`) in the RED tests, which makes the
compiler's real error message read `No parameter with name 'typeParamBounds' found`, satisfying the plan's
own acceptance criterion literally. This is a test-authoring detail, not a deviation from the plan's
intent, and needed no separate Rule-based fix.

## Issues Encountered

**A genuine, out-of-scope `Scala3TypeMapping` finding surfaced while building Task 1's test fixture (not
fixed by this plan -- flagged for plan 37-06):** `kettle-mapper`'s `Scala3TypeMapping.BUILTINS` table has NO
entry mapping `kotlin.Comparable` to `java.lang.Comparable` (unlike `kotlin.CharSequence`, `kotlin.Iterable`,
`kotlin.List`, etc., which ARE all present). Confirmed by reading `Scala3TypeMapping.toScala3`'s fallback
path (line ~420) and `KotlinToScala3Mapper.mapTypeParam` (line ~1522, `Scala3TypeMapping.toScala3(it)` on
each remaining bound): the REAL `Scala3TypeParam.upperBound` KotlinToScala3Mapper produces for a Kotlin
`T : Comparable<T>` is `Scala3TypeRef("kotlin", "Comparable", typeArguments = [T])`, not
`Scala3TypeRef("java.lang", "Comparable", ...)`. Fed through THIS plan's own `descriptorOf`, that ref erases
(via the pre-existing "drop type arguments from an applied type" branch, unchanged by this plan) to
`Lkotlin/Comparable;`, NOT the real kotlinc-measured `Ljava/lang/Comparable;` -- a descriptor MISMATCH that
would still make `RuntimeBackingSpec` skip the forwarder even after this plan's fix, for the actual
self-referencing `Comparable` shape. This is NOT a `JvmDescriptors`/`JvmErasure` bug (both correctly erase
whatever applied ref they are given by dropping its type arguments) -- it is a separate, pre-existing
`Scala3TypeMapping.BUILTINS` gap, out of THIS plan's frozen `files_modified` boundary (which lists only
`JvmDescriptors.kt`/`JvmErasure.kt`/`RuntimeBackingSpec.kt`/the test file/the two evidence files -- not
`Scala3TypeMapping.kt`). Task 1's RED test therefore constructs its `comparableOfT` fixture directly as
`Scala3TypeRef("java.lang", "Comparable", ...)` (documented explicitly in the test's own KDoc) to correctly
unit-test `descriptorOf`'s bound-lookup MECHANISM in isolation from this mapping gap. **Plan 37-06 (which
narrows the mapper's `FBOUNDED_METHOD_TYPE_PARAMETER` refuse and must flip `FBoundAcceptanceTest.kt`'s
`MaxOf` test to a real compile+execute pass) needs to either add a `"kotlin.Comparable" to
Scala3TypeRef("java.lang", "Comparable")` `BUILTINS` entry, or otherwise confirm/address this gap, before the
end-to-end forwarder for a REAL `T : Comparable<T>` bound can match kotlinc's real descriptor.** Not fixed
here (outside this plan's frozen files_modified boundary); recorded here rather than silently discovered
and re-discovered by 37-06.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The engine-side half of FBOUND-01 (the `typeParamBounds`-aware duplicate pair and the forwarder call
  site) is complete, tested, and byte-movement-audited. The mapper's own `FBOUNDED_METHOD_TYPE_PARAMETER`
  refuse (`KotlinToScala3Mapper.kt:1565-1575`) is UNCHANGED by this plan -- `fun <T : Comparable<T>> maxOf`
  is still refused today, exactly as before. Plan 37-06 narrows that refuse to the single-bound case only
  (multi-bound self-referencing stays refused, per 37-RESEARCH.md's own "Anti-Patterns to Avoid").
- **Blocking for 37-06's own end-to-end acceptance criterion** (see Issues Encountered above): the
  `kotlin.Comparable` -> `java.lang.Comparable` `Scala3TypeMapping.BUILTINS` gap must be resolved (or
  confirmed harmless by some other mechanism this plan did not find) before `FBoundAcceptanceTest.kt`'s
  `MaxOf` test can flip to a real compile+execute pass against kotlinc's actual `Ljava/lang/Comparable;`
  descriptor.
- `descriptorOf(bound, emptyMap())`'s non-recursion rule is now load-bearing for 37-06's own narrowing --
  the multi-bound self-referencing case that must STAY refused relies on the mapper's OWN
  `boundReferencesTypeParam` check, not on this plan's non-recursion rule, but 37-06 should be aware the
  rule exists and is structural (see `key-decisions`).
- FBOUND-01 is NOT ticked in REQUIREMENTS.md by this plan -- only plan 37-07 (the phase's closing plan)
  does that, per this project's own multi-plan-requirements bookkeeping discipline.

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 7 claimed files found on disk (3 modified source files, 1 modified test file, 2 evidence files, this
summary); all 3 task commit hashes (e56b1b1, 3dafc81, 41757b8) found in git log.
