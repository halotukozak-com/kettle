---
phase: 04-data-classes-enums
plan: 10
subsystem: emitter
tags: [asm, bytecode, jvm-descriptors, runtime-backing, classfile-editor]

requires:
  - phase: 04-data-classes-enums
    provides: ClassFileFacts (04-09, dev.kettle.testkit) — the ASM-backed reader this plan's
      ClassFileEditorTest asserts with; RuntimeContract ground truth (04-09) this plan's infrastructure
      will eventually be driven to satisfy
provides:
  - JvmDescriptors (dev.kettle.emitter.classfile) — Scala3TypeRef -> exact JVM descriptor/internal name,
    plus primitive/box/unbox helpers
  - RuntimeBackingSpec + RuntimeBackingKind (dev.kettle.emitter.classfile) — the case-class/enum runtime
    semantics model and its .kettle-backing sidecar text format (render/parse)
  - Scala3TastyEmitter.writeTo now writes <Root>.kettle-backing beside the .tasty for a case-class/enum
    unit
  - ClassFileEditor (dev.kettle.emitter.classfile) — augment()/moduleClass() ASM primitives producing
    real, loadable, executable bytecode with COMPUTE_FRAMES
affects: [04-11, 04-12, 04-13]

tech-stack:
  added: []
  patterns: ["ASM import confined to exactly one file per module (ClassFileEditor.kt) — grep-enforced",
    "getCommonSuperClass never calls super inside a compiler plugin, to avoid Class.forName-based
    classloading of target-classpath types", "line-oriented deterministic sidecar text format instead of
    a JSON dependency for cross-phase (IR-time -> post-compile-time) data"]

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt
  modified:
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt

key-decisions:
  - "ASM 9.10.1 (already catalogued in 04-09) added as implementation(libs.asm) in kettle-tasty-emitter,
    confined to ClassFileEditor.kt only — verified by grep -rl org.objectweb.asm kettle-tasty-emitter/src/main"
  - "getCommonSuperClass override returns java/lang/Object for any non-identical type pair and never calls
    super — the default Class.forName-based merge would throw TypeNotPresentException for target-classpath
    types (kettle/sample/Point, scala/Product) that are not on Kettle's own runtime classpath"
  - "augment()'s idempotency is achieved by collecting the input class's own declared name+descriptor set
    via a SKIP_CODE/SKIP_DEBUG/SKIP_FRAMES first pass, then having Emitter.method()/field() consult that
    set before emitting — augmenting the same class twice with the same builder is a real no-op, not just
    duplicate-tolerant"

patterns-established:
  - "ClassFileEditor.Emitter is the only ASM-shaped surface any caller outside classfile/ needs — no other
    file gets an org.objectweb.asm import in its signature"
  - "RuntimeBackingSpec.SIDECAR_EXTENSION/.of()/.render()/.parse() is the reusable IR-time -> post-compile-
    time channel 04-11/04-12 write into and TastyAttributionPass (04-11) will consume and delete"

requirements-completed: []

duration: ~20min
completed: 2026-08-20
---

# Phase 4 Plan 10: Shared JVM bytecode infrastructure Summary

**`JvmDescriptors` (the Scala3TypeRef -> JVM-descriptor erasure table), `RuntimeBackingSpec` (the `.kettle-backing`
sidecar carrying case-class/enum semantics from IR-generation time to post-compile time), and `ClassFileEditor` (
ASM-backed `augment()`/`moduleClass()` producing real, verifiable, executable bytecode) — the three pieces of shared
infrastructure 04-11 (case-class backing) and 04-12 (enum backing) both need, with nothing case-class- or enum-specific
generated yet.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-08-20T09:22Z
- **Completed:** 2026-08-20T09:42Z (approx)
- **Tasks:** 3/3 completed
- **Files modified:** 8 (6 created, 2 build/source edits)

## Accomplishments

- `JvmDescriptors.descriptorOf`/`methodDescriptor`/`internalNameOf` turn any `Scala3TypeRef` Kettle can pickle into its
  exact JVM descriptor — all nine primitives, `java.lang.Object`/`String` aliases, single-argument `Array[T]`, plain
  reference types, and type-parameter erasure to `Object` — while rejecting owner-qualified refs and non-`Array` applied
  refs loudly. `boxedInternalName`/
  `boxesRunTimeUnboxMethod` supply the primitive<->boxed bridging real method bodies will need.
- `RuntimeBackingSpec` models a case class (`accessors` in constructor order) or an enum (`entryNames` in ordinal order)
  and renders/parses a deterministic, ASCII, line-oriented `.kettle-backing` sidecar.
  `Scala3TastyEmitter.writeTo` now writes `<Root>.kettle-backing` beside the `.tasty` for exactly the units that carry
  that semantics; a plain class, a plain object, and the `$package` facade are unaffected.
- `ClassFileEditor` — the only file allowed to import `org.objectweb.asm` — provides `augment()` (add interfaces/methods
  to an existing class file, idempotently, with all originals preserved) and
  `moduleClass()` (build a `Foo$` module class from scratch with a working `MODULE$`). Both use
  `COMPUTE_FRAMES` with an overridden `getCommonSuperClass` that never triggers classloading. Proven on a real JVM: a
  `tableswitch`-branching method verifies and executes correctly for in-range and out-of-range inputs, a module class's
  `MODULE$` loads non-null via `URLClassLoader`, and
  `CompanionClassWriter.addTastyAttributes` still accepts ASM-augmented bytes.
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as this plan's scope requires.

## Task Commits

1. **Task 1: JvmDescriptors — the erasure table** - `a2dbcfd` (feat)
2. **Task 2: RuntimeBackingSpec and the .kettle-backing sidecar** - `edebd39` (feat)
3. **Task 3: ClassFileEditor — ASM primitives that produce loadable, runnable bytecode** - `cadfe06` (feat)

_All three tasks were driven test-first (RED confirmed by writing/inspecting the failing assertions before the
implementation existed, then GREEN); no `@Disabled`/skipped tests remain._

## Files Created/Modified

- `kettle-tasty-emitter/build.gradle.kts` - adds `implementation(libs.asm)` (catalog entry from 04-09)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - the erasure table
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - the sidecar model and text
  format
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` - `writeTo` now writes the sidecar for
  case-class/enum units, plus a KDoc paragraph explaining why
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` - `augment()`/
  `moduleClass()`, the sole ASM-importing file
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` - 15 tests (9 parameterized + 6
  direct), covering every `<behavior>` bullet
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - 13 tests: CASE/ENUM
  `of()`, null cases, exact rendered text for Point/Color, round-trip parse, malformed-header rejection, and `writeTo`
  sidecar behavior (present for case/enum, absent otherwise)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` - 5 tests: augment adds
  interfaces/methods and keeps originals, augment is idempotent, a module class's `MODULE$` is non-null, a branching
  `tableswitch` method verifies and executes (and rejects out-of-range input), and an augmented class still accepts
  `CompanionClassWriter.addTastyAttributes`

## Measured Facts (recorded per this plan's `<output>` directive)

### (a) Resolved ASM version

`org.ow2.asm:asm:9.10.1` — the exact version catalogued in `gradle/libs.versions.toml` by 04-09 Task 1; no change
needed, `implementation(libs.asm)` added to `kettle-tasty-emitter/build.gradle.kts` per this plan's own instruction (not
`compileOnly`, so the published POM's runtime scope carries it for
`KettleGradlePlugin`'s detached-configuration resolution).

### (b) COMPUTE_FRAMES accommodation beyond getCommonSuperClass

None needed beyond the mandatory `getCommonSuperClass` override. `augment()`'s two-pass design (a
`SKIP_CODE`/`SKIP_DEBUG`/`SKIP_FRAMES` pass to collect the existing name+descriptor set, then a full
`reader.accept(visitor, 0)` pass with no `SKIP_*` flags into the `COMPUTE_FRAMES` writer) was sufficient on the first
real-JVM run — the `tableswitch` test passed without any retry, including the out-of-range
`IndexOutOfBoundsException` path, on the first attempt.

