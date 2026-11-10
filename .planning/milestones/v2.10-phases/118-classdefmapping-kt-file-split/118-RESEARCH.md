# Phase 118: ClassDefMapping.kt File Split - Research

**Researched:** 2026-11-05
**Domain:** Kotlin source-file reorganization (pure relocation, zero behavior change) in `kettle-mapper`
**Confidence:** HIGH (every claim below is a direct read of the live file plus full-repo grep, not training-data recall)

## Summary

The ROADMAP's own "1027-line" figure for `ClassDefMapping.kt` is stale: Phase 116 (REFACTOR-02/03,
DEDUP-03/04) grew the file to **1126 lines** while adding 11 named top-level helpers. This research re-read
the live file in full (all 1126 lines), enumerated its 29 top-level declarations with exact line ranges,
traced every call site of every `private` declaration, and cross-checked usage against the rest of the repo
with grep. The file has **no wrapping facade object** — every declaration (functions, `internal val`,
`private data class`es) sits directly at package scope in `dev.kettle.mapper`, exactly like the
already-split `FunctionMapping.kt` (Phase 115) and `ModuleMapping.kt` (Phase 117). This means the split is a
literal cut-and-paste of top-level declarations into three new files in the same package, not an
object-unwrapping exercise.

**Critical arithmetic finding:** the file's 1126 lines include ~44 header lines (file annotation + package +
38 imports) and ~28 blank separator lines, leaving **1053 lines of actual declarations**. Divided three ways
even under perfect cohesion-preserving partitioning, plus each new file's own import block (~19-29 lines
each, see Code Examples), every one of the three target files lands in the **~355-390 line range** — all
measurably over the ROADMAP's "~350" figure, by roughly 10-40 lines. This is not an avoidable scoping error:
it falls out of the real content size, and the planner needs to decide, with the user if necessary, whether
"~350" is a soft target (accept 355-390) or whether one file should be trimmed by moving its single largest
atomic block into the already-largest file to free room elsewhere. Below is the most balanced partition
found (max file size 357 code lines / ~386 with imports); no partition that respects Phase 116's existing
helper-call cohesion gets all three files under 350 code lines, let alone under 350 with imports.

**Primary recommendation:** Use the partition in "Architecture Patterns" below. It requires **zero `private`
→ `internal` visibility widening** (every `private` declaration's only caller lands in the same target
file as the declaration itself, verified call-site by call-site) and needs no new helper extraction — a true
pure relocation. Flag the arithmetic finding above explicitly in the plan rather than silently rounding
"~350" down.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| REFACTOR-08 | Split `ClassDefMapping.kt` into `ClassDefMapping.kt` (plain/data/value class mapping), `CompanionSynthesis.kt` (companion/Mirror synthesis), `NestedClassRouting.kt` (nested-class routing), each under ~350 lines, zero behavior change | Full declaration-by-declaration inventory (Architecture Patterns), call-graph verification that no `private` declaration crosses a file boundary (Common Pitfalls), exact line/size arithmetic per target file (Summary, Architecture Patterns), verbatim-move verification tooling already in the repo (Code Examples) |

