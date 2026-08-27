---
phase: 08-arrow-real-world-validation
plan: 05
subsystem: tasty-emitter
tags: [module-facade, module-dollar, runtime-backing, extension-functions, top-level-functions, arrow-prerequisite]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-02's frozen JVM facade-naming ground truth (plain FooKt, @file:JvmName, @file:JvmMultifileClass part-class naming with trailing Kt, and the Solo$.class-already-exists-as-Kettle's-own-empty-stub finding) as the exact contract this plan's forwarding bytecode must match"
  - phase: 08-arrow-real-world-validation
    provides: "08-04's UnsupportedFeature registry — reused unchanged for any facade member this backing cannot safely forward"
provides:
  - "MODULE_FACADE: a third RuntimeBackingKind alongside CASE_CLASS/ENUM, wired through RuntimeBackingSpec.of()/RuntimeBackingPass — every Kotlin object and every $package facade now gets real runtime backing, not just Point$/Color$"
  - "ModuleFacadeRuntimeBacking: builds module classes via the already-proven ClassFileEditor.moduleClass() primitive, emitting a real public static final MODULE$ plus one thin INVOKESTATIC/GETSTATIC+INVOKEVIRTUAL forwarder per facade member, targeting the REAL kotlinc-emitted host class/descriptor (never a naive <FileBase>Kt guess)"
  - "jvmOwnerInternalName/jvmOwnerIsStatic threaded from real Kotlin IR (IrModuleExtractor) through KotlinDecls -> KotlinToScala3Mapper -> Scala3Tree, giving every facade method its real forwarding target"
  - "ExtensionRuntimeRoundTripTest: the first test in this repository to EXECUTE a Kettle-emitted top-level function, extension function, or object method (previously only typechecked, Phase 3-7)"
