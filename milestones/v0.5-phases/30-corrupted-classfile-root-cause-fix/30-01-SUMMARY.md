---
phase: 30-corrupted-classfile-root-cause-fix
plan: 01
subsystem: testing
tags: [tasty, tasty-core, dotc, TreeUnpickler, okhttp, derived-jar, regression-fixture, kettle-testkit]

# Dependency graph
requires:
  - phase: 30 (research)
    provides: root-caused ABSTRACT-tag-on-physical-EOF diagnosis + empirically validated fix direction
provides:
  - corruptFixture Gradle source set (kettle.corrupt.*) — a minimal synthetic reproduction of the
    ABSTRACT-tag-terminated .tasty shape
  - okhttpProbe resolvable configuration (real com.squareup.okhttp3:okhttp-jvm:5.5.0 + transitives),
    injected as kettle.okhttpJvm.files — 30-02's only build-config dependency
  - DerivedTastyInspector — TASTY section-framing / name-table / ASTs-last-byte / jar-entry reader
  - CorruptEvidence — per-matrix-leg evidence recorder writing into the phase's evidence/ dir
  - CorruptedClassfileFixtureTest — CORRUPT-01's synthetic-fixture regression bar (currently RED by design)
affects: [30-02 (OkHttpConsumerProofTest), 30-03 (TastyFileWriter/NameTableWriter fix), 30-04 (closing)]

# Tech tracking
tech-stack:
  added: [org.scala-lang:tasty-core_3 as kettle-testkit testImplementation (dotty.tools.tasty.TastyReader)]
  patterns:
    - "synthetic fixture + real triggering library pairing (mirrors Phase 27/28 TOOL_LEAK_DENYLIST + real Arrow)"
    - "narrower TASTY reader port of TastyDump.parse, no TastyHeaderUnpickler (no reading-compiler version validation)"
    - "per-matrix-leg evidence file naming: <baseName>-scala-<ScalaOracle.scalaVersion>.txt"

key-files:
  created:
    - kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/AbstractNoCompanion.kt
    - kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/ConcreteImpl.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyInspector.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptedClassfileFixtureTest.kt
    - .planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-01-fixture-consumer-scala-3.8.4.txt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "ConcreteImpl gained one constructor `val tag: String` (Rule 3, blocking) so the jar emits at least one *.kettle-backing sidecar — DerivedJarAssembler step 5 hard-checks this. AbstractNoCompanion.kt stays byte-for-byte as planned."
  - "Test 4's failure wrapper normalises dotc's two-line AIOOBE render back to 30-RESEARCH.md's single-line canonical `ArrayIndexOutOfBoundsException: Index N out of bounds for length N` form."

patterns-established:
  - "Pattern: DerivedTastyInspector as the phase's shared .tasty section-framing oracle for 30-02/30-03"
  - "Pattern: CorruptedClassfileFixtureTest shape-guard (must pass before AND after the fix) vs. fix-guards (RED until 30-03)"

requirements-completed: []

# Metrics
duration: ~40min (this session) + prior interrupted Task 1
completed: 2026-09-09
---

# Phase 30 Plan 01: Corrupted Classfile Wave-0 Scaffolding Summary

**A minimal synthetic `kettle.corrupt.AbstractNoCompanion` fixture whose Kettle-derived 214-byte `.tasty`
provably ends its only ("ASTs") section on the TASTY `ABSTRACT` tag (0x09), plus `DerivedTastyInspector` /
`CorruptEvidence` / `okhttpProbe`, driving `CorruptedClassfileFixtureTest` to the documented Wave-0 RED —
real scalac 3.8.4 aborts loading it with `ArrayIndexOutOfBoundsException: Index 214 out of bounds for
length 214`.**

## Performance

- **Duration:** ~40 min this session (Task 1 was completed & committed in a prior rate-limited run)
- **Started:** 2026-09-09T20:15Z (approx, this session)
- **Completed:** 2026-09-09T18:55Z
- **Tasks:** 3 (Task 1 verified pre-done; Tasks 2 & 3 executed)
- **Files modified:** 7 (1 build script, 2 fixture sources, 3 test sources, 1 evidence file)

## Accomplishments

- `corruptFixture` source set builds a real plain-kotlinc jar with `kettle/corrupt/AbstractNoCompanion.class`
  + `kettle/corrupt/ConcreteImpl.class`; derived through the REAL production `DerivedJarAssembler` its
  `AbstractNoCompanion.tasty` is **214 bytes**, section-name list **`[ASTs]`**, ASTs-section last byte
  **`0x09`** (`dotty.tools.tasty.TastyFormat.ABSTRACT`) — a byte-confirmed minimal reproduction of
  30-RESEARCH.md's root-caused shape.
