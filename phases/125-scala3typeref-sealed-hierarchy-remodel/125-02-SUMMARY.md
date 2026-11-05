---
phase: 125-scala3typeref-sealed-hierarchy-remodel
plan: 02
subsystem: kettle-model, kettle-mapper, kettle-tasty-emitter
tags: [sealed-hierarchy, refactoring, kotlin, zero-behavior-change]
requires:
  - phase: 125-01
    provides: GREEN-first regression pins over Scala3TypeRef's R1-R4, every shape's accessors,
      JvmErasure's erasure per shape, and 9 byte-level pickler dispatch-path hashes -- all re-confirmed
      green here with zero edits
provides:
  - "Scala3TypeRef as a sealed class with 4 data-class variants (TopLevel, TypeParam, Nested, Alias),
     each storing only its own fields; no stored nullable field or init{} block on the base type"
  - "a companion operator fun invoke that re-validates the old flat 7-argument shape (R1-R4, verbatim
     wording and order) and dispatches to the matching variant -- the sole remaining place those checks
     run at runtime instead of being structurally precluded"
  - "JvmErasure.internalNameOf/descriptorOf migrated to exhaustive when (ref) dispatch over the 4
     variants"
  - "withTypeArguments(...) replacing all 7 real ref.copy(typeArguments = ...) call sites on
     Scala3TypeRef (the sealed base has no copy of its own)"
affects:
  - "plan 125-03 (Scala3TreePickler's 5 packageName!! sites) builds on this sealed type directly"
  - "plan 125-04 (closing gate) must tick INVARIANT-01 after re-confirming this plan's own evidence"
tech-stack:
  added: []
  patterns:
    - "sealed hierarchy + companion operator fun invoke compatibility factory: lets ~300+ existing flat
       construction call sites across 45+ files keep compiling unchanged while the type itself carries
       zero nullable stored fields and zero init{} requires"
    - "exhaustive when (ref) { is Variant -> ... } replacing nullable-field-driven when{} dispatch,
       required because Kotlin does not smart-cast an abstract/open val"
key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
key-decisions:
  - "Followed the plan's own pre-verified target shape exactly (get()-accessor overrides per variant,
     PackageRooted sealed interface, final override toString, checkNotNull-guarded factory) rather than
     125-RESEARCH.md's earlier draft (which used = defaults instead of get() and treated Alias's
     packageName override as a stored property) -- the plan's shape was independently compiled-probe
     verified by a plan-checker before this execution started."
  - "Scala3Tree.kt's previously-reported foreign import-block hunk (NonEmptyList/NonEmptyString reorder +
     kotlin.contracts imports) was NOT present at this plan's execution time -- git diff on the file was
     byte-empty immediately before editing. The own-hunks hash-object/update-index procedure was therefore
     not needed for this file; a plain `git add` was used, confirmed safe by re-checking git status
     immediately before and after the commit."
requirements-completed: []
duration: ~45min
completed: 2026-11-05
---

# Phase 125 Plan 02: Scala3TypeRef Sealed-Hierarchy Remodel Summary

**`Scala3TypeRef` is now a sealed class with 4 data-class variants (TopLevel/TypeParam/Nested/Alias),
zero stored nullable fields and zero `init{}` requires on the base type; the flat 7-argument construction
shape survives only as a validating companion `operator fun invoke`, and `JvmErasure` dispatches
exhaustively over the 4 variants -- one atomic 6-file commit, zero behavior change, every Plan 01 pin
green with no edits.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-11-05T22:34:00Z
- **Tasks:** 2 (Task 1: sealed type + JvmErasure, uncommitted gate; Task 2: compile-forced call sites +
  one atomic commit)
- **Files modified:** 6

## Accomplishments

