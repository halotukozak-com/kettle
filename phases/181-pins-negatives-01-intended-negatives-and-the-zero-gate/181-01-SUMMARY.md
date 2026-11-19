# 181-01 Summary (draft, first code PR only)

## Done
- PR #230 (branch `chore/known-gap-upstream-counter`, head 3c86b3687), non-draft, not merged.
- `.github/scripts/check_known_gaps.py`: second counter for `KNOWN-GAP-UPSTREAM: <reason>; flips when <condition>; <url>`
  (source comment) and `knownGapUpstreamReason=` (fixture `setup.properties`). A marker without `; flips when ` or
  without a `https://github.com/<org>/<repo>/(issues|pull)/<n>` URL is a violation. Ceiling:
  `.github/known-gaps-upstream-budget.txt` (0). Both counters are strict ratchets (above or below the ceiling fails).
  An upstream marker above `@Disabled` satisfies the marker-above rule. Wired into the existing `lint` job step
  "Known gaps are marked and never grow"; no new script or CI step.
- `test_check_known_gaps.py`: 8 new tests written first (7 red), now 24 tests green via the CI command
  `python3 -I -m unittest discover -s .github/scripts -p 'test_*.py'`.
- `FixtureKnownGap.kt:10` doc comment reworded (no behaviour change). It was counted as a pin, so the own-work budget
  went 42 to 41. This is the only budget change; no pin was converted.
- `docs/contributing/test-pins.md`: "Upstream gaps" section.
- Local checks: `./gradlew ktlintCheck` BUILD SUCCESSFUL; `./gradlew :kettle-testkit:detektMain` BUILD SUCCESSFUL
  (the file is in the main source set); version-literal lint snippet from ci.yml exits 0; guard passes (41 / 0).

## Not done (next PR)
- Lowering the own-work budget to 0, converting the 6 upstream rows to `KNOWN-GAP-UPSTREAM:`, the 8 negatives and the
  27 gaps into documented limits.
- The Kotlin fixture parser (`FixtureKnownGap.parse`, `ConsumerFixture`) does not know `knownGapUpstreamReason` yet; only
  the guard does. The conversion PR must teach it before any fixture uses the key.

## Facts for the next plan
- CLASSIFICATION refreshed at origin/main 91d5bf979: 42 rows = 6 upstream, 8 negative, 27 next-milestone, 1 not-a-pin
  (scratchpad copy). 2 new rows, 5 vanished (verified in the tree), line numbers moved.
- Real docs page: `docs/guide/unsupported-constructs.md` (plan 181-02 names a non-existent `docs/UNSUPPORTED_CONSTRUCTS.md`).

## Unverified
- Pin tests green on current main for the unchanged rows (last proof was an older run).
- The two new rows were classified from marker text, not flip-tested.
- CI result of PR #230 (see report).
