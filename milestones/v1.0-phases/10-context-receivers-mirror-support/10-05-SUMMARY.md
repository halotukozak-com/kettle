---
phase: 10-context-receivers-mirror-support
plan: 05
subsystem: tasty-emitter, compiler-plugin
tags: [kotlin-ir, tasty, scala3, context-parameters, using-clause, runtime-backing, module-facade]

# Dependency graph
requires:
  - phase: 10-03
    provides: Scala3DefDef.contextParams additive model field and Scala3TreePickler.defDef()'s leading GIVEN-flagged using clause
  - phase: 10-04
    provides: KFunctionDecl.contextParameters extraction and KotlinToScala3Mapper.mapFunction threading contextParams, including the context+extension-receiver combination MAPPED (not refused)
provides:
  - RuntimeBackingSpec.facadeForwarders() builds a MODULE_FACADE forwarder's JVM descriptor with contextParams types leading, matching kotlinc's own real erasure order
  - ContextParameterAcceptanceTest -- real kotlinc -> real Kettle plugin -> real scalac -> real JVM EXECUTION proof for CTXREC-01, covering top-level (forwarded), class-member (non-forwarded), zero-own-parameter, and context+extension-receiver shapes, both implicit given and explicit using call sites, and a genuine negative control
  - 10-RESEARCH.md Open Question 1 CONFIRMED -- the predicted one-line descriptor change was sufficient, verified by execution not assumed
affects: [10-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "facadeForwarders' descriptor formula is contextParams + receiverParam + params, in that order -- the SAME order Scala3TreePickler.defDef() writes clauses in and the SAME order kotlinc's own real IrParameterKind erasure produces (Context, then ExtensionReceiver, then Regular), so no cross-checking table is needed between the pickler and the runtime-backing descriptor builder"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt

key-decisions:
  - "10-RESEARCH.md Open Question 1 is CONFIRMED, not falsified -- ContextParameterAcceptanceTest's implicit-given, explicit-using, and two-context-parameter tests all passed on the FIRST run on both Scala matrix legs (3.3.8 and 3.8.4) with zero NoSuchMethodError/AbstractMethodError. The 'Descriptor-mismatch diagnosis, mandatory' contingency in the plan's Task 2 action was never triggered; javap was not needed to diagnose anything."
  - "Task 3's extension-combination test asserts positive EXECUTION (box.described() returning \"box:5\"), not a refusal diagnostic -- 10-04-SUMMARY.md measured the context+extension-receiver combination is MAPPED, so the plan's own REFUSED-branch alternative (UnsupportedFeatureSkipAcceptanceTest's skip-with-warning idiom) does not apply here."

patterns-established:
  - "Pattern: when a forwarder-descriptor formula changes for a new parameter kind, prove it by actually emitting a forwarder and invoking it end to end (real kotlinc -> real plugin -> real scalac -> real JVM), not just by unit-testing the descriptor string in isolation -- the unit tests (Task 1) catch a formula regression cheaply, but only the acceptance test (Task 2/3) catches a formula that is right in Kotlin's IR model but wrong against kotlinc's REAL compiled .class file."

requirements-completed: []  # CTXREC-01 deliberately left [ ] Pending -- only 10-06 (this phase's closing plan) may tick it

# Metrics
duration: ~40min
completed: 2026-08-28
---

# Phase 10 Plan 05: Runtime-Backing Descriptor Fix and Real-Pipeline CTXREC-01 Execution Proof Summary

**`RuntimeBackingSpec.facadeForwarders()` now builds a MODULE_FACADE forwarder's JVM descriptor with `contextParams` types leading, and `ContextParameterAcceptanceTest` (8 tests, both Scala matrix legs) proves a real Kotlin `context(name: Type)` function EXECUTES from a real Scala 3 caller via both implicit `given` and explicit `using`, for top-level (forwarded), class-member (non-forwarded), zero-own-parameter, and context+extension-receiver shapes.**

## Performance

- **Duration:** ~40 min
- **Tasks:** 3 completed
- **Files modified:** 2 (1 main, 1 unit test); 1 file created (acceptance test)

## Accomplishments

- `RuntimeBackingSpec.facadeForwarders()`'s descriptor-building expression now prepends
  `def.contextParams.map { it.type }` ahead of `receiverParam`/`params`, matching 10-RESEARCH.md Pattern 1's
  measured kotlinc erasure order (Context, then ExtensionReceiver, then Regular) — a code comment records
  the measurement and points at `ContextParameterAcceptanceTest` as the executable proof if it's ever wrong.
- 5 new unit tests in `RuntimeBackingSpecTest` pin the descriptor formula with exact-string assertions: a
  single context parameter, two context parameters, the full context+receiver+regular combination, a
  no-context-parameters regression, and the existing `runCatching` safety contract (an unrepresentable
  context-parameter type makes the forwarder SKIPPED, not wrongly emitted).
- `ContextParameterAcceptanceTest` (8 tests) proves CTXREC-01 at this project's real-pipeline evidentiary
  bar: real Kotlin source, the real Kettle compiler plugin, real scalac, real JVM execution. Every Kotlin
  fixture function has an observable side effect (`Logger.seen`/`Logger2.seen` accumulation) so a
  signature-only pass is impossible; every assertion compares an exact string.
- Both Scala matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) pass `ContextParameterAcceptanceTest` on
  the first run with zero fixture changes needed between legs — no version-conditional test was required.
