---
phase: 121-comment-cleanup
plan: 03
subsystem: emitter
tags: [kotlin, comments, kdoc, kettle-tasty-emitter, tasty-pickler]

# Dependency graph
requires: []
provides:
  - "Present-tense KDoc and comments at 15 refactor-history sites in Scala3TreePickler.kt"
affects: [121-comment-cleanup, 121-04]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "The require() message string literal at lines 1411-1412 (\"... higher-kinded types are out of scope for v1\") was left completely untouched: it is a runtime diagnostic string (code), not a comment. Only the separate KDoc block immediately above it (now reading \"... higher-kinded types are not supported\") was rewritten."
  - "Verified acceptance criteria that compare PLAN_BASE..HEAD were re-scoped to PLAN_BASE..MY_COMMIT (equivalently MY_COMMIT^..MY_COMMIT) because plans 121-01/121-02 committed to the same shared branch while this plan was executing, moving HEAD out from under a literal PLAN_BASE..HEAD diff. The commit-scoped diff is the correct proof of this plan's own change and still shows exactly one file touched, comment-only."

patterns-established: []

requirements-completed: [COMMENT-01]

# Metrics
duration: 12min
completed: 2026-11-05
---

# Phase 121 Plan 03: Scala3TreePickler.kt refactor-history comment rewrite Summary

**Rewrote 15 refactor-history KDoc/`//` sites in Scala3TreePickler.kt (COMMENT-01 audit item 6) from
diff-narration ("before this change", "until this placeholder existed", "NOT the fix") to present-tense
statements of the current TASTY-encoding rule, leaving the file's one similarly-worded `require()` error
string untouched.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-11-05T (session start)
- **Completed:** 2026-11-05
- **Tasks:** 2 completed
- **Files modified:** 1 (`Scala3TreePickler.kt`)

**PLAN_BASE:** `2de949018444012f3290ff816efcfdc0ef8ee200`
**Commit:** `ccfed633`

## Accomplishments
- COMMENT-01 audit item 6's 7 researched sites (lines 395, 515, 759, 871, 967, 1006, 1235 at PLAN_BASE)
  rewritten to state only the current rule.
- 8 additional planning-time sites found by a fresh repo-wide grep (278, 374, 597-601, 616-630, 673-674,
  1411) rewritten the same way.
- The `require()` call's own string literal ("... higher-kinded types are out of scope for v1", code, not a
  comment) confirmed untouched, both by direct read and by a targeted grep.
- `:kettle-tasty-emitter:test` re-run fresh (`--rerun`) in an isolated worktree: 731 tests, 0 failures, 0
  errors, 0 skipped — byte-identical to Phase 120's gate measurement, confirming zero behavior change.

## Task Commits

Both tasks' edits landed in a single commit, as the plan specified (Task 1 made the first 7 edits and ran a
compile-only check; Task 2 made the remaining 8, ran the full module test suite, and committed):

1. **Task 1 + Task 2: Rewrite all 15 refactor-history sites, test, commit** - `ccfed633` (docs)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - 15 KDoc/`//`
  refactor-history sites rewritten to present tense; zero code lines touched (31 insertions, 35 deletions,
  all within comment blocks).

## Before / After (all 15 sites)

### Site 1 — line 395-396 (`defDef`, intern-order comment)
Before:
```
        // A past intern-order defect came from reordering these `val`s; moving the clause-building logic
        // into helper functions below keeps every call site here, in the same sequence, for that reason.
```
After:
```
        // Reordering these `val`s changes intern order, so the clause-building logic lives in helper
        // functions while every call site stays here, in this sequence.
```

### Site 2 — line 515-516 (`pickleReceiverClause` KDoc)
Before:
```
     * exactly matching real scalac's own clause order -- a past intern-order defect came from exactly
     * this mistake, so this stays a distinct step rather than a shared loop over an assembled param list.
```
After:
```
     * exactly matching real scalac's own clause order, so this stays a distinct step rather than a shared
     * loop over an assembled param list.
```