## Live File Inventory (ground truth, 2026-11-05)

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` is **1126 lines** (`wc -l`), not 1027.
Header: `@file:OptIn(ExperimentalStdlibApi::class)` (line 1, needed because the file uses `[...]` collection-
literal syntax throughout — e.g. lines 274, 584, 603, 665, 916, 925), `package dev.kettle.mapper` (line 3),
and 38 `import` lines (lines 5-44). No wrapping object — all 29 declarations below are top-level in the
package.

| # | Declaration | Visibility | Lines | Size | Context receivers |
|---|---|---|---|---|---|
| 1 | `innerRefusalReason(owner, inner)` | internal fun | 46-78 | 33 | none |
| 2 | `promoteOuterTypeParams(owner, inner)` | internal fun | 80-132 | 53 | none |
| 3 | `Scala3ObjectDef.withCompanionHandle(...)` | internal fun | 134-174 | 41 | none |
| 4 | `KClassDecl.isJvmPubliclyVisible()` | **private** fun | 176-181 | 6 | none |
| 5 | `KClassDecl.mapTopLevelClass(pkg)` | internal fun | 183-218 | 36 | `KotlinToScala3Mapper` |
| 6 | `KClassDecl.emittableNestedDecls()` | **private** fun | 220-257 | 38 | `KotlinToScala3Mapper` |
| 7 | `KClassDecl.sealedChildObjects(...)` | **private** fun | 259-303 | 45 | `KotlinToScala3Mapper` |
| 8 | `ClassWithCompanion` (data class) | **private** | 305 | 1 | — |
| 9 | `KClassDecl.buildCompanionObjectDef(...)` | **private** fun | 307-380 | 74 | `KotlinToScala3Mapper`, `BreakContext` |
| 10 | `KClassDecl.mapEnumClass(pkg)` | internal fun | 382-486 | 105 | `KotlinToScala3Mapper` |
| 11 | `mapDataClassCompanion(...)` | internal fun | 488-546 | 59 | `KotlinToScala3Mapper` |
| 12 | `mapValueClassCompanion(...)` | internal fun | 548-615 | 68 | `KotlinToScala3Mapper` |
| 13 | `Scala3ClassDef.nestedCaseCompanion(pkg)` | internal fun | 617-645 | 29 | none |
| 14 | `CaseClassCompanionSurface` (data class) | **private** | 647-651 | 5 | — |
| 15 | `caseClassCompanionSurface(...)` | **private** fun | 653-671 | 19 | none |
| 16 | `mergeSynthesizedIntoCompanion(...)` | **private** fun | 673-703 | 31 | `KotlinToScala3Mapper`, `KSourceLocation` |
| 17 | `KClassDecl.mapClassDef(pkg, ...)` | internal fun | 705-817 | 113 | `KotlinToScala3Mapper` |
| 18 | `KClassDecl.validateValueClassShape()` | **private** fun | 819-838 | 20 | `KotlinToScala3Mapper`, `BreakContext`, `KSourceLocation` |
| 19 | `ClassParents` (data class) | **private** | 840 | 1 | — |
| 20 | `KClassDecl.mapParentsAndInterfaces(isTrait)` | **private** fun | 842-870 | 29 | `KotlinToScala3Mapper`, `BreakContext`, `KSourceLocation` |
| 21 | `CtorParams` (data class) | **private** | 872 | 1 | — |
| 22 | `KClassDecl.mapCtorParams()` | **private** fun | 874-886 | 13 | `KotlinToScala3Mapper`, `BreakContext`, `KSourceLocation` |
| 23 | `KClassDecl.synthesizeCtorDefaultOverloads(...)` | **private** fun | 888-949 | 62 | `KotlinToScala3Mapper`, `KSourceLocation` |
| 24 | `KClassDecl.diagnoseSecondaryConstructors()` | **private** fun | 951-974 | 24 | `KotlinToScala3Mapper` |
| 25 | `SealedAnnotations` (data class) | **private** | 976 | 1 | — |
| 26 | `KClassDecl.computeSealedAnnotations(...)` | **private** fun | 978-1006 | 29 | `KotlinToScala3Mapper`, `KSourceLocation` |
| 27 | `sealedChildMappingFailureReason(sub)` | internal fun | 1008-1043 | 36 | `KotlinToScala3Mapper` |
| 28 | `KTypeParam.isMappable` | internal val | 1045-1054 | 10 | none |
| 29 | `mapObjectDef(pkg, simpleName, decl, isSynthetic)` | internal fun | 1056-1126 | 71 | `KotlinToScala3Mapper` |

Total declaration content: **1053 lines** (sum of the Size column above; matches `1126 - 44 header - ~29
blank separators`).

### Call-graph verification (every `private` declaration's only caller)

| Private declaration | Only caller(s) | Both in same proposed file? |
|---|---|---|
| `isJvmPubliclyVisible` | `emittableNestedDecls` (line 226) | Yes — both NestedClassRouting.kt |
| `emittableNestedDecls` | `mapTopLevelClass` (line 199) | Yes — both NestedClassRouting.kt |
| `sealedChildObjects` | `mapTopLevelClass` (line 200) | Yes — both NestedClassRouting.kt |
| `ClassWithCompanion` | `buildCompanionObjectDef` (return type) | Yes — both NestedClassRouting.kt |
| `buildCompanionObjectDef` | `mapTopLevelClass` (line 201) | Yes — both NestedClassRouting.kt |
| `caseClassCompanionSurface` | `mapDataClassCompanion` (526), `nestedCaseCompanion` (637) | Yes — both CompanionSynthesis.kt |
| `CaseClassCompanionSurface` | `caseClassCompanionSurface` (return type) | Yes — same file |
| `mergeSynthesizedIntoCompanion` | `mapDataClassCompanion` (537), `mapValueClassCompanion` (611) | Yes — both CompanionSynthesis.kt |
| `validateValueClassShape` | `mapClassDef` (712) | Yes — both ClassDefMapping.kt |
| `ClassParents` | `mapParentsAndInterfaces` (return type) | Yes — same file |
| `mapParentsAndInterfaces` | `mapClassDef` (718) | Yes — both ClassDefMapping.kt |
| `CtorParams` | `mapCtorParams` (return type) | Yes — same file |
| `mapCtorParams` | `mapClassDef` (720) | Yes — both ClassDefMapping.kt |
| `synthesizeCtorDefaultOverloads` | `mapClassDef` (757) | Yes — both ClassDefMapping.kt |
| `diagnoseSecondaryConstructors` | `mapClassDef` (759) | Yes — both ClassDefMapping.kt |
| `SealedAnnotations` | `computeSealedAnnotations` (return type) | Yes — same file |
| `computeSealedAnnotations` | `mapClassDef` (780) | Yes — both ClassDefMapping.kt |

**Result: with the partition below, zero `private` declarations need widening to `internal`.** This was
verified by grepping every `private`-declared name across the *whole file* (not just its own section) to
confirm single-call-site assumptions, and cross-checked against the whole repo (`grep -rn` across
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`) to confirm no
`private` declaration is referenced from outside the file at all (impossible by Kotlin's own file-scoped
`private` semantics, but worth confirming nothing currently relies on an accidental same-name shadow).

