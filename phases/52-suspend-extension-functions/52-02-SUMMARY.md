---
phase: 52-suspend-extension-functions
plan: 02
subsystem: mapper, compiler-plugin (test-only measurement), planning bookkeeping
tags: [suspend, extension-functions, value-class, SUSPEND-03, real-jvm, gate-evidence, closing-plan]

# Dependency graph
requires:
  - phase: 52-01
    provides: SUSPEND-03-real-composition-proof (SC1 descriptor equality, SC2 real-JVM CPS execution)
provides:
  - "SUSPEND-03 Validated: the value-class-receiver compounding edge measured and resolved as outcome C"
  - "52-GATE-EVIDENCE.md: per-SC verdicts (SC1, SC2), both PASS, backed by real quoted evidence"
  - "Phase 52 CLOSED: REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited, no gsd-tools mutating subcommand"
affects: [53-suspend-class-interface-members]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "outcome A/B/C measurement-first classification (from 52-02-PLAN.md) applied to a receiver-side compounding edge, resolving as a pre-existing non-suspend limit rather than a suspend-specific gap"

key-files:
  created:
    - .planning/phases/52-suspend-extension-functions/52-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/52-suspend-extension-functions/52-VALIDATION.md

key-decisions:
  - "Value-class receiver outcome C (not B): both plusOne (non-suspend) and plusOneSuspend (suspend) are refused identically by receiverParam's own unconditional unrepresentableReason(receiver.type) check, which runs and aborts BEFORE isSuspend/valueClassMangledHost are ever reached -- so there is no suspend-specific refusal condition to widen, and zero src/main change was made."

requirements-completed: [SUSPEND-03]

# Metrics
duration: 20min
completed: 2026-09-24
---

# Phase 52 Plan 02: Suspend Extension Functions — Closing Gate Summary

Measured the value-class-receiver compounding edge planning flagged as this phase's one real risk, resolved
it as a pre-existing, already-named FUTURE-05 limit (not SUSPEND-03), and closed Phase 52 with SUSPEND-03
Validated — zero `src/main` changes across the entire phase.

## Performance

- **Duration:** 20 min
- **Started:** 2026-09-24T15:58:08+02:00
- **Completed:** 2026-09-24T16:18:13+02:00
- **Tasks:** 2
- **Files modified:** 6 (1 test file, 1 new gate-evidence doc, 4 planning docs)

## Accomplishments
- Measured `fun Meters.plusOne(): Double` vs `suspend fun Meters.plusOneSuspend(): Double` (a `@JvmInline
  value class` RECEIVER) through the real kotlinc → Kettle plugin pipeline — both are refused IDENTICALLY,
  tracked as the pre-existing FUTURE-05 value-class gap, never SUSPEND-02/03.
- Confirmed the root cause by reading `KotlinToScala3Mapper.kt`'s own source: `receiverParam`'s
  `Scala3TypeMapping.unrepresentableReason(receiver.type)` call refuses every value-class receiver
  unconditionally, running and aborting before `isSuspend`/`valueClassMangledHost`/
  `SUSPEND_VALUE_CLASS_COMPOUNDING` are ever reached — there is no live suspend-specific gap to widen a
  refusal for.
- Ran the closing four-module gate genuinely clean (`--rerun-tasks`, 28/28 tasks executed): 139/264/522/485
  tests, 0 failures/errors/skipped.
- Wrote `52-GATE-EVIDENCE.md` recording SC1 PASS, SC2 PASS, the value-class-receiver outcome, a
  frozen-boundary scope proof, and the SUSPEND-03 bookkeeping call.
- Hand-edited `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`/`52-VALIDATION.md` — SUSPEND-03 ticked
  `[x]`/Validated (5/8 total), Phase 52 marked Complete (2/2 plans), STATE.md points at Phase 53.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure suspend extension on a @JvmInline value-class RECEIVER against its non-suspend twin** -
   `6a372199` (test)
