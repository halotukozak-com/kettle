---
phase: 59-bounds-intersection-type-erasure-fix
plan: 03
subsystem: testing
tags: [kotlinc, dotc, tasty, erasure, intersection-types, type-parameters, javap]

requires:
  - phase: 15-complex-type-parameter-bounds
    provides: "the already-proven-safe pattern (construct in Kotlin, dispatch via Scala) and the original 'Problem A' erasedGlb finding"
  - phase: 57-ergonomics-ground-truth-spikes-verdicts
    provides: "8ff33b52's class-first bound sort and the DOTC-DIVERGES-FROM-KOTLINC ground truth"
provides:
  - "real-JVM proof of SC1's safe-pattern shape (Kotlin-built intersection-bound value dispatched via Scala)"
  - "real-JVM proof of the aligned all-interface direct-call shape and every mixed class+interface bound order"
  - "a measured, pinned, verbatim NoSuchMethodError for the structurally open dotc-erasedGlb-vs-kotlinc divergence, for both a method call and a constructor call"
affects: [59-05-CLOSING]

tech-stack:
  added: []
  patterns: ["real kotlinc -> Kettle plugin -> real scalac -> real JVM acceptance test model (FBoundAcceptanceTest lineage)"]

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt
    - .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-03-intersection-dispatch-javap.txt
  modified: []

key-decisions:
  - "SC1's fixture routes around the structurally open erasedGlb divergence using Phase 15's already-proven safe pattern (construct in Kotlin, dispatch via Scala) as the primary deliverable, per the plan's own scope decision"
  - "The structurally open case (Scala-direct call/construction whose declared bound order isn't dotc's lexicographic choice) is measured and pinned as a verbatim NoSuchMethodError, not hidden or forced"

patterns-established: []

requirements-completed: []

duration: 30min
completed: 2026-09-28
---

# Phase 59 Plan 03: Intersection-Bound Real-JVM Dispatch Acceptance Summary

**Real kotlinc -> Kettle -> scalac -> JVM proof that SC1's all-interface intersection-bound value dispatches through T via Phase 15's safe pattern, that aligned-order and mixed class+interface direct calls also dispatch correctly, and that the remaining dotc-erasedGlb-vs-kotlinc divergence is measured and pinned as an exact `NoSuchMethodError`, not hidden.**

## Performance

- **Duration:** ~30 min
- **Completed:** 2026-09-28
- **Tasks:** 2/2
- **Files modified:** 2 (both new)

## Accomplishments

- `PickFactory.make().total()`/`.label()` (an all-interface `Pick<T> where T : Named, T : Aged` built entirely
  in Kotlin) dispatches through `T` from a real, compiled Scala 3 consumer on a real JVM: `7`/`"ann+bob"`.
- `Describe.describe[Person](...)` (a Scala-direct call into a method-level all-interface bound whose
  declaration order coincides with dotc's own lexicographic `erasedGlb` tie-break) executes to `"ann:3"`.
- `MixedPick.pick[Dog](...)` (a mixed class+interface bound declared interface-first, `where T : Aged, T :
  Animal`) executes to `"rex:5"` — both Kettle's forwarder and dotc's caller erase `T` to `Animal`.
- The structurally open case — a Scala-direct method call (`DescribeReversed.describe[Person]`) and a
  Scala-direct construction (`new Pick[Person](...)`) whose declared bound order does NOT coincide with
  dotc's lexicographic choice — is measured (not assumed) to compile under `-Werror` and then fail at real
  JVM link time with an exact, verbatim `NoSuchMethodError`, pinned in the test and quoted in the evidence
  file rather than silently avoided.
- javap of the real kotlinc-compiled host classes (`Describe`, `DescribeReversed`, `MixedPick`, `Pick`) and
  Kettle's own module-facade forwarders (`Describe$`, `DescribeReversed$`, `MixedPick$`) committed as
  evidence, confirming descriptor-level why each works case links and the open case does not.

## Task Commits

1. **Task 1: IntersectionBoundDispatchAcceptanceTest — works cases plus the pinned open case** - `a6c6b430` (test)
2. **Task 2: javap evidence for host vs forwarder descriptors and the open case** - `919f474c` (docs)

No separate plan-metadata commit — this is not the closing plan (per the plan's own instructions, REQUIREMENTS/ROADMAP/STATE are left untouched by this executor run).

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt` — 5
  acceptance tests: the Kotlin-built safe-pattern value, the aligned-order direct call, the mixed
  class+interface direct call, a warnings/skip/descriptor check (with ground-truth class-file copy), and the
  pinned open-case test (both a method call and a constructor call).
- `.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-03-intersection-dispatch-javap.txt` —
  verbatim `javap -p -s` of all seven ground-truth class files, both Scala legs' pass counts, and the six
  `INTERSECTION-*` machine-readable result lines including the exact `NoSuchMethodError` messages.

## Decisions Made

- Followed the plan's locked scope decision exactly: prove the safe pattern as the primary SC1 deliverable,
  and honestly measure-and-pin the structurally open general case rather than attempt to re-derive dotc's
  own `erasedGlb` inside Kettle (explicitly out of scope, per 59-RESEARCH.md and Phase 15's original finding).
- No production source was touched — `git diff --stat HEAD~2 -- '*/src/main'` is empty, confirmed after both
  commits.

## Deviations from Plan

None — plan executed exactly as written. All three "works" cases (a, b, c) passed on the first real-JVM run,
so no `@Disabled` fallback or `## Blocked` section was needed. The two pinned open-case assertions
(`NoSuchMethodError` naming `describe`/`<init>`) matched the plan's predicted failure mode exactly — no
alternate outcome (compile error, `AbstractMethodError`, `ClassCastException`) was observed, so no `## New
findings` entry was required either.

## Issues Encountered

- A transient Gradle daemon/test-report flake (`java.io.EOFException` /
  `NoSuchFileException: .../in-progress-results-generic.bin` after the JUnit run itself completed
  successfully) appeared on both an unmodified pre-existing test class (`FBoundAcceptanceTest`) and this new
  test class, on both legs, roughly every other invocation. It is unrelated to this plan's change — the JUnit
  XML report (`failures="0" errors="0"` for all 5 tests, both legs) is written correctly before the flake
  occurs, and a `./gradlew --stop` + rerun always reproduces a clean `BUILD SUCCESSFUL`. Not investigated
  further as out of scope for this plan; not logged to `deferred-items.md` since it is a pre-existing
  infra-level flake, not something introduced by this plan's change.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- SC1's real-JVM proof (safe pattern + aligned direct call + every mixed bound order) is complete and
  evidenced; the structurally open general case is measured, pinned, and disclosed, not hidden.
- This is NOT the closing plan. `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` and `.planning/STATE.md`
  were deliberately left untouched, per the plan's own instructions — 59-05 (the closing plan) must read this
  summary plus 59-01/59-02/59-04's summaries and make the BOUNDS-01/SC1 bookkeeping call by hand, honestly
  reflecting that the fully general (non-lexicographic-order) direct Scala-authored case remains a real,
  structurally open, disclosed residual — not silently marked Validated.

---
*Phase: 59-bounds-intersection-type-erasure-fix*
*Completed: 2026-09-28*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt
- FOUND: .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-03-intersection-dispatch-javap.txt
- FOUND: .planning/phases/59-bounds-intersection-type-erasure-fix/59-03-SUMMARY.md
- FOUND commit a6c6b430 (test(59-03): real-JVM intersection-bound dispatch acceptance and pinned erasedGlb limitation)
- FOUND commit 919f474c (docs(59-03): intersection-bound dispatch javap evidence)
