---
phase: 39-default-parameter-bridge-exposure
plan: 01
subsystem: kettle-tasty-emitter
tags: [kotlin, jvm-bytecode, default-arguments, extension-functions, runtime-backing]

# Dependency graph
requires: []
provides:
  - "DefaultReceiverSource.LOAD_LEADING_PARAM: a fourth receiver-source case for
    RuntimeBackingSpec.DefaultForwarder/OperatorAlias, meaning 'this new method's own first declared
    parameter (local slot 1) is the $default receiver, never this/GETSTATIC'"
  - "facadeForwarders' defaultForwarders val routes def.receiverParam != null to LOAD_LEADING_PARAM before
    the pre-existing static/companion/instance branches"
  - "buildDefaultForwarder correctly threads an extension receiver's real type into both the new method's
    own descriptor and the real $default host descriptor"
  - "DefaultForwarderRuntimeBacking.emitBody's LOAD_LEADING_PARAM case with correct local-slot alignment for
    every supplied/dropped original parameter after the receiver"
  - "Full sidecar (.kettle-backing) render/parse round-trip support for LOAD_LEADING_PARAM, plus backward
    compatibility for every pre-Phase-39 sidecar"
affects: [39-02, 39-03, 39-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Receiver-source dispatch generalized from 'fetch a singleton INSTANCE' (this/GETSTATIC) to include
      'read my own declared leading parameter' (LOAD_LEADING_PARAM) -- the exact gap an extension function's
      own receiver needed, per 39-RESEARCH.md"
    - "emitBody hoists Type.getArgumentTypes(defaultMethodDescriptor) above the receiver-obtaining when-block
      so both the new LOAD_LEADING_PARAM case and the slot-init fix can consult defaultArgTypes[0]'s real JVM
      size, not a hardcoded assumption"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt

key-decisions:
  - "OperatorAliasRuntimeBacking.emitBody's own receiver when-block also switches on the shared
    DefaultReceiverSource enum and is compiler-enforced exhaustive -- adding LOAD_LEADING_PARAM broke its
    compilation even though the plan's own interfaces block only called out RuntimeBackingSpec.kt's sidecar
    when-expressions. Added an exhaustiveness-only error() branch there (Rule 3, blocking issue), matching
    the plan's own documented rationale that an OperatorAlias can never actually carry LOAD_LEADING_PARAM in
    practice (22-02's extensionOperatorAliasForwarders routes extension operators through the ordinary
    Forwarder shape instead)."

patterns-established:
  - "A DefaultForwarder/OperatorAlias's receiverSource decision is now a strict superset of 'does this
    original function have a JVM receiver at all, and if so, is it obtained by calling into a singleton or by
    reading my own leading parameter' -- plan 39-02 (the mapper-side gate relaxation) can now safely produce
    def.receiverParam != null alongside defaultForward != null without the emitter silently mis-shaping the
    bytecode."

requirements-completed: []

# Metrics
duration: ~35min
completed: 2026-09-14
---

# Phase 39 Plan 01: Default-forwarder receiver generalization (emitter-only) Summary

**Generalized `RuntimeBackingSpec.DefaultReceiverSource`/`DefaultForwarderRuntimeBacking.emitBody` with a new
`LOAD_LEADING_PARAM` case so a `$default` forwarder for an EXTENSION function correctly loads its own receiver
from local slot 1 (not `this`/`GETSTATIC`) with correctly-shifted downstream local-slot numbering — proven
entirely at the unit level in `kettle-tasty-emitter`, zero `kettle-mapper` involvement.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 2/2 completed
- **Files modified:** 3 production files, 2 test files

## Accomplishments

- `DefaultReceiverSource` gained a fourth, fully-documented case, `LOAD_LEADING_PARAM`: "this new method's own
  first declared parameter IS the receiver — load it from local slot 1, never `this`/`GETSTATIC`."
- `facadeForwarders`' `defaultForwarders` val now checks `def.receiverParam != null` FIRST, routing an
  extension function's default-forward to `LOAD_LEADING_PARAM` before the pre-existing
  static/companion/instance decision tree ever runs.
- `buildDefaultForwarder` fixed two descriptor bugs for the new case: the new forwarder method's OWN
  descriptor now prepends `def.receiverParam?.type`, and `receiverDescriptor` now branches on
  `receiverSource` itself (NONE / LOAD_LEADING_PARAM / everything-else) instead of the old NONE-vs-everything
  binary that would have used the wrong (`host`) type for an extension receiver.
- `DefaultForwarderRuntimeBacking.emitBody` hoists `defaultArgTypes` above the receiver-obtaining `when`
  block, adds the `LOAD_LEADING_PARAM -> visitVarInsn(defaultArgTypes[0].getOpcode(ILOAD), 1)` case, and
  shifts the supplied/dropped-parameter slot walk's starting slot past the receiver's own JVM size — the
  mask/dropped-parameter walk itself is completely untouched, so the receiver never consumes a mask bit or a
  walk position (the exact off-by-one 39-RESEARCH.md's Pitfall 1 warned about).
- Sidecar render/parse plumbing: a new `RECEIVER_LOAD_LEADING_PARAM = "leading_param"` token wired into all
  four `defaultforward`/`operatoralias` render+parse `when`-expressions.
- `OperatorAliasRuntimeBacking.emitBody`'s own (previously exhaustive) receiver `when` needed a matching
  branch to keep compiling once the shared enum grew a case — given a documented `error()` since an
  `OperatorAlias` can never actually carry `LOAD_LEADING_PARAM` in practice.
- Four new unit tests (2 instruction-stream proofs in `DefaultForwarderRuntimeBackingTest`, 2 sidecar
  round-trip/regression-guard tests in `RuntimeBackingSpecTest`) all GREEN; zero pre-existing test's
  PASSED/FAILED/SKIPPED status changed (465 PASSED / 0 FAILED / 5 SKIPPED, up from 461/0/5 before this plan's
  own 4 new tests).
- `kettle-mapper` completely untouched (`git diff --name-only HEAD -- kettle-mapper/src/main/` is empty) — the
  mapper still gates the entire default-overload block behind `receiverParam == null`, so nothing can yet
  produce a `DefaultForwarder` with `receiverSource == LOAD_LEADING_PARAM` outside a hand-built test fixture.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED tests for LOAD_LEADING_PARAM's bytecode shape and sidecar round-trip** - `00409cd` (test)
2. **Task 2: Implement LOAD_LEADING_PARAM -- descriptor threading, emitBody, sidecar plumbing** - `bbbc0e7` (feat)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - new enum case +
  KDoc, `defaultForwarders` decision-tree branch, `buildDefaultForwarder` descriptor fixes, sidecar
  render/parse plumbing (4 when-branches + 1 constant).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` -
  `emitBody`'s hoisted `defaultArgTypes`, new receiver case, shifted slot initializer, updated KDoc.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt` -
  exhaustiveness-only `error()` branch on the shared `DefaultReceiverSource` `when` (deviation, see below).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt` - two
  instruction-stream proofs (trailing single drop, non-trailing drop with shifted slots) through an
  extension-function receiver.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - a
  `LOAD_LEADING_PARAM` `defaultforward` round-trip test and a backward-compatibility regression guard for
  the other three receiver sources.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-01-red-before-fix.txt` - captured
  unresolved-reference RED compile failure.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-01-golden-byte-movement.txt` - the
  before/after test-count audit (`UNEXPECTED: 0`).

## Decisions Made

- `OperatorAliasRuntimeBacking.emitBody`'s own receiver `when` also switches on `DefaultReceiverSource` and
  is compiler-enforced exhaustive; the plan's own interfaces block didn't flag this file (only
  `RuntimeBackingSpec.kt`'s sidecar `when`-expressions were called out for exhaustiveness). Fixed inline as a
  Rule 3 blocking issue: added a branch that calls `error(...)`, documented as unreachable in practice per the
  plan's own stated rationale (an `OperatorAlias` can never carry `LOAD_LEADING_PARAM` — extension operators
  are routed through the ordinary `Forwarder` shape by `extensionOperatorAliasForwarders` instead).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] `OperatorAliasRuntimeBacking.emitBody`'s exhaustive `when` needed a
LOAD_LEADING_PARAM branch**
- **Found during:** Task 2, first build attempt after adding the new enum case
- **Issue:** `OperatorAliasRuntimeBacking.kt:114`'s own receiver-obtaining `when (alias.receiverSource)` also
  switches on the shared `DefaultReceiverSource` enum and is compiler-enforced exhaustive; adding
  `LOAD_LEADING_PARAM` to the enum broke `kettle-tasty-emitter:compileKotlin` there. Not called out in the
  plan's own interfaces block, which only listed `RuntimeBackingSpec.kt`'s four sidecar `when`-expressions.
- **Fix:** Added a documented `DefaultReceiverSource.LOAD_LEADING_PARAM -> error(...)` branch, citing the
  plan's own rationale (an `OperatorAlias` can never carry this receiver source in practice — 22-02's
  `extensionOperatorAliasForwarders` already routes extension operators through the ordinary `Forwarder`
  shape instead).
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt`
- **Commit:** `bbbc0e7`

### Plan verification-check discrepancy (documented, not auto-fixed as code)

Task 2's own acceptance criteria stated `grep -c 'LOAD_LEADING_PARAM' RuntimeBackingSpec.kt` should return
exactly `6` ("the enum case declaration + the constant declaration + 4 when-branches"). The plan's own
`<interfaces>` block, however, explicitly dictates verbatim code for two OTHER sites that also spell
`LOAD_LEADING_PARAM` literally: the `facadeForwarders` decision-tree branch
(`def.receiverParam != null -> DefaultReceiverSource.LOAD_LEADING_PARAM`, itself checked by a SEPARATE,
passing acceptance criterion in the same task) and `buildDefaultForwarder`'s `receiverDescriptor` branch
(including its `requireNotNull` message text, `"${def.name}: LOAD_LEADING_PARAM needs a receiverParam"`,
verbatim from the interfaces block). Implementing the interfaces block exactly as specified therefore yields
`9`, not `6` — an arithmetic miscount in the plan's own secondary sanity-check, not a functional defect. Kept
the functionally-mandated code verbatim (all other acceptance criteria for Task 2 pass, and the two new
`DefaultForwarderRuntimeBackingTest`/`RuntimeBackingSpecTest` bytecode/round-trip proofs are the real,
load-bearing verification); did not artificially obfuscate the code to force a lower grep count.

## Issues Encountered

None beyond the one auto-fixed blocking issue above.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `LOAD_LEADING_PARAM` is fully wired through `buildDefaultForwarder`, `emitBody`, and all four sidecar
  `when`-expressions, proven correct at the unit level against hand-built fixtures mirroring the real
  `kotlinx-datetime` `atStartOfDayIn$default` shape.
- `kettle-mapper` is completely untouched — plan 39-02 can now safely relax the mapper's own
  `receiverParam == null` gate, confident the emitter will correctly thread the extension receiver through
  once a real `Scala3DefDef.defaultForward` + `receiverParam` combination reaches it.
- No blockers for 39-02.

---
*Phase: 39-default-parameter-bridge-exposure*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 8 claimed files found on disk; both task commit hashes (00409cd, bbbc0e7) found in git log.
