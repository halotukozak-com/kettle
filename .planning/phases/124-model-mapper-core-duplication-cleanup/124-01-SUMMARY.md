---
phase: 124-model-mapper-core-duplication-cleanup
plan: 01
subsystem: model
tags: [kotlin, kettle-util, kettle-model, kettle-tasty-emitter, dedup, refactor]

# Dependency graph
requires: []
provides:
  - "dev.kettle.util.qualifiedName(packageName, simpleName) — the single package/simple-name join helper"
  - "Scala3ClassDef.fullName, Scala3ObjectDef.fullName, Scala3SourceUnit.fullName routed through qualifiedName"
  - "KTypeRef.dottedName, KClassDecl.fullName routed through qualifiedName"
  - "MinimalClassDef.fullName routed through qualifiedName"
affects: [124-02, 124-03, 125-scala3typeref-remodel]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Single shared join helper (qualifiedName) in kettle-util replacing 6 independent inline copies"

key-files:
  created:
    - kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt

key-decisions:
  - "qualifiedName placed in a NEW file kettle-util/.../QualifiedName.kt (not NonEmptyString.kt, which carries a foreign uncommitted edit) to avoid ever touching that dirty file"
  - "Signature fun qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString — nullable package param so MinimalClassDef's non-nullable packageName passes straight in, zero behavior change at all 6 sites"
  - "Scala3TypeRef.dottedName and KettleClassFileWriter.kt's slash-path join left out of scope — different shapes (owner-qualified String-built, and a path not a dotted name)"

patterns-established:
  - "One join helper call site shape: qualifiedName(packageName, simpleName|rootName) replacing the if/else NES(...) inline expression"

requirements-completed: []  # DEDUP-08 intentionally left unchecked in REQUIREMENTS.md; Plan 03 closes it after the phase gate passes

# Metrics
duration: 8min
completed: 2026-11-05
---

# Phase 124 Plan 01: qualifiedName Helper Extraction Summary

**One shared `qualifiedName(packageName, simpleName)` helper in kettle-util now backs all 6 previously-independent package/simple-name join call sites across Scala3Tree.kt, KotlinDecls.kt, and MinimalClassDef.kt, with zero behavior change and both pre-existing foreign uncommitted edits left untouched.**

`PHASE_BASE: d2a0b546b4394f4caa87cac96c9d22c2f540cf37`

## Performance

- **Duration:** 8 min
- **Started:** 2026-11-05T18:23:05Z
- **Completed:** 2026-11-05T18:31:00Z
- **Tasks:** 2
- **Files modified:** 5 (2 new, 3 existing)

## Accomplishments
- Added `qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString` to kettle-util with a 4-case pin test (null package, present package, `$`-suffixed facade-object name, non-nullable package pass-through)
- Rewired all 6 previously-duplicated join sites (3 in Scala3Tree.kt, 2 in KotlinDecls.kt, 1 in MinimalClassDef.kt) to call the shared helper
- Preserved two live, unrelated foreign uncommitted edits in Scala3Tree.kt and KotlinDecls.kt byte-for-byte across all three of this plan's commits, using the hash-object/update-index "own-hunks" staging procedure

## Task Commits

Each task was committed atomically:

1. **Task 1 (RED): add failing test for qualifiedName** - `61507ead` (test)
2. **Task 1 (GREEN): add qualifiedName helper** - `bc012cbf` (feat)
3. **Task 2: route the 6 join sites through qualifiedName** - `99ae29b1` (refactor)

_No separate plan-metadata commit yet — SUMMARY.md/STATE.md/ROADMAP.md bookkeeping follows in this same execution pass._

