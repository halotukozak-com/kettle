---
phase: 124-model-mapper-core-duplication-cleanup
plan: 02
subsystem: mapper+model
tags: [kotlin, kettle-mapper, kettle-model, dedup, refactor]

# Dependency graph
requires: ["124-01"]
provides:
  - "ModuleMapping.kt's 6 MEMBER_NAME_COLLISION subjects built from facade.fullName/originFacade.fullName"
  - "sealed interface Scala3JvmBackedMember { val jvmOwnerIsStatic: Boolean } implemented by Scala3DefDef and Scala3ValDef"
  - "5 new exact-name pin tests across CrossFileToplevelMergeTest.kt and CompanionFactoryRelocationTest.kt"
affects: [124-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sealed interface + KDoc-less override val in constructor, for a field repeated identically across two data classes"

key-files:
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt

key-decisions:
  - "DEDUP-07 rewrite is a verbatim subject substitution only; reason-string literals (which still say 'package $pkg') stay byte-identical, and the 3 out-of-scope $pkg-based expressions (no facade to call .fullName on) are untouched"
  - "DEDUP-03 mechanism: sealed interface Scala3JvmBackedMember with ONE abstract KDoc'd val, both classes override it KDoc-less in their constructors at the same parameter position, each keeping its own = true default (an interface property cannot supply a constructor default)"
  - "Premise correction recorded here for Plan 03: grep -c 'jvmOwnerIsStatic: Boolean' Scala3Tree.kt is 3 after this change (1 abstract + 2 overrides), not 1 -- Kotlin requires every data-class constructor property declared in that class's own constructor, so 'declared once' means the KDoc+contract living once, not the token appearing once"

requirements-completed: []  # DEDUP-03/DEDUP-07 intentionally left unchecked in REQUIREMENTS.md; Plan 03 closes them after the phase gate passes

# Metrics
duration: 35min
completed: 2026-11-05
---

# Phase 124 Plan 02: facade.fullName Reuse + Scala3JvmBackedMember Summary

**ModuleMapping.kt's 6 collision-diagnostic subjects now call facade.fullName/originFacade.fullName instead of re-deriving `"$pkg.${facade.simpleName}"`, pinned GREEN-first by 5 new exact-name tests; jvmOwnerIsStatic's contract and KDoc now live once on a new sealed interface Scala3JvmBackedMember that Scala3DefDef and Scala3ValDef both implement.**

## Performance

- **Duration:** 35 min
- **Completed:** 2026-11-05
- **Tasks:** 3
- **Files modified:** 4

## Task Commits

1. **Task 1: GREEN-first exact-name pins** - `4cadafe1` (test)
2. **Task 2: ModuleMapping.kt reuses facade.fullName** - `638ed96e` (refactor)
3. **Task 3: Scala3JvmBackedMember interface** - `9769bea9` (refactor)

## Site -> Pinning-Test Table (DEDUP-07, all 6 subjects)

| # | Site (branch) | Live line (pre-rewrite) | Pinning test | New/Existing |
|---|---|---|---|---|
| 1 | `refuseValueValueCollisions` ("property") | 105 | `two files declaring one top-level property name keep both properties and report the later file's copy` (CrossFileToplevelMergeTest.kt) | Existing — already asserted `assertEquals(NES("$PKG.Beta\$package.tag"), collision.declarationName)` |
| 2 | `filterErasureClashes` ("function") | 133 | `a skipped zero-argument function is reported under its facade's qualified name` (CrossFileToplevelMergeTest.kt) | New |
| 3 | `migrateMethods` ("function", same erased signature) | 187 | `a skipped same-signature cross-file copy is reported under its origin facade's qualified name` (CrossFileToplevelMergeTest.kt) | New |
| 4 | relocation refusal (extension receiver etc.) | 336 | `an extension factory that stays at package level is reported under its facade's qualified name` (CompanionFactoryRelocationTest.kt) | New |
| 5 | relocation refusal (occupied apply signature) | 359 | `a factory refused for an occupied apply signature is reported under its facade's qualified name` (CompanionFactoryRelocationTest.kt) | New |
| 6 | top-level property sharing companion's name ("property") | 383 | `a top-level property sharing a companion's name is reported under its facade's qualified name` (CompanionFactoryRelocationTest.kt) | New |

All 6 live lines matched the plan's research-time citations (105, 133, 187, 336, 359, 383) exactly — no foreign edit had shifted ModuleMapping.kt, which was clean (`git status --short`) at both Task 1 and Task 2 start.

## New Test Method Names (verbatim, for Plan 03's gate)

- `CrossFileToplevelMergeTest.kt`:
  - `a skipped zero-argument function is reported under its facade's qualified name`
  - `a skipped same-signature cross-file copy is reported under its origin facade's qualified name`
- `CompanionFactoryRelocationTest.kt`:
  - `an extension factory that stays at package level is reported under its facade's qualified name`
  - `a factory refused for an occupied apply signature is reported under its facade's qualified name`
  - `a top-level property sharing a companion's name is reported under its facade's qualified name`

## GREEN-Before / GREEN-After Evidence (both runs cited)

**Before the ModuleMapping.kt rewrite (unmodified mapper), fresh `--rerun` runs:**
- `CrossFileToplevelMergeTest`: `tests="18" skipped="0" failures="0" errors="0"` (16 -> 18, the 2 new tests)
- `CompanionFactoryRelocationTest`: `tests="13" skipped="0" failures="0" errors="0"` (10 -> 13, the 3 new tests)
- `git diff -U0 -- <both test files> | grep -c '^-[^-]'` = 0 (pure additions, no existing line touched)

**After the ModuleMapping.kt rewrite, fresh `--rerun` runs:**
- `CrossFileToplevelMergeTest`: `tests="18" skipped="0" failures="0" errors="0"`
- `CompanionFactoryRelocationTest`: `tests="13" skipped="0" failures="0" errors="0"`
- `git diff -U0 -- kettle-mapper/.../ModuleMapping.kt` shows exactly 6 added lines and 6 removed lines
- `rederive=0 fullName=6 outOfScope=3` (the 3 out-of-scope `$pkg`-only expressions — `companionIndex[NES("$pkg.${m.name}")]`, `NES("$pkg.$name") in companionIndex`, `KTypeAliasDecl.toScala3`'s `NES("$pkg.$name")` — unchanged, confirmed identical before and after the rewrite)

## Reachability Argument (re-verified live, per the plan's decision)

Re-ran all three checks the plan required before trusting `pkg` is never null at the 6 sites, on the live tree (not from memory):

1. `grep -rn "mergeCrossFileToplevelCollisions\|relocateCompanionNamedFactories" --include='*.kt' . | grep -v /build/` — hits only `ModuleMapping.kt` (the two function declarations plus `mapModule`'s own call). No other caller exists anywhere in the repo.
2. `grep -n "UNNAMED_PACKAGE" ModuleMapping.kt` — confirmed the `if (packageName == null) { mapper.refuseAndAbort(UnsupportedConstruct.UNNAMED_PACKAGE, ...) }` guard at the top of `KFileDecl.toScala3()` (line 411), which runs BEFORE any facade unit is built for that file.
3. Read live: sites 1-3's `pkg` is the `byPackage` group key = `FacadeRef.packageName`, itself set from `facade.packageName` in `facadeRefs` (line 66); `updateFacade` only `.copy`s `methods`/`values`, never `packageName`. Sites 4-6: `val pkg = facade.packageName` directly above (line 310), confirmed unchanged.

All three facts held exactly as the plan's decision stated; no STOP-and-report was needed.

## DEDUP-03 Mechanism (as implemented)

Added immediately above the `Scala3DefDef` KDoc:
```kotlin
/** A Scala 3 member whose runtime backing forwards to a member of a real Kotlin JVM class. */
sealed interface Scala3JvmBackedMember {
    /** True when the forwarded-to member is a JVM STATIC (a file facade) rather than an instance method on a
     *  Kotlin `object` singleton reached through its `INSTANCE` field. */
    val jvmOwnerIsStatic: Boolean
}
```
`Scala3DefDef`'s own `jvmOwnerIsStatic` field lost its 2-line KDoc and became `override val jvmOwnerIsStatic: Boolean = true,` at the same constructor position (between `jvmOwnerInternalName` and `synthesis`); its closing `) {` became `) : Scala3JvmBackedMember {`. `Scala3ValDef`'s field lost its 3-line KDoc (which had ended `[Scala3DefDef.jvmOwnerIsStatic]). */`) the same way, and its closing `)` became `) : Scala3JvmBackedMember`.

**Rejected alternatives** (per the plan's pre-made decision, re-confirmed still correct at execution time):
- A shared holder data class (`Scala3JvmOwner(internalName, isStatic)`) replacing both fields: would have rewritten ~50 named-argument construction sites plus the positional-destructure in `CompanionFactoryRelocationTest.kt` (`[_, _, _, _, _, _, _, jvmOwnerInternalName, jvmOwnerIsStatic, ...]`, confirmed still present and still correctly offset after this plan's edit — the field's constructor *position* did not move) plus 9 reads in `RuntimeBackingSpecBuilders.kt`, which sits inside the live foreign-dirty `emitter/classfile/` zone. Out of scope and unsafe; not attempted.
- KDoc-only dedup (no shared type): rejected, does not meet "declared once" intent.

**Premise correction (for Plan 03's ROADMAP.md criterion-1 record):** `grep -c 'jvmOwnerIsStatic: Boolean' Scala3Tree.kt` is now **3**, not 1 — Kotlin requires every data-class constructor property to be declared in that class's own primary constructor, so each implementer still carries its own (KDoc-less) `override val jvmOwnerIsStatic: Boolean = true`. "Declared exactly once" is satisfied as: the contract and its KDoc exist on exactly one abstract declaration (the interface), while the two overrides are plain constructor plumbing with no KDoc of their own. Measured on the committed file: `all=3 abstract=1 overrides=2 kdoc=1 mirrors=0 iface=1 impls=2` — all matching the plan's acceptance criterion exactly.

`FunctionMapping.kt`'s own use site (`if (receiverParam != null && !jvmOwnerIsStatic) return []`) reads a plain function parameter, not either class, and was not modified — confirmed via `git diff HEAD~3 HEAD --stat -- kettle-mapper/.../FunctionMapping.kt` returning empty across all 3 of this plan's commits.

## Compile/Test Gate Results

- `:kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun` — `BUILD SUCCESSFUL`
- `:kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` — `BUILD SUCCESSFUL`
- `:kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:compileTestKotlin --rerun` — `BUILD SUCCESSFUL`
- `:kettle-mapper:test --tests 'dev.kettle.mapper.CompanionFactoryRelocationTest' --tests 'dev.kettle.mapper.JvmStaticObjectMemberMappingTest' --rerun` — `BUILD SUCCESSFUL`; `CompanionFactoryRelocationTest`: `tests="13" failures="0" errors="0"`; `JvmStaticObjectMemberMappingTest`: `tests="4" failures="0" errors="0"`
- `git diff HEAD~3 HEAD --stat -- kettle-mapper/.../FunctionMapping.kt kettle-tasty-emitter/.../emitter/classfile` — empty on both files/directories (the non-empty result from a plain `git diff HEAD~3 --stat` without a HEAD endpoint was the pre-existing foreign working-tree dirt in `emitter/classfile/`, not anything from this plan's 3 commits — verified by pinning the comparison to `HEAD~3 HEAD`, i.e. commit-to-commit)

No detached-worktree rerun was needed: every gate above ran clean in the main tree on the first attempt.

## Foreign-Hunk Preservation Evidence (Scala3Tree.kt)

`Scala3Tree.kt` carried one foreign uncommitted hunk at the start of Task 3 (and still does after it): an 18-line import-block reorder/addition (`NonEmptyList`/`NonEmptyString` swapped, plus `import kotlin.contracts.ExperimentalContracts` / `import kotlin.contracts.contract` added), confined to lines 1-10 — nowhere near the 310-515 region this task edited.

Procedure used (own-hunks commit, per 124-01's established precedent):
1. Snapshotted `git diff -- Scala3Tree.kt` (the foreign hunk) and `git show :Scala3Tree.kt` (the clean index/HEAD copy) into the scratchpad before editing.
2. Made the identical 4 edits (interface insertion, 2x KDoc-removal-plus-override, 2x closing-brace supertype) to both the working tree and the scratchpad "own" copy.
3. Confirmed `diff <working-tree-file> <scratchpad-own-copy>` showed ONLY the foreign import-block lines as the difference — proof the two edit sets were applied identically elsewhere in the file.
4. Built an index blob from the scratchpad "own" copy (`git hash-object -w`), staged it with `git update-index --cacheinfo`, confirmed `git diff --cached -- Scala3Tree.kt` showed only this task's own hunks (no foreign import lines), then committed with NO pathspec.
5. Post-commit: `git status --short -- Scala3Tree.kt` still shows ` M` (still foreign-dirty); a fresh `git diff -- Scala3Tree.kt`'s `+`/`-` lines are byte-identical to the pre-task foreign-before snapshot (diffed line-for-line, zero difference).

The foreign hunk was never staged, touched, or disturbed.

## Foreign-Dirty Files Disclosed (not fixed)

Same broader foreign-dirty footprint as 124-01 disclosed, still present, none touched by this plan:
- `kettle-model/.../KotlinDecls.kt` (`facadeBaseName by lazy`)
- `kettle-model/.../Scala3Tree.kt` (handled above — import-block reorder)
- `kettle-util/.../NonEmptyString.kt`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/{AbstractMemberDefaultGroundTruthTest,EnumRuntimeBackingTest}.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/*.kt` (8 files)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/*.kt` (19 files)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt` (8 files) and `.../classfile/*.kt` (6 files)

None overlapped this plan's target files or lines; `:kettle-tasty-emitter:compileKotlin`/`:compileTestKotlin` still built `BUILD SUCCESSFUL` with all of this foreign work present.

## Deviations from Plan

None — plan executed exactly as written. Both pre-made reachability facts (DEDUP-07) and both rejected-alternative facts (DEDUP-03) were re-verified live and held exactly as stated; no STOP-and-report was triggered at any point.

## REQUIREMENTS.md Check

`grep -cE '^- \[ \] \*\*DEDUP-0(3|7)\*\*' .planning/REQUIREMENTS.md` = 2 — both still unchecked, per this plan's own instruction (Plan 03 closes them after the full phase gate passes).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `ModuleMapping.kt` and `Scala3Tree.kt` are both landed cleanly, unblocking Plan 124-03's closing gate.
- Both DEDUP-03 and DEDUP-07 remain `[ ]` in REQUIREMENTS.md, as instructed.
- The DEDUP-03 premise correction (`grep -c` is 3, not 1) is recorded above for Plan 03 to carry into ROADMAP.md's criterion-1 text.
- The Scala3Tree.kt foreign import-block hunk remains exactly as it was, still uncommitted, ready for its own session to commit independently.

## Self-Check: PASSED

All 4 modified files confirmed present on disk with the expected content; all 3 task commit SHAs (`4cadafe1`, `638ed96e`, `9769bea9`) confirmed present in `git log --oneline --all`; this SUMMARY.md confirmed written.

---
*Phase: 124-model-mapper-core-duplication-cleanup*
*Completed: 2026-11-05*