The `internal`-visibility declarations (`mapClassDef`, `mapObjectDef`, `mapDataClassCompanion`,
`mapValueClassCompanion`, `mapEnumClass`, `nestedCaseCompanion`, `withCompanionHandle`,
`promoteOuterTypeParams`, `innerRefusalReason`, `sealedChildMappingFailureReason`, `mapTopLevelClass`,
`isMappable`) are called across file boundaries freely in every partition, because `internal` in Kotlin is
module-scoped, not file- or package-scoped — moving them to a sibling file in the same package needs no
import statement (same-package references never need an import in Kotlin, regardless of visibility) and no
visibility change. Confirmed with a full-repo grep: `mapTopLevelClass` is called from
`ModuleMapping.kt:429` (different file, same package, no import there today, none needed after the split
either); `sealedChildMappingFailureReason` is referenced only inside a KDoc `[sealedChildMappingFailureReason]`
link in `KotlinToScala3Mapper.kt:122`, which resolves by simple name across the package regardless of which
file declares it. No external module references any of this file's declarations directly by name — only
through the `KotlinToScala3Mapper`/`KClassDecl` entry points, so no downstream module needs any edit at all.

## User Constraints

No `118-CONTEXT.md` exists for this phase (directory was empty before this research ran) — this phase has no
user-discussed scope decisions to carry forward. All scope comes from `REQUIREMENTS.md`'s REFACTOR-08 and
`ROADMAP.md`'s Phase 118 section, both already fully prescriptive (3 named files, their categories, and
pure-relocation discipline), so no `Claude's Discretion` or `Deferred Ideas` sections apply either.

## Architecture Patterns

### Recommended three-file partition

