---
phase: 04-data-classes-enums
plan: 12
subsystem: emitter
tags: [asm, bytecode, jvm, scala3, kotlin, enum, runtime-backing]

requires:
  - phase: 04-data-classes-enums
    provides: ClassFileFacts/RuntimeContract ground truth (04-09), JvmDescriptors/
      RuntimeBackingSpec/ClassFileEditor (04-10), CaseClassRuntimeBacking/
      RuntimeBackingPass wiring pattern (04-11)
provides:
  - EnumRuntimeBacking (dev.kettle.emitter.classfile) — moduleClass() builds a real
    Color$ (MODULE$, case-aliasing RED/GREEN/BLUE fields, values/valueOf/
    fromOrdinal/ordinal+bridge, Mirror$Sum/Serializable); apply() augments
    kotlinc's real root class with canEqual/productArity/productElement/
    productPrefix, implementing scala.Product/scala.reflect.Enum
  - ClassFileEditor.Emitter.appendToClinit — a moduleClass()-only hook letting a
    caller append extra static-field-assignment bytecode into <clinit> right
    after MODULE$ is constructed
  - RuntimeBackingPass's ENUM branch now performs real backing (was an explicit
    04-11-authored not-implemented skip)
  - real-JVM execution proof: kettle-compiler-plugin's EnumRuntimeBackingTest
    drives a real Kotlin enum class through the real kotlinc + Kettle plugin
    pipeline and invokes the emitted members by reflection on a real JVM
  - RuntimeContract.missingFrom(classesDir) is now EMPTY for Point+Color emitted
    together — the whole gap 04-VERIFICATION.md found is closed at the
    reflection-execution level
affects: [04-13]

