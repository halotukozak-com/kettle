---
phase: 74-ground-truth-spike-kotlin-version-compatibility
plan: 03
subsystem: testing
tags: [kotlin, kctfork, compiler-plugin, ir, gradle, kspike, kotlin-version-matrix]

# Dependency graph
requires:
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-01)
    provides: "Javap-verified compat patches (74-01-compat-1.9.25.patch, 74-01-compat-2.0.21.patch) that reach a
      green kettle-compiler-plugin/src/main compile against the forced compiler lines -- this plan's own
      compile step depends on applying them first"
provides:
  - "Real, in-process kctfork-driven measurements (not CHANGELOG citations) that kctfork 0.4.1<->1.9.23/1.9.25
    and kctfork 0.6.0<->2.0.21 both resolve exactly as documented and are free of UNCLEAN-API-FAILURE symptoms
    on their paired lines"
  - "A clean cross-major negative control: kctfork 0.13.0 forced onto 1.9.25 throws a hard NoSuchMethodError
    (K2JVMCompilerArguments.setJvmDefaultStable) before any Kettle logic runs, proving per-line kctfork pinning
    is load-bearing"
  - "A newly-surfaced, previously-unmeasured ceiling: KettleCompilation.run's inheritClassPath=true structurally
    couples every forced-older-compiler leg to kotlin-stdlib's real 2.4.0 metadata version, so none of
    L1/L2/L3 reach Kettle's own plugin logic in this repo's CURRENT module-graph shape -- a measurement
    ceiling distinct from both kctfork-API-uncleanliness and genuine IR-vs-metadata behavioural divergence"
  - "Two throwaway harness patches (74-03-harness-0.4.1.patch: 1 file/2 lines, a protected-set test fix;
    74-03-harness-0.6.0.patch: no edits needed) plus a full per-file test-exclusion ledger (4-5 deleted
    non-protected test files per leg, each with its first e: line recorded)"
affects: [75-ground-truth-spike-kgp-lockstep-and-runtime-correctness, 76-kotlin-version-matrix-implementation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Five-leg kctfork differential measurement (L0 baseline, L1 natural pairing, L2 same-minor-line force,
      L3 exact-match pairing, CTL cross-major negative control), each prepared in the SAME reused detached
      worktree via git apply + reset between legs, never a fresh worktree per leg"
    - "Protected-set vs non-protected test-file triage during a forced-compiler compile: fix protected-set
      files minimally (reusing 74-01's own javap-verified accessor mappings), delete non-protected files and
      record their first e: line -- never delete or weaken a protected-set assertion"

key-files:
  created:
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-kctfork-drive.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.4.1.patch
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.6.0.patch
  modified: []

key-decisions:
  - "Classified the L1/L2/L3 failure mode as KSPIKE02-<leg>-FAILURE-KIND: COMPILE (a real Kotlin compile error,
    the metadata-version-ceiling message is quoted verbatim), not UNCLEAN-API-FAILURE (no NoSuchMethodError/
    NoClassDefFoundError/ClassCastException/AbstractMethodError/IncompatibleClassChangeError occurred) and not
    ASSERTION (no genuine IR-vs-metadata behavioural divergence was ever reached) -- distinguishing a NEW,
    third failure axis the plan's own two-bucket classification didn't anticipate, and explaining the
    distinction explicitly in the Interpretation section rather than silently forcing it into one bucket"
  - "Did not attempt to additionally force kotlin-stdlib or upstream project dependencies (kettle-model/
    kettle-mapper/kettle-tasty-emitter/kettle-util) down to the same compiler line to work around the
    classpath/metadata ceiling -- that would be an architectural change to the measurement apparatus itself
    (and 74-02 already separately measured that several of those modules' own sources fail to compile at
    1.9.25/2.0.21 even under matching KGP), so this plan reports the ceiling as a measured finding for
    Phase 76 to scope, rather than routing around it"
  - "Reused the identical DataClassIrOriginTest.kt fix and file-deletion set across L1/L2/CTL (all share the
    1.9.x pre-unification IR shape per 74-01's own javap findings) instead of re-deriving it three times,
    confirming byte-for-byte identical diffs rather than assuming identity"

patterns-established: []

requirements-completed: [KSPIKE-02]

# Metrics
duration: ~40min
completed: 2026-10-08
---

# Phase 74 Plan 03: kctfork Driving KettlePluginRegistrar Spike (0.4.1/1.9.x, 0.6.0/2.0.21) Summary

**Real in-process kctfork measurements confirm both documented pairings (0.4.1<->1.9.23/1.9.25, 0.6.0<->2.0.21)
are free of kctfork-API-uncleanliness and that per-line pinning is genuinely load-bearing (the cross-major
control throws a hard NoSuchMethodError), but surface a NEW, distinct ceiling -- `inheritClassPath=true`
couples every forced-older-compiler leg to kotlin-stdlib's real 2.4.0 metadata version, so no forced-older leg
actually reaches Kettle's own plugin logic in this repo's current module-graph shape.**