- `okhttpProbe` resolves real `com.squareup.okhttp3:okhttp-jvm:5.5.0` and injects `kettle.okhttpJvm.files`
  (resolved artifacts: `okhttp-jvm-5.5.0.jar`, `okio-jvm-3.18.1.jar`, `kotlin-stdlib-2.4.0.jar`,
  `annotations-13.0.jar`) — 30-02 never needs to touch `kettle-testkit/build.gradle.kts`.
- `DerivedTastyInspector` (`sections` / `sectionNames` / `astsLastByte` / `tastyEntries`) and
  `CorruptEvidence` compile and are exercised by the new test.
- `CorruptedClassfileFixtureTest` lands the documented Wave-0 RED: shape-guard PASSES, three fix-guards
  FAIL, the real-reader guard failing with the exact root-caused
  `ArrayIndexOutOfBoundsException: Index 214 out of bounds for length 214`.

## Task Commits

1. **Task 1: corruptFixture source set, okhttpProbe config, evidence dir, tasty-core test dep** — `0971c0c` (chore)
   — completed & committed in a prior run; verified this session against the plan's Task 1 acceptance
   criteria (jar contains both fixture classes; `grep -c okhttpProbe` = 8, `corruptFixture` = 15;
   `kettle.okhttpJvm.files` / `kettle.corruptFixture.jar` / `kettle.corruptEvidence.dir` /
   `testImplementation(libs.tasty.core)` all present; `companion object` count 0; frozen paths clean).
2. **Task 2: DerivedTastyInspector + CorruptEvidence** — `f880b45` (test)
3. **Task 3: CorruptedClassfileFixtureTest (Wave-0 RED)** — `b3021b1` (test) — includes the ConcreteImpl
   deviation + the recorded Scala-3.8.4 evidence file.

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` — corruptFixture source set/jar/elements, okhttpProbe resolvable
  configuration, `kettle.corruptFixture.jar` / `kettle.okhttpJvm.files` / `kettle.corruptEvidence.dir`
  system properties, `testImplementation(libs.tasty.core)` (all Task 1, `0971c0c`).
- `kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/AbstractNoCompanion.kt` — the minimal
  ABSTRACT-tag-terminated fixture (abstract class, no companion, no sibling top-level decl). Untouched
  since Task 1.
- `kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/ConcreteImpl.kt` — concrete subclass; gained
  one `val tag: String` this session (see Deviations).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyInspector.kt` — TASTY
  section-framing reader; narrower port of `TastyDump.parse`, no `TastyHeaderUnpickler`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptEvidence.kt` — evidence recorder into
  `kettle.corruptEvidence.dir`, Scala version in the filename.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptedClassfileFixtureTest.kt` — 4
  `@Test` methods; drives `DerivedJarAssembler.assemble` + `ConsumerJarOracle.assertRoundTrips`.
- `.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-01-fixture-consumer-scala-3.8.4.txt`
  — verbatim Wave-0 RED evidence.

## Decisions Made

- **`libs.tasty.core` declared directly on `kettle-testkit` test scope** rather than leaning on
  `kettle-tasty-emitter`'s `implementation` dependency (not transitively visible), keeping that module's
  encapsulation intact — as the plan specified.
- **AIOOBE signature normalisation in test 4's failure path** — dotc 3.8.4 renders the exception as
  `...ArrayIndexOutOfBoundsException\n  Index 214 out of bounds for length 214` (two lines). The test now
  regex-extracts and re-emits it as 30-RESEARCH.md's single-line canonical form so both the evidence file
  and the JUnit failure message carry the exact root-caused string. Test 4 still asserts SUCCESS
  (`"concrete-impl"`) and will go green after 30-03.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `ConcreteImpl` needed one constructor property to satisfy the derived-jar runtime-backing guard**
- **Found during:** Task 3 (CorruptedClassfileFixtureTest)
- **Issue:** `DerivedJarAssembler.assembleFromModule` (step 5, `DerivedJarAssembler.kt:137`) hard-`check`s
  that the emitter wrote at least one `*.kettle-backing` sidecar for the jar, else `RuntimeBackingPass`
  would silently no-op. A jar of only `AbstractNoCompanion` (abstract class, one concrete method, no
  properties) + a property-less `ConcreteImpl` produces zero sidecars — `RuntimeBackingSpec.allFor`
  returns nothing (no data class, enum, object/`$package` facade, constructor `val`, operator method or
  default arg). All four tests failed at derive time with
  `IllegalStateException: emitter wrote no runtime-backing sidecar`, never reaching the `.tasty` stage.
