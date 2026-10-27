---
phase: 84-value-class-member-property-ctor-param-reach
plan: 02
subsystem: derivation
tags: [value-class, erasure, mangled-name, kotlin-mapper, scala3, jvm-inline, runtime-backing]

# Dependency graph
requires: []
provides:
  - "A real Scala 3 consumer calls a non-suspend member of an ORDINARY class taking a value-class parameter (`new Ruler().lengthPlusOne(3.0)` == 4.0) on a real JVM"
  - "The same shape with a mixed-JVM-type signature (value-class parameter plus a plain Int parameter, value-class return) also executes correctly (`new Ruler().scaled(2.5, 2)` == 5.0)"
  - "A new RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE plus its shared ClassMemberTable.mangledCandidates scan, reused (zero behavior change) by ValueClassMemberBridgeRuntimeBacking"
  - "PlainAccessorRuntimeBacking resolves a delegated property's kotlinc-mangled getter/setter (getX-<hash>/setX-<hash>) as a fallback, only when exactly one candidate matches"
affects: [84-04-value-class-member-property-ctor-param-reach-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A root-direct RuntimeBackingKind for an ORDINARY class's own member (never a value class's own) that resolves its real kotlinc-mangled target via a shared ClassMemberTable.mangledCandidates(hostName, descriptor, static) prefix+descriptor scan, mirroring ValueClassMemberBridgeRuntimeBacking's own shape-2 scan but now extracted into one place three call sites share"
    - "A *RuntimeBacking fallback resolver tries field, then exact-name method, then a mangled-name scan (singleOrNull only) -- each step strictly narrower, never guessed, never emitted unless unambiguous"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt

key-decisions:
  - "ClassMemberTable.mangledCandidates is a member function (not a companion helper) returning bare real names (descriptor suffix already stripped) -- ValueClassMemberBridgeRuntimeBacking's own skip-message text was kept byte-identical by mapping back with '+ descriptor' at its two print sites, confirmed zero behavior change via its full pre-existing test suite staying green unmodified"
  - "PlainAccessorRuntimeBacking's two private ad-hoc ASM readers (readFieldDescriptors, readInstanceMethodDescriptors) were consolidated onto a single ClassMemberTable.read call -- one ASM pass instead of two, and the exact-getter/setter check moved from a possibly-ambiguous name-only map lookup to an exact 'name+descriptor' key check (strictly more correct for an overloaded name, a no-op change for every non-overloaded real call site)"
  - "VALUE_CLASS_ERASURE_BRIDGE is scoped to classDef.methods only (never classDef.values) in this plan -- a property getter's own mangled-name gap is the PlainAccessor fallback's job (Task 3), not a new RuntimeBackingSpec entry, since a property never needed its own forwarder kind to begin with"

patterns-established: []

requirements-completed: []

# Metrics
duration: 32min
completed: 2026-10-16
---

# Phase 84 Plan 02: Value-Class Mangled-Member Forwarder Summary

**New `RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE` patches a plain-named forwarder onto an ordinary class's real root for a member taking a value-class parameter, resolved via a shared `ClassMemberTable.mangledCandidates` scan; `PlainAccessorRuntimeBacking` gained the matching mangled getter/setter fallback for a delegated property.**

## Performance

- **Duration:** ~32 min
- **Started:** 2026-10-16T10:56:22Z
- **Completed:** 2026-10-16T11:27:45Z
- **Tasks:** 3
- **Files modified:** 9 (3 created, 6 modified)