## Performance

- **Duration:** ~40 min
- **Completed:** 2026-10-08
- **Tasks:** 2/2 completed
- **Files modified:** 3 created (evidence only; zero files under any module's `src/` or any build file touched
  in the real checkout)

## Accomplishments

- Measured, with a real in-process kctfork drive in a dedicated detached worktree, that kctfork `0.4.1` resolves
  its natural `kotlin-compiler-embeddable:1.9.23` exactly as documented, that forcing it UP to `1.9.25` resolves
  cleanly too (`kotlin-compiler-embeddable:1.9.23 -> 1.9.25`), and that kctfork `0.6.0` resolves its exact-match
  `kotlin-compiler-embeddable:2.0.21` -- all three real dependency-resolution proofs, not CHANGELOG citations.
- Proved the 1.9.23-to-1.9.25 force is API-compatibility-clean: L1 and L2 produced byte-identical per-class
  pass/fail outcomes, failure shapes, and exception types, and the SAME 2-line protected-set test harness fix
  applied identically to both (`KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`).
- Ran the cross-major negative control (kctfork 0.13.0 forced onto 1.9.25, kctfork itself NOT forced) and got a
  clean, unambiguous `UNCLEAN-API-FAILURE`: `NoSuchMethodError:
  'void org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments.setJvmDefaultStable(java.lang.String)'`
  thrown from kctfork's own compiled-in call before any Kettle logic runs -- proof that a single kctfork release
  genuinely cannot drive both an old and a new compiler jar, confirming per-line pinning is necessary, not
  cosmetic.
- Surfaced a new, previously-unmeasured finding: none of L1 (1.9.23/0.4.1), L2 (1.9.25-forced/0.4.1), or L3
  (2.0.21/0.6.0) actually reach a clean PASS on any of the three probe classes, despite zero
  `UNCLEAN-API-FAILURE` symptoms on any of them. The real, measured root cause is `KettleCompilation.run`'s
  `inheritClassPath = true` putting the WHOLE test JVM classpath -- including `kotlin-stdlib-2.4.0.jar` and
  every dependency module's jar, all compiled by the repo's own KGP 2.4.0 pin since this plan's init-script
  force is deliberately scoped to only `:kettle-compiler-plugin`'s own configs -- in front of the forced-DOWN
  in-process `kotlinc`, whose own metadata reader has a hard ceiling below 2.4.0 (quoted verbatim: `"can read
  versions up to 2.0.0"`). Every compile attempt, even a bare `class Foo`, fails during classpath/stdlib
  resolution before Kettle's plugin ever runs. This is a THIRD failure axis distinct from both
  `UNCLEAN-API-FAILURE` and genuine behavioural `ASSERTION` divergence, classified `KSPIKE02-<leg>-FAILURE-KIND:
  COMPILE` and explained explicitly rather than mis-bucketed.
