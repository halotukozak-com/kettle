# Phase 122: Milestone Closure — Scope Guard & Validation - Research

**Researched:** 2026-11-05
**Domain:** Git-forensic milestone-wide scope/regression verification (no new Kotlin/Scala engine code)
**Confidence:** HIGH — every claim below is backed by a `git` command actually run against this repository's
real history (quoted in each section), or by a direct `grep`/`Read` of an already-committed phase
`SUMMARY.md`. No claim is carried over from memory of prior phases without being re-derived here.

## Summary

Phase 122 closes v0.19 by proving, across the **whole milestone's commit range**, what each of Phases
114-121 already proved only for its own narrower slice: zero behavior-affecting `src/main` drift beyond the
declared refactors, zero touches under the excluded `kettle-tasty-emitter/.../emitter/{classfile,asm}/`
directory, and byte-identical test outcomes modulo named, disclosed exceptions.

`MILESTONE_BASE` is `e0f497b9` (`docs: roadmap v0.19 ...`, 2026-11-04 18:50:49 +0100 — the commit
immediately before Phase 114's own research commit `3ae9796a`) and `MILESTONE_HEAD` is the current `HEAD`,
`ad1c57e0` (`docs(121): verify phase goal achievement`, 2026-11-05 10:44:16 +0100). The range holds exactly
136 commits.

**The single most important finding:** a concurrent peer session's ASM-wrapper migration landed **one real,
already-committed slice** inside this exact commit range — `f06e4903` (`refactor(kettle-tasty-emitter):
migrate ASM wrapper to dev.kettle.emitter.asm, fix dispatch and descriptor bugs`, 2026-11-05 00:21:40
+0100), sitting between Phase 115's own last plan commit (`229b0ede`) and Phase 115's closing-gate commits.
Phase 115's own closing gate (`115-05-SUMMARY.md`) already disclosed and deliberately excluded it by
resolving its own `PHASE_HEAD` to `229b0ede` rather than literal `HEAD`. But `f06e4903` is **unavoidably
inside `MILESTONE_BASE..MILESTONE_HEAD`**, and it **does** touch `kettle-tasty-emitter/src/main/kotlin/
dev/kettle/emitter/classfile/` and `.../emitter/asm/` extensively (3680 insertions / 3098 deletions across
27 `src/main` files). A naive, literal `git diff --name-only MILESTONE_BASE..MILESTONE_HEAD -- .../emitter/
classfile .../emitter/asm` is **not empty** — it will list exactly the files `f06e4903` touched. Phase 122's
own ROADMAP SC1 wording ("confirms zero touches ... across the entire milestone's commit range") must
therefore be read, and its closing plan must be written, with the correction this research found: **zero
touches by any v0.19 phase commit** (verified: `git log MILESTONE_BASE..MILESTONE_HEAD -- <path>` returns
exactly one commit, `f06e4903`, which is not a phase-114-through-121 commit), not a literal zero-diff claim
against the raw commit range. This is a disclosed foreign artifact, not a v0.19 scope violation, and it is
already independently corroborated by `REQUIREMENTS.md`'s own "Out of Scope" table, every phase's own gate
narrative since Phase 115, and `STATE.md`'s Phase 121 closing paragraph. Separately and reassuringly: this
research verified (by diffing `fun \`...\``/`@Test` method-name sets before vs. after `f06e4903` in its three
most heavily rewritten test files, and by cross-referencing the exact total test counts both phases
either side of it reported) that `f06e4903` changes **zero** test names and **zero** test counts anywhere —
it is a pure, self-contained, already-self-verified internal rewrite. The whole-milestone case-list diff
should therefore still come out clean once `f06e4903`'s file list is named and excluded from the
`src/main`-file-set guard specifically (not from the test-count guard, which this research found to already
hold through it).

After subtracting `f06e4903`'s own files, the remaining `src/main` diff across the whole milestone matches,
file-for-file, the union of every phase's own declared `files_modified` set — **zero discrepancy** (see
"Scope Guard" below). All 19 v1 requirements are already ticked `[x]` Complete with correct phase mapping in
`REQUIREMENTS.md`. The expected test-count delta per module is fully re-derivable, module by module, from
the already-committed phase `SUMMARY.md` evidence without needing to re-run Gradle for this research (Phase
122's own closing plan still must run the real fresh gate — this research only establishes what numbers it
should expect). The module set for Phase 122's own gate should be **10 modules**, not the 9 this research
was asked to confirm: `kettle-util` was touched by Phase 114 (`FreshNames.kt`, net +5 tests) but dropped out
of every later phase's own incremental gate set once its own change was independently verified, so a
whole-milestone gate must bring it back.

