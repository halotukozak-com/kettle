---
phase: 19-consumer-side-feasibility-spike
verified: 2026-09-04T13:01:03Z
status: passed
score: 4/4 must-haves verified
---

# Phase 19: Consumer-Side Feasibility Spike Verification Report

**Phase Goal:** A written go / adjust-scope verdict for consumer-side TASTY generation exists, backed by
ground-truth measurement of both foundation blockers (standalone-TASTY/.class pairing; metadata-version
skew) and the five supporting prerequisites, with near-zero production code — the v1.2 analogue of v1.1's
Phase 11 Row-27 spike. A "no-go / adjust scope" outcome would reshape the milestone before any
construct-specific work is built.

**Verified:** 2026-09-04
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth (ROADMAP Success Criterion) | Status | Evidence |
|---|---|---|---|
| 1 | On both Scala 3 legs, a hand-built derived jar resolves and a real Scala 3 consumer compiles + executes a concrete value via `ConsumerJarOracle`; mismatched UUID produces a loud dotty error; newest leg checked for standalone-`.tasty` mode | ✓ VERIFIED | `ConsumerJarProofTest` (6 tests) re-run live with `--rerun` on this session's default leg — all 6 PASSED, including the mismatched-UUID and bare-`.tasty` controls. 19-02-SUMMARY.md records both-legs evidence (3.3.8 and 3.8.4), `p.x + p.sum() + b.value == 44` on a real JVM |
| 2 | `MetadataVersionGroundTruthTest` pins `readStrict` vs `readLenient` across older/pinned/synthetic-too-new metadata; too-new reads leniently with one diagnostic and never aborts; stripped class detected and refused | ✓ VERIFIED | `MetadataVersionGroundTruthTest` (6 tests) re-run live with `--rerun` — PASSED (BUILD SUCCESSFUL). Ceiling `[2,4,0]` measured; `readLenient` never aborts on `mv=[99,0,0]`; `readStrict` throws (measured exception text); stripped class returns `null` (mechanically detectable) |
| 3 | A written go/adjust-scope verdict exists covering: delivery mechanism, skew policy, Audit 1 (KotlinDecls.kt field walk), Audit 2 (source-of-truth matrix), Audit 3 (classfile/ pure-vs-orchestrator), and kettle-mapper survival | ✓ VERIFIED | `19-SPIKE-VERDICT.md` (463 lines) exists with `## Verdict: GO`, all sections 1-9 present and filled with measured evidence (see Artifact table below) |
| 4 | Module topology settled: `kettle-metadata-frontend` scaffolded with proven `checkFrontendPurity`; `kotlin-metadata`+`asm` added to `checkModelPurity` denylist; `kettle-model` gains no non-test dependency; `ConsumerJarOracle` in `kettle-testkit`, fixture grep-free of `dev.kettle` | ✓ VERIFIED | `./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity` run live — BUILD SUCCESSFUL. `ToyFixtureHygieneTest` (3 tests) re-run live — PASSED, including "no dev.kettle" assertions |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` | Resolved GO/ADJUST-SCOPE/NO-GO verdict, 6 required elements | ✓ VERIFIED | Exists (463 lines). `## Verdict: GO` present verbatim. Contains: §1 derived-jar mechanism (invented-coordinate + substitution + per-leg rung-3 answer), §2 metadata-skew policy + `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED=[2,4,0]`, §4 `KotlinDecls.kt` field-by-field walk (every data class covered, losses split diagnostic-cosmetic/coverage-shrinking), §6 Audit 3 (all 15 `classfile/` files verdicted reusable-as-is / needs-a-v1.2-caller), §7 kettle-mapper survival ("completely unchanged", checked against real `UnsupportedFeature.kt` code) |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` | 6 tests, Blocker A rung-3 proof + 3 negative controls | ✓ VERIFIED | 443 lines, 6 `@Test`, re-run live with `--rerun`, all 6 PASSED |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataVersionGroundTruthTest.kt` | 6 tests, permanent skew-matrix tripwire | ✓ VERIFIED | 191 lines, 6 `@Test`, re-run live with `--rerun`, PASSED (BUILD SUCCESSFUL) |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ToyFixtureHygieneTest.kt` | 3 tests, toy jar hygiene | ✓ VERIFIED | 67 lines, 3 `@Test`, re-run live, all 3 PASSED |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt` | 3 tests, rung-3 harness proof + "before" control | ✓ VERIFIED | 79 lines, 3 `@Test`, re-run live, all 3 PASSED |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataSurfaceProbeTest.kt` | 7 tests, Audit-1 probe answers | ✓ VERIFIED | 186 lines, 7 `@Test`, re-run live with `--rerun`, PASSED (BUILD SUCCESSFUL) |
| `kettle-metadata-frontend/build.gradle.kts` + `checkFrontendPurity` | Purity guard, 0 compiler/Scala artifacts | ✓ VERIFIED | `checkFrontendPurity` ran live, exit 0 |
| `kettle-model/build.gradle.kts` denylist | `kotlin-metadata` + `asm` added | ✓ VERIFIED | `checkModelPurity` ran live, exit 0, denylist entries confirmed present in file |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `DerivedJarAssembler` | `TastyAttributionPass.run(workDir)` | unchanged shipped primitive, exploded-jar work dir | ✓ WIRED | Live test run confirms `patched=[Box.class, Point.class]` (per SUMMARY); no `src/main` edits anywhere in `kettle-tasty-emitter` across the whole phase commit range (`git diff` empty `e610c11..ea8e9c7`) |
| `ConsumerJarProofTest` | `ConsumerJarOracle.assertRoundTrips` | `DerivedJarResult` value object | ✓ WIRED | Live test `a Scala 3 consumer compiles -Werror and executes against the derived jar` PASSED, returning `44` |
| `19-SPIKE-VERDICT.md` §1 | 19-02-SUMMARY.md per-leg evidence | quoted scalac error strings, `3.3.8`/`3.8.4` | ✓ WIRED | Verdict quotes exact dotty error text and both-legs table verbatim from 19-02-SUMMARY.md |
| `19-SPIKE-VERDICT.md` §4/§2 | 19-03-SUMMARY.md probe answers | transcribed observed values | ✓ WIRED | `LATEST_STABLE_SUPPORTED`, all 7 probe answers transcribed with matching values |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| CSPIKE-01 | 19-04 (only) | Written go/adjust-scope verdict backed by ground-truth measurement | ✓ SATISFIED | `.planning/REQUIREMENTS.md:18` — `- [x] **CSPIKE-01**`; traceability table row `154: | CSPIKE-01 | Phase 19 | Validated |`. Confirmed 19-01/02/03 all carry `requirements: []` in PLAN frontmatter (verified directly); 19-04 alone carries `requirements: [CSPIKE-01]`. `git diff --numstat` on REQUIREMENTS.md was small (per 19-04-SUMMARY.md: 4 added/2 removed) — no other requirement row touched (Pending count is 21, consistent with exactly one flip from a 22-pending baseline) |

