---
phase: 04-data-classes-enums
plan: 11
subsystem: emitter
tags: [asm, bytecode, jvm, scala3, kotlin, case-class, runtime-backing]

requires:
  - phase: 04-data-classes-enums
    provides: ClassFileFacts/RuntimeContract ground truth (04-09), JvmDescriptors/
      RuntimeBackingSpec/.kettle-backing sidecar/ClassFileEditor (04-10)
provides:
  - CaseClassRuntimeBacking (dev.kettle.emitter.classfile) — moduleClass() builds a real Point$
    (MODULE$, apply/unapply/toString/fromProduct+bridge, Mirror$Product/Serializable); apply()
    augments kotlinc's real root class with x/y/_1/_2/copy/canEqual/productArity/productPrefix/
    productElement/productElementName/productIterator/productElementNames, Product/Serializable
  - RuntimeBackingPass (dev.kettle.emitter.classfile) — the sidecar-driven post-compile step,
    wired into TastyAttributionPass.run BEFORE its own attribution walk
  - real-JVM execution proof: DataClassRuntimeBackingTest drives a real Kotlin data class
    through the real kotlinc + Kettle plugin pipeline and invokes the emitted members by
    reflection on a real JVM
affects: [04-12, 04-13]

tech-stack:
  added: []
  patterns: ["descriptor safety rule: never trust the .kettle-backing sidecar's descriptor over
    kotlinc's real class file — resolve accessors/ctor against the REAL declared members and
    return Skipped(reason) rather than emit lying bytecode", "second ASM-importing file by
    necessity: ClassFileEditor stays the declaration-level Emitter surface, CaseClassRuntimeBacking
    is where branching method BODIES (Type/Label/Opcodes) get written"]

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeBackingTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt

key-decisions:
  - "Every case-class runtime-protocol assertion goes through real reflective invocation on a
    class loaded by a real URLClassLoader (including java.lang.reflect.Proxy over the REAL
    loaded scala.Product interface for fromProduct), never byte inspection alone — byte
    inspection cannot detect a VerifyError"
  - "equals/hashCode/toString, copy$default$1..N, and the Point.apply/unapply/fromProduct static
    forwarders are deliberately NOT emitted (recorded verbatim in CaseClassRuntimeBacking's KDoc
    and in the bytecode_spec) — kotlinc's own equals/hashCode/toString are already correct,
    Kettle's TASTY copy has no default parameters (FIDELITY-01 is v2), and 04-09 measured a real
    consumer never reaches the root class's own apply/unapply/fromProduct"
  - "RuntimeContractGroundTruthTest (04-09) is updated, not deleted: its two Point-owned skip
    assertions now assert the opposite (Point/Point$ are PROVIDED), the Color-owned assertions
    stay (enum backing is 04-12), and the empty-carrier test now targets Color$ instead of
    Point$ — exactly what this plan's own <verification> item 5 anticipated"

patterns-established:
  - "RuntimeBackingPass.run always deletes every .kettle-backing sidecar it finds, whether it
    backed successfully or skipped with a reason — a sidecar can never reach a jar, and a
    second run is a clean, byte-identical no-op"
  - "TastyAttributionPass.run calls RuntimeBackingPass.run FIRST: an ASM ClassReader->ClassWriter
    round trip (ClassFileEditor.augment) drops the TASTY/Scala attributes, so backing must
    happen before attribution, never after"

requirements-completed: []

duration: ~35min
completed: 2026-08-20
---

# Phase 4 Plan 11: Case-class runtime backing (real JVM bytecode) Summary

**`CaseClassRuntimeBacking` gives Kettle-emitted case classes real, executable JVM bytecode — a real `Point$` module
class (`MODULE$`, `apply`/`unapply`/`toString`/`fromProduct`+bridge) and an augmented kotlinc `Point.class` (`x`/`y`/
`_1`/`_2`/`copy`/`canEqual`/`productArity`/`productElement`/...) — proven by direct reflective invocation on a real JVM
through the real kotlinc + Kettle plugin pipeline.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-08-20 (resumed session)
- **Completed:** 2026-08-20T12:02Z
- **Tasks:** 3/3 completed
- **Files modified:** 9 (5 created, 4 modified)

## Accomplishments

- `CaseClassRuntimeBacking.moduleClass(spec, ctorDescriptor)` builds a real `Point$`: `MODULE$`,
  `apply`, `unapply`, `toString`, `fromProduct` plus its mandatory `ACC_BRIDGE` overload, implementing
  `scala.deriving.Mirror$Product` and `java.io.Serializable` — every member proven by real invocation, including
  `fromProduct` against a `java.lang.reflect.Proxy` over the REAL loaded `scala.Product` interface (both a
  primitive-unboxing and a `CHECKCAST` reference-typed accessor case).
- `CaseClassRuntimeBacking.apply(spec, rootClassBytes)` augments kotlinc's real `Point.class`
  in place with `x`/`y`/`_1`/`_2`/`copy`/`canEqual`/`productArity`/`productPrefix`/
  `productElement`/`productElementName`/`productIterator`/`productElementNames`, implementing
  `scala.Product` and `java.io.Serializable`, while leaving kotlinc's own `equals`/`hashCode`/
  `toString`/fields/`<init>` untouched. Enforces the **descriptor safety rule**: accessor and constructor descriptors
  are read back from the REAL class file, never trusted from the sidecar, and a mismatch returns `Skipped(reason)`
  instead of lying bytecode.
- `RuntimeBackingPass.run(dir)` is the sidecar-driven post-compile step: finds every
  `.kettle-backing` sidecar, applies case-class backing, always deletes the sidecar (backed or skipped), and reports an
  explicit — never silent — skip for the not-yet-implemented ENUM branch (`04-12`). Wired into
  `TastyAttributionPass.run` as the FIRST step, before TASTY attribution, because an ASM round trip drops the `TASTY`/
  `Scala` attributes.
- `DataClassRuntimeBackingTest` proves the whole thing end to end: a real Kotlin
  `data class Point(val x: Int, val y: Int)`, through the real kctfork-driven kotlinc with the real
  `KettlePluginRegistrar` attached, through `RuntimeBackingPass`, loaded by a real
  `URLClassLoader` — `apply(1,2)`, `_1()`, `_2()`, `x()`, `productArity()`, `productElement(0)`,
  `productElementName(1)`, `productPrefix()`, `canEqual`, `copy(3,4)`, and `unapply` (reference identity) all execute
  correctly.
- `RuntimeContract.missingFrom(classesDir)` no longer reports any `kettle/sample/Point`-owned entry; only the 7
  `kettle/sample/Color$`-owned entries remain (enum backing is 04-12's job).
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as this plan's own scope requires — only 04-13
  may close them.

## Task Commits

1. **Task 1+2: CaseClassRuntimeBacking — Point$ module class and root-class augmentation** - `4abe672` (feat)
2. **Task 3a: RuntimeBackingPass — wire runtime backing into the post-compile pass** - `e0f451f` (feat)
3. **Task 3b: DataClassRuntimeBackingTest — real-pipeline execution proof** - `3d58164` (test)
4. **Docs fix: ClassFileEditor's stale sole-ASM-importer KDoc claim** - `0691157` (docs)

_Tasks 1 and 2 share one file (`CaseClassRuntimeBacking.kt`) per the plan's own `<files>` list and were implemented and
tested together; all 15 behavior tests passed on the first real run, no RED-then-GREEN iteration was needed since the
bytecode shapes came straight from the plan's own measured `<bytecode_spec>` table._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` -
  `moduleClass()` (Task 1) and `apply()`/`BackingResult` (Task 2), plus shared bytecode-shape helpers (`loadArgs`/
  `unbox`/`box`/`constructAndReturn`/`throwIndexOutOfBounds`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt` - 15 tests, every assertion
  via real reflective invocation on a loaded class
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - the sidecar-driven
  post-compile step
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` - 5 tests:
  backs both class files and deletes the sidecar, idempotent second run, ENUM-kind skip message, missing-root-class
  skip, nonexistent-directory no-op
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt` - calls
  `RuntimeBackingPass.run` first; `Report` grows a defaulted `runtimeBacking` field
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt` - prints `backed=`/
  `skipped=` counts plus each skip reason
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` - KDoc correction (no longer
  the sole ASM-importing file)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeBackingTest.kt` - 4 tests: no skips/no
  sidecar survives, declared-member proof, real-JVM execution proof,
  `RuntimeContract.missingFrom` reports no Point-owned entry
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt` - updated (see
  Deviations) to reflect that case-class backing now closes the Point half of the frozen contract

## Measured Facts (recorded per this plan's `<output>` directive)

### (a) Final method inventory, real pipeline (`DataClassRuntimeBackingTest` fixture: real kotlinc
`data class Point(val x: Int, val y: Int)`)

`Point$.class`:

```
FIELDS:  MODULE$Lkettle/sample/Point$;
METHODS: <clinit>()V, <init>()V, apply(II)Lkettle/sample/Point;,
         fromProduct(Lscala/Product;)Ljava/lang/Object;, fromProduct(Lscala/Product;)Lkettle/sample/Point;,
         toString()Ljava/lang/String;, unapply(Lkettle/sample/Point;)Lkettle/sample/Point;
INTERFACES: scala/deriving/Mirror$Product, java/io/Serializable
```

`Point.class` (augmented in place):

```
FIELDS:  xI, yI
METHODS: <init>(II)V, _1()I, _2()I, canEqual(Ljava/lang/Object;)Z, component1()I, component2()I,
         copy$default(Lkettle/sample/Point;IIILjava/lang/Object;)Lkettle/sample/Point;,
         copy(II)Lkettle/sample/Point;, equals(Ljava/lang/Object;)Z, getX()I, getY()I, hashCode()I,
         productArity()I, productElement(I)Ljava/lang/Object;, productElementName(I)Ljava/lang/String;,
         productElementNames()Lscala/collection/Iterator;, productIterator()Lscala/collection/Iterator;,
         productPrefix()Ljava/lang/String;, toString()Ljava/lang/String;, x()I, y()I
INTERFACES: scala/Product, java/io/Serializable
```

Note: kotlinc's own `component1`/`component2`/`copy$default` survive untouched — a different name/signature shape than
Scala's `copy$default$1`/`copy$default$2` (Kettle's TASTY declares no default parameters for `copy`, so nothing calls
these), confirming no name collision risk.

### (b) `VerifyError`/`ClassFormatError` encountered

**None.** Every bytecode shape came directly from the plan's own measured `<bytecode_spec>`
table (`Type.getType(...).getOpcode(...)` for slot widths, `COMPUTE_FRAMES` for the branching
`productElement`/`productElementName` `tableswitch` bodies) and passed real-JVM loading and invocation on the first test
run, for both the isolated-fixture tests (`CaseClassRuntimeBackingTest`) and the real-pipeline test
(`DataClassRuntimeBackingTest`). No retries were needed on the bytecode-shape side.

One real, unrelated Kotlin K2 compiler-inference issue WAS found and fixed (see Deviations):
`continue` inside a `try`/`finally` ahead of a nested `when(val ...)` block caused
`mutableListOf<Path>().plusAssign` to be miscompiled as an immutable-list reassignment (`'val' cannot be reassigned`) —
a compile-time typing bug, not a runtime `VerifyError`.

### (c) Remaining `RuntimeContract.missingFrom()` set after this plan

Exactly the 7 `kettle/sample/Color$`-owned entries (enum backing is 04-12's job):

```
MemberRef(FIELD,  kettle/sample/Color$, MODULE$,     Lkettle/sample/Color$;)
MemberRef(FIELD,  kettle/sample/Color$, RED,         Lkettle/sample/Color;)
MemberRef(FIELD,  kettle/sample/Color$, GREEN,       Lkettle/sample/Color;)
MemberRef(FIELD,  kettle/sample/Color$, BLUE,        Lkettle/sample/Color;)
MemberRef(METHOD, kettle/sample/Color$, values,      ()[Lkettle/sample/Color;)
MemberRef(METHOD, kettle/sample/Color$, valueOf,     (Ljava/lang/String;)Lkettle/sample/Color;)
MemberRef(METHOD, kettle/sample/Color$, fromOrdinal, (I)Lkettle/sample/Color;)
```

No `kettle/sample/Point`- or `kettle/sample/Point$`-owned entry remains missing.
`kettle/sample/Color.ordinal` was already provided (04-09's reflection fallback onto
`java.lang.Enum` once `Color extends java.lang.Enum`, or already covered — not newly closed by this plan, which touches
zero enum code).

### (d) The 04-09 `_1`/`_2` instability flagged for this plan's attention

Not re-investigated as a root cause per se (out of this plan's scope — the instability was in scalac's PATTERN-MATCH
compilation choice against Kettle's TASTY, not in whether `_1`/`_2` exist as real methods). `_1`/`_2` are now real,
executable, verified-correct methods on the augmented root class (proven directly in `CaseClassRuntimeBackingTest` and
via the real pipeline in
`DataClassRuntimeBackingTest`). `RuntimeContractGroundTruthTest`'s own
`real scalac compiling against Kettle TASTY emits exactly the frozen contract` test — which filters the unstable `_1`/
`_2` refs before comparing — still passes unchanged, confirming the instability is unaffected by (neither caused nor
cured by) landing real method bodies. Worth a dedicated look only if 04-13's real-scalac round trip surfaces it again.

## Decisions Made

- See `key-decisions` in frontmatter: the descriptor safety rule, the deliberate non-emissions (documented verbatim in
  code per the plan's own instruction so a future reader does not
  "complete" the inventory without new measurement), and updating rather than deleting
  `RuntimeContractGroundTruthTest`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Kotlin K2 compiler mutability-inference bug: `continue` inside `try`/`finally` ahead of a
nested `when(val ...)` block**

- **Found during:** Task 3 (`RuntimeBackingPass.kt`)
- **Issue:**
  `for (sidecar in sidecars) { try { ...; if (cond) { skipped += "..."; continue }; when (...) { ... backed += x } } finally { ... } }`
  failed to compile: `backed += rootClassFile` was diagnosed as `'val' cannot be reassigned` /
  `Assignment type mismatch: actual type is List<Path!>, but MutableList<Path> was expected`, even though `backed` was
  declared `val backed = mutableListOf<Path>()`. Renaming the variable did not help; the trigger was specifically the
  early `continue` combined with the doubly-nested `when` reading/writing the same captured mutable list later in the
  same `try` scope.
- **Fix:** Restructured the loop body to an `if (!exists) { skip } else { when (...) { ... } }` shape with no early
  `continue`, and switched `backed +=` to `backed.add(...)` for clarity. Compiles and behaves identically.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:compileKotlin` then the full `RuntimeBackingPassTest` suite, all
  green.
- **Committed in:** `e0f451f` (Task 3 commit)

**2. [Rule 1 - Bug/expected drift] Updated `RuntimeContractGroundTruthTest` (04-09) for the now-provided Point half of
the contract**

- **Found during:** Task 3, running the whole `:kettle-compiler-plugin:test` module
- **Issue:** 04-09's `RuntimeContractGroundTruthTest` asserted `kettle/sample/Point$.apply` and
  `kettle/sample/Point.canEqual` were REPORTED MISSING, and that `Point$.class` was an empty carrier — true before this
  plan's production code existed, false now that case-class runtime backing lands. This plan's own `<verification>` item
  5 explicitly anticipated this: "its
  `missingFrom` assertion is only required to be NON-EMPTY, and the enum half is still missing after this plan."
- **Fix:** Renamed and rewrote the two affected tests: the "still missing" test now asserts the Color-owned entries are
  still missing (enum half, 04-12's job) AND that the two named Point-owned entries are now PROVIDED (not silently
  dropped — the opposite assertion, still a real check); the "empty carriers" test now targets `Color$` and additionally
  asserts `Point$`
  is no longer empty. `DataClassAcceptanceTest.kt`/`DataClassUnapplyAcceptanceTest.kt` were left completely untouched
  (`git diff --stat` confirmed empty), as required.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test` green on both
  `-PscalaTestVersion=3.3.8` and `=3.8.4`; `./gradlew :kettle-gradle-plugin:test` green.
- **Committed in:** `3d58164` (Task 3 commit)

**3. [Rule 1 - Bug/stale doc] Corrected `ClassFileEditor`'s KDoc claim of being the sole ASM-importing file**

- **Found during:** Post-Task-3 review
- **Issue:** `ClassFileEditor`'s file KDoc (written by 04-10) claimed it was "the ONLY file in Kettle allowed to import
  `org.objectweb.asm`" — now false, since `CaseClassRuntimeBacking.kt`
  necessarily imports `Type`/`Label`/`Opcodes` directly for branching method bodies.
- **Fix:** Updated the KDoc to note the 04-11 exception and the invariant that is actually preserved:
  `CaseClassRuntimeBacking` never constructs its own `ClassWriter`, only calls into
  `ClassFileEditor.augment`/`moduleClass`.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt`
- **Verification:** Compiles; no behavior change.
- **Committed in:** `0691157`

---

**Total deviations:** 3 auto-fixed (1 blocking compiler-quirk workaround, 1 expected test-behavior update anticipated by
the plan's own verification section, 1 stale-doc correction)
**Impact on plan:** All three necessary and in scope. No architectural changes, no scope creep.

## Issues Encountered

None beyond the Kotlin K2 compiler-inference quirk documented above (Deviation 1), which is a Kotlin-lexer/typechecker
mechanics issue in this plan's own new code, not a bytecode-generation problem.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- 04-12 (enum runtime backing) has the identical infrastructure to build against:
  `RuntimeBackingSpec`/`ClassFileEditor` (04-10) plus the now-proven `RuntimeBackingPass`
  wiring pattern (an explicit `RuntimeBackingKind.ENUM ->` branch already exists in
  `RuntimeBackingPass.kt`, currently an explicit, reported no-op reading `"04-12"` — replace its body, do not add a new
  dispatch point) and the shared bytecode-shape helpers in
  `CaseClassRuntimeBacking.kt` (`loadArgs`/`unbox`/`box`/`throwIndexOutOfBounds`) are directly reusable for enum's
  `values`/`valueOf`/`fromOrdinal` bodies.
- `RuntimeContract.missingFrom()` is down to exactly the 7 `Color$`-owned entries — 04-12's own target is now precisely
  specified and directly measurable.
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as this plan's own scope requires — only
  04-13's real-scalac round trip may close them.

---

*Phase: 04-data-classes-enums*
*Completed: 2026-08-20*

## Self-Check: PASSED

All 5 created source files plus this SUMMARY.md confirmed present on disk; all 4 commit hashes (`4abe672`, `e0f451f`,
`3d58164`, `0691157`) confirmed present in `git log`.
