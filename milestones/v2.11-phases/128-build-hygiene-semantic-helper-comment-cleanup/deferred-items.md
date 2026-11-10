# Phase 128 deferred items

## (a) Citation residuals in the 7 COMMENT-01 files, outside the 15 cited sites

Measured by `128-GATE-EVIDENCE.md`'s residual census at PHASE_HEAD. None of the following is one of the 15
cited COMMENT-01 sites; all are left untouched deliberately, not overlooked:

- **Evidence-file basename arguments** passed to `ExternalLauncher.recordEvidence`/`MultiFileEvidence.record`/
  `deriveRecording`/`DefaultBridgeEvidence.record` across all 7 files — for example `"26-01-mill-version.txt"`,
  `"26-04-mill-1x-attempt-failed.txt"`, `"26-04-mill-line-decision.txt"` (MillClasspathOverrideProbeTest.kt);
  `"26-04-fc21-clean-resolve.txt"`, `"26-04-fc22-checksum-mismatch.txt"`, `"26-04-fc23-warm-cache.txt"`
  (ShadowMavenRepoProbeTest.kt); `"31-02-http4k-derivation"`, `"31-02-http4k-mapper-unsupported"`,
  `"31-02-http4k-tasty-sweep"`, `"37-04-lens-rung3"`, `"37-04-lens-rung3-permanent"`, `"40.1-03-queryfacade"`,
  `"40.1-03-queryfacade-rung3"`, `"34.1-05-http4k-routing-classdef-probe"` (and its `-bytes`/`-dsl-compile`
  siblings), `"60-03-http4k-class-fbound-derive"`, `"60-03-http4k-class-fbound-probe"`
  (Http4kConsumerProofTest.kt); `"33-01-kotlinx-datetime-metadata-shape"`, `"33-01-localdate-shape-b"`,
  `"33-01-facade-forwarding"`, `"33-04-postfix-grouping"` (MultiFileClassGroundTruthTest.kt); `"33-03-real-surface"`,
  `"33-03-derivation-health"`, `"33-03-dayofweek"`, `"39-03-kotlinxdatetime-rung3"`
  (KotlinxDatetimeConsumerProofTest.kt). Renaming any of these would orphan the committed archived evidence
  under `.planning/milestones/` that these basenames point back to.
- **`[TAG-NN]` println/log tags** — `[CSPIKE-01]` (6 occurrences in ConsumerJarProofTest.kt),
  `[CPARITY-01]` (1 occurrence in CoreSurfaceProofTest.kt). These are diagnostic prefixes on real `println`
  output, not comments.
- **Requirement ID inside an assertion message or KDoc** — `MULTIFILE-01` in CoreSurfaceProofTest.kt's own
  assertion message (`"expected NO per-part \$package module classes after MULTIFILE-01's merge..."`);
  `VARARG-01` in Http4kConsumerProofTest.kt's KDoc, naming the still-open gap that test's negative control is
  about (`routes(vararg RoutingHttpHandler)`), not a GSD-phase citation about this code's own history.
- **Evidence-path pointer in KDoc** — `evidence/37-04-lens-rung3-scala-3.8.4.txt`,
  `evidence/34.1-05-routing-dsl-classdef-probe.txt` in Http4kConsumerProofTest.kt's KDoc, pointing at real
  archived evidence files.
- **History-flavored test method names (identifiers, not comments)** — Http4kConsumerProofTest.kt's
  `` `...no longer crashes the reader`() `` and `` `...now write tag 161, not 162`() `` test-method names are
  Kotlin backtick identifiers, not comment prose; renaming them is a larger, unscoped sweep (see also
  `project_kettle_code_style_preferences` memory on comment-volume cleanup as a standing, separate effort).
- **One date, not a citation** — Http4kConsumerProofTest.kt:177's `2026-10-22` (inside a premise-correction
  comment) incidentally matches the broad `NN-NN` digit-pair pattern the census regex uses; it is a date, not
  an evidence or requirement reference.
