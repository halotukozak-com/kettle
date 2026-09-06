---
phase: 22-extensions-context-params-mirror-version-skew-policy
verified: 2026-09-05T18:20:00Z
status: passed
score: 4/4 success criteria verified (EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05)
verdict: PASS
re_verification:
  previous_status: none
  note: initial verification
human_verification: []
---

# Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy — Verification Report

**Phase Goal:** Kotlin extension functions and context parameters consumed from a plain published jar
resolve via Scala 3 dot-syntax / `using` clauses and execute; the metadata-version-skew tolerance and
signed/multi-release jar hygiene are implemented as first-class features; `Mirror` derivation holds on
the consumer path.

**Verified:** 2026-09-05
**Status:** PASS
**Re-verification:** No — initial verification.

## Method

- Read ROADMAP Phase 22 section (goal + 4 success criteria + v1.2 cross-cutting rules), 22-CONTEXT.md,
  22-GATE-EVIDENCE.md, all seven 22-0N-SUMMARY.md, REQUIREMENTS.md rows for the four IDs.
- Inspected the production code actually shipped: `MetadataModuleExtractor.kt` (too-new-mv wiring),
  `DerivedJarAssembler.kt` (signed + MRJAR wiring), `SignedJarHygiene.kt`, `MultiReleaseJarSupport.kt`,
  the full `git diff f2b477e..HEAD` of `KotlinToScala3Mapper.kt` and `RuntimeBackingSpec.kt`.
- Inspected the cited test classes (`ExtensionOperatorAliasProofTest`, `MirrorFormalValidationTest`,
  `TooNewMetadataVersionDiagnosticTest`, plus the assembly/proof tests).
- **Live re-ran** 14 test classes on the Scala 3.3.8 leg (fresh XML, 2026-09-05T18:11–18:12Z):
  all green, real per-class test counts, 0 failures / 0 errors.

## Goal Achievement — Observable Truths

| # | Truth (ROADMAP success criterion) | Status | Evidence |
|---|---|---|---|
| 1 | Extension function via dot-syntax + context param via `given`/explicit `using` execute from a plain jar, both legs; operator aliases route through Kettle-authored `extension` members, dependency jar classes never mutated | ✓ VERIFIED | `ExtensionContextParamProofTest` (6/6, live) → `Point(3,4).doubled().x`=6, `weight(5)`/`weight(using x)(5)`=15; `ExtensionOperatorAliasProofTest` (2/2, live) → `(Point(1,1)+Point(2,2)).x`=3 AND `PointKt.class`/`WeighingKt.class` SHA-256 byte-identical before==after, alias lands on new `Point$package$.class` |
| 2 | `Mirror` derivation works for data classes + sealed hierarchies from a plain jar, both legs, no dedicated Kettle Mirror code | ✓ VERIFIED | `MirrorFormalValidationTest` (6/6, live) — its OWN class, OWN `derived()` helper, no import of `DataEnumSealedProofTest`; `Mirror.ProductOf[Money]` both fields (11, "USD"), `Mirror.SumOf[Shape].ordinal` discriminating (Circle=1, Square=0); zero hand-rolled Mirror instance (regex scan of all `kettle-*/src/main`), 10-file surface baseline pinned |
| 3 | Newer/older kotlinc read leniently — one module-level warning, never abort; `@Metadata`-less classes refused | ✓ VERIFIED | `TooNewMetadataVersionDiagnosticTest` (5/5, live): every-class-patched → exactly 1 `<module>` diagnostic, `result.module` == un-patched extraction; one-class-patched → still exactly 1; stripped-class refusal ("no @kotlin.Metadata") separate & unaffected. `TooNewMetadataVersionAssemblyTest` (3/3, live) end-to-end → derived jar still executes `Money.copy`→8. Older-kotlinc leg covered by `MetadataVersionGroundTruthTest` (6/6, live, permanent from Phase 19) |
| 4 | Signed jar (sig stripped, `Sealed:` neutralised) + MRJAR (every `versions/N/` copy patched) handled or refused; front-end reads `contextParameters` + legacy `contextReceiverTypes` | ✓ VERIFIED | `SignedJarAssemblerProofTest` (3/3, live) → real `jarsigner` fixture, no `.SF`/`.RSA` survivor, `Ticket(...).label.length`=4. `MultiReleaseJarAssemblerProofTest` (3/3, live) → every `META-INF/versions/9/` copy carries base `.tasty` UUID, `Multi-Release: true` preserved, `Coupon("SAVE10").codeLength()`=6. `contextReceiverTypes` VACUOUSLY satisfied — pinned kotlinc 2.4.0 hard-rejects `-Xcontext-receivers`, never populates the legacy field (`ContextReceiverTypesMeasurementTest`, permanent) |

