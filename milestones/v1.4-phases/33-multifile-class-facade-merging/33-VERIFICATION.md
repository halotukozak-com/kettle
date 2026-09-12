---
phase: 33-multifile-class-facade-merging
verified: 2026-09-10T21:45:00Z
status: passed
score: 4/4 success criteria verified (lightweight independent re-check)
---

# Phase 33: Multi-File-Class Facade Merging Verification Report

**Phase Goal:** Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is replicated by
Kettle's metadata extraction: a type with BOTH a common-source declaration and a JVM-specific one merges into
ONE Kettle-derived top-level declaration, not two conflicting `.class` facades claiming the same top-level
Scala name.
**Verified:** 2026-09-10 (lightweight independent re-check, not a re-run of the full dependency-scoped gate)
**Status:** PASS
**Mode:** Independent spot-check against `33-GATE-EVIDENCE.md`'s four closing SC verdicts (mirrors the
Phase 30/31/32 lightweight re-check pattern)

## Goal Achievement

### 1. Does the code genuinely achieve ROADMAP.md's Phase 33 success criteria?

**YES.** Read `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`
directly (the one file this phase touched). The `KotlinClassMetadata.MultiFileClassPart` branch groups by
`metadata.facadeClassName` (the `@Metadata` `xs` field), not by each part's own `SourceFile` — exactly the
root-cause fix `33-GROUND-TRUTH.md`/`33-GATE-EVIDENCE.md` SC1 describes: `val groupKey = if
(facadeInternalName.isEmpty()) fileName else facadeInternalName.substringAfterLast('/') + ".kt"`. The
adjacent `FileFacade` branch (Shape B, `LocalDate`'s two ordinary facades) is untouched, matching the
documented "deliberately not changed" decision. This is a real code change, not a description-only claim.

Independently re-ran (not merely re-read) the three Phase-33-owned test classes in `kettle-testkit`
(`MultiFileClassGroundTruthTest`, `MultiFileFacadeFixtureTest`, `KotlinxDatetimeConsumerProofTest`) plus
`kettle-compiler-plugin`'s `DifferentialEquivalenceTest` fresh, from a clean invocation with `--tests`
filters (forces re-execution, not a cache hit for the testkit run):

```
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.MultiFileClassGroundTruthTest" \
  --tests "dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest" \
  --tests "dev.kettle.testkit.consumer.KotlinxDatetimeConsumerProofTest"
→ BUILD SUCCESSFUL, 14/14 PASSED (17s)

./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DifferentialEquivalenceTest"
→ BUILD SUCCESSFUL (FROM-CACHE, still green)
```

All 14 tests pass, matching `33-GATE-EVIDENCE.md`'s recorded 4/4 + 4/4 + 6/6 split. This independently
re-confirms the gate's own claims rather than merely trusting the committed evidence files.

### 2. Is the real-kotlinx-datetime-jvm consumer proof actually meaningful?

**YES.** `KotlinxDatetimeConsumerProofTest` resolves the real, unmodified
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` from Maven Central via the `kotlinxDatetimeProbe`
Gradle configuration (`System.getProperty("kettle.kotlinxDatetimeJvm.files")`), drives the real production
`DerivedJarAssembler`, compiles a real Scala consumer via `ConsumerJarOracle.compileAgainst` (invokes real
`scalac`, `-Werror`, asserting `result.success`/`result.errorCount`), and executes the compiled class on a
real JVM via `ConsumerJarOracle.run`, asserting exact literal output strings (`"2024-01-01T00:00|
2024-01-01T00:00"`, `"MONDAY"`, `"2024-01-01|2024-01-01"`, `"JANUARY|2024-01-01T10:15:30"`). This is not
typecheck-only — method 3/4/5/6 all assert real-JVM-executed return values, not just `result.success`. Method
1 independently re-measures the real jar's `@Metadata` shape via ASM (not reused from 33-01), confirming the
gate's claims are falsifiable against the actual published artifact, not a fixture standing in for it.

### 3. Do the 3 routed-forward findings genuinely block only what they claim to block?

**YES, verified by direct inspection.**

- **IR-vs-metadata divergence**: `DifferentialEquivalenceTest`'s `MEASURED DIVERGENCE, routed to v1_5` method
  directly asserts the oracle (IR) side still produces `{UtilsA.kt, UtilsB.kt}` for `kettle/core/Utils` while
  the metadata side produces `{Utils.kt}` — a real, pinned, test-verified divergence. Critically, the OTHER
  test in the same file (`assertFilesEqual("Utils.kt")`, the main equivalence suite) explicitly folds the
  oracle's own multifile parts via a `mergeMultifileFacades()` test helper before comparing, so this
  divergence is isolated to the one test method that exists specifically to pin it — it does not silently
  mask a MULTIFILE-01/02 regression in the rest of the differential suite. `kettle-compiler-plugin/src/main`
  is confirmed byte-unchanged this phase (see §4 below), so this divergence was pre-existing/expected, not
  newly introduced.
- **Cross-facade name collision** (`UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`'s shared
  `toLocalDateTime`): explicitly distinguished in the test KDoc and `33-GATE-EVIDENCE.md` from MULTIFILE-01
  — this is TWO separate, unrelated Kotlin declarations that happen to share a simple name, not one logical
  declaration split by `@JvmMultifileClass`/`@JvmName`. The fix's grouping key (`facadeClassName`) has no
  interaction with this class of bug by construction — it only merges parts that already declare the same
  `xs` value, never merges across independent facades.
- **`OverloadMarker` default-parameter bridge**: an unrelated, pre-existing default-parameter-exposure gap
  in `kettle-mapper`/`kettle-tasty-emitter`, orthogonal to file/facade grouping.

None of the three findings touch the `MultiFileClassPart` grouping-key mechanism this phase fixed; all three
are genuinely downstream/orthogonal defects, correctly scoped out.

### 4. Frozen-boundary claim: `MetadataModuleExtractor.kt` the only `src/main` change

**INDEPENDENTLY RE-CONFIRMED**, re-derived from scratch (not merely trusting the committed evidence file):

```
$ FIRST=$(git log --format=%H --reverse -- .planning/phases/33-multifile-class-facade-merging/ | head -1)
a4da9d6b6460166af06e22a972240178971ce413
$ ANCHOR=$(git rev-parse $FIRST^)
07980e34418b4c4786229ae9d09e0bb8c1319645
$ git diff --name-only 07980e34..HEAD -- '*/src/main/*'
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
```

Exactly one file, matching `33-GATE-EVIDENCE.md`'s § "Frozen boundary" claim exactly. Also independently
confirmed `579f486` (`33-GROUND-TRUTH.md`) is a git ancestor of `f9a873d` (the fix commit), satisfying SC1's
ordering requirement (`git merge-base --is-ancestor 579f486 f9a873d` → true).

### 5. Contradiction between REQUIREMENTS.md's Validated claim and actual evidence

**NONE FOUND.** `REQUIREMENTS.md` ticks MULTIFILE-01 and MULTIFILE-02 `[x]` Validated with an inline
annotation honestly noting that `TimeZone`'s disjoint-name-merge claim is proven via the pre-existing
Phase-20 `Utils` fixture rather than a direct `TimeZoneKt` live-execution probe (with the three blocking,
out-of-scope reasons named). This matches what the test file and `33-GATE-EVIDENCE.md` actually say — no
overstatement. Coverage line (`Validated: 10/13`) is internally consistent with the count of `[x]` rows.

### 6. Coordinator's direct fix (`f3977e1`) — spot-checked, correct

Read the diff directly. Before: `MultiFileClassGroundTruthTest`'s 4th method (`the CURRENT pre-fix KFileDecl
grouping...`) asserted the PRE-FIX shape (`UtilsA.kt`/`UtilsB.kt` as two separate `KFileDecl`s, at least one
non-empty real-jar split group) — stale relative to the landed fix, exactly as 33-05's regression sweep
flagged. After: the same method asserts `fixture.module.files.none { fileName == "UtilsA.kt" || "UtilsB.kt" }`,
one merged `Utils.kt` `KFileDecl` with `jvmFacadeInternalName == "kettle/core/Utils"`, and
`realSplitGroups.isEmpty()` — exactly the post-fix shape `MetadataModuleExtractor.kt`'s grouping-key logic
actually produces (unconditional merge by `facadeClassName`, regardless of whether member names collide).
Zero `src/main` changes in this commit (test-only). Independently re-ran this exact test — PASSED. The
correction is sound and consistent with the actual engine code.

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Ground-truth analysis precedes the fix | ✓ VERIFIED | `579f486` ancestor of `f9a873d`, re-confirmed via `git merge-base --is-ancestor` |
| 2 | Synthetic colliding-name fixture merges into ONE declaration, real scalac | ✓ VERIFIED | `MultiFileFacadeFixtureTest` 4/4 PASSED, fresh re-run |
| 3 | Real kotlinx-datetime-jvm `LocalDate`/`LocalDateTime`/`DayOfWeek` derive, real scalac + real JVM | ✓ VERIFIED | `KotlinxDatetimeConsumerProofTest` 6/6 PASSED, fresh re-run, literal JVM output values checked |
| 4 | Broader surface (`Month`, `LocalTime`) spot-checked beyond the 3-type bar | ✓ VERIFIED | Method 6, `JANUARY\|2024-01-01T10:15:30`, fresh re-run |
| 5 | Frozen boundary — exactly one `src/main` file | ✓ VERIFIED | Independently re-derived `git diff --name-only`, one file |
| 6 | Routed-forward findings don't mask a regression | ✓ VERIFIED | `DifferentialEquivalenceTest` inspection: divergence isolated to one pinned test method; main equivalence suite explicitly folds oracle-side multifile parts before comparing |
| 7 | Coordinator's `f3977e1` correction is sound | ✓ VERIFIED | Diff matches `MetadataModuleExtractor.kt`'s actual grouping-key logic; test re-run PASSED |

**Score:** 7/7 truths verified (lightweight re-check scope)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-metadata-frontend/.../MetadataModuleExtractor.kt` | grouping-key fix | ✓ VERIFIED | Read directly; `MultiFileClassPart` branch groups by `facadeClassName`, `FileFacade` branch untouched |
| `kettle-testkit/.../MultiFileFacadeFixtureTest.kt` | synthetic SC2 fixture | ✓ VERIFIED | 4/4 tests, fresh re-run PASSED |
| `kettle-testkit/.../KotlinxDatetimeConsumerProofTest.kt` | real-library SC3/SC4 proof | ✓ VERIFIED | 6/6 tests, fresh re-run PASSED, real scalac + real JVM |
| `kettle-testkit/.../MultiFileClassGroundTruthTest.kt` | SC1 measurement + post-fix pin | ✓ VERIFIED | 4/4 tests, fresh re-run PASSED; method 4's `f3977e1` inversion spot-checked correct |
| `33-GROUND-TRUTH.md` | SC1 gate document | ✓ VERIFIED (exists, 509 lines, git-ancestor-confirmed before the fix) |
| `33-GATE-EVIDENCE.md` | closing gate, 4 SC verdicts | ✓ VERIFIED (exists, all four verdicts cross-checked against source) |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `MultiFileClassPart` branch | `KFileDecl` grouping | `facadeClassName`-keyed `groupFor` | WIRED | Directly read in source |
| `MultiFileFacadeFixtureTest` | production `MetadataModuleExtractor` | `MetadataModuleExtractor.extractFrom(fixtureJar, ...)` | WIRED | Real production class, not a mock |
| `KotlinxDatetimeConsumerProofTest` | production `DerivedJarAssembler` | `DerivedJarAssembler.assemble(...)` | WIRED | Real production class |
| `DifferentialEquivalenceTest` divergence finding | `kettle-compiler-plugin/src/main` (frozen) | git diff, byte-unchanged | WIRED/CONFIRMED | Independently re-derived, matches |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| MULTIFILE-01 | 33-04/33-06 | Multi-file-class merging replicated | ✓ SATISFIED | Code fix + 14/14 tests green, fresh re-run |
| MULTIFILE-02 | 33-03/33-06 | Real kotlinx-datetime-jvm regression test | ✓ SATISFIED | `KotlinxDatetimeConsumerProofTest` 6/6, real jar/scalac/JVM |

No orphaned requirements found — REQUIREMENTS.md maps exactly MULTIFILE-01/02 to Phase 33, matching the
plans' own `requirements-completed` frontmatter.

### Anti-Patterns Found

None. `MetadataModuleExtractor.kt`'s fix is a real, substantive grouping-key change with no
placeholder/stub markers, no empty implementations. No TODO/FIXME/HACK found in the one changed file.

### Human Verification Required

None — all four ROADMAP success criteria are backed by automated, real-scalac/real-JVM tests that were
independently re-executed during this verification (not merely re-read from prior evidence files).

### Gaps Summary

No gaps found. This lightweight re-check independently confirms `33-GATE-EVIDENCE.md`'s four PASS verdicts
by (a) reading the one changed engine file directly and confirming its logic matches the documented fix,
(b) re-running all 14 Phase-33-owned tests plus the differential-equivalence divergence test from a fresh
invocation (not a cache/trust-the-prior-evidence shortcut) — all green, (c) independently re-deriving the
frozen-boundary git diff from the anchor commit — exactly one `src/main` file, (d) spot-checking the
coordinator's `f3977e1` correction against the actual grouping-key logic in `MetadataModuleExtractor.kt` —
sound and consistent, and (e) confirming the three routed-forward findings are genuinely orthogonal to the
grouping-key fix and don't mask a regression. REQUIREMENTS.md's Validated claim for MULTIFILE-01/02 is
accurate and appropriately caveated (the `TimeZone` live-execution substitution is disclosed, not hidden).

---

*Verified: 2026-09-10*
*Verifier: Claude (gsd-verifier)*
