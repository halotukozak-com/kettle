---
phase: 59-bounds-intersection-type-erasure-fix
plan: 04
subsystem: testing
tags: [kotlin-stdlib, comparable, f-bound, scala3, javap, acceptance-test]

requires:
  - phase: 59-bounds-intersection-type-erasure-fix
    provides: single-bound F-bounded method type parameter support (existing FBOUND-01 fix)
provides:
  - Real-JVM proof that kotlin-stdlib's actual sorted/maxOf/minOf bytecode executes correctly when called
    from Scala through Kettle-derived single-bound F-bounded wrapper methods
  - A measured, pinned, both-legs answer to whether kotlin-stdlib's own top-level symbols are directly
    callable from Scala (they are not, on either leg, for a structural reason: inherited Java statics
    through a subclass are invisible to Scala 3, and the underlying part class is package-private)
  - javap evidence of the real stdlib jar's facade/part-class visibility and generic signatures
affects: [59-05-closing-verdict]

tech-stack:
  added: []
  patterns:
    - "stdlib-shaped Iterable<T> extension-receiver F-bounded wrapper, identical in shape to stdlib's own sorted()"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/StdlibComparableAcceptanceTest.kt
    - .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-04-stdlib-comparable.txt
  modified: []

key-decisions:
  - "kotlin-stdlib's own top-level sorted/maxOf/minOf symbols are NOT directly reachable from Scala on either tested leg (3.9.0, 3.3.8): the public facade classes (CollectionsKt, ComparisonsKt) declare no methods of their own -- everything is inherited from a part superclass -- and Scala 3 does not expose inherited Java static members through the subclass; the part classes themselves (CollectionsKt___CollectionsKt) are package-private and directly rejected too. This is measured and pinned, not treated as a bug: kotlin-stdlib stays pure pass-through (never Kettle-derived), so making its own symbols reachable would require deriving it, which reverses that design decision and is a product-scope call for a future milestone, not this plan's to make."
  - "The table-stakes half of SC2 is proven true: real stdlib sorted/maxOf/minOf bytecode executes correctly on a real JVM when called through Kettle-derived single-bound F-bounded wrapper methods, including an Iterable<T> extension-receiver shape identical to stdlib's own sorted()."

requirements-completed: [BOUNDS-01]

duration: 22min
completed: 2026-09-28
---

# Phase 59 Plan 04: Real kotlin-stdlib Comparable execution through Kettle F-bounds Summary

**Kettle-derived single-bound F-bounded wrappers execute real kotlin-stdlib `sorted`/`maxOf`/`minOf` bytecode correctly on a real JVM from Scala (`[1, 2, 3]|7|apple`); the stdlib's own top-level symbols remain directly unreachable from Scala on both tested legs, measured and pinned with verbatim scalac output.**

## New findings

The planner's re-measurement (2026-09-28, scala-cli 3.9.0, pinned `kotlin-stdlib-2.4.0.jar`) is confirmed by
this plan's own committed test, on both Scala legs (3.9.0 and 3.3.8):

- `kotlin.collections.CollectionsKt.sorted(...)` fails to compile: `value sorted is not a member of object
  kotlin.collections.CollectionsKt`. The public facade `CollectionsKt` extends the part class
  `CollectionsKt___CollectionsKt` but declares no members of its own -- Scala 3 does not surface a Java
  static method inherited from a superclass through a subclass reference.
- `kotlin.collections.CollectionsKt___CollectionsKt.sorted(...)` (the part class directly) fails with
  `private[collections] object CollectionsKt___CollectionsKt can only be accessed from package
  kotlin.collections` -- the part is package-private in the real jar.
- A `classOf[kotlin.collections.CollectionsKt].getName` control compiled and ran to
  `"kotlin.collections.CollectionsKt"` on both legs, proving the jar was genuinely resolvable and the two
  failures above are member-visibility rejections, not a missing-dependency artifact.

**Scope implication.** Making the stdlib's own symbols directly callable from Scala would require Kettle to
derive kotlin-stdlib's TASTY (to expose the inherited facade members the way it already does for ordinary
Kettle-derived libraries), which reverses the deliberate pass-through design `StdlibPassThroughTest` protects.
That is a user-level product-scope decision for a future milestone, not something this plan changes. SC2's
honest verdict, going into 59-05, is: PARTIAL -- the method-level F-bound erasure path is proven end-to-end
against real stdlib bytecode (table-stakes, fully working), while the stdlib's own top-level symbols remain
structurally unreachable from Scala by design, not by omission.

What is fully proven working: a Kettle-derived `object StdlibSorting` with
`fun <T : Comparable<T>> sortedOf(items: Iterable<T>): List<T> = items.sorted()`,
`fun <T : Comparable<T>> largest/smallest(a: T, b: T): T = maxOf/minOf(a, b)`, plus a top-level
`fun <T : Comparable<T>> Iterable<T>.sortedK(): List<T> = this.sorted()` (identical shape to stdlib's own
`sorted()`) all compile through Kettle, typecheck against a real Scala 3 consumer under `-Werror`, and
execute on a real JVM calling straight into the real, unmodified stdlib bytecode -- returning
`"[1, 2, 3]|7|apple"` and `"[1, 2, 3]"` respectively.

