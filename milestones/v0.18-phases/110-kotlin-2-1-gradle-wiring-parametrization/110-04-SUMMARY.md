---
phase: 110-kotlin-2-1-gradle-wiring-parametrization
plan: 04
subsystem: build
tags: [gradle, kotlin-version-matrix, gate, validation]

# Dependency graph
requires:
  - phase: 110-01
    provides: the shared registerKotlinLineTestTask function and its 19/20/24 call sites
  - phase: 110-02
    provides: the author-side testKt21 line (598/0) and the embeddableCompilerOnlyAtTestRuntime fix
  - phase: 110-03
    provides: the consumer-side kt21 skew-fixture proof (both cases OUTCOME (a) CONSUMED CORRECTLY)
provides:
  - a fresh, same-tree four-line gate (testKt19/20/21/24) proving every baseline still holds
  - 110-GATE-EVIDENCE.md with a PASS verdict and per-success-criterion evidence
  - a finalized 110-VALIDATION.md (status complete, every row green, kctfork 0.7.1 corrected)
  - a Scope Decision hand-off list (testAllKotlinLines, CI grep gates, docs/COMPATIBILITY.md,
    printResolvedVersions) for Phase 113
affects: [111, 112, 113]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-closing gate: re-run every line fresh on the final tree in one session, diff each against
       its own prior-plan baseline file, and cite only the fresh diff -- never re-cite an earlier plan's
       measurement as the phase's own proof."

key-files:
  created:
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/gate-testKt19.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/gate-testKt20.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/gate-testKt21.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/gate-testKt24.txt
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-GATE-EVIDENCE.md
  modified:
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-VALIDATION.md
    - .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/deferred-items.md

key-decisions:
  - "No source, build, or ledger file was touched in this plan (pure gate-and-document plan, per its own
     hard scope guard); every verdict rests on a fresh --rerun run, not a re-cite of an earlier plan's log."
  - "110-VALIDATION.md's kctfork-core-kt21 reference corrected from the planning-time 0.7.0 guess to the
     real, shipped 0.7.1 pin, matching gradle/libs.versions.toml at HEAD."

requirements-completed: [KTMATRIX-02, KTMATRIX-05]

# Metrics
duration: ~40min
completed: 2026-11-04
---

# Phase 110 Plan 04: Phase-Closing Four-Line Gate and Validation Finalization Summary

**Fresh, same-tree `--rerun` of testKt19/testKt20/testKt21/testKt24 reproduced every established baseline
byte-for-byte, closing the phase with a PASS-verdict gate record and a finalized validation contract.**

This is Phase 110's closing plan. It changed no source, build script, or exclusion ledger -- its only job
was to re-measure all four Kotlin-line test tasks fresh on the tree left by plans 110-01/02/03, confirm
nothing had drifted, and write the phase's permanent evidence and hand-off record.

## Performance

- **Duration:** ~40 min (tree check + config-cache dry-run + four sequential `--rerun` gates + evidence
  writing)
- **Started:** 2026-11-04T03:46:00+01:00 (approx)
- **Completed:** 2026-11-04T04:32:19+01:00
- **Tasks:** 2
- **Files modified:** 4 new evidence files + 1 new GATE-EVIDENCE.md + 2 finalized docs

## Accomplishments

- Confirmed the tree fingerprint (`git diff HEAD -- . ':(exclude).planning' | shasum -a 256` =
  `ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5`) matched plan 110-01's recorded value
  exactly, and stayed fixed across the whole gate run -- the only uncommitted edit in the tree
  (`kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt`) never moved and was never staged.
- `--dry-run` across all four line tasks plus `:test`/`:kettle-testkit:test`: `BUILD SUCCESSFUL in 4s`,
  zero configuration-cache-problem lines.
- Ran all four `testKtNN --rerun` tasks strictly one at a time, each freshness-checked (0 stale XML files)
  and diffed against its established baseline:
  - `testKt19`: `BUILD FAILED in 9m 23s`, `tests=579 failures=2 errors=0 skipped=0` -- EMPTY diff vs
    `testKt19-pre.txt`
  - `testKt20`: `BUILD FAILED in 9m 18s`, `tests=593 failures=2 errors=0 skipped=0` -- EMPTY diff vs
    `testKt20-pre.txt`
  - `testKt24`: `BUILD SUCCESSFUL in 11m 17s`, `tests=666 failures=0 errors=0 skipped=0` -- EMPTY diff vs
    `testKt24-pre.txt`
  - `testKt21`: `BUILD SUCCESSFUL in 9m 28s`, `tests=598 failures=0 errors=0 skipped=0` -- EMPTY diff vs
    `testKt21-final.txt`
