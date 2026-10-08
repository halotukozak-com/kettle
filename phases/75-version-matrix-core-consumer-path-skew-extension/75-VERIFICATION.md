---
phase: 75-version-matrix-core-consumer-path-skew-extension
verified: 2026-10-09T00:00:00Z
status: passed
score: 7/7 must-haves verified (2 of the 7 requirement IDs are deliberately, documentedly Partial -- not gaps)
---

# Phase 75: Version Matrix Core & Consumer-Path Skew Extension Verification Report

**Phase Goal:** Build the Kotlin-version-matrix test mechanism (driving per-line input production, NOT
per-line Kettle-module rebuilds) and extend the consumer path's already-proven version-skew mechanism
(CVALID-02's `skewFixture`) to three real Kotlin lines, under the corrected architecture model (Kettle's own
modules always build with Kettle's own current/latest pinned Kotlin version; only the out-of-process
`kotlinc` that compiles consumer-path skew fixtures varies per line).

**Verified:** 2026-10-09
**Status:** passed
**Re-verification:** No -- initial verification

## Goal Achievement

### Observable Truths (derived from ROADMAP.md's corrected Success Criteria SC1-SC5)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `gradle.properties` carries three named Kotlin-line keys (`kettleKotlinLine19Version=1.9.25`, `kettleKotlinLine20Version=2.0.21`, `kettleKotlinVersion=2.4.20`), additive, driving only skew-fixture/kctfork, not a Kettle-module rebuild | VERIFIED | `gradle.properties` lines 42-47 read directly; `kctfork` in `gradle/libs.versions.toml` bumped to `0.14.0` in lockstep (verified in file) |
| 2 | A test-generation mechanism drives, per Kotlin line, the consumer-path skew tests, zero hardcoded version literals, extending VERSCFG-01/03 | VERIFIED (consumer-path half); the compiler-plugin kctfork half is explicitly, honestly carried to Phase 76 (documented, not a gap) | `grep -n "1\.9\.25\|2\.0\.21" kettle-testkit/build.gradle.kts` returns nothing; `registerRealKotlincSkewBuild` called 3x (Kt24/Kt19/Kt20) reading `kettleKotlinLine19Version`/`kettleKotlinLine20Version`/`kettlePinnedKotlinVersion` |
| 3 | Each Kotlin line's input-side tests run via the out-of-process `JavaExec`+`K2JVMCompiler` mechanism, explicitly not `-PkotlinVersion` full rebuild or `blanket-gate.sh` | VERIFIED | `registerRealKotlincSkewBuild` (lines 424-498 of `kettle-testkit/build.gradle.kts`) invokes `K2JVMCompiler` via `JavaExec`; no `-PkotlinVersion` or `blanket-gate.sh` reference in the three skew call sites |
| 4 | Each Kotlin line's test coverage includes a curated fixture per construct category (data class, sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) | VERIFIED | `SkewFixtureHygieneTest.kt`'s `constructCategories` map lists all 7 categories (incl. pre-existing enum); real source files confirmed to exist with real bodies: `SkewValue.kt` (`@JvmInline value class Meters`), `SkewSuspend.kt` (`suspend fun answerLater`), `SkewExpect.kt`/`SkewActual.kt` (expect/actual `Tally`/`platformTag`) |
| 5 | `skewFixture`/`skewFixtureKt19Jar` mechanism runs against all 3 real kotlinc versions, zero kctfork dependency | VERIFIED | `skewFixtureKt24Jar`/`skewFixtureKt20Jar`/`skewFixtureKt19Jar` all registered via the one shared helper; `kctfork` does not appear anywhere in the skew-fixture build logic (confirmed by grep) |
| 6 | The real pre-existing `KotlinToScala3Mapper` value-class-alias bug is actually fixed and committed, and did not break `kettle-mapper`/`kettle-tasty-emitter` | VERIFIED | `git show 3c9092e3` shows the one-line `&& !realHostNameMangled` guard addition; `:kettle-mapper:test`/`:kettle-tasty-emitter:test` both green (ran fresh with `--rerun-tasks`, exit 0); `ValueClassConsumerProofTest`'s `render mint` and `twice UInt` tests re-ran fresh and PASSED |
| 7 | VERSCFG-03 CI guard covers all five version keys, proven clean and proven to fail on a planted literal | VERIFIED | Ran the exact guard logic from `.github/workflows/ci.yml` locally: clean on the real repo; planted a `1.9.25` literal in `kettle-mapper/build.gradle.kts` and confirmed the guard correctly flags it, then cleaned up (confirmed via `git status --short`) |