- Recorded every harness edit and test-file exclusion needed to reach a green `compileTestKotlin` per leg: a
  2-line protected-set fix to `DataClassIrOriginTest.kt` (removing an `UnsafeDuringIrConstructionAPI` opt-in
  genuinely absent as a class on 1.9.x, reusing 74-01's own javap-verified finding) for L1/L2/CTL, zero edits
  needed for L3 (2.0.21 has that class), and 4-5 non-protected test files deleted per leg (each with its first
  `e:` line quoted verbatim in the transcript) -- never touching or deleting a protected-set file's assertions.

## Task Commits

Both tasks' work landed in a single commit, per the plan's own instruction (Task 2's `<action>` specifies the
one commit covering both the Task 1 preparation artifacts and the Task 2 results transcript):

1. **Task 1 + Task 2: measure kctfork 0.4.1/0.6.0 driving KettlePluginRegistrar across 5 legs** - `1156ccee` (docs)

_No TDD tasks in this plan (pure measurement/evidence plan, type="auto" both tasks)._

## Files Created/Modified

- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-kctfork-drive.txt` - Full
  transcript: setup, per-leg preparation (patches applied, harness edits, deleted-file ledger with first `e:`
  lines), per-leg dependency-resolution proofs, the results table (5 legs x 3 probe classes), verbatim failure
  excerpts with first-exception classification, the full `KSPIKE02-*` machine-readable block, and the
  Interpretation section explaining the newly-surfaced classpath/metadata-ceiling finding
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.4.1.patch` - Real
  `git diff` (1 file, `DataClassIrOriginTest.kt`, 2 deletions) needed to reach a green `compileTestKotlin` on
  the kctfork-0.4.1-paired legs (L1/L2), scoped entirely to `kettle-compiler-plugin/src/test/`
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.6.0.patch` - The
  marker line `# no harness patch needed` (L3/2.0.21 needed zero protected-set edits)

No files under `kettle-compiler-plugin/src/`, any other module's `src/`, or any build file were modified in the
REAL checkout -- every edit happened in a scratch detached worktree (`${TMPDIR}/kettle-kspike-74-03`), reset
with `git checkout -- . && git clean -fdq -- kettle-compiler-plugin/src` between legs and removed with
`git worktree remove --force` at the end. Confirmed via `git status --porcelain -- kettle-compiler-plugin/` on
the real checkout after every leg and after the final commit.

## Decisions Made

- Classified the L1/L2/L3 failure mode as `COMPILE` (quoting the real underlying Kotlin compile error) rather
  than forcing it into the plan's `UNCLEAN-API-FAILURE`/`ASSERTION` two-bucket scheme, since neither bucket
  honestly describes a metadata-version-ceiling classpath failure -- and documented the distinction explicitly
  in the transcript's Interpretation section so a future reader does not conflate this with either a genuine
  kctfork-driving defect or a Kettle behavioural bug.
- Did not attempt to additionally force `kotlin-stdlib` or upstream project dependencies down to the same
  compiler line to work around the classpath ceiling -- that would change what this plan's own init-script
  scope (`:kettle-compiler-plugin` only, per 74-01's own design and this plan's `key_links`) is measuring, and
  74-02 already separately found several of those modules fail to even compile their OWN sources at 1.9.25/
  2.0.21 under matching KGP, so a clean workaround isn't available without upstream source changes Phase 76
  must scope, not this plan.
- Reused the identical `DataClassIrOriginTest.kt` fix and non-protected-file deletion set across L1/L2/CTL
  (all three share the 1.9.x pre-unification IR shape per 74-01's own javap findings) rather than re-deriving
  it independently three times -- confirmed byte-identical via `git diff` rather than assumed.

## Deviations from Plan

**None at the Rule 1-4 level** -- this is a pure measurement plan and every corrective action taken (the
2-line `DataClassIrOriginTest.kt` fix, the per-leg test-file deletions) was an explicit, in-plan-scope action
the task itself describes (fix protected-set files / delete non-protected files), not an unplanned deviation.

The one judgment call worth flagging explicitly: the plan's own `KSPIKE02-<leg>-FAILURE-KIND` enum
(`none|UNCLEAN-API-FAILURE|ASSERTION|COMPILE|BLOCKED`) already includes `COMPILE` as a valid value, so
classifying the classpath/metadata-ceiling finding that way required no deviation from the plan's own schema --
only a clear explanation (in Interpretation) of WHY it is `COMPILE` and not the other two buckets, since the
plan's prose mostly anticipates `UNCLEAN-API-FAILURE` vs `ASSERTION` as the two live outcomes.

## Issues Encountered

- The dominant, and most consequential, issue encountered was the classpath/metadata-version ceiling itself
  (see Accomplishments) -- not a blocker to completing THIS plan (every acceptance criterion and machine-readable
  key was still produced honestly), but a significant new input for Phase 76's scoping that this plan's own
  "Limit" paragraph flags for weighing against plan 74-04's broader census before any matrix-architecture
  decision is made.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 74-04 (the fuller test census across the ~130-file suite) can now reuse this plan's own harness patches
  (`74-03-harness-0.4.1.patch`, `74-03-harness-0.6.0.patch`) and exclusion ledger as a starting point, but
  should expect the SAME classpath/metadata-ceiling finding to recur across a much larger fraction of the suite
  than just these 3 probe classes, since the root cause (`inheritClassPath=true` + the repo's single KGP 2.4.0
  pin) is structural, not test-specific.
- Plan 74-05's `74-VERDICT.md` synthesis now has three ground-truth inputs available: 74-01 (compiler-API
  isolation), 74-02 (module-graph/KGP lockstep -- independently found several modules fail to compile at
  1.9.25/2.0.21), and this plan (kctfork-driving + the NEW classpath/metadata-ceiling finding) -- all three
  point toward the same conclusion that a clean multi-Kotlin-version acceptance-test matrix needs either a real
  per-major-version source split upstream of `kettle-compiler-plugin`, or an acceptance-test fixture set that
  does not `inheritClassPath` from this repo's own 2.4.0-compiled artifacts at all.
- No blockers. `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were deliberately left untouched by this plan's own
  task content (per its explicit "No verdict, no bookkeeping edits" scope note) aside from the bookkeeping this
  executor performs below.

---
*Phase: 74-ground-truth-spike-kotlin-version-compatibility*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 3 evidence files + this SUMMARY.md confirmed present via `[ -f ... ]`; the task commit (`1156ccee`)
confirmed present via `git log --oneline --all`.
