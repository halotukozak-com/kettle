---
phase: 13-inner-classes
plan: 01
subsystem: kotlin-ir-extraction
tags: [kotlin-ir, tasty, javap-equivalent, asm, ground-truth, inner-class, dispatch-receiver]

# Dependency graph
requires:
  - phase: 12-type-aliases-interface-delegation
    provides: the "measured, not assumed" ground-truth-then-verdict plan pattern (12-DELEGATION-PROBE.md),
      and IrModuleExtractor's extractor-can't-refuse / mapper-refuses-with-propagated-reason precedent
provides:
  - "InnerClassIrProbeTest: real kotlinc 2.4.0 JVM+IR measurement of a Kotlin `inner class`'s outer-first
    constructor descriptor, `this$0` field name, the pre-lowering `DispatchReceiver` parameter, and today's
    silent extraction drop"
  - "InnerClassGroundTruthTest: real scalac's own native `class Outer { class Inner }` TASTY shape as a
    comparison reference (both legs)"
  - "13-INNER-VERDICT.md: `inner option: B` machine-readable verdict, six-row decision table, and the exact
    files/constants/detection-mechanism 13-02 must use"
affects: [13-02-implementation-or-refusal, 13-03-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Two-file ground-truth split across modules when one module's test source set lacks kotlin-compiler/asm
      (mirrors Phase 12's InterfaceDelegationProbeTest/TypeAliasGroundTruthTest split)"
    - "Measure IR state synchronously inside the onIrModule callback, never from a captured IrModuleFragment
      reference read after compile() returns (post-lowering trap, documented in the verdict)"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassGroundTruthTest.kt
    - .planning/phases/13-inner-classes/13-INNER-VERDICT.md
  modified: []

key-decisions:
  - "inner option: B -- all six decision-table rows measured yes against real kotlinc 2.4.0 and scala3-compiler_3"
  - "outer param name basis: synthesized -- the DispatchReceiver parameter's IR name is the compiler-internal
    synthetic <this>, not a legal Scala identifier"
  - "Generic-outer refusal detection mechanism for 13-02: (irClass.parent as? IrClass)?.typeParameters?.isNotEmpty(),
    since GInner's own typeParameters (only [\"Q\"]) never exposes the captured outer type parameter P"

patterns-established:
  - "Ground-truth IR reads must happen inside the onIrModule callback, not after compile() returns (a captured
    IrModuleFragment reference is mutated in place by later JVM-backend lowering, e.g. InnerClassesLowering)"

requirements-completed: []

# Metrics
duration: ~70min
completed: 2026-09-02
---

# Phase 13 Plan 01: Inner Class Ground Truth Summary

**Measured the real kotlinc 2.4.0 JVM/IR shape and real scalac's native shape for a Kotlin `inner class`, and wrote a machine-readable `inner option: B` verdict — the outer instance is reachable as exactly one pre-lowering `IrParameterKind.DispatchReceiver` constructor parameter, so folding it into `primaryConstructorParams` is confirmed cheap.**

## Performance

- **Duration:** ~70 min
- **Started:** 2026-09-02T19:15:00Z (approx)
- **Completed:** 2026-09-02T20:25:05Z
- **Tasks:** 3
- **Files modified:** 3 (all created, zero production files touched)

## Accomplishments

- `InnerClassIrProbeTest` (9 tests, green) measured, from real kotlinc 2.4.0 ASM read-back and extracted-model
  inspection: `Outer$Inner.<init>` = `(Lkettle/sample/Outer;I)V` (outer FIRST), the `$outer` field is named
  `this$0`, `Solo$Bare.<init>` = `(Lkettle/sample/Solo;)V` (clean outer-only isolation), the static-nested
  control `Holder$Plain.<init>` = `(I)V` (no outer at all), `GOuter$GInner.<init>` =
  `(Lkettle/sample/GOuter;Ljava/lang/Object;)V`, and pinned TODAY's silent drop:
  `Inner.primaryConstructorParams == ["n"]` (outer absent, no diagnostic anywhere).
- `InnerClassGroundTruthTest` (4 tests, green on both legs) dumped real scalac's own native
  `class Outer { class Inner }`: `Inner`'s `TYPEDEF` sits inside `Outer`'s own `TEMPLATE` (not a companion
  member), `Inner`'s `<init>` carries NO outer parameter at all (the outer is a PREFIX, not an argument — the
  exact opposite of Kotlin's shape), the native shape does not reuse the frozen companion-hosted
  `TYPEDEF/VALDEF/TYPEDEF` triple, and native construction through the outer prefix executes to `"L:5"`.
- `13-INNER-VERDICT.md` records `inner option: B` (every decision-table row measured `yes`) and
  `outer param name basis: synthesized`, plus the exact files/constants (`isInner`, `OUTER_BASE_NAME`) and
  the concrete generic-outer-refusal detection mechanism 13-02 must implement.
- **A genuine measurement pitfall was found and corrected before it could poison the verdict**: reading the
  `IrModuleFragment` captured via `onIrModule` *after* `KettleCompilation.compile()` returns shows a
  POST-lowering tree (`this$0` already rewritten to a `Regular`-kind parameter by `InnerClassesLowering`,
  which runs after `IrGenerationExtension.generate()` returns but before `.class` files are written). Reading
  synchronously *inside* the `onIrModule` callback (the same vantage point `IrModuleExtractor` itself runs
  from) shows the correct pre-lowering shape: exactly one `<this>:DispatchReceiver` parameter, confirming
  `13-RESEARCH.md` §2's original hypothesis was right all along. This is documented as its own section in the
  verdict so 13-02 (or any future re-measurement) does not fall into the same trap.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure the Kotlin `inner class` JVM + IR shape, and pin today's silent drop** - `8ac2ffd` (test)
2. **Task 2: Dump real scalac's own native inner-class shape as a comparison reference** - `1157a18` (test)
3. **Task 3: Write the Option-B-vs-safe-refusal verdict, then run the plan gate** - `f0fbfe9` (docs)

**Plan metadata:** (this commit, following SUMMARY.md/STATE.md/ROADMAP.md updates)

_Note: no TDD tasks in this plan — every task is measurement-only, no red/green cycle._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` - 9 tests measuring
  Kotlin's real JVM bytecode and pre-lowering IR shape for `inner class`, and pinning today's silent
  extraction drop
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassGroundTruthTest.kt` - 4 tests dumping
  real scalac's own native inner-class TASTY shape as a comparison reference, both legs
- `.planning/phases/13-inner-classes/13-INNER-VERDICT.md` - the `inner option: B` verdict, six-row decision
  table, measured-facts tables, and consequences for 13-02/13-03

## Decisions Made

- **`inner option: B`.** All six decision-table rows measured `yes`: outer-first `Outer$Inner` descriptor,
  clean `Solo$Bare` isolation, exactly one reachable `DispatchReceiver` parameter (pre-lowering) with a
  resolved non-generic outer type for the monomorphic fixture, a JVM- and extraction-level-distinguishable
  static-nested control, and no `SELECTtpt` dependency for Option B's design.
- **`outer param name basis: synthesized`.** The `DispatchReceiver` parameter's IR name is `<this>` (measured,
  same synthetic `ExtensionReceiverIrProbeTest` found for the sibling parameter kind) — 13-02 must synthesize
  a name via a new `OUTER_BASE_NAME` sibling constant to `RECEIVER_BASE_NAME`, never reuse the raw IR name.
