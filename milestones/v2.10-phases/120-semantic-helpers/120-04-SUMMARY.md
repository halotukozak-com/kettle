---
phase: 120-semantic-helpers
plan: 04
subsystem: validation
tags: [gate, before-after, worktree, requirements-close, kotlin, scala3, asm]

# Dependency graph
requires: ["120-01", "120-02", "120-03"]
provides:
  - "Fresh two-detached-worktree before/after gate across all 7 ROADMAP SC5 modules, proving byte-identical per-testcase outcomes apart from one named pure-addition exception"
  - "HELPER-01, HELPER-02, HELPER-03 ticked [x] Complete in REQUIREMENTS.md with traceability rows"
  - "120-VALIDATION.md finalized: status complete, all 4 plan rows green, Scope Decision Outcome appended"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: ["two-detached-worktree before/after case-list diff, per the 114-119 closing-plan precedent"]

key-files:
  created: []
  modified:
    - .planning/phases/120-semantic-helpers/120-VALIDATION.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "STATE.md and ROADMAP.md deliberately left untouched by this plan's own commit, per its protocol matching 117-04/118-03/119-06's precedent; exact hand-off text is below for the orchestrator"
  - "The one named gate exception (JvmErasureTest's new test) is documented as a pure addition -- absent on PHASE_BASE entirely, not an existing test flipping status -- per the plan's own explicit wording requirement"

requirements-completed: [HELPER-01, HELPER-02, HELPER-03]

# Metrics
duration: 35min
completed: 2026-11-05
---

# Phase 120 Plan 04: Fresh before/after gate, SC1-SC4 content proof, HELPER-01/02/03 close Summary

**Fresh two-detached-worktree before/after gate across 7 modules (PHASE_BASE `f29822ab` vs PHASE_HEAD `51fbd447`) found byte-identical per-testcase outcomes everywhere except one new, pure-addition `JvmErasureTest` PASS line in `kettle-model`; all SC1-SC4 content greps and the `kettle-gradle-plugin` exclusion hold on committed PHASE_HEAD content, closing HELPER-01/02/03.**

## Performance

- **Duration:** ~35 min (dominated by the two parallel 7-module Gradle gate runs, longest leg `kettle-compiler-plugin` at ~13.5 min per tree)
- **Started:** 2026-11-05 (session start, after 120-01/120-02/120-03 all committed)
- **Completed:** 2026-11-05
- **Tasks:** 2 completed
- **Files modified:** 2 (120-VALIDATION.md, REQUIREMENTS.md) + 1 created (this SUMMARY.md)

## PHASE_BASE / PHASE_HEAD

- `PHASE_BASE = f29822abd806db5a6f026f647f2ae71f743bb23e` (`docs(120): create phase plan`). Confirmed `git diff --stat PHASE_BASE~1 PHASE_BASE -- '*/src/*'` is empty.
- `PHASE_HEAD = 51fbd4477a1254ad85a5d7100c4be91b450576fb` (`docs(120-02): add plan summary`, HEAD at plan start after 120-01/120-02/120-03 committed).

## Accomplishments

### Task 1: Fresh before/after full-suite run of all 7 modules in isolated detached worktrees

- Pre-flight grep for `DerivedJarCache`/`defaultCacheRoot` across `kettle-testkit`/`kettle-consumer`/`kettle-compiler-plugin` sources printed nothing, so the two trees ran fully in parallel with no cache-clearing precaution needed.
- Created `wt-base` (detached at PHASE_BASE) and `wt-head` (detached at PHASE_HEAD) under this session's scratchpad, launched one background job per worktree running `:MODULE:test --rerun --continue --console=plain` for all 7 modules in sequence, and extracted sorted per-testcase `classname#name STATUS` lines via the reused `cases.py` script (from `118-classdefmapping-kt-file-split/scripts/`).

**All 14 logs carry a `^BUILD` line, and every module's base/head verdict agrees:**

