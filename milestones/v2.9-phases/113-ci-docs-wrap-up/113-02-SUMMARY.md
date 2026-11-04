---
phase: 113-ci-docs-wrap-up
plan: 02
subsystem: docs
tags: [kotlin-version-matrix, kctfork, compatibility-table, gradle, ci-grep-gate]

# Dependency graph
requires:
  - phase: 113-ci-docs-wrap-up (plan 01)
    provides: all seven CI gate-run evidence files (gate-testKt19..24.txt, gate-test-default.txt,
      current-line-classpath.txt, print-resolved-versions.txt) under this phase's evidence/ directory
provides:
  - docs/COMPATIBILITY.md with a seven-row table (1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.21,
    2.5.0-Beta2) of measured, traceable author-side/consumer-side test counts
  - docs/COMPATIBILITY.md's "Known gap: the current line's in-process compiler" disclosure of the
    kctfork 0.14.0 / kotlin-compiler-embeddable:2.4.20 skew, with the measured classpath quoted
  - docs/version-configuration.md's Kotlin-line sections rewritten for six frozen lines, six compat-seam
    directories, and the per-line kctfork pin/flag table
  - README.md's kctfork toolchain row and gradle.properties key table naming all six older lines
  - evidence/doc-counts.txt tracing every COMPATIBILITY.md number to its source file
affects: [113-03-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ledger_counts.py: cross-checks a kotlin-line-exclusions ledger against a full-suite gate-test-*.txt
       listing by matching class/method names (minus trailing parameter suffixes), used to validate
       CONSTRUCT-ABSENT/K1-BEHAVIOURAL breakdowns before trusting them for a doc table"

key-files:
  created:
    - .planning/phases/113-ci-docs-wrap-up/evidence/doc-counts.txt
  modified:
    - docs/COMPATIBILITY.md
    - docs/version-configuration.md
    - README.md

key-decisions:
  - "Corrected the 1.9.25/2.0.21 rows' stale 514/528-run counts to the freshly measured 579/593, beyond
     the plan's originally named scope of the four new 2.1-2.4 rows and the 601->666 current-line fix --
     the plan's own objective section pre-identified this as the same class of value-only correction,
     using plan 01's own fresh gate evidence, so it was treated as in-scope rather than a deviation."
  - "Trusted the ledger_counts.py script's kt19/kt20 breakdowns only after it reproduced kt21/kt22/kt23's
     already-published breakdowns byte-for-byte with zero UNMATCHED lines; both kt19 and kt20 cross-checks
     (CONSTRUCT-ABSENT + K1-BEHAVIOURAL == excluded) held, so both were written into the table as measured
     breakdowns rather than falling back to plain arithmetic."

requirements-completed: [KTMATRIX-07, KTMATRIX-09]

# Metrics
duration: ~25min
completed: 2026-11-04
---

# Phase 113 Plan 02: Rewrite COMPATIBILITY.md, version-configuration.md and README for the real six-line matrix Summary

**Rewrote `docs/COMPATIBILITY.md` to a seven-row measured table (every author-side cell traced through a
new `doc-counts.txt` to a committed evidence file), disclosed the current line's kctfork-vs-pin compiler
skew with the measured classpath, and rewrote `docs/version-configuration.md`'s Kotlin-line sections and
README's kctfork/key-table rows for all six frozen lines instead of the stale two/three-line description.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-11-04
- **Tasks:** 2/2 completed
- **Files modified:** 3 docs + 1 new evidence file (4 total across 2 commits)

## Accomplishments

- `docs/COMPATIBILITY.md`'s table now has one row per tested Kotlin line (`1.9.25`, `2.0.21`, `2.1.21`,
  `2.2.21`, `2.3.21`, `2.4.21`, current `2.5.0-Beta2`), every author-side cell in the "N run, M excluded
  (breakdown), K files not compiled" shape with numbers traced in `doc-counts.txt` to a measured evidence
  file: `598`/`68` (65 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL), `629`/`37` (1+3+33), `665`/`1`, `666`/`0`, and
  the current line's `666` (not the stale `601`).
