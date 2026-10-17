---
phase: 86-nothing-to-void-erasure
verified: 2026-10-17T00:30:32Z
status: passed
score: 3/3 success criteria verified
---

# Phase 86: Nothing-to-Void Erasure Verification Report

**Phase Goal:** `Nothing` erases to `java.lang.Void` wherever Kettle derives a `Nothing`-typed parameter or
return, matching kotlinc's own real erasure, instead of `scala.runtime.Nothing$`.
**Verified:** 2026-10-17T00:30:32Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria, verbatim)

| # | Truth (SC) | Status | Evidence |
|---|------------|--------|----------|
| 1 | A real Scala 3 consumer calls a Kotlin package-facade member whose signature includes a `Nothing`-typed parameter or return (Arrow's `Raise` DSL, or an equivalent fixture), and it executes correctly on a real JVM instead of the forwarder being skipped. | ✓ VERIFIED | Fresh re-run of `NothingErasureAcceptanceTest` (3/3 PASSED) and `ArrowConsumerProofTest` (15/15 PASSED, fresh `~/.kettle/consumer-cache`) including `the real Raise getValue and raise forwarders are runtime-backed, not skipped, for a Nothing-typed position` and `Arrow's real context-parameter raise executes from a real Scala call through the derived facade`, both PASSED. |
| 2 | The forwarder's HOST descriptor erases `Nothing` to kotlinc's real `Ljava/lang/Void;` while the FACADE descriptor keeps scalac's own `Lscala/runtime/Nothing$;` (bridged in the forwarder body), and the two scalac-side erasure tables (`JvmErasure.kt`/`JvmDescriptors.kt`) are confirmed in agreement by a pinning test. *(Premise-corrected mid-phase 2026-10-16 — verified the correction is real, not just asserted: see below.)* | ✓ VERIFIED | `JvmDescriptors.kt`'s `REFERENCE_ALIASES` and `JvmErasure.kt`'s `REFERENCE_ALIASES` are byte-identical (both map `scala.Nothing -> Lscala/runtime/Nothing$;`); a separate, emitter-only `KOTLINC_HOST_ALIASES` table maps `scala.Nothing -> Ljava/lang/Void;`, used only when `kotlincHost=true`. Fresh re-runs: `ErasureTableAgreementTest` 21/21 PASSED, `JvmDescriptorsTest` Nothing-specific cases 4/4 PASSED, `VarargOverloadDisambiguationTest` Nothing-specific cases 4/4 PASSED, `RuntimeBackingSpecTest` Nothing-specific cases 2/2 PASSED, `JvmErasureTest` 18/18 PASSED (fresh timestamp confirmed, see Discrepancies below for a harness note). `ArrowConsumerProofTest`'s descriptor-shape assertion reads the derived facade's `RaiseContextualKt$package$.raise` bytecode directly via `ClassFileFacts` and confirms it keeps the `Nothing$`-typed shape — PASSED. |
| 3 | Arrow's `Raise` DSL call sites affected by this specific gap are re-measured against real published Arrow and no longer appear in the derivation skip list. | ✓ VERIFIED | `ArrowConsumerProofTest.kt` defines `RAISE_GET_VALUE_NOTHING_SKIP_MARKER`/`RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER` (absence-pinned) and an 8-entry `UNRELATED_RAISE_DSL_SKIP_MARKERS` list (presence-pinned, counted exactly once each) — these are real `assertTrue`/count assertions in `the real Raise getValue and raise forwarders are runtime-backed...` and `unrelated Raise DSL skips are still present and no new skip appeared`, both freshly re-run and PASSED. |

**Score:** 3/3 success criteria verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` | `kotlincHost` flag + `KOTLINC_HOST_ALIASES`, forwarded through every recursive call site | ✓ VERIFIED | Flag present (`kotlincHost: Boolean = false`), threaded through alias expansion/type-param bound/Array/raw-head fallback; wired (used by `VarargOverloadDisambiguation`) |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` | host/facade descriptor split in `descriptorsOf` | ✓ VERIFIED | Diff confirms 38-line change; `VarargOverloadDisambiguationTest` Nothing cases PASSED fresh |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` | `CHECKCAST` bridge (`castNothingArg`/`castNothingReturn`) | ✓ VERIFIED | Present per SUMMARY and diffstat (53-line change); exercised end-to-end by `NothingErasureAcceptanceTest`'s real-JVM execution (a stub without a real bridge would throw `ClassCastException`/`NoSuchMethodError`, not execute) |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt` | new `hostdesc` sidecar token | ✓ VERIFIED | 42-line change; `RuntimeBackingSpecTest`'s round-trip case PASSED fresh |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` | relaxed `Forwarder.init` invariant | ✓ VERIFIED | 16-line change; accepted-divergence case PASSED fresh |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` | KDoc-only, `REFERENCE_ALIASES` untouched | ✓ VERIFIED | 5-line change (KDoc), table byte-identical to pre-phase and to `JvmDescriptors.kt`'s |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ErasureTableAgreementTest.kt` | new, reflective cross-module table-agreement pin | ✓ VERIFIED | Exists, 21 parameterized tests, fresh re-run PASSED |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt` | new, real end-to-end acceptance proof | ✓ VERIFIED | Exists, 3 tests, fresh re-run PASSED |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` | Arrow re-measurement + consumer proof additions | ✓ VERIFIED | New markers/tests present and asserted (not merely prose), fresh re-run 15/15 PASSED |
| `docs/FEATURE_PARITY.md` / `docs/SUPPORT.md` | corrected to measured boundary | ✓ VERIFIED | Stale Known-gap bullet removed; two accurate residual bullets added; adjacent `kotlin.Result` bullet confirmed untouched by diff |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `VarargOverloadDisambiguation.descriptorsOf` | `JvmDescriptors.descriptorOf(kotlincHost=true)` | host-descriptor computation | WIRED | `kotlincHost` flag threaded; confirmed by `VarargOverloadDisambiguationTest` host/facade-diverge cases PASSED |
| `ModuleFacadeRuntimeBacking` forwarder body | `CHECKCAST` bridge | `castNothingArg`/`castNothingReturn` | WIRED | Confirmed indirectly but conclusively: `NothingErasureAcceptanceTest`'s reflective `Nothing?`-parameter call and real Scala `Nothing`-return call both execute on a real JVM post-fix (pre-fix RED reproduced the exact skip text per 86-01-SUMMARY) |
| `RuntimeBackingSpec.render`/`parse` | `.kettle-backing` sidecar | `hostdesc` token | WIRED | `RuntimeBackingSpecTest` round-trip case PASSED; this was the actual blocking deviation fixed mid-plan 86-01 (sidecar silently dropped the host descriptor without this token) — now closed |
| `ArrowConsumerProofTest` | real `arrow-core-jvm:2.2.3` jar derivation | `DerivedJarAssembler` skip-list measurement | WIRED | Fresh re-run reproduces exactly 8 unrelated skips, zero `Nothing$`-naming skips |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| ERASURE-02 | Phase 86 (86-01, 86-02) | `Nothing` in a derived top-level/extension/object/context-parameter function erases to kotlinc's real `Void` on the host side, bridged to scalac's own `Nothing$` on the facade side | ✓ SATISFIED | All 3 SCs verified above; `REQUIREMENTS.md` line 82 ticked `[x]`, traceability row `| ERASURE-02 | Phase 86 | Complete |` (line 133) confirmed present; coverage footer `5/8` confirmed arithmetically correct (VALCLASS-09, VALCLASS-11, VALCLASS-13, VARARG-02, ERASURE-02 = 5 distinct IDs) |

No orphaned requirements found for Phase 86 — `ERASURE-02` is the only requirement mapped to this phase in `REQUIREMENTS.md`, and it matches the plans' own `requirements-completed` frontmatter.

### Anti-Patterns Found

None. No TODO/FIXME/placeholder markers, no empty handlers, no stub returns found in any of the six production files touched by this phase. The deviation fixes (sidecar token, testkit classpath dependency) are each narrow, in-scope, and independently tested.

### Commit and Diff Verification (independent re-derivation, not trusted from SUMMARY prose)

- `git log --oneline 57db84f8..HEAD`: all 8 commits cited across both SUMMARYs resolve exactly, in the cited order (`5d915cfa`, `16564ba7`, `81aabc5e`, `1904a65d`, `5ce9fd95`, `45d57dc5`, `f35d96e1`, `c07fc5f5`), interleaved with 4 unrelated, independently-confirmed docs-only Phase 87 commits.
- `git diff --stat 57db84f8..HEAD -- '*/src/main/*'` lists exactly the six files both SUMMARY.md and GATE-EVIDENCE.md claim: `JvmErasure.kt` (+5), `VarargOverloadDisambiguation.kt` (+38), `JvmDescriptors.kt` (+65), `ModuleFacadeRuntimeBacking.kt` (+53), `RuntimeBackingSidecarFormat.kt` (+42), `RuntimeBackingSpec.kt` (+16). Zero other production files changed. Confirms "86-02 made zero production changes" claim.
- `git status --short`: shows only the five pre-existing untracked phase directories (`38-*`, `39-*`, `40-*`, `40.1-*`, `57-*`) — nothing else, matching both SUMMARYs' closing claims.
- `.planning/STATE.md`: `wc -l` = 4777, monotonically grown from 4716 (pre-phase base) → 4738 (after 86-01) → 4777 (after 86-02); not truncated or collapsed. No `gsd-tools state`/`roadmap` write-subcommand invocation found in any of the 8 phase commit messages.
- Pre-existing gate failure cross-check: all 5 failure signatures disclosed in `86-GATE-EVIDENCE.md` (`kettle-runtime:compileTestScala`, `KettleKmpGroundTruthDualTargetTest`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`, `MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) are byte-for-byte the same signatures already disclosed in Phase 84's and Phase 85's own `*-GATE-EVIDENCE.md` files — genuinely pre-existing, not phase-86-introduced regressions.

### Fresh Test Re-Runs Performed By This Verification

All run with `--rerun` (confirmed actually forced a fresh execution, not a stale UP-TO-DATE result, by checking test-result XML timestamps against the run's own wall-clock time) and a cleared `~/.kettle/consumer-cache`:

| Suite | Result |
|---|---|
| `:kettle-compiler-plugin:test --tests "*Nothing*"` (`NothingErasureAcceptanceTest`) | 3/3 PASSED |
| `:kettle-tasty-emitter:test --tests "*Nothing*" --tests "*ErasureTableAgreement*"` | All Nothing/ErasureTableAgreement cases PASSED (`ErasureTableAgreementTest` 21/21, `JvmDescriptorsTest`/`VarargOverloadDisambiguationTest`/`RuntimeBackingSpecTest` Nothing-specific cases all PASSED) |
| `:kettle-mapper:test --tests "*JvmErasureTest*"` | 18/18 PASSED, XML `tests="18" skipped="0" failures="0" errors="0"`, fresh timestamp |
| `:kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | 15/15 PASSED |

### Discrepancies Found (minor, cosmetic — not fixed, recorded per instructions)

1. **Gradle `--rerun` + `--tests` across a multi-module selector can silently report a module `UP-TO-DATE` with zero tests executed in that module**, when Gradle's own test-filter matching for that invocation decides no tests in that module match the filter closely enough to force a fresh run (observed for `:kettle-mapper:test` in a combined `:kettle-mapper:test :kettle-tasty-emitter:test --tests "*Nothing*" --tests "*ErasureTableAgreement*" --rerun` invocation). This is a Gradle CLI/test-filter interaction quirk, not a defect in Phase 86's work — re-running `:kettle-mapper:test --tests "*JvmErasureTest*" --rerun` in isolation forced a genuinely fresh execution (confirmed via XML timestamp), and it passed. No impact on the verdict; noted so a future verifier isolates per-module test invocations rather than trusting a combined multi-module `--rerun` command's "UP-TO-DATE" at face value.
2. **`.planning/STATE.md`'s YAML frontmatter is not strict YAML** (unquoted multi-line plain scalars contain `: ` sequences, e.g. `(83-88): erasure/value-class residuals`, which `PyYAML.safe_load` rejects). This predates Phase 86 — the identical pattern already exists in the pre-phase base commit `57db84f8`'s `STATE.md` (same `milestone_name` field, same style), so it is not a Phase 86 regression. Cosmetic; not fixed per instructions (substantive items are reported, not silently touched, and this is a repo-wide pre-existing convention, not a Phase 86 defect).

Neither discrepancy affects the goal-achievement verdict.

### Human Verification Required

None. All three success criteria are verified by real, fresh, passing JVM-executing tests with substantive assertions (not prose claims), and all claimed artifacts/commits/diffs independently reproduce.

### Gaps Summary

No gaps. All three ROADMAP success criteria for Phase 86 are genuinely met: the host/facade erasure split is implemented and table-agreement-tested, the `CHECKCAST` bridge makes a real `Nothing`-returning/accepting call execute on a real JVM (both a synthetic fixture and real Arrow), and Arrow's two previously-skipped `Nothing`-typed call sites (`RaiseKt.getValue`, `RaiseContextualKt.raise`) are confirmed absent from the real `arrow-core-jvm:2.2.3` derivation skip list while the 8 unrelated, Phase-88-owned skips are confirmed present and unchanged. The mid-phase SC2 premise correction (host-only `Void` alias instead of flipping the shared `REFERENCE_ALIASES` table) is real and independently verified in the actual source, not just asserted in prose. Docs are corrected to the measured boundary without over- or under-claiming, and the adjacent, unrelated `kotlin.Result` Known-gap bullet was left untouched as claimed. `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` bookkeeping is internally consistent and was hand-edited (no `gsd-tools` state-mutating subcommand used).

---
*Verified: 2026-10-17T00:30:32Z*
*Verifier: Claude (gsd-verifier)*
