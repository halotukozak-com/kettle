---
phase: 110-kotlin-2-1-gradle-wiring-parametrization
plan: 02

# Dependency graph
requires:
  - phase: 110-01
    provides: the shared registerKotlinLineTestTask function and its three 19/20/24 call sites
provides:
  - a fourth, fully-green testKt21 task (kettle-compiler-plugin) running the shared suite on Kotlin 2.1.21 + kctfork 0.7.1
  - the embeddableCompilerOnlyAtTestRuntime opt-in parameter on registerKotlinLineTestTask, proven additive-only on 19/20/24
  - an empirically-populated kotlin-line-exclusions/kt21.txt (31 entries, two real construct-absence root causes)
affects: [110-03, 110-04, kettle-kotlin-compiler-line-onboarding skill]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Per-line opt-in Boolean parameter on a shared Gradle helper function, defaulted false, to exclude one
       module from one line's own *RuntimeClasspath configuration without touching any other line's wiring"

key-files:
  created:
    - kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/kt21-classpath-fix.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt19-post-kt21fix.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt20-post-kt21fix.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt24-post-kt21fix.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-first-run-post-fix.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-final.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-counts.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - gradle/libs.versions.toml
    - gradle.properties
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/deferred-items.md

key-decisions:
  - "The testKt21 AbstractMethodError was a classpath-ORDER accident (plain kotlin-compiler jar resolving
     before kotlin-compiler-embeddable on this one line only), not a 2.1.x compiler-plugin-loading change --
     measured by a diagnostic classpath-order probe across all four lines before writing any fix"
  - "Fixed via one new defaulted parameter, embeddableCompilerOnlyAtTestRuntime, excluding module
     kotlin-compiler from testKt21RuntimeClasspath only; 19/20/24 call sites untouched, proven byte-identical
     at the dependency-tree, classpath-order and per-testcase level both before and after"
  - "kctfork-core-kt21 re-pinned 0.7.0 -> 0.7.1 (the actual final 2.1.x-targeted kctfork release, embeddable
     2.1.10), a deviation from revision 1's must_haves which had fixed 0.7.0"
  - "ResultValueClassRuntimeRoundTripTest's receiver pair genuinely diverges from the kt19/kt20 pre-existing
     parse-level bug on the same fixture line: this line's grammar recognises context(...) far enough to
     produce the -Xcontext-parameters flag diagnostic instead of a parse error, so it is ledgered as a real
     kt21-specific CONSTRUCT-ABSENT finding, not folded into the pre-existing-failures exemption"

requirements-completed: []

# Metrics
duration: 59min
completed: 2026-11-04
---

# Phase 110 Plan 02: Kotlin 2.1.x Line -- Classpath Fix and Ledger Measurement Summary

**Fixed testKt21's AbstractMethodError via one classpath-exclusion opt-in on the shared per-line function (kctfork 0.7.1), then measured a real green run with a 31-entry, kt21-specific exclusion ledger (598 tests, 0 failures).**

This plan resumed after Task 1 (committed `80f29dca`) had already wired the 2.1.x line through the shared
`registerKotlinLineTestTask` function but left Task 2 blocked: a real `testKt21 --rerun` had measured
`tests=644 failures=601`, every failure `AbstractMethodError` from kctfork's `MainComponentRegistrar`. This
plan's Task 2 fixed that (revision 2's mechanism) and its Task 3 ran the real suite and populated the ledger.

## Performance

- **Duration:** 59 min (02:31 -> 03:30, the three Task 2/3 commits)
- **Started:** 2026-11-04T02:31:03+01:00
- **Completed:** 2026-11-04T03:29:49+01:00
- **Tasks:** 2 (Task 1 was already complete; this run executed Task 2 and Task 3)
- **Files modified:** 3 build files + 1 ledger + 7 evidence files + 1 deferred-items.md subsection

## Accomplishments

