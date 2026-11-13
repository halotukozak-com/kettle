---
phase: 83-value-class-position-reach
verified: 2026-10-16T07:40:38Z
status: passed
score: 4/4 must-haves verified
---

# Phase 83: Value-Class Position Reach Verification Report

**Phase Goal:** A `@JvmInline value class` reference in an `Any`-typed direct function position, a fully
constructible (not just resolvable) nullable value-class position, and a nested value-class chain with an
interface-implementing intermediate level are all consumable from a real Scala 3 caller instead of refused
with a located diagnostic.
**Verified:** 2026-10-16T07:40:38Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (Success Criteria SC1-SC4)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | A real Scala 3 consumer passes/receives a value class through an `Any`-typed direct function parameter/return on a real JVM | ✓ VERIFIED | `ValueClassAcceptanceTest > a value class passes through an Any-typed direct function parameter and return on a real JVM` and `an Any-typed value-class position round-trips the correct boxed value on a real JVM` — re-ran fresh with `--rerun`, both PASSED. `KotlinToScala3Mapper.kt`'s function-level guard narrowed to `returnType.isTypeParameterRef` only (grep-confirmed; the `kotlin.Any` disjunct is gone). |
| SC2 | A real Scala 3 consumer CONSTRUCTS a nullable value-class position on a real JVM | ✓ VERIFIED | `ValueClassAcceptanceTest > a Scala-constructed value class round-trips through a nullable parameter and return on a real JVM` re-ran fresh, PASSED. Summary correctly discloses this needed zero engine change (companion `apply` already supported it since v0.9 Phase 62) — docs/test-KDoc-only fix, confirmed by the production diff touching zero nullable-construction logic. |
| SC3 | A nested value-class chain with an interface-implementing intermediate level constructs and dispatches correctly from Scala on a real JVM | ✓ VERIFIED | `ValueClassAcceptanceTest > a nested value class with an interface-implementing intermediate level constructs, dispatches and erases on a real JVM` and the boxed-position counterpart `...round-trips through nullable and generic positions on a real JVM` both re-ran fresh, PASSED. `tableStakesValueClassUnderlying`'s interface-implementing disjunct removed (`Scala3TypeMapping.kt`); `mapValueClassCompanion` flattens nested ctor-param to chain root (`KotlinToScala3Mapper.kt`); `valueClassConstructionSpec` reads the flattened accessor (`RuntimeBackingSpec.kt`). `nestedValueClassChainHasInterfaceLevel` confirmed deleted (`grep -c` = 0). |
| SC4 | Refusals narrowed at their real, measured sites, each backed by a regression fixture; zero regression to already-shipped value-class shapes | ✓ VERIFIED | Production diff is exactly the 3 claimed files (`git diff --stat b385ff5e..HEAD -- '*/src/main/*'`). All 5 fresh test runs (`ValueClassMappingTest`, `Scala3TypeMappingTest`, `ValueClassRuntimeBackingSpecTest`, `ValueClassAcceptanceTest`, `ValueClassIrProbeTest`) BUILD SUCCESSFUL with zero failures — includes explicit "Arrow JvmInline refusal count in baseline stays unmoved" regression test. Stale refusal-pinning assertions confirmed genuinely flipped (not silently dropped), see Anti-Patterns/spot-check section below. |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Function-level guard narrowed + nested companion-apply root-type flattening | ✓ VERIFIED | Only +/- 25-line diff since base; part of the exactly-3-file production diff |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` | `tableStakesValueClassUnderlying` + `unrepresentableConstruct`/`unrepresentableReason` narrowed; `nestedValueClassChainHasInterfaceLevel` deleted | ✓ VERIFIED | 72-line reduction confirmed; helper deletion grep-confirmed (0 hits) |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` | `valueClassConstructionSpec` reads accessor from the synthesized apply's own param | ✓ VERIFIED | 7-line diff; `ValueClassRuntimeBackingSpecTest`'s flattened-root unit test re-ran fresh, PASSED |
| `docs/FEATURE_PARITY.md` | Supported row widened, Deferred row for nested+interface removed, plain-nested fix disclosed as Known gap | ✓ VERIFIED | Grep for the old deferred-row text returns 0 hits; Supported row at line 112 explicitly lists "nested chains at any depth including an interface-implementing level"; Known-gaps bullet present (line 299-300) |
| `docs/SUPPORT.md` | Stale "Not supported yet" row for nested+interface removed | ✓ VERIFIED | Grep for the old row text returns 0 hits; remaining "Not supported yet" table entries are all unrelated (F-bounds, bare-type-param return, member/property position, etc.) |
| `.planning/REQUIREMENTS.md` | VALCLASS-09 and VALCLASS-11 both ticked `[x]` Complete, traceability table updated | ✓ VERIFIED | Both ticked, both attributed to Phase 83, traceability table shows "Complete", coverage footer reads 2/8 |
| `.planning/phases/83-value-class-position-reach/83-GATE-EVIDENCE.md` | Full-build evidence, 5 pre-existing failures all reproduced on base | ✓ VERIFIED | File exists; reasoning spot-checked (see below); one failure cluster (`kettle-runtime:compileTestScala`) independently reproduced fresh on HEAD, matches documented symptom exactly |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `KotlinToScala3Mapper.mapValueClassCompanion` | `Scala3TypeMapping.tableStakesValueClassUnderlying` | flattened-root computation threaded into the synthesized `apply` param | ✓ WIRED | `ValueClassMappingTest`'s flattened-root unit test and `ValueClassRuntimeBackingSpecTest`'s bytecode-pinning test both re-ran fresh and PASSED, proving the mapper's computed type reaches the emitted `apply`'s descriptor |
| `RuntimeBackingSpec.valueClassConstructionSpec` | synthesized `apply`'s own param | `constructionMethod.params.single()` | ✓ WIRED | Same test above asserts the patched bytecode INVOKESTATICs `box-impl(I)`, not `box-impl(Linner;)` |
| Function-level guard narrowing | `ValueClassAcceptanceTest`'s `ANY_POSITION_FIXTURE` | real-JVM round-trip execution | ✓ WIRED | Fresh test run confirms the fixture actually executes end-to-end on a real JVM, not just that kotlinc accepts the host |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| VALCLASS-09 | 83-01 (sole plan) | `Any`-typed direct position consumable + nullable construction | ✓ SATISFIED | Ticked `[x]` by 83-01's own closing commit (`237d9b8d`); 83-01 is VALCLASS-09's only declaring plan, so this follows the single-plan convention correctly |
| VALCLASS-11 | 83-02 + 83-03 (multi-plan) | Nested+interface chain consumable | ✓ SATISFIED | Declared in both 83-02 and 83-03 frontmatter; ticked `[x]` ONLY by 83-03's closing commit (`00e7364f`) — confirmed 83-02's GREEN commit (`61fdd7e0`) did not touch `REQUIREMENTS.md` at all. Correctly follows the "only the closing plan ticks a multi-plan requirement" convention |

