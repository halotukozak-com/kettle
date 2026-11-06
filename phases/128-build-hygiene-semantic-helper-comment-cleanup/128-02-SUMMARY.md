---
phase: 128-build-hygiene-semantic-helper-comment-cleanup
plan: 02
subsystem: kettle-mapper
tags: [kotlin, scala3, operator-alias, comment-hygiene, semantic-helper]

requires: []
provides:
  - "NonEmptyString.isUnaryOperatorAliasName extension property, replacing a raw startsWith check"
  - "Comment above synthesizeOperatorAlias's hasParamClause decision compressed from 14 to 3 lines"
affects: [128-04]

tech-stack:
  added: []
  patterns:
    - "Named is*-prefixed Boolean extension property instead of an inline raw startsWith/local val, per kettle-kotlin-idiom-helpers"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt

key-decisions:
  - "Kept the two load-bearing facts from the 14-line comment (scalac rejects a paramful unary alias's bare prefix syntax, proof OperatorOverloadAcceptanceTest; an extension receiver forces hasParamClause = true) and dropped the CaseClassSynthesis/EnumSynthesis analogy, the every-OTHER-member restatement, and the BISECT change-history note, per kettle-code-comment-hygiene."
  - "Placed the new private top-level property immediately above the operator-alias comment block that heads synthesizeOperatorAlias, keeping the block attached to the function it explains."

requirements-completed: [HELPER-01]

duration: 15min
completed: 2026-11-06
---

# Phase 128 Plan 02: Unary Operator-Alias Helper Extraction Summary

**Replaced `FunctionMapping.kt`'s raw `val isUnaryAlias = aliasName.startsWith("unary_")` with a named `NonEmptyString.isUnaryOperatorAliasName` extension property and compressed its 14-line explanatory comment to 3 lines, with zero behavior change.**

## Performance

- **Duration:** 15 min
- **Tasks:** 1 completed
- **Files modified:** 1

## Accomplishments
- `FunctionMapping.kt` declares `private val NonEmptyString.isUnaryOperatorAliasName: Boolean get() = startsWith("unary_")` with a one-line KDoc, placed immediately above the comment block heading `synthesizeOperatorAlias` (measured at line 574, old roadmap pointer `:615` was stale).
- The old local `val isUnaryAlias = aliasName.startsWith("unary_")` (measured at line 610 pre-edit) is gone; `synthesizeOperatorAlias`'s `hasParamClause` expression now reads `!aliasName.isUnaryOperatorAliasName || primary.receiverParam != null`.
- The 14-line comment block (measured pre-edit lines 596-609) is compressed to 3 lines that keep only the scalac-rejection fact (with its `OperatorOverloadAcceptanceTest` proof pointer) and the extension-receiver exception.
- kettle-mapper's full suite gives identical per-testcase PASS/FAIL/SKIP before and after: 445 cases, byte-identical sorted diff, including all 17 cases across the 4 operator-alias-adjacent test classes (`OperatorAliasMappingTest`, `ExtensionOperatorAliasMapperTest`, `JvmNameAlternateMemberTest`, `JvmAbiFactMappingTest`).
- The targeted 4-class run and the two full-suite runs (baseline, head) were all `BUILD SUCCESSFUL`.
- `kettle-mapper:compileKotlin` warning count: 0 before, 0 after; no new `w:` line names `FunctionMapping.kt`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract isUnaryOperatorAliasName, compress the comment to 3 lines, prove per-testcase parity on kettle-mapper, commit** - `15929fa1` (refactor)

**Plan metadata:** (this summary's own commit, made separately per plan instructions)

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` - Added `isUnaryOperatorAliasName` extension property; replaced the 14-line comment plus `val isUnaryAlias` local with a 3-line comment and inline use of the new property in `synthesizeOperatorAlias`'s `hasParamClause` expression. Net diff: 1 file changed, 7 insertions(+), 16 deletions(-).

## Decisions Made
- Comment compression kept exactly the two facts nothing else in the code states — the scalac bare-prefix rejection (with its test proof) and the extension-receiver exception — and dropped the CaseClassSynthesis/EnumSynthesis analogy, the "every OTHER Kotlin-derived member" restatement, and the "(BISECT probe, minimal fix only)" change-history phrase. This is a dated premise correction against Roadmap criterion 4's "removed as redundant" wording, which this plan's own frontmatter already recorded as a decision for Plan 04 to log at phase close.
- The new property is `private` and file-local (not moved to a shared helpers file), since it is single-use and specific to operator-alias synthesis in this file.

## Deviations from Plan

None - plan executed exactly as written. The file's measured line numbers were off by one from the plan's `interfaces` section (574-589 for the comment block, 610 for the old local, vs. the plan's 573-589/610 estimate) because of drift since the plan was written, not because of any deviation; the acceptance-criteria verification script was run against the actual current file and all criteria passed.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- HELPER-01 has landed in a single commit with zero behavior change, per this plan's success criteria. REQUIREMENTS.md and STATE.md were deliberately left untouched, per this plan's bookkeeping decision; Plan 04 (the phase-wide closing gate) is responsible for ticking HELPER-01 there after all wave-1 plans (01, 02, 03) land.
- No blockers for sibling wave-1 plans: this commit touches only `FunctionMapping.kt`, which Plan 01 (buildSrc/build.gradle.kts) and Plan 03 (kettle-gradle-plugin/kettle-testkit test files) do not modify.

---
*Phase: 128-build-hygiene-semantic-helper-comment-cleanup*
*Completed: 2026-11-06*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
- FOUND: .planning/phases/128-build-hygiene-semantic-helper-comment-cleanup/128-02-SUMMARY.md
- FOUND: commit 15929fa1 (refactor(128-02))
- FOUND: commit 80ec106e (docs(128-02): complete plan summary)
