---
phase: 84-value-class-member-property-ctor-param-reach
plan: 01
subsystem: derivation
tags: [value-class, erasure, kotlin-mapper, scala3, jvm-inline, properties, constructor-parameters]

# Dependency graph
requires: []
provides:
  - "A real Scala 3 consumer reads a value-class-typed class `val` property (`b.m`) and writes a `var` one (`b.mutM = ...`) on a real JVM"
  - "A real Scala 3 consumer reads a value-class-typed data-class property (`p.m`) on a real JVM"
  - "The TASTY primary-constructor declaration of an ordinary class/data class/enum with a table-stakes value-class parameter now declares the erased underlying type"
  - "A nullable value-class-typed class property stays correctly boxed (not erased), measured end-to-end"
  - "A parameterised enum's value-class ctor-param/property typechecks; its runtime-execution gap is measured and attributed to a pre-existing, value-class-unrelated EnumRuntimeBacking limitation"
  - "A value class's OWN ctor-param/property erasure boundary (mapValueClassCompanion) is confirmed unaffected"
affects: [84-generic-array-vararg-support, 84-03-value-class-construction]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Opt-in erasure parameter (eraseValueClass/ownerIsValueClass-gated) threaded through KPropertyDecl.map and duplicated ctor-param-mapping blocks, mirroring KFunctionDecl.map's already-proven tableStakesValueClassUnderlying call -- TASTY-declaration-only fix, zero runtime-backing change needed because PlainAccessorRuntimeBacking/CaseClassRuntimeBacking already mirror the real (erased) field descriptor"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt

key-decisions:
  - "KPropertyDecl.map's new eraseValueClass param defaults false and is passed true only from mapClassDef (when !isValueClass) and mapEnumClass -- top-level and object/companion properties, and a value class's own properties, are untouched by construction (their call sites were not edited)"
  - "mapClassDef's and mapEnumClass's ctor-param blocks each independently call tableStakesValueClassUnderlying -- the two blocks are NOT a shared helper in the existing code, so both needed their own edit (confirmed research's Pitfall 1 concern); mapClassDef additionally guards isValueClass so a value class's own ctor param stays unerased for mapValueClassCompanion"
  - "Data-class caseAccessors (CaseClassSynthesis) needed no separate edit -- they are built from mappedCtorParams, which already carries the erased type once the shared ctor-param block is fixed"
  - "Generality sweep: pinned only the two in-scope shapes measured fully working (nullable property boxed+toString, parameterised-enum ctor-param/property typechecks). An interface's own abstract value-class property is in-scope but measured BROKEN at runtime for an emitter-side reason (its real accessor is name-mangled, e.g. getM-OiqZhf4()D, and nothing patches a plain-named forwarder onto the interface's own abstract dispatch point) -- recorded as a hand-off, not fixed here, not pinned as a passing test. Top-level and object/companion properties are out of this plan's opt-in owner set by design -- recorded measured-only."

patterns-established: []

requirements-completed: []

# Metrics
duration: 33min
completed: 2026-10-16
---

# Phase 84 Plan 01: Value-Class Member/Property/Ctor-Param Reach Summary

**Erased a table-stakes `@JvmInline value class` at `KPropertyDecl.map` and the `mapClassDef`/`mapEnumClass` primary-constructor-parameter mapping in `KotlinToScala3Mapper.kt`, fixing a TASTY-declaration-only bug so `b.m`, `b.mutM = ...`, and `p.m` (a data-class property) now round-trip correctly on a real JVM with zero runtime-backing/emitter change.**

## Performance

- **Duration:** 33 min
- **Started:** 2026-10-16T12:50:33+02:00 (approx., first RED commit)
- **Completed:** 2026-10-16T13:23:47+02:00
- **Tasks:** 3
- **Files modified:** 3 (1 created, 2 modified)

## Accomplishments
- A real Scala 3 consumer calling `makeBox(5.0).m` (Kotlin `class Box(val m: Meters)`) gets back `5.0` as a `Double` on a real JVM; `b.mutM = 9.0; b.mutM` round-trips to `9.0`; `makePointy(4.0).m` (a `data class`) reads `4.0` -- all three previously threw `NoSuchMethodError` because TASTY declared `Meters` where the real compiled accessor is `D`.
- The primary-constructor TASTY declaration of an ordinary class/data class/enum with a value-class parameter now declares the erased type, matching real kotlinc's own `<init>(D)V`. Construction itself still fails (a different, access-level error, per research) -- that is plan 84-03's own scope, explicitly not claimed fixed here.
- A value class's OWN constructor parameter/property (e.g. `Outer(val i: Inner)`) and a nullable class property (`Meters?`, correctly boxed) are confirmed unaffected by this change, with new mapper-unit and real-JVM regression tests.
- Generality sweep measured five adjacent shapes (interface-dispatched property, nullable property, parameterised-enum ctor-param/property, top-level property, object/companion property); two are pinned as permanent tests, one in-scope shape is recorded broken (emitter-side hand-off), two are out of this plan's scope by design and recorded measured-only. See the verdict table below.
- `VALCLASS-13` stays `[ ]` Pending in `.planning/REQUIREMENTS.md` -- this is not the phase's closing plan (84-04 is).

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- property read/write and data-class read acceptance tests, mapper-unit erasure tests** - `414b412e` (test)
2. **Task 2: GREEN -- opt-in value-class erasure for class/enum property and primary-ctor-param types** - `d5430128` (fix)
3. **Task 3: Generality sweep -- measure adjacent property shapes, pin the ones that work, record the rest** - `f00cb2ef` (test)