No orphaned requirements found — ROADMAP.md's traceability table maps exactly VALCLASS-09/VALCLASS-11 to Phase 83, and both appear in a plan's `requirements:` frontmatter.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | No TODO/FIXME/placeholder/stub patterns found in the 3 production files | — | — |
| `.planning/.../83-GATE-EVIDENCE.md` | 7 vs 21-36 | Header text says "4 distinct test failures" but 5 numbered failure clusters are listed below (bullets 1-5, with bullet 5 bundling Mill+Sbt as one cluster) | ℹ️ Info | Cosmetic wording inconsistency in a planning doc only; does not affect test evidence or gate correctness — ship-blocking zero |
| `.planning/ROADMAP.md` | 539 | Progress table lists Phase 83 "Completed: 2026-10-15" but 83-03-SUMMARY.md records completion 2026-10-16 | ℹ️ Info | Off-by-one-day bookkeeping discrepancy in planning doc; no functional impact |

No forbidden GSD phase/plan/requirement-ID citations found leaking into source code
(`grep -rln "Phase 83\|VALCLASS-09\|VALCLASS-11\|83-0[123]" kettle-*/src` returned nothing).

### Spot-Checks Independently Performed

1. **Requirement bookkeeping convention** — confirmed VALCLASS-09 (single-plan) ticked by its own sole plan (83-01); VALCLASS-11 (multi-plan, declared in 83-02 AND 83-03) ticked ONLY by the closing plan 83-03, with 83-02's commit verified to not touch `REQUIREMENTS.md`. No violation of the project's "only the closing plan ticks a multi-plan requirement" convention.
2. **Fresh test re-runs (`--rerun`, not cached):**
   - `:kettle-mapper:test --tests "*ValueClassMappingTest*" --tests "*Scala3TypeMappingTest*"` — BUILD SUCCESSFUL
   - `:kettle-tasty-emitter:test --tests "*ValueClassRuntimeBackingSpecTest*"` — BUILD SUCCESSFUL, all 6 tests PASSED
   - `:kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*ValueClassIrProbeTest*"` — BUILD SUCCESSFUL, all 55 tests PASSED (21 Acceptance + 34 IrProbe)