This is the most balanced partition found that (a) respects every Phase-116 helper-call cohesion group
intact, (b) needs zero private→internal widening, and (c) matches the ROADMAP's own semantic category names
as closely as possible, including a reasoned (non-obvious) placement for the two declarations that don't
literally say "plain/data/value", "companion/Mirror", or "nested class" in their own doc comments:
`mapEnumClass` and `mapObjectDef`.

**`ClassDefMapping.kt`** — plain/data/value class mapping (Phase 116's own "6 named helpers" group, SC1,
plus the sealed-child representability check that group alone calls):
- `mapClassDef`, `validateValueClassShape`, `ClassParents`, `mapParentsAndInterfaces`, `CtorParams`,
  `mapCtorParams`, `synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, `SealedAnnotations`,
  `computeSealedAnnotations`, `sealedChildMappingFailureReason`, `KTypeParam.isMappable`
- **339 code lines + ~29 imports ≈ 368-374 total** (closest of the three to the 350 target)

**`CompanionSynthesis.kt`** — companion/Mirror synthesis:
- `withCompanionHandle`, `mapDataClassCompanion`, `mapValueClassCompanion`, `nestedCaseCompanion`,
  `CaseClassCompanionSurface`, `caseClassCompanionSurface`, `mergeSynthesizedIntoCompanion`, **`mapEnumClass`**
- Rationale for including `mapEnumClass` here even though its own KDoc never says "companion": its body
  builds the enum's companion `Scala3ObjectDef` with `traitParents = [Scala3TypeRef.MIRROR_SUM]`,
  `EnumSynthesis.enumCases(...)`, and a `MirroredMonoType` type alias — Mirror.Sum synthesis, the enum
  sibling of `mapDataClassCompanion`'s/`nestedCaseCompanion`'s Mirror.Product synthesis via
  `CaseClassSynthesis`. It is the cleanest fit of the three named buckets, and self-contained (calls no
  `private` declaration from any other file).
- **357 code lines + ~23 imports ≈ 380-386 total**

**`NestedClassRouting.kt`** — nested-class routing (Phase 116's own "3 named helpers" group, SC2, plus the
inner-class refusal/promotion helpers `emittableNestedDecls` itself calls, the dispatcher that calls all
three, and the generic object-mapper primitive):
- `innerRefusalReason`, `promoteOuterTypeParams`, `KClassDecl.isJvmPubliclyVisible`, `mapTopLevelClass`,
  `emittableNestedDecls`, `sealedChildObjects`, `ClassWithCompanion`, `buildCompanionObjectDef`,
  **`mapObjectDef`**
- Rationale for including `mapObjectDef` here: 3 of its 4 call sites already live in this group
  (`mapTopLevelClass`'s `OBJECT` branch, `buildCompanionObjectDef`'s nested-sealed-child-object mapping);
  it is the generic "map any `KClassDecl` to a `Scala3ObjectDef`" routing primitive this file's own
  dispatcher and nested-object assembler both need. (Its 4th caller, `mapEnumClass`, and its 5th/6th callers,
  `mapDataClassCompanion`/`mapValueClassCompanion`, stay fine calling it across the file boundary — it is
  `internal`, same package, no import needed.)
- **357 code lines + ~19 imports ≈ 376-382 total**

All three files need `@file:OptIn(ExperimentalStdlibApi::class)` at the top (each uses `[...]` collection-
literal syntax internally — confirmed by grep within each group's line ranges).

### Why not a different split

- Keeping `mapEnumClass` out of `CompanionSynthesis.kt` and instead folding it into `ClassDefMapping.kt`
  (its sibling class-kind mappers `mapClassDef` for CLASS/INTERFACE) was considered: it makes
  `ClassDefMapping.kt` 339+105=444 code lines (~470+ with imports), far worse than any other option, with no
  compensating reduction elsewhere (nothing else can leave `ClassDefMapping.kt`'s 6-helper group without
  breaking Phase 116's own established cohesion). Rejected on arithmetic grounds alone.
- Keeping `mapObjectDef` with `CompanionSynthesis.kt` instead of `NestedClassRouting.kt` (it does get called
  by `mapDataClassCompanion`/`mapValueClassCompanion` there too) was considered: it makes
  `CompanionSynthesis.kt` 252+71+105=428 code lines (~455 with imports) if `mapEnumClass` also stays there,
  which is the worst imbalance found. Moving `mapObjectDef` to `NestedClassRouting.kt` instead (this
  research's recommendation) balances all three files within a 357-339=18-line code-line spread, the
  tightest balance found among every partition tried that preserves Phase 116's cohesion groups intact.
- A fourth file (e.g. `EnumClassMapping.kt`) was considered to resolve the arithmetic tension directly, but
  REFACTOR-08's own wording and ROADMAP Phase 118 Success Criterion 1 name exactly three files by name.
  Introducing a fourth is a scope change the planner should raise explicitly (with the user, if the "~350"
  target is treated as a hard requirement) rather than something this research silently assumes.

### No wrapping facade to unwrap

Unlike some Kotlin codebases that nest helpers inside a `private object` or `internal object` facade,
`ClassDefMapping.kt` (like the already-split `FunctionMapping.kt` and `ModuleMapping.kt`) declares every
function, `internal val`, and `private data class` directly at package scope. The split is therefore a
literal "cut this line range, paste into the new file" operation per declaration — no object-unwrapping,
no re-threading of `this@ClassDefMapping`-style qualified receivers, nothing beyond moving text and adding
each new file's own `@file:OptIn` + `package` + import block.

### No shared file-level constant

There is no file-scoped `private val` constant shared across the three target groups (e.g. no module-wide
magic string or threshold) — confirmed by reading the full file. Sub-question (e) in the phase brief
("whether any file-level declarations... need to go in a shared location") does not apply here: every
`private` declaration is either a function with a single same-group caller, or a tiny single-purpose data
class returned by exactly one function in the same group (see the Call-graph table above).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Proving a moved block is byte-identical (only re-indentation allowed) | A manual diff review of the 3 new files against the old one | `kotlin-extract-helper-zero-behavior-change`'s `scripts/verify_verbatim_move.py <pre-phase-ref> <new-file-path> <start-marker> <end-marker>` (already in the repo at `.claude/skills/kotlin-extract-helper-zero-behavior-change/scripts/verify_verbatim_move.py`) | It diffs the stripped (whitespace-insensitive) block read from the git ref's OLD file location against the NEW file's current content, catching accidental edits or mis-sliced boundaries that a visual diff review can miss, especially for KDoc comments that must move with their function |
| Determining the exact per-file import list | Hand-copying all 38 original imports into every new file ("import everything, let the compiler warn") | Run `./gradlew :kettle-mapper:compileKotlin` and read the unused-import warnings per file, or use IntelliJ's "Optimize Imports" on each new file, then re-diff | The grep-based estimate in this research (29/23/19 imports respectively) is a heuristic over-approximation (it can't distinguish real code references from the same word appearing in a KDoc comment); the compiler's own unused-import detection is the actual source of truth and must be the final check, not this research's estimate |

## Common Pitfalls

### Pitfall 1: Splitting a Phase-116 cohesion group across files
**What goes wrong:** A `private fun` (e.g. `mapParentsAndInterfaces`) ends up in a different file than its
only caller (`mapClassDef`), and the code no longer compiles — Kotlin's file-scoped `private` has no
"friend file" mechanism.
**Why it happens:** The ROADMAP's three category names ("plain/data/value", "companion/Mirror synthesis",
"nested-class routing") are prose descriptions, not a literal mapping onto Phase 116's actual helper-call
graph; a plan that splits purely by reading each function's doc-comment prose (rather than tracing its real
caller) can separate a `private` helper from its sole caller.
**How to avoid:** Use the Call-graph verification table above as the authoritative per-declaration
assignment; do not re-derive the grouping from doc-comment text alone.
**Warning signs:** `./gradlew :kettle-mapper:compileKotlin` fails with "Unresolved reference" naming a
previously-`private` helper; fix by moving the whole cohesion group together, not by widening visibility
(widening is a bigger-than-intended deviation for a phase whose Success Criterion 2 says "exact signature").

### Pitfall 2: Treating "exact signature... from Phase 116's state" as literal, forgetting KDoc must move too
**What goes wrong:** A plan moves only the `fun` signature and body, leaving the preceding `/** ... */` KDoc
block behind (or duplicating it by accident when two functions shared a comment block boundary).
**Why it happens:** The file has several multi-paragraph KDoc blocks that visually run right up against the
previous declaration's closing brace with only one blank line between (e.g. line 132 `}` then line 134
`/**` for `withCompanionHandle`, no blank line shown between some adjacent pairs) — a naive line-range copy
keyed off the function keyword can clip the comment.
**How to avoid:** Define each declaration's start marker as its *leading KDoc comment's* opening `/**` (or
the first `//` line comment immediately above it, e.g. `innerRefusalReason` has none, `promoteOuterTypeParams`
starts its doc at line 80, `isJvmPubliclyVisible` has a `//` block at lines 176-179), not the `fun`/`val`
keyword line. The Live File Inventory table above already includes each doc-comment's start line in its
`Lines` column for this reason.
**Warning signs:** `verify_verbatim_move.py` reports `hits=0` because the block boundary was cut mid-comment.

### Pitfall 3: Assuming the ROADMAP's line counts are current
**What goes wrong:** Planning against "1027 lines" / "~350 each" as if they were freshly measured, when the
file grew 99 lines (1027 → 1126) during Phase 116 and the real per-file arithmetic (above) puts every
resulting file in the 355-390 range, not under 350.
**Why it happens:** ROADMAP.md was written before Phase 116 executed; its Phase 118 section was never
re-measured against Phase 116's actual landed state.
**How to avoid:** Cite this research's live counts (1126 total, 339/357/357 code lines per file) in the
plan, not the ROADMAP's stale "1027"/"~350" figures. Decide explicitly (recorded in the plan, and with the
user if this is treated as a hard gate) whether ~355-390 lines per file satisfies "each under ~350" or
whether the plan needs a documented, disclosed deviation.

### Pitfall 4: Running the before/after gate against the wrong baseline
**What goes wrong:** Comparing Phase 118's HEAD against Phase 115's or an earlier commit, not Phase 116's
closing commit, understates or overstates the diff.
**Why it happens:** Phase 118 depends specifically on Phase 116 (not 114/115/117), per ROADMAP's own
"Depends on" line and REQUIREMENTS.md's traceability table.
**How to avoid:** Use Phase 116's closing commit (`f194934a352524182df43e0fe49ed324037b9c23`, per
`116-06-SUMMARY.md`) or the current `HEAD` (since 116 is the most recent phase in this requirement's
dependency chain and is already closed) as `PHASE_BASE`, mirroring the exact two-detached-worktree,
six-module methodology Phase 116's closing plan (116-06) already used and documented in full.

## Code Examples

### Verbatim-move verification (already in the repo, use as-is)
```
# Source: .claude/skills/kotlin-extract-helper-zero-behavior-change/scripts/verify_verbatim_move.py
# usage: verify_verbatim_move.py <git-ref> <path> <start-marker> <end-marker>
python3 .claude/skills/kotlin-extract-helper-zero-behavior-change/scripts/verify_verbatim_move.py \
  <PHASE_BASE_SHA> kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt.OLD_PATH_PLACEHOLDER \
  "internal fun KClassDecl.mapClassDef(" "internal fun KClassDecl.validateValueClassShape"
```
Note: the script reads the OLD content via `git show <ref>:<path>` — since the path itself does not change
for whichever declarations stay in `ClassDefMapping.kt`, but the two moved files are *new* paths that did
not exist at `PHASE_BASE`, the verification for moved blocks must instead diff `git show
PHASE_BASE:kettle-mapper/.../ClassDefMapping.kt`'s block against the *new* file's content directly — the
script's four-argument form already supports this (`<git-ref> <path-to-check-against>`, where `<path>` is
read from the *working tree*, not from the ref) as long as the ref argument points at the OLD file's
location and the path argument points at the NEW file. Confirm this reading against the script's own
docstring before relying on it in the plan (reproduced in full in `scripts/verify_verbatim_move.py`, read
during this research).

### Refactor-sweep gate discipline (per `kettle-gradle-build-hygiene` skill)
```
# Per-step: compile only, fast
./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun

# End of phase: full module test, once
./gradlew :kettle-mapper:test --rerun
```

### Phase 116's own closing-gate shape (mirror for Phase 118's closing plan)
```
# Source: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-06-SUMMARY.md
# Two detached worktrees (PHASE_BASE, PHASE_HEAD), one Gradle invocation per module per tree:
git worktree add --detach wt-base <PHASE_BASE_SHA>
git worktree add --detach wt-head <PHASE_HEAD_SHA>
# In each: ./gradlew :<module>:test --rerun --continue
# Modules (Phase 116's own set, reuse for Phase 118):
#   kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
#   kettle-testkit, kettle-metadata-frontend (zero-impact control)
# Then: extract every <testcase> classname#name + status from build/test-results/test/TEST-*.xml
# on both sides, diff; identical lines on both sides (zero new, zero dropped) is the pass bar —
# Phase 118 adds no new tests (pure relocation), so the expected diff is EMPTY, not "+N pins" as
# Phase 116 had.
```

## State of the Art

Not applicable — this is an internal repo file-organization task, not a library/framework question. No
external ecosystem research was needed; Context7/WebSearch were not used because the task is entirely about
this specific file's own structure and call graph, which only a direct source read and grep can answer.

## Open Questions

1. **Is "each under ~350 lines" a hard gate or a soft target?**
   - What we know: the file's real content (1053 declaration lines, 38 imports) cannot be partitioned into
     three cohesion-respecting, zero-widening files that are all strictly under 350 — the best balance found
     puts all three in the 355-390 range (see Summary and Architecture Patterns arithmetic).
   - What's unclear: whether the ROADMAP author intended "~350" as a precise gate the Phase 118 plan-checker
     will grep for, or as a rough sizing heuristic already satisfied by "much smaller than 1126, roughly
     even."
   - Recommendation: the planner should record the real per-file counts in the plan's own Success Criteria
     (replacing the stale "~350" with "~355-390, see 118-RESEARCH.md arithmetic") rather than silently
     re-deriving a split that clips a cohesion group to force a number under 350. If the user/plan-checker
     insists on a strict <350 gate, the only paths are (a) accept a 4th file (a scope change beyond
     REFACTOR-08's literal three-file wording) or (b) further decompose `mapClassDef`'s own 113-line body
     beyond Phase 116's helpers — which would make this phase a second decomposition pass, not the "pure
     file relocation" the ROADMAP explicitly scopes it as.

2. **Exact per-file import list.**
   - What we know: a grep-based heuristic (reported in Architecture Patterns) gives 29/23/19 imports per
     file respectively, but this heuristic can over-count (e.g. matching the English word "reason" in a
     KDoc sentence against the imported `dev.kettle.util.reason` function name).
   - What's unclear: the exact minimal import set per file.
   - Recommendation: the plan should have its executor run each new file through
     `./gradlew :kettle-mapper:compileKotlin` immediately after creation and strip unused-import warnings
     (or use IntelliJ's Optimize Imports), rather than trusting this research's heuristic counts as final.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Gradle `test` task per module) |
| Config file | per-module `build.gradle.kts` (no central JUnit config file) |
| Quick run command | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (per-step compile gate) |
| Full suite command | `./gradlew :kettle-mapper:test --rerun` (plus the 5 downstream modules below for the phase-close gate) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| REFACTOR-08 | Every function/class/val previously in `ClassDefMapping.kt` compiles and behaves identically after relocation into the 3 new files | compile + full regression | `./gradlew :kettle-mapper:compileKotlin --rerun` then `./gradlew :kettle-mapper:test --rerun` | ✅ — all existing `kettle-mapper` test files (`DataClassMappingTest.kt`, `ValueClassMappingTest.kt`, `NestedClassMappingTest.kt`, `InnerClassMappingTest.kt`, `KotlinToScala3MapperTest.kt`, `UnsupportedFeatureRegistryTest.kt`, `TypeAliasMappingTest.kt`, `NestedTypeReferenceRefusalAcceptanceTest.kt`) already exercise every moved declaration; none need new fixtures for a pure relocation |
| REFACTOR-08 | Downstream modules see byte-identical derivation behavior | full regression, cross-module | `./gradlew :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun` (one invocation per module; combined multi-module `--rerun` calls can report a module `UP-TO-DATE` with zero tests run — see `kettle-gradle-build-hygiene`) | ✅ — same 6-module set Phase 116's closing plan (116-06) already used and documented in `116-06-SUMMARY.md` |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (fast compile gate; this phase has no behavior change to pin with a targeted test run, only a relocation to verify compiles)
- **Per wave merge:** `./gradlew :kettle-mapper:test --rerun`
- **Phase gate:** full two-detached-worktree, 6-module before/after JUnit-XML diff (mirroring 116-06's methodology exactly) — expected diff is **empty** (zero new tests, zero dropped tests, zero status changes), unlike Phase 116 which added 5 new pins.

### Wave 0 Gaps
None — existing test infrastructure (`kettle-mapper`'s own suite plus the 5 downstream modules' suites)
already covers every moved declaration's behavior; this phase adds no new production behavior and needs no
new test files or fixtures.

## Sources

### Primary (HIGH confidence — direct source reads and repo-wide grep, 2026-11-05)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (full 1126-line read) — declaration
  inventory, line ranges, visibility, context receivers, KDoc boundaries
- Repo-wide grep (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
  `kettle-metadata-frontend`) for every `internal`-visibility declaration's name — confirmed external
  reference shapes (`mapTopLevelClass` from `ModuleMapping.kt:429`; `sealedChildMappingFailureReason` from
  a KDoc link in `KotlinToScala3Mapper.kt:122`; all others referenced only in test/KDoc prose, not production
  code outside this file)
- `.planning/REQUIREMENTS.md` — REFACTOR-08 wording, traceability table
- `.planning/ROADMAP.md` lines 480, 563-565, 648-662 — Phase 118 section, Phase 116 section (dependency and
  the exact 6-helper / 3-helper decomposition Phase 116 produced)
- `.planning/STATE.md` lines 3390-3405 — roadmap-creation rationale for the 114-118 phase cluster
- `.planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-06-SUMMARY.md` — the exact
  6-module before/after gate methodology and commit SHAs to mirror for Phase 118's own closing gate
- `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md` and its
  `scripts/verify_verbatim_move.py` — verbatim-move verification tooling already in the repo
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` — "Refactor sweeps: compile per step, test once at
  the end" gate discipline, and multi-module `--rerun` pitfalls
- `.claude/skills/kettle-gsd-phase-workflow/SKILL.md` — requirement-tick discipline, closing-gate discipline

### Secondary (MEDIUM confidence)
None used — this research required no external library documentation or ecosystem claims.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Declaration inventory / line counts: HIGH — direct full-file read, cross-checked with `wc -l` and the
  content-line sum (1053) matching the computed `1126 - header - blanks`
- Call-graph / visibility-widening analysis: HIGH — every `private` declaration's caller(s) confirmed by
  grep within the file; external-reference shape confirmed by repo-wide grep
- Recommended partition sizing: HIGH for the line-count arithmetic, MEDIUM for the exact import-list counts
  (heuristic grep, needs a real compiler pass to finalize — flagged explicitly in Open Questions)
- "~350 lines" achievability: HIGH confidence that it is NOT achievable without either a 4th file or further
  decomposition beyond Phase 116's helpers, given the measured 1053 content lines + ~19-29 imports per file

**Research date:** 2026-11-05
**Valid until:** Until `ClassDefMapping.kt` changes again (any further phase landing before 118 executes
would need a re-measurement of line counts and call sites) — this is a point-in-time structural snapshot,
not a time-decaying ecosystem claim, so the real expiry condition is "the file changes," not a calendar date.
