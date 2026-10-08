---
phase: 71-engine-fixes-default-value-typealias-alias
verified: 2026-10-07T21:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation Verification Report

**Phase Goal:** Fix the two real, already-located engine gaps — an `actual fun`'s expect-side-only default
parameter value silently narrowing the derived Scala API's callable surface, and an `actual typealias` to a
generic platform class losing its own alias name — against the Phase 70-confirmed extraction baseline.
**Verified:** 2026-10-07
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth (SC) | Status | Evidence |
|---|---|---|---|
| 1 | An `actual fun`/`actual val` with an expect-only default stays optional in the derived Scala facade, proven by real fixture + scalac + JVM execution | VERIFIED | `ExpectActualDefaultAcceptanceTest` (4/4 PASS, re-run independently this verification: `Greeter`/`middle`/`sum3`/`greet` callable with/without the expect-only default, real `-Werror` scalac + real JVM) |
| 2 | `IrModuleExtractor.kt:622`'s `hasDefault` correctly threads actual-to-expect correspondence via the existing default-bridge mechanism (no new mechanism) | VERIFIED | Read `IrModuleExtractor.kt` line 621 directly: `hasDefault = this.defaultValue != null`, unchanged, last touched by commit `e8bd74f7` (pre-dates Phase 71). `ExpectActualDefaultExtractionTest` (independently re-run, 4/4 PASS) proves 9 declaration shapes read `hasDefault=true` identically between multiplatform and plain compiles — confirms the premise ("reads false") was false and no new mechanism was needed. |
| 3 | An `actual typealias` to a generic platform class derives a Scala type named after the alias, not the expansion, via new `abbreviatedType`-reading logic in `kettle-metadata-frontend` | VERIFIED | `abbreviationOf`/`localAliasesOf` found in `MetadataTypeMapper.kt`/`MetadataModuleExtractor.kt`; `ActualTypeAliasConsumerProofTest` (independently re-run, 3/3 PASS, including "a real Scala 3 consumer compiles -Werror against the derived facade and executes on a real JVM"); `ActualTypeAliasFixtureHygieneTest` (independently re-run, 4/4 PASS) |
| 4 | Both fixes proven via dedicated regression tests, zero golden-byte movement on existing ordinary default-argument/typealias fixtures | VERIFIED | `git diff --stat ae79b4c7..HEAD` over `Scala3TreePicklerTest.kt`, `DefaultArgument*.kt`, `ConstructorDefaultGroundTruthTest.kt`, `TypeAliasMappingTest.kt` → empty (independently re-run, matches evidence file's claim) |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-compiler-plugin/.../IrModuleExtractor.kt:622` | Unchanged (no production fix needed) | VERIFIED | Confirmed unchanged; `hasDefault = this.defaultValue != null`, last touched pre-Phase-71 |
| `kettle-compiler-plugin/.../ExpectActualDefaultExtractionTest.kt` | 9-shape differential regression | VERIFIED | Real `-Xmulti-platform` compile vs. plain control, 9 declaration shapes, ASM bytecode inspection for `$default` bridge methods, 4 tests, all PASS |
| `kettle-compiler-plugin/.../ExpectActualDefaultAcceptanceTest.kt` | Real scalac + JVM round trip | VERIFIED | Compiles via `ScalaOracle.compile`, invokes via `ScalaOracle.invokeObjectMethod`, 4 tests, all PASS |
| `kettle-mapper/.../Scala3TypeMapping.kt` | abbreviation bridge (`aliasExpansion`/`aliasModule`) | VERIFIED | Lines 474-485: use-site abbreviation maps to alias name, carries expansion separately |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | Generic-alias refusal guard relaxed for platform-class expansion | VERIFIED | Line 233: `typeParameterNames.isNotEmpty() && !expandsToPlatformClass` |
| `kettle-metadata-frontend/.../MetadataTypeMapper.kt` | `abbreviationOf` scoped to `JavaOrMetadataless` + jar-local | VERIFIED | Lines 197-304; jar-locality precondition documented and implemented |
| `kettle-metadata-frontend/.../MetadataModuleExtractor.kt` | `localAliasesOf` jar-locality pre-pass | VERIFIED | Lines 41-255 |
| `kettle-tasty-emitter/.../Scala3TreePickler.kt` | Generic alias declaration pickling (LAMBDAtpt) | VERIFIED | `GenericTypeAliasGroundTruthTest`/`GenericTypeAliasShapeAcceptanceTest` (10/10 PASS, independently re-run) exercise this path |
| `kettle-metadata-frontend/.../AbbreviatedTypeAliasTest.kt` | Negative control: stdlib `ArrayList` stays expanded | VERIFIED | Line 108-117: explicit test asserting `abbreviation == null` for stdlib `ArrayList` declared outside the jar |
| `kettle-mapper/.../PlatformTypeAliasMappingTest.kt` | Mapper bridge test | VERIFIED | File exists, exercised in gate (8/8 incl. in SC4 regression set) |
| `kettle-testkit/.../ActualTypeAliasConsumerProofTest.kt` | E2E consumer proof | VERIFIED | 3/3 PASS independently re-run, real JVM execution confirmed |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `KotlinToScala3Mapper` generic alias | `Scala3TypeMapping` abbreviation | `expandsToPlatformClass` flag | WIRED | Confirmed by code read + passing `GenericTypeAliasShapeAcceptanceTest` |
| `MetadataModuleExtractor.localAliasesOf` | `MetadataTypeMapper.abbreviationOf` | jar-local alias map | WIRED | `localAliases` passed through, confirmed by `AbbreviatedTypeAliasTest` including negative control |
| Derived facade type name | Real scalac consumer | `ActualTypeAliasConsumerProofTest` | WIRED | Independently re-run and PASS, including real `-Werror` compile + JVM execution |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| KMP-04 | 71-01, 71-06 | expect-only default parameter fidelity | SATISFIED | Premise ("hasDefault reads false") measured FALSE against real pinned compiler; observable goal (facade stays optional) independently confirmed via re-run tests. Ticked `[x]`/Validated in REQUIREMENTS.md, consistent with evidence. |
| KMP-05 | 71-02..71-06 | typealias alias-name preservation, jar-local scoping | SATISFIED | Production code changes in 9 files confirmed real and substantive; negative control (stdlib `ArrayList`) confirmed implemented and tested; E2E proof independently re-run and green. Ticked `[x]`/Validated in REQUIREMENTS.md. |

No orphaned requirements — REQUIREMENTS.md maps exactly KMP-04/KMP-05 to Phase 71, both claimed by plans 71-01/71-06 and 71-02..71-06 respectively.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|---|---|---|---|---|
| (none) | - | Scanned all 9 `/src/main/` files touched by this phase for TODO/FIXME/XXX/HACK/placeholder/not-implemented — zero hits | - | - |

### Human Verification Required

None. All four success criteria are backed by real, independently-reproduced compiler/JVM-execution tests (not just prose claims), and the production code changes were read directly and confirmed to match what the tests exercise.

### Gaps Summary

No gaps found. Independent verification (re-running the phase's own key test classes outside of the gate, reading the 9 claimed production-code diffs directly, confirming the IrModuleExtractor.kt line is truly unchanged, confirming the negative-control test for stdlib `ArrayList` exists and asserts the correct non-abbreviation, and re-running the SC4 zero-diff check) corroborates every claim in `71-GATE-EVIDENCE.md`:

- KMP-04: Correctly treated as "no production fix needed" — the `IrModuleExtractor.kt:622` line is byte-for-byte unchanged and pre-dates this phase; the regression tests (`ExpectActualDefaultExtractionTest`, 9 shapes; `ExpectActualDefaultAcceptanceTest`, real scalac+JVM) are real, substantive, and independently reproduced green.
- KMP-05: A genuine, substantial 4-plan engine fix. All claimed production files (`Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, `MetadataTypeMapper.kt`, `MetadataModuleExtractor.kt`, `Scala3TreePickler.kt`, etc.) contain the claimed logic. The critical safety property — jar-local scoping so stdlib JVM actual-typealiases (ArrayList etc.) are NOT renamed — is implemented (`localAliasesOf`/jar-locality precondition in `MetadataTypeMapper.abbreviationOf`) and has a real negative-control test (`AbbreviatedTypeAliasTest`, asserting `ArrayList`'s abbreviation stays `null`).
- SC4 (zero golden-byte movement): Independently re-verified via `git diff --stat ae79b4c7..HEAD` over the named regression fixture files — empty, confirming no drift.
- Gate RED reproduction/isolation: `71-GATE-EVIDENCE.md`'s triage (pre-existing `kettle-runtime:compileTestScala` failure identical to Phase 70's logged item; one new external `scala3-sbt-bridge:3.9.0` resolution failure on the lts leg only, in `kettle-gradle-plugin`, untouched by this phase, logged to this phase's own `deferred-items.md`) is credible and consistent with Phase 70's own deferred-items.md content. The closing plan's own two-module supplemental-run workaround (`kettle-compiler-plugin:test`, `kettle-testkit:test`) for the no-`--continue` gate gap is corroborated: this verification's own independent re-run of those exact test classes (outside the gate) reproduces the same green result reported.

---

_Verified: 2026-10-07_
_Verifier: Claude (gsd-verifier)_
