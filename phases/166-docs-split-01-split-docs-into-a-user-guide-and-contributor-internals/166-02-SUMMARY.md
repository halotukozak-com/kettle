# Plan 166-02 summary

Branch `docs/split-user-guide-and-internals`, PR https://github.com/halotukozak-com/kettle/pull/60. Plan 02 and the architecture split are commit `9da19efe1`.

## Done
- `git mv` of CI, MODULES, TEST_PINS, tasty-version-target, version-configuration into `docs/contributing/` (ci.md, modules.md, test-pins.md, tasty-version-target.md, version-configuration.md). `git log --follow docs/contributing/ci.md` shows the history through the move.
- `docs/ARCHITECTURE.md` split: the five headings from "The shared pipeline in detail" to "Version matrix" went verbatim to `docs/contributing/architecture.md` (new title block plus a link to the overview); the three adopter headings stayed (then moved to `docs/guide/overview.md` in plan 03). Heading check: the sorted `## ` list of the old page equals the union of both halves.
- References updated: README.md, `gradle.properties` (the two comment paths only), `ExtensionAmbiguityAcceptanceTest.kt` comment, both fixture READMEs.
- CI helper tests: 70 OK. `ktlintCheck` (root): OK.

## Deviations
- `docs/COMPATIBILITY.md` is not byte-identical to main: its two links to `version-configuration.md` became `contributing/version-configuration.md` (lines 72 and 107); otherwise the link check cannot pass. The CI lint job only greps for versions and phrases, which are unchanged.
- Links to pages moving in plan 03 were fixed in the plan 03 commit, not in advance; the three commits are one pull-request branch, so no intermediate state is published.
- Three working commits were squashed into one per plan.
- Prose mentions of moved pages in `ci.md`, `modules.md` and `version-configuration.md` (backticked file names) were also updated to the new names.