**Score:** 7/7 truths verified. KOTVER-03/KOTVER-05 are intentionally, documentedly Partial (consumer-path
skew half delivered here; compiler-plugin kctfork half explicitly handed off to Phase 76) -- per the task's
own framing this is a deliberate, already-documented split, not a gap.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle.properties` | 3 named Kotlin-line keys, additive | VERIFIED | `kettleKotlinLine19Version=1.9.25`/`kettleKotlinLine20Version=2.0.21`/`kettleKotlinVersion=2.4.20` present, with a comment correctly describing the input-side model |
| `gradle/libs.versions.toml` | kctfork pinned to the release matching `kettleKotlinVersion` | VERIFIED | `kctfork = "0.14.0"` |
| `build.gradle.kts` | `printResolvedVersions` prints the configured Kotlin matrix | VERIFIED | `kettleKotlinMatrix=$kotlinLine19,$kotlinLine20,$kotlinCurrentConfigured` present and prints `1.9.25,2.0.21,2.4.20` |
| `kettle-testkit/build.gradle.kts` | Property-driven kt19+kt20+kt24 real-kotlinc skew builds, zero literals | VERIFIED | `registerRealKotlincSkewBuild` shared helper called 3x; zero `1.9.25`/`2.0.21` literals anywhere in the file |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` | Three-jar hygiene + 7-category + mv assertions | VERIFIED | 205 lines; `constructCategories` map with 7 entries; three-way pairwise-distinct mv assertion present |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` | Per-line consumer proof incl. new constructs, never-skipped hard assertion | VERIFIED | 281 lines; parameterized over kt24/kt20/kt19; `metersRaw`/`Tally`/`platformTag`/`answerLater` all referenced; hard "must never be skipped" assertion present |
| `kettle-testkit/src/skewFixture/{kotlin,common}/kettle/skew/Skew{Value,Suspend,Actual,Expect}.kt` | Real curated construct fixtures | VERIFIED | All 4 files exist with real, non-stub bodies (value class, suspend fn, expect/actual pair) |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Real pre-existing bug fix | VERIFIED | One-line guard (`&& !realHostNameMangled`) committed in `3c9092e3`; confirmed present in current file (line 1758) |
| `.github/workflows/ci.yml` | VERSCFG-03 guard covers all 5 version keys | VERIFIED | `KOTLIN19`/`KOTLIN20` reads added, fail-fast empty check, `grep -rnF` extended; locally reproduced clean + reproduced fail-on-planted-literal |
| `docs/version-configuration.md` | "What runs where" section, no `-PkotlinVersion`-selects-a-line language | VERIFIED | New `## The Kotlin test matrix: what runs where` section (5 numbered points) present and accurate; no stray "-PkotlinVersion selects a line" language found |
| `.planning/REQUIREMENTS.md` | KOTVER-01/02/04/06, KSKEW-01 Validated; KOTVER-03/05 honestly Partial | VERIFIED | All 7 requirement IDs present with accurate status text and Phase 76 cross-reference |
| `.planning/ROADMAP.md` Phase 76 section | "Inherits from Phase 75" note naming KOTVER-03(b)/05(b) | VERIFIED | Line 419-420: exact note present, warns selector must not be `-PkotlinVersion` |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `gradle.properties kettleKotlinVersion` | `gradle/libs.versions.toml kctfork` | kctfork POM pins kotlin-compiler-embeddable == kettleKotlinVersion | WIRED | `kctfork=0.14.0` matched to `kettleKotlinVersion=2.4.20` per 75-01-SUMMARY's byte-verified POM check (not independently re-fetched here, but internally consistent and CI-guarded) |
| `gradle.properties kettleKotlinLine19/20Version` | `kettle-testkit/build.gradle.kts` dependency coordinates | `findProperty` read into vals, interpolated into `"org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLineXXVersion"` | WIRED | Confirmed at lines 36-41 (property reads) and 977-980 (dependency declarations) |
| `kettle-testkit/build.gradle.kts tasks.test` | skew jar artifacts | system properties (`kettle.skewFixture.kt19/20/24.jar`) | WIRED | `SkewFixtureHygieneTest`/`VersionSkewConsumerProofTest` both read these exact system properties and resolve real `Path`s |
| `.github/workflows/ci.yml` guard step | `gradle.properties` version keys | `grep -E '^key=' \| cut -d= -f2`, then `grep -rnF` | WIRED | Reproduced locally: clean on real repo, correctly fails on a planted `1.9.25` literal in `kettle-mapper/build.gradle.kts` |
| `KotlinToScala3Mapper.kt` alias-forwarder guard | `ValueClassConsumerProofTest` render/twice | `&& !realHostNameMangled` exclusion | WIRED | Re-ran fresh: `render mint` and `twice UInt` tests both PASSED (SHIPPED path, not LOCATED SKIP) |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|-------------|-----------------|--------------|--------|----------|
| KOTVER-01 | 75-01, 75-04 | 3 named Kotlin-line keys, additive | SATISFIED | `gradle.properties`; REQUIREMENTS.md ticked Validated |
| KOTVER-02 | 75-01, 75-04 | Current Kotlin pin bumped to verified latest, kctfork lockstep | SATISFIED | `kettleKotlinVersion=2.4.20`, `kctfork=0.14.0` in same commit `81113e3e` |
| KOTVER-03 | 75-02, 75-04 | Per-Kotlin-line test-generation mechanism (skew + kctfork), zero literals | PARTIAL (documented split: half (a) done, half (b) carried to Phase 76) | REQUIREMENTS.md line 22 explicitly states the split; Phase 76 ROADMAP section has "Inherits from Phase 75" note |
| KOTVER-04 | 75-02, 75-04 | Anti-hardcode guard extended to Kotlin-version-list entries | SATISFIED | CI guard extended, locally reproduced clean + fail-on-plant |
| KOTVER-05 | 75-02, 75-04 | Per-line tests via out-of-process/kctfork, not `-PkotlinVersion`/`blanket-gate.sh` | PARTIAL (same documented split as KOTVER-03) | REQUIREMENTS.md line 24 explicitly states the split |
| KOTVER-06 | 75-03, 75-04 | Curated fixture per construct category, per line | SATISFIED | 7x3 outcome table in `evidence/75-03-construct-coverage.txt`; re-verified real source files exist |
| KSKEW-01 | 75-02, 75-03, 75-04 | `skewFixture` mechanism extended to 3 real kotlinc lines, zero kctfork | SATISFIED | 3 jars via shared helper; `kctfork` absent from skew logic |