- Replaced the flat `data class Scala3TypeRef` (7 fields, 4 `init{}` requires) with a `sealed class`
  carrying 4 nested `data class` variants: `TopLevel`, `TypeParam`, `Nested`, `Alias` (plus a
  `PackageRooted` sealed interface shared by `TopLevel`/`Alias`). Each variant's own constructor makes an
  R1-R4 violation structurally unrepresentable (`TypeParam` has no `owner` parameter at all; `Nested`'s
  `owner` is non-optional and non-nullable; `Alias`'s `aliasExpansion` is non-optional and non-nullable).
- The companion `operator fun invoke(packageName, simpleName, typeArguments, isTypeParamRef, owner,
  aliasExpansion, aliasModule)` reproduces the OLD flat call shape exactly, running the same 4 `require()`s
  (copied character-for-character, same order, same message text) before dispatching to the matching
  variant constructor. All 18 companion constants (`NOTHING`, `ANY`, ... `MIRROR_PRODUCT`, `MIRROR_SUM`,
  ...) and 5 helper functions (`continuation`, `array`, `repeated`, `typeParam`, `comparable`) were switched
  to construct the matching variant directly (`TopLevel(...)`, `Nested(...)`, `TypeParam(...)`), while
  keeping every declared type `Scala3TypeRef` unchanged.
- `toString()` is `final override` on the sealed base (confirmed necessary by the plan's own compiled
  probe, re-confirmed here by the new `every variant prints dottedName and its type arguments` test) so no
  data-class-generated per-variant `toString` changes any interpolated error message.
- `JvmErasure.internalNameOf` and `.descriptorOf` (both `DeepRecursiveFunction`s) migrated from
  nullable-field-driven `when{}` chains to exhaustive `when (ref) { is Scala3TypeRef.Alias -> ...; is
  Scala3TypeRef.Nested -> ...; is Scala3TypeRef.TypeParam -> ...; is Scala3TypeRef.TopLevel -> ... }`,
  required (not optional) because Kotlin does not smart-cast an abstract/open `val` -- confirmed by the
  plan's own prior compiled-probe verification. One dead code path was removed as a result: `descriptorOf`'s
  inner `if (ref.packageName == null) NES("L${ref.simpleName};") else ...` collapsed to its non-null arm
  only, because `ref.packageName` is non-null on a smart-cast `TopLevel` -- the null arm was unreachable
  under the sealed type (this is a genuine dead-code removal, not a behavior change: the old flat class
  could never reach that branch with `packageName == null` either, since the surrounding `when{}` arm was
  only entered after excluding alias/type-param/nested, all of which were the only null-packageName shapes).
- All 7 real `ref.copy(typeArguments = ...)` call sites on `Scala3TypeRef` replaced with the sealed type's
  own `withTypeArguments(...)` (which the base has no generic `copy` for, since each variant's `copy` has a
  different signature): `Scala3TypeMapping.kt` x2 (`nullableBox`, `builtin`), `Scala3TreePickler.kt` x3
  (`selfBoundType`, `appliedType`, `selfAwareApplied`), `Scala3TreePicklerTest.kt` x1. The 2
  `NestedClassRouting.kt` `.copy(typeArguments = ...)` hits are on `KTypeRef`, a structurally similar but
  entirely separate type -- confirmed untouched, exactly as the plan required.
- 6 new tests appended to `Scala3TreeTest.kt` (verbatim names, the Plan 04 allow-list):
  - `the flat factory returns TopLevel for a package-rooted ref`
  - `the flat factory returns TypeParam for a type-parameter ref`
  - `the flat factory returns Nested carrying the given owner`
  - `the flat factory returns Alias carrying expansion and module`
  - `withTypeArguments keeps the variant and replaces the arguments`
  - `every variant prints dottedName and its type arguments`

## Task Commits

Task 1 produced no commit by design (the plan's own instruction: downstream modules do not compile until
Task 2's call-site fixes land, so a mid-task commit would break every other module's build). Both tasks
landed in one atomic commit:

1. **Task 1 + Task 2 combined** - `e1d5b967` (refactor) - "remodel Scala3TypeRef as a sealed hierarchy" --
   exactly the 6 files in this plan's `files_modified`, staged by explicit pathspec (`git add <6 files>`,
   never `git add -A`), with `git diff --cached --name-only` confirmed to list exactly those 6 files before
   committing.

