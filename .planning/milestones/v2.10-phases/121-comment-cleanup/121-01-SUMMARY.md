---
phase: 121-comment-cleanup
plan: 01
subsystem: mapper
tags: [kotlin, comments, kdoc, kettle-mapper, kettle-model]

# Dependency graph
requires: []
provides:
  - "Present-tense comments across FunctionMapping.kt, ClassDefMapping.kt, NestedClassRouting.kt, Scala3TypeMapping.kt and KotlinDecls.kt (COMMENT-01 audit items 1-5, 9, 10, plus 10 planning-time additions)"
affects: [121-comment-cleanup]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt

key-decisions:
  - "NestedClassRouting.kt's sealed-object superClass comment deviated from the plan's own literal line-wrap: the plan's verbatim 4-line replacement split the phrase \"so its superClass becomes the module class's parent\" across two lines, which would have failed the plan's own acceptance-criteria grep (-F, single-line match). Re-wrapped the same 4 sentences at different line boundaries, keeping the full meaning and the ≤120-column constraint, so the phrase lands on one line."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~12min
completed: 2026-11-05
---

# Phase 121 Plan 01: Mapper and KotlinDecls comment rewrite Summary

**Rewrote 15 refactor-history and version-label comment sites across kettle-mapper's FunctionMapping/ClassDefMapping/NestedClassRouting/Scala3TypeMapping.kt and kettle-model's KotlinDecls.kt to state only the current rule, comment-only diff, kettle-mapper 440/440 green.**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-11-05T07:08:00Z (approx.)
- **Completed:** 2026-11-05T07:19:35Z
- **Tasks:** 2 completed
- **Files modified:** 5

**PLAN_BASE:** `2de949018444012f3290ff816efcfdc0ef8ee200`

## Accomplishments

- COMMENT-01 audit items 1, 2, 3, 4 (at its real home, `NestedClassRouting.kt`, moved there by Phase 118), 5, 9
  and 10 rewritten in present tense, with all history/version-label wording removed.