- Ran the scope-guard diff from the parent of 110-01's first commit to HEAD: `docs`, `.github`,
  `build.gradle.kts`, `buildSrc`, `README.md`, and all three pre-existing `kt19.txt`/`kt20.txt`/`kt24.txt`
  ledgers show zero diff; the `testAllKotlinLines` block in `build.gradle.kts` shows zero added/removed
  lines; the only `src/main`-adjacent files touched across the whole phase are the three expected
  comment-only compat-seam edits (`MessageCollectorCompat.kt`, `RegistrarCompat.kt`, `IrCompat.kt`, each a
  1-line range-comment widening, confirmed by reading the actual diff); `IrParameterKind` does not appear
  in `compatPre22`/`compatKt20`.
- Wrote `110-GATE-EVIDENCE.md`: `PHASE110-GATE: PASS (disclosed: none)`, one section per ROADMAP success
  criterion (SC1 shared mechanism, SC2 2.1.21+kctfork-0.7.1 author+consumer measured, SC3 kt21.txt
  empirical, SC4 one call per new line), plus the configuration-cache verdict and a Disclosures section.
- Finalized `110-VALIDATION.md`: `status: complete`, `wave_0_complete: true`, every Per-Task Verification
  Map row flipped to `✅ green`, every Wave 0 checklist item ticked (with the compat-seam reuse decision
  and the `0.7.0 -> 0.7.1` kctfork correction recorded explicitly), and new "Measured results" / "Scope
  Decision" sections.
- Appended a "Handed to the CI/docs wrap-up phase" section to `deferred-items.md`, naming
  `testAllKotlinLines`, the CI grep gates, `docs/COMPATIBILITY.md`, and `printResolvedVersions` --
  identical to the Scope Decision text in both other documents.

## Task Commits

1. **Task 1: Fresh four-line gate on the final tree** - `7a32fa12` (test)
2. **Task 2: Write 110-GATE-EVIDENCE.md, finalize 110-VALIDATION.md, run the scope-guard diff** - `4973c2e7` (docs)

## Files Created/Modified

- `.planning/.../evidence/gate-testKt19.txt` / `gate-testKt20.txt` / `gate-testKt21.txt` / `gate-testKt24.txt`
  (new) - fresh per-testcase listings, each byte-identical to its own established baseline
- `.planning/.../110-GATE-EVIDENCE.md` (new) - the phase's PASS-verdict evidence record
- `.planning/.../110-VALIDATION.md` (finalized) - `status: complete`, all rows green, Measured results +
  Scope Decision sections
- `.planning/.../deferred-items.md` (appended) - the CI/docs wrap-up hand-off list

## Decisions Made

See `key-decisions` in the frontmatter. In short: this plan is pure gate-and-document, no engine or build
edits; and `110-VALIDATION.md`'s kctfork reference is corrected from the planning-time `0.7.0` guess to the
real `0.7.1` pin that plan 110-02 measured and shipped.

## Deviations from Plan

None -- plan executed exactly as written. Every acceptance criterion in both tasks was met on the first
attempt: no flaky case, no tree-fingerprint drift, no scope-guard violation, no detached-worktree
reproduction needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Both author-side and consumer-side measurements for the Kotlin 2.1.x line are reproduced fresh on the
  final tree, and the three pre-existing lines (19/20/24) are confirmed unperturbed by the whole phase's
  work (refactor + new line + classpath fix + compat-seam comment widening).
- Phase 110 is ready to close: `110-GATE-EVIDENCE.md` and the finalized `110-VALIDATION.md` are the
  permanent record a milestone audit or Phase 111/112/113 planner can cite directly.
- `KTMATRIX-02` and `KTMATRIX-05` are ticked in `REQUIREMENTS.md` by this plan's own closing-plan authority
  (per the phase's multi-plan requirement-tick convention: only the closing plan ticks a requirement that
  spans plans), with the traceability table and coverage counts updated in the same pass.
- Phase 111 (Kotlin 2.2.x line) can start its own research and planning next; it depends only on Phase 110
  (reuses the parametrized Gradle helper), which is now closed.

---
*Phase: 110-kotlin-2-1-gradle-wiring-parametrization*
*Completed: 2026-11-04*

## Self-Check: PASSED

- `git cat-file -e 7a32fa12` and `git cat-file -e 4973c2e7` both resolve.
- All five cited key-files exist on disk at HEAD under
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/`.
- `head -1` of each `gate-testKt*.txt` matches the TOTAL line quoted above; each `diff` against its cited
  baseline file is empty (re-confirmed at write time).
- `grep -E 'PHASE110-GATE: (PASS|FAIL)' 110-GATE-EVIDENCE.md` matches `PASS`.
- `grep -E '^(status|wave_0_complete|nyquist_compliant):' 110-VALIDATION.md` shows `complete`/`true`/`true`.
- `awk '/^\| 110-0[1-4]-0[0-9] / && \/⬜\//' 110-VALIDATION.md | wc -l` = 0.
