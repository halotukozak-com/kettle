---
phase: 201-idiom-03-inline-audit
plan: 01
subsystem: audit
tags: [inline, bytecode-size, allocation]
requirements: [IDIOM-03]
key-files:
  created:
    - .planning/phases/201-idiom-03-inline-audit/INLINE-AUDIT.md
metrics:
  completed: 2026-11-17
---

# Phase 201 Plan 01: Inline Audit Summary

Measured list of every inline and higher-order function on `origin/main` (dfa29a731) with `javap` body sizes and call sites, plus a whole-derivation allocation baseline of a median 20.3 MB per derivation.

## Results

- 13 `inline fun` declarations in `kettle-*/src/main` (the 199 census said 36; main already removed the NonEmptyString excess). Sizes 27 to 195 bytes. All verdict keep except `IO.capture` (no main call site, remove-candidate) and `NonEmptyList.map` (call sites not measurable by text).
- 48 non-inline functions with function-type parameters; 4 small add-candidates (isCheck, cast, resolveBacked, filterVerified), all unproven until 201-02 measures per-change allocation.
- Allocation baseline: `getThreadAllocatedBytes` over `ConsumerMain.main` on the kettle-util jar, warm-up 5, N=15, median 20,324,184 B, min 20,071,696, max 20,376,832 (1.5 percent spread).

## Deviations from Plan

None in scope. The plan's "36 census-counted" does not match current main (13); recorded in the audit instead of forcing the number. Gradle was run with `-q` for the jar builds, so `BUILD` lines are absent for those three; the jars exist and were used.

## Commands

git fetch/worktree add; scratch `scan.py` over src/main; `./gradlew --no-daemon :kettle-util:jar`, `:kettle-metadata-frontend:jar`, `:kettle-tasty-emitter:jar`, `:kettle-consumer:jar` (BUILD SUCCESSFUL), `:kettle-consumer:printKettleCp` via a scratch init script; `javap -c -p`; grep call-site counts; `AllocHarness`.

## Not measured

Test call sites, per-function allocation deltas, per-site inlined size, multi-thread allocation, other fixtures, examples/buildSrc. No repo file changed. Scratch worktree remains at the scratchpad `wt-201`.
