---
phase: 126-callback-hell-reduction
plan: 03
subsystem: consumer
tags: [kotlin, refactor, callback-hell, zipfile, extract-helper]

# Dependency graph
requires: []
provides:
  - "explodeIntoWorkDir: a private top-level-of-object helper in DerivedJarAssembler holding the verbatim COPY-FIRST ZipFile explode logic"
affects: [126-05 (phase gate closing CALLBACK-04)]

# Tech tracking
tech-stack:
  added: []
  patterns: ["named private helper extracted from an orchestration function, placed beside its sibling I/O helper (writeJarDeterministically)"]

key-files:
  created: []
  modified:
    - kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt

key-decisions:
  - "Helper placed directly above writeJarDeterministically, inside object DerivedJarAssembler, as a plain private fun -- no local-type capture constraint applies here (unlike CALLBACK-05's ModuleMapping case), since the block reads only plainJar/work and writes only under work."
  - "The 4-line COPY-FIRST comment moved verbatim with the block, once, directly above the new private fun; the call site in assembleFromModule carries no comment -- the function name carries it."

requirements-completed: [CALLBACK-04]

# Metrics
duration: ~15min
completed: 2026-11-06
---

# Phase 126 Plan 03: Extract DerivedJarAssembler explodeIntoWorkDir Summary

**Extracted the COPY-FIRST `ZipFile`/signature-stripping explode block out of `DerivedJarAssembler.assembleFromModule` into a new named private helper `explodeIntoWorkDir(plainJar, work)`, with zero behavior change.**

## Performance

- **Duration:** ~15 min
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- `explodeIntoWorkDir(plainJar: Path, work: Path)` now holds the verbatim `ZipFile(plainJar.toFile()).use { ... }` block (signature-file skipping, manifest stripping, plain copy), placed in `object DerivedJarAssembler` directly before its sibling `writeJarDeterministically`.
- `assembleFromModule` no longer contains `ZipFile(`, `getInputStream`, or the signed/unsigned `if`/`else` -- it calls the single line `explodeIntoWorkDir(plainJar, work)`.
- Verified byte-for-byte verbatim move of both halves (the 4-line comment and the 22-line block) via `verify_verbatim_move.py` (`hits=1` each).
- Confirmed zero behavior change: `DerivedJarAssemblerTest` (9/9, 0 skipped/failures/errors) identical before and after; `:kettle-consumer:compileKotlin` stayed `BUILD SUCCESSFUL` with 0 `DerivedJarAssembler`-specific warnings both before and after (the one pre-existing `w:` line, `ExperimentalCompilerApi` unresolved, is unrelated and unchanged).

## Task Commits

1. **Task 1: Extract the COPY-FIRST explode block into explodeIntoWorkDir (CALLBACK-04)** - `86ac1378` (refactor)

**Plan metadata:** (this commit, docs)

## Files Created/Modified
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` - extracted `explodeIntoWorkDir` as a new private helper holding the COPY-FIRST explode block verbatim; `assembleFromModule` now calls it as a single named step.

## Decisions Made
- Confirmed the target file via `grep -l "fun assembleFromModule" $(git ls-files '*DerivedJarAssembler.kt')`, which printed only the `kettle-consumer` path -- the 112-line `kettle-testkit` test-support file of the same name was never touched.
- No `context(...)` header or visibility widening needed; the block already read only its own two parameters and wrote only under `work`.

## Deviations from Plan

None - plan executed exactly as written. The interface citation (lines 84-111, re-measured 2026-11-06) matched the live file exactly.

## Before/After Measurements

**Baseline (unmodified DerivedJarAssembler.kt, HEAD before this plan's commit):**
- `DerivedJarAssemblerTest`: `tests=9 skipped=0 failures=0 errors=0`
- `DerivedJarAssembler` compiler warning count (`grep -c '^w: .*DerivedJarAssembler'` on `:kettle-consumer:compileKotlin --rerun`): `0`
- `COPY-FIRST` occurrence count in the file: `2` (the object KDoc's "COPY-FIRST is mandatory" plus the explanatory comment above the block)

**After the change:**
- `DerivedJarAssemblerTest`: `tests=9 skipped=0 failures=0 errors=0` (identical)
- `DerivedJarAssembler` compiler warning count: `0` (unchanged)
- Acceptance-criteria grep: `decl=1 call=1 zipOpen=1 copyFirst=2 inAssemble=0`
- Verbatim-move proof: comment half `VERBATIM 4 hits=1`; block half `VERBATIM 22 hits=1`
- `git show --stat HEAD` lists only `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`, subject `refactor(126-03): extract DerivedJarAssembler COPY-FIRST explode into explodeIntoWorkDir`

One contention note during the baseline measurement pass (not part of this file's own behavior): a `:kettle-consumer:compileKotlin` run hit `NoSuchFileException` under `kettle-mapper/build/classes/kotlin/main/dev` while Plan 04 was mid-edit on `ModuleMapping.kt` in the shared working tree (the documented parallel-wave contention pitfall). Per the plan's own decision, waited 60s and reran once; it then succeeded cleanly. `ModuleMapping.kt` was never read or touched by this plan.

## Issues Encountered
None, beyond the transient parallel-wave compile contention noted above (resolved by a single retry, as the plan anticipated).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
`assembleFromModule` no longer nests `ZipFile`/`getInputStream` inline; the COPY-FIRST logic lives in one named, independently-readable helper, and tests are unchanged. CALLBACK-04 is implemented in one atomic, verified commit. Plan 05 (the phase gate) can now re-run the full before/after proof across all 126-0x plans and tick CALLBACK-04 complete in REQUIREMENTS.md.

---
*Phase: 126-callback-hell-reduction*
*Completed: 2026-11-06*

## Self-Check: PASSED
- FOUND: .planning/phases/126-callback-hell-reduction/126-03-SUMMARY.md
- FOUND: commit 86ac1378
