---
phase: 84-value-class-member-property-ctor-param-reach
plan: 03
subsystem: derivation
tags: [value-class, erasure, constructor, access-widening, kotlin-mapper, scala3, jvm-inline, runtime-backing]

# Dependency graph
requires:
  - phase: 84-01
    provides: "The TASTY primary-constructor declaration of a class/data-class/enum with a value-class parameter now declares the erased underlying type"
  - phase: 84-02
    provides: "RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE plus ClassMemberTable.mangledCandidates, the root-direct patch mechanism this plan's ctor widening rides on"
provides:
  - "A real Scala 3 consumer calls `new kettle.sample.Box(5.0).m` (Kotlin `class Box(val m: Meters)`) and gets 5.0 on a real JVM"
  - "A real Scala 3 consumer constructs a data class `Pointy(4.0)` through its companion apply, and `.copy(m = 6.0).m` returns 6.0 on a real JVM"
  - "A real Scala 3 consumer reads a delegated `val lm: Meters by lazy { Meters(4.0) }` through a plain no-arg constructor and gets 4.0 on a real JVM"
  - "Scala3ClassDef.valueClassErasedCtor marker, set only for an ordinary (non-value-class, non-enum) class whose primary constructor erased a value-class parameter"
  - "RuntimeBackingSpec.erasedCtorDescriptor and ClassFileEditor.widenToPublic -- a real, measured PRIVATE-to-PUBLIC access widening of exactly one constructor, verified against kotlinc's own private-ctor-plus-public-DefaultConstructorMarker-twin shape before any widening happens"