## Accomplishments
- A real Scala 3 consumer calling `new Ruler().lengthPlusOne(3.0)` (`fun lengthPlusOne(x: Meters): Double` on an ordinary class) gets `4.0` on a real JVM -- previously a `NoSuchMethodError` naming the plain `lengthPlusOne(D)D`, since only the real, kotlinc-mangled `lengthPlusOne-<hash>(D)D` existed.
- The mixed-JVM-type shape `new Ruler().scaled(2.5, 2)` (`fun scaled(x: Meters, k: Int): Meters`, erasing BOTH a value-class parameter and the value-class return) gets `5.0` back correctly.
- An ordinary member with no value-class position in its signature (`plain`) gets no new forwarder at all -- confirmed both at the `RuntimeBackingSpec.allFor` level and by reading the real, patched `Ruler.class` bytes.
- `ValueClassMemberBridgeRuntimeBacking`'s own two-shape scan was extracted into `ClassMemberTable.mangledCandidates`, now shared by three call sites (`ValueClassMemberBridgeRuntimeBacking`, the new `ValueClassErasureBridgeRuntimeBacking`, `PlainAccessorRuntimeBacking`'s fallback) with zero behavior change to a value class's own member bridges (`Duration`/`Distance` acceptance suites stayed green, unmodified).
- `PlainAccessorRuntimeBacking` resolves a delegated value-class-typed property's real `getX-<hash>`/`setX-<hash>` accessor when unambiguous, falling back only after the field and exact-name checks both miss -- the shape `val lm: Meters by lazy { ... }` compiles to (measured at the emitter-unit level; no end-to-end delegated-property acceptance test exists yet, since plan 84-01's erased TASTY type for that shape lands separately).

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- mangled-member acceptance test and emitter unit tests** - `a4979709` (test)
2. **Task 2: GREEN -- VALUE_CLASS_ERASURE_BRIDGE kind, shared mangled-name scan, allFor dispatch** - `36215343` (feat)
3. **Task 3: GREEN -- PlainAccessor fallback resolves kotlinc's mangled getter/setter** - `dce7e0d5` (feat)