tech-stack:
  added: []
  patterns: ["appendToClinit: moduleClass() defers writing <clinit>'s RETURN until
    every Emitter.appendToClinit registration has run, so a caller can assign
    extra static fields right after MODULE$ is constructed — augment() never
    consumes these appends, by design", "case-aliasing, not construction: Color$'s
    RED/GREEN/BLUE fields are assigned via GETSTATIC on kotlinc's own real,
    already-constructed enum constants (Color.RED etc.), never NEW'd — Kettle
    enum cases are plain companion vals (04-02 Decision A), so there is nothing
    to construct, only a reference to copy", "deliberate helper duplication: a
    small set of ASM bytecode-shape helpers (pushInt/throwIndexOutOfBounds) are
    copied verbatim from CaseClassRuntimeBacking.kt into EnumRuntimeBacking.kt
    with an explanatory comment, rather than factored into a shared file, since
    this plan's own files_modified list did not include CaseClassRuntimeBacking.kt"]

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt

key-decisions:
  - "productPrefix is explicitly overridden to delegate to java.lang.Enum's own
    final name() — scala.Product's DEFAULT productPrefix silently returns the
    empty string, not the case name, so leaving it unoverridden would produce a
    real, easy-to-miss wrong-value bug rather than a compile error (flagged by
    plan review, verified by a real-JVM assertion that productPrefix() on RED
    returns \"RED\", not \"\")"
  - "ordinal/equals/hashCode are NOT re-emitted on the root class: they are
    final, inherited from java.lang.Enum, and a final inherited method DOES
    satisfy an interface's abstract method under normal JVM interface dispatch
    (the same mechanism every java.lang.Enum subclass uses to satisfy
    Comparable's compareTo) — no bridge needed"
  - "productArity/productElement are constant-0/always-throwing: this plan
    covers only PARAMETERLESS enums (Scala3EnumCase carries no per-case
    constructor-argument data as of 04-02/04-10); parameterized-enum runtime
    execution (enum class Planet(val mass: Double), typecheck-tested by 04-08)
    remains untouched by this plan and stays exactly as typecheck-only as it
    was before"
  - "EnumRuntimeBackingTest.kt (kettle-compiler-plugin)'s real-JVM execution
    test needed the running test JVM's own kotlin-stdlib jar added explicitly
    to the URLClassLoader — ScalaOracle.classpathEntries is Scala-only, and
    kotlinc compiles Color's synthesized 'entries' val into a call to
    kotlin.enums.EnumEntriesKt, which is absent from that classpath"
  - "RuntimeContractGroundTruthTest (04-09) is updated, not deleted: the two
    tests that asserted a non-empty gap / an empty Color$ carrier now assert
    the opposite (missingFrom is empty; neither companion class file is an
    empty carrier), exactly the pattern 04-11 established for the Point half"

patterns-established:
  - "RuntimeBackingPass's ENUM and CASE_CLASS branches are now symmetric: both
    call apply(spec, rootBytes), write rootBytes/moduleBytes back on Backed,
    and add the reason to skipped on Skipped — no special-casing left"

requirements-completed: []

duration: ~25min
completed: 2026-08-20
---

# Phase 4 Plan 12: Enum runtime backing (real JVM bytecode) Summary

**`EnumRuntimeBacking` gives Kettle-emitted Kotlin enum classes real, executable JVM bytecode — a real `Color$` module class (`MODULE$`, case-aliasing fields, `values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge) and an augmented kotlinc `Color.class` (`canEqual`/`productArity`/`productElement`/`productPrefix`) — proven by direct reflective invocation on a real JVM through the real kotlinc + Kettle plugin pipeline, closing `RuntimeContract.missingFrom` to empty for Point+Color together.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-08-20T10:07Z (continuing directly after 04-11)
- **Completed:** 2026-08-20T10:26Z
- **Tasks:** 3/3 completed
- **Files modified:** 7 (3 created, 4 modified)

## Accomplishments

- `EnumRuntimeBacking.moduleClass(spec, rootDescriptor)` builds a real `Color$`:
  `MODULE$`, case-aliasing static fields `RED`/`GREEN`/`BLUE` (assigned in
  `<clinit>` — via the new `ClassFileEditor.Emitter.appendToClinit` hook — to
  kotlinc's OWN real, already-constructed enum constants), `values`, `valueOf`,
  `fromOrdinal`, `ordinal` + its mandatory `ACC_BRIDGE` overload, implementing
  `scala.deriving.Mirror$Sum` and `java.io.Serializable`.
- `EnumRuntimeBacking.apply(spec, rootClassBytes)` augments kotlinc's real
  `Color.class` in place with `canEqual`/`productArity`/`productElement`/
  `productPrefix`, implementing `scala.Product` and `scala.reflect.Enum`, while
  leaving kotlinc's own `ordinal`/`equals`/`hashCode`/`toString`/`values`/
  `valueOf`/case fields untouched. Resolves each declared entry name against a
  REAL declared static field of the root's own descriptor — mirroring 04-11's
  descriptor safety rule — and returns `Skipped(reason)` on a mismatch instead
  of lying bytecode.
- `ClassFileEditor.Emitter` gained `appendToClinit`: `moduleClass()` now runs
  the caller's `build` block BEFORE writing `<clinit>`, so registered appends
  (the case-field assignments) run right after `MODULE$` is constructed. Only
  meaningful inside `moduleClass`'s own `build` block — `augment()` never reads
  the registered appends.
- `RuntimeBackingPass.run(dir)`'s `ENUM` branch now calls
  `EnumRuntimeBacking.apply` instead of reporting the 04-11-authored
  not-implemented skip — the branch is now exactly symmetric with `CASE_CLASS`.
- `EnumRuntimeBackingTest` (kettle-compiler-plugin) proves the whole thing end
  to end: a real Kotlin `enum class Color { RED, GREEN, BLUE }`, through the
  real kctfork-driven kotlinc with the real `KettlePluginRegistrar` attached,
  through `RuntimeBackingPass`, loaded by a real `URLClassLoader` —
  `values()`, `valueOf("GREEN")`, `fromOrdinal(0)`, `ordinal(RED)`,
  `canEqual`, `productPrefix()`, `productArity()` all execute correctly.
- `RuntimeContract.missingFrom(classesDir)` is now **empty** when Point and
  Color are compiled together — the entire gap `04-VERIFICATION.md` found
  (`KettleClassFileWriter.emptyClass()` hard-coding zero methods/fields) is
  closed at the reflection-execution level. Only 04-13's real-scalac round
  trip remains.
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as
  this plan's own scope requires — only 04-13 may close them.

## Task Commits

1. **Task 1+2: EnumRuntimeBacking — Color$ module class and root-class augmentation** - `4a6a68e` (feat)
2. **Task 3: RuntimeBackingPass wiring + real-pipeline proof + RuntimeContractGroundTruthTest update** - `4a40490` (test)

_Tasks 1 and 2 share one file (`EnumRuntimeBacking.kt`) per the plan's own `<files>` list and were implemented and tested together, mirroring how 04-11 combined its own Tasks 1 and 2. All 10 behavior tests in `EnumRuntimeBackingTest.kt` (kettle-tasty-emitter) came from RED (unresolved-reference compile failure, since the file did not exist) to GREEN on the plan's own measured bytecode shapes with only two real fixture bugs found along the way (see Deviations)._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt` -
  `moduleClass()` (Task 1) and `apply()`/`EnumBackingResult` (Task 2), plus
  duplicated-with-comment bytecode-shape helpers (`pushInt`/`throwIndexOutOfBounds`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt` -
  10 tests, every assertion via real reflective invocation on a loaded class,
  including a hand-rolled stub `Color` mimicking kotlinc's real JVM-enum shape
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` -
  `Emitter.appendToClinit` + `moduleClass()` restructured to write `<clinit>`
  after `build()` runs; KDoc updated for the third ASM-importing file
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` -
  `ENUM` branch now calls `EnumRuntimeBacking.apply`, symmetric with `CASE_CLASS`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` -
  replaced the stale not-implemented-message test with a real backing test
  (stub JVM-enum-shaped `Color.class`, hand-written `.kettle-backing` sidecar)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt` -
  5 tests: no skips/no sidecar survives, declared-member proof, real-JVM
  execution proof, `RuntimeContract.missingFrom` reports no Color-owned entry,
  `RuntimeContract.missingFrom` is empty for Point+Color together
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt` -
  updated (see Deviations): the two tests that asserted a non-empty gap / an
  empty `Color$` carrier now assert the opposite

## Measured Facts (recorded per this plan's `<output>` directive)

### (a) Final method inventory, real pipeline (`EnumRuntimeBackingTest` fixture: real kotlinc `enum class Color { RED, GREEN, BLUE }`)

`Color$.class`:
```
FIELDS:  MODULE$Lkettle/sample/Color$;, REDLkettle/sample/Color;,
         GREENLkettle/sample/Color;, BLUELkettle/sample/Color;
METHODS: <clinit>()V, <init>()V, fromOrdinal(I)Lkettle/sample/Color;,
         ordinal(Ljava/lang/Object;)I, ordinal(Lkettle/sample/Color;)I,
         valueOf(Ljava/lang/String;)Lkettle/sample/Color;,
         values()[Lkettle/sample/Color;
INTERFACES: scala/deriving/Mirror$Sum, java/io/Serializable
```

`Color.class` (augmented in place):
```
METHODS (added): canEqual(Ljava/lang/Object;)Z, productArity()I,
         productElement(I)Ljava/lang/Object;, productPrefix()Ljava/lang/String;
INTERFACES (added): scala/Product, scala/reflect/Enum
```
kotlinc's own `ordinal()`/`equals`/`hashCode`/`toString`/`values()`/
`valueOf(String)`/`RED`/`GREEN`/`BLUE` fields all survive completely
untouched (`ClassFileEditor.Emitter.method` silently skips already-declared
members).

### (b) `VerifyError`/`ClassFormatError` encountered

**None.** Every bytecode shape came directly from this plan's own measured
`<measured_facts>` table and passed real-JVM loading and invocation on the
first correctly-fixtured test run (see Deviations for the two hand-rolled
JVM-enum-fixture bugs that had to be fixed before that — both were test-fixture
bugs, not production bytecode bugs).

### (c) `RuntimeContract.missingFrom()` after this plan

**Empty**, for Point and Color compiled together — the entire gap
`04-VERIFICATION.md` found is closed at the reflection-execution level:
```
RuntimeContract.missingFrom(out.classesDir).isEmpty()  // true
```
No `kettle/sample/Point`-, `kettle/sample/Point$`-, `kettle/sample/Color`-, or
`kettle/sample/Color$`-owned entry remains missing. Only 04-13's real-scalac
round trip (compiling a real Scala 3 consumer against this output) remains to
close `DATA-01`/`DATA-02` for real.

### (d) Parameterized-enum scope boundary — explicit restatement

This plan (and 04-12's own objective) covers **only** parameterless enums
(`enum class Color { RED, GREEN, BLUE }` — the sole shape 04-09's frozen
`RuntimeContract` measures). `Scala3EnumCase` (`kettle-model/.../Scala3Tree.kt`)
carries no per-case constructor-argument data as of 04-02/04-10, so
`EnumRuntimeBacking.apply`'s `productArity`/`productElement` are hard-coded to
constant-0/always-throwing — there is nothing to vary per case. Runtime
EXECUTION for enums WITH constructor arguments (`enum class Planet(val mass:
Double, ...)`, already typecheck-tested by 04-08's `EnumClassCaseAcceptanceTest`)
stays exactly as typecheck-only as it was before this plan. Closing it for
real needs a future plan that extends `RuntimeBackingSpec`'s `ENUM` variant
with per-case accessor data before `EnumRuntimeBacking` can do anything richer
here — nobody should assume it is silently covered by this plan.

## Decisions Made

- See `key-decisions` in frontmatter: the `productPrefix` override (a real,
  easy-to-miss correctness gap flagged by plan review), the final-inherited-
  method reasoning for not re-emitting `ordinal`/`equals`/`hashCode`, the
  deliberate parameterless-only scope for `productArity`/`productElement`, the
  kotlin-stdlib classpath fix needed for the real-pipeline execution test, and
  updating (not deleting) `RuntimeContractGroundTruthTest`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `EnumRuntimeBackingTest` (kettle-tasty-emitter)'s hand-rolled `URLClassLoader` was missing the scala3-library jar**
- **Found during:** Task 1, first test run
- **Issue:** `classpathLoader(tmp)` only added `tmp` to the `URLClassLoader`'s
  URLs, unlike 04-11's `CaseClassRuntimeBackingTest.classpathLoader`, which
  also adds `ScalaOracle.scala3LibraryJar` + `ScalaOracle.classpathEntries`.
  Every test loading the module class (which implements
  `scala.deriving.Mirror$Sum`/`java.io.Serializable`) failed with
  `NoClassDefFoundError: scala/deriving/Mirror$Sum` or `scala/Product`.
- **Fix:** Matched 04-11's `classpathLoader` exactly: added
  `ScalaOracle.scala3LibraryJar` and `ScalaOracle.classpathEntries` to the URL
  list.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt`
- **Verification:** All 10 tests in the file passed after the fix.
- **Committed in:** `4a6a68e` (Task 1+2 commit)

**2. [Rule 1 - Bug] Hand-rolled stub `Color` fixture was missing the `ACC_ENUM` class-level access flag**
- **Found during:** Task 1, `valueOf` test
- **Issue:** The stub `Color` class used to prove `moduleClass`/`apply` set
  `ACC_ENUM` on each case FIELD but not on the class itself. `java.lang.Enum`'s
  own `valueOf(Class, String)` calls `Class.isEnum()`, which requires the
  class-level `ACC_ENUM` bit, not just the field-level one — the stub failed
  with `IllegalArgumentException: kettle.sample.Color is not an enum class`,
  a fixture bug (kotlinc's real output always sets both), not a production
  bytecode bug.
- **Fix:** Added `Opcodes.ACC_ENUM` to the stub class's own `visit()` access
  flags in both `EnumRuntimeBackingTest.kt` (kettle-tasty-emitter) and the
  equivalent fixture in `RuntimeBackingPassTest.kt`.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt`, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt`
- **Verification:** All tests passed after the fix.
- **Committed in:** `4a6a68e` / `4a40490`

**3. [Rule 3 - Blocking] Real-pipeline execution test needed kotlin-stdlib on its `URLClassLoader`**
- **Found during:** Task 3, `EnumRuntimeBackingTest` (kettle-compiler-plugin)
- **Issue:** `DataClassRuntimeBackingTest`'s (04-11) `URLClassLoader` pattern
  (`out.classesDir` + `ScalaOracle.classpathEntries`, a Scala-only classpath)
  worked for `Point` but not `Color`: kotlinc compiles the synthesized
  `entries` val every Kotlin enum gets into a call to
  `kotlin.enums.EnumEntriesKt.enumEntries(...)`, executed in `Color.<clinit>`,
  which threw `NoClassDefFoundError: kotlin/enums/EnumEntriesKt`.
- **Fix:** Located the already-running test JVM's own `kotlin-stdlib` jar via
  `Class.forName("kotlin.enums.EnumEntriesKt").protectionDomain.codeSource.location`
  (this module already depends on kotlin-stdlib to compile/run at all) and
  added it explicitly to the `URLClassLoader`'s URLs.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt`
- **Verification:** The execution test passed after the fix; whole
  `:kettle-tasty-emitter:test :kettle-compiler-plugin:test` green on both
  matrix legs.
- **Committed in:** `4a40490` (Task 3 commit)

**4. [Rule 1 - Bug/expected drift] Updated `RuntimeContractGroundTruthTest` (04-09) for the now-closed enum half of the contract**
- **Found during:** Task 3, running the whole `:kettle-compiler-plugin:test` module
- **Issue:** 04-09's `RuntimeContractGroundTruthTest` asserted `missingFrom`
  was non-empty (the enum half) and that `Color$.class` was an empty carrier —
  true before this plan's production code existed, false now that enum
  runtime backing lands.
- **Fix:** Renamed and rewrote the two affected tests, exactly mirroring how
  04-11 handled the equivalent Point-side drift: the "gap" test now asserts
  `missingFrom` is EMPTY and every previously-named Point-/Color-owned label
  is PROVIDED; the "empty carrier" test now asserts NEITHER companion class
  file is an empty carrier. `SimpleEnumAcceptanceTest.kt`/
  `EnumClassCaseAcceptanceTest.kt` were left completely untouched
  (`git diff --stat` confirmed empty), as required.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test`
  green on both `-PscalaTestVersion=3.3.8` and `=3.8.4`.
- **Committed in:** `4a40490` (Task 3 commit)

---

**Total deviations:** 4 auto-fixed (2 test-fixture bugs found via TDD's own RED runs, 1 real-pipeline classpath gap, 1 expected test-behavior update anticipated by the plan's own scope)
**Impact on plan:** All four necessary and in scope. No architectural changes, no scope creep, no production-bytecode bugs — every fix was in test code.

## Issues Encountered

None beyond the four deviations documented above, all test-code/test-fixture
issues surfaced by TDD's own RED-then-GREEN cycle, not production bytecode
defects.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- 04-13 (the real-scalac round trip closing DATA-01/DATA-02 for real) can now
  build directly against `RuntimeContract.missingFrom(classesDir).isEmpty()`
  for Point+Color together — the reflection-execution half of both
  requirements is fully proven; only the real Scala 3 consumer compile-and-run
  step remains.
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as
  this plan's own scope requires — only 04-13 may close them.
- Parameterized-enum runtime execution is explicitly, honestly still
  untouched (see Measured Facts (d)) — a future plan, not 04-13, would need to
  extend `RuntimeBackingSpec`'s `ENUM` variant with per-case accessor data.

---

*Phase: 04-data-classes-enums*
*Completed: 2026-08-20*

## Self-Check: PASSED

All 3 created source files plus this SUMMARY.md confirmed present on disk; all
4 modified files confirmed present; both commit hashes (`4a6a68e`, `4a40490`)
confirmed present in `git log`.
