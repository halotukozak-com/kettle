---
phase: 39-module-split-+-package-marker
plan: 01
subsystem: infra
tags: [scala-3, package-refactor, lint-test, package-marker, tasty]

# Dependency graph
requires:
  - phase: 38-driver-harvest-spike
    provides: "GO verdict for v3.0 TASTy harvest path; spike tests now consume legacy.{CodeGenerator, WrapperGenerator} via explicit imports"
provides:
  - "kotlininterop.legacy.* package containing the 5 source-emission classes (CodeGenerator, WrapperGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator)"
  - "kotlininterop.tasty.* package skeleton with empty TastyEmitter placeholder reserved for Phase 40"
  - "NoLegacyImportsFromTastyTest lint that fails the build if any tasty/* file ever imports from legacy/*"
affects: [40-tastyemitter-skeleton, 41-dual-emit-wiring, 44-parity-coverage]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Package marker pattern: same sbt module, separate sub-packages (kotlininterop.legacy + kotlininterop.tasty) with explicit imports between them — no re-export object"
    - "Substring-scan lint test: pure findOffenders(Path) helper exposed for self-testing (4 munit cases: production + negative + 2 edge)"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala
    - plugin/src/test/scala/kotlininterop/NoLegacyImportsFromTastyTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/legacy/CodeGenerator.scala (renamed from kotlininterop/, package change, added `import kotlininterop.*`)
    - plugin/src/main/scala/kotlininterop/legacy/WrapperGenerator.scala (renamed, package change, added `import kotlininterop.*`)
    - plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala (renamed, package change, added `import kotlininterop.*`)
    - plugin/src/main/scala/kotlininterop/legacy/DataClassGenerator.scala (renamed, package change, added `import kotlininterop.*`)
    - plugin/src/main/scala/kotlininterop/legacy/SealedClassGenerator.scala (renamed, package change, added `import kotlininterop.*`)
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala (added grouped legacy.* import)
    - plugin/src/test/scala/kotlininterop/{13 in-package test files} (added grouped legacy.* import)
    - plugin/src/test/scala/kotlininterop/spike/{DriverHarvestSpike, FullJarHarvestSpike}.scala (split shared vs legacy imports; FullJarHarvestSpike also fixed fully-qualified `kotlininterop.CompileTestHarness` reference)
    - plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala (Rule 3 fix — hardcoded path to CodeGenerator.scala updated to legacy/ subdir, 2 sites)

key-decisions:
  - "Add `import kotlininterop.*` (wildcard) inside each of the 5 moved files rather than enumerating individual symbol imports — the moved files reference 7+ shared-layer types (Model, MetadataReader, TypeMapper, BytecodeVerifier, InlineDecompiler, SkipReason, ScalaBuiltins) which previously resolved via same-package; wildcard preserves mechanical-refactor character per CONTEXT decision §`Out of scope`"
  - "Lint test exposes findOffenders(Path) as pure helper — enables self-testing the lint logic itself with synthetic temp directories (tests 2-4); production case (test 1) uses the real plugin/src/main/scala/kotlininterop/tasty/ directory"
  - "Spike test FullJarHarvestSpike.scala had a fully-qualified `kotlininterop.CompileTestHarness` reference at line 85 (in addition to the import in lines 5-14); both were fixed — without the line-85 fix the test module would not compile"

patterns-established:
  - "Package marker without sub-module split: same sbt module, separate sub-packages — kotlininterop.legacy.* (source-emission, dual-emit-friendly) + kotlininterop.tasty.* (TASTy harvest, Phase 40+) with shared layer at kotlininterop.*"
  - "Substring-scan lint as build gate: tests under `kotlininterop` (test code) freely reference forbidden substrings (test fixtures + constants); production scan targets only kotlininterop.tasty.* files under main/scala/"

requirements-completed: [LEGACY-01, LEGACY-02, LEGACY-03]

# Metrics
duration: 11 min
completed: 2026-05-05
---

# Phase 39 Plan 01: Module Split + Package Marker Summary

**Source-emission classes relocated to `kotlininterop.legacy.*` with empty `kotlininterop.tasty.*` placeholder + NoLegacyImportsFromTastyTest lint enforcing the package boundary from day one.**

## Performance

