---
phase: 72-regression-fixtures-real-library-sweep
verified: 2026-10-08T00:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 72: Regression Fixtures & Real-Library Validation Sweep Verification Report

**Phase Goal:** Convert "should already work" (per Phases 70-71's confirmation) into "measured to work" for
every `actual` declaration kind, and prove the mechanism generalizes across real, unmodified, already-published
Kotlin Multiplatform libraries — closing the "proven once" → "proven general" gap for MULTIFILE-01/02.
**Verified:** 2026-10-08
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | One real regression fixture per `actual` declaration kind (class/fun/val/object/interface/annotation class), proven via real scalac + real JVM | ✓ VERIFIED | `ActualDeclarationKindAcceptanceTest.kt` (7 tests) read directly: real `-Xmulti-platform` kotlinc compile, real `ScalaOracle.compile(...-Werror)`, real `ScalaOracle.invokeObjectMethod` JVM execution per kind; annotation-class kind proven by exact tasty-absence parity + real reflective JVM read, not a stub |
| 2 | `actual typealias` derives correctly through BOTH `kettle-metadata-frontend` (consumer) and `kettle-compiler-plugin` paths, reusing TYPEALIAS-01/02 | ✓ VERIFIED | `ActualTypeAliasAcceptanceTest.kt` (compiler-plugin, `KMP-03-PLUGIN-PARITY` tasty-equality check) + `MonomorphicActualTypeAliasConsumerProofTest.kt` (consumer path via real `DerivedJarAssembler`) both read; dedicated fixture at `kettle-testkit/src/actualMonoAliasFixture/{common,jvm}` confirmed on disk with `Lock=ReentrantLock`/`Clock=FixedClock` shapes, distinct from Phase 71's generic `AtomicRef<T>` fixture |
| 3 | Real published `atomicfu-jvm:0.33.0`/`kotlinx-serialization-core-jvm:1.11.0`/`ktor-client-core-jvm:3.6.0` consumed end-to-end with zero expect/actual-specific defect | ✓ VERIFIED | `AtomicfuRealLibraryConsumerProofTest.kt`, `SerializationCoreRealLibraryConsumerProofTest.kt`, `KtorClientCoreRealLibraryConsumerProofTest.kt` all read: real jars resolved via Gradle properties, real `DerivedJarAssembler`, real `-Werror` scalac, real JVM execution with asserted output values; the one genuine gap found (`ProxyConfig.type` extension-property-with-receiver refusal) is positively asserted (not just printed) and documented as general/pre-existing via ~15 unrelated non-actual occurrences in the same run |
| 4 | `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` re-checked specifically for expect/actual shapes, no latent gap masked | ✓ VERIFIED | `KotlinxDatetimeExpectActualShapesTest.kt`/`ExpectActualShapesTest.scala` read directly; one real masked gap found and closed (dotted `common$package` facade skip) with credible before/after measurement (see below); the plan's own deviation (dropping the `FixedOffsetTimeZone` secondary-constructor probe for a `totalSeconds`+`equals` substitute) is real, documented honestly, and still exercises actual class/companion/val/fun/equals |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-compiler-plugin/.../ActualDeclarationKindAcceptanceTest.kt` | 6-kind real regression suite | ✓ VERIFIED | 7 real tests (6 kinds + tasty-parity falsifiability check); confirmed by direct read |
| `kettle-model/.../KotlinDecls.kt` (`KFileDecl.facadeBaseName`) | dot→underscore fix | ✓ VERIFIED | Line 533 `.replace('.', '_')` present; git log shows commit `8a24b43f fix(72-02): derive a legal facade module for dotted source-file names` as the sole `/src/main/` change this phase |
| `kettle-coroutines-runtime/build/kettle-derived/derivation-report.txt` | before/after measurement credibility | ✓ VERIFIED | Live on-disk report reads `backed=102 skipped=46`, `common$package` skip count 0 — matches the claimed "after" state (`72-02-SUMMARY.md`, evidence file) exactly; "before" state (4 skips, `backed=100 skipped=50`) is quoted verbatim in `evidence/72-02-dotted-source-file-facade.txt` |
| `kettle-testkit/src/actualMonoAliasFixture/{common,jvm}` | monomorphic alias fixture distinct from Phase 71 | ✓ VERIFIED | Files read directly: `Lock = ReentrantLock` (JDK expansion), `Clock = FixedClock` (Kotlin-class expansion) |
| `kettle-testkit/.../AtomicfuRealLibraryConsumerProofTest.kt`, `SerializationCoreRealLibraryConsumerProofTest.kt`, `KtorClientCoreRealLibraryConsumerProofTest.kt` | real-jar E2E consumer proofs | ✓ VERIFIED | All three read directly: resolve real published jars via Gradle system properties, drive `DerivedJarAssembler`, compile/execute real Scala/JVM probes with hard `assertEquals` on computed values |
| `72-GATE-EVIDENCE.md` | closing gate + bookkeeping | ✓ VERIFIED | Present, all 4 SC verdicts PASS, bookkeeping calls for KMP-02/03/06 all "tick" |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `ActualDeclarationKindAcceptanceTest` | real kotlinc/scalac/JVM | `KettleEmittedClasspath.fromFiles` + `ScalaOracle.compile`/`invokeObjectMethod` | WIRED | Confirmed real compile+execute, not mocked |
| `MonomorphicActualTypeAliasConsumerProofTest` | `DerivedJarAssembler` (production) | `DerivedJarAssembler.assemble(...)` | WIRED | Direct call to production consumer-path assembler, not a stub |
| Real-library consumer tests | real published jars | `System.getProperty("kettle.*.files")` resolved via Gradle | WIRED | Confirmed jar resolution + `ConsumerJarOracle.compileAgainst`/`.run` real execution |
| Gate failure (`:kettle-runtime:compileTestScala`) | `deferred-items.md` item 1 (Phase 70 origin) | byte-identical error text/line numbers on both legs | WIRED/CONFIRMED | `evidence/72-06-gate-and-scope.txt` quotes identical `RuntimeTestSupport.scala:11:16` error on both `latest.log` and `lts.log`; `kettle-runtime` confirmed absent from this phase's 21-commit file list |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| KMP-02 | 72-01/72-06 | actual class/fun/val/object/interface/annotation class derive via compiler-plugin | ✓ SATISFIED | 7/7 tests green, all 6 kinds independently confirmed via direct file read |
| KMP-03 | 72-03/72-06 | actual typealias derives via both front-ends | ✓ SATISFIED | Both compiler-plugin and consumer-path tests read directly, tasty-parity proven |
| KMP-06 | 72-04/72-05/72-06 | 3 new real libraries + 2 re-checked, zero expect/actual-specific defects | ✓ SATISFIED | All 5 libraries' consumer tests read directly; one honest general (non-actual) gap documented, one masked gap found-and-closed |

No orphaned requirements found — REQUIREMENTS.md maps exactly KMP-02/KMP-03/KMP-06 to Phase 72, all three appear in plan frontmatter and are addressed.

### Anti-Patterns Found

None found in the files inspected. No TODO/FIXME/placeholder markers, no empty handlers, no vacuous "returns static value" patterns in any of the production or test code read. The ktor consumer test includes an explicit anti-vacuity assertion (never calls zero-arg `HttpClient {}`), and the ktor "gap" is a hard, positive assertion rather than a silently-dropped check.

### Human Verification Required

None. All claims in this phase are either directly re-derivable from files on disk (facadeBaseName diff, live derivation-report.txt, fixture source files) or are machine-recorded test/gate output already cross-checked against the evidence files. No visual, UX, or non-reproducible-environment claims in this phase's scope.

### Gaps Summary

None. All four ROADMAP success criteria are independently confirmed by direct inspection of the named test files and production diff, not merely by trusting SUMMARY prose. The both-legs gate's `GATE-OVERALL: FAIL` is a credible, correctly-triaged pre-existing defect (`kettle-runtime`, untouched by this phase, byte-identical to Phase 70/71's already-logged `deferred-items.md` item), and this phase's own 10 test classes were independently confirmed green via a combination of gate JUnit XML and direct supplemental `./gradlew` runs — verified by reading the gate evidence file directly rather than trusting the summary table alone.

---

*Verified: 2026-10-08*
*Verifier: Claude (gsd-verifier)*