- **Fix:** Added a single `val tag: String` to `ConcreteImpl`'s primary constructor (and `describe()`
  returns it). This gives `ConcreteImpl` — a **separate** `.tasty`, unrelated to the reproduction — a
  `PLAIN_ACCESSORS` `RuntimeBackingSpec`, so a sidecar is emitted and derivation proceeds.
  `AbstractNoCompanion.kt` is byte-for-byte unchanged; its derived `.tasty` still ends on `0x09` (the
  shape-guard test confirms this).
- **Files modified:** `kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/ConcreteImpl.kt`, and the
  Scala consumer source in `CorruptedClassfileFixtureTest.kt` (`new ConcreteImpl("concrete-impl")`).
- **Verification:** `./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*"` now reaches
  the `.tasty` stage; shape-guard passes, real-reader guard fails with the root-caused AIOOBE.
- **Committed in:** `b3021b1` (Task 3 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Minimal — the deviation is pure fixture infrastructure on a class that is explicitly
not part of the reproduction; the ABSTRACT-terminated subject class is untouched and the root-caused
crash reproduces exactly as the research predicted (`N` == the derived `.tasty`'s own byte length).

## Issues Encountered

- **The `DerivedTastyInspector.kt` on disk from the interrupted run was already essentially complete** —
  judged against the plan's spec (all four functions, content-aware `equals`/`hashCode`, no
  `TastyHeaderUnpickler`, `TastyDump` cross-reference in KDoc, header re-walk mirroring `TastyDump.parse`).
  Kept as-is, compiled clean, committed in `f880b45`.
- **The plan's Task 3 `<automated>` grep regex** (`ArrayIndexOutOfBoundsException: Index N out of bounds
  for length N` on one line) did not match dotc's raw two-line render. Resolved by normalising the
  signature in the test's own failure message (see Decisions) — the exact plan verify command now prints
  `RED_AS_EXPECTED_WITH_ROOT_CAUSED_SIGNATURE`.

## Verification Results (this plan's own `<verification>` block)

1. `./gradlew :kettle-testkit:corruptFixtureJar` — exit 0; jar contains
   `kettle/corrupt/AbstractNoCompanion.class` (782 B) + `kettle/corrupt/ConcreteImpl.class` (1179 B). ✅
2. `./gradlew :kettle-testkit:compileTestKotlin` — exit 0. ✅
3. `./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*"` — exit **non-zero (1)**,
   `4 tests completed, 3 failed`:
   - `...ends on the TASTY ABSTRACT tag` — **PASSED**
   - `...trailing zero-length non-standard section` — FAILED (`[ASTs]` vs `[ASTs, KettlePadding]`)
   - `...no longer ends on a lookahead-sensitive modifier byte` — FAILED (last byte `0x09` vs `0x80`)
   - `a Scala 3 consumer loads and executes...` — FAILED, exact text:
     ```
     java.lang.AssertionError: CorruptedClassfileFixtureTest FAILED on Scala 3.8.4 -- root-caused
     signature: ArrayIndexOutOfBoundsException: Index 214 out of bounds for length 214
     ...
     .../corrupt-fixture-derived.jar(kettle/corrupt/AbstractNoCompanion.tasty) file
     kettle/corrupt/AbstractNoCompanion.tasty is broken, reading aborted with class
     java.lang.ArrayIndexOutOfBoundsException
       Index 214 out of bounds for length 214
     ```
   The exact plan verify command prints `RED_AS_EXPECTED_WITH_ROOT_CAUSED_SIGNATURE`. ✅ (documented Wave-0 RED)
4. `git diff --stat` over all nine frozen `src/main` paths — prints nothing. ✅
5. `grep -c '^- \[ \] \*\*CORRUPT' .planning/REQUIREMENTS.md` == 2 — neither CORRUPT-01 nor CORRUPT-02
   ticked (30-04's job). ✅

## Next Phase Readiness

- **30-02** (`OkHttpConsumerProofTest`): `okhttpProbe` / `kettle.okhttpJvm.files`, `DerivedTastyInspector`
  and `CorruptEvidence` are all in place — no `build.gradle.kts` edits needed.
- **30-03** (the fix, `kettle-tasty-emitter/src/main` only): `CorruptedClassfileFixtureTest`'s three
  fix-guards encode the target end-state — after the fix the derived section list must be
  `["ASTs", "KettlePadding"]`, the trailing section zero-length, the file's last byte `0x80`, and the
  real-reader guard green (`"concrete-impl"`).
- No blockers.

---
*Phase: 30-corrupted-classfile-root-cause-fix*
*Completed: 2026-09-09*

## Self-Check: PASSED

- All 7 created/modified files present on disk.
- All 3 task commits (`0971c0c`, `f880b45`, `b3021b1`) present in git history.
- Frozen `src/main` paths: `git diff` clean.
- REQUIREMENTS.md CORRUPT count still 2 (no early tick).
