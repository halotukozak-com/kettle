---
phase: 30-corrupted-classfile-root-cause-fix
plan: 02
subsystem: testing
tags: [tasty, tasty-core, okhttp, derived-jar, regression-fixture, kettle-testkit, TreeUnpickler, AIOOBE, SC4]

# Dependency graph
requires:
  - phase: 30 (research)
    provides: root-caused ABSTRACT-tag-on-physical-EOF diagnosis + measured SC4 answer (3 of 144 derived .tasty)
  - phase: 30 (plan 01)
    provides: okhttpProbe / kettle.okhttpJvm.files, DerivedTastyInspector, CorruptEvidence, evidence dir
provides:
  - OkHttpConsumerProofTest -- the REAL-LIBRARY half of CORRUPT-01/02's regression bar (4 @Test methods)
  - a committed, re-runnable SC4 whole-jar sweep (every derived .tasty must carry a trailing zero-length
    KettlePadding section; the ABSTRACT-terminated set is named against a recorded denominator of 144)
  - independent real-scalac confirmation that ALL THREE ABSTRACT-terminated okhttp classes crash
    (WebSocketListener 499/499, Task 313/313, MemoryCache 559/559) -- research had only re-verified 2 of 3
  - the original OkHttpClient.Builder symptom pinned by three unconditional assertFalse markers, with the
    separate pre-existing scala.MatchError: 162 (APPLIEDtpt) on Handshake.tasty recorded and flagged
    out-of-scope (Phase 34 / v1.5)
  - 4 committed evidence files (derivation report, abstract-terminated sweep, three-class probe, builder probe)
