# Phase 148 Plan 01: ktlint measurements Summary

Measurement-only plan: no source, Gradle, CI or docs file changed. Measured from detached worktrees of master
`ae156be33d7c7d78d00f04369eb0c34c12e6787c` with the repo `.editorconfig` and ktlint-cli 1.8.0 (the newest release).

Details and commands are in `148-MEASUREMENTS.md`; data files: `148-census.tsv`, `148-unparseable.txt`,
`148-unparseable-causes.tsv`.

## Results

- Census (before any change): 5505 violations in 612 files; 3867 of them (426 files) are `pluginDeriveFixtures` resources;
  non-resource 1638. Top rules: blank-line-before-declaration 1132, statement-wrapping 1032, function-signature 820,
  chain-method-continuation 734, argument-list-wrapping 678, max-line-length 304.
- Parse coverage: 189 of 741 non-resource `.kt` files do not parse (74.5 percent covered). Causes: companion blocks 130,
  collection destructuring 51, name-based destructuring 8, other 0. 1.8.0 is the newest ktlint, so no two-version comparison
  was possible.
- Integration chosen: CLI via buildSrc task (the `all` jar exists, 71,470,431 bytes, SHA-256
  `369ad2b789f95a011f807e1fcb690ccef80bd7cd014fd139e73ae82dcc0baeab`); pin ktlint 1.8.0.
- Trial format (parseable, non-resource files): 138 files changed (+1770/-798); residue 172 findings in 81 files
  (max-line-length 138, no-consecutive-comments 12, kdoc 7, filename 6, property-naming 4, no-wildcard-imports 4,
  comment-wrapping 1).
- Behaviour proof: `javap-parity.py` over 11 modules: `classes compared=3385 differences=34`, exit 1. 30 of 34 are line-layout
  noise (nop, offsets, slots); 4 (`ClassMemberVarargMappingTest`, `SuspendMappingTest`, `FixtureDirectoriesKt`,
  `SqldelightRuntimeRealLibraryConsumerProofTest`) have one spilled temp local around an inline call. tasty-emitter and
  compiler-plugin test classes were not built (Maven Central HTTP 429 plus offline cache miss).
- IDE: `.idea` untracked and ignored; ktlint plugin DISTRACT_FREE; code style `Default` (IntelliJ divergence NOT verified).

## Deviations from Plan

1. [Rule 3 - Blocking] repo1.maven.org returned HTTP 429 for every request; the ktlint jar and version metadata came from the
   Google-hosted Maven Central mirror, cross-checked with the GitHub releases/latest redirect. SHA-256 recorded.
2. [Rule 3 - Blocking] `--patterns-from-stdin` with newline-separated patterns matched no files; the 192 patterns are passed as
   positional arguments through a bash script (my first attempt with an empty array, which used default patterns, was
   discarded and the trial worktree reset before the real run).
3. Behaviour proof is not clean and not complete (see Results); the NOT-bisected rule and the missing modules are recorded in
   MEASUREMENTS "Behaviour proof" and "Not verified".
4. Plan wording "compare against planning-time" done; plan wording "run the picked jar on each version" collapsed to one version.

## Findings the orchestrator must act on

- Modules `kettle-consumer`, `kettle-util`, `kettle-consumer-support`, `kettle-runtime`, `kettle-coroutines-runtime` are in no
  mass-format plan group (03/04/05); 7 files there change under `ktlint --format`.
- The RULES section 6 javap proof cannot be literally green for formatting commits (30+4 differing classes above): plans 03-05
  need a normalising `javap-parity.py` and a decision on the 4 structural classes.
- Plan 02 must not use `--patterns-from-stdin` without an explicit delimiter.
- Planning-time numbers have drifted (violations +899, files +113, unparseable list: 3 gone, 4 new); the unparseable guard must
  re-measure when plan 02 lands.

## Deferred: foreign-dirty

None (nothing in the main tree was edited except this plan's own files).

## Not proven locally

Anything CI-dependent (CI-PENDING: GitHub Actions is blocked by a billing limit): no lint job step was run. Not verified: repo1
checksum of the jar, tasty-emitter/compiler-plugin test class parity, the rule behind the 4 structural javap diffs, IntelliJ
formatting. No tests were run.

## Self-Check: PASSED

Files exist (MEASUREMENTS, census, unparseable, causes, SUMMARY); the commit hash is reported by the executor.
