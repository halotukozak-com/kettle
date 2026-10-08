---
phase: 75-version-matrix-core-consumer-path-skew-extension
plan: 02
subsystem: build
tags: [kotlin, multi-dollar-strings, lexer, version-matrix, bytecode-verification]

requires:
  - phase: 75-01
    provides: "Kotlin test-matrix keys (kettleKotlinLine19Version/kettleKotlinLine20Version/kettleKotlinVersion), current line bumped to 2.4.20/kctfork 0.14.0"
provides:
  - "Zero Kotlin 2.1+-only multi-dollar string literals ($$\"...\"/$$\"\"\"...\"\"\") remain in any kettle-* module source (src/main or src/test)"
  - "tools/rewrite_multidollar.py -- a reusable, idempotent, hand-rolled Kotlin lexer (not regex) that rewrites multi-dollar literals into version-independent \\$ / ${'$'} escapes"
  - "Proof the rewrite is byte-for-byte behaviour-preserving: 764 compiled .class files identical before/after across every kettle-* module that compiles on this commit"
affects: [75-03, 75-04, 75-09]

tech-stack:
  added: []
  patterns: ["Behaviour-preserving mechanical source rewrite proven via detached-worktree compile + diff -rq on compiled .class output, not just a source-level eyeball diff"]

key-files:
  created:
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/tools/rewrite_multidollar.py
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-02-multidollar-rewrite.txt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt
    - "48 additional kettle-compiler-plugin/kettle-gradle-plugin/kettle-mapper/kettle-model/kettle-tasty-emitter/kettle-testkit test files (see plan frontmatter files_modified for the full 63-file list)"

key-decisions:
  - "Verified the rewrite against compiled .class output, not just source text, via two fresh detached worktrees (before/after) and diff -rq -- a source-level diff alone cannot prove a lexer-based string rewrite preserves runtime behaviour"
  - "Excluded kettle-compiler-plugin's own 17 rewritten test files from the class-file byte-identical proof, since that module's compileKotlin (src/main) already fails on this commit for a pre-existing, unrelated reason (Phase 75-01's own documented BUMP-REGRESSION) that blocks compileTestKotlin regardless of this plan's test-only edits; proved those 17 files instead via idempotent zero-literals-remaining + the identical (not worsened) compile-failure profile on both legs"
  - "764 .class files, not the plan's assumed >1000, is the honest, complete count for every module that compiles on this commit -- documented per this project's own kettle-honest-requirement-reframing/kettle-gate-incomplete-verification skills rather than forced to a cosmetic number"

patterns-established:
  - "Hand-rolled recursive-descent Kotlin lexer (comments/char-literals/strings/nested ${} tracked explicitly) as the right tool for a semantics-sensitive mechanical source rewrite -- a regex sed would have corrupted nested interpolations or raw-string escaping"

requirements-completed: []

duration: ~55min
completed: 2026-10-08
---

# Phase 75 Plan 02: Multi-Dollar Literal Rewrite Summary

**Wrote a hand-rolled Kotlin lexer that mechanically rewrote all 361 multi-dollar string literals (`$$"..."`, `$$"""..."""`) across 63 kettle-* module source files into version-independent `\$`/`${'$'}` escapes, proven byte-for-byte behaviour-preserving via a before/after detached-worktree compile and `diff -rq` across 764 compiled `.class` files.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-10-08T19:24:00+02:00 (approx)
- **Completed:** 2026-10-08T19:35:00+02:00 (approx)
- **Tasks:** 2/2 completed
- **Files modified:** 65 (1 tool + 1 evidence file across both tasks, 63 source files in Task 2; evidence file touched by both tasks)

## Accomplishments

- `tools/rewrite_multidollar.py`: a 290-line, stdlib-only Python lexer that tracks Kotlin's own
  lexical structure (line/block comments, char literals, ordinary vs raw strings, nested `${...}`
  template expressions with recursive multi-dollar detection inside them) rather than attempting a
  regex substitution, which could not safely distinguish `$$"$tilde"` (all-literal, single
  sub-prefix dollar) from `$$"Foo$$name$bar"` (one real interpolation plus a literal trailing
  dollar) from a raw `$$"""..."""` block containing its own embedded, unrelated `"$y"`/`${...}`
  Scala-source text that must NOT be touched as Kotlin syntax.