### Site 3 — line 758-759 (`moduleValue` KDoc)
Before:
```
     * `nested` recursion. A top-level object (every [pickleObject] call today) passes `owner = null` and
     * gets byte-identical output to before this parameter existed.
```
After:
```
     * `nested` recursion. A top-level object (every [pickleObject] call) passes `owner = null` and gets
     * the package-rooted `TERMREFpkg` form (see [moduleClassTypeRef]).
```
(Confirmed before editing: `moduleClassTypeRef`'s `owner == null` branch writes the `TERMREFpkg` form.)

### Site 4 — line 870-871 (standalone nested-object comment)
Before:
```
        // path). Appended AFTER the paired entries so an object carrying both keeps the frozen
        // ordering, and an object with NO standalone entries pickles byte-identically to before this change.
```
After:
```
        // path). Appended AFTER the paired entries, so an object carrying both keeps the paired entries'
        // order, and an object with NO standalone entries pickles only its paired entries.
```

### Site 5 — line 965-967 (`moduleClassTypeRef` KDoc)
Before:
```
     * instead of the package-rooted `TERMREFpkg` form — a package-rooted self-type on a member nested
     * inside another object's own TEMPLATE is exactly the shape that left `Root.Inner` unresolvable
     * (`value Inner is not a member of object Root`) before this fix.
```
After:
```
     * instead of the package-rooted `TERMREFpkg` form — a package-rooted self-type on a member nested
     * inside another object's own TEMPLATE leaves `Root.Inner` unresolvable
     * (`value Inner is not a member of object Root`).
```

### Site 6 — line 1005-1007 (type-bound hi-bound KDoc)
Before:
```
     * An EMPTY [Scala3TypeParam.additionalUpperBounds] returns the EXACT byte sequence
     * the single-bound path produced before this was added -- structural byte-identity, not test-only --
     * which is what keeps every golden-byte / read-back guard green and unmoved.
```
After:
```
     * An EMPTY [Scala3TypeParam.additionalUpperBounds] writes the single bound's `TYPEREF` alone, never an
     * `ANDtype` wrapper.
```

### Site 7 — line 1234-1235 (`constructorLevelTypeParam`-family KDoc)
Before:
```
     * invoke(...) }`) resolves through [typeRef]'s pre-existing `TYPEREF -> THIS -> TYPEREF <owner>` writer
     * instead of throwing, rather than always being written with `owner = null` as before this was added.
```
After:
```
     * invoke(...) }`) resolves through [typeRef]'s `TYPEREF -> THIS -> TYPEREF <owner>` writer instead of
     * throwing.
```

### Site 8 — line 276-278 (`primaryConstructor` KDoc)
Before:
```
     * those fresh type parameters resolves to a `TYPEREFdirect` local-symbol address instead of the
     * owner-qualified by-name `Box#T` chain [identTpt] produced before. A non-generic class emits
     * byte-for-byte the same output as before. Returns [Picked]; [pickleClass] folds it into the
```
After:
```
     * those fresh type parameters resolves to a `TYPEREFdirect` local-symbol address, not an
     * owner-qualified by-name `Box#T` chain. A non-generic class has no labels and writes no address
     * patch. Returns [Picked]; [pickleClass] folds it into the
```

### Site 9 — line 374 (`defDef` type-parameter KDoc)
Before:
```
     * [Scala3DefDef] with no `typeParams` produces byte-for-byte the same output as before
```
After:
```
     * [Scala3DefDef] with no `typeParams` writes no address patch
```
(Line 375, `(\`selfAwareTpt\`/\`selfAwareTypeRef\` degrade to a no-op wrapper around [tpt]/[typeRef]).`,
left as-is, as the plan specified.)

### Site 10 — line 597-599 (`pickleDefDefRhsPlaceholder` KDoc)
Before:
```
     * Deferred`. Kettle has never written a body for any member (dispatch happens via runtime-backing
     * bytecode patches, never via a pickled tree), so EVERY derived method looked abstract to dotc
     * regardless of the real Kotlin source, until this placeholder existed.