_Note: Task 1 is RED-first TDD (fails for the right reason -- a scalac type-mismatch naming `kettle.sample.Meters` -- on both the acceptance and mapper-unit level, before the fix); Task 2 is the GREEN fix with zero test edits; Task 3 adds a throwaway exploratory probe (run, measured, then replaced in-place with only the permanent tests before commit -- never committed itself)._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `KPropertyDecl.map` gained an opt-in `eraseValueClass` param; `mapClassDef`'s and `mapEnumClass`'s primary-ctor-param mapping each now call `Scala3TypeMapping.tableStakesValueClassUnderlying`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Four new mapper-unit tests: plain-class property/ctor-param erasure, enum ctor-param/property erasure, value-class-own ctor-param stays unerased (control), nullable class property stays boxed (control)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt` - New file: real kotlinc->derive->scalac->JVM proofs for property read/write, data-class property read, a non-value-class control, plus the two pinned generality-sweep shapes (nullable property, parameterised-enum typecheck)

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

### Auto-fixed Issues

None under Rules 1-3 -- the plan's own prescribed fix was implemented as written with no additional bugs found in-band.

### Other deviations (not Rule 1-4, documentation/process only)

**1. Task 2's acceptance-criteria grep `Scala3Param(name, type.toScala3())` = 0 does not hold literally**
- **Found during:** Task 2
- **Issue:** The plan's acceptance criterion `grep -c "Scala3Param(name, type.toScala3())" ... = 0` assumed only the two ctor-param blocks (`mapClassDef`, `mapEnumClass`) contained this exact literal string. A third, pre-existing, unrelated occurrence exists in `KFunctionDecl.map`'s context-parameter mapping (line ~1419) -- explicitly out of this plan's scope guard ("Do NOT touch `KFunctionDecl.map`"). After the fix, the count is 1, not 0.
- **Resolution:** Left `KFunctionDecl.map`'s context-parameter mapping untouched, per the scope guard. The two call sites the plan actually targets (`mapClassDef` ctor params, `mapEnumClass` ctor params) are both fixed and no longer match the literal pattern -- confirmed by reading the diff directly rather than relying on the grep count alone.
- **Files modified:** None beyond the plan's own scope.
- **Verification:** `grep -n "Scala3Param(name, type.toScala3())" kettle-mapper/.../KotlinToScala3Mapper.kt` shows exactly one hit, at `KFunctionDecl.map`'s context-parameter block, unrelated to this plan's two edited ctor-param blocks.
- **Committed in:** `d5430128` (Task 2 commit) -- no separate commit needed, this is a documentation note about the acceptance criterion's own precision, not a code change.

**2. Concurrent sibling-plan (84-02) activity in the same working tree caused transient, non-reproducible `:kettle-compiler-plugin:test` task-level failures**
- **Found during:** Task 2's and Task 3's verification runs
- **Issue:** Plan 84-02 ran concurrently in this same checkout, actively editing `kettle-tasty-emitter/src/main/...` and repeatedly running `rm -rf kettle-compiler-plugin/build/test-results` (and at one point `build/classes`, `build/tmp`) as part of its own RED/GREEN cycle. Several of my own `:kettle-compiler-plugin:test` runs failed at the Gradle task level with `java.io.EOFException` or `java.nio.file.NoSuchFileException` on the shared `build/test-results/test/binary/...` file, or showed `ValueClassMangledMemberAcceptanceTest`/`ValueClassMemberBridgeAcceptanceTest` failing transiently.
- **Resolution:** Did not treat these as regressions. Re-ran in isolation whenever no `gradlew` process from the sibling plan was observed running (`ps aux | grep gradlew`), which consistently produced clean, fully-green runs (109/109 individual tests PASSED across three separate full-selection runs, plus a final isolated run of just `ValueClassMemberBridgeAcceptanceTest` + `ValueClassMemberPositionAcceptanceTest`). No `kettle-tasty-emitter` file was read, let alone edited, by this plan at any point (confirmed via `git diff --stat <plan-base>..HEAD -- kettle-tasty-emitter/` = empty, and every commit in this plan stages only its own files by explicit pathspec).
- **Files modified:** None (no code change caused by or in response to this).
- **Verification:** `./gradlew :kettle-mapper:test --rerun` (unaffected by the sibling plan, since it never touches kettle-mapper) was clean on every run. `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMemberBridgeAcceptanceTest*" --tests "*ValueClassMemberPositionAcceptanceTest*" --rerun` run in isolation (no concurrent `gradlew`) was BUILD SUCCESSFUL, all tests PASSED.
- **Committed in:** N/A -- process note only.

