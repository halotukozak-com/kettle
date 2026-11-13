# Phase 111 Deferred Items

## 1. The vendored Arrow fixture needs a second, separate compiler flag on the 2.2.x line, not `-Xcontext-parameters`

**Found during:** Plan 111-01's flag-off `testKt22` run; crystallized into `kotlin-line-exclusions/kt22.txt`
entries (33 `OTHER` rows) by Plan 111-02's flag-on run.

**What:** `ArrowEitherAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`, `ArrowIorAcceptanceTest`,
`ArrowModuleCompileSmokeTest`, `ArrowOptionAcceptanceTest`, `ArrowSourceFixtureTest` (two methods) and
`support.ArrowEmittedClasspathSmokeTest` all fail to compile the vendored `arrow/arrow/core/Either.kt` on
`testKt22` with `kotlin/contracts/ContractBuilder.holdsIn` is not part of the contracts DSL. This is gated by
a separate, undocumented-by-111-RESEARCH.md compiler flag, `-Xallow-holdsin-contract`, unrelated to
`-Xcontext-parameters` and to `kotlin.contracts.ExperimentalExtendedContracts` (the opt-in annotation
`kt21.txt` already names for the pre-2.2 lines). The annotation itself compiles fine on 2.2.21 -- the
`holdsIn` construct inside it is the part still gated.

**Why this matters:** this phase's single decision (thread `-Xcontext-parameters`) does not recover these 33
cases, and threading a second preview flag was explicitly out of this plan's scope guard. 112's own
2.3.x line (KTMATRIX-04, context parameters stay Preview through 2.3.x) will very likely hit the identical
gate, since the vendored Arrow source is shared across lines, not line-specific.

**Not fixed. Logged only.** A later plan or phase must separately decide whether to thread
`-Xallow-holdsin-contract` on the 2.2.x/2.3.x lines, the same way this phase decided for
`-Xcontext-parameters`. All 33 cases are ledgered in `kotlin-line-exclusions/kt22.txt` under `OTHER` with
the measured diagnostic.

## Handed to the 2.3.x line phase (Phase 112)

- **The opt-in-flag decision carries forward unchanged.** Context parameters are Preview on 2.3.x too
  (kotlinlang's "What's new in Kotlin 2.3" names no change to that status, verified by 111-RESEARCH.md
  Pitfall 1). Phase 112's `line = "23"` call site must pass `contextParametersNeedFlag = true`, the same
  per-line parameter this phase added to `registerKotlinLineTestTask` -- not re-litigate the decision.
- `kt23.txt`'s header must carry the identical decision block `kt22.txt` carries (quoted in
  `111-GATE-EVIDENCE.md`'s SC3 section), so the two lines' treatment of context parameters cannot diverge or
  go undocumented on either ledger.
- `-Xallow-holdsin-contract` (item 1 above): Phase 112's own 2.3.x line will very likely hit the identical
  vendored-Arrow `holdsIn`-contract gate, since the fixture source is shared across lines, not line-specific.
  That phase must make its own explicit decision on this second flag -- it is not covered by this phase's
  `-Xcontext-parameters` decision.

## Handed to the CI/docs wrap-up phase (Phase 113)

Unchanged from Phase 110's own hand-off, plus this phase's own additions to the same four items:
- `testAllKotlinLines` still depends only on `test`, `testKt19`, `testKt20` -- not yet extended to depend on
  `testKt21`/`testKt22`/`testKt24`.
- CI's grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside `gradle.properties`";
  "the compatibility table lists every tested version") do not yet enumerate 2.1.21/2.2.21/2.4.21.
- `docs/COMPATIBILITY.md` does not yet list a 2.1.21 or 2.2.21 row.
- The root `printResolvedVersions` Gradle task's `kettleKotlinMatrix` output label does not yet list the
  2.1.x/2.2.x/2.4.x lines.