- Full five-module downstream gate (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`) passes on `-PscalaTestVersion=3.8.4`.

## Task Commits

1. **Task 1: facadeForwarders builds the descriptor with context parameters leading** - `74efe5b` (feat)
2. **Task 2: ContextParameterAcceptanceTest — real pipeline, top-level function, EXECUTED via given and via explicit using** - `8436e4d` (test)
3. **Task 3: Class-member and edge-shape coverage, plus the extension-combination verdict enforced** - `36dc205` (test)

**Plan metadata:** (this commit, pending)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `facadeForwarders`'s descriptor formula prepends `contextParams` types; a CTXREC-01 code comment records the measured erasure order
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - 5 new tests: single/two context params, context+receiver+regular, no-context-params regression, unrepresentable-context-param-type skip
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt` (new, 322 lines, 8 `@Test` methods) — the permanent CTXREC-01 acceptance test: implicit `given`, explicit `using`, a two-context-parameter clause, a negative control, class-member execution, the zero-own-parameter clause shape, and the context+extension-receiver combination

## 10-RESEARCH.md Open Question 1: CONFIRMED

**The prediction was correct — verified by execution, not assumed.** `RuntimeBackingSpec.facadeForwarders()`
needed exactly the one-line descriptor-building change 10-RESEARCH.md's Open Question 1 predicted:
`def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type) + def.params.map { it.type }`.
`ContextParameterAcceptanceTest`'s `greet`/`greetTwo` forwarder-execution tests (both the implicit-`given`
and the explicit-`using(l)` call shapes) passed on the FIRST run on both `-PscalaTestVersion=3.3.8` and
`=3.8.4` — no `NoSuchMethodError`, no `AbstractMethodError`. The plan's "Descriptor-mismatch diagnosis,
mandatory" contingency (compare `javap -p -s kettle/sample/CtxKt.class`'s real host descriptor against the
forwarder descriptor byte-for-byte) was never triggered, because no mismatch occurred. There is no second
measured descriptor to record — the single measured Kotlin-side descriptor
(`(Lkettle/sample/Logger;Ljava/lang/String;)Ljava/lang/String;` for `greet`) and the forwarder's own built
descriptor were identical from the start.

## Acceptance Test Class (for 10-06's FEATURE-PARITY.md citation)

`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt`, 8 tests, both
Scala matrix legs green:

| Test | What it proves | Executed value |
|------|-----------------|-----------------|
| `the fixture compiles through the real Kettle plugin with zero Kettle warnings` | Clean compile, real facade `.tasty` filename measured | `kettle/sample/Ctx$package.tasty` present in `out.files` |
| `a top-level context-parameter function executes with the context supplied by an implicit given` | Top-level, forwarded, implicit `given` | `"LOG:greeting bob\|hello bob"` |
| `the same context-parameter function executes with an explicit using application` | Top-level, forwarded, explicit `using` | `"LOG:greeting bob\|hello bob"` |
| `a function with two context parameters executes with both context parameters supplied by given` | Multi-context-parameter clause | `"LOG:X\|hi bob"` |
| `a negative control -- removing the given from scope genuinely fails to compile` | Genuine negative control | compile fails, diagnostic names `Logger` |
| `a Kotlin class-member context-parameter function executes from Scala 3 with the context supplied by given` | Class-member, NOT forwarded (kotlinc's own real method) | `"LOG:h7\|id-7"` |
| `a zero-own-parameter contextual function executes with the context supplied by given` | `[PARAM(GIVEN), EMPTYCLAUSE]` clause shape | `"LOG:bare\|bare"` |
| `a contextual extension function -- the context+extension-receiver combination -- executes correctly, MAPPED per 10-04's verdict` | Context + extension-receiver combination, MAPPED not refused | `"LOG:d\|box:5"` |

## Context + Extension-Receiver Combination

**Executes correctly — MAPPED, per 10-04's measured verdict.** 10-04-SUMMARY.md measured
`EXTENSION_WITH_USING_IS_REPRODUCIBLE == true` (10-02) and confirmed the mapper adds zero refusal logic for
this combination. This plan's own Task 3 test 3 is therefore the positive execution proof the plan's
"if MAPPED" branch calls for: a real Kotlin `context(logger: Logger2) fun Box.described(): String`, forwarded
through Kettle's real MODULE_FACADE runtime backing (Task 1's descriptor change covers this shape too — the
descriptor formula prepends `contextParams`, then `receiverParam`, then `params`), called from a Scala 3
consumer as `box.described()` with `given Logger2` in scope, executing and returning exactly `"LOG:d|box:5"`.
There is no refusal diagnostic text to record, because this combination is never refused — consistent with
10-04-SUMMARY.md's own note that "10-05's acceptance test does not need to assert against a
context+extension-receiver refusal diagnostic text."