affects: [30-03 (TastyFileWriter/NameTableWriter fix), 30-04 (closing plan -- ticks CORRUPT-01/02), 34 (real-OkHttp acceptance -- MatchError/162)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "real published jar derived through the real production DerivedJarAssembler from kettle-testkit's own suite (mirrors ArrowConsumerProofTest)"
    - "SC4 as a committed whole-jar-sweep assertion with a recorded denominator, not a research-time measurement"
    - "AIOOBE signature normalisation: regex-extract dotc's two-line render back to the single-line canonical form for the failure message"
    - "evidence recorded via runCatching/before-assertion so a failing assertion never destroys the evidence"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt
    - .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-02-okhttp-derivation-scala-3.8.4.txt
    - .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-02-okhttp-abstract-terminated-scala-3.8.4.txt
    - .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-02-okhttp-three-class-probe-scala-3.8.4.txt
    - .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt
  modified: []

key-decisions:
  - "hasMatchError162 marker matches `scala.MatchError: 162` OR `MatchError` OR `Handshake` (not a bare `162`) -- precise enough to label the pre-existing APPLIEDtpt defect without false positives on line numbers"
  - "three-class probe uses classOf[...] position (not just a type annotation) to force scalac to genuinely LOAD each symbol -- the operation that crashes -- and getName for a real executable JVM round trip"
  - "explicit STOP branch: if the three-class probe fails with NO AIOOBE signature, throw a distinct AssertionError rather than the generic assertTrue, so a non-owned reproduction is caught"

patterns-established:
  - "Pattern: OkHttpConsumerProofTest.derive() deliberately does NOT assert diagnostics/skips empty (okhttp skipped=261 by design) -- honest framing in the helper KDoc, same as ArrowConsumerProofTest"
  - "Pattern: SC4 sweep collects ALL section-shape violations and asserts once with the full list (a partial fix shows as a partial list, never one arbitrary name)"

requirements-completed: []

# Metrics
duration: ~25min
completed: 2026-09-09
---

# Phase 30 Plan 02: OkHttpConsumerProofTest -- Real okhttp-jvm Regression Bar Summary

**`OkHttpConsumerProofTest` (4 @Test methods) drives the REAL production `DerivedJarAssembler` over the
REAL, unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0`: the jar derives cleanly (144 derived `.tasty`,
`patched=130 backed=186 skipped=261`), and real scalac 3.8.4 independently crashes on ALL THREE
ABSTRACT-terminated classes -- `WebSocketListener` (Index 499/499), `internal.concurrent.Task` (313/313),
`internal.dns.MemoryCache` (559/559) -- plus the original `OkHttpClient.Builder` trigger. The
derivation-health test is GREEN; the SC4 whole-jar sweep and both crash probes are the documented Wave-0
RED, awaiting 30-03's `TastyFileWriter`/`NameTableWriter` fix.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-09-09T20:55Z (approx)
- **Completed:** 2026-09-09T21:05Z
- **Tasks:** 2 (both TDD test-authoring; no separate implementation -- fix is 30-03)
- **Files modified:** 1 test file created + 4 evidence files

## Accomplishments

- **Real okhttp-jvm derivation from this repo's own test suite.** `derive()` calls the real production
  `DerivedJarAssembler.assemble(plainJar = okhttp-jvm-5.5.0.jar, classpath = [okio-jvm-3.18.1,
  kotlin-stdlib-2.4.0, annotations-13.0])`. Recorded verbatim (`30-02-okhttp-derivation-scala-3.8.4.txt`):
  `frontEndDiagnostics.size` and `skipped.size` as measured, `report.patched.size` / `report.created.size`
  / `report.alreadyAttributed.size` / `report.runtimeBacking.backed.size` /
  `report.runtimeBacking.skipped.size`, `mapperUnsupported`, and total `.tasty` entry count = **144**.
- **SC4 is now a committed assertion, not a measurement.** The whole-jar sweep names every derived `.tasty`
  whose ASTs section ends on `0x09` (`TastyFormat.ABSTRACT`) against the recorded denominator of 144, and
  asserts every entry carries `[ASTs, KettlePadding]` with a zero-length trailing section. Measured answer
  (`30-02-okhttp-abstract-terminated-scala-3.8.4.txt`): **3 of 144** --
  `okhttp3/WebSocketListener.tasty` (499 bytes), `okhttp3/internal/concurrent/Task.tasty` (313 bytes),
  `okhttp3/internal/dns/MemoryCache.tasty` (559 bytes). Exactly matches 30-RESEARCH.md step 9.
- **All three ABSTRACT-terminated classes independently reproduced.** The three-class `classOf[...]` probe
  (`30-02-okhttp-three-class-probe-scala-3.8.4.txt`) crashes real scalac 3.8.4 on each:
  `Index 499 out of bounds for length 499`, `Index 313 out of bounds for length 313`,
  `Index 559 out of bounds for length 559` -- each `N` == the crashing `.tasty`'s own byte length.
  30-RESEARCH.md had only independently re-verified 2 of 3 (`MemoryCache` was inferred); this closes that.
- **Original symptom pinned.** The `OkHttpClient.Builder` probe asserts three unconditional markers absent
  (`ArrayIndexOutOfBoundsException`, `WebSocketListener`, `is broken`) and records -- without asserting --
  `result.success`/`errorCount` and the presence of the separate pre-existing
  `scala.MatchError: 162 (of class java.lang.Integer)` on `okhttp3/Handshake.tasty`, labelled
  `PRE-EXISTING, OUT OF PHASE-30 SCOPE`.

## Task Commits

1. **Task 1: OkHttpConsumerProofTest -- real derivation, whole-jar SC4 sweep, three-class load/execute probe**
   -- `e0d4d51` (test)
2. **Task 2: OkHttpClient.Builder probe -- pins the crash class, records APPLIEDtpt/162 as out-of-scope**
   -- `fd011a5` (test)

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` -- 4 `@Test`
  methods, each `@Timeout(20, MINUTES)` + `@TempDir`. `derive()` helper over the real production
  `DerivedJarAssembler`; `rootCausedSignature()` normalises dotc's two-line AIOOBE render. No
  `assertRoundTrips`/`assertRoundTripsAgainst` (okhttp's `skipped=261` makes them unusable).
- `.planning/.../evidence/30-02-okhttp-derivation-scala-3.8.4.txt` -- verbatim derivation report
  (pre-fix baseline).
- `.planning/.../evidence/30-02-okhttp-abstract-terminated-scala-3.8.4.txt` -- SC4's measured answer:
  `count = 3` of `total derived .tasty entries (SC4 denominator) = 144`, each named with byte length.
- `.planning/.../evidence/30-02-okhttp-three-class-probe-scala-3.8.4.txt` -- full compiler output; all
  three classes crash with `Index N out of bounds for length N` (N = 499 / 313 / 559).
- `.planning/.../evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt` -- compiled source, `success=false`
  `errorCount=2`, full output, present/absent per marker, and the labelled MatchError/162 line.

## Decisions Made

- **The SC4 sweep fails on the section-shape assertion, not on an AIOOBE.** It is a pure byte-inspection
  test (no scalac). Pre-fix every derived `.tasty` is `[ASTs]` only, so all 144 entries are collected as
  violations and the single aggregated assertion fails. The overall gradle run still surfaces the
  root-caused `ArrayIndexOutOfBoundsException: Index N out of bounds for length N` signature via the
  three-class probe's normalised failure message, satisfying the plan's `<automated>` grep.
- **`result.success` is deliberately not asserted in the Builder probe.** `OkHttpClient.Builder().build()`'s
  reachable closure hits both CORRUPT-01/02's AIOOBE (asserted) and the pre-existing `APPLIEDtpt`/162
  `MatchError` on `Handshake.tasty` (recorded, flagged, routed to Phase 34 / v1.5 -- fixing it here would
  violate v1.4's "no speculative gap-hunting" rule). A conditional execution assertion is present as a
  strict superset, guarded with a comment so it is not read as a weakened bar.

## Deviations from Plan

None - plan executed exactly as written. Both tasks are test-authoring only; no `src/main` in any module
was touched, no `kettle-testkit/build.gradle.kts` edit was needed (30-01's `okhttpProbe` /
`kettle.okhttpJvm.files` wiring was sufficient), and no requirement was ticked.

## Issues Encountered

- **`grep -c '@Test'` after Task 1 needed to be exactly 3, then exactly 4 after Task 2.** Handled by
  writing Task 1's three methods first, committing, then appending the fourth -- verified `grep -c` at each
  step (3, then 4).
- **dotc renders the AIOOBE across two lines** (`...ArrayIndexOutOfBoundsException\n  Index N out of bounds
  for length N`), so the plan's single-line `grep -qE "...: Index N ..."` would not match dotc's raw
  output. Same resolution as 30-01: the three-class probe's `assertTrue` failure message carries the
  regex-normalised single-line canonical form, so the plan's verify command matches.

## Verification Results (this plan's own `<verification>` block)

1. `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` -- exit
   **non-zero**, `4 tests completed, 3 failed`:
   - `the real okhttp-jvm jar derives and contains all three ABSTRACT-terminated tasty entries` -- **PASSED**
   - `every derived tasty in the real okhttp-jvm jar carries the trailing zero-length KettlePadding section`
     -- FAILED (`sections=[ASTs] trailingByteLength=<n>` for all 144 entries; aggregated violation list)
   - `real scalac loads and executes all three ABSTRACT-terminated okhttp classes` -- FAILED, exact
     signature: `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` (plus 313/313 and
     559/559 in the full output)
   - `referencing OkHttpClient Builder no longer crashes the classfile reader` -- FAILED on the
     `ArrayIndexOutOfBoundsException` marker (`Index 499 out of bounds for length 499`); evidence also shows
     the separate `scala.MatchError: 162 (of class java.lang.Integer)` on `okhttp3/Handshake.tasty`
     (PRE-EXISTING, OUT OF PHASE-30 SCOPE).
   The plan verify command prints `RED_AS_EXPECTED_REAL_OKHTTP`.
2. `ls .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/` -- contains all four
   `30-02-okhttp-*-scala-3.8.4.txt` files.
3. `git diff --stat` over all nine frozen `src/main` paths -- prints nothing.
4. `git diff --name-only -- kettle-testkit/build.gradle.kts` -- prints nothing.
5. `grep -c '^- \[ \] \*\*CORRUPT' .planning/REQUIREMENTS.md` == **2** -- neither CORRUPT-01 nor CORRUPT-02
   ticked (30-04's job).

**Matrix legs:** run on the default leg (Scala 3.8.4) only, per this plan's per-task sampling rate. The
3.3.8 leg is a phase-gate concern (30-04 / `/gsd:verify-work`), not this test-authoring wave's.

## Next Phase Readiness

- **30-03** (the fix, `kettle-tasty-emitter/src/main` only): `OkHttpConsumerProofTest`'s three RED methods
  plus `CorruptedClassfileFixtureTest`'s three fix-guards encode the target end state -- after the fix every
  derived `.tasty` section list must be `["ASTs", "KettlePadding"]` with a zero-length trailing section, no
  entry's final byte `0x09`, the three-class probe green and executing to
  `okhttp3.WebSocketListener|okhttp3.internal.concurrent.Task|okhttp3.internal.dns.MemoryCache`, and the
  Builder probe's three markers absent.
- **Flagged for Phase 34 / v1.5:** the separate, pre-existing `scala.MatchError: 162` (`APPLIEDtpt`) on
  `okhttp3/Handshake.tasty` -- will resurface once `OkHttpClient.Builder().build()`'s closure is exercised
  end to end post-30-03. Not this milestone's concern (already on PROJECT.md's deferred-to-v2 list).
- No blockers.

---
*Phase: 30-corrupted-classfile-root-cause-fix*
*Completed: 2026-09-09*

## Self-Check: PASSED

- All 5 created files present on disk (1 test + 4 evidence).
- Both task commits (`e0d4d51`, `fd011a5`) present in git history.
- Frozen `src/main` paths: `git diff` clean.
- `kettle-testkit/build.gradle.kts`: untouched.
- REQUIREMENTS.md CORRUPT unchecked count still 2 (no early tick).
