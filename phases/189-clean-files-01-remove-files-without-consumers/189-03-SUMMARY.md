# 189-03 summary

The 28 vendored `arrow-core` files and their two notes (30 tracked files) are removed. `fetchArrowSources` makes a cacheable sparse partial clone at the commit in `kettleArrowPin=2.2.3:5b3db44c73ff1cda844e02828427b6b5b000fee4`, and `prepareArrowSources` copies exactly the rows of `kettle-compiler-plugin/arrow-sources.manifest` into `build/generated/arrow`. The tag is only checked against the SHA. A fetch failure fails the build loudly; there is no skip. The coverage baseline moved to `src/test/resources/arrow-baseline/`, carries a `pin:` line compared with the property by the smoke test, and was re-measured on raw upstream.

PR: https://github.com/halotukozak-com/kettle/pull/199 (merged by the user 2026-11-18, 47 files, +373/-9389).

Follow-up: the Kotlin 1.9 leg failed on the first head (a compile test of the raw subset under the old line); the executor fixed it in a second commit (147dd9e34). Verified afterwards: every plugin leg from Kotlin 1.9 to 2.4 passed on the PR, along with build, lint, test-rest, test-plugin, test-gradle-plugin and showcase. The run on main (merge 249f80f74) was still pending at the time of writing.

Executor-reported, not reproduced by the orchestrator: generated tree token-identical to the vendored copies (27 of 28 by one script, Fold.kt identical by a second check); re-measured baseline 39 emitted / 50 refused versus the file's 34 / 116, and the old vendored copy gives the same 39 / 50, so the difference is earlier mapper progress; `ValueClassAcceptanceTest` now pins 40 instead of 105.

Requirement CLEAN-04 is not marked complete.
