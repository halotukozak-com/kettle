---
phase: 38-companion-surface-backing
verified: 2026-09-17T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 38: Companion-Surface Backing Verification Report

**Phase Goal:** Implement COMPANION-01/COMPANION-02 — real `Status.OK`-style companion-object field access
and real `Response.create(...)` construction, backed by a derived facade that correctly forwards to
http4k's real JVM classfile members instead of throwing `NoSuchMethodError`.

**Verified:** 2026-09-17T00:00:00Z
**Status:** passed
**Re-verification:** No — this is a retroactive backfill (no `38-VERIFICATION.md` existed prior to this
report; the phase was originally closed via `38-GATE-EVIDENCE.md` alone). Findings below are from an
independent check against the actual codebase, not a re-statement of the gate document's own prose.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `@JvmField`-hoisted companion constants (`Status.OK`, `Status.CREATED`, ...) are reachable from a derived Scala facade via a real `GETSTATIC` field read, not an unbacked companion-getter call | ✓ VERIFIED | Read `CompanionFieldRuntimeBacking.kt` directly: `verify()` reads the real host class's compiled fields via ASM and refuses (returns a skip reason) unless the exact name/descriptor/`ACC_STATIC` match; `emitBody()` emits `GETSTATIC owner.field descriptor` + typed return. Wired into `ModuleFacadeRuntimeBacking.kt` line 543-553 (`for (forwarder in spec.fieldForwarders) { ... CompanionFieldRuntimeBacking.verify(...) ... emitBody(...) }`) and `RuntimeBackingSpec.kt` (`FieldForwarder` data class, `fieldForwarders` list, populated by the `objectDef.values` split at line 887). |
| 2 | Kotlin invoke-style companion factories (`Response(status, version)`) execute instead of throwing `NoSuchMethodError` for their real, `@JvmName`-renamed target | ✓ VERIFIED | `RuntimeBackingSpec.kt` line 1088: `realMethodName = def.jvmMethodName ?: realName` — the operator-alias forwarder now targets the real compiled JVM name, not the fictitious `invoke`. |
| 3 | The real, correctly-backed companion factory sibling (`Response.create(...)`) is callable from Scala under its real name | ✓ VERIFIED | `KotlinToScala3Mapper.kt` line 1432-1434: `jvmMethodName?.let { realJvmName -> forwarders += primary.copy(name = realJvmName) }` — an `@JvmName`-renamed declaration is exposed as an additional, ordinarily-named member under its real compiled name. `RuntimeBackingSpec.kt` line 847: `hostName = def.jvmMethodName ?: def.name` targets the real member when forwarding. |
| 4 | Both fixes are proven against the real, unmodified `org.http4k:http4k-core:6.58.0.0` jar (not just a synthetic fixture), real derive → real scalac compile → real JVM execution | ✓ VERIFIED | Independently re-ran (not merely re-read) `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*" --tests "*CompanionFixtureTest*"` myself: `a Scala 3 consumer reads and executes real http4k JvmField-hoisted Status constants` PASSED, `a Scala 3 consumer constructs real http4k Responses via invoke-sugar and via the real create name` PASSED, all 16 tests in both classes PASSED, `BUILD SUCCESSFUL`. Evidence files `38-05-companion01-status-rung3-scala-3.9.0.txt` (`statusGetterSkips (0): []`, `okCode -> SUCCEEDED: 200`, `createdCode -> SUCCEEDED: 201`) and `38-05-companion02-response-rung3-scala-3.9.0.txt` (`invokeSkips (0): []`, `viaInvokeSugar -> SUCCEEDED: 200`, `viaRealJvmName -> SUCCEEDED: 201`) match `38-GATE-EVIDENCE.md`'s quotes character-for-character. |
| 5 | COMPANION-01/COMPANION-02 are correctly recorded as Validated in REQUIREMENTS.md, with no bookkeeping drift | ✓ VERIFIED | `.planning/REQUIREMENTS.md` line 40-47: both `[x]` ticked, citing `38-GATE-EVIDENCE.md`'s SC1/SC2+SC3 PASS verdicts by name. Traceability table (lines 132-133): `COMPANION-01 | Phase 38 | Validated`, `COMPANION-02 | Phase 38 | Validated`. All six plans' `requirements:` frontmatter fields (38-01 through 38-06) map only to COMPANION-01/COMPANION-02 — no orphaned requirement, no unclaimed Phase-38-mapped ID. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt` | New verify/emitBody pair for `GETSTATIC`-backed field forwarder | ✓ VERIFIED | Read all 88 lines: real ASM-based field verification (name+descriptor+`ACC_STATIC` match, refuses otherwise) and real `GETSTATIC`+typed-return emission. Not a stub. |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` | `FieldForwarder` data class, `fieldForwarders` field, `hostName`/`realMethodName` real-JvmName targeting | ✓ VERIFIED | Confirmed by direct grep/read: `FieldForwarder` at line 353, `fieldForwarders` populated at line 887-894 from the `objectDef.values` split, `hostName = def.jvmMethodName ?: def.name` (line 847), `realMethodName = def.jvmMethodName ?: realName` (line 1088). |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` | `spec.fieldForwarders` emission loop | ✓ VERIFIED | Lines 543-553: loop calling `CompanionFieldRuntimeBacking.verify`/`emitBody`, mirroring the pre-existing `operatorAliases` loop shape. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Alternate-name-member emission (`jvmMethodName?.let { forwarders += primary.copy(name = it) }`) | ✓ VERIFIED | Lines 1432-1434, not gated on `fn.isOperator` as claimed — confirmed by reading the surrounding block. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt`, `kettle-model/.../KotlinDecls.kt`, `kettle-model/.../Scala3Tree.kt` | `JvmSignatureFacts` wiring producing `jvmGetterName`/`jvmFieldName`/`jvmMethodName` | ✓ VERIFIED | All three files exist and are part of the frozen-boundary seven-file `src/main` diff (`38-06-frozen-boundary.txt`), confirmed unmodified since (no further diffs against Phase 38's close). |
| `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` | Phase gate: 4 SC verdicts, all PASS, quoting committed evidence | ✓ VERIFIED | Present; all four ROADMAP Phase 38 success criteria verdicts are PASS; every quoted excerpt cross-checked against the actual `evidence/` files — verbatim, not paraphrased. |
| `.planning/REQUIREMENTS.md` (COMPANION-01/02 rows) | Ticked `[x]`/Validated, traceability rows present | ✓ VERIFIED | Confirmed directly, both entries and traceability rows present, citing `38-GATE-EVIDENCE.md`. |
| Evidence files (`evidence/38-0{1,3,4,5,6}-*.txt`) | Real measurement records | ✓ VERIFIED | Read the cited `38-05-companion01-*`/`38-05-companion02-*` files directly; content matches `38-GATE-EVIDENCE.md`'s quotes exactly. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `ModuleFacadeRuntimeBacking.apply` | `CompanionFieldRuntimeBacking.verify`/`emitBody` | `spec.fieldForwarders` loop | ✓ WIRED | Confirmed by direct code read (`ModuleFacadeRuntimeBacking.kt` lines 543-553). |
| `RuntimeBackingSpec.facadeForwarders` | `RuntimeBackingSpec.FieldForwarder` | `objectDef.values` split on `jvmGetterName == null && jvmFieldName != null` | ✓ WIRED | Line 887-894 builds `FieldForwarder` entries; `fieldOwnerInternalName = companionOuterInternalName ?: host` per the documented `@JvmField`-hoisting convention. |
| `KotlinToScala3Mapper.mapFunction` | `RuntimeBackingSpec.methodForwarders`/`buildOperatorAlias` | `Scala3DefDef.jvmMethodName`, threaded via `primary.copy(...)` | ✓ WIRED | `jvmMethodName` set on `primary` in the mapper (line 1335), consumed by `hostName`/`realMethodName` in the emitter (lines 847, 1088) — the same field crossing the mapper→emitter module boundary as claimed. |
| `Http4kConsumerProofTest` | Real `org.http4k:http4k-core:6.58.0.0` jar | Real derive → real `-Werror` scalac compile → real JVM execution | ✓ WIRED | Independently re-ran; both new permanent COMPANION-01/COMPANION-02 test methods PASSED against the real, unmodified jar (not the synthetic `companionFixture`). |
| `REQUIREMENTS.md COMPANION-01/02` | `38-GATE-EVIDENCE.md` | Validated line naming the gate document | ✓ WIRED | Both entries cite `38-GATE-EVIDENCE.md` by name with the correct SC references (SC1 for COMPANION-01; SC2+SC3 for COMPANION-02). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| COMPANION-01 | 38-01, 38-02, 38-03, 38-05, 38-06 | `@JvmField`-hoisted static companion constants get real classfile backing | ✓ SATISFIED | Independently re-ran the real-http4k acceptance test myself; mechanism read directly in `CompanionFieldRuntimeBacking.kt`/`RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt`; `REQUIREMENTS.md` ticked `[x]` Validated with correct traceability row. |
| COMPANION-02 | 38-01, 38-02, 38-04, 38-05, 38-06 | Invoke-style companion factories AND their real-named siblings are both callable from Scala | ✓ SATISFIED | Independently re-ran the real-http4k acceptance test myself; mechanism read directly in `KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`; `REQUIREMENTS.md` ticked `[x]` Validated with correct traceability row. |

No orphaned requirements: `REQUIREMENTS.md`'s traceability table maps only COMPANION-01 and COMPANION-02 to
Phase 38, and every one of the phase's six plans declares one or both of exactly those two IDs — no
additional Phase-38-mapped requirement exists that any plan failed to claim.

### Anti-Patterns Found

None. Scanned all seven `src/main` files named in `38-GATE-EVIDENCE.md`'s frozen-boundary section
(`KotlinToScala3Mapper.kt`, `MetadataMemberExtractor.kt`, `KotlinDecls.kt`, `Scala3Tree.kt`,
`CompanionFieldRuntimeBacking.kt`, `ModuleFacadeRuntimeBacking.kt`, `RuntimeBackingSpec.kt`) for
TODO/FIXME/XXX/HACK/PLACEHOLDER markers — zero matches. Every mechanism read directly is a real,
substantive, correctly-wired implementation with an explicit refuse/skip path on verification failure
(never a silently fabricated value), consistent with this project's "never emit bytecode that lies"
discipline.

### Human Verification Required

None. Both success criteria are backed by real-JVM, real-bytecode measurements that were independently
re-executed during this verification (not merely re-read from prose): `./gradlew :kettle-testkit:test
--tests "*Http4kConsumerProofTest*" --tests "*CompanionFixtureTest*"` — all 16 tests PASSED, `BUILD
SUCCESSFUL`, including the two permanent real-http4k regression tests this phase added.

### Independent Verification Summary (retroactive backfill)

This is a retroactive backfill of a VERIFICATION.md that was never produced when Phase 38 originally
closed — `38-GATE-EVIDENCE.md` and all six `38-0N-SUMMARY.md` files already existed and were read first,
then independently re-checked against the live codebase rather than trusted:

1. **Read the actual mechanism code directly** in all four claimed production files
   (`CompanionFieldRuntimeBacking.kt`, `RuntimeBackingSpec.kt`, `ModuleFacadeRuntimeBacking.kt`,
   `KotlinToScala3Mapper.kt`) — confirmed the GETSTATIC-emission, field-verification, alternate-name-member
   emission, and `hostName`/`realMethodName` real-JVM-name-targeting mechanisms all exist, are substantive,
   and are wired together exactly as both the SUMMARYs and `38-GATE-EVIDENCE.md` describe.
2. **Confirmed all 17 cited commit hashes** (across all six plans) exist in `git log` — none fabricated.
3. **Re-ran, rather than trusted, the tests:** `./gradlew :kettle-testkit:test --tests
   "*Http4kConsumerProofTest*" --tests "*CompanionFixtureTest*"` — 16/16 PASSED, `BUILD SUCCESSFUL`,
   including both permanent real-http4k COMPANION-01/COMPANION-02 regression tests.
4. **Read the cited evidence files verbatim** (`38-05-companion01-status-rung3-scala-3.9.0.txt`,
   `38-05-companion02-response-rung3-scala-3.9.0.txt`) and confirmed every quoted excerpt in
   `38-GATE-EVIDENCE.md` matches character-for-character.
5. **Cross-referenced REQUIREMENTS.md**: both COMPANION-01 and COMPANION-02 show `[x]` Validated with
   correct traceability rows pointing at `38-GATE-EVIDENCE.md`, matching the gate document's own PASS
   verdicts.
6. **Scanned all seven frozen-boundary `src/main` files** for anti-patterns (TODO/FIXME/placeholder/empty
   implementations) — zero matches.
7. **Observed and reverted** the exact same "stale evidence-dir regeneration" artifact the phase's own
   SUMMARYs logged repeatedly (running `:kettle-testkit:test` rewrote four already-committed evidence
   files, including one belonging to Phase 40.1, with fresh non-deterministic temp-dir paths) — reverted
   with `git checkout --`, consistent with every prior plan's own established mitigation; not a new defect,
   not committed.

### Gaps Summary

None. All five derived observable truths verified, all eight required artifacts substantive and wired, all
five key links confirmed, both requirements SATISFIED with correct traceability and no orphans, zero
anti-patterns, and independent re-execution of the real-http4k acceptance tests confirms the phase's own
closing claims hold up under scrutiny — this retroactive backfill finds no discrepancy between what
`38-GATE-EVIDENCE.md`/the SUMMARYs claimed and what actually exists in the codebase.

---

*Verified: 2026-09-17T00:00:00Z*
*Verifier: Claude (gsd-verifier)*
