---
phase: 51-suspend-abi-construction-base-mapping
plan: 04
subsystem: kettle-compiler-plugin
tags: [suspend, coroutines, end-to-end, acceptance-test, gate-evidence, closing]

# Dependency graph
requires:
  - phase: 51-01
    provides: "Scala3DefDef.isSuspend/trailingUsingParam, Scala3TreePickler's orTypePicked/trailing-using-clause DEFDEF assembly, VarargOverloadDisambiguation.descriptorsOf's suspend-aware Object-return+trailing-Continuation descriptor computation"
  - phase: 51-02
    provides: "KotlinToScala3Mapper.KFunctionDecl.map gates isSuspend/trailingUsingParam Scala3DefDef construction, UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING refusal"
  - phase: 51-03
    provides: "RuntimeBackingKind.SUSPEND_FORWARD, RuntimeBackingSpec.suspendForwarders, SuspendRuntimeBacking.verify"
  - phase: 50
    provides: "kettle-runtime's real dev.kettle.runtime.FutureContinuation.callSuspend adapter, the CPS driver this plan's own consumer sources call directly"
provides:
  - "SuspendAbiConstructionAcceptanceTest -- real kotlinc -> Kettle plugin -> real scalac -> real JVM proof for SC3 and all three SC4 scenarios"
  - "UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING -- a new, named, located refusal for suspend + @JvmInline value class compounding (SC4 scenario 3, a genuine measured gap)"
  - "51-GATE-EVIDENCE.md -- per-SC verdicts (SC1-SC4), each backed by real, quoted evidence"
  - "SUSPEND-02 Validated in REQUIREMENTS.md; Phase 51 Complete in ROADMAP.md"
affects: [52-suspend-extension-functions]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "An arity-0 suspend function's own empty ordinary-params clause still needs an explicit () before the trailing (using c) clause at a real Scala call site -- answer(using c) alone genuinely fails real scalac"
    - "A suspend function's own leading context using-clause and trailing suspend using-clause compose with zero special-casing on the same DEFDEF -- resolved independently by real scalac's own implicit-clause application rules"
    - "SuspendRuntimeBacking.verify (51-03) performs an EXACT host-name/descriptor lookup only, never consulting hostNameResolution/KOTLIN_VALUE_CLASS_MANGLED the way the ordinary-forwarder path does -- a value-class-mangled suspend host is refused at the MAPPER level instead of taught to the verify step"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt
    - .planning/phases/51-suspend-abi-construction-base-mapping/51-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "SC4 scenario 3 (suspend + value-class-parameter) was measured FIRST with no refusal, per the plan's own explicit instruction: a real fixture (suspend fun addMeter(m: Meters): Meters) compiled with zero Kettle warnings but its runtime-backing forwarder was silently SKIPPED (a real, located 'kettle: suspend forwarder ... declares no such member' diagnostic) because SuspendRuntimeBacking.verify's EXACT host-name lookup cannot resolve kotlinc's own value-class-mangled host method name. This is a genuine, measured, suspend-value-class-specific failure -- not hypothesized -- so ONE new, named refusal (SUSPEND_VALUE_CLASS_COMPOUNDING) was added, mirroring SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING's own precedent exactly, rather than shipping a signature with no working forwarder behind it."
  - "The plan's own <interfaces> block illustration (answer(using c)) was a real, measured miss for an arity-0 suspend function -- the correct, measured call shape is answer()(using c) (an explicit empty ordinary-params application before the trailing using clause). Fixed during Task 1 before committing."
  - "Suspend + context-param (SC4 scenario 2) needed zero new code to prove -- 51-01's leading contextClause/contextSplitClause and trailing trailingSplitClause/trailingUsingClause machinery interoperate on the same DEFDEF with zero collision, confirmed by real JVM execution on the very first attempt."

requirements-completed: [SUSPEND-02]

# Metrics
duration: 33min (task-commit span; wall-clock longer due to two full-module gate re-runs, one ~9min cache-assisted, the closing --rerun-tasks one ~10min genuinely clean)
completed: 2026-09-24
---

# Phase 51 Plan 04: Suspend ABI Construction — Base Mapping (CLOSING) Summary

**Real kotlinc → Kettle plugin → real scalac → real JVM execution proof for SC3 (`suspend fun answer(): Int` returns 42) and all three SC4 compounding scenarios via `kettle-runtime`'s own `FutureContinuation.callSuspend` adapter — 2 of 3 scenarios proven correct, 1 of 3 (suspend + value-class-parameter) measured and explicitly, newly refused (`SUSPEND_VALUE_CLASS_COMPOUNDING`) — closing Phase 51, SUSPEND-02 Validated.**

## Performance

