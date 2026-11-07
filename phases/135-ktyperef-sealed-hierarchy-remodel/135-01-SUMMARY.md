---
phase: 135-ktyperef-sealed-hierarchy-remodel
plan: 01
subsystem: kettle-model
tags: [kotlin, sealed-hierarchy, refactor-prep, ktyperef, invariant]

requires: []
provides:
  - "A fresh, re-measured call-site census of KTypeRef (construction count, per-field .copy() table, packageName null-check sites, isTypeParameterRef reads, destructuring/reflection findings) recorded in 135-GATE-EVIDENCE.md"
  - "The derived 10-module gate closure set (GATE_MODULES) and CACHE_SERIAL finding for Plans 02-04"
  - "8 GREEN behavior pins on the pre-remodel flat KTypeRef, committed at a recorded GATE_BASE SHA"
affects: [135-02, 135-03, 135-04]

tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md
  modified:
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt

key-decisions:
  - "Pins went in KTypeRefTest.kt, not KotlinDeclsTest.kt, per the plan's own decision (KotlinDeclsTest.kt's two require() tests stay untouched)."
  - "All 8 pins passed GREEN on the first clean run against the current flat KTypeRef; no pin expectation needed correction."
  - "This plan does not mark INVARIANT-06 complete in REQUIREMENTS.md — it is wave 1 of 4 (census + pins only); the closing plan owns requirement bookkeeping."

requirements-completed: []

duration: 7min
completed: 2026-11-07
---

# Phase 135 Plan 01: KTypeRef Sealed-Hierarchy Remodel — Census and Pins Summary

**Froze the pre-remodel KTypeRef surface: a fresh repo-wide call-site census (317 constructions, 19 `.copy()` sites across 6 fields, the one real cross-field `require()`, and the single KTypeRef-receiver `packageName` null-check) plus 8 new GREEN pins, all recorded at a committed GATE_BASE for Plans 02-04 to diff against.**

## Performance

- **Duration:** 7 min
- **Started:** 2026-11-07T22:03:56Z
- **Completed:** 2026-11-07T22:10:56Z
- **Tasks:** 2/2 completed
- **Files modified:** 2 (1 created, 1 modified; each committed twice — once per task, plus the evidence file's GATE_BASE update)

## Accomplishments

- Re-ran every census grep from the plan fresh against the live tree (not trusted from 135-RESEARCH.md), confirming the research's structural conclusions hold with only expected line-number drift from concurrent-session churn (all documented in the evidence file's "Planning-vs-fresh drift" section).
- Found and corrected one gap in the plan's own census item (b): the `simpleName` `.copy()` site at `NestedClassRouting.kt:89` is a bare `copy(simpleName = ...)` with an implicit receiver (inside a `KTypeRef.renamed()` extension function), which the plan's literal `\.copy\(` grep (with a leading dot) does not match. Found it with a second, dot-optional grep and recorded both the gap and the fix in the evidence file.
- Re-derived the 10-module gate-closure set independently from a fresh `build.gradle.kts` dependency-graph grep, applying the closure rule by hand; it matches the planning-time list exactly.
- Added 8 GREEN behavior pins to `KTypeRefTest.kt` covering: flat named-ref shape, `typeParameter()` factory shape, flat-vs-factory equality/hashCode, both exact `require()` rejection messages, `.copy()` of a non-invariant field on both shapes, and a type-parameter ref carrying type arguments. All 8 passed on the first clean run — no pin needed its expectation corrected.
- Verified the pins in a detached worktree (never touched the main tree's foreign-dirty files), hit one transient contention failure from a stray duplicate background process racing the real run against the same worktree, diagnosed it as contention (not a real test failure) per `kettle-gradle-build-hygiene`, confirmed the stray process had exited, and reran clean.

## Task Commits

1. **Task 1: Preflight, fresh census and gate closure into 135-GATE-EVIDENCE.md** - `ec918c66` (docs)
2. **Task 2: GREEN behavior pins for the flat KTypeRef surface, then record GATE_BASE** - `2bac46b2` (test), `c2aa481c` (docs)

_No production code was touched in this plan — `git diff HEAD~2 HEAD -- '*/src/main/*'` is empty, confirmed in the verification step below._

## Files Created/Modified

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` — PHASE_BASE/GATE_BASE SHAs, the full a-i census with raw commands and output, gate closure (`GATE_MODULES`, `CACHE_SERIAL`), and the planning-vs-fresh drift log.
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` — 8 new `@Test` functions (now 18 total), pinning the flat shape's current behavior.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking gap in the plan's own grep] Census item (b) missed the `simpleName` `.copy()` site because of an implicit-receiver call**
- **Found during:** Task 1, census item b
- **Issue:** The plan's literal grep (`\.copy\([^)]*\bsimpleName =`) requires a leading dot before `copy(`. `NestedClassRouting.kt:89`'s `copy(simpleName = renames.getValue(simpleName))` is called with an implicit `this` receiver inside a `KTypeRef.renamed()` extension function, so it has no leading dot and the grep missed it.
- **Fix:** Ran a second, dot-optional grep (`\bcopy\([^)]*\bsimpleName =`), found the site, confirmed it matches the planning-time bracket's expectation (`NestedClassRouting.kt:89 simpleName`), and recorded both greps and the finding in the evidence file's item (b).
- **Files modified:** `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` only — no source change.
- **Commit:** `ec918c66`

### Auth gates

None.

### Foreign-dirty disclosure

40 tracked foreign-dirty entries at plan start (37 modified test/build files across `kettle-compiler-plugin`,
`kettle-consumer(-support)`, `kettle-gradle-plugin`, `kettle-mapper`, `kettle-metadata-frontend`,
`kettle-tasty-emitter`, `kettle-testkit`, plus 2 `.planning/milestones/` doc edits, plus the staged
`kettle-util/.../IO.kt` rename) belonging to a different, concurrently-running session; grew to 43 by plan end
as an unrelated Phase 137 session added 4 more untracked files under its own `.planning/phases/137-.../`
directory. None of these were staged, inspected-as-ours, reverted, or committed by this plan — confirmed by
`git diff --cached --stat` before every commit and a final `git status --short -- kettle-util/.../IO.kt`
showing it unchanged (`AM`, exactly as found) after this plan's last commit.

## Self-Check: PASSED

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` — FOUND
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` — FOUND, contains 18 `@Test` functions (10 pre-existing + 8 new)
- Commit `ec918c66` (docs(135-01): record KTypeRef census and gate closure) — FOUND in `git log --oneline --all`
- Commit `2bac46b2` (test(135-01): pin KTypeRef flat-shape behavior) — FOUND in `git log --oneline --all`
- Commit `c2aa481c` (docs(135-01): record GATE_BASE and pins) — FOUND in `git log --oneline --all`
- `GATE_BASE: 2bac46b2d508b98d5ae1892d4627732f357b70cd` in the evidence file matches the `test(135-01)` commit SHA exactly
- Re-ran `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest" --rerun` in a detached worktree at `GATE_BASE`: `BUILD SUCCESSFUL in 4s`; JUnit XML `tests=18 failures=0 errors=0` (`KTypeRefTest`) and `tests=41 failures=0 errors=0` (`KotlinDeclsTest`)
- `git diff HEAD~2 HEAD -- '*/src/main/*'` — empty (no production code touched)
- `git diff --name-only HEAD~2 HEAD` — exactly `135-GATE-EVIDENCE.md` and `KTypeRefTest.kt`
- `git worktree list` — shows only the main tree, no leftover `wt-135-01`
- `git status --short -- kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` — `AM`, unchanged from plan start