affects: [84-04-value-class-member-property-ctor-param-reach-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A root-direct access-flag widening (PRIVATE to PUBLIC, body untouched) rides the SAME RuntimeBackingKind/spec a sibling forwarder mechanism already uses (VALUE_CLASS_ERASURE_BRIDGE), adding one more optional spec field rather than a new kind -- mirrors 84-02's own precedent of extending an existing mechanism instead of branching a new one"
    - "Verify-before-widen: the real class bytes must show the EXACT measured kotlinc shape (private erased <init> plus a public synthetic DefaultConstructorMarker twin of the same leading parameters) before any access flag is rewritten -- anything else is a located skip, never a guess"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt

key-decisions:
  - "Access flags for the ctor-widening check are read with a small LOCAL ASM visitor inside ValueClassErasureBridgeRuntimeBacking.kt, not by extending ClassMemberTable -- the plan's own action text offered both options ('extend ClassMemberTable with an access map, or read flags with a small local visitor'), and extending ClassMemberTable would have touched a file absent from this plan's own files_modified frontmatter list; the local-visitor path keeps the diff exactly within the plan's declared file set (verified: git diff --stat 448d8eeb..HEAD touches exactly the 8 files the frontmatter lists, nothing else)"
  - "widenErasedCtor returns BackingResult<ByteArray?> (Backed(null) for the already-public no-op, Backed(bytes) for an actual widening, Skipped(reason) for the measured-shape mismatch) so 'already public' and 'widened' are structurally distinguishable without a separate boolean flag threaded through two call sites"
  - "apply() computes ClassMemberTable AFTER the ctor-widening step (never before), always reading the post-widening bytes for forwarder resolution -- correct by construction even though no fixture in this plan combines ctor widening with a forwarder on the SAME class, since nothing currently measured needs both at once"

patterns-established: []

requirements-completed: []

# Metrics
duration: 48min
completed: 2026-10-16
---

# Phase 84 Plan 03: Value-Class Constructor Access Widening Summary

**`RuntimeBackingSpec.erasedCtorDescriptor` plus `ClassFileEditor.widenToPublic` widen kotlinc's hidden, value-class-erased primary constructor from PRIVATE to PUBLIC -- verified against the exact measured private-ctor-plus-public-DefaultConstructorMarker-twin shape before any widening -- making `new Box(5.0)`, `Pointy(4.0)`, and `.copy(m = 6.0)` all callable from a real Scala 3 consumer.**

## Performance

- **Duration:** 48 min
- **Started:** 2026-10-16T11:14:00Z (approx., first RED commit)
- **Completed:** 2026-10-16T12:02:25Z
- **Tasks:** 2
- **Files modified:** 8 (0 created, 8 modified)

## Accomplishments
- A real Scala 3 consumer calling `new kettle.sample.Box(5.0).m` (Kotlin `class Box(val m: Meters)`) gets `5.0` on a real JVM. Before this plan: `java.lang.IllegalAccessError` naming `Box.<init>(D)V` -- kotlinc compiles that constructor `private`, pairing it with a public synthetic `DefaultConstructorMarker` twin only Kotlin callers use.
- `kettle.sample.Pointy(4.0)` (a `data class`, constructed through its companion `apply`) and `.copy(m = 6.0).m` both return the correct value on a real JVM -- `CaseClassRuntimeBacking`'s own `INVOKESPECIAL`-into-the-real-constructor shape (from a DIFFERENT class, the companion module) hit the identical access error until the same root constructor was widened.
- A delegated value-class-typed property (`class Lazy { val lm: Meters by lazy { Meters(4.0) } }`) is readable through a plain no-arg constructor (`new Lazy().lm` == `4.0`) -- a GREEN-first regression proving 84-01's TASTY erasure plus 84-02's mangled-getter fallback already cover this shape with zero further change needed.
- An ordinary constructor with no value-class ctor parameter (`class Plain(val n: Int)`) keeps its real, already-public access flags completely unchanged -- confirmed both via the mapper (`valueClassErasedCtor == false`) and via a real-JVM ASM read of the patched class.
- Measured against a real kotlinc 2.4.20 (re-measuring the plan's own kotlinc-2.0.21 planning-time javap): `Box.<init>(D)V` is `ACC_PRIVATE`; the marker twin `Box.<init>(D, DefaultConstructorMarker)V` is `ACC_PUBLIC|ACC_SYNTHETIC`; `Pointy.<init>(D)V` is `ACC_PRIVATE` -- the identical hidden-ctor shape as `Box`. This refutes the phase research's own prediction that construction needed no emitter change.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- re-measure the hidden constructor on 2.4.20, add construction and delegated-property tests** - `e5220874` (test)
2. **Task 2: GREEN -- mapper marker, spec field, constructor access widening** - `cf3f5d4d` (fix)

_Note: Task 1 is RED-first TDD. The production files (`Scala3Tree.kt`, `KotlinToScala3Mapper.kt`, `RuntimeBackingSpec.kt`, `ClassFileEditor.kt`, `ValueClassErasureBridgeRuntimeBacking.kt`) were stashed out of the working tree before the RED commit so `git diff --stat -- '*/src/main/*'` printed nothing at that commit; `kettle-mapper:compileTestKotlin` and `kettle-tasty-emitter:compileTestKotlin` both failed to compile at that point with `UNRESOLVED_REFERENCE 'valueClassErasedCtor'` / `NAMED_PARAMETER_NOT_FOUND 'valueClassErasedCtor'` -- the expected RED shape, confirmed before the test files were committed. The production changes were then restored and Task 2 committed with zero test-assertion edits (every Task 1 test passed unmodified)._

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3ClassDef.valueClassErasedCtor: Boolean = false`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapClassDef`'s ctor-param mapping now tracks `anyCtorParamErased` and passes it through as `valueClassErasedCtor`; `mapEnumClass` untouched (never sets it, by design)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Four new unit tests: ordinary class flags true, plain class flags false, a value class's own ctor param stays false, an enum stays false
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `erasedCtorDescriptor: String?` field; `valueClassErasureBridgeSpec` now builds when either member forwarders OR a ctor descriptor is present (scoped off value class/trait/abstract/sealed); sidecar `erasedctor <descriptor>` render/parse
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` - `widenToPublic(classBytes, key)`: rewrites one method's access from PRIVATE to PUBLIC, body and every other bit unchanged
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt` - `widenErasedCtor` verifies the measured shape (via a small local ASM access-flag scan) before calling `ClassFileEditor.widenToPublic`; `apply` now returns `Backed` when either the widening or a forwarder happened, never falling into the "no forwarders" skip when only a ctor descriptor is present
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt` - New `allFor`/render-parse/`widenToPublic`/`apply` ctor-widening tests (measured shape, no marker twin, already public, widening+forwarder together, ctor-only spec)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt` - `CTOR_FIXTURE`; a kotlinc-2.4.20 measurement test; construction round trip (`new`/`apply`/`copy`); delegated-property round trip; plain-ctor control

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

### Auto-fixed Issues

None under Rules 1-3 -- the plan's own prescribed fix was implemented as written with no additional bugs found in-band.

### Other deviations (not Rule 1-4, documentation/process only)

**1. Implemented the ctor-access-flag read via a local ASM visitor rather than extending `ClassMemberTable`**
- **Found during:** Task 2
- **Issue:** The plan's own action text offered two options for reading the real constructor's access flags: "extend `ClassMemberTable` with an `access` map, or read flags with a small local visitor, choosing whichever is smaller without duplicating `ClassMemberTable`." My first pass extended `ClassMemberTable` (smaller diff, reused the existing one-pass read) -- but `ClassMemberTable.kt` is NOT listed in this plan's own frontmatter `files_modified`, and my orchestrator's instructions required `git diff --stat` to show only the files that list contains (plus this SUMMARY).
- **Resolution:** Reverted the `ClassMemberTable.kt` change (`git checkout --`) and replaced it with a small, private, local `methodAccessFlags(bytes, keys)` ASM scan inside `ValueClassErasureBridgeRuntimeBacking.kt` itself -- the plan's own explicitly-offered alternative. Re-ran every affected test (`ValueClassErasureBridgeRuntimeBackingTest`, the full `kettle-tasty-emitter`/`kettle-mapper` suites, and the `kettle-compiler-plugin` regression gate) after the refactor; all green, zero behavior change.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt`, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt` (both already in the plan's own file list).
- **Verification:** `git diff --stat 448d8eeb..HEAD` shows exactly the 8 files the plan's frontmatter lists, nothing else.
- **Committed in:** `cf3f5d4d` (Task 2 commit) -- the reverted intermediate state was never itself committed.

---

**Total deviations:** 0 code-level (Rule 1-4) auto-fixes; 1 process/implementation-choice note (keeping the diff within the plan's own declared file set).
**Impact on plan:** None on the delivered behavior -- identical runtime outcome, confirmed by re-running the full test suite after the refactor.

## Issues Encountered

**`KettleCompilation.compile`'s own `outputDir` parameter does not control where kotlinc actually writes `.class` files.** The first version of the measurement test passed `outputDir = out.toFile()` and then tried to read `.class` files back from that SAME `out` directory -- `NoSuchFileException`, because `outputDir` only configures `KettleConfigurationKeys.OUTPUT_DIR` (the `.tasty` sidecar location), not kctfork's own compiled-classes directory. Fixed by reading `result.outputDirectory` instead (the convention `JvmStaticObjectMemberAcceptanceTest`/`KReflectTypeAcceptanceTest` already use) -- no production code involved, a test-only fix, applied before the RED/GREEN split so it never affected either commit's own evidence.

## User Setup Required
None - no external service configuration required.

## Hand-off to 84-04 (closing plan)

**Carrying forward 84-01's and 84-02's own hand-off, unchanged and NOT addressed by this plan (explicitly out of scope per this plan's own brief):** an interface's own abstract value-class-typed property getter is genuinely broken at runtime. For a Kotlin interface `interface HasM { val m: Meters }` with `class ImplM(override val m: Meters) : HasM`, calling `(x: HasM).m` through the interface type fails with `NoSuchMethodError: 'double kettle.sample.HasM.getM()'` -- the real interface method is name-mangled (`getM-<hash>()D`), and no existing mechanism patches a plain-named forwarder onto an INTERFACE's own abstract dispatch point:
- 84-02's `VALUE_CLASS_ERASURE_BRIDGE` is scoped `!classDef.isTrait` -- an interface has no root-class method body to patch a forwarder onto in the first place.
- 84-02's `PlainAccessorRuntimeBacking` fallback only ever patches a CONCRETE class's own root (e.g. `ImplM`'s own `getM`), never the interface's abstract method itself -- `ImplM.getM-<hash>()D` gets patched correctly (if ever called directly on `ImplM`), but the interface-typed call site `(x: HasM).m` resolves against `HasM.getM()`, which nothing has ever added.

This plan (84-03) was specifically scoped to the constructor-parameter CONSTRUCTION fix (`Scala3ClassDef.valueClassErasedCtor`, `ClassFileEditor.widenToPublic`) and explicitly instructed NOT to fix this adjacent gap. Per this project's `kettle-finding-triage` skill, 84-04's closing-plan docs work should disclose this as a named residual/Known gap in `docs/FEATURE_PARITY.md` rather than letting it get lost between plans -- it is the ONE adjacent gap that both 84-01 and 84-02 independently surfaced and neither covers, and this plan's own production code confirms it is STILL uncovered (no new kind targets an interface's own abstract dispatch point).

**Additional residuals from this plan's own scope guard (not measured, not fixed, recorded honestly):**
- **Nested classes:** `nestedSpecsFor` (the mechanism that builds runtime-backing specs for a nested case class/plain class) never calls into `VALUE_CLASS_ERASURE_BRIDGE`'s own spec-building logic at all -- confirmed by reading `nestedSpecsFor`'s body, which only ever builds `CASE_CLASS` or `plainAccessorsSpec` entries for a nested class. A nested class whose own primary constructor erases a value-class parameter would therefore NEVER get its hidden constructor widened. Not measured end-to-end in this plan (out of scope per the plan's own scope guard); a real gap if it is ever hit.
- **A value-class ctor param that ALSO has a default:** not measured in this plan (the scope guard flagged this as a possible interaction with `CtorDefaultForwarderRuntimeBacking`'s own reduced-arity-overload mechanism, to be measured and recorded as a residual if it fails, not fixed here). Not exercised by any fixture in this plan; genuinely unmeasured, not confirmed working or broken.
- **Abstract/sealed hosts with a value-class-erased ctor param:** explicitly excluded from widening by construction (`!it.isAbstract && !it.isSealed` in `erasedCtorDescriptor`'s own gate) -- nothing a real `new` could ever call on such a host anyway, so this is a deliberate design exclusion, not a measured gap.

`VALCLASS-13` stays `[ ]` Pending in `.planning/REQUIREMENTS.md`, exactly as instructed -- plan 84-04 is this phase's closing plan and will tally all of 84-01/84-02/84-03's measured shapes (and the residuals above) into the final verdict and `docs/FEATURE_PARITY.md` update.

## Next Phase Readiness
- ROADMAP SC1's constructor clause is closed: a real Scala 3 consumer calls a constructor typed with a value class on a real JVM, for both a plain class (`new`) and a data class (`apply`/`copy`).
- The delegated-property variant (research Open Question 2) is closed end-to-end on a real JVM, confirming 84-01+84-02's own mechanisms already covered it with zero further change.
- Zero regression across the full value-class acceptance surface (`ValueClassAcceptanceTest`, `ValueClassMangledMemberAcceptanceTest`, `ValueClassMemberBridgeAcceptanceTest`, `ValueClassMemberPositionAcceptanceTest`) plus the adjacent `DataClass*`/`CtorDefault*`/`DefaultArgument*`/`SuspendClassMemberRuntimeRoundTripTest` suites -- all BUILD SUCCESSFUL, single Scala leg (3.9.0).
- `mapValueClassCompanion`'s own reliance on a value class's OWN `classDef.ctorParams` staying unerased (Phase 83's nested-chain construction) is confirmed undisturbed: `isValueClass` still forces `erased = null` for a value class's own ctor-param block, so `anyCtorParamErased` can never become true there, and `valueClassErasedCtor` stays `false` for every value class's own `Scala3ClassDef`.
- No blockers for 84-04. The interface-abstract-property gap (above) and the three residuals should be carried into 84-04's `docs/FEATURE_PARITY.md` disclosure.

---
*Phase: 84-value-class-member-property-ctor-param-reach*
*Completed: 2026-10-16*

## Self-Check: PASSED

- Commit `e5220874` (test, RED): FOUND in `git log --oneline --all`.
- Commit `cf3f5d4d` (fix, GREEN): FOUND in `git log --oneline --all`.
- All 8 files this plan's frontmatter lists in `files_modified`: FOUND on disk.
- `git diff --stat 448d8eeb..HEAD` touches exactly those 8 files, nothing else.
- `.planning/REQUIREMENTS.md` still shows `VALCLASS-13` as `[ ]` Pending.