- **Duration:** 11 min
- **Started:** 2026-05-05T12:20:31Z
- **Completed:** 2026-05-05T12:31:24Z
- **Tasks:** 3
- **Files modified:** 23 (5 renamed + 17 modified + 2 created)

## Accomplishments

- 5 source-emission classes (CodeGenerator, WrapperGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator — totaling ~3,646 LOC) moved via `git mv` to `plugin/src/main/scala/kotlininterop/legacy/` with `package kotlininterop.legacy` declaration; blame history preserved.
- 18 consumers updated with explicit `import kotlininterop.legacy.*`: 1 main (GeneratorMain.scala), 13 in-package tests (each got the grouped 5-symbol import), 2 spike tests (existing `kotlininterop.{...}` grouped imports split into shared + legacy halves).
- `kotlininterop.tasty.TastyEmitter` empty placeholder created — reserves the package boundary for Phase 40 (TASTY-01..04) without leaking any behavior.
- `NoLegacyImportsFromTastyTest` lint added with 4 munit cases (1 production scan + 3 self-protection edges); build fails if any future tasty/* file contains `import kotlininterop.legacy`.
- Full plugin/test suite 358/358 green; scalafmtCheckAll green; MilestoneGateTest GATE-03 still asserts ≥2000 generated extension methods on the 5-jar surface.

## Task Commits

Each task was committed atomically:

1. **Task 1: Move 5 emission classes to kotlininterop.legacy + update 18 consumers** — `fcfaeab` (refactor)
2. **Task 2: Create empty TastyEmitter placeholder** — `47f3a90` (feat)
3. **Task 3: Add NoLegacyImportsFromTastyTest lint + fix hardcoded ULR test path** — `816200a` (test)

## Files Created/Modified

**Created (2):**
- `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala` — empty `object TastyEmitter` with TODO comment; reserves the kotlininterop.tasty.* package
- `plugin/src/test/scala/kotlininterop/NoLegacyImportsFromTastyTest.scala` — 4-case substring-scan lint with pure `findOffenders(Path): List[Path]` helper

**Renamed via git mv (5):**
- `kotlininterop/{CodeGenerator,WrapperGenerator,CompileTestHarness,DataClassGenerator,SealedClassGenerator}.scala` → `kotlininterop/legacy/...`

**Modified (17):**
- `plugin/src/main/scala/kotlininterop/legacy/{5 files}` — package declaration + `import kotlininterop.*`
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — added grouped `import kotlininterop.legacy.{...}`
- `plugin/src/test/scala/kotlininterop/{13 test files}` — same grouped legacy import added
- `plugin/src/test/scala/kotlininterop/spike/DriverHarvestSpike.scala` — split shared vs legacy import
- `plugin/src/test/scala/kotlininterop/spike/FullJarHarvestSpike.scala` — split shared vs legacy import + fixed fully-qualified line-85 reference
- `plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala` — fixed hardcoded `Source.fromFile(...)` paths (2 sites)

## Decisions Made

- **Wildcard `import kotlininterop.*` inside each moved file** rather than enumerating 7+ shared-layer types (Model, MetadataReader, TypeMapper, BytecodeVerifier, InlineDecompiler, SkipReason, ScalaBuiltins). Preserves the mechanical-refactor character per CONTEXT decision §`Out of scope` ("Renaming any class internals — only package change") and avoids enumerating an open-ended type list.
- **`findOffenders(Path)` exposed as pure helper inside the lint test** — enables the test to self-validate against synthetic temp directories without polluting the production `tasty/` layout, while still using the real production directory for case 1.
- **TastyEmitter is `object TastyEmitter` (no body)** rather than a trait — matches CONTEXT decision "empty trait or object with single TODO comment". Object form chosen for symmetry with the legacy emitters (also objects: CodeGenerator, WrapperGenerator, etc.).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Add `import kotlininterop.*` to each of the 5 moved files**
- **Found during:** Task 1 (verification step `sbt -batch plugin/Test/compile`)
- **Issue:** Plan's STEP 2 said "change the FIRST LINE from `package kotlininterop` to `package kotlininterop.legacy`. Make NO other edits to these files." — but the moved files reference 30+ shared-layer symbols (`InlineDecompiler`, `KotlinExtensionFunction`, `KotlinType`, `MetadataReader`, `ScanResult`, `SkipReason`, `BytecodeVerifier`, `TypeMapper`, `ScalaBuiltins`, `KotlinTopLevelFunction`, etc.). After the package change, same-package resolution no longer works, producing 171 compile errors in plugin/Compile.
- **Fix:** Added `import kotlininterop.*` (wildcard) to each of the 5 moved files. This restores symbol resolution without enumerating the long shared-layer type list. Mechanically minimal and consistent across the 5 files.
- **Files modified:** all 5 files under `plugin/src/main/scala/kotlininterop/legacy/`
- **Verification:** `sbt -batch plugin/Test/compile` → 0 errors (was 171 errors); `sbt -batch plugin/test` → 358/358 pass
- **Committed in:** `fcfaeab` (Task 1 commit)

**2. [Rule 3 - Blocking] Fix fully-qualified `kotlininterop.CompileTestHarness` reference in FullJarHarvestSpike.scala**
- **Found during:** Task 1 (after import-block fix; second compile attempt)
- **Issue:** `plugin/src/test/scala/kotlininterop/spike/FullJarHarvestSpike.scala:85` had a separate fully-qualified call `kotlininterop.CompileTestHarness.validate(...)` in addition to the grouped import on lines 5-14. The plan only addressed the import-block split; this site was missed.
- **Fix:** Changed to `kotlininterop.legacy.CompileTestHarness.validate(...)`.
- **Files modified:** `plugin/src/test/scala/kotlininterop/spike/FullJarHarvestSpike.scala`
- **Verification:** `sbt -batch plugin/Test/compile` → 0 errors
- **Committed in:** `fcfaeab` (Task 1 commit)

**3. [Rule 3 - Blocking] Fix hardcoded `Source.fromFile(...)` paths in ULongProgressionReceiverTest.scala**
- **Found during:** Task 3 (full `sbt plugin/test` run after lint test added)
- **Issue:** `ULongProgressionReceiverTest.scala` lines 86 + 137 use `Source.fromFile("plugin/src/main/scala/kotlininterop/CodeGenerator.scala", "UTF-8")` to read the production source for substring assertions on `unsupportedReceiverTypes` and `problematicReceivers`. After the file move, the path resolves to a non-existent file, throwing `FileNotFoundException` and failing both Test C ("ULR-02 invariant: unsupportedReceiverTypes does NOT contain any unsigned range/progression type") and Test E ("ULR-02 fix present: problematicReceivers contains both ULongProgression and UIntProgression").
- **Fix:** Updated both paths to `plugin/src/main/scala/kotlininterop/legacy/CodeGenerator.scala`.
- **Files modified:** `plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala`
- **Verification:** Full `sbt -batch plugin/test` → 358/358 pass (was 356/358 with 2 ULR failures)
- **Committed in:** `816200a` (Task 3 commit)

---

**Total deviations:** 3 auto-fixed (3 Rule 3 - Blocking)
**Impact on plan:** All 3 deviations were direct consequences of moving the 5 files (intended by the plan) revealing prior implicit couplings: same-package symbol resolution (Rule 3 #1), one missed fully-qualified reference (Rule 3 #2), and 2 hardcoded production paths inside a test file (Rule 3 #3). No scope creep; no new features added; the 5 moved files were not edited beyond the package declaration + the wildcard import explicitly required to keep them compiling.

## Issues Encountered

None — the 3 deviations above are documented as auto-fixes (not problems requiring problem-solving).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 40 (TastyEmitter Skeleton + DriverEmissionHarness) has a clean slot: `kotlininterop.tasty.TastyEmitter` placeholder is ready to be replaced with substantive implementation (TASTY-01..04). The lint guarantees no accidental coupling to `kotlininterop.legacy.*` going forward.
- ROADMAP.md Phase 39 row should now flip to "Complete (2026-05-05)" with progress 1/1; LEGACY-01..03 marked complete in REQUIREMENTS.md.
- No blockers; 358/358 plugin tests green.

## Self-Check: PASSED

- All 7 key files exist on disk (2 created + 5 renamed-to)
- All 3 task commits found in git log: `fcfaeab` (Task 1), `47f3a90` (Task 2), `816200a` (Task 3)

---
*Phase: 39-module-split-+-package-marker*
*Completed: 2026-05-05*