## Files Created/Modified
- `kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt` - new; the single join helper
- `kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt` - new; 4-case behavior pin
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3ClassDef.fullName` (line 679 at edit time), `Scala3ObjectDef.fullName` (line 797), `Scala3SourceUnit.fullName` (line 844) now call `qualifiedName`; added `import dev.kettle.util.qualifiedName` after `import dev.kettle.util.asInstanceOf`
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - `KTypeRef.dottedName` (line 95), `KClassDecl.fullName` (line 550) now call `qualifiedName`; same import added
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt` - `MinimalClassDef.fullName` now calls `qualifiedName`; `import dev.kettle.util.NES` replaced by `import dev.kettle.util.qualifiedName` (file's only other `NES(` use was in the removed join expression)

## Before/After Site Table (live line numbers at edit time)

| File | Enclosing class/member | Line (pre-edit) | Old body | New body |
|---|---|---|---|---|
| Scala3Tree.kt | `Scala3ClassDef.fullName` | 679 | `if (packageName == null) simpleName else NES("$packageName.$simpleName")` | `qualifiedName(packageName, simpleName)` |
| Scala3Tree.kt | `Scala3ObjectDef.fullName` | 797 | same | `qualifiedName(packageName, simpleName)` |
| Scala3Tree.kt | `Scala3SourceUnit.fullName` | 844 | `if (packageName == null) rootName else NES("$packageName.$rootName")` | `qualifiedName(packageName, rootName)` |
| KotlinDecls.kt | `KTypeRef.dottedName` | 95 | `if (packageName == null) simpleName else NES("$packageName.$simpleName")` | `qualifiedName(packageName, simpleName)` |
| KotlinDecls.kt | `KClassDecl.fullName` | 550 | same | `qualifiedName(packageName, simpleName)` |
| MinimalClassDef.kt | `MinimalClassDef.fullName` | 17 | `NES("$packageName.$simpleName")` | `qualifiedName(packageName, simpleName)` |

These matched the research-time line numbers (679/797/844, 95/550) exactly — the foreign edits in these files did not shift anything.

## Foreign-Hunk Preservation Evidence

Two files carried another, actively-running Claude Code session's uncommitted edits at the start of this plan:

- **`Scala3Tree.kt`** — import-block reorder (`NonEmptyList`/`NonEmptyString` swapped) plus two added lines (`import kotlin.contracts.ExperimentalContracts`, `import kotlin.contracts.contract`).
- **`KotlinDecls.kt`** — `KFileDecl.facadeBaseName` converted from `get() = NES(...)` to `by lazy { NES(...) }`.

Procedure used (per the plan's `own_hunks_commit_procedure`): before editing, snapshotted `git diff` for each file plus the index (`git show :<file>`) version into the scratchpad; made identical edits to both the working tree and the scratchpad "own" copy; built an index blob from the "own" copy with `git hash-object -w` and staged it with `git update-index --cacheinfo`; verified `git diff --cached --name-only` listed exactly the 3 intended files with no foreign content; committed with no pathspec.

Post-commit verification:
- `git status --short` for both files still shows ` M` (still foreign-dirty, uncommitted)
- `diff` of the `+`/`-` lines between the pre-edit `git diff` snapshot and a fresh post-commit `git diff` is empty for both files — the foreign hunks are byte-identical to before this plan started
- `git show HEAD:Scala3Tree.kt | grep -c 'kotlin.contracts'` = 0 — the foreign `kotlin.contracts` import lines did not leak into the commit

## Decisions Made
- Helper lives in a brand-new `QualifiedName.kt` file in kettle-util (not `NonEmptyString.kt`, which is separately foreign-dirty) — per the plan's pre-made decision, to guarantee this plan never touches that file.
- `qualifiedName`'s package parameter is nullable (`NonEmptyString?`) even though `MinimalClassDef.packageName` is non-nullable, so all 6 call sites are a verbatim zero-behavior-change extraction (the `== null` branch is simply never taken for `MinimalClassDef`'s call).
- `Scala3TypeRef.dottedName` (a different, owner-qualified, String-built shape) and `KettleClassFileWriter.kt`'s slash-path join (a path, not a dotted name, and inside the live `emitter/classfile/` hazard zone) were deliberately left out of scope, per the plan's explicit decision table.

## Deviations from Plan

None — plan executed exactly as written. No foreign hunk overlapped any target getter line, so no STOP-and-report was needed; no architectural decision was required; no auth gate was hit.

## Issues Encountered

None.

## Foreign-Dirty Files Disclosed (not fixed, as required)

At execution time, `git status --short` showed considerably more foreign-dirty files than the plan's own research snapshot named (a separate session's in-progress ASM-wrapper/URLClassLoader migration had grown since the plan was written). None of these were touched, staged, or committed by this plan:

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (handled — see above)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (handled — see above)
- `kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/{AnnotationVisitor,AsmCode,ClassReader,ClassVisitor,ClassWriter,FieldVisitor,MethodVisitor,Type}.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/{AsmBytecodeHelpers,CaseClassRuntimeBacking,ClassFileEditor,ClassMemberTable,CompanionFieldRuntimeBacking,CtorDefaultForwarderRuntimeBacking,DefaultForwarderRuntimeBacking,DirectBoxBridgeRuntimeBacking,DummyValue,EnumRuntimeBacking,InlineBodyTransplantRuntimeBacking,ModuleFacadeRuntimeBacking,OperatorAliasRuntimeBacking,PlainAccessorRuntimeBacking,RuntimeBackingSpecBuilders,SuspendRuntimeBacking,ValueClassErasureBridgeRuntimeBacking,ValueClassMemberBridgeRuntimeBacking,ValueClassRuntimeBacking}.kt`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/{ClassFileEditorTest,CompanionFieldRuntimeBackingTest,CtorDefaultForwarderRuntimeBackingTest,DefaultForwarderRuntimeBackingTest,EnumRuntimeBackingTest,ModuleFacadeRuntimeBackingTest,RuntimeBackingPassTest,SuspendRuntimeBackingTest}.kt`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/{DirectBoxBridgeRuntimeBackingSpecTest,InlineBodyTransplantRuntimeBackingTest,OperatorAliasRuntimeBackingSpecTest,ValueClassErasureBridgeRuntimeBackingTest,ValueClassMemberBridgeRuntimeBackingTest,ValueClassRuntimeBackingSpecTest}.kt`

