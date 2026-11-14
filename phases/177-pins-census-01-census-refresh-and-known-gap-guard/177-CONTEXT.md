# Phase 177: PINS-CENSUS-01 - Census Refresh and Known-Gap Guard - Context

**Gathered:** 2026-11-14 (planning only; scope approved to plan by the user 2026-11-14)
**Status:** Drafted, not executed

## Phase Boundary

Make the pin count measurable and one-way. Refresh the census of pins and `@Disabled` tests, tie each to a flip condition and to the engine gap behind it, then add a CI guard so no new pin or `@Disabled` appears without a `KNOWN-GAP:` marker and the count can only go down.

## Inputs

- `docs/TEST_PINS.md` (marker convention; on the v0.24 docs branch it is `docs/contributing/test-pins.md`, so the plan must read whichever exists).
- Census of 2026-11-14 at origin/main ea1a51511: 25 source markers + 41 fixture `knownGapReason=` keys = 66 pins.
  - 2 stale (flipped): `vcposition-a-parameterised-enum-s-value-class-typed`, kettle-coroutines-runtime `CoroutineTypesTest`.
  - 8 open and proven by running with the assertion flipped: `abstractdefault-a`, `abstractdefault-b`, `ifacedelegmeta-a`, `ctordefault-new-companion-apply-gap`, `unsup151-54-class-in-companion`, `unsup151-54-enum-in-companion`, `unsup151-54-enum-in-interface-companion`, `unsup151-52-real-class-unreachable`. The `-jar` twins of the last four are probably the same gaps (not run).
  - The rest are open by reading only (reified-with-markers, scala/scala3#27176, invariant star projection, generic value class direct position, vararg disambiguation, default omission, naming, kotlinx-html, ...), or intended negatives.
- Existing guards: `ConsumerFixtureKnownGapTest` (kettle-testkit) and `PluginDeriveFixtureKnownGapTest` (kettle-compiler-plugin) police fixture keys only. Nothing polices `@Disabled` or source markers.
- 17 `@Disabled` files in `kettle-gradle-plugin/src/test/kotlin/.../spike/` belong to backlog 999.4, which moved to v0.29 (Phase 163). They are excluded here and allow-listed in the guard with that reason.
- `@Disabled` outside the spikes: `DeepRuntimeBackingSpecTest`, `DeepTreePicklerTest` (Phase 182).
- CI helper scripts live in `.github/scripts/` as Python with a `test_*.py` twin (`select_tests.py`, `scala_legs.py`); the new guard follows that pattern.

## Decisions (planned)

- Guard = `.github/scripts/check_known_gaps.py` + `test_check_known_gaps.py`, run in the lint job of `.github/workflows/ci.yml`. It fails when (a) a `@Disabled`/`@Ignore` has no `KNOWN-GAP:` comment on the line above its annotations, (b) a marker is not of the form `KNOWN-GAP: <reason>; flips when <condition>`, (c) the total count exceeds the committed budget in `.github/known-gaps-budget.txt` (ratchet: each fix phase lowers the number), (d) the spike allow-list contains a path that no longer exists.
- Census lives in `.planning/phases/177-.../CENSUS.md`, one row per pin: id, kind, evidence (ran or read), gap group, owning phase (178-182, upstream, or negative).

## Overlaps and blockers

- Phase 151 (UNSUP-ZERO-01, v0.23) changes many pinned fixtures. Run the census after 151's remaining plans land or mark rows the plan touches. Rows 151 itself flips are removed from this milestone, not duplicated.
- v0.24 Phase 166 moves `docs/TEST_PINS.md` to `docs/contributing/test-pins.md`; the guard must not hard-code the doc path.
- No engine change in this phase.
