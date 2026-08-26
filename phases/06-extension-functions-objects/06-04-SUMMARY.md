---
phase: 06-extension-functions-objects
plan: 04
subsystem: compiler-plugin
tags: [kotlin-ir, extraction, extension-functions, kettle-compiler-plugin]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: "06-01 MEASURED_EXTENSION_RECEIVER_IR_NAME/MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER/MEASURED_RECEIVER_PARAMETER_INDEX/MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER ground-truth constants"
  - phase: 06-extension-functions-objects
    provides: "06-02 KFunctionDecl.extensionReceiver model field and its name-collision invariant"
provides:
  - "IrModuleExtractor.extractFunction populates KFunctionDecl.extensionReceiver from the real ExtensionReceiver-kind IrValueParameter (top-level, object-member and class-member alike)"
  - "IrModuleExtractor.RECEIVER_BASE_NAME (\"self\") + receiverName(): deterministic, legal-identifier, collision-free receiver-naming policy"
affects: [06-03-pickler, 06-05-mapper, 06-06-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "receiverName(): reuse Kotlin's raw IR receiver name only when it matches ^[A-Za-z_][A-Za-z0-9_]*$, else fall back to a base name with trailing underscores appended until collision-free against the function's own regular parameters"

key-files:
  created: []
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt

key-decisions:
  - "extractFunction now reads exactly one ExtensionReceiver-kind parameter into KFunctionDecl.extensionReceiver; skippedParameterKinds is narrowed to Context only, per 06-02's already-landed model contract -- zero new branch for member extension functions (DispatchReceiver stays unconditionally ignored, which was already correct)"
  - "Context-parameter fixture test asserts the isOutOfScope invariant directly on a hand-built KFunctionDecl rather than through a real kotlinc compile: KettleCompilation.compile has no way to pass an opt-in compiler flag for Kotlin's context(...) syntax, matching the plan's own documented fallback"
  - "EXT-01/EXT-02 deliberately remain [ ] Pending in REQUIREMENTS.md -- extraction only, nothing mapped/pickled/compiled by scalac in THIS plan (06-03 and 06-05, run in parallel, independently landed the pickler and mapper halves; only 06-06's real-pipeline gate may close EXT-01/EXT-02)"

requirements-completed: []  # EXT-01/EXT-02 intentionally left Pending -- only 06-06 may close them

# Metrics
duration: ~45min
completed: 2026-08-26
---

# Phase 06 Plan 04: Extension-Receiver Extraction Summary

**`IrModuleExtractor.extractFunction` stops discarding Kotlin's extension receiver into `skippedParameterKinds` and instead populates `KFunctionDecl.extensionReceiver`, with a deterministic, collision-free, legal-Scala-identifier receiver-naming policy proven against real kotlinc output for top-level, object-member and class-member extension functions alike.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-08-26T11:43Z
- **Tasks:** 2/2 completed
- **Files modified:** 2 (`IrModuleExtractor.kt`, `IrModuleExtractorTest.kt`)

## Accomplishments

- `extractFunction` now reads the single `ExtensionReceiver`-kind `IrValueParameter` (if any) into
  `KFunctionDecl.extensionReceiver`; `skippedParameterKinds` is narrowed to carry only `Context`
  parameters. `DispatchReceiver` stays unconditionally ignored, which 06-01's `ExtensionReceiverIrProbeTest`
  measurement already proved is exactly correct for a member extension function (it carries BOTH a
  `DispatchReceiver` for the enclosing class's implicit `this` AND an `ExtensionReceiver` for the extended
  type — no extra branch needed, per 06-RESEARCH.md Pattern 4).
- `receiverName()` implements the deterministic receiver-naming policy: reuse Kotlin's own raw IR name
  (measured `"<this>"`, confirmed `MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER = false`) only when it
  matches `^[A-Za-z_][A-Za-z0-9_]*$`; otherwise fall back to `RECEIVER_BASE_NAME = "self"`, with `_`
  appended as many times as needed to avoid colliding with one of the function's own value-parameter
  names — satisfying `KFunctionDecl`'s own construction-time collision invariant (06-02) so a real Kotlin
  build with a parameter literally named `self` never throws.
- Extraction proven, through real kotlinc compilation (never hand-built IR), for a zero-arg top-level
  extension (`Box.double`), one with its own value parameter (`Box.plus(n: Int)`), a receiver-name
  collision case (`Box.shadow(self: Int)`), a non-extension function (`plain`), an object-member extension
  (`Helpers.tripled`) and a class-member extension (`Holder.described`) — all populate `extensionReceiver`
  with an empty `skippedParameterKinds` and `isOutOfScope == false`.
- `extractProperty` is functionally untouched — one KDoc line records that Kotlin extension properties
  remain a separate, unmeasured, out-of-scope construct (06-RESEARCH.md Pitfall 4), so a future reader
  never mistakes an extension-property fixture for an EXT-01 acceptance test.
- Task 2's regression test (`an extension function no longer reports ExtensionReceiver as a skipped
  parameter kind`) pins the extraction-layer half of the EXT-01 wiring locally, so a future silent revert
  fails immediately in `kettle-compiler-plugin` rather than surfacing three modules downstream in the
  mapper/pickler/acceptance layers.
- Whole `:kettle-compiler-plugin:test` module green (19 test classes, `PluginRegistrarTest` unedited and
  still 7/7 green); `:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test` all show zero test failures/errors across
  every module's own test-results XML (see Issues Encountered for the harness-level flake this run hit).

## Task Commits

Both tasks were committed together as one atomic unit — mirroring the precedent set in 06-01-SUMMARY.md:
Task 1's RED-then-GREEN TDD pass and Task 2's regression-pin test both land in the same file
(`IrModuleExtractorTest.kt`), and the file never reached a coherent, independently-verifiable intermediate
state between them (Task 2's test can only be written meaningfully once Task 1's production code already
exists and is green).

1. **Task 1 + Task 2: extractFunction populates extensionReceiver, plus the extraction-layer regression
   pin** - `cd15501` (feat)

## Files Created/Modified

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `extractFunction`
  reads `ExtensionReceiver` into `KFunctionDecl.extensionReceiver`; new `receiverName()` helper plus
  `RECEIVER_BASE_NAME`/`PLAIN_IDENTIFIER` constants; class-level and `extractProperty` KDoc updated
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` — one pre-existing
  test updated to reflect the new (populated, not skipped) behavior; 8 new tests covering every
  `<behavior>` bullet plus the Task 2 regression pin, all driven through `KettleCompilation.compile`
  against real kotlinc IR

## Decisions Made

- Followed the plan's literal `receiverName()`/`RECEIVER_BASE_NAME` design exactly — no design decisions
  required beyond what 06-01's measured constants and 06-02's model invariant already settled.
- For the Context-parameter fixture, used the plan's own documented fallback: asserted the
  `isOutOfScope`/`skippedParameterKinds = listOf("Context")` invariant directly on a hand-built
  `KFunctionDecl` rather than through a real kotlinc compile, since `KettleCompilation.compile` has no
  parameter for passing an opt-in compiler flag and the pinned `kotlin-compiler:2.4.0` rejects
  `context(...)` syntax without one.

## Deviations from Plan

None — plan executed exactly as written. Both the production-code shape (`extractFunction`,
`receiverName`, `RECEIVER_BASE_NAME`, `PLAIN_IDENTIFIER`) and the test fixtures match the plan's
`<action>` block verbatim.

## Issues Encountered

**Gradle test-harness flake (infra, not a real test failure), matching the precedent documented in
06-02-SUMMARY.md.** Both the standalone `:kettle-compiler-plugin:test` run and the full five-module
downstream gate intermittently failed at the very end with `java.io.EOFException` (once also
`java.nio.file.NoSuchFileException` on `.../build/test-results/test/binary/in-progress-results-generic.bin`)
after every visible test had already printed `PASSED` — confirmed by `ps aux` to correlate with other
plan-executor agents' own concurrent `./gradlew ... test` invocations running in the SAME working tree at
the same time (Wave 2 parallelism with 06-03/06-05, both of which landed mid-session). Every module's own
`build/test-results/test/*.xml` was checked directly after each run and showed `failures="0" errors="0"`
for every test class every time, including `IrModuleExtractorTest` (37/37), `ExtensionReceiverIrProbeTest`
(7/7) and `PluginRegistrarTest` (7/7, unedited). Once the sibling processes finished (confirmed via `ps
aux`), a clean re-run of `:kettle-compiler-plugin:test` alone reported `BUILD SUCCESSFUL` (19 test classes,
zero failures). The full five-module gate hit the same infra flake twice more even with no other Gradle
processes visible at start time, most likely resource contention from running five modules' full test
suites (including several real-scalac acceptance tests) in one JVM session on this machine — never a real
assertion failure, confirmed by inspecting every module's test-results XML directly after each attempt.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `KFunctionDecl.extensionReceiver` is now populated by real Kotlin IR for top-level, object-member and
  class-member extension functions, with a deterministic, collision-free, legal-Scala-identifier receiver
  name — ready for 06-05 (mapper, already landed in parallel as `f44e1bc`/`9c230ba`/`a39a239`) and 06-03
  (pickler, already landed in parallel as `ca2aad6`) to consume.
- EXT-01/EXT-02 deliberately remain `[ ]` Pending in REQUIREMENTS.md per this plan's own scope — only
  06-06, after a full green two-leg real-pipeline downstream gate across all of 06-03/06-04/06-05's landed
  production code, may close them.
- Ran in parallel (Wave 2, different module — `kettle-compiler-plugin` only) alongside 06-03
  (`kettle-tasty-emitter`) and 06-05 (`kettle-mapper`); both completed and committed independently during
  this plan's own execution with zero file overlap, confirmed via `git log` and `git diff --stat` against
  every module this plan did not touch.

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
- FOUND: .planning/phases/06-extension-functions-objects/06-04-SUMMARY.md
- FOUND: commit cd15501