2. **Task 2: CLOSING -- clean gate, 52-GATE-EVIDENCE.md, SUSPEND-03 bookkeeping by hand** - `f420f31e` (docs)

_Note: this plan's own `<output>` instruction makes Task 2 the plan's own metadata/bookkeeping commit — no
separate final commit was made beyond it, since Task 2's commit already includes SUMMARY-adjacent planning
docs. This SUMMARY.md itself is committed separately below, per the standard executor final-commit step._

## Value-class receiver measurement

**Fixture** (`VALUE_CLASS_RECEIVER_FIXTURE_SOURCE`, a separate constant, never merged into 52-01's clean,
zero-warning `FIXTURE_SOURCE`):

```kotlin
package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun Meters.plusOne(): Double = value + 1.0

suspend fun Meters.plusOneSuspend(): Double = value + 1.0

fun sanity(x: Int): Int = x
```

(`sanity` added after the first measurement attempt threw `IllegalStateException: no .tasty was found` —
both `plusOne`/`plusOneSuspend` are refused, so the fixture needs at least one successfully-derived
declaration to satisfy `KettleEmittedClasspath.finish`'s `attribution.total > 0` guard, the same pattern
`ValueClassAcceptanceTest`'s own deep-cut refusal fixtures already use.)

**Outcome: C — the non-suspend twin fails the SAME way.** Real, quoted warnings from the measured fixture:

```
w: Kettle: extension function SuspendExtension.plusOne: kettle.sample.Meters is a @JvmInline value class;
its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is not
representable [at SuspendExtension.kt:6] [@JvmInline value class; tracked as FUTURE-05]
w: Kettle: extension function SuspendExtension.plusOneSuspend: kettle.sample.Meters is a @JvmInline value
class; its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is not
representable [at SuspendExtension.kt:8] [@JvmInline value class; tracked as FUTURE-05]
```

Both tracked as **FUTURE-05**, a pre-existing, already-named value-class-receiver gap — never SUSPEND-02/03.
`out.attribution.runtimeBacking.skipped` is empty for both (refused at the mapper level, never a
runtime-backing skip). Real ASM readback: kotlinc's own host class (`SuspendExtensionKt`) compiles both real
mangled host methods fine —

```
plusOne-WBzxQrk (D)D
plusOneSuspend-t0GqYWM (DLkotlin/coroutines/Continuation;)Ljava/lang/Object;
```

— while the Kettle facade (`SuspendExtension$package$`) omits both entirely. A real Scala consumer's
`import kettle.sample.{plusOne, plusOneSuspend}` genuinely fails to resolve.

**Root cause** (read directly from `KotlinToScala3Mapper.kt` lines 1205-1227): the `receiverParam` block
calls `Scala3TypeMapping.unrepresentableReason(receiver.type)` on the receiver's type BEFORE any suspend
check runs. `unrepresentableReason`'s own `ref.isValueClass -> "..."` branch refuses EVERY value-class
receiver unconditionally — there is no suspend-aware code path reachable afterwards, so `isSuspend &&
valueClassMangledHost`/`SUSPEND_VALUE_CLASS_COMPOUNDING` never even get a chance to fire (or not fire) for a
value-class receiver. This is a pre-existing extension+value-class limit, predating this phase and this
milestone entirely — not a SUSPEND-03 regression. Per this plan's own outcome-C instructions, it was NOT
fixed in this phase; `git diff --stat -- '*/src/main/*'` is empty for the entire plan.

A new `@Test` (`value-class receiver -- both the non-suspend and suspend twin are refused identically, a
pre-existing FUTURE-05 limit, not SUSPEND-03`) pins exactly this measured outcome: both located warnings, both
tracked as FUTURE-05, zero runtime-backing skips, absence from the derived facade, and a failing consumer
import — never asserting broken behavior, only the located, non-crashing refusal.

**Flagged as a candidate follow-up** (loudly, per the plan's own instruction): value-class-receiver support on
extension functions (suspend or not) is outside SUSPEND-03's own scope entirely — it is a receiver-erasure gap
in the ordinary (non-suspend) extension-function mechanism, already tracked as FUTURE-05, and this phase
leaves it exactly where it already was. A future phase could widen `receiverParam` to erase a value-class
receiver the same way ordinary parameters already do (via `Scala3TypeMapping.tableStakesValueClassUnderlying`)
and set `valueClassMangledHost = true` accordingly — at which point the SAME suspend-specific edge this plan
measured (a name-mangled host method the suspend forwarder's exact-lookup can't resolve) would become live and
would need the `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal widened, exactly as this plan's own outcome-B branch
was drafted to do. That work is out of scope here.

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt` - added
  `VALUE_CLASS_RECEIVER_FIXTURE_SOURCE` and one new `@Test` measuring/pinning the outcome-C refusal
- `.planning/phases/52-suspend-extension-functions/52-GATE-EVIDENCE.md` - new; SC1/SC2 verdicts, value-class-
  receiver outcome, frozen boundary, new findings, bookkeeping call
- `.planning/REQUIREMENTS.md` - SUSPEND-03 ticked `[x]`/Validated, traceability row, coverage 5/8, footer
- `.planning/ROADMAP.md` - top checklist, plan checkboxes, Progress row 2/2 Complete, execution-order prose
- `.planning/STATE.md` - new leading status paragraph, milestone_name, Current Position lead sentence + close
- `.planning/phases/52-suspend-extension-functions/52-VALIDATION.md` - status complete, nyquist_compliant
  true, real task IDs (52-01-01/02/03, 52-02-01) filled into the Per-Task Verification Map, sign-off ticked

## Decisions Made
- Value-class receiver outcome C (not B): `receiverParam`'s own unconditional `unrepresentableReason` value-
  class check refuses both twins identically before any suspend-specific branch is reachable, so there is no
  live SUSPEND-03 gap to widen a refusal for — confirmed by real measurement, not by reading the source alone
  (the source reading predicted the risk; the measurement resolved it).

## Deviations from Plan

None — plan executed exactly as written. The measurement's own first attempt hit a harness-level guard
(`KettleEmittedClasspath.finish`'s `attribution.total > 0` check, since both fixture functions are refused
and nothing else was declared) — this is not a deviation from the plan's own instructions, it is the expected
mechanics of the measurement infrastructure already used identically by `ValueClassAcceptanceTest`'s own
deep-cut refusal fixtures (each carries a trivial `sanity` sibling for the same reason); the fix (adding a
`sanity` function to the fixture) was applied before the first real measurement was recorded, so the recorded
evidence above is the genuine, complete measurement.

## Issues Encountered

Kotlin smart-cast behavior across a single `&&`-chained `assertTrue` call required one iteration to get the
non-null assertion (`!!`) placement right on two nullable `String?` locals reused across statements — resolved
by compiling and reading the exact "unnecessary" vs "required" `!!` diagnostics rather than guessing.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

Phase 52 is CLOSED (SUSPEND-03 Validated, 5/8 total requirements). Phase 53 (Suspend Class/Interface Members,
SUSPEND-04) is next — `STATE.md`'s `NEXT STEP` points at `/gsd:plan-phase 53`. No blockers. The
value-class-receiver FUTURE-05 gap (both suspend and non-suspend) remains open as a named, out-of-scope
follow-up candidate, not a Phase 53 blocker (Phase 53 covers class/interface members, an orthogonal shape).

## Self-Check: PASSED

Files:
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt
- FOUND: .planning/phases/52-suspend-extension-functions/52-GATE-EVIDENCE.md
- FOUND: .planning/phases/52-suspend-extension-functions/52-02-SUMMARY.md

Commits:
- FOUND: 6a372199 (test(52-02): measure value-class receiver on suspend extension against non-suspend twin)
- FOUND: f420f31e (docs(52-02): close Phase 52 gate, render SC1-2 verdicts, tick SUSPEND-03)

---
*Phase: 52-suspend-extension-functions*
*Completed: 2026-09-24*