- The 10 planning-time additions found by the same-kind grep (also named in the plan's objective) rewritten:
  `FunctionMapping.kt:109-110`, `:528-529`, `:537`, `:541-542`, `:791`; `NestedClassRouting.kt:25`;
  `Scala3TypeMapping.kt:37-44`, `:256`, `:258-259`; `KotlinDecls.kt:366-368`.
- `FunctionMapping.kt`'s stale KDoc link `[this@boundReferencesTypeParam]` corrected to describe the real
  function (`KTypeRef.referencesTypeParam`), which no longer carries that receiver-link syntax.
- `UnsupportedFeature.kt` left completely untouched, confirmed by `git diff --name-only`.

## Task Commits

Each task was executed in sequence; both tasks' edits landed in one combined commit per the plan's own protocol
(Task 2's action step explicitly bundles verification + the single commit for all 5 files):

1. **Task 1 + Task 2 (combined per plan protocol): Rewrite all 5 files' comments, verify, commit** - `1d3e6edb`
   (docs(121-01): state current rules in mapper and KotlinDecls comments)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - 8 comment sites rewritten (reified
  refusal, default-subset overload loop x3, isAbstract diff-note deleted, F-bound guard block, enclosing-class
  bound note, stale KDoc link).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - sealed-child `isMappable` KDoc
  rewritten (the "old cap is gone" narration removed).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` - `(v2+)` label deleted from the
  inner-class refusal KDoc; sealed-object superClass comment rewritten present-tense (this is the site Phase 118
  moved out of `ClassDefMapping.kt`).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - 4 sites rewritten (kotlin.collections
  discovery-narrative KDoc, "in v1" wording, "Kept, delegating ... nothing else has to change" wording,
  "since v1.0" wording).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - 2 sites rewritten
  (`KSecondaryConstructor`'s "Before this field existed" narration, `KEnumClass`'s "what used to be" wording).

## Before / After (representative samples)

**FunctionMapping.kt — F-bound guard, before:**
```
    // A METHOD-level type
    // parameter whose own upper bound transitively references itself (`fun <T : Comparable<T>>
    // maxOf(...)`) USED to hit a descriptor bug: ...
    // ... This was fixed for the SINGLE-bound case: ...
    // ... The single-bound case is therefore SUPPORTED; the guard below
    // is narrowed, not deleted, to `remainingBounds.size > 1`.
    //
    // The MULTI-bound case (...) remains refused -- NOT because
    // of Object erasure anymore, but because ...
```

**After:**
```
    // A METHOD-level type parameter whose own upper bound transitively references itself
    // (`fun <T : Comparable<T>> maxOf(...)`) is supported when it has a SINGLE bound: ...
    //
    // The MULTI-bound case (...) is refused: Kotlin erases a
    // multi-bound method type parameter to its FIRST bound while Scala's `TypeErasure.erasedGlb` uses a
    // lexicographic tie-break ...
```

**NestedClassRouting.kt — sealed-object superClass comment, before:**
```
        // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface.
        // Before this was handled it was silently dropped: every module class was parented to
        // java.lang.Object, so a `@Child` on the sealed class would have pointed at an object that is not
        // actually a subtype and real scalac would reject the hierarchy. Mirrors mapClassDef's own
        // superClass handling, including its diagnostic-and-bail behaviour.
```

**After (re-wrapped — see Deviations):**
```
        // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface,
        // so its superClass becomes the module class's parent; parenting it to java.lang.Object instead
        // would leave the sealed class's `@Child` pointing at a non-subtype, which real scalac rejects.
        // Mirrors mapClassDef's own superClass handling, including its diagnostic-and-bail behaviour.
```

Full site-by-site before/after text for all 15 sites matches the plan's own `<action>` blocks verbatim (Task 1
items A-H, Task 2 items 1-9), except for the one re-wrap noted below.

## Decisions Made

- No architectural decisions. One mechanical correction (see Deviations) to satisfy the plan's own stated
  acceptance criterion.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in the plan's own literal text] Re-wrapped the NestedClassRouting.kt superClass comment's line breaks**
- **Found during:** Task 2, step 11 (running the acceptance-criteria grep
  `grep -cF "so its superClass becomes the module class's parent" NestedClassRouting.kt`)
- **Issue:** The plan's own verbatim replacement text (item 3 in Task 2's `<action>`) wrapped the sentence as
  `... interface, so its` / `superClass becomes the module class's parent; ...` — splitting the exact phrase the
  plan's own `artifacts.contains` and acceptance-criteria grep require across two separate `//` lines.
  `grep -cF` (and the frontmatter's `contains` check) only matches within a single line, so applying the plan's
  text byte-for-byte as given left this grep returning `0`, not `1`.
- **Fix:** Re-wrapped the same 4 sentences at different line boundaries so "so its superClass becomes the
  module class's parent" sits entirely on one line. No wording was added, removed, or reordered — only where
  each line breaks changed. All 4 lines stay ≤120 columns (measured 102-104 chars including the 8-space
  indent and `// ` prefix).
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt`
- **Commit:** `1d3e6edb` (folded into the single task commit; both the first-pass and re-wrapped versions were
  verified comment-only before committing, so only the final re-wrapped text was ever staged)

No other deviations. All 14 other sites applied exactly as the plan specified.

## Verification

Comment-only check (`PLAN_BASE..HEAD`, filtered to non-`//`/`/**`/`*`/`*/`/blank added-or-removed lines),
scoped to this plan's 5 files, printed nothing both before committing (working tree vs PLAN_BASE) and after
(PLAN_BASE..HEAD):
```
$ M=kettle-mapper/src/main/kotlin/dev/kettle/mapper
$ FILES="$M/FunctionMapping.kt $M/ClassDefMapping.kt $M/NestedClassRouting.kt $M/Scala3TypeMapping.kt kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt"
$ git diff -U0 "$PLAN_BASE" HEAD -- $FILES | grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' | grep -vE '^[+-][[:space:]]*(//|/\*\*|\*/|\*|$)'
(no output)
```

Targeted verify greps (all pass per the plan's acceptance criteria):
- `grep -cE 'Previously an UNUSED|used to build|exactly as before|was NOT read anywhere|USED to hit|anymore|descoped to v2|used to live|was removed once|boundReferencesTypeParam|Already-shipped' FunctionMapping.kt` → `0`
- `grep -cF 'is supported when it has a SINGLE bound' FunctionMapping.kt` → `1`
- `grep -cF 'needs no refusal:' FunctionMapping.kt` → `1`
- `grep -cF 'FBoundedMethodTypeParamNarrowingTest' FunctionMapping.kt` → `1` (unchanged from PLAN_BASE's own `1`)
- `grep -cE 'old \`remaining.size|Before this was handled|\(v2\+\)|previously-hidden|in v1,|Kept, delegating|since v1\.0|Before this field|what used to be' ClassDefMapping.kt NestedClassRouting.kt Scala3TypeMapping.kt KotlinDecls.kt` → `0` for each of the 4 files
- `grep -cF "so its superClass becomes the module class's parent" NestedClassRouting.kt` → `1`
- `grep -cF 'is emitted as a Scala 3 intersection bound, so the only failure' ClassDefMapping.kt` → `1`

Production-scope diff resolved to exactly the 5 declared files (`git diff --name-only` filtered to these
paths); `UnsupportedFeature.kt` and `kettle-tasty-emitter/.../emitter/{classfile,asm}/` confirmed untouched:
```
$ git diff --name-only "$PLAN_BASE" HEAD -- kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
(empty)
$ git diff --name-only "$PLAN_BASE" HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm
(empty)
```

Note: the plan's own acceptance criterion "`git diff --name-only $PLAN_BASE HEAD` lists exactly the 5 files
plus the SUMMARY" does not hold verbatim as an *unscoped* diff, because plans 121-02 and 121-03 committed to
the same shared `master` branch concurrently (per this dispatch's own concurrency note) and their own commits
(`b3b80f70`, `b46c3efd`, `39938cb5`) landed between `PLAN_BASE` and this plan's commit. The unscoped
`git diff --name-only "$PLAN_BASE" HEAD` therefore also lists `121-02-SUMMARY.md` and
`KotlinJarClassifierTest`'s file (121-02's own output), neither touched by this plan. Scoped to this plan's own
paths (`-- $FILES`), the diff is exactly the 5 declared files, confirmed above.

Build/test (run in an isolated detached worktree at
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/wt121-01`,
removed after the run and confirmed clean via `git worktree list`, per the project's parallel-builds isolation
guidance since 121-02/121-03 were executing concurrently in the shared main tree):
```
./gradlew :kettle-model:compileKotlin :kettle-mapper:compileKotlin --console=plain
BUILD SUCCESSFUL

./gradlew :kettle-mapper:test --rerun --continue --console=plain
BUILD SUCCESSFUL in 10s
```
JUnit XML totals (fresh run, re-run again after the superClass re-wrap to confirm no regression):
- **Total: 440 tests, 0 failures, 0 errors, 0 skipped** (matches Phase 120's gate measurement of 440 tests,
  0 failed, 0 skipped exactly — the closing plan 121-05 does the real cross-plan before/after comparison)

## Issues Encountered

A foreign dirty file was present throughout this plan's run and never touched:
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (modified, uncommitted) —
belongs to the concurrent 121-03 session. Confirmed excluded from every `git add`/`git commit` by explicit
pathspec and from the staged diff (`git diff --cached --stat` before committing listed only this plan's 5
files).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- COMMENT-01's mapper/model-side sites (items 1-5, 9, 10, plus the 10 planning-time additions) are rewritten
  and verified comment-only. The full COMMENT-01 requirement depends on the other 121-xx plans (consumer-
  support and tasty-emitter clusters) landing too.
- Per this plan's own protocol, STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched here — the closing plan
  121-05 is responsible for ticking COMMENT-01 off once every contributing plan has landed.
- `UnsupportedFeature.kt` remains completely untouched by this plan, confirmed by `git diff --name-only`.

---
*Phase: 121-comment-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- `.planning/phases/121-comment-cleanup/121-01-SUMMARY.md` — FOUND
- Commit `1d3e6edb` (the 5-file comment rewrite) — FOUND in `git log --oneline --all`
- Staged diff before commit (`git diff --cached --stat`) listed only this plan's 5 files; the foreign
  `Scala3TreePickler.kt` dirty file stayed unstaged throughout