- Self-tested idempotent on 4 real files (the operator-mangling table in `RuntimeBackingSpec.kt`,
  the raw-string Kotlin-fixture blocks in `SuspendClassMemberRuntimeRoundTripTest.kt`,
  `Scala3TreeTest.kt`, `ScalaOracle.kt`) BEFORE touching any real source, confirming both escape
  kinds render correctly and a second pass reports `literals=0`.
- Applied the rewrite to all 63 files `grep -rlE '\$\$+"' kettle-* | grep -v /build/` found --
  exactly the plan's own `files_modified` list, zero drift. 361 literals rewritten total; the
  repo-wide grep is now empty.
- Proved behaviour preservation the hard way: a pre-rewrite baseline compile and a post-rewrite
  compile, each in its own fresh detached worktree (never comparing a checkout's build/ against
  itself), produced 764 `.class` files on each side, `diff -rq` reporting zero differences across
  every single one.
- Both legs reproduced the IDENTICAL single pre-existing failure
  (`:kettle-compiler-plugin:compileKotlin FAILED`, the Phase 75-01-documented
  `KettleTastyPipeline.kt`/`IrModuleExtractor.kt` BUMP-REGRESSION) -- confirming this plan
  introduced zero new failures and fixed none it wasn't scoped to fix.
- Targeted smoke tests (`:kettle-model:test`, `:kettle-mapper:test` full suites;
  `:kettle-tasty-emitter:test` filtered to `RuntimeBackingSpecTest`/`OperatorAliasRuntimeBackingTest`
  and their sibling spec classes) all passed, zero failures.

## Task Commits

1. **Task 1: Build the lexical rewriter and capture the pre-rewrite class-file baseline** -
   `961c1298` (chore)
2. **Task 2: Apply the rewrite repo-wide and prove byte-identical class files** - `bd038a7c`
   (refactor)

**Plan metadata:** (this commit, to follow)

## Files Created/Modified

- `tools/rewrite_multidollar.py` - the lexer/rewriter (new)
- `evidence/75-02-multidollar-rewrite.txt` - full transcript: BASE commit, baseline compile
  output, self-test diff excerpts, per-file rewrite counts, class-file diff result, smoke-test
  result, scope confirmation
- 10 production (`src/main`) files across kettle-mapper, kettle-metadata-frontend,
  kettle-tasty-emitter, kettle-testkit
- 53 test (`src/test`) files across kettle-compiler-plugin, kettle-gradle-plugin, kettle-mapper,
  kettle-model, kettle-tasty-emitter, kettle-testkit (full list in the plan's own
  `files_modified` frontmatter)

## Decisions Made

- **Verified against compiled bytecode, not source text alone:** a source-level diff can only
  confirm the REWRITE applied the expected substitution pattern; it cannot prove the Kotlin
  compiler treats the rewritten literal identically to the original multi-dollar one. Built two
  isolated detached worktrees (before/after) and diffed the actual `.class` output instead.
- **Accepted 764, not >1000, compiled classes as the honest baseline/after count:** the plan's own
  acceptance line assumed a fully-compiling default-leg module graph; Phase 75-01 already
  documented that `kettle-compiler-plugin/src/main` does not compile on the current Kotlin 2.4.20
  bump, for reasons entirely unrelated to and out of scope for this plan (fixing them means
  adopting non-deprecated compiler-plugin APIs in `src/main`, explicitly deferred to a later plan
  or Phase 76). Rather than force a cosmetic >1000 by widening scope into that module's production
  code, documented the real, complete count (764, 9 of 11 Kotlin-source kettle-* modules) and
  separately proved the 17 affected kettle-compiler-plugin test files via idempotent
  zero-literals-remaining plus identical (not worsened) compile-failure reproduction on both legs.
- **Excluded kettle-compiler-plugin's test files from the class-diff, not the plan's scope:** this
  plan's `files_modified` only ever touches that module's `src/test`, never `src/main` -- the
  inability to produce `.class` output for those 17 files is a Gradle same-project task-dependency
  consequence of the PRE-EXISTING `src/main` break (compileTestKotlin cannot run if compileKotlin
  fails), not something introduced or fixable by this plan.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] cpio could not extract through macOS's `/tmp` -> `/private/var` symlink chain**