**Plan metadata:** (this commit, docs: complete plan) - pending, see Next Phase Readiness.

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3TypeRef` replaced with the
  sealed hierarchy (4 variants + `PackageRooted` + companion factory + `withTypeArguments`)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` - `internalNameOf`/`descriptorOf`
  migrated to exhaustive `when (ref)` dispatch; the dead `packageName == null` arm removed
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` - 6 new tests (listed above),
  `assertSame` import added
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - 2 `.copy(typeArguments = ...)`
  call sites + the KDoc sentence quoting one of them, switched to `.withTypeArguments(...)`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - 3
  `.copy(typeArguments = [])` call sites switched to `.withTypeArguments([])`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - 1
  `.copy(typeArguments = ...)` call site switched to `.withTypeArguments(...)`

## Decisions Made

- Built the exact target shape given in the plan's own `<decisions>` block (already independently
  compiled-probe-verified by a plan-checker before this execution), not 125-RESEARCH.md's earlier draft
  design. The two differ in a few details the plan's shape gets right: `get()` accessor overrides per
  variant (not `=` stored-field overrides, which would make every variant's `copy()` regenerate a field
  nothing else can set anyway); a `PackageRooted` sealed interface shared by `TopLevel`/`Alias`; `final
  override fun toString()`; and a `checkNotNull`-guarded factory `else` branch rather than two separate
  `packageName!!` sites.
- Did not add `@Deprecated` to the companion factory (matches the plan's own explicit decision, reversing
  125-RESEARCH.md's recommendation) -- it remains the correct entry point for every caller whose inputs are
  genuinely flat and nullable (every kettle-mapper site, `pkg: NonEmptyString?`).
- Left `kettle-mapper`'s ~35 other `Scala3TypeRef(...)` construction call sites (outside the 2
  compile-forced `.copy` sites) on the flat factory, per the plan's own explicit scope -- migrating them to
  direct variant constructors is not required by this plan and was not attempted.

## Deviations from Plan

None requiring the Rule 1-4 auto-fix process. One disclosure, not a deviation from any instruction:

### Disclosure: the previously-reported foreign import-block hunk on Scala3Tree.kt was already gone

125-01-SUMMARY.md and 125-RESEARCH.md both describe a live, uncommitted foreign hunk on
`Scala3Tree.kt` (an import-block reorder plus two unused `kotlin.contracts` imports) from a separate,
actively-running session. At this plan's own execution start, `git status --short` and `git diff` on that
exact file were confirmed byte-empty before any edit was made -- the foreign session had evidently
committed or reverted that hunk between 125-01's close and this plan's start. The `own_hunks_commit_procedure`
(hash-object/update-index blob staging) was therefore not needed; a plain `git add` was used for
`Scala3Tree.kt`, and `git status --short -- Scala3Tree.kt` was re-checked immediately before the commit
(clean) to confirm no foreign hunk reappeared mid-task. This is recorded here because the plan explicitly
asked for it to be checked and reported, not assumed.

### Disclosed, unrelated, still-live foreign-dirty footprint (none overlapping this plan's files)

`git status --short` throughout this plan's execution additionally showed, consistently, a DIFFERENT live
session's own in-progress work, never touched, staged, or read for content beyond confirming no overlap:
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/AsmBytecodeHelpers.kt` (M)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` (M)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` (M)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt` (M, appeared
  mid-session, confirmed via a second `git status` check -- the live-editing session is still writing)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt` (M)
- `.metals/`, `.openidea/` (untracked IDE directories)

None of these are in this plan's `files_modified` list, none overlap `kettle-model`, `kettle-mapper`'s
`Scala3TypeMapping.kt`, or `kettle-tasty-emitter`'s pickler/pickler-test files, and the criterion-5 grep
(`git diff HEAD~1 HEAD --name-only -- .../classfile .../asm`) over this plan's own commit range printed `0`
-- confirmed zero overlap, not just zero intent to touch.

## Issues Encountered

None. Every gate (compile, targeted test, acceptance-criteria grep) passed on its first run; no `e:`
compiler errors were ever attributed to this plan's own change, so the clean-detached-worktree fallback
procedure (Task 2, step 3) was never invoked.

## Clean-worktree compile check

Not needed: `:kettle-model:compileKotlin`/`:compileTestKotlin`, `:kettle-mapper:compileKotlin`/
`:compileTestKotlin`, and `:kettle-tasty-emitter:compileKotlin`/`:compileTestKotlin` all returned `BUILD
SUCCESSFUL` with zero `e: ` lines in the main tree on the first run, for every module this plan touches.
No `git worktree add` was created or removed during this plan's execution.

## Verification Evidence