## Fixture Simplification

None needed. `CTX_MEMBER_FIXTURE`'s `Logger2.log` uses the direct `seen.append(message)` form (the plan's
own "if the `logger2Append` indirection turns out unnecessary... simplify to the direct form" fallback) —
the direct form compiled and executed cleanly on the first run, so the indirection was never added.

## Decisions Made

- Reused `FunctionTypeAcceptanceTest`/`ExtensionRuntimeRoundTripTest`'s exact harness idiom
  (`KettleEmittedClasspath.from` -> `ScalaOracle.compile` -> `ScalaOracle.invokeObjectMethod`) verbatim, with
  a single shared `run(tmp, out, name, source)` helper reused across all 7 execution tests (Task 2's `fixture`
  output and Task 3's `memberFixture` output both flow through the same helper).
- The negative-control test compiles without `-Werror` (an error, not a warning, is expected there) — the
  same established idiom `ExtensionRuntimeRoundTripTest`'s own negative control uses.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in the plan's own draft assertion] The real file-facade `.tasty` filename is `Ctx$package.tasty`, not `CtxKt.tasty`**
- **Found during:** Task 2, first run of `the fixture compiles through the real Kettle plugin with zero Kettle warnings`
- **Issue:** The plan's own action text said to "assert against `out.files` and fix the expected name to
  whatever is measured" — the draft placeholder (`CtxKt.tasty`) was the KOTLIN-side real-class-file name
  (`greet`/`greetTwo`/`noOwnParams`'s actual JVM host), not the Kettle-emitted Scala-facing facade unit's own
  `.tasty` name, which is the synthetic `$package` module object's unit (`kettle/sample/Ctx$package.tasty`).
- **Fix:** Measured the real `out.files` list and corrected the assertion to
  `kettle/sample/Ctx$package.tasty`, with a comment explaining the distinction between the two host names.
- **Files modified:** `ContextParameterAcceptanceTest.kt`
- **Verification:** Test passes on both matrix legs.
- **Committed in:** `8436e4d` (Task 2 commit; the plan itself explicitly anticipated and pre-authorized this
  correction, so it is not a deviation from the plan's intent, only from its draft placeholder text).

---

**Total deviations:** 1 auto-fixed (a plan-anticipated, explicitly pre-authorized placeholder correction).
**Impact on plan:** No scope creep; the plan's own text instructed exactly this correction.

## Issues Encountered

None beyond the auto-fixed issue above. No `NoSuchMethodError`/`AbstractMethodError` occurred at any point,
so the plan's mandatory `javap` descriptor-mismatch diagnosis procedure was never invoked.

## User Setup Required

None — no external service configuration required.

## Requirements Bookkeeping

`CTXREC-01` deliberately remains `[ ]` Pending in `.planning/REQUIREMENTS.md` after this plan — verified:
`grep -n "\[ \]\|\[x\]" .planning/REQUIREMENTS.md | grep -i CTXREC` returns nothing (no checkbox marker
currently attached to CTXREC-01 anywhere in the file, matching 10-03/10-04's own verified state), and no line
in this plan's three task commits touches `.planning/REQUIREMENTS.md`. Only 10-06, the phase's closing plan,
may tick it.

## Next Phase Readiness

- 10-06 can cite `ContextParameterAcceptanceTest` (8 tests, both matrix legs) directly in `FEATURE-PARITY.md`
  when flipping CTXREC-01's row(s) from "Deferred (v2+)" to "Complete" — the table above gives the exact
  test names and executed values to cite.
- 10-RESEARCH.md Open Question 1 is now CLOSED: CONFIRMED, not falsified. No further `RuntimeBackingSpec`
  changes are anticipated for CTXREC-01's positive path.
- No refusal-diagnostic text needs documenting for the context+extension-receiver combination in
  `FEATURE-PARITY.md` — it executes correctly, per both 10-04's mapping verdict and this plan's own
  execution proof.
- `CTXREC-01` remains `[ ]` Pending in `REQUIREMENTS.md` — only 10-06 may close it.
- Zero blockers carried forward.

---
*Phase: 10-context-receivers-mirror-support*
*Completed: 2026-08-28*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt
- FOUND: .planning/phases/10-context-receivers-mirror-support/10-05-SUMMARY.md
- FOUND commit: 74efe5b (Task 1)
- FOUND commit: 8436e4d (Task 2)
- FOUND commit: 36dc205 (Task 3)
