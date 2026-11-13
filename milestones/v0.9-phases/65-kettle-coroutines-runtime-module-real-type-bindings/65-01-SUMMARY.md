---
phase: 65-kettle-coroutines-runtime-module-real-type-bindings
plan: 01
subsystem: mapper
tags: [kotlin, jvmstatic, object, runtime-backing, coroutines-prep]

# Dependency graph
requires:
  - phase: 64-coroutines-ground-truth-spike
    provides: "COROUTINES-01 GO verdict for the thin-facade-over-real-Job-tree architecture; this plan's own fix
      is a prerequisite for 65-03's real Dispatchers proof"
provides:
  - "KPropertyDecl.jvmGetterIsStatic: a front-end ABI fact distinguishing a plain object's @JvmStatic property
    (bare static getter, no instance twin) from an ordinary instance-dispatched one"
  - "Both front ends (IR plugin path, metadata/derived-jar path) populate the fact correctly, gated to
    non-companion objects"
  - "KotlinToScala3Mapper.mapObjectDef threads the fact into Scala3ValDef.jvmOwnerIsStatic, so
    ModuleFacadeRuntimeBacking's pre-existing INVOKESTATIC branch fires instead of skipping"
affects: [65-03-dispatchers-proof, coroutines-runtime-module]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Static-only getter detection via direct ASM read on the owner ClassNode (no-arg method matching the
      property's own jvmGetterName, static and no non-static twin) -- mirrors the existing
      hasRealDispatchableTwin precedent in the same file"
    - "IR-path static-only detection via kotlin.jvm.JvmStatic annotation presence on the property or its
      getter, gated to ClassKind.OBJECT && !isCompanion"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Object-member PROPERTIES only, per 65-CONTEXT.md's locked scope -- @JvmStatic fun on a plain object is a
    measured-out residual, not touched"
  - "Used the standard compiler constant org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME
    (the same one kotlinc's own JvmStaticAnnotationLowering reads) rather than a hand-rolled FqName literal"

patterns-established:
  - "A companion object's own class file always carries an instance getter (even under @JvmStatic, which only
    adds a static proxy elsewhere) -- so the metadata-path ASM check naturally returns false for a companion
    without a separate isCompanion branch; the IR path needs an explicit !irClass.isCompanion guard because
    the annotation itself is present on both companion and plain-object properties alike"

requirements-completed: [COROUTINES-02]

# Metrics
duration: 45min
completed: 2026-09-30
---

# Phase 65 Plan 01: Object @JvmStatic Val Forwarding Fix Summary

**A plain Kotlin object's `@JvmStatic val` (bare static getter, no instance twin) now forwards through both
front-ends via INVOKESTATIC instead of being silently skipped, closing the gap that broke
`kotlinx.coroutines.Dispatchers.Default`-shaped members.**

## Performance

- **Duration:** 45 min (estimated from git commit timestamps; RED commit 15:18 CEST, GREEN commit 15:41 CEST,
  plus prior research/authoring time)
- **Started:** ~2026-09-30T13:00:00Z (estimated)
- **Completed:** 2026-09-30T13:41:10Z (GREEN commit)
- **Tasks:** 2 (RED, GREEN)
- **Files modified:** 4 production + 2 test files created

## Accomplishments
- Added `KPropertyDecl.jvmGetterIsStatic` (default `false`, so every pre-existing construction site is
  byte-identical in behavior)
- Metadata front end (`MetadataClassExtractor.kt`): a new `KotlinClassFile.hasStaticOnlyGetter` ASM helper
  detects a real static, no-arg getter with no instance twin, gated to `KDeclKind.OBJECT`
- IR front end (`IrModuleExtractor.kt`): a new `IrProperty.isJvmStatic()` reads
  `kotlin.jvm.JvmStatic` off the property or its getter, gated to `ClassKind.OBJECT && !irClass.isCompanion`
- Mapper (`KotlinToScala3Mapper.kt`): `mapObjectDef`'s `values` mapping now passes
  `jvmOwnerIsStatic = it.jvmGetterIsStatic` instead of the unconditional `false`
- Proved both front-ends end-to-end against real `scalac -Werror` + real JVM execution, plus a direct
  bytecode assertion that the derived module class dispatches via `INVOKESTATIC ... getAnswer`, never
  `GETSTATIC ... INSTANCE`

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- mapper unit test and both-front-ends acceptance test** - `59d8daa2` (test)
2. **Task 2: GREEN -- KPropertyDecl.jvmGetterIsStatic on both front-ends, threaded through mapObjectDef** -
   `daa2ac80` (fix)

_No plan-metadata commit yet -- SUMMARY/STATE/ROADMAP bookkeeping commit follows this file's own creation._

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt` - mapper-level proof:
  static getter -> `jvmOwnerIsStatic = true`; non-static and companion controls stay `false`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt` -
  real-JVM proof across both front-ends plus a direct bytecode-instruction assertion
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - new
  `KPropertyDecl.jvmGetterIsStatic: Boolean = false`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - new
  `hasStaticOnlyGetter` ASM helper, wired into the `properties` pipeline for `KDeclKind.OBJECT`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - new
  `IrProperty.isJvmStatic()`, wired into the `properties` pipeline gated to a non-companion object
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapObjectDef`'s `values`
  mapping threads the real fact instead of a hardcoded `false`

## Decisions Made
- Used the compiler's own `org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME` constant
  (the same one `JvmStaticAnnotationLowering` reads internally) for the IR-path annotation check, rather than
  a hand-written `FqName("kotlin.jvm.JvmStatic")` literal -- per this plan's own instruction to prefer a
  standard constant when the pinned compiler exposes one.
- Kept the metadata-path detection purely ASM-based (never reads `@Metadata` for `@JvmStatic`, since that
  annotation is not present in Kotlin metadata) -- mirrors the existing `hasRealDispatchableTwin` precedent
  in the same file.

## Deviations from Plan

None - plan executed exactly as written. One real (expected, non-deviating) compile error was hit and fixed
inline during Task 2: a Kotlin smart-cast failure on `decl.jvmGetterName` in `MetadataClassExtractor.kt`
(the property is declared in a different module, so the compiler cannot smart-cast it after a null check
inside a lambda) -- fixed by binding it to a local `val getterName` first. This is normal Kotlin idiom, not
a Rule 1-4 deviation from the plan's own design.

## Issues Encountered

The local Gradle/Kotlin incremental-compilation cache was corrupted at the start of Task 2's GREEN run
(`org.jetbrains.kotlin.com.intellij.util.io.CorruptedException: Storage corrupted ... source-to-output.tab_i`),
a pre-existing environmental issue unrelated to this plan's changes. Resolved by stopping the Gradle daemons
(`./gradlew --stop`) and letting a subsequent run rebuild the cache cleanly; all builds after that point were
reliable UP-TO-DATE/executed as expected.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KPropertyDecl.jvmGetterIsStatic` and its full wiring are ready for 65-03's real `kotlinx.coroutines.Dispatchers`
  proof (`Dispatchers.Default`/`Dispatchers.IO`/`Dispatchers.Main` are exactly this shape: plain-object
  `@JvmStatic val` properties).
- Residual, disclosed but not fixed per 65-CONTEXT.md's locked scope: `@JvmStatic fun` on a plain
  (non-companion) object is untouched and unmeasured by this plan -- it ripples into `$default`/receiver/
  suspend forwarder shapes that were not part of this plan's `must_haves`.
- `.planning/REQUIREMENTS.md` intentionally NOT touched -- COROUTINES-02 is ticked only by the closing plan
  65-04, per this plan's own explicit `<success_criteria>` instruction.
- Frozen-boundary confirmed: `git diff --stat` against `kettle-tasty-emitter/src/main`,
  `kettle-consumer/src/main`, `kettle-runtime`, and every `*/src/test/resources` path is empty across both
  commits.
- Ready for the next wave-1/wave-2 plan (65-02, module standup, running in parallel; then 65-03, Dispatchers
  proof).

## Self-Check: PASSED

- `test -f kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt` -> FOUND
- `test -f kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt` -> FOUND
- `git log --oneline --all | grep -q 59d8daa2` -> FOUND
- `git log --oneline --all | grep -q daa2ac80` -> FOUND

---
*Phase: 65-kettle-coroutines-runtime-module-real-type-bindings*
*Completed: 2026-09-30*