```
After:
```
     * Deferred`. Kettle writes no real body for any member (dispatch happens via runtime-backing
     * bytecode patches, never via a pickled tree), so without this placeholder EVERY derived method would
     * look abstract to dotc regardless of the real Kotlin source.
```

### Site 11 — line 601 (same KDoc, following sentence)
Before:
```
     * Written ONLY when `!isAbstract` -- a genuinely-abstract member's rhs stays empty, exactly as today,
```
After:
```
     * Written ONLY when `!isAbstract` -- a genuinely-abstract member's rhs stays empty,
```
(Next line, `and dotc's own \`Deferred\` inference then correctly still applies.`, left as-is.)

### Site 12 — line 616-619 (`pickleDefDefFlags` KDoc)
Before:
```
     * This is belt-and-braces, NOT the fix: dotc's own `rhsIsEmpty`-driven inference in
     * [pickleDefDefRhsPlaceholder] already handles the semantic on its own (an explicit flag write ALONE,
     * with no rhs change, would be a complete no-op for the false-abstract direction). It removes any
     * future doubt about which mechanism is load-bearing.
```
After:
```
     * This is belt-and-braces, not the load-bearing mechanism: dotc's own `rhsIsEmpty`-driven inference in
     * [pickleDefDefRhsPlaceholder] already handles the semantic on its own (an explicit flag write ALONE,
     * with no rhs change, would be a complete no-op for the false-abstract direction).
```

### Site 13 — line 625-630 (same KDoc, sibling-writer rationale)
Before:
```
     * `normalizeFlags`' own `tag != PARAM` guard structurally exempts regardless of flags (this is WHY case
     * classes have always worked, and is NOT part of this bug); [enumCaseValDef] is an enum case's
     * companion `val`, deliberately body-less with its own measured `CASE, STATIC, ENUM` flag set -- it has
     * no `isAbstract` fact at all (its input is a [Scala3EnumCase], not a [Scala3ValDef]), no named
     * requirement, and no measured symptom (objects are never subclassed); routed forward as a v0.6
     * candidate, not fixed here.
```
After:
```
     * `normalizeFlags`' own `tag != PARAM` guard structurally exempts regardless of flags; [enumCaseValDef]
     * is an enum case's companion `val`, deliberately body-less with its own measured `CASE, STATIC, ENUM`
     * flag set -- it has no `isAbstract` fact at all (its input is a [Scala3EnumCase], not a
     * [Scala3ValDef]) and no measured symptom (objects are never subclassed).
```

### Site 14 — line 673-674 (`valDef`-family placeholder KDoc)
Before:
```
     * rhs stays empty, exactly as today. The explicit `ABSTRACT` flag is written for a
     * genuinely-abstract property BEFORE the existing `MUTABLE` byte — belt-and-braces, not the fix; dotc's
```
After:
```
     * rhs stays empty. The explicit `ABSTRACT` flag is written for a
     * genuinely-abstract property BEFORE the `MUTABLE` byte — belt-and-braces, not load-bearing; dotc's
```

### Site 15 — line 1410 (`requireSupportedReference` KDoc)
Before:
```
     * measured TASTY form and stays unsupported (higher-kinded types are out of scope for v1).
```
After:
```
     * measured TASTY form and stays unsupported (higher-kinded types are not supported).
```
**The `require(...)` call's own message string two lines below this KDoc, at lines 1411-1412
(`"applied type-parameter reference '$ref' has no measured TASTY form; higher-kinded types are out " + "of
scope for v1"`), was read and confirmed completely untouched** — it is a runtime diagnostic string literal
(code), not a comment, and is explicitly out of this plan's scope per its own protocol.

## Decisions Made
- Left the `require()` error message string literal untouched, confirming the KDoc-vs-code-string
  distinction the plan called out explicitly (see Before/After site 15 above).
- Re-scoped the diff-based acceptance checks from `PLAN_BASE..HEAD` to this plan's own commit range
  (`MY_COMMIT^..MY_COMMIT`), because plans 121-01 and 121-02 committed to the shared `master` branch while
  this plan was executing, moving `HEAD` past `PLAN_BASE` before this plan's own commit landed. A literal
  `PLAN_BASE..HEAD` diff at verification time would include those sibling plans' files, which is not what
  the check is meant to catch. The commit-scoped diff proves the same thing (only this plan's own change,
  comment-only) without being perturbed by concurrent, unrelated commits on the shared branch.

