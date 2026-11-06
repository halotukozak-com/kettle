---
phase: 127-remaining-requirenotnull-invariant-fixes
plan: 01
subsystem: kettle-tasty-emitter
tags: [kotlin, requireNotNull, invariant-documentation, zero-behavior-change]

requires: []
provides:
  - "Scala3TastyEmitter.writeTo's module-class requireNotNull(unit.objectDef) now carries a named reason stating the moduleClassPath-implies-objectDef invariant"
affects: [127-05-phase-gate]

tech-stack:
  added: []
  patterns:
    - "requireNotNull(x) { \"named reason\" } instead of bare requireNotNull(x) when the invariant is sound but invisible to the compiler"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt

key-decisions:
  - "Chose research Option A (named reason, single file) over Option B (a moduleClassFile bundling accessor on Scala3SourceUnit in kettle-model): keeps the change inside kettle-tasty-emitter, matching ROADMAP's criterion-5 module list which does not name kettle-model."
  - "Left kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt:41's identical-pattern bare unit.objectDef!! untouched: INVARIANT-02 cites only the production site; recorded here as an out-of-scope observation for Plan 05's deferred-items.md."

patterns-established: []

requirements-completed: [INVARIANT-02]

duration: 6min
completed: 2026-11-06
---

# Phase 127 Plan 01: Name the moduleClassPath-implies-objectDef reason Summary

**`Scala3TastyEmitter.writeTo`'s bare `requireNotNull(unit.objectDef)` now documents, at the assertion itself, that `objectDef` is non-null whenever `moduleClassPath` is — closing the one message-less `requireNotNull` site in the module.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-11-06T03:28:00+01:00 (approx)
- **Completed:** 2026-11-06T03:34:11+01:00
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Measured the site fresh at HEAD: `Scala3TastyEmitter.kt:99`, matching the ROADMAP/research citation exactly, zero drift.
- Confirmed the underlying invariant still holds: `Scala3SourceUnit.moduleClassPath` (`kettle-model/.../Scala3Tree.kt:927`) is still `objectDef?.let { "$dir${it.moduleClassName}.class" }`, so `moduleClassPath != null` iff `objectDef != null` by construction.
- Replaced the bare `requireNotNull(unit.objectDef)` with a named-reason form stating that derivation, with zero behavior change (the message is only observable if the invariant breaks, which it cannot by construction).
- Proved zero behavior change via before/after JUnit XML comparison on the targeted test class.

## Task Commits

Each task was committed atomically:

1. **Task 1: Name the reason on the module-class requireNotNull and commit** - `f03bc949` (refactor)

**Plan metadata:** (this SUMMARY's own commit, see below)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` - line 99's `requireNotNull(unit.objectDef)` now carries a named reason message; no other line changed (3 insertions, 1 deletion)

## Decisions Made
- Option A (named reason, single file) over Option B (cross-module `moduleClassFile` bundling accessor) — see `key-decisions` above.
- Left the test-support sibling site (`EmittedDependency.kt:41`, same `unit.objectDef!!` pattern) untouched, per the plan's explicit out-of-scope decision; documented here for Plan 05's `deferred-items.md`.

## Deviations from Plan

None - plan executed exactly as written. The site's line number, surrounding code, and the `moduleClassPath` derivation all matched the plan's `<interfaces>` section verbatim; no re-measurement correction was needed beyond the read-first confirmation the plan itself required.

## Issues Encountered
None.

## Out of Scope, Observed

`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt:41` has the identical shape in test-support code: `unit.objectDef!!.moduleClassName`, a bare `!!` (not even a `requireNotNull`), guarded by the same `unit.moduleClassPath?.let { ... }` pattern. INVARIANT-02 cites only the production site in `Scala3TastyEmitter.kt`, so this was deliberately left unmodified. Flagging for Plan 05's `deferred-items.md` per this phase's established convention.

## Verification Evidence

- Baseline (unmodified file): `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TastyEmitterTest' --rerun` → `BUILD SUCCESSFUL in 12s`; JUnit XML `tests="7" skipped="0" failures="0" errors="0"`.
- After the edit: same command → `BUILD SUCCESSFUL in 4s`; JUnit XML `tests="7" skipped="0" failures="0" errors="0"` — identical to baseline.
- `./gradlew :kettle-tasty-emitter:compileKotlin --rerun` produced no `w:` warning line for `Scala3TastyEmitter.kt`.
- Post-edit grep: `named=1 bare=0 bang=0 msg=1` in `Scala3TastyEmitter.kt`.
- `git show HEAD | grep '^+' | grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[0-9]{2,3}-[0-9]{2}'` = 0 (no GSD citation in added lines).
- `git diff --stat HEAD -- kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt` is empty (out-of-scope sibling untouched).
- Commit `f03bc949`: 1 file changed, 3 insertions(+), 1 deletion(-).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

INVARIANT-02 has landed in one commit with zero behavior change, ready for Plan 05's phase-wide gate. `.planning/REQUIREMENTS.md` and `.planning/STATE.md` deliberately NOT touched by this plan — Plan 05 does that bookkeeping after all 4 wave-1 plans land.

---
*Phase: 127-remaining-requirenotnull-invariant-fixes*
*Completed: 2026-11-06*

## Self-Check: PASSED

- FOUND: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt`
- FOUND: `.planning/phases/127-remaining-requirenotnull-invariant-fixes/127-01-SUMMARY.md`
- FOUND: commit `f03bc949` (refactor(127-01))
- FOUND: commit `54312477` (docs(127-01) summary, pending amendment for this section)