- Measured the real root cause: a classpath-ORDER accident unique to the 2.1.x line (19/20 already load
  `kotlin-compiler-embeddable` first; 24's kctfork 0.14.0 carries no `ComponentRegistrar` bridge at all), not
  a 2.1.x-specific compiler-plugin change -- superseding the earlier (revision-1-era) hypothesis in
  `deferred-items.md`.
- Added one defaulted parameter, `embeddableCompilerOnlyAtTestRuntime: Boolean = false`, to
  `registerKotlinLineTestTask`; only the `line = "21"` call opts in. Proved the 19/20/24 call sites and their
  resolved dependency graphs, classpath order, and per-testcase results are byte-identical before and after
  the edit.
- Re-pinned `kctfork-core-kt21` `0.7.0` -> `0.7.1` (the real final 2.1.x-targeted kctfork release).
- Ran the real, fresh `testKt21 --rerun`: `tests=666 failures=68 errors=0`, zero `AbstractMethodError`.
  Classified every failure from its own `e:`/exception text into a 31-entry `kt21.txt`: 65 testcases under
  `ExperimentalExtendedContracts` (vendored Arrow) / `context(...)` parameter syntax (both stable only from
  Kotlin 2.2, several needing the explicit `-Xcontext-parameters` flag on this line) and 3 testcases under the
  standing `K1-BEHAVIOURAL` ground-truth trio.
- Re-ran after populating the ledger: `BUILD SUCCESSFUL`, `tests=598 failures=0 errors=0 skipped=0`.
  Cross-check: `666 - 68 (excluded) = 598 == run`.

## Task Commits

1. **Task 2: Drop the plain kotlin-compiler from testKt21's runtime classpath, re-pin kctfork, prove 19/20/24 unchanged** - `b0e78d41` (build) + `016ace69` (test)
2. **Task 3: Run testKt21 for real, populate kt21.txt, re-run to green** - `9d59adab` (test)

_Task 1 ("Add the 2.1.x pins...") was already complete and committed at `80f29dca` before this run started; it was not re-executed._

## Files Created/Modified

- `kettle-compiler-plugin/build.gradle.kts` - adds `embeddableCompilerOnlyAtTestRuntime` param + its guarded
  `exclude(...)` block; 10 added lines total, zero removed, only the `line = "21"` call opts in
- `gradle/libs.versions.toml` - `kctfork-core-kt21` `0.7.0` -> `0.7.1`
- `gradle.properties` - one comment-line edit (`kctfork 0.7.0` -> `0.7.1`)
- `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` - 31 entries (28 `CONSTRUCT-ABSENT`, 3
  `K1-BEHAVIOURAL`), each tied to an observed failure in this plan's own `testKt21-first-run-post-fix.txt`
- `.planning/.../deferred-items.md` - appended a `### Resolved (plan 110-02 revision 2)` subsection; the
  original BLOCKING text is unchanged
- `.planning/.../evidence/kt21-classpath-fix.txt` - classpath order before/after, dependency-tree
  equivalence for 19/20/24, the smoke-probe result, and the final regression result
- `.planning/.../evidence/testKt{19,20,24}-post-kt21fix.txt` - fresh per-testcase listings, each byte-identical
  to the 110-01 `*-post.txt` baselines
- `.planning/.../evidence/testKt21-first-run-post-fix.txt` / `testKt21-final.txt` / `testKt21-counts.txt` -
  the real pre-ledger (666/68) and post-ledger (598/0) measurements plus the counted breakdown

## Decisions Made

See `key-decisions` in the frontmatter. In short: the fix is a classpath exclusion (not a reorder or a
kctfork-version swap alone), scoped to the 2.1.x line only via one opt-in parameter; the kctfork patch pin
moved one version past revision 1's `must_haves`; and the `ResultValueClassRuntimeRoundTripTest` receiver
pair is ledgered as a new, genuine kt21 finding rather than treated as the kt19/kt20 pre-existing bug, because
the actual failure message differs (an explicit-flag diagnostic, not a parse error).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug, disclosed in the plan itself] `ResultValueClassRuntimeRoundTripTest`'s receiver pair is a new kt21 finding, not the pre-existing bug**
- **Found during:** Task 3 classification
- **Issue:** The plan's own step 2 anticipated this exact branch: if the failure message differs from the
  kt19/kt20 pre-existing `OrdinaryResult.kt ... Expecting comma or ')'` parse error, it is not covered by the
  `preexisting=2` exemption. The measured kt21 message is `OrdinaryResult.kt:10:1 The feature "context
  parameters" is experimental...` -- a different diagnostic at a different column, because this line's
  grammar recognises `context(...)` far enough to need the explicit flag instead of rejecting the syntax
  outright.
- **Fix:** Ledgered both methods as `CONSTRUCT-ABSENT` in `kt21.txt`, with a reason naming the divergence
  from the pre-existing bug explicitly, and recorded `preexisting=0` (not 2) in `testKt21-counts.txt`.
- **Files modified:** `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt`,
  `.planning/.../evidence/testKt21-counts.txt`
- **Verification:** Final re-run shows `failures=0` with both methods excluded by the filter, not failing.
- **Committed in:** `9d59adab` (Task 3 commit)

---

**Total deviations:** 1 disclosed classification finding (no code/engine change; a measurement and ledger
decision the plan itself anticipated as a possible branch).
**Impact on plan:** None on scope -- the plan explicitly named this branch and its handling; no engine or
test-file edits were made.

## Issues Encountered

None beyond the already-resolved Task 2 classpath blocker this plan's revision 2 was written to fix.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `testKt21` is green and fully wired end to end: Roadmap success criteria 2 (author side), 3, and 4 all
  hold with real measured counts.
- For the CI/docs wrap-up phase (113): `110-VALIDATION.md` still names kctfork `0.7.0` for the 2.1.x line and
  must be corrected to `0.7.1` when it is read; the `2.1.21` row that phase adds to
  `docs/COMPATIBILITY.md` must say kctfork `0.7.1`, not `0.7.0`.
- Neither `KTMATRIX-02` nor `KTMATRIX-05` was ticked in this plan, per the plan's own `<output>` instruction
  -- only phase 110's closing plan (110-04) ticks them.
- Plan 110-03 (the consumer-side half of `KTMATRIX-02`, kettle-testkit's real-kotlinc skew fixture) is
  unaffected by this plan's changes and can proceed independently.

---
*Phase: 110-kotlin-2-1-gradle-wiring-parametrization*
*Completed: 2026-11-04*

## Self-Check: PASSED

All three cited commits (`b0e78d41`, `016ace69`, `9d59adab`) resolve in `git log`. All fourteen cited
key-files exist on disk at HEAD.