- **`ConsumerJarProofTest.kt`'s 3 "former 3.3.8" measurement-report strings** at (post-edit) lines ~259/287/316.
  These are legitimate measured-divergence assertion messages ("on the project's former 3.3.8 leg..."), not
  GSD citations or refactor-history narration about *this code's own history* — they describe a real,
  previously-measured Scala-version behavior difference the test still asserts against. 128-03's own plan
  text named only sites 13 and 14 in this file (both now clean) plus 4 disclosed same-file widenings, none of
  which covers these 3 sites; 128-03-SUMMARY.md's "Issues Encountered" section already recorded this as a
  deliberate, disclosed residual, not a leftover. A candidate for a later whole-file test-comment sweep (see
  `feedback_kettle_code_style_preferences` memory), not an open item of COMMENT-01 itself.

## (b) Investigated, not an issue

128-RESEARCH.md flagged that `kettle-kotlin-idiom-helpers`'s cross-reference to `kotlin-no-indirection-wrappers`
looked like a missing skill under `.claude/skills/`. Re-checked: `kotlin-no-indirection-wrappers` is a **global**
user skill (`~/.claude/skills/kotlin-no-indirection-wrappers` exists, confirmed with `ls`), not a project skill
under this repo's `.claude/skills/`, so the cross-reference resolves correctly as written. No action needed.

## (c) Closed questions

- **Open Question 1 (128-01-PLAN.md research):** whether `extensions.getByType<JavaToolchainService>()` (the
  reified `org.gradle.kotlin.dsl.getByType` extension) compiles in `buildSrc` against the pinned Gradle 9.8.2.
  Closed by measurement in 128-01: it compiled on the first attempt, no fallback to the Java-class-literal form
  needed (`128-01-SUMMARY.md`'s "Open Question 1 Outcome").
- **Open Questions 2 and 3** (128-03-PLAN.md, the exact scope boundary for the per-file widenings and the
  skeleton-diff verification approach): resolved by 128-03's 4 disclosed same-file widenings (a)-(d), named in
  `128-03-SUMMARY.md`, and by the skeleton_diff.py backtick fix below.

## (d) Tool-bug finding (GSD tooling artifact, not a Phase 128 code finding)

128-03-PLAN.md's own `<interfaces>` block gives a reference `skeleton_diff.py` implementation for verifying a
comment-only diff. That reference script has a latent bug: it misclassifies an apostrophe inside a
backtick-quoted Kotlin test name (for example `` `...'s multifile facade-and-part shape, measured`() ``) as a
single-quote char-literal delimiter, scanning forward to the next stray apostrophe (often hundreds of lines
later) and misclassifying a large span of real code as a bogus blanked "string" — producing a false
`SKELETON-DIFFERS` on a verified comment-only diff (observed on `MultiFileClassGroundTruthTest.kt`). 128-03
worked around this by patching a backtick-pass-through branch into its own scratchpad copy only (never any
repo file), and independently confirmed the real diff was comment-only via plain `git diff` first before
trusting the patched script's `SKELETON-IDENTICAL` verdict. This gate's own verification relied on `git diff`
and the committed `128-03-SUMMARY.md`'s own skeleton-check output rather than re-running the buggy script, so
no re-patch was needed here. Recorded for whoever next copies that reference script out of a PLAN.md: patch the
backtick-pass-through branch before trusting its output.

## (e) Gate-evidence sequencing hazard (GSD tooling artifact)

128-04-PLAN.md's own step ordering runs the BUILD-01 cache probe (`:kettle-runtime:clean` +
`:kettle-coroutines-runtime:clean`, step 8b/9) and the warnings probe (`:kettle-mapper:clean`, step 8c) on each
tree **before** the per-module `.cases` comparison (step 10). Since `:clean` deletes `build/test-results`, this
destroys the very XML the comparison step needs for those 3 modules, on both trees. This gate recovered by
re-running `:test` for `kettle-mapper`, `kettle-runtime` and `kettle-coroutines-runtime` on the BASE tree
immediately after the clean steps (confirmed byte-identical to the original run's counts: 445/0/0/0, 35/4/0/0,
15/0/0/0) and by extracting the HEAD tree's `.cases` files **before** running its own clean/cache/warnings
probes. A future gate plan with this same step order should extract every module's `.cases` file right after
`<tag>.done`, before any clean-based probe runs on that tree, to avoid the same recovery step.