None of these overlapped this plan's target files or lines. `kettle-tasty-emitter:compileKotlin` still built `BUILD SUCCESSFUL` with all of this foreign work present, confirming it is self-consistent and not a blocker.

## Compile/Test Gate Results

- `:kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun` — `BUILD SUCCESSFUL`
- `:kettle-tasty-emitter:compileKotlin --rerun` — `BUILD SUCCESSFUL`
- `:kettle-model:test --rerun` — `BUILD SUCCESSFUL`; aggregate JUnit XML across all `kettle-model` test classes: `tests=138 skipped=0 failures=0 errors=0`
- `:kettle-util:test --tests 'dev.kettle.util.QualifiedNameTest' --rerun` — `BUILD SUCCESSFUL`; `tests="4" skipped="0" failures="0" errors="0"`

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `qualifiedName` is live and the Scala3Tree.kt side is landed cleanly, unblocking Plan 02 (which depends on this plan's Scala3Tree.kt changes, specifically `ModuleMapping.kt` reusing `facade.fullName`).
- REQUIREMENTS.md DEDUP-08 intentionally left `[ ]` unchecked — Plan 03 ticks it after the full phase gate passes.
- Both pre-existing foreign uncommitted edits (Scala3Tree.kt import block, KotlinDecls.kt `facadeBaseName by lazy`) remain exactly as they were, still uncommitted, ready for their own session to commit independently.

## Self-Check: PASSED

All 5 declared created/modified files plus this SUMMARY.md confirmed present on disk; all 3 task commit SHAs (`61507ead`, `bc012cbf`, `99ae29b1`) confirmed present in `git log --oneline --all`.

---
*Phase: 124-model-mapper-core-duplication-cleanup*
*Completed: 2026-11-05*