### (c) Exact sidecar text produced for the Point and Color fixtures

Case class (`kettle.sample.Point`, `x: Int, y: Int`):

```
kettle-backing 1
kind case
root kettle/sample/Point
module kettle/sample/Point$
simple Point
accessor x I
accessor y I
```

Enum (`kettle.sample.Color`, entries `RED, GREEN, BLUE`):

```
kettle-backing 1
kind enum
root kettle/sample/Color
module kettle/sample/Color$
simple Color
entry RED
entry GREEN
entry BLUE
```

Both rendered by `RuntimeBackingSpecTest` directly from `RuntimeBackingSpec.render(RuntimeBackingSpec.of(unit))`
and separately confirmed byte-identical when written to disk by `Scala3TastyEmitter.writeTo`.

## Decisions Made

- `getCommonSuperClass` never calls `super` and instead always answers `java/lang/Object` for any non-identical type
  pair — documented in the file KDoc as mandatory, not merely conservative: the default implementation's `Class.forName`
  would throw `TypeNotPresentException` for any target-classpath type (e.g. `kettle/sample/Point`, `scala/Product`) that
  Kettle's own JVM cannot load.
- `augment()`'s idempotency is real (not just tolerant of duplicates): the pre-pass collects the input's own declared
  members before the build lambda runs, so `Emitter.method()`/`field()` see them as already present and skip re-emission
  entirely, verified by asserting the emitted-or-not boolean directly rather than only by the resulting member set.

## Deviations from Plan

None — plan executed exactly as written. All three tasks passed on the first real test run with no auto-fixes needed
(Rule 1/2/3 not triggered).

## Issues Encountered

None.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- 04-11 (case-class runtime backing) and 04-12 (enum runtime backing) now have `JvmDescriptors` to compute exact
  descriptors for accessor/entry types, `RuntimeBackingSpec`/the `.kettle-backing` sidecar to read case-class/enum
  semantics back at post-compile time, and `ClassFileEditor.augment()`/`moduleClass()` to write real, verifiable method
  bodies (including branching ones like `productElement`/`fromOrdinal`)
  into kotlinc's real class files.
- `DATA-01`/`DATA-02` remain `[ ]` Pending in `REQUIREMENTS.md`, exactly as this plan's own scope requires — only 04-13
  may close them.
- `TastyAttributionPass` (pre-existing from an earlier session, main source) is the natural home for the post-compile
  pass that reads `.kettle-backing`, calls `ClassFileEditor`, and deletes the sidecar; 04-11 should confirm its current
  `run()` shape (patch/create/already-attributed bookkeeping) composes cleanly with a new "apply runtime backing" step
  rather than assuming a rewrite.

---

*Phase: 04-data-classes-enums*
*Completed: 2026-08-20*

## Self-Check: PASSED

All 6 created source files plus this SUMMARY.md confirmed present on disk; all 3 task commit hashes (`a2dbcfd`,
`edebd39`, `cadfe06`) confirmed present in `git log`.
