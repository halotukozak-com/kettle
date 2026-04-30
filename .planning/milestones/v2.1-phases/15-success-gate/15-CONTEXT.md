# Phase 15: Success Gate - Context

**Gathered:** 2026-04-18
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 15 is the v2.1 milestone success gate. It verifies and asserts via tests that every v2.1 requirement has landed and the zero-avoidable-skips invariant holds across all 4 jars.

**In scope:** GATE-01, GATE-02, GATE-03 (3 requirements).
- GATE-01: Total avoidable skips = 0 across all 4 jars (or documented as inherent)
- GATE-02: All 658+ existing tests pass; zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- GATE-03: Generated method count ≥ 1850

**Out of scope (deferred to v3):**
- Stretch features (STRETCH-01..05)
- New SkipReason categories not encountered during v2.1

</domain>

<decisions>
## Implementation Decisions

### Approach

- **Phase 15 is primarily a measurement + assertion phase.** It adds no new features; it adds a milestone regression gate test and documentation that confirms v2.1 delivered.
- **Gate test placement**: `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` or extend `SkipReportIntegrationTest`. Single authoritative test that runs the pipeline against all 4 jars and asserts:
  - `avoidableSkipCount == 0` (or `< some small residual like 5`)
  - All categorized avoidable SkipReason cases have `count == 0` for previously-targeted categories
  - Generated method count ≥ 1850
  - All 4 jars produce zero compilation errors

### Acceptable residual

- **"0 avoidable skips"** is the target but may not be achievable if edge cases surface. Acceptable residual: strictly less than 5 across all 4 jars. If > 0, each must have a documented reason in the skip report.
- Categorized inherent skips (RawGeneric, NothingType, ObjectMethod, LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure, WrapperCompileFailed, ScalaBuiltinShadow, DeprecatedRemoved, FacadeReplacedByOrNull, PrimitiveArrayAmbiguity) can have any count — these are NOT gated.

### Generated method count target

- **Target: ≥ 1850.** v2.0 baseline was ~1400. v2.1 eliminations:
  - Phase 11: 163 (ScalaBuiltinShadow + DeprecatedOverload + NullableReceiver + componentN)
  - Phase 12: 44 (BoxingMismatch + ComparatorParam)
  - Phase 13: ~42 (find/findLast + some maxWith/minWith)
  - Phase 14: 238 (InlineClassMangledMethod)
  - Approximate total delta: ~487 methods, bringing count to ~1887
- Assertion: extract method count from generated files, compare to threshold.

### Skip report final format check

- Skip report headline must show `Reduction: 100%` (or very close) against V2_0_BASELINE = 496.
- Two-section format still intact: `AVOIDABLE SKIPS (target: 0)` then `INHERENT SKIPS (documented)`.
- Avoidable section should be empty or near-empty.

### Claude's Discretion

- Exact test file organization (new MilestoneGateTest vs extend SkipReportIntegrationTest).
- Exact threshold tolerance (0 vs <5 vs <10) for avoidable count — start strict, loosen if needed based on actual run.
- Whether to generate a summary stats artifact (e.g. `.planning/v2.1-STATS.md`) for the milestone archive.
- Test organization: one mega-test or N focused assertions.

</decisions>

<specifics>
## Specific Ideas

- The gate test should fail loud and informative if any avoidable category has non-zero count — list specific methods so a future developer can triage.
- Use existing infrastructure (SkipReportIntegrationTest pipeline) as the foundation; this phase should be ≤100 lines of new test code.
- Document the final skip report format in a comment/fixture so future milestones can baseline against it.

</specifics>

<canonical_refs>
## Canonical References

### Project-level
- `.planning/PROJECT.md` — v2.1 milestone active
- `.planning/REQUIREMENTS.md` — GATE-01..03 requirement text
- `.planning/STATE.md`

### Prior phase verifications (carries forward)
- `.planning/phases/11-foundation/11-VERIFICATION.md`
- `.planning/phases/12-type-system-boxing/12-VERIFICATION.md`
- `.planning/phases/13-facade-closure-detection-wiring/13-VERIFICATION.md`
- `.planning/phases/14-inlineclassmangledmethod-proxy/14-VERIFICATION.md`

### Source files Phase 15 will reference
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — all enum cases
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — formatSkipReport (baseline comparison)
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — existing pipeline test

### Tests Phase 15 will add
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` OR extended `SkipReportIntegrationTest.scala`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **SkipReportIntegrationTest pipeline**: already runs full generator pipeline against all 4 jars; Phase 15 test can consume its output
- **SkipReason.isAvoidable**: gates the categorization directly (true = avoidable)
- **V2_0_BASELINE = 496** in GeneratorMain: already tracks reduction

### Integration Points
- Phase 15 test → GeneratorMain.run (produces skip report + generated file map)
- Phase 15 assertions → lastSkippedMethods + lastAmbiguousSkips (aggregated) + generated method count from output files

</code_context>

<deferred>
## Deferred Ideas

- v2.1 STATS.md milestone artifact — defer to /gsd:complete-milestone workflow
- Benchmarking (compile time, generation time) — not part of success gate
- Per-jar skip report breakdown — nice-to-have, out of scope

</deferred>

---

*Phase: 15-success-gate*
*Context gathered: 2026-04-18 (gate phase — minimal gray areas)*