---

**Total deviations:** 0 code-level (Rule 1-4) auto-fixes; 2 process/documentation notes (an overly-broad acceptance-criterion grep pattern, and sibling-plan build-directory contention).
**Impact on plan:** None on the delivered behavior. All required tests pass; the plan's own verification commands were re-run in isolation to confirm the sibling-plan interference was not masking a real regression.

## Issues Encountered
See "Deviations from Plan" above -- both items were process/infrastructure, not code issues, and did not require any change to the plan's own scope or files.

## User Setup Required
None - no external service configuration required.

## Generality Sweep Verdict Table

Measured with `SWEEP_FIXTURE` (interface-dispatched property, nullable property, parameterised enum, top-level property, object property), each shape probed with a real kotlinc->derive->scalac(`-Werror`)->JVM-invoke round trip, then the throwaway probe code was deleted and replaced with only the shapes below that are both in-scope and measured working.

| Shape | Compiles | JVM result | Verdict | Owner |
|---|---|---|---|---|
| (a) Interface-dispatched property (`interface HasM { val m: Meters }`, `ImplM(override val m: Meters)`, called through `HasM`) | Yes (TASTY correctly erases to `Double` via this plan's fix) | `NoSuchMethodError: 'double kettle.sample.HasM.getM()'` -- the real interface method is name-mangled (`getM-OiqZhf4()D`); nothing patches a plain-named forwarder onto the interface's own abstract dispatch point | In-scope, BROKEN (emitter-side gap, same family as plan 84-02's member-function mangled-host fix but for a property getter, not yet covered by any existing `RuntimeBackingKind`) | Hand-off: plan 84-03 or a later plan |
| (b) Nullable class property (`class NullableHolder(val om: Meters?)`, `.om.toString`) | Yes | `"Meters(value=8.0)"` (boxed value class, un-erased by design -- `Meters?` is not table-stakes-erasable) | In-scope, WORKING -- pinned as a permanent test | This plan (84-01), done |
| (c) Parameterised enum (`enum class Lane(val w: Meters) { A(Meters(1.0)) }`, `Lane.A.w`) | Yes (TASTY correctly erases to `Double` via this plan's fix) | `NoSuchMethodError: 'double kettle.sample.Lane.w()'` -- a PRE-EXISTING, value-class-unrelated gap: `EnumRuntimeBacking`'s own KDoc documents that a parameterised enum case's accessor has no runtime backing at all yet (`Scala3EnumCase` carries no per-case constructor-argument data) | In-scope, typechecks; runtime execution is a documented, unrelated pre-existing limitation -- pinned as a typecheck-only test (same precedent as `EnumClassCaseAcceptanceTest`'s `Planet`) | This plan (84-01) pins the typecheck; the runtime gap is a pre-existing, separately-tracked limitation, not this plan's or 84-02/84-03's job |
| (d) Top-level property (`val topM: Meters = Meters(2.0)`) | No -- `Found: kettle.sample.Meters, Required: Double` (unerased, as designed) | N/A | Out of scope by design (`topLevelProperties` call site intentionally not touched) | Measured-only, no test, no production change |
| (e) Object/companion property (`object Holder { val om: Meters = Meters(3.0) }`) | No -- `Found: kettle.sample.Meters, Required: Double` (unerased, as designed) | N/A | Out of scope by design (`mapObjectDef` call site intentionally not touched) | Measured-only, no test, no production change |

## Next Phase Readiness
- Three of Phase 84's four measured shapes (property read, property write, constructor-parameter TASTY declaration, plus data-class property read as a fifth bonus measured shape) are fixed and proven end-to-end (construction itself still fails with a different, access-level error -- plan 84-03's own scope, not claimed here).
- The member-function mangled-name forwarder (plan 84-02, parallel, same wave) is independent of this plan's files and was not touched.
- A new, previously-unmeasured gap surfaced by this plan's own generality sweep: an interface's own abstract value-class-typed property has no runtime backing for its real, name-mangled accessor (shape (a) above) -- worth flagging explicitly to whoever scopes plan 84-03 or a later plan, since it is structurally close to (but not covered by) plan 84-02's member-function forwarder work.
- `VALCLASS-13` stays Pending; plan 84-04 is this phase's closing plan and will tally all of 84-01/84-02/84-03's measured shapes into the final verdict and `docs/FEATURE_PARITY.md` update.

---
*Phase: 84-value-class-member-property-ctor-param-reach*
*Completed: 2026-10-16*

## Self-Check: PASSED