| Module | Base BUILD | Head BUILD | Base tests/F/E/S | Head tests/F/E/S | Case-list diff |
|---|---|---|---|---|---|
| kettle-model | SUCCESSFUL (7s) | SUCCESSFUL (31s) | 137/0/0/0 | 138/0/0/0 | 1 `>` line (see below) |
| kettle-mapper | SUCCESSFUL (7s) | SUCCESSFUL (9s) | 440/0/0/0 | 440/0/0/0 | empty |
| kettle-compiler-plugin | SUCCESSFUL (13m30s) | SUCCESSFUL (13m22s) | 666/0/0/0 | 666/0/0/0 | empty |
| kettle-tasty-emitter | SUCCESSFUL (1m49s) | SUCCESSFUL (1m51s) | 731/0/0/0 | 731/0/0/0 | empty |
| kettle-consumer | SUCCESSFUL (21s) | SUCCESSFUL (35s) | 44/0/0/0 | 44/0/0/0 | empty |
| kettle-testkit | FAILED (6m19s) | FAILED (6m24s) | 371/1/0/1 | 371/1/0/1 | empty |
| kettle-metadata-frontend | SUCCESSFUL (10s) | SUCCESSFUL (13s) | 152/0/0/0 | 152/0/0/0 | empty |

All measured head counts match the cross-check figures carried forward from Phase 119's own gate exactly (kettle-mapper 440, kettle-compiler-plugin 666, kettle-tasty-emitter 731, kettle-consumer 44, kettle-testkit 371/1/0/1, kettle-metadata-frontend 152), and `kettle-model`'s base total (137) matches 120-01-SUMMARY's recorded BASE_MODEL.

**The one and only case-list diff line, across all 7 modules:**

```
> dev.kettle.model.scala3.JvmErasureTest#a type named Array outside package scala erases to its own class descriptor() PASS
```

No `<` line anywhere, and no diff line at all in the other 6 modules.

**kettle-testkit's pre-existing failure and skip reproduced identically on both sides, by name:**
- `dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest#the two parts extract into exactly ONE merged KFileDecl() FAIL` (base and head)
- `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path) SKIP` (base and head)

Both are already disclosed as pre-existing since Phase 114's own gate; neither counts as a regression.

**The named exception is a pure addition, not a flip.** This test does not exist at PHASE_BASE at all -- `kettle-model` goes from 137 tests (base) to 138 tests (head), not from an existing test changing status. Proof:
- `grep -cF 'JvmErasureTest#a type named Array outside package scala' base-kettle-model.cases` → `0`
- `grep -cF 'JvmErasureTest#a type named Array outside package scala' head-kettle-model.cases` → `1`

The behavior it pins was proven absent on unmodified code by 120-01's RED run, whose recorded JUnit `<failure message=...>` read **`expected: <Lcom/example/Array;> but was: <[I>`** (quoted verbatim from 120-01-SUMMARY) -- the exact wrong value, not a compile error or an `init` block throwing. Do not describe this as "RED on base": the test is not present on base at all, only the latent production gap it later pins was present.

