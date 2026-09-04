---
phase: 14-default-argument-values-full
plan: 01
subsystem: testing
tags: [ground-truth, kotlin-jvm-abi, asm, tasty, default-arguments, constructor, defarg, measurement-only]

# Dependency graph
requires:
  - phase: 13-inner-classes
    provides: the two-file ground-truth split idiom (probe in kettle-compiler-plugin, TASTY dump in
      kettle-tasty-emitter) and the machine-readable-verdict-note pattern (13-INNER-VERDICT.md)
provides:
  - "ConstructorDefaultGroundTruthTest: real kotlinc 2.4.0 <init> JVM ABI for a defaulted primary /
    secondary / data-class / non-trailing constructor; no static <init>$default; the marker+mask
    convention proven by real reflective execution (area()==15); today's primary-ctor hasDefault
    extraction pin; today's secondary-ctor structural-absence pin; today's two consumer gaps
    (new Sized(3) and Point(1,2).copy(x = 10) both fail to compile)"
  - "AuxConstructorGroundTruthTest: real-scalac auxiliary-constructor TASTY signature frozen and shown
    byte-identical (modulo name + return type) to an ordinary method's; the native copy default
    mechanism is the bare HASDEFAULT flag (no copy$default$N getter); both matrix legs; executes to 25"
  - "14-DEFARG-VERDICT.md: ctor default abi: marker-mask / aux ctor route: methods-list /
    secondary ctor scope: refuse — each derived from a filled-in decision table, plus the three locked
    implementation design decisions and per-plan file lists for 14-02/03/04/05"