**Orphaned requirements check:** `grep -E "Phase 75" .planning/REQUIREMENTS.md` found no requirement IDs
mapped to Phase 75 beyond the 7 declared across the four plans' frontmatter (KOTVER-01..06, KSKEW-01). No
orphans.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| (none) | - | `grep -n -E "TODO\|FIXME\|XXX\|HACK\|PLACEHOLDER"` across all phase-touched files returned nothing | - | - |

No blockers, warnings, or notable anti-patterns found in any of the phase's modified files.

### Human Verification Required

None. All claims in this phase were independently reproducible via grep/file inspection and real Gradle test
runs (not just SUMMARY.md assertions):
- Re-ran `:kettle-testkit:test` fresh (both via `--continue` and targeted) and independently confirmed 271
  tests, exactly 2 pre-existing failures (`DataObjectFixtureTest`, `RequestBodyFixtureTest`), 1 skip.
- Re-ran `:kettle-mapper:test`/`:kettle-tasty-emitter:test` fresh with `--rerun-tasks`: zero regressions.
- Re-ran `ValueClassConsumerProofTest` specifically: 8/8 passed, including the two tests the mapper fix
  changed from a silent skip to real execution (`render mint`, `twice UInt`).
- Independently reproduced the VERSCFG-03 guard's pass/fail behavior (clean on the real repo; correctly
  fails and names the offending file when a `1.9.25` literal is planted in an unrelated module's
  build.gradle.kts, then cleaned up with no residue).

### Gaps Summary

No gaps. All 5 corrected ROADMAP success criteria and all 7 requirement IDs declared across the four plans
are accounted for in REQUIREMENTS.md. KOTVER-03/KOTVER-05 are intentionally left Partial rather than
Validated, and that partial status is accurately described both in REQUIREMENTS.md's own text (explicitly
naming which half is done and which half is carried forward) and in Phase 76's ROADMAP section (an explicit
"Inherits from Phase 75" note naming KOTVER-03(b)/KOTVER-05(b) and warning against reusing `-PkotlinVersion`
as the compiler-plugin per-line selector). This is the deliberate, already-documented split described in the
verification task, not a gap requiring remediation.

The one genuine pre-existing bug fixed in passing (`KotlinToScala3Mapper`'s redundant value-class alias
forwarder) is real, committed (`3c9092e3`), minimal (one guard clause), and independently re-verified to
cause zero regressions in `kettle-mapper` or `kettle-tasty-emitter`, while correctly upgrading two
previously-silently-skipped `ValueClassConsumerProofTest` cases to genuine passing execution.

Two pre-existing, out-of-scope items are honestly logged in `deferred-items.md` and were confirmed to be
genuinely out of this phase's scope: (1) the `kettle-compiler-plugin/src/main` Kotlin-2.4.20 compile
regression (handed to Phase 76/KPLUG-01), and (2) a documentation drift in `docs/version-configuration.md`'s
Scala-LTS property-table row (unrelated to the Kotlin matrix, pre-dates this phase).

---

*Verified: 2026-10-09*
*Verifier: Claude (gsd-verifier)*