**Score: 4/4 success criteria verified.**

## Requirements Coverage

| Requirement | Source Plan | Status | Evidence |
|---|---|---|---|
| EXTRACT-04 | 22-04 (ticked 22-07) | ✓ SATISFIED | Truth 3. `MetadataModuleExtractor.kt:48-76` — `var tooNewMvWarned` one-shot flag + `Comparable` `JvmMetadataVersion` ceiling check; `MetadataReader.kt` byte-unchanged (no 2nd `readLenient` call site). Documented scope bound: no real newer-format artifact exists — synthetic `mv=[99,0,0]` exercises the ceiling comparison + module-level emission only. |
| DJAR-04 | 22-05 + 22-06 (ticked 22-07) | ✓ SATISFIED | Truth 4. New `SignedJarHygiene.kt` + `MultiReleaseJarSupport.kt` in `kettle-consumer/src/main`; `DerivedJarAssembler` step 2 (signed) + step 6.5 (MRJAR). Full support on both shapes, refusal path unused. Unsigned/no-versions inputs proven byte-inert (`DeterministicAssemblyTest` 4/4 live, SHA-256 unchanged from 21-03). |
| CPARITY-04 | 22-01 + 22-02 (ticked 22-07) | ✓ SATISFIED | Truth 1. Operator-alias fix scoped to `KotlinToScala3Mapper.mapFunction` early-return relaxation + `RuntimeBackingSpec.extensionOperatorAliasForwarders` (ordinary `Forwarder`, not `OperatorAlias`). |
| CPARITY-05 | 22-03 (ticked 22-07) | ✓ SATISFIED | Truth 2. Genuinely independent `MirrorFormalValidationTest`, own execution, own re-measured ordinals. |

Coverage line recomputed correctly: Validated 16 / Pending 6 = 22.

## Production-Code Boundary (v1.2 cross-cutting rule)

