---
phase: 06-extension-functions-objects
plan: 01
subsystem: testing
tags: [tasty, kotlin-ir, scala3, extension-methods, sip-54, ground-truth]

# Dependency graph
requires:
  - phase: 05-sealed-hierarchies
    provides: SealedGroundTruthTest/EnumGroundTruthTest structural template this plan mirrors
provides:
  - "ExtensionGroundTruthTest.kt: frozen EXTENSION_MODIFIER_TAG/EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS/EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS/PARENS_FREE_EXTENSION_CLAUSE_TAGS constants for 06-03's pickler"
  - "ExtensionReceiverIrProbeTest.kt: frozen MEASURED_EXTENSION_RECEIVER_IR_NAME/MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER/MEASURED_RECEIVER_PARAMETER_INDEX/MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER constants for 06-04's extractor"
  - "A version-conditional SIP-54 ground-truth correction: multi-source extension resolution is architecturally absent below Scala 3.4.0, contradicting 06-RESEARCH.md's claim it worked on 3.3.8"
affects: [06-03-pickler, 06-04-extractor, 06-05-mapper, 06-06-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "compileAll() helper: walk every .tasty scalac writes under an output dir and decode all of them, for fixtures whose exact facade path is an implementation detail (top-level extension -> $package facade)"
    - "Version-conditional ground truth: when real compiler behavior differs materially across the CI matrix's two legs (not just diagnostic wording, but pass/fail), branch the test assertion on ScalaOracle.scalaVersion rather than assuming one uniform outcome"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionReceiverIrProbeTest.kt
  modified: []

key-decisions:
  - "MEASUREMENT WINS over 06-RESEARCH.md Pattern 3/Pitfall 5: SIP-54 multi-source extension resolution does NOT work on scala3-compiler_3 3.3.8 (the project's documented LTS floor) -- it is architecturally absent (landed as dotty commit 9464bf0086 in the 3.4.0 release line, never backported to 3.3.x), not merely 'still evolving.' The ground-truth test now encodes the true, per-version-observed behavior on both legs instead of a false uniform pass/fail expectation."
  - "MEASURED_EXTENSION_RECEIVER_IR_NAME is \"<this>\" -- confirms 06-RESEARCH.md Pitfall 2's training-data guess was correct this time (unlike Pitfall 5, which was wrong)"
  - "Zero production code touched, per this plan's own scope; EXT-01/EXT-02 deliberately remain [ ] Pending in REQUIREMENTS.md -- only 06-06 may close them, and only after the SIP-54 floor question below is resolved"

patterns-established:
  - "compileAll()/defDefNamed() depth-first-search helpers for fixtures with an implementation-detail-shaped facade path"
  - "currentScalaHasSip54()/MEASURED_SIP54_MINIMUM_SCALA_MINOR: a reusable pattern for freezing a compiler CAPABILITY (not just a diagnostic wording) that genuinely differs across the CI matrix's two legs"

requirements-completed: []

# Metrics
duration: ~35min
completed: 2026-08-26
---

# Phase 6 Plan 1: Extension-Method Ground Truth Summary

**Froze the real scalac TASTY shape and real Kotlin IR shape for extension methods as permanent named constants, and discovered (measurement-confirmed against dotty's own git history) that SIP-54 multi-source extension resolution does not exist on the project's 3.3.8 LTS floor -- 06-RESEARCH.md's claim that it did was wrong.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-08-26T11:04Z
- **Tasks:** 3/3 completed
- **Files modified:** 2 (both new test files; zero production code)

## Accomplishments

- `ExtensionGroundTruthTest.kt` (kettle-tasty-emitter) freezes the exact TASTY node sequence a real, pinned
  scalac writes for a Scala 3 extension method: `EXTENSION_MODIFIER_TAG` (36, matching `TastyFormat.EXTENSION()`
  byte-for-byte), `EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS` (`[PARAM, EMPTYCLAUSE]` -- the byte-correct
  translation of Kotlin's always-parenthesized `fun T.foo(): R`), `EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS`
  (`[PARAM, SPLITCLAUSE, PARAM]`), and `PARENS_FREE_EXTENSION_CLAUSE_TAGS` (`[PARAM]` -- Scala's own
  parens-free shorthand, pinned separately so 06-03 can never conflate the two zero-arity shapes). Also
  proves the `EXTENSION` modifier is always the LAST child of the `DEFDEF`, that each `def` under one
  `extension (x: T)` clause pickles as a fully independent `DEFDEF` with its own receiver copy, and that a
  member extension function declared inside a class body needs no extra marker for the enclosing class's
  `this`. All of this matched 06-RESEARCH.md Pattern 1/2/4 exactly -- no divergence.
- The SAME test class proves SIP-54 multi-source extension resolution is genuinely LIVE (compiled AND
  EXECUTED, correct receiver-disambiguated `"12"` result) on Scala 3.8.4, and that a genuine same-name/
  same-receiver collision is still correctly diagnosed on both legs -- but with a major correction to
  06-RESEARCH.md, documented below.
- `ExtensionReceiverIrProbeTest.kt` (kettle-compiler-plugin) measures the real Kotlin IR shape of an
  extension-receiver parameter against the pinned `kotlin-compiler:2.4.0`: exactly one `ExtensionReceiver`
  parameter and no `DispatchReceiver` for a top-level extension function; the receiver's real resolved name
  is `MEASURED_EXTENSION_RECEIVER_IR_NAME = "<this>"` (confirming 06-RESEARCH.md Pitfall 2's training-data
  guess, unlike Pitfall 5 below); `MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER = false` (contains `<`/`>`, so
  06-04 must synthesize a legal name rather than reusing it raw); the receiver is parameter index 0, always
  before any `Regular` parameters; an object-member extension function (`Helpers.tripled`) and a class-member
  one (`Holder.described`) are both measured, with the class-member one additionally carrying a
  `DispatchReceiver` (already unconditionally ignored by `IrModuleExtractor`, so no new handling is needed);
  and a plain non-extension function carries no `ExtensionReceiver` parameter at all, proving the probe
  measures something real.

## Task Commits

Each task was committed atomically:

1. **Task 1+2: ExtensionGroundTruthTest -- TASTY shape plus SIP-54 ground truth** - `fd4aebb` (test)
2. **Task 3: ExtensionReceiverIrProbeTest -- real Kotlin IR extension-receiver measurement** - `22d3b1f` (test)

_Tasks 1 and 2 both edit the same file (`ExtensionGroundTruthTest.kt`, per the plan's own instruction to
extend rather than create a second class) and were committed together as one atomic unit since the file
never reached a coherent, independently-verifiable intermediate state between them._

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt` - 9 tests freezing
  TASTY extension-method shape constants plus version-conditional SIP-54 ground truth
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionReceiverIrProbeTest.kt` - 7 tests
  freezing real Kotlin IR extension-receiver parameter facts

## Decisions Made

- **MEASUREMENT WINS over 06-RESEARCH.md Pattern 3 / Pitfall 5 (major correction).** See "Deviations from
  Plan" below for the full finding and its consequence for EXT-02.
- `ExtensionGroundTruthTest`'s SIP-54 tests branch on `ScalaOracle.scalaVersion` via a new
  `currentScalaHasSip54()`/`MEASURED_SIP54_MINIMUM_SCALA_MINOR` helper rather than assuming one outcome
  applies to both matrix legs -- both legs are green, but they assert genuinely different, individually
  measured expected behaviors.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1-adjacent -- test correctness, not a "bug" in the traditional sense] Corrected a factually wrong
test expectation the plan itself specified, per the plan's own explicit governing principle**
- **Found during:** Task 2 (SIP-54 multi-source resolution ground truth)
- **Issue:** The plan's literal instructions (mirroring 06-RESEARCH.md Pattern 3 / Pitfall 5, both HIGH
  confidence) specified that two same-named extension methods on different receiver types compile AND
  execute to `"12"` on **both** `scala3-compiler_3` 3.3.8 and 3.8.4, and that a genuine same-receiver
  collision produces the `"Ambiguous extension methods"` diagnostic on **both** legs. Running the exact
  fixture from the plan against the real, pinned 3.3.8 jar shows this is false: 3.3.8 rejects
  `(new A(1)).show` with a plain import-ambiguity error (`Reference to show is ambiguous. It is both
  imported by import kettle.extref.AExt._ and imported subsequently by import kettle.extref.BExt._`),
  never even reaching per-receiver-type extension resolution -- and the genuine-collision fixture produces
  the SAME kind of plain import-ambiguity message on 3.3.8, not `"Ambiguous extension methods"`. Confirmed
  in isolation (single-test run, no cross-test state) to rule out a harness artifact, and cross-checked
  against a local, unrelated `scalac` 3.6.3 install (compiles clean) and against 3.8.4 via
  `ScalaOracle` (compiles clean, returns `"12"`, and the collision case DOES show `"Ambiguous extension
  methods"`) -- isolating the divergence specifically to the sub-3.4.0 compiler line.
  Root cause confirmed against a full local dotty git history checkout (`/Users/bartlomiejkozak/Work/scala3`):
  SIP-54 ("Multi-Source Extension Overloads") landed as commit `9464bf0086` ("Make SIP 54 ... a standard
  feature (#17441)", 2023-10-03) and first shipped in the **3.4.0** release line.
  `git merge-base --is-ancestor 9464bf0086 3.3.8` fails; the identical check against `3.8.4` succeeds. It was
  never backported to the 3.3.x LTS maintenance branch. This is a firm, permanent structural fact about the
  3.3.x line, not a "still evolving, re-check later" situation as 06-RESEARCH.md Pitfall 5 framed it.
- **Fix:** Rewrote both SIP-54 tests to assert the TRUE, per-version-measured behavior instead of a false
  uniform expectation: a new `MEASURED_SIP54_MINIMUM_SCALA_MINOR = 3 to 4` constant plus a
  `currentScalaHasSip54()` helper branch each assertion on `ScalaOracle.scalaVersion`. On 3.3.8, both tests
  now assert the measured pre-SIP-54 behavior (compile failure, `"Reference to show is ambiguous"`); on
  3.8.4 (and any future >=3.4.0 leg), both tests assert the originally-planned post-SIP-54 behavior
  (compile+execute to `"12"`; genuine collision shows `"Ambiguous extension methods"`). The class KDoc
  documents the correction and its root cause in full, superseding the plan's own now-incorrect KDoc
  instruction ("state explicitly: no Scala-version-floor bump is needed for EXT-02" -- this is no longer
  accurate and was NOT written).
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt`
- **Verification:** Both tests pass on both `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4`,
  each asserting its own genuinely-measured expected outcome (confirmed by running the full
  `ExtensionGroundTruthTest` suite on both matrix legs, 9/9 green each time).
- **Committed in:** `fd4aebb`

---

**Total deviations:** 1 (a required correction to two of the plan's own literal test assertions, per the
plan's explicit "measurement wins" governing principle -- not a code bug, a factual correction to a research
claim this plan's own Task 2 existed specifically to re-verify).
**Impact on plan:** No scope creep; the correction is exactly the kind of finding 06-RESEARCH.md Pitfall 5
anticipated this test would need to make ("SIP-54 status must still be verified per-Scala-version at
implementation time, not assumed frozen"). See "Next Phase Readiness" for the downstream consequence this
creates for EXT-02.

## Issues Encountered

None beyond the SIP-54 finding above (documented as a deviation, not an "issue," since it was resolved
within this plan's own scope by making the ground-truth test tell the truth).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 06-03 (pickler) can implement directly against `EXTENSION_MODIFIER_TAG`,
  `EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS`, `EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS`, and
  `PARENS_FREE_EXTENSION_CLAUSE_TAGS` by name -- these constants have zero divergence from
  06-RESEARCH.md and are fully trustworthy.
- 06-04 (extractor) can implement directly against `MEASURED_EXTENSION_RECEIVER_IR_NAME`,
  `MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER`, `MEASURED_RECEIVER_PARAMETER_INDEX`, and
  `MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER` -- also zero divergence from 06-RESEARCH.md.
- **Flagged for the roadmap/plan-checker owner before 06-06 attempts to close EXT-02:** SIP-54 multi-source
  extension resolution is architecturally absent below Scala 3.4.0. The project's documented LTS floor is
  3.3.8 (a 3.3.x release, predates 3.4.0). Kettle's emitter cannot work around this -- it is a target
  Scala-3-COMPILER capability gap on the consumer side, not something the emitted TASTY controls
  (PITFALLS.md Pitfall 7's own documented recovery is "bump the documented minimum Scala 3 version," not an
  emitter-side mitigation). A decision is needed before EXT-02 can be marked `[x]` Complete on both matrix
  legs: either (a) bump the minimum-supported Scala 3 floor to >=3.4.0 for extension-method support
  specifically (a genuine, cross-cutting change to STACK.md/PITFALLS.md/the whole CI matrix's "LTS leg"
  definition), or (b) scope EXT-02's acceptance criteria to the 3.8.4 leg only and document the 3.3.8 gap as
  an accepted, permanent limitation. This plan does not decide between them -- it only surfaces the fact,
  fully measured and reproducible, for that decision to be made with complete information.
- Ran in parallel (Wave 1, different files -- this plan touches only `kettle-tasty-emitter`/
  `kettle-compiler-plugin` test sources) alongside 06-02 (`kettle-model`), confirmed via `git log` to have
  completed and committed independently with no file overlap.

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionReceiverIrProbeTest.kt
- FOUND: commit fd4aebb
- FOUND: commit 22d3b1f
