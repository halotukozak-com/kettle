---
phase: 71-engine-fixes-default-value-typealias-alias
plan: 01
subsystem: testing
tags: [kotlin-compiler, expect-actual, kmp, default-arguments, kctfork, scalac, kettle-mapper, irmoduleextractor]

# Dependency graph
requires:
  - phase: 70-ground-truth-spike-real-gradle-kmp-build
    provides: "Real Gradle KMP build proof that a jvm() target's single-fragment actualization is byte-identical to a plain jvm() control (KMP-01 Validated)"
provides:
  - "Differential (multiplatform vs plain) hasDefault extraction regression across 9 shapes, proving IrModuleExtractor's hasDefault reads correctly for expect-only defaults with zero production change"
  - "Real kotlinc(-Xmulti-platform) -> Kettle -> scalac -Werror -> JVM round trip proving an actual fun/class member/constructor's expect-only default is callable-omittable from a real Scala consumer"
  - "KMP-04-PRODUCTION-FIX: none-needed (machine-readable line for the Phase 71 closing plan to quote)"
affects: [71-06-closing-plan, kettle-compiler-plugin]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Differential regression pattern: compile the same declarations through both the multiplatform (-Xmulti-platform/-Xcommon-sources) and plain paths, assert identical extracted-model output, rather than asserting a single hard-coded expectation -- catches a regression on EITHER side symmetrically."

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt
  modified: []

key-decisions:
  - "No production code change for KMP-04 -- Task 1's differential regression (9 shapes: top-level fun, class-member fun, primary ctor, multi-trailing defaults, non-trailing default, default-referencing-expect-val, suspend, value-class host, secondary ctor) ran GREEN against the completely unmodified codebase on the first attempt, confirming 71-RESEARCH.md's headline finding that kotlinc's own FunctionDefaultParametersActualizer already backfills IrValueParameter.defaultValue before Kettle's IrGenerationExtension runs."
  - "SC1's 'actual val' text has no Kotlin referent and is scoped to actual fun / actual class member fun / actual constructor only, per 71-RESEARCH.md Open Question 1 -- recorded here verbatim for the closing plan to quote."
  - "Kotlin string templates ($name) were avoided inside the fixture-source string constants (replaced with string concatenation) because those constants are themselves Kotlin string literals in the TEST file -- a literal $name there would try to interpolate a variable in the test file's own scope rather than landing as text in the generated fixture file on disk."

requirements-completed: []

# Metrics
duration: ~25min
completed: 2026-10-07
---

# Phase 71 Plan 01: KMP-04 Default-Value Fidelity -- Prove, Don't Fix Summary

**Differential regression (9 shapes) and a real kotlinc->Kettle->scalac->JVM round trip both confirm `hasDefault` extraction for an `expect`-only default already works correctly with zero Kettle code changes -- KMP-04's premise (`IrModuleExtractor.kt:622` reading `false`) does not hold.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-10-07
- **Tasks:** 3 (Task 3 contingent, no file changes needed)
- **Files modified:** 2 created, 0 production files touched

## Accomplishments

- Widened 71-RESEARCH.md's 2-shape direct measurement (top-level `actual fun`, `actual class` member fun) to 9 shapes via a new differential extraction regression, run against the **unmodified** production codebase: all 9 shapes show byte-identical `hasDefault`/name pairs between the multiplatform compile and a plain (non-multiplatform) control.
- Proved, via real `javap`-equivalent ASM read-back of the real compiled `.class` output, that the multiplatform compile's `ApiJvmKt` and `Greeter` classes carry the ordinary `greet$default`/`hello$default` synthetic bridge methods -- the exact ABI shape DEFARG-01..04/DEFAULTBRIDGE-01 already consume.
- Proved refusal parity: `fetch` (suspend+default), `scale` (value-class host+default), and `Conn`'s secondary constructor are refused identically under expect/actual as under ordinary Kotlin, with the same located diagnostic reason substrings -- confirming `hasDefault=true` really does reach the mapper's refusal logic for these shapes too, not just the supported ones.
- Proved, via a real `kotlinc(-Xmulti-platform)` -> Kettle -> `scalac -Werror` -> JVM execution round trip, that a real Scala consumer can call `greet()`, `new Greeter().hello()`, `sum3(1)`/`sum3(1,2)`, and `middle(1,3)`/`middle(a=1,c=3)` -- each omitting the expect-side-only default -- and gets kotlinc's own real default value back, with every full-arity call unchanged.
- Confirmed, with `git diff --stat`, that zero bytes changed under `kettle-compiler-plugin/src/main`, `kettle-mapper/src/main`, or `kettle-tasty-emitter/src/main` across both tasks.
- Re-ran the full `ExpectActualDefault*` + `DefaultArgument*` + `ConstructorDefault*` test set together (28 tests) -- all green, confirming zero regression to the existing ordinary-default machinery.

```
KMP-04-PRODUCTION-FIX: none-needed
KMP-04-MECHANISM: kotlinc FunctionDefaultParametersActualizer backfills IrValueParameter.defaultValue before IrGenerationExtension; IrModuleExtractor hasDefault reads it unchanged
KMP-04-SC1-SCOPE: actual fun, actual class member fun, actual constructor (actual val has no parameters; no referent)
```

### Task 1 per-declaration table (multiplatform vs. plain control, real stdout capture)