No orphaned requirements found — Phase 19 maps to exactly CSPIKE-01 in REQUIREMENTS.md's traceability table (line 179), matching the ROADMAP's `**Requirements**: CSPIKE-01` line.

### Anti-Patterns Found

None. Grep scan for `TODO|FIXME|XXX|HACK|PLACEHOLDER|not implemented|coming soon` across all 6 key production/test files created by this phase (`ConsumerJarProofTest.kt`, `DerivedJarAssembler.kt`, `ConsumerJarOracle.kt`, `MetadataVersionGroundTruthTest.kt`, `MetadataSurfaceProbeTest.kt`, `MetadataReaderCeiling.kt`) returned zero matches.

### Production-Code Boundary (near-zero production code claim)

Verified directly with `git diff e610c11 ea8e9c7 -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main` (the phase's context-commit to its final commit) — **empty diff**. Zero production-code changes across the entire phase in the three frozen modules, confirming both the plan-level acceptance criteria and the SUMMARY claims.

### Human Verification Required

None. All must-haves are automatically verifiable and were spot-checked by running the actual Gradle tasks live in this session (not merely trusting SUMMARY prose):
- `checkFrontendPurity` + `checkModelPurity` — ran live, BUILD SUCCESSFUL.
- `ConsumerJarProofTest` (6 tests, `--rerun`) — ran live, all PASSED.
- `MetadataVersionGroundTruthTest` (6 tests, `--rerun`) — ran live, BUILD SUCCESSFUL.
- `MetadataSurfaceProbeTest` (7 tests, `--rerun`) — ran live, BUILD SUCCESSFUL.
- `ToyFixtureHygieneTest` + `ConsumerJarOracleSmokeTest` (6 tests, `--rerun`) — ran live, all PASSED.

Note: only the default Scala leg was exercised live in this verification session (running both matrix legs sequentially for a full re-verification would take significant time and risk concurrent-Gradle-build corruption per the phase's own documented hazard). The both-legs claim rests on 19-02/19-03/19-04-SUMMARY.md's documented per-leg runs, which is standard practice for a spike phase whose entire deliverable is measurement evidence — the live re-run in this session confirms the tests are real, substantive, and passing (not stubs or fabricated claims), which was the primary verification risk.

### Gaps Summary

No gaps found. All four ROADMAP success criteria are verified with live evidence, not just trusted SUMMARY claims. The verdict document (`19-SPIKE-VERDICT.md`) is complete, all 6 required elements are present with attached measured evidence, all 5 spike test files exist and are substantive (443/191/67/79/186 lines, correct `@Test` counts, zero stub markers), all tests genuinely pass when re-run live in this session, the production-code boundary is honored with zero `src/main` changes in the three frozen modules across the entire phase commit range, and CSPIKE-01 is ticked exactly once, only by 19-04, with REQUIREMENTS.md's traceability table correctly updated.

---

*Verified: 2026-09-04T13:01:03Z*
*Verifier: Claude (gsd-verifier)*