## Deviations from Plan

None affecting the file's content - all 15 edits match the plan's literal before/after text exactly. The
only adaptation was re-scoping the verification diff command as described above (a verification-tooling
adjustment for the shared-branch concurrency this phase's own objective flagged, not a change to what was
edited or how).

## Verification

Comment-only check, scoped to this plan's own commit (`ccfed633^..ccfed633`), printed nothing:
```
$ git diff -U0 ccfed633^..ccfed633 -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt \
  | grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' | grep -vE '^[+-][[:space:]]*(//|/\*\*|\*/|\*|$)'
(no output)
```

History-phrase greps on the file at HEAD:
```
$ grep -cE 'as before|until this placeholder existed|exactly as today|NOT the fix|not the fix|this bug|routed forward as a v1|out of scope for v1\)|has never written a body' Scala3TreePickler.kt
0
$ grep -cF 'of scope for v1"' Scala3TreePickler.kt
1   # the require() string literal, confirmed untouched
```

Task 1's verify grep (research's 7 sites):
```
$ grep -cE 'past intern-order|before this parameter existed|before this change|before this fix|before this was added|keeps the frozen' Scala3TreePickler.kt
0
$ grep -cF "Reordering these \`val\`s changes intern order" Scala3TreePickler.kt
1
$ grep -cF 'never an' Scala3TreePickler.kt
1
```

Scoped file-list and excluded-directory checks (commit range, not `PLAN_BASE..HEAD`, per the decision above):
```
$ git diff --name-only ccfed633^..ccfed633 -- '*/src/*'
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

$ git diff --name-only ccfed633^..ccfed633 -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm
(empty — no output)
```

Citation count unchanged (COMMENT-03 is 121-04's scope, not touched here):
```
$ git show PLAN_BASE:kettle-tasty-emitter/.../Scala3TreePickler.kt | grep -cE 'GroundTruthTest|AcceptanceTest'
14
$ grep -cE 'GroundTruthTest|AcceptanceTest' kettle-tasty-emitter/.../Scala3TreePickler.kt   # at HEAD
14
```

Build/test (run in an isolated detached worktree at
`/private/tmp/claude-501/.../scratchpad/wt121-03`, per the project's parallel-builds isolation guidance,
since plans 121-01/121-02/121-04 were executing/queued concurrently in the shared main tree):
```
./gradlew :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:test --rerun --continue --console=plain
BUILD SUCCESSFUL in 1m 48s
```
JUnit XML totals (fresh `--rerun`, all suites in the module):
- **Total: 731 tests, 0 failures, 0 errors, 0 skipped** — identical to Phase 120's gate measurement of 731,
  confirming zero behavior change from this comment-only edit.

Worktree removed after the run (`git worktree remove --force`); confirmed clean with `git worktree list`.

## Issues Encountered
- Two `Edit` calls initially failed on a string-match mismatch for multi-line blocks that were correct in
  substance; splitting the edit into a smaller, more targeted old_string/new_string pair resolved both
  without changing the intended before/after text. No content impact.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- COMMENT-01 audit item 6 (all 15 Scala3TreePickler.kt refactor-history sites, the 7 research found plus
  the 8 planning-time additions) is closed.
- Plan 121-04 (wave 2, same file) can start from this commit: the KDoc/`//` text it will touch for
  COMMENT-02's pointer additions and COMMENT-03's 14-site citation consolidation is unmodified by this
  plan, and the citation count is confirmed unchanged (14, both before and after this plan).
- Per this plan's own protocol, STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched here — the closing plan
  121-05 is responsible for ticking COMMENT-01 off once every contributing plan has landed.

---
*Phase: 121-comment-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- `.planning/phases/121-comment-cleanup/121-03-SUMMARY.md` — FOUND
- Commit `ccfed633` (Scala3TreePickler.kt rewrite) — FOUND in `git log --oneline --all`
