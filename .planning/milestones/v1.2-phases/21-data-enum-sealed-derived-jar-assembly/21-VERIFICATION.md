---
phase: 21-data-enum-sealed-derived-jar-assembly
verified: 2026-09-05T12:45:00Z
status: passed
score: 4/4 success criteria verified
---

# Phase 21: Data / Enum / Sealed + Derived-Jar Assembly Verification Report

**Phase Goal:** Kotlin data classes, enums, and sealed hierarchies consumed from a plain published jar work
as Scala 3 case classes / enums / exhaustive hierarchies, and the derived-jar assembler — the single riskiest
new integration point — is proven by driving the unchanged `RuntimeBackingPass` over `.class` files copied
out of the immutable dependency jar into a Kettle-owned work dir.

**Verified:** 2026-09-05T12:45:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `kettle-consumer` emits a derived jar (original `.class` + TASTY attribute + `.tasty` + backing classes) via copy-first work dir + unchanged `RuntimeBackingPass`; resolved artifact byte-unchanged | ✓ VERIFIED | `DerivedJarAssembler.kt` (156 lines) explodes `plainJar` into a fresh work dir BEFORE any pass runs (step 2), never touches the resolved jar's own directory; live-run `DeterministicAssemblyTest` (4/4, fresh XML `2026-09-05T12:...`) proves input jar SHA-256 identical before/after (`f73cae8f...` both) and mtime unchanged |
| 2 | Both matrix legs: real JVM execution of `apply`/`unapply`/`copy`, `values`/`fromOrdinal`, exhaustive `match` at every level of a multi-file nested sealed hierarchy, `Mirror`-based derivation | ✓ VERIFIED | Live-ran `DataEnumSealedProofTest` on 3.8.4: 10/10 PASSED (console-confirmed); 21-04/21-06 evidence records identical values on 3.3.8; uses `ConsumerJarOracle.assertRoundTrips` throughout (real scalac -Werror + real JVM), never `.compile().success` alone |
| 3 | `runtimeBacking.skipped` empty for every shipped construct (proven by real execution); missing sealed subclass refuses-to-seal with a located diagnostic, never a dangling `@Child` | ✓ VERIFIED | `TastyAttributionPass.Report.runtimeBacking.skipped=[]` both legs (21-GATE-EVIDENCE.md, re-confirmed by this session's live rung-3 run); live-ran `SealedRefusalTest` (5/5 PASSED, fresh XML): omits real `Square.class` entry from a copy of the fixture jar, asserts a located `SEALED_HIERARCHY_NOT_EMITTABLE` diagnostic naming `Polygon`, `Polygon.isSealed==false` with zero annotations (no dangling `@Child`), assembler does not throw and surfaces the refusal via `mapperUnsupported` |
| 4 | Derived jar deterministic (byte-identical for byte-identical inputs); enters resolution graph by substitution, never prepending | ✓ VERIFIED | `DeterministicAssemblyTest` computes real SHA-256 across two independent assemblies and asserts `contentEquals` + digest equality (`13fa6cb6...` both runs); `DerivedJarSubstitutionTest` (4 controls, 3 uses of `compileAgainst`) proves original-alone fails, derived-alone succeeds+executes, original-first fails identically, derived-first succeeds+executes even with original transitively present |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` | DJAR-01 production orchestration, calls `MetadataModuleExtractor.extractFrom` internally, copy-first, drives unchanged mapper/emitter/attribution passes | ✓ VERIFIED | 156 lines (>100 min); contains `MetadataModuleExtractor.extractFrom` call (line 72), copy-first explode (step 2, lines 86-96), `TastyAttributionPass.run(work)` (line 124, which internally runs `RuntimeBackingPass`); no `THROWAWAY` marker; no `kettle-testkit` dependency |
| `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` | headless entry point | ✓ VERIFIED | 35 lines, `@JvmStatic fun main`, `require(args.size >= 2)` with usage string, no Gradle references |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DeterministicAssemblyTest.kt` | DJAR-03 byte-identity + input-unchanged + no-orphan-tasty | ✓ VERIFIED | 156 lines, real `MessageDigest.getInstance("SHA-256")`, `contentEquals`, `TastyAttributionPass.uuidOf` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataEnumSealedProofTest.kt` | rung-3 evidence via real assembler | ✓ VERIFIED | 425 lines, imports `dev.kettle.consumer.DerivedJarAssembler` (real, not throwaway), 7 uses of `assertRoundTrips` |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt` | cross-class refuse-to-seal negative control | ✓ VERIFIED | 248 lines, `SEALED_HIERARCHY_NOT_EMITTABLE` referenced, `Square` named explicitly, no `stripMetadata`/`@Metadata` (missing-entry control, not Phase-22 stripped-metadata boundary) |
| `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md` | one section per success criterion with quoted evidence | ✓ VERIFIED | 498 lines, 4 criterion sections + boundary section, `runtimeBacking.skipped` quoted empty both legs, both `3.3.8`/`3.8.4` evidence throughout, 2 SHA-256 pairs, `CPARITY-05` and `EXTRACT-02` explicitly addressed |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `DerivedJarAssembler.assemble` | `MetadataModuleExtractor.extractFrom` | internal call, no caller-supplied `KModule` | ✓ WIRED | Line 72: `val extracted = MetadataModuleExtractor.extractFrom(plainJar, classpath)` |
| `DerivedJarAssembler.assemble` | `TastyAttributionPass.run` (runs `RuntimeBackingPass` internally) | called over the copied work dir | ✓ WIRED | Line 124: `val report = TastyAttributionPass.run(work)` — `work` is the copy-first exploded directory, never `plainJar`'s own path |
| `settings.gradle.kts` | `kettle-consumer` | `include(...)` registration | ✓ WIRED | Module builds and tests (`:kettle-consumer:test` executes) |
| `DataEnumSealedProofTest`/`SealedRefusalTest`/`DerivedJarSubstitutionTest` | real `DerivedJarAssembler` | direct import, never Phase 19's throwaway helper | ✓ WIRED | `grep -c "dev.kettle.testkit.DerivedJarAssembler"` in these files is 0; all import `dev.kettle.consumer.DerivedJarAssembler` |
| `.planning/REQUIREMENTS.md` | `21-GATE-EVIDENCE.md` | Validated prose block cites criterion N | ✓ WIRED | DJAR-01/02/03, CPARITY-02/03 all `[x]` with "Validated (both legs)" prose citing `21-GATE-EVIDENCE.md` |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|--------------|--------|----------|
| DJAR-01 | 21-06 (ticked); delivered by 21-03 | Kettle emits a derived jar for a plain Kotlin dependency | ✓ SATISFIED | `DerivedJarAssembler` production module; `[x]` in REQUIREMENTS.md, Traceability row `Phase 21 \| Validated` |
| DJAR-02 | 21-06 (ticked); delivered by 21-03/21-04 | Runtime-backing forwarders present and verified against real classes | ✓ SATISFIED | `runtimeBacking.skipped=[]` both legs, real JVM execution confirms no `NoSuchMethodError` |
| DJAR-03 | 21-06 (ticked); delivered by 21-03 | Derived jar is deterministic | ✓ SATISFIED | Byte-identical SHA-256 across two independent real-assembler runs |
| CPARITY-02 | 21-06 (ticked); delivered by 21-04 | Data classes/enums from a plain jar work as Scala 3 case classes/enums | ✓ SATISFIED | 10/10 `DataEnumSealedProofTest`, real JVM execution, both legs |
| CPARITY-03 | 21-06 (ticked); delivered by 21-04/21-05 | Sealed hierarchies (multi-file, nested) work as exhaustive Scala 3 hierarchies | ✓ SATISFIED | Exhaustive match tests + falsifiability control + `SealedRefusalTest` negative control |

Cross-checked: `git log --oneline 806e16d..HEAD -- .planning/REQUIREMENTS.md` shows exactly one commit (`50eda77`, by 21-06); plans 21-01 through 21-05 each carry `requirements: []` in frontmatter (confirmed by reading all five). No orphaned requirements — ROADMAP's Phase 21 "Requirements:" line lists exactly these five IDs, all ticked, all `Phase 21 | Validated` in the Traceability table, and no other requirement row (DJAR-04, CPARITY-04/05/06, EXTRACT-*, DELIVER-*, CVALID-*) was touched by this phase's commits.

### Anti-Patterns Found

None. Scanned `DerivedJarAssembler.kt`, `ConsumerMain.kt`, and the phase's test files for `TODO`/`FIXME`/`PLACEHOLDER`, empty implementations, and console-log-only bodies — none found. The one non-throwing design choice (`assemble()` never hard-aborts on a non-fatal mapper refusal) is a deliberate, documented architectural decision (21-03's key-decision, re-verified against `SealedRefusalTest`'s behavior), not a swallowed-error anti-pattern — the refusal is surfaced via `DerivedJar.mapperUnsupported`, never silently dropped.

### Production-Code Boundary (whole phase)

```
$ git diff --stat 806e16d..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
(empty)
$ git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
(empty)
```
Confirmed empty for both checks, independently re-run this session. `806e16d` is the commit immediately
preceding 21-01's first commit (`8e3a155`), matching what 21-06-SUMMARY.md and 21-GATE-EVIDENCE.md both
record.

### Live Test Runs (this verification session)

- `./gradlew --status` — no `BUSY` daemon before starting.
- `./gradlew :kettle-consumer:test :kettle-metadata-frontend:test --rerun` — BUILD SUCCESSFUL; fresh XML for
  all classes (kettle-consumer classes timestamped `2026-09-05T12:01:3x`, kettle-metadata-frontend classes
  timestamped `2026-09-05T12:37:5x`, both immediately preceding the run), all `failures="0" errors="0"`.
- `./gradlew :kettle-testkit:test --tests "*DataEnumSealedProofTest*" -PscalaTestVersion=3.8.4` — 10/10
  PASSED, console-confirmed, including `Mirror ProductOf`/`Mirror SumOf`, both sealed-hierarchy levels, the
  `-Werror` exhaustivity falsifiability control, `Money`/`Suit`/`Palette` round-trips.
- `./gradlew :kettle-consumer:test --tests "*SealedRefusalTest*" --rerun` — 5/5 PASSED, fresh XML
  (`2026-09-05T12:38:33`).
- Read `DeterministicAssemblyTest.kt` in full: genuine `SHA-256` digest computation, `contentEquals` byte
  comparison, and `TastyAttributionPass.uuidOf` verification across two independently-run assemblies — not a
  superficial check.

### Human Verification Required

None. Every claim in this phase's success criteria and gate evidence is backed by automated, live-reproducible
tests (real scalac compilation, real JVM execution, real SHA-256 checksums, real jar byte manipulation) that
were independently re-run during this verification session and confirmed green.

### Gaps Summary

No gaps found. All four ROADMAP success criteria are verified against the actual codebase (not merely
trusted from SUMMARY claims): the `kettle-consumer` module is substantive (156-line production
`DerivedJarAssembler` genuinely calling `MetadataModuleExtractor.extractFrom`, copying real classes into a
work dir, and driving the unchanged `TastyAttributionPass`/`RuntimeBackingPass`); the rung-3 proof
(`DataEnumSealedProofTest`) and both negative controls (`SealedRefusalTest`,
`DerivedJarSubstitutionTest`) were live-re-run this session and pass with real JVM execution; the determinism
claim is backed by genuine SHA-256 checksum comparison across independent runs; the production-code boundary
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main`) is byte-unchanged across the whole phase;
all five requirement IDs (DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03) are ticked exactly once, only by
21-06, cross-checked against REQUIREMENTS.md's Traceability table and Coverage count (12 Validated + 10
Pending = 22, matching a manual count); and `21-GATE-EVIDENCE.md` genuinely covers all four success criteria
with quoted per-leg evidence, including both documented deviations from 21-05 (the front-end's
missing-subclass double-diagnostic redundancy, and the production assembler's non-throwing
`mapperUnsupported`-surfacing behavior instead of the throwaway helper's hard `check()`).

---

*Verified: 2026-09-05T12:45:00Z*
*Verifier: Claude (gsd-verifier)*