**Behavior-neutrality of the other two `isScalaArray` sites** (restated per the plan's instruction, no file:line): `Scala3TreePickler`'s repeated-param check already compared both package and simple name, so the switch is verbatim-equivalent. The vararg element-type refusal in `FunctionMapping` gains a package check that cannot fire differently -- it runs only for vararg parameters, Kotlin admits only array types there, and the mapper builds those only through `Scala3TypeRef.array`, whose package is always `scala`. kettle-mapper's and kettle-tasty-emitter's empty case-list diffs are the measured confirmation.

**Freshness check:** every head-tree JUnit XML is newer than the PHASE_HEAD commit time (`2026-11-05T07:07:30+01:00`): `find wt-head -path '*build/test-results/test/*.xml' ! -newermt "$CTIME" | wc -l` → `0`.

Both worktrees were removed with `git worktree remove --force` after Task 2's content checks ran; `git worktree list` confirmed only the main tree remains.

### Task 2: Scope guards, SC1-SC4 content proof, gradle-plugin exclusion evidence, VALIDATION finalization, requirement ticks

All commands below were run against committed `PHASE_BASE`/`PHASE_HEAD` content via `git diff`/`git show`/`git grep`, never the main tree's working copy.

**ASM-directory guard:** `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter/.../emitter/classfile kettle-tasty-emitter/.../emitter/asm` → empty.

**Production-scope guard** (`git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/main/*'`) → exactly the 10 declared entries:
```
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
A	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt
M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt
M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt
M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt
M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

**Test-scope guard** (`git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/test/*'`) → exactly:
```
M	kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt
```

**Whole-phase file set:** every path in `git diff --name-only PHASE_BASE..PHASE_HEAD` is one of the 11 files above, plus `.planning/phases/120-semantic-helpers/120-01-SUMMARY.md`, `120-02-SUMMARY.md`, `120-03-SUMMARY.md`. No extra paths; no STATE.md/ROADMAP.md commits appeared in this range.

**SC1-SC4 content greps, all on committed PHASE_HEAD content:**

| Check | Command result | Expected |
|---|---|---|
| `isScalaArray` declaration count in `Scala3Tree.kt` | 1 | 1 |
| `.isScalaArray` usage sites in `*/src/main/*` | 3 (`FunctionMapping.kt`, `JvmErasure.kt`, `Scala3TreePickler.kt`) | 3 |
| `JvmErasure.kt`'s guard uses `ref.isApplied && ref.isScalaArray ->` | 1 | 1 |
| `AsmAccessFlags.kt` predicate declarations (`MethodNode\|InnerClassNode\|ClassNode`.`isStatic\|isInterfaceFlag\|isAnnotationClass\|isInstanceVisible`) | 5 | 5 |
| `Opcodes.ACC_` in `kettle-metadata-frontend/src/main` outside `AsmAccessFlags.kt` | 0 | 0 |
| `Opcodes.ACC_` inside `AsmAccessFlags.kt` | 5 | 5 |
| `AsmCode` references in `kettle-metadata-frontend/src` | 0 | 0 |

**Literal-overlap note on the "no raw check left" grep (already disclosed by 120-02, reproduced here):** the plan's step-5 bullet 3 states `git grep -nF 'simpleName == Name("Array")' PHASE_HEAD -- '*/src/main/*' | wc -l` gives `0`. Measured: it gives **1**, matching 120-02-SUMMARY's own deviation note exactly -- the one hit is the `isScalaArray` declaration line itself in `Scala3Tree.kt` (`val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == Name("Array")`), which necessarily contains that literal substring. Excluding that one declaration file, the grep is confirmed `0`: `git grep -nF 'simpleName == Name("Array")' PHASE_HEAD -- '*/src/main/*' ':!kettle-model/.../Scala3Tree.kt' | wc -l` → `0`. This is a literal-substring overlap baked into the plan's own two acceptance criteria (Task 1's requirement that the declaration exist verbatim, and this grep's literal match), not an implementation gap: no raw structural comparison remains at any of the 3 original call sites.

**kettle-gradle-plugin exclusion evidence:** `git grep -lE 'JvmErasure|Scala3TypeRef|isScalaArray' PHASE_HEAD -- kettle-gradle-plugin/src | wc -l` → `0`. This, plus the empty case-list diff on the 6 other modules that do depend on the changed type, is the reason `kettle-gradle-plugin` is not gated.

**120-VALIDATION.md finalized:** frontmatter `status: complete` and `wave_0_complete: true` set; all four `| 120-0N-* |` rows' Status cells set to `✅ green`; no row's text needed correction (all 3 execution plans' own `<action>` text and summaries match what was actually done). A `## Scope Decision Outcome` section was appended recording: the per-site `isScalaArray` safety split; member-property placement reusing the private `scalaPkg`; the 4-not-3 HELPER-02 predicate count and 7 total call sites; single-bit `isAnnotationClass`; `internal` visibility and the new `AsmAccessFlags.kt` home with no dependency on `kettle-tasty-emitter`'s `AsmCode.kt`; the 7-module gate with `kettle-model` added and `kettle-gradle-plugin` excluded; and the one named gate exception, worded as a pure addition.

**REQUIREMENTS.md:** HELPER-01, HELPER-02, HELPER-03 set to `- [x]`, traceability rows set to `| HELPER-0N | Phase 120 | Complete |`. `git diff -- .planning/REQUIREMENTS.md` touches exactly those 6 lines; no footer line was refreshed. `grep -cE '^- \[x\] \*\*COMMENT-0[0-9]\*\*' REQUIREMENTS.md` → `0` (no unrelated requirement flipped).

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite run of all 7 modules** - no repo-file commit (output-only task; outputs live under the session scratchpad and are summarized above and in Task 2's commit).
2. **Task 2: Scope guards, SC1-SC4 content proof, gradle-plugin exclusion evidence, VALIDATION finalization, requirement ticks, SUMMARY** - `docs(120-04): phase 120 before/after gate evidence` (commit hash recorded after commit, see below)

**Plan metadata:** per this plan's own `<protocol>`, STATE.md and ROADMAP.md are NOT edited by this plan's commit. See "Orchestrator hand-off" below for the exact text to apply.

## Files Created/Modified

- `.planning/phases/120-semantic-helpers/120-VALIDATION.md` - status/wave_0_complete flipped, all 4 plan rows set `✅ green`, `## Scope Decision Outcome` section appended.
- `.planning/REQUIREMENTS.md` - HELPER-01/02/03 checkboxes ticked `[x]`, traceability rows set to `Complete`.
- `.planning/phases/120-semantic-helpers/120-04-SUMMARY.md` - this file.

## Decisions Made

- Ran both worktrees' 7-module gates fully in parallel (no cache-clearing precaution), confirmed safe by the pre-flight `DerivedJarCache`/`defaultCacheRoot` grep returning nothing.
- Documented the plan's own already-known literal-overlap in its step-5 acceptance criterion (the `simpleName == Name("Array")` repo-wide grep) rather than treating it as a new finding, since 120-02-SUMMARY already disclosed the identical structural cause.

## Deviations from Plan

None requiring a fix. One pre-existing, already-disclosed literal-substring overlap in the plan's own acceptance criteria (see the "Literal-overlap note" above), carried forward unchanged from 120-02's own deviation note -- not a new deviation introduced by this plan's execution.

## Issues Encountered

None. Both gate trees built cleanly on the first run; no module needed a rerun, and no contention (`EOFException`/`NoSuchFileException`) was observed since each tree had its own isolated `build/` directory.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- All 14 logs (`base`/`head` x 7 modules) contain a `^BUILD` line; every module's base/head verdict agrees (6 pairs `SUCCESSFUL`/`SUCCESSFUL`, 1 pair `FAILED`/`FAILED` for kettle-testkit, matching its one already-disclosed pre-existing failure).
- Per-module case-list diff is exactly the 1 expected `>` PASS line (kettle-model); the other 6 modules show an empty diff.
- Per-module XML totals recorded for both trees (see table above); head == base + 1 for kettle-model, + 0 for the other six; failures/errors/skipped identical on both sides for all 7.
- Step 5's two greps: `0` (base) and `1` (head).
- Freshness check printed `0`.
- ASM guard: `git diff --name-only` for the classfile/asm directories printed nothing.
- Production-scope guard printed exactly the 10 target files; test-scope guard printed exactly the 1 pin file; whole-phase file set is exactly those 11 plus the 3 `.planning/phases/120-.../120-0[1-3]-SUMMARY.md` docs.
- SC1-SC4 greps all matched the plan's stated counts exactly, with one disclosed literal-overlap exception (see above): `1`, `3`, `0` (overlap: real `1`, corrected `0` when excluding the declaration), `1` (J); `5`, `0`, `5`, `0` (M).
- `grep -cE '^status: complete' 120-VALIDATION.md` → `1`; `grep -cE '^\| 120-0[1-4]-\* .*✅ green' 120-VALIDATION.md` → `4`; `grep -cF '## Scope Decision Outcome' 120-VALIDATION.md` → `1`.
- `git diff -- .planning/REQUIREMENTS.md` touches exactly 6 lines; `grep -cE '^- \[x\] \*\*HELPER-0[123]\*\*' REQUIREMENTS.md` → `3`; `grep -cE '^\| HELPER-0[123] \| Phase 120 \| Complete \|' REQUIREMENTS.md` → `3`; `grep -cE '^- \[x\] \*\*COMMENT-0[0-9]\*\*' REQUIREMENTS.md` → `0` (no unrelated requirement flipped).
- `git worktree list` after cleanup shows only the main tree, `51fbd447 [master]` -- no `wt-base`/`wt-head` entry remains.
- This plan's own commit touches only `.planning/phases/120-semantic-helpers/120-04-SUMMARY.md`, `.planning/phases/120-semantic-helpers/120-VALIDATION.md`, and `.planning/REQUIREMENTS.md` -- `.planning/STATE.md` and `.planning/ROADMAP.md` are untouched by this plan's commit, confirmed by `git show --stat HEAD -- .planning/STATE.md .planning/ROADMAP.md` printing nothing.

## Orchestrator hand-off

STATE.md and ROADMAP.md were deliberately left untouched by this plan, per its own protocol (matching 117-04/118-03/119-06's precedent). The orchestrator hand-edits both files using the exact text below.

**1. ROADMAP.md Phase 120 Plans list and Progress table.** Set every `- [ ] 120-0N-PLAN.md` line under Phase 120's "Plans:" block to `- [x]` (all 4), and update the Progress table row to:

```
| 120. Semantic Helpers | 4/4 | Complete | 2026-11-05 |
```

**2. ROADMAP.md Phase 120 section closing note.** Append directly under Phase 120's success-criteria list (after criterion 5):

```
**Phase 120 CLOSED 2026-11-05 -- all 4/4 plans complete.** Plan 120-04 (closing gate) ran a fresh two-detached-worktree before/after gate across all 7 ROADMAP-SC5 modules (kettle-model -- new to this phase's gate, kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer, kettle-testkit, kettle-metadata-frontend), PHASE_BASE f29822ab vs PHASE_HEAD 51fbd447: byte-identical per-testcase JUnit outcomes on all 7 modules apart from one new, pure-addition passing pin in kettle-model (JvmErasureTest#a type named Array outside package scala erases to its own class descriptor, 137 -> 138 tests, absent on base entirely -- not an existing test flipping status); kettle-testkit's one pre-existing MultiFileFacadeFixtureTest FAIL (plus its paired ContextReuseCanaryTest SKIP) reproduced identically on both sides, already disclosed by Phases 114-119's own gates. All scope guards clean: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; the production-scope diff resolved to exactly the 10 declared files (1 added, 9 modified) plus the 1 test file (JvmErasureTest.kt); kettle-gradle-plugin confirmed excluded (zero references to JvmErasure/Scala3TypeRef/isScalaArray in its sources). SC1-SC4 content greps all held on committed PHASE_HEAD. Ticked HELPER-01, HELPER-02, HELPER-03 all [x] Complete in REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 120-04 (whose own protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, matching 117-04/118-03/119-06's precedent). Both detached worktrees removed; `git worktree list` confirmed clean. **Next step:** Phase 121 (Comment Cleanup, COMMENT-01/02/03) is next -- depends on Phases 115-119, all now closed.
```

**3. SC2/SC3 premise-correction confirmation.** Both premise corrections written into ROADMAP.md at planning time still match exactly what shipped, confirmed by this gate:
- SC2's premise correction (no existing test depends on the looser `JvmErasure.kt` check; the gap is pinned by one new RED-first test) matches: confirmed by the pure-addition proof above.
- SC3's premise correction (6 sites need 4 predicates, not 3, because `AsmClassFacts.nestingOf` tests an `InnerClassNode` not a `MethodNode`/`ClassNode`; 5 total predicates for 7 sites) matches: confirmed by this gate's own re-grep of `AsmAccessFlags.kt` returning exactly 5 declarations.

No corrected wording is needed for either premise correction.

**4. STATE.md.** Record Phase 120 (HELPER-01, HELPER-02, HELPER-03) as FULLY CLOSED, citing PHASE_BASE `f29822ab` vs PHASE_HEAD `51fbd447`, the 7-module byte-identical gate (apart from the 1 new pure-addition pin), the SC2/SC3 premise corrections confirmed unchanged, and the kettle-gradle-plugin exclusion evidence -- following the same narrative style as the 117-04/118-03/119-06 entries already in STATE.md. Next step: Phase 121 (Comment Cleanup) is next.

## Next Phase Readiness

- Phase 120 is fully closed: all 3 execution plans plus this closing plan are committed, HELPER-01/02/03 are ticked Complete, and the before/after gate is clean across all 7 dependent modules apart from the one named pure-addition exception.
- Per ROADMAP.md, Phase 121 (Comment Cleanup, COMMENT-01/02/03) depends on Phases 115-119, all now closed, so Phase 121 is ready to plan.
- STATE.md and ROADMAP.md are deliberately left untouched by this plan; the orchestrator applies the exact hand-off text above before proceeding.

---
*Phase: 120-semantic-helpers*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/120-semantic-helpers/120-04-SUMMARY.md
- FOUND: .planning/phases/120-semantic-helpers/120-VALIDATION.md
- FOUND: commit 1c5b99c0 (docs(120-04): phase 120 before/after gate evidence)