- `:kettle-model:test --rerun`: `BUILD SUCCESSFUL`; `Scala3TreeTest` `tests="83" failures="0" errors="0"`
  (Plan 01's 77 + this plan's 6 new = 83, confirmed via JUnit XML); `JvmErasureTest`
  `tests="16" failures="0" errors="0"` (unchanged from Plan 01).
- `:kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun`: `BUILD SUCCESSFUL`.
- `:kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:compileTestKotlin --rerun`: `BUILD SUCCESSFUL`.
- `:kettle-mapper:test --tests 'dev.kettle.mapper.*TypeMapping*' --tests '*PlatformTypeAlias*' --rerun`:
  `BUILD SUCCESSFUL`.
- `:kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TreePicklerTest' --tests
  'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --tests '*JvmDescriptorsTest*' --tests
  '*RuntimeBackingSpecTest*' --rerun`: `BUILD SUCCESSFUL`. Per-suite JUnit XML, all `failures="0"
  errors="0"`: `Scala3TreePicklerTest` 67, `Scala3TypeRefPicklingPinTest` 9/9 (Plan 01's byte-level pickling
  pin hashes, confirmed unchanged), `JvmDescriptorsTest` 73, `RuntimeBackingSpecTest` 87,
  `OperatorAliasRuntimeBackingSpecTest` 5, `DirectBoxBridgeRuntimeBackingSpecTest` 17,
  `ValueClassRuntimeBackingSpecTest` 6 (the last three live under the off-limits `classfile/` directory as
  TEST files, not touched, and compiled/passed unchanged against the new sealed type).
- Acceptance-criteria greps (all matched exactly): zero `data class Scala3TypeRef(`; zero `init {` in the
  type region; exactly 4 `require(` inside `operator fun invoke`; each of the 4 R1-R4 message prefixes
  appears exactly once; zero flat `Scala3TypeRef(...)` constructor CALLS remain inside `Scala3Tree.kt`
  itself (only class-header/KDoc/supertype-call occurrences); `JvmErasure.kt` has exactly 8
  `is Scala3TypeRef.(Alias|Nested|TypeParam|TopLevel) ->` arms, zero `copy(`, zero
  `aliasExpansion != null|owner != null|packageName == null`; `grep -c "withTypeArguments("` = 3 in
  `Scala3TypeMapping.kt` (2 call sites + 1 KDoc mention), 3 in `Scala3TreePickler.kt`, 1 in
  `Scala3TreePicklerTest.kt`; `git diff -- .../intermediate/KotlinDecls.kt` empty (untouched, confirmed both
  before and after); `git diff HEAD~1 HEAD --name-only -- .../classfile .../asm` = `0`;
  `.planning/REQUIREMENTS.md`'s `INVARIANT-01` line unchanged (`- [ ] **INVARIANT-01**...`, still Pending).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `Scala3TypeRef` is sealed; `JvmErasure` is exhaustive; all 7 real `.copy(typeArguments)` sites use
  `withTypeArguments`; one atomic 6-file commit (`e1d5b967`) landed with zero behavior change, every Plan
  01 pin green with zero edits.
- Plan 125-03 (the pickler's 5 `packageName!!` sites, plus their dispatcher neighbors at
  `namesOwnerClass`/`requireSupportedReference`/etc.) can now build directly on the sealed variants
  (`is Scala3TypeRef.TopLevel`, `is Scala3TypeRef.Alias`, ...) instead of nullable-field checks. Re-grep
  `packageName!!` fresh before editing -- line numbers will have moved from both `.copy`-removal edits in
  this plan and any further foreign-session activity.
- `INVARIANT-01` deliberately stays `[ ]` Pending in `REQUIREMENTS.md`, confirmed unchanged after this
  plan's commit -- Plan 04 ticks it only after the full phase gate (125-03 landed, two-worktree before/after
  proof across all 6 named modules) passes.
- No blockers. The live-editing foreign session's footprint (disclosed above) continues to avoid every file
  this phase's remaining plans (125-03, 125-04) are expected to touch, but re-check `git status --short`
  fresh at the start of 125-03 regardless -- it is a live, moving target.

---
*Phase: 125-scala3typeref-sealed-hierarchy-remodel*
*Completed: 2026-11-05*