| Tree | `git diff f2b477e..HEAD` | Verdict |
|---|---|---|
| `kettle-model/src/main` | empty | ✓ byte-unchanged the whole phase |
| `kettle-mapper/src/main` + `kettle-tasty-emitter/src/main` | `KotlinToScala3Mapper.kt` (+88/-45), `RuntimeBackingSpec.kt` (+58/-13) | ✓ `git log` on those trees shows ONLY commits `4cf9ed4` / `37e3c3c` (22-02). Full diff inspected — exclusively the extension-operator-alias routing (the pre-blessed exception). `OperatorAliasRuntimeBacking.kt` / `ModuleFacadeRuntimeBacking.kt` byte-unchanged. |
| `kettle-metadata-frontend/src/main` | `MetadataModuleExtractor.kt` (+23) | ✓ in-scope (this phase's own module) |
| `kettle-consumer/src/main` | `SignedJarHygiene.kt` (new), `MultiReleaseJarSupport.kt` (new), `DerivedJarAssembler.kt` (+35) | ✓ in-scope (this phase's own module) |

`git status --porcelain` clean; only new `.planning/phases/13-*` plan files untracked (unrelated).

## Spot-Check of Load-Bearing Claims

1. **22-02 operator alias does NOT mutate the dependency jar** — CONFIRMED. `ExtensionOperatorAliasProofTest`
   test 2 asserts SHA-256(`PointKt.class`) and SHA-256(`WeighingKt.class`) identical between the original
   fixture jar and the derived jar, and that `Point$package$.class` is absent from the original / present in
   the derived. Passed on live re-run. The `RuntimeBackingSpec.kt` diff routes the alias to a `Forwarder`
   landing on the Kettle-authored `$package$` facade via `INVOKESTATIC` — no `.class` patch of the real host.
2. **CPARITY-05 evidence independent of Phase 21** — CONFIRMED. `MirrorFormalValidationTest` is a separate
   file, separate `derived()` helper, separate fixture-jar system-property injection, its own
   `ConsumerJarOracle` executions, its own re-measured `Mirror.SumOf` ordinals. It does not import,
   reference, or depend on `DataEnumSealedProofTest`. Own XML, own run.
3. **EXTRACT-04 exactly-one-diagnostic + module still extracts** — CONFIRMED. `TooNewMetadataVersionDiagnosticTest`
   test 1 (every class patched → `moduleDiagnostics.size == 1`, no per-class `metadata version` diagnostic),
   test 2 (`baseline.module == patched.module` — full data-class equality), test 3 (one class patched →
   still exactly 1). End-to-end via real `DerivedJarAssembler` in `TooNewMetadataVersionAssemblyTest`.
   All green on live re-run.
4. **DJAR-04 signed + MRJAR both execute at rung-3, both legs** — CONFIRMED on 3.3.8 by live re-run
   (`SignedJarAssemblerProofTest` 3/3, `MultiReleaseJarAssemblerProofTest` 3/3). 3.8.4 leg per
   22-GATE-EVIDENCE.md (non-overlapping XML windows `17:56:48Z`–`17:57:21Z`); these front-end/assembler
   behaviours are Scala-version-independent, only the rung-3 scalac/JVM step varies and the gate records
   both legs green with identical executed values.
5. **Production boundary respected** — CONFIRMED (see table above).

## Anti-Patterns Scanned

No blocker or warning anti-patterns. New production files (`SignedJarHygiene.kt`,
`MultiReleaseJarSupport.kt`, the `MetadataModuleExtractor.kt` delta) are substantive, wired into
`DerivedJarAssembler` / `extract()`, and exercised by both unit and rung-3 tests. No TODO/FIXME/stub
patterns in the phase's production surface.

## Concerns (non-blocking)

1. **EXTRACT-04 "unrecognized constructs skipped with a located diagnostic" is proven only via a synthetic
   `mv=[99,0,0]` bump**, not a genuinely newer Kotlin metadata format carrying a genuinely unrecognized
   construct — no such artifact exists (Kettle's build compiler and reader ceiling are both 2.4.0). This
   scope bound is explicitly named in both 22-GATE-EVIDENCE.md and the REQUIREMENTS.md prose, consistent
   with the BOUNDS-01 / EXTRACT-02 partial-close precedent. The version-ceiling comparison and the
   one-module-level-emission ARE fully proven; the older-kotlinc direction is covered by Phase 19's
   permanent `MetadataVersionGroundTruthTest`. Acceptable honest partial.
2. **A jar that is BOTH signed AND multi-release** is not exercised by a dedicated fixture. The two
   mechanisms compose without conflict by construction (`stripSignature` preserves `Multi-Release`;
   `patchVersionedCopies` is a no-op with no `META-INF/versions/`), and this is documented as a
   carried-forward note. Low risk.
3. **The 3.8.4 leg was not independently re-run during this verification** — relied on 22-GATE-EVIDENCE.md's
   recorded non-overlapping XML windows and per-leg executed-value tables. The gate's `--rerun` regression
   guard (24 classes, 118 tests, both legs, fresh XML) plus the full `./gradlew build` both legs
   (1407 tests, 0/0) are documented in detail.
4. **Carried-forward partials** (`PermittedSubclasses` capture-but-unconsumed; `MetadataTypeMapper.classifierRef`
   nested-class dot-vs-`$` gap) remain open — correctly NOT re-ticked, correctly carried to Phase 23/24.
   Not Phase 22 requirements; 22-01's fixture used top-level types to keep the classifierRef gap latent.

## Verdict

**PASS.** All four ROADMAP success criteria are backed by substantive production code that is wired and
executed, and by real rung-3 tests (scalac `-Werror` + real JVM value assertions) re-verified live on the
3.3.8 leg with fresh XML. The four requirement ticks (EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05) are
earned. The production-code boundary was respected exactly: `kettle-model/src/main` byte-unchanged;
`kettle-mapper` / `kettle-tasty-emitter` `src/main` changed only by the pre-blessed 22-02
extension-operator-alias exception, traced file-by-file. The 22-02 fix genuinely does not mutate the
dependency jar's classes (SHA-256 identity proven). CPARITY-05's Mirror evidence is a genuinely
independent test class. Concerns listed above are documented scope bounds, not gaps.

---

_Verified: 2026-09-05T18:20:00Z_
_Verifier: Claude (gsd-verifier)_
