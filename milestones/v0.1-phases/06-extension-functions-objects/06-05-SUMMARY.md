---
phase: 06-extension-functions-objects
plan: 05
subsystem: mapper
tags: [kotlin, scala3, extension-functions, kettle-mapper]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: "06-02 KFunctionDecl.extensionReceiver / Scala3DefDef.receiverParam model fields"
provides:
  - "KotlinToScala3Mapper.mapFunction threads fn.extensionReceiver into Scala3DefDef.receiverParam for all three routings (top-level facade, class member, object member)"
  - "Generic-receiver and receiver/parameter name-collision rejection via diagnostics, not exceptions"
affects: [06-06-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Receiver validation reuses Scala3TypeMapping.unrepresentableReason verbatim -- no new type-mapping code for the receiver clause"
    - "No grouping/dedup pass: one Kotlin extension function maps to one independent Scala3DefDef, matching Scala 3's own per-extension-method DEFDEF pickling (06-RESEARCH.md Pattern 2)"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "The plan's proposed mapper-level receiver/parameter name-collision guard is genuine defense-in-depth, not reachable through normal construction: KFunctionDecl's own 06-02 invariant already refuses a colliding fixture at construction time. ExtensionMappingTest's collision test was adjusted to pin that reality (assertThrows at the KFunctionDecl layer) rather than assert a no-op no-throw at the mapper against a fixture that cannot exist."
  - "fn.isOutOfScope diagnostic text renamed from 'Phase 6 (EXT-01)' to 'FUTURE-02: context receivers / Raise DSL', matching 06-04's narrowing of skippedParameterKinds to Context parameters only."

requirements-completed: []  # EXT-01/EXT-02 deliberately remain Pending -- mapper unit tests only, no real Kotlin through the real pipeline

# Metrics
duration: 20min
completed: 2026-08-26
---

# Phase 06 Plan 05: Extension-receiver mapper threading Summary

**`KotlinToScala3Mapper.mapFunction` now threads `KFunctionDecl.extensionReceiver` into `Scala3DefDef.receiverParam` for all three routings through the one shared mapping point, rejecting generic receiver types and name collisions via diagnostics rather than exceptions, with zero grouping/dedup so EXT-02's same-name/different-receiver overload shape survives intact.**

## Performance

- **Duration:** 20 min
- **Started:** 2026-08-26T13:19:00Z (approx.)
- **Completed:** 2026-08-26T13:26:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- `mapFunction` threads `fn.extensionReceiver` into `Scala3DefDef.receiverParam` in exactly four edits (isOutOfScope diagnostic text, the receiver validation/collision block, `receiverParam =` in the constructed value, and a KDoc block), touching nothing else — proven by `Scala3TypeMapping.kt` staying a zero-line diff and all four `mapFunction` call sites (`mapFile`, `mapClassDef`, `mapObjectDef`, and `mapDataClassCompanion`) staying byte-identical
- A generic (applied) receiver type is rejected through the existing `Scala3TypeMapping.unrepresentableReason` machinery — no new type-mapping code for the receiver clause
- Two extension functions sharing a name but declared on different receiver types both survive mapping as independent sibling `Scala3DefDef`s (EXT-02's core requirement) — no grouping pass, no dedup pass added
- `ExtensionMappingTest` (9 tests) covers receiver threading in all three routings (top-level facade, object member, class member), the multi-parameter case, the EXT-02 same-name/different-receiver case, generic-receiver rejection, the collision guard's real reachability, a non-extension discriminator, and an extension-property negative discriminator
- Whole `:kettle-mapper:test` module green (83 tests, 0 failures), including every pre-existing `KotlinToScala3MapperTest`/`SealedMappingTest`/`EnumMappingTest` case unedited

## Task Commits

Each task was committed atomically (TDD: RED test confirmed failing against the unmodified mapper, then made to pass):

1. **Task 1: mapFunction threads the extension receiver** — RED: `a39a239` (test), GREEN: `9c230ba` (feat)
2. **Task 2: ExtensionMappingTest coverage** — folded into the same RED/GREEN pair above; the test class was written first (per this project's TDD discipline) and adjusted once during GREEN (see Deviations)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapFunction` receiver-threading block, generic-receiver and collision diagnostics, `receiverParam =` wiring, KDoc; `isOutOfScope` diagnostic text updated to FUTURE-02
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt` — 9 tests (185 lines) covering EXT-01/EXT-02 at the mapper level only

## Decisions Made

- Kept the plan's literal mapper-level collision guard (`fn.valueParameters.any { it.name == receiver.name }`) as written, since it mirrors `Scala3DefDef`'s own invariant and is legitimate defense-in-depth even though it is currently unreachable through normal `KModule` construction.
- Rewrote `ExtensionMappingTest`'s collision test to assert the true current behavior — the invalid fixture is refused at `KFunctionDecl` construction time (06-02's own invariant), not silently reaching the mapper — rather than the plan's literal `assertDoesNotThrow`-around-a-colliding-fixture wording, which described an input that cannot exist. See Deviations for the full reasoning.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in plan/test premise] Collision-guard test rewritten to match reachable behavior**

- **Found during:** Task 2 (writing `ExtensionMappingTest`), confirmed during Task 1's GREEN run
- **Issue:** The plan specified a test asserting `assertDoesNotThrow` around a mapper call with a `KFunctionDecl` whose `extensionReceiver.name` collides with one of its `valueParameters`. `KFunctionDecl`'s own 06-02 invariant (`require(extensionReceiver == null || valueParameters.none { it.name == extensionReceiver.name })`) already throws `IllegalArgumentException` at construction time, before such a fixture can ever reach the mapper — confirmed both by the initial RED/GREEN test run (`java.lang.IllegalArgumentException at ExtensionMappingTest.kt:128`) and by the pre-existing `KotlinDeclsTest` case pinning the same invariant since 06-02.
- **Fix:** Kept the mapper's own collision guard in production code (still literally what the plan's `<action>` block specifies, and legitimate defense-in-depth mirroring `Scala3DefDef`'s matching invariant). Rewrote the test to (a) prove the mapper itself never throws on any constructible input via `assertDoesNotThrow`, and (b) prove the invalid fixture is refused at `KFunctionDecl`'s own construction boundary via `assertThrows`, documenting in the test's KDoc why the mapper-level branch is unreachable through normal construction rather than dead validation against a reachable input.
- **Files modified:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt`
- **Commit:** `9c230ba`

### Other Notes

- `mapFunction(` appears 6 times in the file (1 declaration + 5 call sites: `mapFile`, `mapClassDef`, `mapObjectDef`, and — not mentioned in the plan's own interface listing — `mapDataClassCompanion`'s companion-function mapping), not the 5 the plan's acceptance criteria predicted. This is a plan miscount, not a deviation caused by this plan's edits: `git diff` confirms zero call sites were added, removed, or touched.

## Issues Encountered

One infrastructure flake, not caused by this plan's changes: the full five-module downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`) hit a `java.io.EOFException` inside `:kettle-tasty-emitter:test`'s Gradle test worker, the same pattern documented in 06-02-SUMMARY.md as resource contention from concurrent Gradle daemons — this plan ran in parallel (Wave 2) alongside 06-03 (`kettle-tasty-emitter`) and 06-04 (`kettle-compiler-plugin`), both of which were mid-execution against those exact two modules in the same working tree during this run. `:kettle-mapper:test` (this plan's actual scope) and `:kettle-model:test` both ran standalone and passed clean (83 and pre-existing-count tests respectively, 0 failures).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `KotlinToScala3Mapper.mapFunction` is ready for 06-06's real-pipeline acceptance round: a real Kotlin extension function (top-level, object member, or class member) now maps to a `Scala3DefDef` carrying a `receiverParam`, through the same call path 06-03's pickler (`ca2aad6`, landed concurrently) and 06-04's extractor consume.
- `EXT-01`/`EXT-02` deliberately remain `[ ]` Pending in REQUIREMENTS.md per this plan's own scope — only 06-06, after a full green two-leg real-pipeline downstream gate, may close them.
- No blockers for 06-06, other than re-confirming the full five-module gate once 06-03/06-04 have both landed and the working tree is quiet (the EOFException above is transient contention, not a real failure).

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt
- FOUND: .planning/phases/06-extension-functions-objects/06-05-SUMMARY.md
- FOUND commit: a39a239
- FOUND commit: 9c230ba