```
name | mpp flags | plain flags
top-level greet.name | [(name, true)] | [(name, true)]
class-member Greeter.hello.name | [(name, true)] | [(name, true)]
primary ctor Greeter.prefix | [(prefix, true)] | [(prefix, true)]
multi-trailing sum3 | [(a, false), (b, true), (c, true)] | [(a, false), (b, true), (c, true)]
non-trailing middle | [(a, false), (b, true), (c, false)] | [(a, false), (b, true), (c, false)]
default-referencing-expect-val greetFallback | [(name, true)] | [(name, true)]
suspend fetch | [(id, false), (retries, true)] | [(id, false), (retries, true)]
value-class-host scale | [(m, false), (factor, true)] | [(m, false), (factor, true)]
secondary ctor Conn | [(host, false), (port, true)] | [(host, false), (port, true)]
```

## Task Commits

Each task was committed atomically:

1. **Task 1: Differential expect/actual vs plain hasDefault extraction regression over 8 shapes** - `2aa859d5` (test)
2. **Task 2: Real kotlinc(-Xmulti-platform) -> Kettle -> scalac -Werror -> JVM round trip** - `6c87c903` (test)
3. **Task 3: CONTINGENT production fix** - no commit (Branch A: no production change needed; verified via `git diff --stat`, documented here only)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultExtractionTest.kt` - differential (multiplatform vs. plain) `hasDefault` extraction regression across 9 shapes, an ASM-based ABI anchor (`greet$default`/`hello$default` presence), and a refusal-parity check for suspend/value-class/secondary-ctor shapes
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt` - real kotlinc -> Kettle -> scalac -Werror -> JVM round trip proving the supported subset (top-level fun, class member, constructor, multi-trailing, non-trailing) is callable from Scala with the expect-only default both supplied and omitted

## Decisions Made

- **No production fix for KMP-04.** Both Task 1's differential regression and Task 2's real round trip ran fully GREEN against the completely unmodified codebase on the first execution attempt. This directly confirms 71-RESEARCH.md's headline finding: the Kotlin compiler's own `FunctionDefaultParametersActualizer` (in `org.jetbrains.kotlin.backend.common.actualizer`) already copies an `expect`-side default onto the `actual` parameter's `IrValueParameter.defaultValue` before Kettle's `IrGenerationExtension.generate()` hook ever runs -- `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null` already reads `true`, with no Kettle code change, for every shape measured: top-level function, class-member function, primary constructor, multi-trailing defaults, a non-trailing default, a default expression referencing another `expect` declaration, a `suspend` function, a value-class-mangled host, and a secondary constructor.
- **SC1's "actual val" scope.** Per 71-RESEARCH.md's Open Question 1, "actual val's default parameter value" (ROADMAP SC1 text) has no concrete Kotlin referent -- properties take no parameters, and `FunctionDefaultParametersActualizer` only actualizes `IrFunctionSymbol`s. This plan scopes SC1 to `actual fun`, `actual class` member functions, and `actual constructor`s, matching the plan's own frontmatter scope decision. Recorded as `KMP-04-SC1-SCOPE` above for the closing plan (71-06) to quote verbatim.
- **Fixture-source string-template avoidance.** `COMMON_SOURCE`/`JVM_SOURCE`/`PLAIN_SOURCE` in both new test files are themselves Kotlin string-literal constants; any literal `$name` inside them would be interpreted by the compiler compiling the TEST file as template interpolation against the test file's own scope, not as text destined for the generated on-disk fixture. All fixture bodies use string concatenation (`"hello, " + name`) instead, matching the precedent already set by `DefaultArgumentAcceptanceTest.kt`/`ConstructorDefaultAcceptanceTest.kt`.

## Deviations from Plan

None - plan executed exactly as written. Both measurement tasks ran GREEN against unmodified code on the first attempt, exactly matching the plan's own "Expected (per RESEARCH): all four tests GREEN" / "Expected GREEN" predictions, so Task 3's contingent production fix was correctly skipped (Branch A).

## Issues Encountered

None requiring problem-solving. One implementation-detail risk (Kotlin string-template interpolation colliding with the fixture-source string constants' own `$`-syntax) was identified and avoided proactively during authoring, before any test run -- not a run-time failure.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KMP-04 is proven green end-to-end (extraction parity + real scalac/JVM round trip + refusal parity), with the machine-readable `KMP-04-PRODUCTION-FIX: none-needed` / `KMP-04-MECHANISM` / `KMP-04-SC1-SCOPE` lines ready for 71-06 (the closing plan) to quote directly.
- Per this project's `kettle-gsd-plan-bookkeeping` skill, KMP-04 itself is NOT ticked in REQUIREMENTS.md by this plan -- that is the closing plan's (71-06) exclusive responsibility, matching every prior multi-plan phase's discipline in this milestone.
- Zero bytes changed under `kettle-compiler-plugin/src/main`, `kettle-mapper/src/main`, or `kettle-tasty-emitter/src/main` -- this plan's own scope boundary (test-only, as its frontmatter's `files_modified` anticipated) holds exactly.
- Plan 71-02 (KMP-05, typealias alias-name preservation) ran concurrently in the same wave with non-overlapping files (`kettle-testkit/build.gradle.kts`, `kettle-testkit/src/actualTypeAliasFixture/` were seen as uncommitted/untracked throughout this plan's execution but were never staged or touched by this plan).

---
*Phase: 71-engine-fixes-default-value-typealias-alias*
*Completed: 2026-10-07*