## Performance

- **Duration:** 22 min
- **Started:** 2026-09-28T15:38:27Z
- **Completed:** 2026-09-28T15:59:53Z
- **Tasks:** 2 completed
- **Files created:** 2

## Accomplishments
- Proved real kotlin-stdlib `sorted`/`maxOf`/`minOf` bytecode executes correctly on a real JVM when called
  from Scala through Kettle-derived single-bound F-bounded methods (`[1, 2, 3]|7|apple`)
- Proved the stdlib-shaped `Iterable<T>` extension-receiver wrapper (`sortedK()`, identical shape to
  stdlib's own `sorted()`) sorts correctly with Scala dot syntax (`[1, 2, 3]`)
- Measured and pinned, with verbatim scalac output on both Scala legs, that the stdlib's own inheriting
  facade statics and package-private part classes are NOT directly callable from Scala
- Committed javap evidence of the real stdlib jar's facade/part-class visibility and the three generic
  signatures (`sorted`, `maxOf`, `minOf`), all single-bound `<T extends java.lang.Comparable<? super T>>`

## Task Commits

1. **Task 1: StdlibComparableAcceptanceTest — real stdlib execution via F-bounded wrappers plus the measured direct call** - `e7673926` (test)
2. **Task 2: stdlib javap and direct-call evidence** - `fb43eb84` (docs)

_No plan-metadata commit: this is not the closing plan (see below)._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/StdlibComparableAcceptanceTest.kt` - three acceptance tests: real-stdlib-via-F-bound proof, stdlib-shaped extension-receiver proof, and the measured direct-stdlib-reachability probe (facade call, part call, control)
- `.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-04-stdlib-comparable.txt` - javap of the real stdlib jar's facade/part classes, both-legs test results, verbatim FacadeCall/PartCall scalac output, machine-readable `STDLIB-*` summary lines

## Decisions Made
- Kept the direct-stdlib-reachability sub-case as a measured, honest failure (asserted on the stable
  substrings the planner predicted) rather than forcing any workaround -- matches this project's established
  "measured, not forced" precedent for verification-gap findings.
- Did not attempt to derive or transform kotlin-stdlib in any way; `StdlibPassThroughTest`'s pass-through
  guarantee is untouched (`git diff HEAD~1 -- kettle-gradle-plugin` is empty).

## Deviations from Plan

None - plan executed exactly as written. The `invokeObjectMethod` calls for the direct-call sub-case needed
the stdlib jar added to the *run* classpath (not just the *compile* classpath) for the Control/FacadeCall/
PartCall probes -- an implementation detail within Task 1's own action, not a deviation from the plan's
described behavior or assertions.

## Issues Encountered

Heavy concurrent Gradle activity from other agents working elsewhere in this shared (non-worktree) working
tree caused several transient, non-test failures while iterating: shared build-cache/test-report races
(`NoSuchFileException` / `EOFException` on `kettle-compiler-plugin/build/test-results/test/binary/...`,
another plan's test class briefly visible in the same shared build output) and, twice, a genuine mid-edit
compile failure in an unrelated module (`kettle-metadata-frontend`, `kettle-tasty-emitter`) another agent was
actively editing. All of these were infrastructure-level races, not implementation defects: every full
successful build showed the three `StdlibComparableAcceptanceTest` cases passing consistently (7 consecutive
runs, 21/21 test-level results green) before a clean, uncontended run finally produced complete `BUILD
SUCCESSFUL` output and XML reports on both Scala legs, which is what is recorded in the evidence file.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- SC2 evidence is complete and pinned for 59-05 to write an honest verdict: PARTIAL (method-level F-bound
  path against real stdlib bytecode fully proven; direct-stdlib-symbol reachability structurally open,
  routed as a scope decision, not a bug).
- No blockers. This was not the closing plan: `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and
  `.planning/STATE.md` were intentionally not touched -- 59-05 records the requirement/roadmap/state
  bookkeeping by hand.

---
*Phase: 59-bounds-intersection-type-erasure-fix*
*Completed: 2026-09-28*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/StdlibComparableAcceptanceTest.kt
- FOUND: .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-04-stdlib-comparable.txt
- FOUND: .planning/phases/59-bounds-intersection-type-erasure-fix/59-04-SUMMARY.md
- FOUND commit: e7673926 (test(59-04): real stdlib sorted/maxOf/minOf through F-bounded Kettle methods; direct stdlib reach measured)
- FOUND commit: fb43eb84 (docs(59-04): stdlib Comparable javap and direct-call evidence)