- **Generic-outer refusal detection mechanism, corrected from `13-RESEARCH.md`'s framing.** `GInner.typeParameters`
  is always just `["Q"]` — the captured outer type parameter `P` is never visible there. The actual signal is
  whether the OUTER class itself is generic: `(irClass.parent as? IrClass)?.typeParameters?.isNotEmpty()`.
  Measured directly: `GInner`'s `DispatchReceiver` type is `GOuter<P>`, an `IrSimpleType` carrying one type
  argument referencing `GOuter`'s own `IrTypeParameterSymbol` `P` — a symbol `GInner`'s own `KClassDecl
  .typeParameters` never declares, which is exactly why a naive fold would produce a dangling
  `KTypeRef.typeParameter("P")` reference if not refused first.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Missing `org.jetbrains.kotlin.ir.util.primaryConstructor` import during scratch verification**
- **Found during:** ad hoc IR verification for the verdict's decision table (throwaway scratch probe, not a
  plan deliverable)
- **Issue:** `IrClass.primaryConstructor` is an extension function, not a member; omitting the import produces
  "Unresolved reference" compile errors
- **Fix:** added the import, matching `IrModuleExtractor.kt`'s own import list
- **Files modified:** none (the scratch probe file was deleted before the plan gate ran; it was never a
  tracked deliverable)