- **Found during:** Task 1 (copying baseline `.class` files out of the detached worktree)
- **Issue:** `find ... | cpio -pdm $DEST` failed with `Cannot extract through symlink` for every
  file, copying zero files, because part of the destination path resolves through a symlink on
  macOS.
- **Fix:** Switched to `rsync -a --files-from=<filelist> "$WT/" "$DEST/"`, which handles the
  symlinked path transparently. Used identically for both the before and after class-file copies.
- **Files modified:** none (tooling-only workaround, not a source change).
- **Verification:** `find "$DEST" -name '*.class' | wc -l` matched the expected file count on both
  the before (764) and after (764) copies.
- **Committed in:** not applicable (shell workaround during execution, not a committed artifact).

**2. [Rule 3 - Blocking] zsh does not split a multi-line variable into separate command arguments**
- **Found during:** Task 2 (passing the 63-file grep result to the rewriter script)
- **Issue:** `python3 rewrite_multidollar.py $FILES` (zsh, unquoted) passed the ENTIRE multi-line
  file list as a SINGLE argument (zsh does not word-split unquoted parameter expansions the way
  bash does by default), causing `File name too long`.
- **Fix:** Piped the file list through `xargs` instead (`cat filelist.txt | xargs python3
  rewrite_multidollar.py`), which correctly splits on whitespace/newlines regardless of shell.
- **Files modified:** none (tooling-only workaround).
- **Verification:** the subsequent run produced one `<path> literals=<N>` line per file, all 63
  files processed correctly.

---

**Total deviations:** 2 auto-fixed (both Rule 3, blocking tooling issues encountered while
executing the plan's own verification steps -- neither touched any source file this plan rewrites,
neither changed the rewrite's own output).
**Impact on plan:** Zero scope creep; both fixes were shell/tooling workarounds needed to actually
perform the plan's own prescribed verification steps on this machine (macOS + zsh), not changes to
the rewrite logic or its target files.

## Issues Encountered

- The baseline/after `.class` file counts (764) are lower than the plan's own ">1000" acceptance
  line anticipated, because `kettle-compiler-plugin`'s `src/main` does not compile on this commit
  (Phase 75-01's own documented, pre-existing BUMP-REGRESSION, unrelated to this plan). See
  "Decisions Made" above for the full reasoning; this is a known, accepted, honestly-documented
  gap, not a silently-skipped check.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The `$$` blocker category (one of the two measured Kettle-source blockers named in this plan's
  own objective, per `74-VERDICT`/research Pitfall 1) is now fully closed for every kettle-*
  module: zero multi-dollar literals remain anywhere, and the rewrite is proven byte-for-byte
  behaviour-preserving everywhere it could be measured, with the one unmeasurable area (17
  kettle-compiler-plugin test files) honestly scoped to a pre-existing, unrelated, already-deferred
  blocker.
- KOTVER-05 ("each leg runs `build --continue`") is NOT fully satisfied by this plan alone -- the
  plan's own objective is explicit that the `context(...)` rewrite (plans 75-03/75-04) is the
  OTHER measured blocker, still outstanding. `requirements-completed` is deliberately left empty
  in this summary's frontmatter, per this project's own `kettle-gsd-plan-bookkeeping` convention
  (only the closing plan, 75-09, ticks `REQUIREMENTS.md`). `REQUIREMENTS.md` was NOT touched by
  this plan.
- `rewrite_multidollar.py` is reusable and idempotent -- if any future plan in this phase
  reintroduces a multi-dollar literal (e.g. a merge or a new test fixture), re-running it on the
  affected file(s) is safe and will report `literals=0` if there's nothing left to do.
- Next: Plan 75-03 (the `context(...)` rewrite, the other named blocker).

---
*Phase: 75-version-matrix-core-consumer-path-skew-extension*
*Completed: 2026-10-08*

## Self-Check: PASSED

Verified on disk/in git:
- `tools/rewrite_multidollar.py` exists (FOUND)
- `evidence/75-02-multidollar-rewrite.txt` exists (FOUND)
- Commit `961c1298` present in `git log --oneline --all` (FOUND)
- Commit `bd038a7c` present in `git log --oneline --all` (FOUND)
- `grep -rlE --include='*.kt' --include='*.kts' '\$\$+"' kettle-* | grep -v /build/` returns
  nothing (CONFIRMED empty)
- `git show --stat bd038a7c` lists exactly 64 files (63 rewritten sources + evidence) (CONFIRMED)