_Note: Task 1 confirmed RED for the measured reason (emitter unit test file failed to compile on the not-yet-existing `VALUE_CLASS_ERASURE_BRIDGE` symbols -- the plan's own expected RED shape; the acceptance test's round-trip case failed with `NoSuchMethodError: 'double kettle.sample.Ruler.lengthPlusOne(double)'`), with zero production-file edits (`git diff --stat -- '*/src/main/*'` empty before the commit). Tasks 2 and 3 are GREEN with zero test-assertion edits._

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt` - New: resolves and patches the plain-named forwarder onto an ordinary class's real root
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - New `VALUE_CLASS_ERASURE_BRIDGE` kind, `ValueClassErasureForwarder` data class, `valueClassErasureBridgeSpec` built in `allFor`, sidecar render/parse
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt` - `KIND_VALUE_CLASS_ERASURE_BRIDGE` constant
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - Dispatch branch for the new kind, structurally identical to `VALUE_CLASS_MEMBER_BRIDGE`'s own
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt` - New shared `mangledCandidates(hostName, descriptor, static)` member function
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt` - Its own inline `scan` replaced by the shared `ClassMemberTable.mangledCandidates`, skip-message text kept byte-identical
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` - Getter/setter resolution gained a mangled-name fallback (singleOrNull); the two private ASM readers were consolidated onto `ClassMemberTable.read`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt` - New: spec-, backing-, sidecar-, and PlainAccessor-fallback-level unit tests
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt` - New: real kotlinc -> derive -> scalac -> JVM proof for the member-function-parameter shape

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

None - plan executed exactly as written. RED failed for the measured reasons (emitter unit test file failed to compile on the not-yet-existing kind/API, the expected RED per the plan's own `<behavior>` section; the acceptance round-trip test failed with a `NoSuchMethodError` naming `lengthPlusOne`). GREEN flipped every RED test with zero test-assertion edits. `SuspendClassMemberRuntimeRoundTripTest`'s existing assertions (the suspend twin refused with `SUSPEND-02`, the real `lengthPlusOne-<hash>` present) stayed green unmodified -- no stale "no runtime backing" pin was found needing a flip; that test's own `Track.lengthPlusOne` now also gains a patched plain-named forwarder (unasserted either way by that test, so no edit was needed there).

## Issues Encountered

**Transient Gradle test-results reporting failures (environment, not code).** Several `:kettle-compiler-plugin:test` runs failed at the Gradle task-reporting level (`java.io.EOFException` / `java.nio.file.NoSuchFileException` on `build/test-results/test/binary/in-progress-results-generic.bin`) while every individual test in the run showed `PASSED` in the console log. Root cause: concurrent/overlapping `gradlew` invocations in this same working tree (my own overlapping commands, and sibling plan 84-01 running in parallel) contending for the same `build/` directory and Kotlin daemon. Resolved by stopping the Gradle daemon (`./gradlew --stop`), clearing `kettle-compiler-plugin/build/test-results`, and re-running in isolation with `--no-configuration-cache`, which produced clean `BUILD SUCCESSFUL` runs with the same test selections. No code or test was changed in response to this; confirmed not a regression.

## User Setup Required
None - no external service configuration required.

## Scope-Guard Residuals (for plan 84-04's docs)

Per the plan's own scope guard, the following were explicitly NOT built in this plan. Each is labelled honestly: "not measured" unless this plan (or a sibling plan) actually measured it.

- **Nested-class members** (`nestedSpecsFor`'s own documented gap) -- not measured in this plan.
- **Interface default members** -- not measured in this plan. Related but distinct: plan 84-01's own generality sweep measured an INTERFACE'S OWN ABSTRACT value-class-typed PROPERTY getter (`HasM.getM()`, name-mangled `getM-<hash>`) and found it genuinely broken at runtime (`NoSuchMethodError`) -- structurally close to this plan's fix family (a name-mangled real accessor needing a plain-named forwarder) but for a property on an interface, not a concrete member on an ordinary class. Not covered by `VALUE_CLASS_ERASURE_BRIDGE` (scoped to `!classDef.isTrait`) or by this plan's `PlainAccessorRuntimeBacking` fallback (which only ever patches a concrete class's own root, never an interface's abstract dispatch point). Flagged for whoever scopes a later plan.
- **Abstract/open-override members** -- not measured in this plan; `VALUE_CLASS_ERASURE_BRIDGE`'s own filter excludes `d.isAbstract` by construction (nothing to patch a forwarder onto).
- **Member extension functions (receiver)** -- not measured in this plan; excluded by `d.receiverParam == null` in the filter.
- **Suspend members** -- already refused in the mapper (`SUSPEND-02`); confirmed via `SuspendClassMemberRuntimeRoundTripTest` staying green, not newly measured here.
- **Value-class-mangled members with defaults** -- already refused in the mapper; not measured in this plan.
- **A delegated property's mangled getter/setter end-to-end on a real JVM** -- the emitter-level resolution is proven (unit tests over synthetic class bytes), but no real kotlinc -> derive -> scalac -> JVM acceptance test exists yet for this exact shape, since it depends on plan 84-01's erased TASTY property type landing first (per the plan's own `<done>` note on Task 3). Hand-off to plan 84-03.

## Next Phase Readiness
- The fourth measured shape (ROADMAP SC1, member-function clause) is closed: a real Scala 3 consumer calls a non-suspend class member taking a value-class parameter on a real JVM.
- Zero regression to a value class's own member bridges (`ValueClassMemberBridgeAcceptanceTest` full suite green, unmodified) or to any other value-class acceptance suite (`ValueClassAcceptanceTest`, `ValueClassMemberPositionAcceptanceTest`, `SuspendClassMemberRuntimeRoundTripTest`, `OperatorOverloadAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest`/`DefaultArgumentGroundTruthTest`) -- all BUILD SUCCESSFUL, single Scala leg (3.9.0).
- `VALCLASS-13` stays Pending in `REQUIREMENTS.md`, per this plan's own explicit instruction -- plan 84-04 is this phase's closing plan and will tally all of 84-01/84-02/84-03's measured shapes into the final verdict.
- The scope-guard residuals above (especially the interface-abstract-property mangled-getter gap, shared with plan 84-01's own hand-off) should be carried into whichever plan documents Phase 84's full residual-gap table.
- No blockers for 84-03/84-04.

---
*Phase: 84-value-class-member-property-ctor-param-reach*
*Completed: 2026-10-16*

## Self-Check: PASSED