- Beyond the plan's named four new rows, corrected the 1.9.25/2.0.21 rows from the stale `514`/`528 run`
  claims to the freshly measured `579`/`593 run`, each disclosing the two known
  `ResultValueClassRuntimeRoundTripTest` failures, with excluded totals (`74` = 57+17, `60` = 57+3) derived
  by arithmetic (`666 - run - API-ABSENT testcases`) and cross-checked against the ledger breakdown.
- Consumer-side cells now say "tested" only where a real-kotlinc skew fixture exists (1.9.25, 2.0.21,
  2.1.21, current) and "not tested (no real-kotlinc fixture for this line)" for 2.2.21/2.3.21/2.4.21.
- Added `## Known gap: the current line's in-process compiler`, quoting the measured
  `testRuntimeClasspath` tree (`kotlin-compiler:2.5.0-Beta2` next to kctfork 0.14.0's own unforced
  `kotlin-compiler-embeddable:2.4.20`) and the command that produced it, stating plainly that no kctfork
  release targets Kotlin 2.5.x yet and that this is a disclosed, left-open gap.
- `docs/version-configuration.md`'s "The knobs" table, "Checking what a build resolved", "The Kotlin test
  matrix: what runs where", "CI layout and Maven Central rate limits" and "Bumping the Kotlin version"
  sections now describe six frozen lines (not three), a per-line task/kctfork-pin/compat-seam/flag table,
  the full seam-directory table (six directories, which lines compile each), the forced-exact-patch
  override mechanism, and a "Known ceiling" paragraph stating the ceiling is already exceeded on the
  current line today. The three sections the plan required to stay byte-identical ("Deliberately NOT a
  knob", "Why 3.LTS / 3.NEXT are not usable", "Bumping the Scala 3 LTS floor") are confirmed unchanged by
  a direct `diff` against each section's text at commit `452e0176`.
- `README.md`'s kctfork toolchain row now names all six per-line pins
  (`0.4.1`/`0.6.0`/`0.7.1`/`0.9.0`/`0.12.1`/`0.14.0`), and the `gradle.properties` key table gained four new
  rows (`kettleKotlinLine21Version`..`kettleKotlinLine24Version`) in the same wording as the existing 19/20
  rows.
- The CI compat-table gate, extracted verbatim from `.github/workflows/ci.yml` via the plan's own
  `gate_script` helper, exits `0` against the rewritten `docs/COMPATIBILITY.md`.
- `$EV/doc-counts.txt` records the `ledger_counts.py` script's validation run (kt21/kt22/kt23 reproduced
  exactly, zero `UNMATCHED` lines) before trusting it for kt19/kt20, both kt19/kt20 `cross_check` lines, and
  every other number's source file.

## Task Commits

Each task was committed atomically, by explicit pathspec (never `git add -A`/`git add .`):

1. **Task 1: Derive every table number; rewrite docs/COMPATIBILITY.md; fix README.md's kctfork row and key
   table** - `3093b0fb` (docs)
2. **Task 2: Rewrite docs/version-configuration.md's Kotlin-line sections for six lines and six seam
   directories** - `b3f17bad` (docs)

Each `git show --stat --format= <hash>` lists exactly the files that task's `<files>` block named; no
foreign dirty/staged file (the concurrent peer session's `kettle-tasty-emitter/.../classfile/*` work, its
test-file edits, `kettle-util/Name.kt`, or its staged `asm/*.kt` files) was ever staged, stashed, reset, or
swept into either commit -- confirmed by `git diff --stat 76dcaed7..HEAD -- . ':(exclude).planning'`
listing exactly `README.md`, `docs/COMPATIBILITY.md`, `docs/version-configuration.md`.

**No plan-metadata commit was made for STATE.md/ROADMAP.md/REQUIREMENTS.md** -- this plan's own `<output>`
and the standing project rule both assign that bookkeeping to the phase's closing plan, 113-03.

## Files Created/Modified

- `docs/COMPATIBILITY.md` - seven-row measured table, "Known gap" skew disclosure, updated "Not covered"
  and "How CI runs the matrix" sections, "What representative line means" naming all six older lines.