**Primary recommendation:** run the closing gate exactly like every prior phase's own closing plan — two
detached worktrees, `--rerun --continue`, one Gradle invocation per module per tree, with
`MILESTONE_BASE=e0f497b9` and `MILESTONE_HEAD=ad1c57e0` — across the 10-module set, clear
`~/.kettle/consumer-cache` before each tree's run (several gate modules reference `DerivedJarCache`/
`defaultCacheRoot`), and treat `f06e4903` as a named, disclosed, excluded foreign commit when evaluating the
`emitter/{classfile,asm}` scope guard specifically (not when evaluating test counts, which already hold
clean through it). The live ~32-file uncommitted ASM-migration continuation in the working tree right now is
automatically excluded by this worktree approach, since `git worktree add --detach` only materializes
committed state.

## User Constraints

No `CONTEXT.md` exists for this phase (confirmed: `ls .planning/phases/122-milestone-closure/` was empty
before this research ran). There is no `/gsd:discuss-phase` output to copy forward. The phase's own ROADMAP
entry is itself the full, already-locked scope — this research treats every word of it as a locked decision,
not a discretion area, since Phase 122 "owns no requirement ID of its own" and exists purely to validate
work already done.

## Phase Requirements

Phase 122 owns no new requirement IDs (ROADMAP: "Requirements: None new — this phase validates all 19 v1
requirements together"). The table below maps the 19 v1 requirements this phase must confirm, verified
directly against the current `REQUIREMENTS.md` Traceability table (all read in full this session):

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEDUP-01 | Shared `OUTER_BASE_NAME`/`outerParamName` in `kettle-util` | Confirmed `[x] Complete`, Phase 114. `kettle-util/FreshNames.kt` present in the clean whole-milestone `src/main` diff. |
| DEDUP-02 | One `splitClassName` in `kettle-metadata-frontend` | Confirmed `[x] Complete`, Phase 114. `ClassNames.kt` present in diff. |
| DEDUP-03 | Shared Mirror-surface-synthesis helper | Confirmed `[x] Complete`, Phase 116. Folded into `ClassDefMapping.kt`'s diff. |
| DEDUP-04 | Shared collision-merge-into-companion helper | Confirmed `[x] Complete`, Phase 116. Same file. |
| DEDUP-05 | Shared `deriveWithEvidence` test helper | Confirmed `[x] Complete`, Phase 114. `kettle-testkit` test-scope only, no `src/main` footprint. |
| REFACTOR-01 | `KFunctionDecl.toScala3` decomposition | Confirmed `[x] Complete`, Phase 115. `FunctionMapping.kt` in diff. |
| REFACTOR-02 | `KClassDecl.mapClassDef` decomposition | Confirmed `[x] Complete`, Phase 116. `ClassDefMapping.kt` in diff. |
| REFACTOR-03 | `mapTopLevelClass` CLASS/INTERFACE branch decomposition | Confirmed `[x] Complete`, Phase 116. Same file. |
| REFACTOR-04 | `moduleClass` nested-object unification | Confirmed `[x] Complete`, Phase 119. `Scala3TreePickler.kt` in diff. |
| REFACTOR-05 | IR `extractClass` decomposition | Confirmed `[x] Complete`, Phase 119. `IrModuleExtractor.kt` in diff. |
| REFACTOR-06 | Metadata `extractClass` decomposition | Confirmed `[x] Complete`, Phase 119. `MetadataClassExtractor.kt` in diff. |
| REFACTOR-07 | `resolveNameCollision` decomposition | Confirmed `[x] Complete`, Phase 117. `ModuleMapping.kt` in diff. |
| REFACTOR-08 | `ClassDefMapping.kt` file split | Confirmed `[x] Complete`, Phase 118. `CompanionSynthesis.kt`/`NestedClassRouting.kt` new files in diff. |
| HELPER-01 | `Scala3TypeRef.isScalaArray` + `JvmErasure.kt` gap closure | Confirmed `[x] Complete`, Phase 120. **This is the one named test-count exception** (kettle-model 137→138). |
| HELPER-02 | ASM access-flag predicates (`kettle-metadata-frontend`) | Confirmed `[x] Complete`, Phase 120. `AsmAccessFlags.kt` new file in diff. |
| HELPER-03 | `MethodNode.isInstanceVisible` compound predicate | Confirmed `[x] Complete`, Phase 120. `InheritedPropertyNames.kt` in diff. |
| COMMENT-01 | Refactor-history/version-citation comment cleanup | Confirmed `[x] Complete`, Phase 121. Comment-only diff across 8 files. |
| COMMENT-02 | `Scala3Tree.kt` field-KDoc trim | Confirmed `[x] Complete`, Phase 121. Same diff set. |
| COMMENT-03 | `Scala3TreePickler.kt` citation-trailer consolidation | Confirmed `[x] Complete`, Phase 121. Same diff set. |

**Coverage:** 19/19 v1 requirements already ticked `[x]` Complete with correct phase mapping, zero
unmapped, zero orphans, zero PARTIAL. Phase 122's SC4 ("REQUIREMENTS.md shows all 19 v1 requirements ticked
`[x]`") is **already true today** — this phase's own job here is to re-confirm it stayed true (no
drift/regression) and to close the remaining ROADMAP/STATE bookkeeping (mark Phase 122 itself complete, flip
the milestone's own one-line summary from "8/9 phases complete" to shipped, and perform milestone archival
per the project's own skill conventions — see "Open Questions").

## MILESTONE_BASE / MILESTONE_HEAD

```
$ git log -1 --format="%H %ai %s" e0f497b9
e0f497b97edea6d693c014c33f63e097f9a1241d 2026-11-04 18:50:49 +0100 docs: roadmap v0.19 (Phases 114-122, 19/19 requirements mapped)

$ git log -1 --format="%H %ai %s" HEAD
ad1c57e037548afd91590a722a851b91f9fc5dfd 2026-11-05 10:44:16 +0100 docs(121): verify phase goal achievement

$ git merge-base --is-ancestor e0f497b9 HEAD && echo YES
YES

$ git rev-list e0f497b9..HEAD --count
136
```

`e0f497b9` is the commit immediately preceding Phase 114's own first commit (`3ae9796a`, `docs(114): research
early low-risk dedup phase`), confirmed via `git log --oneline --all -- .planning/phases/
114-early-low-risk-deduplication`. `HEAD` is the current tip, Phase 121's own verification commit (there is
no Phase 122 commit yet).

**MILESTONE_BASE = `e0f497b9`**
**MILESTONE_HEAD = `ad1c57e0`**

## Union of Modules Touched by src/main (Re-derived, Not Trusted)

```
$ git diff --name-only e0f497b9..HEAD -- '*/src/main/*' | cut -d/ -f1 | sort -u
kettle-compiler-plugin
kettle-consumer-support
kettle-mapper
kettle-metadata-frontend
kettle-model
kettle-tasty-emitter
kettle-util
```

This raw 7-module list **includes `f06e4903`'s foreign footprint** (it is the only reason
`kettle-tasty-emitter` shows up with the heavy `emitter/{classfile,asm}` churn; the milestone's own
`Scala3TreePickler.kt` change, in `emitter/pickle/`, would have put `kettle-tasty-emitter` in this list
regardless). After excluding `f06e4903`'s own files (next section), the v0.19-attributable module set is the
same 7 modules — `f06e4903` did not add a module that wasn't already going to be here.

**For the test-side gate (which modules need a fresh before/after test run), the correct set is wider** than
this 7, because downstream-dependent modules whose own source didn't change still had their tests
re-measured by every individual phase's own gate (to catch cross-module regressions a mapper/extractor
change could cause even without editing the dependent's own files). Re-deriving the union of every phase's
own gate module list (from each phase's ROADMAP closing paragraph, all read this session):

| Module | First touched/gated by | Own `src/main` changed by v0.19? |
|---|---|---|
| `kettle-util` | Phase 114 (gated) | Yes — `FreshNames.kt` (new) |
| `kettle-model` | Phase 120 (gated) | Yes — `JvmErasure.kt`, `Scala3Tree.kt`, `KotlinDecls.kt` |
| `kettle-mapper` | Phase 115 (gated) | Yes — `FunctionMapping.kt`, `ClassDefMapping.kt`, `ModuleMapping.kt`, `CompanionSynthesis.kt` (new), `NestedClassRouting.kt` (new), `Scala3TypeMapping.kt` |
| `kettle-compiler-plugin` | Phase 114 (gated) | Yes — `IrModuleExtractor.kt` |
| `kettle-tasty-emitter` | Phase 114 (gated) | Yes — `Scala3TreePickler.kt` (v0.19's own change; `emitter/{classfile,asm}` churn is `f06e4903`, foreign) |
| `kettle-consumer` | Phase 114 (gated) | No — gated only as a downstream dependent, confirmed flat 44/0/0/0 every phase |
| `kettle-testkit` | Phase 114 (gated) | No (test-scope-only `deriveWithEvidence` addition, no `src/main`) |
| `kettle-metadata-frontend` | Phase 114 (gated) | Yes — `MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`, `ClassNames.kt` (new), `AsmAccessFlags.kt` (new), `AsmClassFacts.kt`, `ClasspathIndex.kt`, `InheritedPropertyNames.kt` |
| `kettle-consumer-support` | Phase 121 (gated, new) | Yes — `KotlinJarClassifier.kt` (comment-only) |
| `kettle-gradle-plugin` | Phase 121 (gated, new) | No — confirmed zero references to any v0.19-touched symbol; gated only because it transitively depends on `kettle-consumer-support` |

**Finding — the task's assumed 9-module set is missing one module.** `kettle-util` had a real `src/main`
addition (`FreshNames.kt`, +5 new `FreshNamesTest` cases) in Phase 114, but every phase's gate *after* 114
dropped it from its own module list (reasonable for each phase individually — Phase 114 already proved
`kettle-util`'s own change was safe, and no later phase touched `kettle-util` again, confirmed: `git log
e0f497b9..HEAD -- kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt` returns exactly one commit,
`f33c0be1`, Phase 114's own). For a **whole-milestone** closure gate, `kettle-util` must be brought back in,
since SC2 asks for "every module touched by any v0.19 phase," and `kettle-util` is touched by one. Correct
module count: **10**, not 9: `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`,
`kettle-consumer-support`, `kettle-gradle-plugin`.

`kettle-runtime` and `kettle-coroutines-runtime` (the two other `settings.gradle.kts` modules) are correctly
excluded: zero `src/main` touches anywhere in the range, and `kettle-coroutines-runtime` is explicitly
out-of-scope per `REQUIREMENTS.md` ("contains zero Kotlin source"). `kettle-sbt-plugin`/`kettle-mill-plugin`
are not Gradle subprojects at all (confirmed: absent from `settings.gradle.kts`'s `include(...)` block; they
are external build-tool project directories invoked as child processes by `kettle-gradle-plugin`'s own
functional tests) — also correctly out of scope per `REQUIREMENTS.md`.

## Scope Guard: the Whole-Range `src/main` Diff vs. the Phases' Declared Files

```
$ git diff --name-status e0f497b9..HEAD -- '*/src/main/*' | sort
```
produced 54 lines (9 added, 3 deleted, 42 modified). Subtracting every file `f06e4903` itself touched
(`git show --name-status f06e4903 -- '*/src/main/*'`, 27 files: 9 new `emitter/asm/*`, 1 new
`emitter/classfile/JvmNames.kt`, 3 deleted old `emitter/*.kt`, 14 modified `emitter/classfile/*.kt`, and
`kettle-util/src/main/kotlin/dev/kettle/util/Name.kt`) via `comm -23` on the two sorted file lists leaves
**exactly these 20 files**:

```
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt
```

This is **exactly** the union of every phase's own declared `files_modified`/production-scope-diff list,
re-assembled independently in this research from each phase's own closing `SUMMARY.md` (114-04, 115-05,
116-06, 117-04, 118-03, 119-06, 120-04, 121-05):
`FreshNames.kt`+`ClassNames.kt`+`IrModuleExtractor.kt`+`MetadataClassExtractor.kt`+`MetadataTypeMapperImpl.kt`
(114) ∪ `FunctionMapping.kt` (115) ∪ `ClassDefMapping.kt` (116) ∪ `ModuleMapping.kt` (117) ∪
`CompanionSynthesis.kt`+`NestedClassRouting.kt` (118, plus `ClassDefMapping.kt` already counted) ∪
`Scala3TreePickler.kt` (119, plus `IrModuleExtractor.kt`/`MetadataClassExtractor.kt` already counted) ∪
`Scala3Tree.kt`+`JvmErasure.kt`+`AsmAccessFlags.kt`+`AsmClassFacts.kt`+`ClasspathIndex.kt`+
`InheritedPropertyNames.kt` (120, plus 4 files already counted) ∪ `KotlinJarClassifier.kt`+`Scala3TypeMapping.kt`+
`KotlinDecls.kt` (121, plus 3 files already counted) = **20 unique files, zero more, zero fewer.**

**Finding (answers task item 4): zero discrepancy**, once `f06e4903` is named and subtracted. No file was
touched that no phase declared, and no phase's declared file is missing from the diff. The raw,
un-subtracted diff *would* show a discrepancy (the 27 extra `f06e4903` files) — that is the expected,
already-disclosed foreign-commit artifact, not an undisclosed overreach by any v0.19 phase.

Also confirmed: zero non-`src/main`/`src/test`/`.planning/` files changed anywhere in the range (`git diff
--name-only e0f497b9..HEAD | grep -v '^\.planning/' | grep -v '/src/main/' | grep -v '/src/test/'` returns
empty) — no build-script or docs drift outside the already-tracked bookkeeping files.

## Scope Guard: `emitter/{classfile,asm}` Across the Whole Range

```
$ git log --oneline e0f497b9..HEAD -- \
    'kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile' \
    'kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm'
f06e4903 refactor(kettle-tasty-emitter): migrate ASM wrapper to dev.kettle.emitter.asm, fix dispatch and descriptor bugs
```

**Exactly one commit touches this path across the whole milestone, and it is not a v0.19 phase commit.**
`f06e4903` is the concurrent peer session's already-committed migration slice, chronologically landing
between Phase 115's own work and Phase 115's own closing-gate commits, already disclosed by Phase 115's own
`SUMMARY.md` (which explicitly resolved its own `PHASE_HEAD` to `229b0ede`, one commit before `f06e4903`, to
exclude it), by `REQUIREMENTS.md`'s "Out of Scope" table (`ASM-MIGRATION-FOLLOWUP`), and by `STATE.md`'s
Phase 121 closing paragraph ("A concurrent peer session's ASM-migration/test-fixture work ... remained
untouched and unstaged throughout").

**Confidence this is behaviorally inert for the milestone's own test-count claims (HIGH, directly verified
this session):**
- Phase 115's own gate measured `kettle-tasty-emitter`=729, `kettle-compiler-plugin`=666,
  `kettle-metadata-frontend`=151 at its own `PHASE_HEAD` (`229b0ede`), **one commit before** `f06e4903`.
- `f06e4903`'s own commit message states it re-verified the identical totals post-migration: "Verified:
  kettle-tasty-emitter (729), kettle-compiler-plugin (666), and kettle-metadata-frontend (151) tests all
  pass with zero failures/errors."
- Phase 116's own gate (the next phase to run after `f06e4903` landed) measured the identical totals again
  at its own fresh `PHASE_BASE` (`0a62df7a`): 729/666/151, plus `kettle-testkit` unchanged at 371/1/0/1.
- Targeted verification run this session: diffed the exact set of `@Test`/backtick-named test methods in
  the three most heavily rewritten files (`ModuleFacadeRuntimeBackingTest.kt`, 988 changed lines;
  `ClassFileEditorTest.kt`, 444; `RuntimeBackingPassTest.kt`, 363) between `229b0ede` (pre-migration) and
  `f06e4903` (post-migration) — **zero name differences in all three files**, confirming the rewrite changed
  only internal implementation/assertions, not the observable test surface a case-list diff checks.

**Recommendation for the closing plan:** do not word SC1's evidence as a literal "`git diff` shows zero
touches under `emitter/{classfile,asm}` between `MILESTONE_BASE` and `MILESTONE_HEAD`" (that would be false
and would misrepresent a real, if foreign and harmless, finding). Word it as: "zero `src/main` touches under
`emitter/{classfile,asm}` **by any v0.19 phase commit** — the only commit in range touching that path is
`f06e4903`, a disclosed, pre-verified, net-zero-test-impact commit from the concurrent peer session's own
in-progress migration, already named in `REQUIREMENTS.md`'s Out-of-Scope table and every phase gate since
115." `GATE-EVIDENCE.md` should quote the `git log ... -- <path>` command above verbatim, not just assert
emptiness.

## Expected Case-List Diff, Module by Module (Re-derived from Committed Evidence)

Every number below is read directly from an already-committed phase `SUMMARY.md` table (114-04, 115-05,
116-06, 117-04, 118-03, 119-06, 120-04, 121-05), not assumed or carried from memory:

| Module | MILESTONE_BASE (tests/F/E/S) | MILESTONE_HEAD (tests/F/E/S) | Net delta | Source of each number |
|---|---|---|---|---|
| `kettle-util` | 0/0/0/0 | 5/0/0/0 | +5 `FreshNamesTest` (Phase 114) | 114-04-SUMMARY line 75 |
| `kettle-model` | 137/0/0/0 | 138/0/0/0 | +1 `JvmErasureTest` (Phase 120, **the one named behavior-change exception**) | 120-04-SUMMARY line 65 |
| `kettle-mapper` | 429/0/0/0 | 440/0/0/0 | +4 (115) +5 (116) +2 (117) +0 (118, pure relocation) = +11 | 115-05/116-06/117-04/118-03 SUMMARYs |
| `kettle-compiler-plugin` | 666/0/0/0 | 666/0/0/0 | +0 | flat across every phase's table (114/115/116/117/118/119/120/121) |
| `kettle-tasty-emitter` | 729/0/0/0 | 731/0/0/0 | +2 `Scala3TreePicklerTest` pins (Phase 119); `f06e4903` is net 0 internally (see above) | 114-04/115-05 (729) → 119-06 (729→731) → 120-04/121-05 (731 flat) |
| `kettle-metadata-frontend` | 145/0/0/0 | 152/0/0/0 | +6 `SplitClassNameTest` (114) +1 secondary-ctor pin (119) = +7 | 114-04-SUMMARY line 76 (145→151), 119-06-SUMMARY (151→152) |
| `kettle-consumer` | 44/0/0/0 | 44/0/0/0 | +0 | flat every phase |
| `kettle-testkit` | 371/1/0/1 | 371/1/0/1 | +0 (1 pre-existing `MultiFileFacadeFixtureTest` FAIL + its paired `ContextReuseCanaryTest` SKIP, disclosed since Phase 114) | flat every phase |
| `kettle-consumer-support` | (not gated before 121) | 29/0/0/0 | +0 (comment-only touch in 121; not touched before) | 121-05-SUMMARY line 74 |
| `kettle-gradle-plugin` | (not gated before 121) | 71/22/0/0 | +0 expected (22 pre-existing sbt/mill/scala-cli external-tool failures, `src/main` never touched by any v0.19 phase) | 121-05-SUMMARY line 75; needs a **fresh** `MILESTONE_BASE` measurement (never gated before Phase 121) to confirm the 22-failure baseline predates v0.19, not just predates Phase 121 |

**Total net new passing tests across the whole milestone: 26** (5+1+11+0+2+7+0+0+0+0), matching the
independent sum 11 (Phase 114) + 4 (115) + 5 (116) + 2 (117) + 0 (118) + 3 (119, 2+1) + 1 (120) + 0 (121) =
26.

**The ROADMAP's "one documented Phase 120 (HELPER-01) exception" is correct as the only *behavior-change*
exception** — it is the only new test tied to an actual, disclosed semantic fix (`JvmErasure.kt`'s missing
`packageName == Name("scala")` check). The other 25 new tests across Phases 114/115/116/117/119 are pure
coverage additions with zero behavior change (decomposition/dedup pins), which is the normal, expected
shape every phase's own gate already called "new, all PASS" rather than an "exception" — Phase 122's closing
plan should keep that same framing (one true behavior-change exception, the rest ordinary new-coverage
additions) rather than inventing a second "exception" category for the ordinary ones.

**Two items this research could not settle from existing evidence and recommends the closing plan measure
fresh:**
1. `kettle-gradle-plugin`'s 22-failure baseline has never been checked against `MILESTONE_BASE` directly (it
   was first gated at Phase 121, which could only compare against Phase 121's own `PHASE_BASE`). The closing
   plan's own two-worktree run will naturally produce this comparison — expect it to also show 71/22/0/0 at
   `MILESTONE_BASE`, since `kettle-gradle-plugin`'s own `src/main` was never touched by any v0.19 phase and
   the failures are external-tool-availability-driven (sbt/mill/scala-cli), not test-content-driven.
2. `kettle-util`'s `0/0/0/0` base means the module had no test source set at all before Phase 114 (not "0
   tests ran due to a build failure" — confirmed `SUCCESSFUL 7s` in 114-04-SUMMARY's own build-status
   column). A fresh `MILESTONE_BASE` worktree run should reproduce a `BUILD SUCCESSFUL` with 0 tests (no
   test task output at all, or an empty JUnit XML) rather than a build failure; if it instead fails to build,
   that is a real, new finding requiring investigation, not something to paper over.

## `src/test` Diff Sanity Check

Not individually tabulated above beyond the counts (which already account for it), but confirmed no stray
`src/test` file was touched outside the modules already named: every module whose `src/main` changed also
shows the expected, already-disclosed `src/test` pin files (`FreshNamesTest.kt`, `SplitClassNameTest.kt`,
`JvmErasureTest.kt`, two `Scala3TreePicklerTest`/`MetadataClassExtractionTest` pins, etc.) per each phase's
own `SUMMARY.md`; `kettle-testkit`'s and `kettle-consumer`'s `src/test` trees show zero diff from any v0.19
phase (their flat counts above already prove this).

## Recommended Gate Module Set & Worktree Strategy

**Module set (10, not 9):** `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`,
`kettle-consumer-support`, `kettle-gradle-plugin` — the union of every phase's own gate module list, bringing
`kettle-util` back since its own `src/main` changed in Phase 114 and SC2 asks for "every module touched by
any v0.19 phase," not just the modules the most recent phase happened to still be gating.

**Worktree strategy:** identical pattern to every phase's own closing gate, scaled to the whole range:
```
git worktree add --detach <scratch>/wt-base e0f497b9
git worktree add --detach <scratch>/wt-head ad1c57e0
```
Run each of the 10 modules' `./gradlew :MODULE:test --rerun --continue` once per tree (sequentially, not in
parallel — see cache note below), extract `classname`/`name`/status from every `build/test-results/test/
TEST-*.xml` on both sides, sort, and `diff`. Remove both worktrees afterward (`git worktree remove`,
confirmed with `git worktree list`).

This naturally and correctly handles the live concurrent-session problem the task asked about: `git worktree
add --detach DIR <sha>` materializes only committed tree state at that SHA. The ~32 currently-uncommitted
dirty files under `kettle-tasty-emitter/.../emitter/{classfile,asm}/` and elsewhere (confirmed via `git
status --porcelain` this session — a live continuation of the same migration `f06e4903` started) will not
appear in either worktree, will not be touched, staged, or confused with v0.19's own diff, and will not
affect either tree's build. This matches `kettle-gradle-build-hygiene`'s own standing rule: "When unrelated
uncommitted edits in the main tree stop a module from compiling, do not touch, stage, stash ... use the
detached worktree route."

**Cache note (from `kettle-gradle-build-hygiene`):** worktree isolation covers `build/`, `.gradle/`, and the
daemon socket, but **not** `~/.kettle/consumer-cache`, which is shared machine-wide. Grep the 10 gate
modules for `DerivedJarCache|defaultCacheRoot` before launching; if present (it was, at Phase 121's gate),
clear `~/.kettle/consumer-cache` before each tree's run and run the two trees' sequences one after another,
never in parallel, to avoid one tree's derivation satisfying a cache key the other tree then silently reuses.

**Budget:** a 10-module two-tree sequential gate is wider than any single phase's own 6-9-module gate;
budget noticeably more than the ~45-minute six-module figure the skill cites — likely 60-90+ minutes per
tree given `kettle-compiler-plugin` alone runs 12-13 minutes and `kettle-gradle-plugin`'s external-tool
suite ran 32-39 minutes in Phase 121's own gate.

## Is Phase 122 Pure Verification? (Task Item 8)

**Yes.** ROADMAP's own Phase 122 entry declares "Requirements: None new" and "Plans: TBD" with no production
or test-source work named anywhere in its Goal or Success Criteria — only a scope guard, a test re-run,
`GATE-EVIDENCE.md`/`VALIDATION.md`, and requirements/roadmap/state bookkeeping. This is the same shape as
every prior phase's own *closing* plan (e.g. 121-05, 120-04), just scoped to the whole milestone instead of
one phase — it is not a new engineering phase, has no `files_modified` production scope of its own beyond
the bookkeeping docs, and should be planned as a single plan (or perhaps two: one for the scope-guard +
test-run + `GATE-EVIDENCE.md`, one for `VALIDATION.md` + final `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`
bookkeeping — consistent with how every other phase split its closing work from its construction work,
except here there is no construction work at all).

## Validation Architecture

Per `.planning/config.json`, `workflow.nyquist_validation` is `true` (present, not `false`), so this section
is included per the template's instruction — but its content is minimal by design, mirroring Phase 121's own
"None — existing infrastructure covers all phase requirements" framing, because Phase 122 adds no new
production code and no new requirement IDs.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle `test` task, per module (10 modules; no new framework/config needed) |
| Config file | Each module's own `build.gradle.kts` (unchanged by this phase) |
| Quick run command | `./gradlew :MODULE:test --tests '<ClassName>' --rerun` (not expected to be needed — no new test classes) |
| Full suite command | `./gradlew :MODULE:test --rerun --continue` per module, both worktrees |

### Phase Requirements → Test Map
Not applicable in the usual per-requirement-ID sense: Phase 122 owns no requirement IDs of its own. Its
"test" is the whole-milestone before/after case-list diff itself, which **is** the verification artifact
(`GATE-EVIDENCE.md`), not a conventional unit/integration test exercising new behavior.

### Sampling Rate
- **Per task commit:** none expected — this phase's own commits are bookkeeping/evidence docs, not code.
- **Per wave/phase gate:** the full 10-module, two-worktree before/after run described above — this *is*
  the phase gate, run once, at the end.

### Wave 0 Gaps
None — existing test infrastructure (10 modules' own existing JUnit suites, already exercised individually
by Phases 114-121's own gates) fully covers what Phase 122 needs to re-measure. No new test file, fixture,
or framework install is required.

## Open Questions

1. **Does Phase 122's closing plan also need to produce a `v0.19-MILESTONE-AUDIT.md` and perform milestone
   archival (moving `REQUIREMENTS.md`/`ROADMAP.md` sections to `.planning/milestones/v0.19-*.md`, updating
   `PROJECT.md`/`MILESTONES.md`, tagging `v0.19`)?**
   - What we know: every prior shipped milestone (v0.1 through v0.18) has its own `vX.Y-MILESTONE-AUDIT.md`
     and archived `vX.Y-ROADMAP.md`/`vX.Y-REQUIREMENTS.md` files, per `ROADMAP.md`'s own Milestones section.
     The `kettle-gsd-phase-workflow` skill says to run `/gsd:audit-milestone` before archival and to do the
     archival itself by hand (never `gsd-tools milestone complete`).
   - What's unclear: Phase 122's own ROADMAP Success Criteria (SC1-SC4) do not literally mention a milestone
     audit file or archival — they only name `GATE-EVIDENCE.md`/`VALIDATION.md` and
     requirements/roadmap/state bookkeeping "reflecting the milestone's final, closed state."
   - Recommendation: treat Phase 122's own closing plan as satisfying its own 4 literal SCs only (scope
     guard, test re-run, evidence files, requirements/roadmap/state ticks marking Phase 122 itself and the
     milestone as complete/shipped). Treat `/gsd:audit-milestone` + archival as the **separate**, standard
     next step after Phase 122 closes — consistent with how no other milestone's *last numbered phase*
     bundled its own audit+archival into its own Success Criteria either; audit and archival are triggered
     by the milestone closing, not by one phase's SC list.

2. **Should the closing plan's `GATE-EVIDENCE.md` explicitly name and quote the `f06e4903` finding, or treat
   it as implicitly covered by the per-phase disclosures already in `STATE.md`/`REQUIREMENTS.md`?**
   - What we know: every phase since 115 has already disclosed the concurrent migration in its own
     SUMMARY/VALIDATION, and `STATE.md`'s Phase 121 paragraph already names it. Hiding it from the
     whole-milestone `GATE-EVIDENCE.md` would be the first time a scope-guard document covering this exact
     commit doesn't mention it, even though (unlike every prior phase) this phase's own commit range cannot
     avoid including it.
   - Recommendation: `GATE-EVIDENCE.md` must name `f06e4903` explicitly and quote the `git log -- <path>`
     command from this research verbatim, exactly because this is the one phase whose own range cannot
     exclude it by choosing a different `PHASE_HEAD` (there is no later point to move to that would still
     represent "the milestone's own end state").

3. **The `kettle-mill-plugin`/`kettle-sbt-plugin` 22 external-tool failures in `kettle-gradle-plugin`'s own
   suite — should Phase 122's gate treat a *change* in count (not just presence) as a red flag?**
   - What we know: these are driven by whether `sbt`/`mill`/`scala-cli` binaries are even installed/working
     in the execution environment, not by any v0.19 code change (confirmed zero `kettle-gradle-plugin`
     `src/main` diff in the whole range).
   - What's unclear: whether the actual Phase 122 execution environment matches Phase 121's execution
     environment closely enough that the exact same 22 failures reproduce (vs. e.g. a different count due to
     a since-changed local tool installation, unrelated to this repo).
   - Recommendation: if the fresh gate shows a *different* failure count in `kettle-gradle-plugin` (not just
     presence of *some* failures), treat that as a genuinely new finding worth investigating before closing,
     not as "the usual pre-existing cluster" — per `kettle-gradle-build-hygiene`'s own standing rule to
     "reproduce a representative failure on the base worktree before saying so," which for a whole-milestone
     gate means reproducing it at `MILESTONE_BASE`, a comparison that has literally never been run before.

## Sources

### Primary (HIGH confidence — all commands run directly against this repo this session)
- `git log`, `git show --stat`, `git diff --name-status`, `git merge-base --is-ancestor`, `git rev-list
  --count` against `/Users/bartlomiejkozak/IdeaProjects/kettle` — every SHA, file list, and count in this
  document is a direct, reproducible command output, quoted above.
- `.planning/ROADMAP.md` (full v0.19 section, Phases 114-122, read in full this session)
- `.planning/REQUIREMENTS.md` (read in full this session)
- `.planning/STATE.md` Current Position section (lines 3284-3403, read this session)
- `.planning/phases/{114,115,116,117,118,119,120,121}-*/*-0{4,5,6}-SUMMARY.md` (per-module test-count tables
  grepped and read directly this session)
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` and `.claude/skills/kettle-gsd-phase-workflow/
  SKILL.md` (read in full this session)
- `settings.gradle.kts` and `kettle-gradle-plugin/build.gradle.kts` (confirming the real module list and the
  external sbt/mill project wiring)

### Secondary / Tertiary
None used — this research deliberately avoided any claim not directly re-derivable from a command run this
session or a file read this session, per the task's own instruction to avoid "an assumption carried over
from memory of prior phases."

## Metadata

**Confidence breakdown:**
- MILESTONE_BASE/HEAD identification: HIGH — directly verified ancestry and commit metadata.
- Module union and scope-guard diff: HIGH — directly re-derived from `git diff`/`git log`, cross-checked
  against every phase's own declared file list with zero discrepancy after the one named foreign-commit
  subtraction.
- `f06e4903`'s test-count/name neutrality: HIGH — cross-checked via three independent sources (the
  commit's own stated verification, the bracketing phases' own measured totals, and this session's own
  targeted method-name diff on its three most heavily rewritten files) but not a full fresh Gradle run
  across every file it touched — the closing plan's own fresh run is the final, authoritative confirmation.
- Expected per-module test-count table: HIGH for 8 of 10 modules (directly read from committed evidence);
  MEDIUM for `kettle-gradle-plugin`'s `MILESTONE_BASE` figure specifically (never previously measured,
  reasoned by inference from zero `src/main` touch, not directly observed at that SHA).
- Requirements traceability: HIGH — read directly from the current `REQUIREMENTS.md`.

**Research date:** 2026-11-05
**Valid until:** This research is tied to the exact commit range `e0f497b9..ad1c57e0` and the exact
uncommitted working-tree state observed at research time. It goes stale the moment any new commit lands on
`master` (including a further slice of the concurrent ASM migration) or the moment the ~32-file uncommitted
working-tree state changes. Phase 122's closing plan should re-run `git log -1 HEAD` and `git status
--porcelain | wc -l` immediately before executing the gate and re-verify both still match this document's
figures (`ad1c57e0`, and the specific 32-file dirty set); if either has moved, re-derive the affected
sections rather than trusting this document's numbers verbatim.