3. **Production diff scope** — `git diff --stat b385ff5e..HEAD -- '*/src/main/*'` shows exactly `KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `RuntimeBackingSpec.kt`. No other production file touched.
4. **Genuine flips, not silent drops** — diffed each named test file against base commit `b385ff5e`:
   - `ValueClassIrProbeTest.kt`: test-function count unchanged (28→28); the two base tests named `...its Any-position sibling stays refused` and `...an Any-position value class stays refused` are gone, replaced by `...and so does its Any-return sibling` / `...an Any-return value-class fun is too` — both observed PASSING in the fresh run.
   - `ValueClassMappingTest.kt`: base's `a nested value class with an interface-implementing intermediate level stays refused` (asserting `wrapIface` IS refused) is gone from HEAD; replaced content asserts `wrapIface`'s `valueClassMangledHost` flag (flattened-erasure proof) — count grew 62→68 (new tests added, not a net loss).
   - `Scala3TypeMappingTest.kt`: base's `a single-level interface-implementing value class is representable, unlike a nested one` (asserting the nested case `unrepresentableReason != null`) renamed to `a single-level or nested interface-implementing value class is representable`, now asserting `assertNull` for both; the separate own-type-parameter control test is untouched and still refused. `grep -c "unlike a nested one"` = 0 confirmed. Base's `...does not erase` test renamed to `...erases to the root Int`, consistent with 83-02-SUMMARY's claim.
   - `grep -rn "nested inside another, with an interface" kettle-mapper/src/main` — 0 hits, confirmed empty.
5. **Test-matrix correction** — `gradle.properties` confirms `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0`; `.github/workflows/ci.yml`'s matrix-generation step dedupes to a single-element array when LTS==LATEST; `83-VALIDATION.md`'s Test Infrastructure section correctly documents the collapse and no longer instructs a `-PscalaTestVersion=3.3.8` second leg.
6. **Gate-evidence reasoning** — independently located all 5 failing test files (`RuntimeTestSupport.scala`, `DataObjectFixtureTest.kt`, `RequestBodyFixtureTest.kt`, `KettleKmpGroundTruthDualTargetTest.kt`, `MillPluginArrowValidationTest.kt`/`SbtPluginArrowValidationTest.kt`) — all live in `kettle-runtime`, `kettle-testkit`, or `kettle-gradle-plugin`, none overlapping the 3 touched production files' modules (`kettle-mapper`, `kettle-tasty-emitter`) or their direct test counterparts. Independently re-ran `:kettle-runtime:compileTestScala` fresh — reproduces the exact documented `@targetName`/`resumeWith` signature-mismatch error on HEAD, confirming the evidence file's reasoning is sound (did not re-run the full ~30-60min gate per task instructions).
7. **Docs boundary** — `docs/FEATURE_PARITY.md` Supported row (line 112) lists nested chains "at any depth including an interface-implementing level"; its Deferred table no longer contains the nested+interface row; `docs/SUPPORT.md`'s "Not supported yet" table contains no nested+interface row.
8. **No GSD-ID source leakage** — confirmed via the exact grep specified in the task.

### Human Verification Required

None. All claims in this phase were independently and programmatically verifiable: real-JVM execution is proven via the compiler-plugin's own acceptance-test harness (which this verifier re-ran fresh and observed passing), not merely kotlinc-compiles-the-host.

### Gaps Summary

No gaps found. All Success Criteria (SC1-SC4) are independently verified against fresh test runs, not SUMMARY prose. The production diff is scoped exactly as claimed. Both requirements (VALCLASS-09, VALCLASS-11) are correctly ticked, with the multi-plan VALCLASS-11 ticked only by its closing plan per project convention. Stale refusal-asserting test text was genuinely flipped to new, passing assertions — not silently deleted. Docs reflect the measured boundary. The one self-disclosed test-matrix-premise correction (two Scala legs retired to one, 11 days before this phase started) was independently confirmed accurate against `gradle.properties`/`ci.yml`. Two cosmetic, non-blocking wording/date inconsistencies were found in planning docs (noted above as Info-level, not gaps) — these do not affect the phase's goal achievement and require no action.

---

*Verified: 2026-10-16T07:40:38Z*
*Verifier: Claude (gsd-verifier)*
