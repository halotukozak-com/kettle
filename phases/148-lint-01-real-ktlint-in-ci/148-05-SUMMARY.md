# Phase 148 Plan 05: ktlint mass format, kettle-compiler-plugin Summary

kettle-compiler-plugin (src/main and src/test/kotlin) is ktlint-clean (scoped `ktlintCheck`: 55 files checked, 0 violations)
via one layout-only commit, with javap and test parity. Measured from master `4d796abc` (pre-format commit and whole-repo
parity base for 148-07).

## Scope and counts

- Scope globs: `kettle-compiler-plugin/src/main/**/*.kt,kettle-compiler-plugin/src/test/kotlin/**/*.kt`, with
  `-Pkettle.ktlintPaths`. src/test/resources fixtures were not touched.
- 55 parseable files checked; 189 repo-wide unparseable files excluded by `config/ktlint/unparseable.txt`.
- 25 `.kt` files changed (all under src/test/kotlin; src/main needed no change): 297 insertions, 93 deletions.
- Format commit: `f2236fae` (25 files, under the 60-file split threshold, so one commit).
- Residual after `ktlintFormat`: 24 findings (19 `max-line-length`, 1 `property-naming`, 4 `no-consecutive-comments`).

## Residual ledger (`148-05-residual.tsv`)

- SUPPRESSED (19 `@Suppress("ktlint:standard:max-line-length")` on test functions with backtick names that cannot wrap; no
  test renamed, KNOWN-GAP markers untouched): ArrowExtensionFunctionAcceptanceTest 1, DataClassIrOriginTest 3,
  DataEnumSealedDifferentialTest 2, IrModuleExtractorTest 8, NestedClassifierDifferentialTest 2,
  OverrideBoxingIrExtractionTest 1, SealedHierarchyAcceptanceTest 1, SuspendAbiGroundTruthTest 1.
- SUPPRESSED (1): `property-naming` for `CONTEXT_SOURCE` via a class-level `@Suppress` on `IrModuleExtractorTest`; a property-level
  one added a synthetic `getCONTEXT_SOURCE$annotations` method, which javap parity caught.
- FIXED (4): dangling KDocs before language-injection or section comments: `IrModuleExtractorTest.kt` (file header and a section
  banner) now plain block comments separated by a blank line; two in `RuntimeContract.kt` became EOL comments.
- DEFERRED (1): `PluginDeriveFixtureFactoryTest.kt` does not parse in ktlint (`val [major, minor] = ...`) and is NOT in
  `config/ktlint/unparseable.txt`; so the scoped `ktlintCheck` currently ends with "1 unparseable-list problems" even though
  there are 0 violations. This is pre-existing on master (the file is unchanged); the list entry is out of this plan's file list
  (148-07 or the orchestrator).
- `.editorconfig` unchanged.

## Behaviour parity (`148-05-parity.txt`, verbatim)

- Compile: `:kettle-compiler-plugin:testClasses --rerun-tasks --no-build-cache` before and after: BUILD SUCCESSFUL both, 0 `e:`
  and 0 `w:` lines both.
- `javap-parity.py`: `classes compared=898 normalised-noise=2 differences=1`. The one STRUCTURAL-DIFF is
  `PluginDeriveFixtureKnownGapTest` (method `every plugin derive fixture whose description claims a gap carries knownGapReason()`):
  `dup` replaced by an `astore`/`aload` pair; spillcheck (dup, pop, loads, stores removed, branch targets dropped) equal for all
  methods of the class; a new class beyond the 4 pre-accepted ones, accepted with this evidence and test parity exit 0. Not
  bisected to a rule.
- Test parity: 25 changed files expand to 78 test classes (`scope-tests.py`), run before and after concurrently with
  `cleanTest test --continue --no-daemon --rerun-tasks --no-build-cache`: before BUILD SUCCESSFUL in 8m 48s, after BUILD SUCCESSFUL in
  8m 51s; `test-counts.py compare` exit 0, 944 tests / 0 failures / 0 errors / 0 skipped on both sides.

## Deviations from Plan

1. [Method] The caller supplied the worktree `wt-148-05` (branch `wt-148-05`) as the after tree and a detached worktree at
   `4d796abc` as before; commits via `git commit -- <paths>` on that branch, not the temp-index recipe on master.
2. [Rule 1] Property-level `@Suppress` changed the member set; moved to class level.
3. One new accepted spill class (see above).
4. The foreign-dirty list in `148-tools/foreign-dirty.txt` is stale; the worktree is cut from committed master, so nothing was
   deferred for it. Only `PluginDeriveFixtureFactoryTest.kt` is skipped (unparseable, unlisted).

## Deferred: foreign-dirty

None of this plan's paths. In the user's main checkout `SuspendClassMemberRuntimeRoundTripTest.kt` has uncommitted edits that are
not in this worktree; its committed version was already ktlint-clean (no change in this commit), but the user's edit must be re-checked with
`ktlintCheck` when it lands.

## Not proven locally

CI's cold-cache run; dependants outside kettle-compiler-plugin (kettle-gradle-plugin) were not rebuilt; accepted spill class not
bisected; scoped `ktlintCheck` exits non-zero solely because of the unlisted unparseable file above.

## Known Stubs

None.
