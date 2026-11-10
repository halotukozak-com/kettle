---
phase: 126-callback-hell-reduction
plan: 01
subsystem: testing
tags: [kotlin, asm, refactoring, kettle-testkit]

# Dependency graph
requires: []
provides:
  - "ClassFileFacts.readAll flattened to a single expression over classFilesUnder (no buildMap/use/forEach stack)"
  - "ClassFileFacts.referencesFrom's double anonymous-visitor nesting replaced by a named private MemberRefMethodVisitor"
  - "classFilesUnder(rootDir) helper shared by readAll and referencesFrom (removes a duplicated .class-filter predicate)"
affects: [126-05-callback-hell-reduction-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Named private visitor class constructed from an anonymous ClassVisitor override, taking the buildSet receiver as a constructor-injected MutableSet sink (mirrors kettle-tasty-emitter's CapturingMethodVisitor shape)"

key-files:
  created: []
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt

key-decisions:
  - "Kept raw org.objectweb.asm imports; did not pull in dev.kettle.emitter.asm.* since kettle-testkit's main source set has no dependency on kettle-tasty-emitter"
  - "classFilesUnder is reused by both readAll and referencesFrom, removing the duplicated Files.isRegularFile/.class filter predicate"
  - "Did not touch ClassFileFacts.read's own 3-override anonymous ClassVisitor — out of CALLBACK-01/02 scope, left for a later disclosed-deferred observation"

patterns-established:
  - "A fresh named MethodVisitor per visitMethod call, constructed with the enclosing buildSet receiver as a constructor-injected sink, matches the equivalent anonymous-object-per-call behavior with zero indirection added"

requirements-completed: [CALLBACK-01, CALLBACK-02]

# Metrics
duration: 25min
completed: 2026-11-05
---

# Phase 126 Plan 01: ClassFileFacts.kt Callback-Hell Flattening Summary

**Flattened `ClassFileFacts.kt`'s `readAll` scope-function stack and replaced `referencesFrom`'s nested anonymous ASM visitors with a named `MemberRefMethodVisitor`, zero behavior change, one commit.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-11-05T23:30:00Z (approx)
- **Completed:** 2026-11-05T23:54:07Z
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- `readAll` is now `classFilesUnder(rootDir).map { read(it) }.associateBy { it.internalName }` — no `buildMap{}`/`use{}`/`forEach{}` nesting (CALLBACK-02).
- `referencesFrom`'s anonymous `ClassVisitor` holds exactly one override (`visitMethod`), which returns a new named `private class MemberRefMethodVisitor` instead of a second anonymous `object : MethodVisitor` (CALLBACK-01).
- Added one private helper, `classFilesUnder(rootDir): List<Path>`, used by both `readAll` and `referencesFrom`, removing a duplicated `.class`-file filter predicate that previously existed in both places.
- `ClassFileFactsTest`'s 7 tests (3 on `referencesFrom`, 1 on `readAll`, 3 on `read`) are unchanged in count and all pass, before and after.

## Task Commits

Both tasks landed in a single commit, per the plan's own instruction (Task 1 edits were not committed separately; Task 2's commit covers both):

1. **Task 1: Extract classFilesUnder and flatten readAll (CALLBACK-02)** — staged, not committed separately.
2. **Task 2: Replace referencesFrom's anonymous MethodVisitor with a named MemberRefMethodVisitor (CALLBACK-01)** — `c2c50694` (refactor)

**Plan metadata:** this SUMMARY.md + STATE.md/ROADMAP.md update (separate docs commit, see below)

## Files Created/Modified
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt` — `readAll` flattened; `referencesFrom`'s method visitor extracted to a named private class; new `classFilesUnder` helper shared by both.

## Baseline / After Test Counts

Both measured via `ClassFileFactsTest`'s JUnit XML (`tests=`/`skipped=`/`failures=`/`errors=`):

| Checkpoint | tests | skipped | failures | errors |
|---|---|---|---|---|
| Baseline (unmodified file) | 7 | 0 | 0 | 0 |
| After Task 1 (readAll flattened) | 7 | 0 | 0 | 0 |
| After Task 2 (named visitor) | 7 | 0 | 0 | 0 |

All three runs: `BUILD SUCCESSFUL`.

## Verbatim-Move Proof

`verify_verbatim_move.py` against `HEAD` (pre-change) and the working tree, over the moved override bodies (`override fun visitMethodInsn(` through `this@buildSet += MemberRef(kind`):

```
VERBATIM 9 hits=1
```

One contiguous 9-line match, confirming the moved block (signature, `if`, `val kind` lines) is verbatim except for the one intentionally changed line (`this@buildSet +=` -> `sink +=`).

## Final Grep Verification

On the post-Task-2 file:

```
anonMV=0 anonCV=2 named=1 buildSetRef=1 sink=2 walk=1 helperUses=2 endsWithClass=1
```

- `anonMV=0` — no anonymous `object : MethodVisitor` remains.
- `anonCV=2` — the two expected anonymous `ClassVisitor`s (one in `read`, untouched; one in `referencesFrom`).
- `named=1` — exactly one `MemberRefMethodVisitor` declaration.
- `buildSetRef=1` — `this@buildSet` appears only as the constructor argument.
- `sink=2` — both override bodies write via `sink +=`.
- `walk=1` — `Files.walk` appears only inside `classFilesUnder`.
- `helperUses=2` — both `readAll` and `referencesFrom` call `classFilesUnder(rootDir)`.
- `endsWithClass=1` — the `.class`-filter predicate now exists exactly once (inside the helper).

`referencesFrom`'s anonymous `ClassVisitor` scope was also confirmed to declare exactly 1 `override fun` via `awk`.

No new `w:` compiler warning for `ClassFileFacts.kt` on `:kettle-testkit:compileKotlin`.

## Commit

`c2c50694` — `refactor(126-01): flatten ClassFileFacts readAll and referencesFrom visitor nesting`. `git show --stat HEAD` confirms it touches exactly one file: `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt` (47 insertions, 50 deletions).

## Decisions Made
- Kept raw `org.objectweb.asm` imports rather than importing `dev.kettle.emitter.asm.*`, per the plan's own decision (kettle-testkit's `main` source set has no dependency on kettle-tasty-emitter; adding one would be an architecture change outside this phase).
- Took the discretionary option to reuse `classFilesUnder` in both `readAll` and `referencesFrom`, removing a real duplicated filter predicate.
- Left `ClassFileFacts.read`'s own 3-override anonymous `ClassVisitor` untouched — it is not cited by CALLBACK-01/02, and the plan records it as a deferred observation for Plan 05.
- Noticed, but did not touch, a sibling plan's `126-02-SUMMARY.md` that appeared mid-staged in the shared index during commit prep (a concurrent Plan 02 agent writing its own output); unstaged it before committing so this plan's commit covers only its own file.

## Deviations from Plan

None — plan executed exactly as written. No Rule 1-4 triggers encountered; no architectural questions; no auth gates.

## Issues Encountered
One transient git-index observation (not a build/code issue): at commit time, `git status --short` showed a sibling parallel plan's `126-02-SUMMARY.md` already staged by a concurrent agent sharing this worktree. Per the `shared-worktree-foreign-dirty-files` skill, it was left untouched (`git restore --staged` to unstage it from my index operation only, not reverted or deleted) and this plan's commit was scoped to the single pathspec `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt`.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness
- CALLBACK-01 and CALLBACK-02 are code-complete with zero measured behavior change (ClassFileFactsTest counts identical before/after, verbatim-move proof, no new warnings).
- `REQUIREMENTS.md` deliberately left untouched (both CALLBACK-01/02 rows stay Pending) per this plan's own success criteria — Plan 05 runs the phase-wide before/after gate and ticks requirements there.
- No blockers for Plans 02-04 (disjoint files: `KotlinJarClassifier.kt`, `DerivedJarAssembler.kt`, `ModuleMapping.kt`); this plan touched only `ClassFileFacts.kt`.

---
*Phase: 126-callback-hell-reduction*
*Completed: 2026-11-05*