- `docs/version-configuration.md` - "The knobs" table (ten rows), "Checking what a build resolved" (seven-
  entry matrix), "The Kotlin test matrix: what runs where" (per-line task/pin/seam/flag table, seam-
  directory table, ledger description, link to COMPATIBILITY.md for counts), "CI layout and Maven Central
  rate limits" (full six-task command), "Bumping the Kotlin version" (six frozen keys, full CI command,
  `compatKt24`+`compatPluginIdOverride` breakage note, "Known ceiling" already-exceeded disclosure).
- `README.md` - kctfork row with all six per-line pins; four new `gradle.properties` key-table rows.
- `.planning/phases/113-ci-docs-wrap-up/evidence/doc-counts.txt` - every table number traced to its source
  evidence file or to arithmetic on those files, with both kt19/kt20 `cross_check` lines and the
  `ledger_counts.py` validation run against kt21/kt22/kt23.

## Decisions Made

- **1.9.25/2.0.21 row correction treated as in-scope, not a deviation:** the plan's own objective section
  named this exact correction ("the same kind of value-only fix as `601 -> 666`") before execution started,
  so it was made as planned work, documented in the frontmatter's `key-decisions` rather than under
  "Deviations from Plan".
- **ledger_counts.py trust gate:** the script was run against kt21/kt22/kt23 first and only trusted for
  kt19/kt20 after reproducing all three published breakdowns exactly with zero `UNMATCHED` lines, per the
  plan's own instruction; both kt19/kt20 cross-checks then held, so their breakdowns are measured, not
  assumed.

## Deviations from Plan

None - plan executed exactly as written, including its own named exception (the 1.9.25/2.0.21 row
correction, pre-identified in the plan's objective section as in-scope).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `docs/COMPATIBILITY.md`, `docs/version-configuration.md` and `README.md` all describe the real six-line
  matrix with measured, traceable numbers; the CI compat-table gate passes locally against the rewritten
  table.
- `evidence/doc-counts.txt` is committed and available for 113-03's own validation/closing checks.
- REQUIREMENTS.md, STATE.md and ROADMAP.md bookkeeping for KTMATRIX-07/KTMATRIX-09 is left for 113-03, as
  this plan's own `<output>` and the standing project convention specify.

## Self-Check

- Commits resolve: `3093b0fb` FOUND, `b3f17bad` FOUND.
- All claimed files exist on disk: `docs/COMPATIBILITY.md`, `docs/version-configuration.md`, `README.md`,
  `.planning/phases/113-ci-docs-wrap-up/evidence/doc-counts.txt` -- all FOUND.
- Every number in `docs/COMPATIBILITY.md`'s table (`579`, `593`, `598`, `629`, `665`, `666`, `68`, `37`,
  `74`, `60`) matches its cited evidence file: `gate-testKt19.txt`/`gate-testKt20.txt`'s TOTAL lines read
  exactly `tests=579 failures=2`/`tests=593 failures=2`; `testKt21-counts.txt`/`testKt22-counts.txt`/
  `testKt23-counts.txt` and `109-01-SUMMARY.md` match the 2.1.21/2.2.21/2.3.21/2.4.21 rows exactly.
- The CI compat-table gate, extracted verbatim from `.github/workflows/ci.yml` via the plan's own
  `gate_script` helper, re-run against the final state of the three docs: exits `0`.
- `git diff --stat 76dcaed7..HEAD -- . ':(exclude).planning'` lists exactly the three docs this plan was
  scoped to (`README.md`, `docs/COMPATIBILITY.md`, `docs/version-configuration.md`) -- confirmed, no
  foreign file swept in.
- Neither commit (`3093b0fb`, `b3f17bad`) touched
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` or
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/OpCode.kt` (confirmed via
  `git show --stat --format=` on each, grep count `0` for `classfile`).
- STATE.md, ROADMAP.md and REQUIREMENTS.md were not touched by either commit (neither appears in either
  commit's `--stat` output).

## Self-Check: PASSED

---
*Phase: 113-ci-docs-wrap-up*
*Completed: 2026-11-04*