affects: [14-02-defarg-02, 14-03-defarg-01, 14-04-defarg-03, 14-05-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Signature-only DEFDEF tag comparison (leading clause nodes + return-type node + trailing flags,
      body excluded) as the right granularity for 'can this ride Scala3TreePickler.defDef()' questions —
      Kettle never pickles method bodies, so a body-level delta is not a pickler-route blocker"
    - "Ground-truth test-class descriptor constants frozen from a real kotlinc/scalac run on first green,
      never guessed and asserted"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt
    - .planning/phases/14-default-argument-values-full/14-DEFARG-VERDICT.md
  modified: []

key-decisions:
  - "ctor default abi: marker-mask — Sized's <init> set is {(II)V, (IIILDefaultConstructorMarker;)V},
    no static <init>$default exists, and reflective construction with a garbage dummy + set mask bit
    yields the real Kotlin default (area()==15). All three Table A rows measured yes."
  - "aux ctor route: methods-list — a native aux <init> is a second DEFDEF in the same TEMPLATE member
    list as ordinary methods; AUX_MATCHES_ORDINARY_DEFDEF is true (signature identical modulo name +
    return type); the only deltas map to Scala3DefDef fields (name, returnType) with no new modifier
    byte (aux <init> carries NO STABLE) and no new name-table tag. 14-04 appends a
    Scala3DefDef(name=\"<init>\") to cls.methods and Scala3TreePickler.kt stays byte-identical."
  - "secondary ctor scope: refuse — a Kotlin secondary constructor is entirely invisible to Kettle today
    (no KClassDecl field, no IrConstructor read); supporting default-omission would require representing
    and emitting the secondary constructor at all, far beyond the rule's one-field + one-read
    confinement. Primary-ctor default omission ships fully (not optional); the secondary case gets a
    located UnsupportedConstruct.DEFAULT_ARGUMENT diagnostic — the INNER-01 / Phase 13 precedent."

patterns-established:
  - "When measuring whether a construct can ride an existing generic pickler writer, compare the
    SIGNATURE-level tag sequence (params + return type + flags), not the full subtree — Kettle emits
    body-less DEFDEFs, so body differences are irrelevant to the routing decision"

requirements-completed: []

# Metrics
duration: ~90min
completed: 2026-09-03
---

# Phase 14 Plan 01: Default-Argument Ground Truth Summary

**Measured kotlinc 2.4.0's real constructor-default JVM ABI (a marker+mask second `<init>`, never a static `<init>$default`, proven by reflective execution) and real scalac's auxiliary-constructor TASTY signature (byte-identical to an ordinary method's modulo name + return type), and wrote the three-line verdict: `ctor default abi: marker-mask`, `aux ctor route: methods-list`, `secondary ctor scope: refuse`.**

## Performance

- **Duration:** ~90 min
- **Started:** 2026-09-03 (approx 16:30Z)
- **Completed:** 2026-09-03
- **Tasks:** 3
- **Files modified:** 3 (all created; ZERO production files touched)

## Accomplishments

- `ConstructorDefaultGroundTruthTest` (10 tests, green) froze, from real kotlinc 2.4.0 ASM read-back:
  every `<init>` descriptor for `Sized` (defaulted primary), `Labeled` (defaulted secondary), `Point`
  (defaulted data class), `Middle` (non-trailing default) — verbatim in the verdict; the absence of any
  static `<init>$default`; the `kotlin.jvm.internal.DefaultConstructorMarker` FQN; the `1 shl i`
  mask-bit convention; and — the load-bearing test — a REAL reflective construction of `Sized`'s
  marker+mask `<init>` with `(w=3, h=999 garbage, mask=2, marker=null)` producing `area() == 15` (the
  real default `5`, dummy ignored). It also pins today's extraction reality (`Sized`
  `primaryConstructorParams` = `[("w", false), ("h", true)]`; `Labeled` extracts only the primary,
  `KClassDecl` has no `secondaryConstructors` field) and today's two consumer gaps (`new Sized(3)` →
  `[E171] missing argument for parameter h`; `Point(1,2).copy(x = 10)` → `[E171] missing argument for
  parameter y`), both with their full-arity forms compiling and executing to `12`.
- `AuxConstructorGroundTruthTest` (6 tests, green on BOTH legs) dumped real scalac's own
  `class Aux { def this(w) = this(w, 5) }`: two `<init>` DEFDEFs as direct `TEMPLATE` children in the
  same member list as `widen`/`area`; `AUX_CONSTRUCTOR_DEFDEF_TAGS` vs `ORDINARY_METHOD_DEFDEF_TAGS`
  frozen and shown identical modulo name + return type (`AUX_MATCHES_ORDINARY_DEFDEF = true`); the aux
  `<init>` carries NO `STABLE` flag; the native `copy` default mechanism is the bare `HASDEFAULT` flag
  (tag 31) with NO `copy$default$N` getter method anywhere (contradicting `14-RESEARCH.md`'s cited
  `DEFAULTGETTER` name-kind expectation for this pinned scala3); native shapes execute to `25`.
- `14-DEFARG-VERDICT.md` records the three machine-readable verdict lines, each derived from a filled-in
  decision table of real measured values, plus verbatim measured facts, the three locked implementation
  design decisions, and per-plan file lists for 14-02/03/04/05.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure kotlinc's real constructor-default JVM ABI, and pin today's extraction and consumer gaps** — `e016eca` (test)
2. **Task 2: Dump real scalac's auxiliary-constructor TASTY shape and its native `copy` default-getter shape** — `75239f0` (test)
3. **Task 3: Write the three-line DEFARG verdict, then run the plan gate** — `d409d07` (docs)

**Plan metadata:** (following this SUMMARY.md / STATE.md / ROADMAP.md update)

_Note: no TDD tasks — every task is measurement-only, no red/green cycle._

_Process note: Phase 15 planning commits (`f2ce75a`, `9876b66`, `5f6b4ee`, `4ac6cc0`) were interleaved
on `master` between Task 1 and Task 2 by the pipelined next-phase planner (per the `.planning/STATE.md`
v1.1 speed-up note). They touch only `.planning/phases/15-*` docs — no overlap with this plan's files._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt` — 10
  measurement-only tests: kotlinc constructor-default JVM ABI, reflective mask proof, extraction pins,
  consumer-gap pins
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt` — 6
  measurement-only tests, both legs: real-scalac auxiliary-constructor TASTY shape vs. an ordinary
  method, native `copy` default-getter reference (explicit non-target)
- `.planning/phases/14-default-argument-values-full/14-DEFARG-VERDICT.md` — the three verdict lines,
  decision tables, measured facts, locked design decisions, per-plan consequences

## Decisions Made

All three verdict values and the decision-table rows that forced them:

- **`ctor default abi: marker-mask`** — all three Table A rows measured `yes` (marker+mask second
  `<init>`, no static `<init>$default`, reflective execution honours the real default).
- **`aux ctor route: methods-list`** — all three Table B rows `yes`. Row 2 (`AUX_MATCHES_ORDINARY_DEFDEF`)
  is the pivotal one: the auxiliary `<init>` DEFDEF *signature* (params + flags, body excluded) is
  byte-identical to an ordinary method's modulo name and return type, and the aux `<init>` carries no
  `STABLE` and no new modifier — so appending `Scala3DefDef(name = "<init>", returnType = Unit)` to
  `cls.methods` rides the existing `defDef()` writer with `Scala3TreePickler.kt` **byte-identical**.
  This keeps Phase 14 inside its ROADMAP boundary ("does not touch `Scala3TreePickler`"). **This is
  NOT a documented deviation** — the measurement confirms the phase framing holds.
- **`secondary ctor scope: refuse`** — Table C rows 1 & 2 measured `no` (no `secondaryConstructors`
  field; no `IrConstructor` read beyond the primary). Even with Table B = `methods-list`, the work is
  not confined to one field + one `filterIsInstance` read: a secondary constructor is invisible
  end-to-end today, so supporting its default-omission means first representing and emitting it at all.
  Primary-constructor default omission ships fully and is not optional; the secondary case gets a
  located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic — justified by DEFARG-03's own requirement
  text ("covers whichever constructor kind carries the defaults") and the INNER-01 / Phase 13 precedent
  (working impl OR safe located refusal). 14-04 must add the minimum extractor read
  (`filterIsInstance<IrConstructor>()`) needed to DIAGNOSE a defaulted secondary constructor even
  though it does not represent it.

## Deviations from Plan

None — plan executed exactly as written. All 10 + 6 tests passed on their first green run against real
kotlinc/scalac; the frozen descriptor constants in Task 1 were correct on the first attempt, and Task 2's
tag-sequence constants were frozen from the first discovery run.

One measured fact came out DIFFERENT from `14-RESEARCH.md`'s hypothesis (not a plan deviation — the plan
explicitly says "ASSERT WHAT YOU MEASURE"): the research (§ "Real TASTY's own default-getter mechanism")
expected a `copy$default$2`-style `DEFAULTGETTER`-named method in the native case class TASTY. On the
pinned scala3 (both legs) there is **no such method** — the observable mechanism is the bare `HASDEFAULT`
modifier flag alone. This strengthens rather than weakens the "Kettle is not building this" position and
is recorded in both the test KDoc and the verdict.

## Issues Encountered

- The first pass at Task 2's frozen tag constants included the method BODY subtree, making the aux `<init>`
  and `widen` sequences trivially unequal (`this(w, 5)` self-call vs `new Aux(w, h)`). Corrected to a
  SIGNATURE-only comparison (leading clause nodes + return-type node + trailing flags, body excluded) —
  the right granularity because Kettle never pickles method bodies (the existing trailing-default
  function overloads are already body-less through the same `defDef()` writer). With bodies excluded,
  `AUX_MATCHES_ORDINARY_DEFDEF` is cleanly `true`.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

14-02 / 14-03 / 14-04 can proceed directly from `14-DEFARG-VERDICT.md` with no re-measurement:

- **14-02 (DEFARG-02)**: mask-driven per-position dummy interleaving in
  `DefaultForwarderRuntimeBacking.emitBody` (trailing path byte-identical); non-trailing single-drop
  mapper trigger; `JvmErasure` deliberate duplicate in `kettle-mapper`; erased-signature collision
  guard → located `DEFAULT_ARGUMENT`.
- **14-03 (DEFARG-01)**: `Scala3CopyOverload` + `CaseClassSynthesis.copyOverloads` + `GETFIELD`-sourced
  `CaseClassRuntimeBacking` bytecode; `Scala3TreePickler.kt` byte-identical.
- **14-04 (DEFARG-03)**: append `Scala3DefDef(name = "<init>", returnType = Unit)` to
  `Scala3ClassDef.methods`; new `CtorDefaultForwarderRuntimeBacking` emitting `INVOKESPECIAL` into
  kotlinc's marker+mask `<init>`; minimal extractor `IrConstructor` read for the secondary-ctor refusal
  DIAGNOSIS only; `Scala3TreePickler.kt` byte-identical (proven via golden bytes + `TastyQueryReadBackTest`).

`ConstructorDefaultGroundTruthTest`'s two "TODAY this fails to compile" assertions (`new Sized(3)`,
`Point(1,2).copy(x = 10)`) are EXPECTED to be deliberately INVERTED by 14-04 and 14-03 respectively —
a red test there is the feature landing, not a regression. No blockers.

---
*Phase: 14-default-argument-values-full*
*Completed: 2026-09-03*

## Self-Check: PASSED

- `ConstructorDefaultGroundTruthTest.kt`, `AuxConstructorGroundTruthTest.kt`, `14-DEFARG-VERDICT.md`,
  `14-01-SUMMARY.md` all present on disk.
- Task commits `e016eca`, `75239f0`, `d409d07` all present in `git log`.
- `git diff --stat 316c4d9 -- '*/src/main/*'` empty — zero production files changed.
- Fast-leg full gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`) BUILD SUCCESSFUL in 7m 6s.