affects: [08-06, 08-07, 08-08, 08-09, 08-10, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ModuleFacadeRuntimeBacking skips (with a located reason) rather than forwards when the real host class or exact target descriptor can't be confirmed in kotlinc's own output — the same never-trust-computed-descriptors-over-the-real-artifact rule CaseClassRuntimeBacking.apply() already enforces"
    - "Kotlin's exhaustive `when` over RuntimeBackingKind forced ModuleFacadeRuntimeBacking's builder, RuntimeBackingSpec's MODULE_FACADE/Forwarder/render-parse, and RuntimeBackingPass's new branch into one compiling commit (Tasks 3+4 combined) rather than two separate ones — documented as a scale deviation, not a scope change"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt

key-decisions:
  - "The fix is GENERAL — every Kotlin object and every $package facade gets MODULE_FACADE backing, not a narrow Arrow-specific shim (08-RESEARCH.md Anti-Pattern 2)"
  - "No existing Point$/Color$ runtime backing behavior changed: DataClassRuntimeBackingTest, EnumRuntimeBackingTest, DataClassRuntimeRoundTripTest, EnumRuntimeRoundTripTest all pass unmodified on both matrix legs"
  - "ARROW-01/ARROW-03 deliberately remain [ ] Pending in REQUIREMENTS.md — this plan closes the prerequisite MODULE$ gap Phase 7 carried forward, but per this project's established multi-plan bookkeeping discipline only 08-11 may tick ARROW IDs"

requirements-completed: []  # ARROW-01/ARROW-03 deliberately left [ ] Pending -- only 08-11 may tick ARROW IDs

# Metrics
duration: task work in a prior session + this closing/verification session (multiple gate-verification retries due to environment issues, see Issues Encountered)
completed: 2026-08-27
---

# Phase 8 Plan 5: Module-Facade Runtime Backing (MODULE$ Fix) Summary

**Closed the `Ext$package$`/`MODULE$` runtime gap Phase 7 explicitly carried forward: every Kotlin `object` and `$package` facade class now gets a real `MODULE$` field and real thin-forwarder method bodies (via the already-proven `ClassFileEditor.moduleClass()` primitive), targeting the exact real kotlinc-emitted host class/descriptor 08-02 measured — and proved it with this repository's first test that actually EXECUTES a generated top-level function, extension function, or object method rather than only typechecking it.**

## Performance

- **Duration:** Tasks 1-6 (5 commits) landed in a prior session; this session verified Task 7 (the full downstream gate) and closed the plan
- **Completed:** 2026-08-27
- **Tasks:** 7 (6 landed as commits; Task 7 is this closing session's full-gate verification)

## Accomplishments

- `ModuleFacadeRuntimeBacking.kt`: builds module classes through `ClassFileEditor.moduleClass()` (the same
  from-scratch, `MODULE$`-backed primitive already proven for `Point$`/`Color$`), emitting one thin
  `INVOKESTATIC`/`GETSTATIC INSTANCE`+`INVOKEVIRTUAL` forwarder per facade member. Targets are resolved against
  the REAL kotlinc-emitted host class and descriptor threaded in from `IrModuleExtractor` — never a naive
  `<FileBase>Kt` guess — and any member whose real target can't be confirmed is SKIPPED with a located reason
  rather than emitting bytecode that lies (the same discipline `CaseClassRuntimeBacking.apply()` already
  enforces).
- `RuntimeBackingSpec` gained a third `MODULE_FACADE` kind (alongside `CASE_CLASS`/`ENUM`) with its own
  `Forwarder` shape and sidecar render/parse round trip; `RuntimeBackingPass` and `Scala3TastyEmitter` wired the
  new branch in, replacing `KettleClassFileWriter.emptyClass()`'s zero-member stub for every module/facade class,
  not only the shapes Arrow specifically needs.
- The real JVM host class name/staticness (`jvmOwnerInternalName`/`jvmOwnerIsStatic`) is now recorded on
  `KClassDecl`/`KFunctionDecl` from real Kotlin IR in `IrModuleExtractor`, threaded through
  `KotlinToScala3Mapper` onto every facade method, and carried on `Scala3ObjectDef`/`Scala3DefDef` in
  `Scala3Tree.kt`.
- `ModuleFacadeRuntimeBackingTest` (6 reflective-JVM-execution unit tests): proves `MODULE$`, static forwarding,
  instance forwarding, wide-slot parameter loading, and both skip paths, all passing.
- `ExtensionRuntimeRoundTripTest` (5 real-pipeline tests, both matrix legs): the FIRST test in this repository to
  EXECUTE a Kettle-emitted top-level function, extension function (dot-syntax), multi-parameter extension
  function, and object method — plus a negative control (wrong argument type must fail to compile). Class KDoc
  states plainly that `ExtensionAcceptanceTest`/`TopLevelAndObjectAcceptanceTest` only ever asserted scalac
  typecheck success, which is why this gap survived CI from Phase 3 to Phase 7.

## Task Commits

Each task was committed atomically (Tasks 1-6 landed in a prior, interrupted session):

1. **Task 1: Record the real Kotlin JVM host class in the intermediate/Scala 3 models** - `7c754f0` (feat)
2. **Task 2: Thread the JVM owner through the mapper onto every facade method** - `3a09050` (feat)
3. **Tasks 3+4: ModuleFacadeRuntimeBacking + MODULE_FACADE spec kind, sidecar round trip, pass wiring** - `bf7248b` (feat) — combined into one commit; Kotlin's exhaustive `when` over `RuntimeBackingKind` made the builder and its wiring mutually necessary to compile
4. **Task 5: ModuleFacadeRuntimeBackingTest** - `4f315a0` (test)
5. **Task 6: ExtensionRuntimeRoundTripTest** - `7909db9` (test)
6. **Task 7: Full downstream gate on both matrix legs** - this closing commit (docs)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` - the thin-forwarder module-class builder
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `MODULE_FACADE` kind, `Forwarder`, sidecar round trip, `of()` no longer returns null for facades
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - new `MODULE_FACADE` branch
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` - clarifying comment on the facade path
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - JVM owner fields on the Scala 3 tree model
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - JVM owner fields on the intermediate model
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - threads JVM owner onto every facade method
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - populates the real JVM host class from Kotlin IR
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` - 6-test reflective-execution proof
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt` - 5-test real-pipeline rung-3 proof

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: the fix stayed GENERAL (every object/facade, not an
Arrow-specific shim), matching 08-RESEARCH.md's explicit Anti-Pattern 2 warning against narrow one-off fixes.

## Deviations from Plan

- **Tasks 3 and 4 landed as one commit (`bf7248b`) instead of two.** Kotlin's exhaustive `when` over
  `RuntimeBackingKind` meant `ModuleFacadeRuntimeBacking`'s builder and `RuntimeBackingSpec`'s new
  `MODULE_FACADE` kind/wiring had to compile together — there was no intermediate state where one existed
  without the other. Scale/sequencing difference from the plan's task split, not a scope or approach deviation.

## Issues Encountered

**Gradle gate-verification environment issues during this closing session** (harness/environment flakes, not
real test failures — all resolved before closing):

1. A first closing attempt (a different agent instance) launched the 3.3.8 leg in the background but its own
   session ended before observing the real result — required a resume with explicit "wait for the real exit
   code" instructions.
2. The 3.8.4 leg genuinely OOM'd on its first attempt (`SIGKILL`/exit 137 on a test executor) under the
   machine's memory pressure at the time.
3. **Self-inflicted, since corrected:** while resuming/retrying, the coordinator briefly had TWO independent
   gradle invocations of the 3.8.4 leg running concurrently against the same project checkout (from two
   different agent handoffs racing each other). This caused two further failures: an accidental `SIGKILL` of a
   worker process while trying to disambiguate which build "owned" which PID, and a `NoSuchFileException` on
   `build/test-results/test/binary/in-progress-results-generic.bin` from the two concurrent builds writing to
   the same output directory. Resolved by stopping every other in-flight agent/process touching this plan,
   clearing `*/build/test-results` and `*/build/reports`, and re-running the 3.8.4 leg solo with
   `--no-build-cache`. This is a coordination lesson for this project going forward: never run more than one
   full downstream gate against the same checkout concurrently.

## User Setup Required

None - no external service configuration required.

## Full Downstream Gate Results

Both matrix legs run standalone (solo, no concurrent builds) after the issues above were resolved, with a real
blocking wait to capture the actual exit output:

- `-PscalaTestVersion=3.3.8`: `BUILD SUCCESSFUL in 3m 44s`, 46 actionable tasks, 0 `FAILED` occurrences.
- `-PscalaTestVersion=3.8.4`: `BUILD SUCCESSFUL in 4m 48s`, 46 actionable tasks, 0 `FAILED` occurrences.
- `DataClassRuntimeRoundTripTest`/`EnumRuntimeRoundTripTest`/`ModuleFacadeRuntimeBackingTest`/
  `ExtensionRuntimeRoundTripTest`: 17 combined test-line `PASSED` occurrences across both legs, confirming no
  regression to the existing Point$/Color$ runtime backing.
- `KettleGradlePluginFunctionalTest`/`KettleGradlePluginTest` (10 tests): all `PASSED`, including "no declaration
  in the sample is reported as unrepresentable" — the module-facade path did not introduce a new unsupported-skip
  on the existing sample project.

## Next Phase Readiness

- Every remaining Phase 8 plan that needs to EXECUTE (not just typecheck) a Kettle-emitted top-level function,
  extension function, or object method — most directly 08-08's Either/Option/Ior acceptance and 08-09's Arrow
  extension-function acceptance — can now rely on real `MODULE$`-backed forwarding rather than hitting
  `NoSuchFieldError`.
- **ARROW-01/ARROW-03 deliberately remain `[ ]` Pending in REQUIREMENTS.md** — this plan closes the prerequisite
  gap those requirements' runtime-execution evidence depends on, but per this project's established
  multi-plan-requirements bookkeeping discipline, only 08-11 may tick ARROW IDs.
- No blockers for 08-06 (applied generics + method type params), which does not depend on this plan's findings.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*
