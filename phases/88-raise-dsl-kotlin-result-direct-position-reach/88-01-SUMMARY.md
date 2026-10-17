---
phase: 88-raise-dsl-kotlin-result-direct-position-reach
plan: 01
subsystem: testing
tags: [arrow, raise-dsl, kotlin-result, scala3, consumer-acceptance, kettle-testkit]

# Dependency graph
requires:
  - phase: 86-nothing-to-void-erasure
    provides: the Nothing-to-Void erasure fix that already made the context-parameter `raise`/`getValue`
      forwarders runtime-backed, which this plan's SC1 fixture reuses via the statement-position
      `arrow.core.raise.context.raise(using raise)(...)` call
provides:
  - Permanent, real-JVM acceptance tests proving Arrow's Raise DSL (`either`/`ensure`/`raise`/`recover`)
    executes correctly through Kettle's derived facade, with zero engine change
  - A regression pin proving `CONTEXT_RECEIVER_OR_RAISE` never fires against the real derivation
  - Proof that `arrow.core.raise.result`/`context.result` already return a genuine boxed `kotlin.Result`
  - A skip-marker guard split into shadowed-duplicate (2) vs still-open (6) categories, so 88-02/88-03 have
    an unambiguous target list
affects: [88-02-receiver-aware-direct-kotlin-result-box-bridge, 88-03, 88-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Measurement-methodology rule: a Scala consumer calling a Kotlin multifile-class facade must use the
      unqualified package-member form (or a named import), never `import arrow.core.raise.RaiseKt` +
      `RaiseKt.member(...)` -- the latter resolves to the real, un-derived host class through plain
      Java/Kotlin static-member interop and proves nothing about Kettle's own derivation."
    - "Pass an un-annotated lambda literal to a Kotlin functional-interface parameter whose own type
      argument is itself declaration-site variant (`Function1<? super Raise<? super Error>, ? extends
      A>`); an explicitly-typed lambda parameter fails Scala 3 SAM conversion against the same signature."
    - "Give `recover` explicit type arguments; its overload family spans sync/suspend/curried variants and
      resolution picks the wrong one without them."

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt

key-decisions:
  - "No fallback spellings were needed: every candidate source in the plan (SC1's three-segment
    either/ensure/raise, SC2's two-call recover, and the result/context.result proof including its
    predicted Failure path) compiled and executed correctly on the first attempt, exactly matching
    research's measured spellings."
  - "Reworded the pre-existing CVALID-01 ID references inside derived()'s two check(...) message strings
    to plain descriptive text ('this file's own required surface'/'this file's own required
    declarations'), per the standing override's explicit allowance; disclosed here as required."
  - "Ran the plan's optional, non-committed scratch probe for raise.raise(...) dot-call: confirmed
    NoSuchMethodError('scala.runtime.Nothing$ arrow.core.raise.Raise.raise(java.lang.Object)'), the
    separate Phase-86 interface-member gap, then reverted it with zero trace (git diff/status clean)."

requirements-completed: []  # Interim plan -- RAISE-01 and VALCLASS-12 left Pending; 88-04 closes them.

# Metrics
duration: ~25min
completed: 2026-10-17
---

# Phase 88 Plan 01: Raise DSL & kotlin.Result Direct-Position Reach -- Validation Summary

**Proved Arrow's `either`/`ensure`/`raise`/`recover` execute correctly on a real JVM through Kettle's derived facade with zero engine changes, pinned the `CONTEXT_RECEIVER_OR_RAISE` refusal as dead code, and proved `result`/`context.result` already return a genuine boxed `kotlin.Result` -- all via new/extended tests in one file.**

**Phase base commit:** `d165dbf9a3d85baab17562f49b9e133428568ff7` (the commit that added this phase's PLAN files).

## Performance

- **Duration:** ~25 min
- **Tasks:** 2/2 completed
- **Files modified:** 1 (`ArrowConsumerProofTest.kt`)

## Accomplishments

- SC1: a real Scala 3 consumer calls `arrow.core.raise.either(raise => { raise.ensure(...); ... })` with
  an un-annotated lambda, dot-syntax `ensure`, and a statement-position package-facade `raise` for a third
  short-circuit path. Executes to `Either.Right(5)|Either.Left(negative: -5)|Either.Left(unlucky: 13)` on a
  real JVM. Asserted by value AND by reference owner (`endsWith("$package$")` on every
  `either`/`ensure`/`raise` reference the compiled consumer makes).
- SC2: `arrow.core.raise.recover[String, Int](...)` with explicit type arguments recovers the raised
  error's own value (`e.length`) to `4`, and returns `7` when nothing is raised. Same reference-owner
  assertion.
- SC3: the front-end health test now asserts zero `mapperUnsupported` entries and zero front-end
  diagnostics naming `CONTEXT_RECEIVER_OR_RAISE` against the real `arrow-core-jvm:2.2.3` derivation --
  pinning that the gate is unreachable today, not "fixing" it.
- VALCLASS-12 (already-working half): `arrow.core.raise.result[Int]((raise: ResultRaise) => 42)` and
  `arrow.core.raise.context.result[Int]((raise: ResultRaise) => 99)` both return a genuine, correctly
  `box-impl`'d `kotlin.Result` (`getClass.getName == "kotlin.Result"`, `toString == "Success(N)"`). A third,
  predicted segment -- a thrown exception inside the block -- also measured correctly, surfacing as
  `Failure(java.lang.IllegalStateException: x)`, and was kept in the committed assertion.
- Skip-marker guard split: `SHADOWED_RESULT_FORWARDER_SKIP_MARKERS` (2 entries: `RaiseKt.result`,
  `RaiseContextualKt.result` -- the always-failing ordinary-forwarder duplicate every direct-bridged `def`
  gets) vs `OPEN_RESULT_RECEIVER_SKIP_MARKERS` (6 entries: `ResultKt.flatMap` x2, `RaiseKt.toResult` x3,
  `RaiseContextualKt.bind` -- genuinely still open, owned by 88-02/88-03). The guard test still fails on any
  new, unexplained skip.

## Measured Spellings and Expected Strings (research vs. this session)

All candidate sources from the plan compiled and executed correctly on the FIRST attempt -- no fallback
spelling was needed for any of the four fixtures:

| Fixture | Candidate source (plan) | Expected (plan) | Measured result |
|---|---|---|---|
| SC1 either/ensure/raise | un-annotated `raise => {...}`, dot `ensure`, statement-position `context.raise(using raise)(...)` for `n == 13` | `Either.Right(5)\|Either.Left(negative: -5)\|Either.Left(unlucky: 13)` | Matched exactly, incl. the predicted third segment |
| SC2 recover | `recover[String, Int](raise => {...; 1}, e => e.length)` / `(raise => {...; 7}, e => -1)` | `4\|7` | Matched exactly, incl. the predicted `e.length` segment |
| result/context.result | `result[Int]((raise: ResultRaise) => 42)` / `context.result[Int]((raise: ResultRaise) => 99)` | `kotlin.Result:Success(42)\|kotlin.Result:Success(99)` | Matched exactly |
| result failure path (optional, kept) | `result[Int]((raise: ResultRaise) => throw new IllegalStateException("x"))` | `Failure(java.lang.IllegalStateException: x)` | Matched exactly; kept as a third segment in the committed assertion |

## Optional Scratch Measurement (not committed)

Per the plan's methodology section, ran a throwaway, non-committed probe calling `raise.raise("x")`
(dot-call on the `Raise` interface's own abstract member) inside `either`. Measured result:
`java.lang.NoSuchMethodError: 'scala.runtime.Nothing$ arrow.core.raise.Raise.raise(java.lang.Object)'` --
confirming this stays the separate, out-of-scope Phase-86 interface-member gap (no `Nothing`/`Void`
forwarder for an interface member), not something this phase's fixtures touch. The scratch test was reverted
immediately after capturing the evidence; `git diff`/`git status --short` for the test file were confirmed
empty before the real edits for Task 2 were made.

## Task Commits

1. **Task 1: SC1/SC2 -- real Scala either/ensure/raise and recover calls through the derived facade on a real JVM** - `8c5a6eb5` (test)
2. **Task 2: SC3 dead-gate regression pin, result/context.result boxed-Result proof, skip-marker split** - `4e74b80b` (test)

**Plan metadata:** (this commit, made immediately after this SUMMARY)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` -- 2 new `@Test`
  methods (either/ensure/raise; recover) added in Task 1; 1 new `@Test` method (result/context.result), 2
  new assertions in the front-end health test, a skip-marker list split, a renamed guard test, and 2 reworded
  `check(...)` message strings added/changed in Task 2.

## Decisions Made

- No fallback spellings were needed anywhere; research's measured shapes (including the two predicted
  segments: `context.raise` inside `either`, and `e.length`/the `Failure` path) all held exactly as written.
- Reworded the 2 pre-existing `CVALID-01` mentions inside `derived()`'s own `check(...)` message strings
  (string literals, not comments) to drop the stale requirement-ID citation, per the standing override's
  explicit allowance for that specific case. No other production or test logic in `derived()` was touched.
- Kept the `result` test's predicted failure-path segment (`Failure(...)`) in the committed assertion
  rather than dropping it, since it measured green on the first run.

## Deviations from Plan

None - plan executed exactly as written. Every candidate source compiled and ran correctly on the first
attempt; no Rule 1-3 auto-fixes were needed, and no Rule 4 architectural question arose.

## Issues Encountered

A pre-existing environment quirk, not a plan or code issue: this sandbox's `grep` shell function routes
through `ugrep -G`, whose basic-regex engine interprets a literal `\$` in a single-quoted pattern as an
escaped anchor (matching a bare `$`) rather than requiring a literal backslash character in the target text.
Several of the plan's own acceptance-criteria grep commands that search for the Kotlin-escaped string
`endsWith("\$package\$")` therefore return 0 even though the text is present verbatim in the file (confirmed
with `/usr/bin/grep` plus doubled backslashes, and by direct `grep -n`/`Read` inspection). This is a local
tooling artifact, not a defect in the committed test file: both new SC1/SC2 tests do assert
`it.ownerInternalName.endsWith("\$package\$")` exactly as the plan's "or an equivalent owner-suffix check"
allowance permits.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 88-02 (receiver-aware direct `kotlin.Result` box bridge) can proceed independently: this plan
  touched no `*/src/main/*` file, and the skip-marker split gives 88-02/88-03 an unambiguous 6-entry target
  list (`OPEN_RESULT_RECEIVER_SKIP_MARKERS`) separate from the 2 shadowed, already-explained entries.
- `RAISE-01` and `VALCLASS-12` remain Pending in `.planning/REQUIREMENTS.md` (unedited by this plan, as
  required); 88-04 is the closing plan that ticks them.
- `flatMap`/`toResult`/`bind` remain open and in the skip list, owned by 88-02 and 88-03, not touched here.

## Self-Check

- `git log --oneline --all | grep -q 8c5a6eb5` -> FOUND
- `git log --oneline --all | grep -q 4e74b80b` -> FOUND
- `[ -f kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt ]` -> FOUND
- `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun` -> BUILD SUCCESSFUL, all 18 methods PASSED (re-run after both tasks)
- `git diff --stat d165dbf9a3d85baab17562f49b9e133428568ff7..HEAD -- '*/src/main/*'` -> empty
- `grep -n '\[ \] \*\*RAISE-01\*\*\|\[ \] \*\*VALCLASS-12\*\*' .planning/REQUIREMENTS.md` -> both still Pending
- `git status --short` -> only this test file plus the pre-existing untracked `.planning/phases/{38,39,40,40.1,57}-*` directories

## Self-Check: PASSED

---
*Phase: 88-raise-dsl-kotlin-result-direct-position-reach*
*Completed: 2026-10-17*
