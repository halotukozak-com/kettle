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