- **Duration:** ~33 min (task-commit span)
- **Started:** 2026-09-24T14:11:32+02:00 (immediately after 51-03's own close)
- **Completed:** 2026-09-24T14:44:29+02:00
- **Tasks:** 3
- **Files modified:** 6 (2 main, 1 build config, 3 planning bookkeeping) + 2 new (1 test, 1 gate evidence)

## Accomplishments

- **Task 1 (SC3 + SC4 scenario 2):** `SuspendAbiConstructionAcceptanceTest` proves, on a real JVM, that
  `suspend fun answer(): Int` returns `42`, `suspend fun greetString(): String` returns `"hi"` (the
  primitive-vs-reference-return differential SC3's own forced-boxing regression class needs), `suspend fun
  triple(x: Int): Int` composes correctly with a non-empty ordinary param clause, and `context(logger: Logger)
  suspend fun greetSuspend(name: String): String` (a leading context clause PLUS the trailing suspend
  continuation on the SAME function) composes and executes correctly, returning `"hello bob"` — SC4 scenario 2
  proven on the first real measurement, zero new code needed. Measured (not assumed): an arity-0 suspend
  function's own empty ordinary-params clause needs an explicit `()` before `(using c)` — `answer(using c)`
  alone genuinely fails real scalac.
- **Task 2 (SC4 scenarios 1 and 3):** Confirmed 51-02's mapper-unit-level `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`
  refusal genuinely reaches a real end-to-end compile (a located `Kettle:` warning naming `greetDefault`, and
  the function is simply ABSENT from the derived facade — a real consumer import fails to resolve, never a
  `NoSuchMethodError`). Measured `suspend fun addMeter(m: Meters): Meters` (`@JvmInline value class`) with NO
  refusal first, per the plan's own explicit instruction — found a genuine, real, suspend-value-class-specific
  failure (a silently SKIPPED runtime-backing forwarder, `SuspendRuntimeBacking.verify`'s EXACT host-name
  lookup unable to resolve kotlinc's own mangled method name), and added ONE new, named refusal
  (`UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING`) mirroring the default-argument precedent exactly.
- **Task 3 (CLOSING):** Ran the full dependency-scoped gate genuinely clean (`--rerun-tasks`, 28/28 tasks
  executed, not cache-reused): `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`
  all green (139/262/522/478 tests, 0 failures/errors/skipped). Wrote `51-GATE-EVIDENCE.md` with all four SC
  verdicts, a frozen-boundary scope proof, and three new findings. Hand-edited `REQUIREMENTS.md` (SUSPEND-02
  ticked `[x]`/Validated), `ROADMAP.md` (Phase 51 plan checkboxes ticked, Progress row `4/4 Complete
  2026-09-24`), and `STATE.md` (new status paragraph, `milestone_name` updated, NEXT STEP → `/gsd:plan-phase
  52`) — no `gsd-tools` state/roadmap/requirements-mutating subcommand invoked anywhere.

## Task Commits

Each task was committed atomically:

1. **Task 1: SC3 primitive-return + SC4 suspend+context-param, real JVM execution** - `45e67035` (test)
2. **Task 2: SC4 remaining two scenarios -- suspend+default-arg end-to-end confirmation, suspend+value-class measurement** - `3c668421` (feat, TDD RED→GREEN — RED was the pre-existing-code measurement itself, not a written failing assertion)
3. **Task 3: CLOSING -- full gate, SC1-4 verdicts, SUSPEND-02 bookkeeping** - `184b6fbb` (docs)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt` - 6 real end-to-end tests: SC3's primitive/reference/non-zero-arity shapes, and all three SC4 compounding scenarios
- `kettle-compiler-plugin/build.gradle.kts` - `testImplementation(project(":kettle-runtime"))`, the first `kettle-compiler-plugin` test needing `kettle-runtime` on a CONSUMER's classpath
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - new `isSuspend && valueClassMangledHost` refusal, positioned immediately after the pre-existing suspend+default-argument refusal
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` - new `UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING` entry (SUSPEND-02)
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-GATE-EVIDENCE.md` - per-SC verdicts, frozen-boundary scope proof, new findings, bookkeeping call
- `.planning/REQUIREMENTS.md` - SUSPEND-02 ticked `[x]`/Validated, traceability row, coverage 4/8
- `.planning/ROADMAP.md` - Phase 51 plan-list checkboxes ticked, Progress row `4/4 Complete`, execution-order prose
- `.planning/STATE.md` - new status paragraph, `milestone_name` updated

## Decisions Made

- SC4 scenario 3's refusal was added ONLY after real measurement confirmed a genuine failure (never speculative) — see key-decisions above for the full reasoning.
- The plan's own `<interfaces>` block illustration for the arity-0 call shape was corrected during Task 1 based on real measurement (`answer()(using c)`, not `answer(using c)`).
- No architectural changes; no library/framework choices made.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's own arity-0 call-shape illustration (`answer(using c)`) failed real scalac**
- **Found during:** Task 1, first run of `PrimitiveReturn`/`ReferenceReturn`
- **Issue:** `answer(using c)` alone produced a real "Missing arguments for method answer" scalac error — an arity-0 suspend function's own empty ordinary-params clause is not implicitly skippable the way a leading `using` clause is; it needs an explicit `()` first.
- **Fix:** Changed the call site to `answer()(using c)` / `greetString()(using c)`.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt`
- **Verification:** Both tests green afterward
- **Committed in:** `45e67035` (Task 1, fixed before commit)

**2. [Rule 3 - Blocking] `KettleEmittedClasspath.from`'s own `check(attribution.total > 0)` threw when a refusal fixture's ONLY declaration was the refused one**
- **Found during:** Task 2, first run of the default-argument and value-class fixtures
- **Issue:** A fixture containing only `greetDefault`/`addMeter` (both eventually refused) produced zero TASTY at all, tripping `KettleEmittedClasspath.finish`'s own `IllegalStateException` guard before the test's own assertions ever ran.
- **Fix:** Added one additional, unrelated, always-representable function to each refusal fixture (`otherDefaultFixtureFunction`/`otherValueClassFixtureFunction`) so the module still compiles and emits TASTY for its other declarations — matching the project's own established "the module still maps every other declaration" behavior (`SuspendMappingTest`'s own precedent).
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt`
- **Verification:** Both fixtures compile and both tests pass
- **Committed in:** `3c668421` (Task 2, fixed before commit)

### Rule 4 — Architectural change made (user-authorized by the plan itself)

**1. New `UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING` refusal**
- This is a new named category, structurally identical to the pre-existing `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`/`VALUE_CLASS` refusal precedents already in the codebase — not a new mechanism, and explicitly pre-authorized by this plan's own `<action>` text ("add ONE new, named, located refusal ... mirroring 51-02's own `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` precedent exactly ... SC4 explicitly permits this outcome"). No separate user confirmation was sought, per the plan's own explicit authorization.

---

**Total deviations:** 2 auto-fixed (both found and fixed within their own task, before commit) + 1 pre-authorized new refusal (per the plan's own explicit SC4 sanction).
**Impact on plan:** None on scope; all three tasks' `<behavior>`/`<acceptance_criteria>` sections are satisfied exactly as written, including the plan's own explicit "measure first, only refuse if genuinely failing" discipline for SC4 scenario 3.

## Issues Encountered

None beyond the two auto-fixed issues and the one pre-authorized new refusal documented above.

## User Setup Required

None — no external service configuration required.

## Disclosed, external, unrelated interference

A live IntelliJ Scala-compile-server process was observed mid-session lightly reformatting/modifying several
`kettle-runtime` test files (`CoroutineSuspendedIdentityTest.kt`, `DoubleResumeWithTest.kt`,
`FutureContinuationOutcomesTest.kt`, `support/RuntimeTestSupport.kt`) — the same phenomenon
`50-GATE-EVIDENCE.md` already documented for `CoroutineSuspended.scala`. These diffs were left untouched,
unstaged, and not committed by this plan's own work. Separately, a real, independently-authored commit
(`3dc433cd test(kettle-runtime): use classOf<T>()/primitiveClassOf<T>() instead of ::class.java`, same git
author, `Co-Authored-By: Claude Sonnet 5`) landed on `master` between this plan's Task 2 and Task 3 commits —
a genuine concurrent session touching `kettle-runtime` test files only, zero overlap with this plan's own
file set, zero impact on this plan's own commits or gate results.

## Next Phase Readiness

- Phase 51 is FULLY CLOSED: all four plans (51-01..04) complete, all four ROADMAP success criteria measured
  `PASS`, SUSPEND-02 Validated in `.planning/REQUIREMENTS.md`, Phase 51 marked `Complete` in
  `.planning/ROADMAP.md`.
- This closes the PHASE, not the milestone: v1.7 has seven phases (49-55); four remain unstarted (52, 53, 54,
  55). No milestone-completion tooling was run, and v1.7 is not declared shipped anywhere.
- Phase 52 (Suspend Extension Functions, SUSPEND-03) can now build directly on this phase's own proven
  trailing-`using`-clause/`SUSPEND_FORWARD` mechanism, composing it with the already-shipped
  receiver-as-leading-parameter mechanism (EXT-01/02) — per `51-CONTEXT.md`'s own deferred-ideas note.
- No blockers.

---
*Phase: 51-suspend-abi-construction-base-mapping*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 8 referenced files and all 3 referenced commit hashes (`45e67035`, `3c668421`, `184b6fbb`) verified present.
