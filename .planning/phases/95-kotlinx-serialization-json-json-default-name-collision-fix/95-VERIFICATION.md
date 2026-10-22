---
phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
verified: 2026-10-22T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix Verification Report

**Phase Goal:** A bare, qualified reference to `kotlinx.serialization.json.Json.Default`, and an explicit
`import` of it, both resolve from a real Scala 3 caller against the real published
`kotlinx-serialization-json-jvm` jar, without disturbing the already-correct `Json(builderAction)`
default-argument forwarding.
**Verified:** 2026-10-22
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Bare qualified reference `Json.Default` resolves against the real jar, compiling under `-Werror` | VERIFIED | Re-ran `:kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` myself: 10/10 PASSED including `a bare qualified reference to Json Default resolves and returns the real singleton`. |
| 2 | Explicit `import kotlinx.serialization.json.Json.Default` resolves (no `Ambiguous overload`) | VERIFIED | Same fresh run: `an explicit import of Json Default resolves` PASSED. |
| 3 | `Json(builderAction)` / `Json(from, builderAction)` builder's own default-argument forwarding still works, zero regression | VERIFIED | Same fresh run: `both arities of the Json builder still forward their default` PASSED; also `Json Default round-trips built-in serializers` and the sealed-hierarchy polymorphic round trip PASSED. |
| 4 | Real, value-asserted JVM execution proof on the (single) 3.9.0 matrix leg | VERIFIED | Fresh run is a real JUnit5/Gradle/JVM execution against the real published jar (not a mock); `gradle.properties` confirms `kettleScalaLtsVersion=3.9.0`/`kettleScalaLatestVersion=3.9.0` (single leg, as disclosed in ROADMAP.md's own Success Criterion 4 amendment). |
| 5 | Production fix exists in code and is load-bearing (not just tests) | VERIFIED | `KotlinToScala3Mapper.relocateCompanionNamedFactories` exists and is called from `mapModule` (2 hits via grep); `DefaultForwarder.hostName` exists in `RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt` and is used for the `$default` INVOKESTATIC target, distinct from the emitted method's own `name`. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-mapper/.../KotlinToScala3Mapper.kt` (`relocateCompanionNamedFactories`) | Module-wide post-pass re-homing a same-named top-level factory onto its non-enum companion as `apply` | VERIFIED | Function exists (line 164), called from `mapModule` (line 148). Full `:kettle-mapper:test` run: 398 tests, 0 failures, 0 errors (JUnit XML, freshly measured). |
| `kettle-tasty-emitter/.../RuntimeBackingSpec.kt` (`DefaultForwarder.hostName`) | A host-method-name field distinct from the emitted method's own name, used for the `$default` lookup | VERIFIED | Field exists (default `= name`), populated via `def.jvmMethodName ?: def.name` (with a value-class-mangled carve-out), consumed by sidecar render/parse (`SidecarSuffixTag.HOST`). |
| `kettle-tasty-emitter/.../DefaultForwarderRuntimeBacking.kt` | `verify`/`emitBody` target `hostName`, not `name`, for the `$default` INVOKESTATIC | VERIFIED | Lines 69/72/193 all reference `forwarder.hostName` for the `$default` key/INVOKESTATIC target. Full `:kettle-tasty-emitter:test` run: 746 tests, 0 failures, 0 errors (freshly measured). |
| `kettle-compiler-plugin/.../CompanionFactoryRelocationAcceptanceTest.kt` | Synthetic end-to-end fixture, real kotlinc+Kettle+scalac+JVM pipeline | VERIFIED | Freshly re-ran: 8/8 PASSED. |
| `kettle-testkit/.../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` | Real-library proof: SC1-SC4 plus `JsonPrimitive` generality | VERIFIED | Freshly re-ran: 10/10 PASSED. |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `relocateCompanionNamedFactories`'s relocated `apply` | real host static method (`JsonKt.Json`) | `jvmMethodName`/`jvmOwnerInternalName`/`jvmOwnerIsStatic` carried onto the moved `Scala3DefDef`, consumed by `RuntimeBackingSpec.facadeForwarders`/`companionFacadeSpec` | WIRED | `javap` evidence in 95-GATE-EVIDENCE.md (reproduced in narrative, not re-run by me) shows `Json$.apply(...)` bodies `invokestatic kotlinx/serialization/json/JsonKt.Json`/`.Json$default`; my own fresh test run exercising the real derived jar passed, which is only possible if this wiring holds at runtime (a broken link would throw `NoSuchMethodError`/`AbstractMethodError`, not just fail to compile). |
| Relocated reduced-arity `apply` | `JsonKt.Json$default` | `DefaultForwarder.hostName = def.jvmMethodName ?: def.name` feeding `DefaultForwarderRuntimeBacking.verify`/`emitBody` | WIRED | Same reasoning: the "both arities of the Json builder still forward their default" test passed on a fresh run, which requires the reduced-arity overload to correctly bounce through `Json$default`, not a non-existent `apply$default`. The GATE-EVIDENCE's independent half-revert proof (emitter files reverted to base, mapper fix kept) demonstrates this link is load-bearing: all 8/8 synthetic tests failed with exactly `NoSuchMethodError: 'kettle.sample.Cfg kettle.sample.Cfg$.apply(int)'` until the emitter fix was restored. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| SERFIX-01 | 95-01, 95-02, 95-03, 95-04 | `Json.Default` reachable (bare + import), builder forwarding preserved | SATISFIED | `.planning/REQUIREMENTS.md:28` ticked `[x]`, traceability row `| SERFIX-01 | Phase 95 | Complete |` (line 112); fresh test runs independently confirm the behavior, not just the bookkeeping tick. |

No orphaned requirements found — SERFIX-01 is the phase's only requirement and is claimed by all four plans' SUMMARYs.

### Anti-Patterns Found

None found in the three touched production files. No `TODO`/`FIXME`/`PLACEHOLDER`, no empty-body stubs, no
console-log-only handlers in `relocateCompanionNamedFactories`, `DefaultForwarder.hostName`, or the
`DefaultForwarderRuntimeBacking` host-name consumers. The code reads as a real, non-trivial implementation
(index building, erasure-collision guard, located diagnostics for ineligible shapes, empty-facade removal),
consistent with the narrative in 95-03-SUMMARY.md.

### Human Verification Required

None. All four success criteria are machine-verifiable and were independently re-measured in this
verification pass (not merely re-read from SUMMARY/GATE-EVIDENCE claims).

### Test Count Cross-Check (claimed vs. independently measured)

| Suite | Claimed (SUMMARY/GATE-EVIDENCE) | Measured fresh (this verification, `--rerun`, JUnit XML) | Match |
|---|---|---|---|
| `:kettle-mapper:test` (full module) | 398 tests / 0 failures | 398 / 0 failures / 0 errors | MATCH |
| `:kettle-tasty-emitter:test` (full module) | 746 tests / 0 failures | 746 / 0 failures / 0 errors | MATCH |
| `CompanionFactoryRelocationAcceptanceTest` | 8/8 PASSED | 8/8 PASSED (JUnit XML: tests=8, failures=0, errors=0) | MATCH |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` | 10/10 PASSED | 10/10 PASSED (JUnit XML: tests=10, failures=0, errors=0) | MATCH |

All four numbers claimed in the gate evidence and plan summaries were reproduced exactly on a fresh,
independent `--rerun` in this verification session (no `~/.kettle/consumer-cache` existed to clear, so the
caching concern the phase's own validation strategy names does not apply here). No discrepancy found.

### Production Code Confirmation

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`: `relocateCompanionNamedFactories`
  is a real private function (not a stub), invoked once from `mapModule` at line 148, defined starting at line
  164. It performs the full post-pass described in the research/summary docs (indexing companions, moving
  eligible facade methods, an erasure-collision guard via `MEMBER_NAME_COLLISION`, dropping emptied facades).
- `kettle-tasty-emitter/.../RuntimeBackingSpec.kt` / `DefaultForwarderRuntimeBacking.kt`: `DefaultForwarder
  .hostName` exists, defaults to `name` for backward compatibility, is populated with the real jvmMethodName
  precedence, and is consumed (not just stored) by `verify`/`emitBody` for the `$default` target — confirmed
  by direct `grep` of the call sites (lines 69, 72, 193 in `DefaultForwarderRuntimeBacking.kt`).
- Note: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt` was
  refactored by an unrelated, later commit (`743ea4b8`, a `SidecarSuffixTag`/`parseSidecarSuffixes` helper
  replacing hand-computed index arithmetic) that the 95-04 SUMMARY explicitly discloses as a pre-approved,
  additive, behavior-preserving exception landed by the orchestrator between 95-03 and 95-04. My own fresh
  746/0 `kettle-tasty-emitter` run (which exercises this refactored sidecar code, since `DefaultForwarder
  .hostName`'s round trip depends on it) confirms it did not break anything.

### Bookkeeping Consistency

- `.planning/REQUIREMENTS.md:28` — `[x] **SERFIX-01**` — confirmed.
- `.planning/REQUIREMENTS.md:112` — `| SERFIX-01 | Phase 95 | Complete |` — confirmed.
- `.planning/ROADMAP.md:713` — Progress row `| 95. kotlinx-serialization-json — Json.Default Name-Collision Fix | 4/4 | Complete | 2026-10-22 |` — confirmed.
- `.planning/ROADMAP.md:448,504-536` — Phase 95 section checkbox `[x]` (completed 2026-10-22), goal/success
  criteria/plans all present and all 4 plan checkboxes ticked — confirmed.
- `docs/FEATURE_PARITY.md:213` — new fix row in the Engine fidelity table describing the companion-relocation
  fix in plain words, generalized beyond `Json` (`JsonPrimitive.serializer()`, `kotlin.random.Random.Default`,
  `kotlinx.coroutines.Job.Key`), citing the correct test files, no GSD phase/requirement IDs in the prose —
  confirmed.
- `docs/FEATURE_PARITY.md` — the old "Json.Default is unreachable from Scala" Known-gap bullet is gone
  (`grep -F "is unreachable from Scala" | grep -F "Json.Default"` returns 0 hits) — confirmed.
- `docs/FEATURE_PARITY.md:362-390` — exactly 4 new disclosed residual bullets present and each tied to a
  measured fact from this phase:
  1. Enum with a same-named top-level factory still collides (by design, no enum forwarder backing).
  2. Same-named extension/top-level-property/suspend/context-parameter function still collides (by design,
     refused with a located diagnostic).
  3. Companion handle's own static type exposes none of the companion's members (`Json.Default.configuration`
     needs `.asInstanceOf[Json]`) — pre-existing, separate mechanism.
  4. Value-class-mangled or vararg factory relocated onto a companion can lose its runtime backing
     (`JsonPrimitive`'s 4 overloads; http4k's `PriorityList` vararg factory) — measured, disclosed,
     not fixed, both are `kettle-tasty-emitter` defects, neither exercised by a committed test.
  — confirmed; the two pre-existing residuals named in the task instructions (`JsonPrimitive` value-class
  mangling, http4k `PriorityList` vararg) are correctly folded into bullet 4 and were not re-flagged as new
  findings, per instruction.

### Gaps Summary

None. Every claim in the four plan SUMMARYs and the GATE-EVIDENCE file that this verification pass could
independently re-measure (test counts, production-code existence and wiring, bookkeeping ticks, docs
disclosure) reproduced exactly. The phase's own disclosed residuals (companion-handle member-less type;
`JsonPrimitive`/`PriorityList` runtime-backing gaps; two `kettle-gradle-plugin` network-stall test failures
unrelated to this phase's files) are correctly scoped as non-gating and were not re-litigated here, per the
task's own instruction not to re-flag already-disclosed, non-gating items.

The five untracked phase directories (`38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
`40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
`57-ergonomics-ground-truth-spikes-verdicts/`) remain present and untouched in the working tree, as expected
— these predate Phase 95 and are unrelated to it.

**Overall verdict: Phase 95 genuinely achieved its goal.** `kotlinx.serialization.json.Json.Default` is
reachable from a real Scala 3 caller via both a bare qualified reference and an explicit import, against the
real published jar, with the builder's own default-argument forwarding (`Json(builderAction)`,
`Json(from, builderAction)`) independently confirmed still working. The production fix is real (not a stub),
wired end to end (mapper relocation + emitter host-name divergence, each independently necessary per the
gate's own half-revert proof), and all bookkeeping is consistent and accurate.

---

_Verified: 2026-10-22_
_Verifier: Claude (gsd-verifier)_
