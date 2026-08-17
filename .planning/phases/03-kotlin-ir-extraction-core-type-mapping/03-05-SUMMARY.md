---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 05
subsystem: emitter
tags: [tasty, scala3, kotlin-compiler-plugin, bytecode, pickler]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: "03-01 measured object/companion/$package TASTY shapes; 03-02 Scala3ObjectDef/Scala3SourceUnit model; 03-03 Scala3TreePickler class-half pickler and by-name address-back-reference substitution technique"
provides:
  - "Scala3TreePickler.pickleObject: standalone object, class+companion pair, and $package facade pickling"
  - "KettleClassFileWriter: production, JDK-compiler-free minimal class file authoring for Scala-only names"
  - "ObjectShapeAcceptanceTest: real-scalac evidence (both matrix legs) that objects/companions/$package round-trip"
affects: [03-07-in-compiler-plugin-wiring, 03-08-real-scalac-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "By-name substitution for dotc address back-references (TYPEREFsymbol/TERMREFsymbol/SHAREDtype/SHAREDterm) extended from the class half (03-03) to the object/module half"
    - "Hand-rolled minimal JVM class file writer (no ASM), mirroring CompanionClassWriter's own constant-pool conventions"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/KettleClassFileWriterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ObjectShapeAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt

key-decisions:
  - "Measured (not assumed): real scalac attributes TASTY/Scala onto ONLY the root class file for object, companion-pair and $package shapes — Solo$/Pair$/Tops$package$ carry neither attribute on either matrix leg. EmittedDependency mirrors this exactly: KettleClassFileWriter.emptyClass for module class files, CompanionClassWriter.addTastyAttributes only on the root."
  - "EmittedDependency now authors both class files with the production KettleClassFileWriter instead of the javac-based JavaClassStub, so acceptance tests exercise the same code path 03-07's in-compiler emitter will use. ClassShapeAcceptanceTest stayed green with no fallback needed — scalac does not require a real default constructor in the carrier class file."
  - "TYPE-04 and TYPE-05 deliberately left [ ] Pending in REQUIREMENTS.md — this plan proves the pickler over hand-built Scala3SourceUnit trees, not TASTY generated from real Kotlin IR; 03-08 closes them."

patterns-established:
  - "constructorApply(ctorRef, typeTree) is the shared low-level parent-constructor-call encoder; classParentApply(parent) is the class-half wrapper that preserves 03-03's exact intern order (ctor SIGNED name before the parent type tree). The object half calls constructorApply directly with a module-class ctor ref."

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-08-05
---

# Phase 3 Plan 05: Pickle objects, companions and the $package facade Summary

**`Scala3TreePickler.pickleObject` writes the measured VALDEF+OBJECTCLASS-TYPEDEF pair (with mandatory SELFDEF) for
standalone objects, class+companion pairs and the synthetic `$package` facade, backed by a new from-scratch
`KettleClassFileWriter` and proven against real scalac 3.3.8/3.8.4 on all three shapes.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 2 completed
- **Files modified:** 7 (2 created new, 1 new test file, 4 modified; a further 2 files created in Task 2)

## Accomplishments

- Removed the `require(unit.objectDef == null)` guard that made object/companion/$package emission categorically
  impossible — the single blocker `03-VERIFICATION.md` flagged for TYPE-04/TYPE-05.
- `pickleObject` encodes the module value (`VALDEF`) and module class (`TYPEDEF`) exactly as measured in 03-01 Shapes
  4/5/6, including the mandatory `SELFDEF` linking module class to module value, with zero address back-reference tags
  (`SHAREDtype`/`SHAREDterm`/`TYPEREFsymbol`/`TYPEREFdirect`) anywhere in the object shapes.
- Added `KettleClassFileWriter`, a production, JDK-compiler-free minimal-class-file author for the Scala-only names
  (module classes, `$package` facades) that no Kotlin compiler ever emits — load-bearing for 03-07, which runs inside
  kotlinc and cannot rely on `javax.tools.ToolProvider`.
- `ObjectShapeAcceptanceTest` proves, on both matrix legs: a standalone object's member is callable, a class+companion
  pair links in both directions (`new Pair` and `Pair.make()`), top-level defs resolve through a plain package import
  with no wrapper class ever named, and a member the TASTY never declared is rejected (the discriminator proving the
  `.tasty` is really read).
- 03-03's golden 86-byte `Box` ASTs and 19-entry name table are byte-for-byte unchanged; `ClassPickler.kt` has a
  zero-line diff.

## Task Commits

Each task was committed atomically:

1. **Task 1: Pickle objects, companions and the $package facade** - `2f73180` (feat)
2. **Task 2: Kettle-authored class files and real-scalac acceptance for objects and top-level defs** - swept into
   `1fb53e8` (see Deviations below)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `pickleObject`/`moduleValue`/
  `moduleClass` encoders; `constructorApply` generalized to accept a pre-interned ctor ref plus type tree; `defDef`/
  `valDef`/`primaryConstructor`'s owner made nullable
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - SOLO/PAIR/TOPS fixtures and
  structural assertions for every `<behavior>` bullet, replacing the now-obsolete "objectDef throws" test
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt` - new:
  `emptyClass(internalName)` + `internalName(pkg, simple)`, no JDK-compiler dependency
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/KettleClassFileWriterTest.kt` - new:
  magic/version/this_class/super_class assertions plus a `CompanionClassWriter.addTastyAttributes` compatibility check
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt` - appended one measurement
  test recording which class files real scalac itself attributes with `TASTY`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt` - now composes
  `KettleClassFileWriter` + `CompanionClassWriter` instead of `JavaClassStub`; writes the module class file when
  `unit.objectDef != null`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ObjectShapeAcceptanceTest.kt` - new: real-scalac round trip
  for object/companion/`$package` shapes on both matrix legs

## Decisions Made

- Measured (via the new `Scala3ShapeGroundTruthTest` test) rather than assumed: real scalac's `TASTY`/`Scala` attributes
  land ONLY on the root class file (`Solo.class`, `Pair.class`, `Tops$package.class`); module class files
  (`Solo$.class`, `Pair$.class`, `Tops$package$.class`) carry neither attribute, confirmed identical on both matrix legs
  (3.3.8 and 3.8.4). `EmittedDependency` mirrors this placement exactly.
- `EmittedDependency`'s fallback path (reverting the root class to `JavaClassStub`) was NOT needed —
  `ClassShapeAcceptanceTest` stayed green switching straight to `KettleClassFileWriter` for the root class file, so
  scalac does not require a real default constructor body in the carrier class.
- TYPE-04 and TYPE-05 deliberately left `[ ]` Pending in REQUIREMENTS.md, per the plan's own objective —
  real-Kotlin-IR-driven evidence is 03-08's job.

## Deviations from Plan

### Auto-fixed Issues

None - both tasks' implementation followed the plan's `<action>` sections almost verbatim (encoders, writer, tests).

---

**Concurrency note (not a plan deviation, but load-bearing for commit history):** Plan 03-06 (kettle-mapper) executed
concurrently in a sibling agent in the same working tree, per this plan's own instructions (no file overlap expected).
Task 1's commit (`2f73180`) landed cleanly. Between staging Task 2's files and running `git commit`, the sibling agent's
own plan-completion commit (`1fb53e8`, `docs(03-06): complete kettle-mapper...`) ran and — because git commits by
default include everything currently staged in the shared index, not just the files passed to `--files`/`git add` in
that other process — it swept in Task 2's already-`git add`-staged files (`KettleClassFileWriter.kt`,
`KettleClassFileWriterTest.kt`, `ObjectShapeAcceptanceTest.kt`, and the modifications to
`Scala3ShapeGroundTruthTest.kt`/`EmittedDependency.kt`). All content is verified present and correct (`git status`/
`git diff` confirm no working-tree drift); only the commit *attribution* is off — Task 2's code is real and correct,
just recorded under the sibling's commit message rather than its own. No content was lost or altered.

**Total deviations:** 0 auto-fixed. 1 commit-attribution artifact from genuine two-agent concurrency, with all code
verified intact. **Impact on plan:** None on functionality or test coverage. Future concurrent executions should
consider a lock/serialization step around `git commit` when two agents share a working tree.

## Issues Encountered

None beyond the commit-attribution race described above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `Scala3TreePickler` now handles every Scala3SourceUnit shape (class-only, object-only, companion pair, `$package`
  facade); 03-06's `KotlinToScala3Mapper` output is now, in principle, fully picklable.
- `KettleClassFileWriter` is production code ready for 03-07's in-compiler-plugin emitter to call directly (no
  JDK-compiler dependency, satisfying the kotlinc-hosted constraint).
- TYPE-04/TYPE-05 remain Pending — 03-08's real-Kotlin-IR acceptance test is the next thing that closes them, once 03-07
  wires this pickler into the actual compiler plugin pipeline.
- Blocker/concern carried forward: verify `.planning/STATE.md` and `.planning/ROADMAP.md` reflect BOTH 03-05 and 03-06
  correctly after this session, since both were updated by concurrent agents.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-05*

## Self-Check: PASSED

All 8 created/modified files confirmed present on disk; both commits (`2f73180`, `1fb53e8`) confirmed in `git log`.