- **Commit:** not applicable (never committed)

None of the plan's 3 named deliverable files required any fix-up after their first green run — all 9 + 4
tests passed on the first execution against real kotlinc/scalac.

---

**Total deviations:** 1 auto-fixed (Rule 3, scratch-verification-only, never touched a committed file)
**Impact on plan:** None on the plan's actual deliverables. A throwaway, uncommitted scratch test file was
used to fill in decision-table rows 3-6 with genuine IR-level measurements (beyond what the two named test
files' `@Test` methods directly assert) and was deleted before the plan gate ran — confirmed by the scope
guard (`git status --porcelain -- kettle-compiler-plugin kettle-tasty-emitter kettle-model kettle-mapper`
showing 0 uncommitted files after Task 3, since Tasks 1/2's files were already committed atomically).

## Issues Encountered

**A genuine measurement pitfall, found and corrected before it reached the verdict.** While filling in
decision-table row 3 (whether the outer parameter is reachable as a `DispatchReceiver`-kind
`IrValueParameter`), a first attempt read the `IrModuleFragment` captured via `onIrModule` *after*
`KettleCompilation.compile()` returned, and measured `this$0:Regular` instead of the expected
`<this>:DispatchReceiver` — appearing to falsify the row. Investigation traced this to
`KettleIrGenerationExtension.generate()`'s own KDoc ("BEFORE any JVM lowering"): the captured
`IrModuleFragment` reference is a *mutable* object, and a later stage of the same `kctfork` compilation
(`InnerClassesLowering`, part of JVM backend lowering, running after `generate()` returns but before `.class`
files are written) mutates it in place — adding the `this$0` field and rewriting the constructor to accept it
as an ordinary `Regular` parameter. Reading the object again after `compile()` fully returns therefore sees
POST-lowering IR, not the PRE-lowering IR `IrModuleExtractor` itself extracts from. Re-measuring synchronously
*inside* the `onIrModule` callback (the correct vantage point) confirmed the original hypothesis: exactly one
`<this>:DispatchReceiver` parameter, correctly typed. This is now documented as its own section in
`13-INNER-VERDICT.md` ("A measurement trap found and avoided") so no future re-measurement repeats it.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

13-02 (implementation-or-refusal) can proceed directly from `13-INNER-VERDICT.md` with no re-measurement:
implement Option B by adding `KClassDecl.isInner`, reading `irClass.primaryConstructor?.parameters
?.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }` in `IrModuleExtractor.extractClass` (read
synchronously within the extractor's own normal call path — no lowering-timing risk there, that risk is
purely a test-harness pitfall), prepending a synthesized `OUTER_BASE_NAME`-based `KValueParam`, and refusing
via `(irClass.parent as? IrClass)?.typeParameters?.isNotEmpty()` for the captured-generic-outer sub-case. No
blockers. `InnerClassIrProbeTest`'s "TODAY the extractor silently drops the outer parameter" test is expected
to go red under 13-02's change — this is the deliberate bug fix, documented plainly in that test's own KDoc so
13-02's executor does not mistake it for a regression.

---
*Phase: 13-inner-classes*
*Completed: 2026-09-02*

## Self-Check: PASSED
