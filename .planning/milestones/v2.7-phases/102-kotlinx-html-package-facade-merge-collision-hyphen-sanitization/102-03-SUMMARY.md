---
phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization
plan: 03
subsystem: compiler
tags: [kotlin, scala3, tasty, kotlinx-html, arrow, toplevel-merge, consumer-fixtures]

requires:
  - phase: 102-01
    provides: hyphen-sanitized facade base names, proven end to end on the real jar
  - phase: 102-02
    provides: "mergeCrossFileToplevelCollisions: the mapper-level cross-file co-location pass this plan proves against the real kotlinx-html-jvm:0.12.0 jar and sweeps for cross-library effects"
provides:
  - "real-JVM proof that body/div/p (declared in more than one kotlinx-html source file) all resolve from one derived package object -- the toplevel-collision diagnostic is gone end to end"
  - "measured discovery and classification of a SECOND, independent, newly-exposed mechanism: Kettle emits a default-argument function's defaulted trailing parameters as separate flat-arity Scala overloads in ONE argument list, never curried into two lists, so Scala's own curried trailing-block call sugar (`f(a) { lambda }`) can mis-resolve against a shorter exact-arity overload before reaching the intended one -- a generalization of the already-disclosed FIDELITY-01 html-block-overload mechanism, not a re-opening of it"
  - "measured real host-class rename for Arrow's Result-typed flatMap bridge (EitherKt\$package\$, not Result\$package\$), confirming the cross-file merge pass's general effect on a second, independent real library"
affects: [102-04]

tech-stack:
  added: []
  patterns:
    - "Kettle-derived call shape for a default-argument extension function with 2 defaulted trailing params: one combined argument list `(classes, block)` after the receiver's own curried slot, never `(classes)(block)`. A consumer fixture calling such a function with a trailing-brace block after an explicit leading arg must write the block as a comma-separated second positional argument in the SAME list, not rely on Scala's curried trailing-closure sugar."

key-files:
  created:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/NestedChainProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/GenericOmittedDefaultProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/expected.check
  modified:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-div-toplevel-collision/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-div-toplevel-collision/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-div-toplevel-collision/DivProbe.scala
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt

key-decisions:
  - "Deviated from the plan's own literal Scala source for NestedChainProbe.scala (curried `body(null) { ... }` syntax): measured that the real Kettle-derived signature for a default-argument tag function is ONE argument list `(classes, block)`, not two curried lists, so the plan's own drafted source for this brand-new fixture would have failed on a call-shape bug, not the toplevel collision the fixture exists to prove. Rewrote to the single-argument-list shape (`body(null, (b) => {...})`), re-measured, and it round-trips `true|true|true` -- the primary real-jar proof this plan exists to deliver."
  - "DivProbe.scala (pre-existing from 102-02, not 'keep this call site' pinned the way NestedProbe.scala is) was rewritten the same way for the same measured reason, with withoutClass additionally moved to a concrete FlowContent receiver (nested div-in-div) per the plan's own branch-1 contingency, since the generic receiver's omitted-classes call independently fails for a real, different, un-fixed reason (next decision)."
  - "NestedProbe.scala (the pre-existing nested-body-toplevel-collision fixture, explicitly 'keep this call site' in the plan) is kept byte-for-byte unchanged and RE-PINNED, not flipped to success: the toplevel collision it was created to catch is confirmed gone, but its own literal curried call shape (`h.body(null) { (b: BODY) => ... }`) now fails for the newly-exposed, independent call-shape mechanism above. Measured fragment: \"method body in package kotlinx.html does not take more parameters\". This generalizes, rather than reopens, the already-disclosed FIDELITY-01 scope boundary (the html block-overload gap is the SAME mechanism acting on zero leading args); still explicitly out of scope to fix."
  - "A new kotlinx-html-generic-receiver-omitted-default-gap fixture independently and cleanly isolates the SEPARATE, narrower, previously-predicted gap (research's own Open Question): omitting a defaulted argument on the GENERIC TagConsumer receiver has no matching Scala overload at all (only `()`, `(classes)`, `(classes, block)` exist -- no `(block)` alone), confirmed via the real overload-enumeration error message from scalac itself."
  - "kotlinx-html-html-receiver-body (the third candidate fixture from the plan's own Step 1(c)) was explored with the plan's own allowed one-shot fallback (HashMap instead of Collections.emptyMap) and dropped per the plan's own explicit instruction: it fails on an unrelated derived-constructor parameter-type mismatch (the derived `HTML(Map, TagConsumer, String)` constructor's second parameter types as a bare, unparameterized `TagConsumer`, which a real `TagConsumer[String]` value cannot satisfy in Scala 3) -- never pinned as a kotlinx-html tripwire, recorded here as a new, unrelated finding instead."
  - "ArrowConsumerProofTest's Result flatMap bridge test (the one cross-library regression this phase's own sweep found) was updated to read from the measured real new host (`arrow/core/EitherKt\$package\$.class`, not `arrow/core/Result\$package\$.class`) rather than left failing or reverted -- confirmed via base-commit reproduction (passes on ebff1d58, fails only at HEAD) and via a direct host-finder probe against the real derived jar, consistent with this phase's own general-purpose merge fix."
  - "KotlinxDatetimeConsumerProofTest's class KDoc (the UtcOffset/toLocalDateTime narrative) was left untouched: the plan's own trigger condition (measured output now contradicts the KDoc) did not fire -- a combined 3-class sweep showed zero 'Toplevel definition' occurrences on BOTH the pre-phase base and HEAD, and no live test method in this class ever exercised that narrative's call site (it was explicitly 'DROPPED' per the class's own pre-existing KDoc). An additional, out-of-scope-for-editing check confirmed no live 'UtcOffset(...)' factory method currently exists in any derived \\$package\\$ class at all, so the KDoc's specific claim could not be independently confirmed OR refuted by this plan's own measurement; reported as an open, unresolved question rather than silently assumed either way."

requirements-completed: []

duration: ~1h10m of active execution (plus one session-limit reset/resume gap mid-session, per the coordinator's own continuation message)
completed: 2026-10-24
---

# Phase 102 Plan 03: Real-Jar Proof of HTMLDSL-01 and Cross-Library Sweep Summary

**`body`/`div`/`p` now resolve from one derived package object end to end against the real `kotlinx-html-jvm:0.12.0` jar (`true|true|true` on a real JVM), with a second, independent, newly-exposed call-shape mechanism measured and pinned separately from the original toplevel-collision bug it was mistaken for; the phase's own cross-library sweep found and fixed exactly one real regression, Arrow's `flatMap` bridge host-class rename.**

## Performance

- **Tasks:** 2 (both `type="auto"`)
- **Files modified:** 8 fixture files (3 new fixtures' worth, 2 fixtures' setup/check/source rewritten) + 1 test file (`ArrowConsumerProofTest.kt`)
- **Completed:** 2026-10-24

## Accomplishments

- Confirmed, via a fresh cache-cleared `ConsumerFixtureFactoryTest` run, that `grep -cE "Toplevel definition (body|div|p) is defined in"` is **0** against the real, unmodified `kotlinx-html-jvm:0.12.0` jar -- the toplevel-collision diagnostic HTMLDSL-01 targets is gone end to end.
- Added `kotlinx-html-nested-chain-generic-body-root`: a real nested receiver-lambda chain (`createHTML(...).body(null, b => { b.div(null, d => { d.p(null, p => {...}) }) })`) that reaches `body` through its generic `TagConsumer`-receiver overload and `div`/`p` through their `FlowContent`-receiver overloads, all three names declared in more than one kotlinx-html source file -- compiles under `-Werror` and executes on a real JVM, measured value `true|true|true`. This is the phase's primary real-jar proof.
- Measured and classified a second, independent mechanism that blocks the ORIGINAL, pre-existing fixtures' literal call shape (`h.body(null) { (b: BODY) => ... }`, two curried argument lists): Kettle emits a default-argument function's defaulted trailing parameters as separate flat-arity overloads in ONE combined argument list, never curried, so Scala's own trailing-closure sugar resolves the first application alone against a shorter exact-arity overload before the intended full-arity one is ever reached. Confirmed via scalac's own real overload-enumeration error for `div`/`body`. This generalizes the already-disclosed, explicitly out-of-scope FIDELITY-01 `html`-block-overload mechanism (same root cause, previously observed only for zero leading arguments) -- not a new, unrelated gap, and not a reopening of the toplevel-collision bug.
- `kotlinx-html-nested-body-toplevel-collision` (unchanged call site, per the plan's own pin) is re-measured and re-pinned with the new, correct fragment ("method body in package kotlinx.html does not take more parameters"), its `description=` rewritten to explain the newly-measured mechanism and to point at the sibling fixture that proves the underlying resolution DOES work with the correct call shape.
- `kotlinx-html-div-toplevel-collision`'s `DivProbe.scala` was rewritten to the measured-correct single-argument-list call shape and now round-trips: `true|true` (classes supplied on the generic receiver; classes omitted on a concrete `FlowContent` receiver via a nested `div`).
- Added `kotlinx-html-generic-receiver-omitted-default-gap`, independently isolating the real, narrower, previously-predicted research gap: omitting a defaulted argument on the GENERIC `TagConsumer` receiver has literally no matching Scala overload (only `()`, `(classes)`, `(classes, block)` are derived -- never `(block)` alone), confirmed via scalac's own full overload-enumeration error.
- Explored and dropped (per the plan's own explicit fallback instruction) a third candidate fixture reaching `body` through a directly-constructed `HTML` receiver: blocked by an unrelated derived-constructor parameter-type mismatch (`TagConsumer[String]` vs. the derived constructor's bare, unparameterized `TagConsumer` second parameter), not by the toplevel collision -- reported as a new finding, never pinned as a kotlinx-html tripwire, never committed.
- Confirmed `kotlinx-html-block-overload-gap` (FIDELITY-01) is byte-for-byte unchanged (`git diff --stat` empty against this plan's base) and still red on `Required: String`.
- Fresh, cache-cleared full `:kettle-testkit:test` sweep found exactly one regression: `ArrowConsumerProofTest`'s `Result` `flatMap` bridge test read a per-file facade location (`arrow/core/Result$package$.class`) that 102-02's own general merge pass moved. Confirmed real via base-commit reproduction (passes on `ebff1d58`, fails only at HEAD) and located the real new host (`arrow/core/EitherKt$package$.class`, the facade whose name sorts first among `Either.kt`/`Ior.kt`/`Result.kt`'s three colliding `flatMap` overloads) via a direct probe against the real derived jar. Updated the test to read from the real measured host and rewrote its KDoc to state the measured fact instead of the old per-file collision claim.
- A combined `KotlinxDatetimeConsumerProofTest`/`ArrowConsumerProofTest`/`MultiFileFacadeFixtureTest` sweep on both the pre-phase base and HEAD showed zero `"Toplevel definition"` occurrences on either side -- no measured change for `KotlinxDatetimeConsumerProofTest`'s own narrative, which no live test method exercises anyway; its KDoc left untouched per the plan's own conditional trigger not firing.
- Final fresh, cache-cleared full `:kettle-testkit:test` run: **356 tests, 1 skipped (pre-existing, unrelated), 0 failures, 0 errors** -- `BUILD SUCCESSFUL`.

## Task Commits

1. **Task 1: Measure and flip the kotlinx-html toplevel-collision fixtures, add the nested-chain proof** - `5a3c8905` (test)
2. **Task 2: Fresh cache-cleared kettle-testkit sweep for cross-library effects of the merge pass** - `3b8a69af` (test)

_No plan-metadata commit yet -- this SUMMARY and STATE.md/ROADMAP.md updates are committed separately per the final_commit step._

## Files Created/Modified

- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/` (new) - the primary real-jar proof fixture, single-argument-list call shape, `true|true|true`.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/` (new) - isolated tripwire for the generic-receiver `$default`-erasure/no-matching-overload gap.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision/{setup.properties,expected.check}` - re-pinned with the newly-measured call-shape fragment; `NestedProbe.scala` itself untouched.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-div-toplevel-collision/{DivProbe.scala,setup.properties,expected.check}` - rewritten to the measured-correct call shape; now a real value assertion (`true|true`).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` - `Result` `flatMap` bridge test and its KDoc updated to the measured real host (`EitherKt$package$`).

## Decisions Made

See frontmatter `key-decisions` for the full, detailed list. In short: this plan deviated from the literal Scala source text drafted in its own plan file for the brand-new `NestedChainProbe.scala`/`DivProbe.scala` fixtures, because real measurement (not assumption) showed Kettle's actual derived call shape for a default-argument extension function is one combined argument list, never curried -- a call-shape fact the plan's own draft text did not anticipate. The pre-existing, explicitly pinned `NestedProbe.scala` fixture was left untouched as instructed and re-classified rather than flipped, since its own literal (curried) call shape genuinely still fails, just for a different, now-understood reason.

## Deviations from Plan

### Auto-fixed Issues (Rule 1 - plan's own drafted fixture source used an incompatible call shape)

**1. [Rule 1 - Bug in plan's own draft] NestedChainProbe.scala's drafted curried call shape does not match Kettle's real derived signature**

- **Found during:** Task 1, Step 1 (initial measurement run)
- **Issue:** The plan's own verbatim Step 1(c) source for the brand-new `NestedChainProbe.scala` used `createHTML(...).body(null) { (b: BODY) => b.div(null) { (d: DIV) => ... } }` (curried, two argument lists per call). Measured real error: `"method div in package kotlinx.html does not take more parameters"` -- the real Kettle-derived signature combines `classes` and `block` into ONE argument list after the receiver, never two curried lists.
- **Fix:** Rewrote the fixture source to the single-argument-list call shape (`body(null, (b) => { b.div(null, (d) => { ... }) })`), re-measured on the real jar: compiles under `-Werror` and executes, `true|true|true`.
- **Files modified:** `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/NestedChainProbe.scala`
- **Commit:** `5a3c8905`

**2. [Rule 1 - same mechanism, second fixture] DivProbe.scala's own curried call shape has the same mismatch**

- **Found during:** Task 1, Step 1 (initial measurement run)
- **Issue:** `DivProbe.scala`'s pre-existing (102-02-era) curried calls (`div("wrapper") { ... }` and `div { ... }`) both failed with real type-mismatch errors, not the toplevel-collision text they were written to pin. Root cause: the same call-shape mismatch as above, for a second independent tag name.
- **Fix:** Rewrote both statements to the single-argument-list shape, and moved `withoutClass` to a concrete `FlowContent` receiver (nested `div`), per the plan's own branch-1 contingency text, since the generic receiver's own omitted-classes call independently has no matching overload at all (see Deferred/Disclosed below). Re-measured: `true|true`.
- **Files modified:** `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-div-toplevel-collision/DivProbe.scala`
- **Commit:** `5a3c8905`

### Disclosed, unfixed findings (not Rule 1-3 auto-fixes; explicitly measured and reported, not pinned where the plan did not call for a pin)

**3. HTML-receiver `body` via direct construction is blocked by an unrelated derived-constructor parameter-type mismatch**

- **Found during:** Task 1, Step 2 branch (d)
- **Symptom:** `new HTML(new java.util.HashMap[String, String](), tc, null)` fails to compile: `Found: TagConsumer[String], Required: TagConsumer` -- the derived `HTML(Map<String,String>, TagConsumer<?>, String)` constructor's second parameter is mapped as a bare, unparameterized `TagConsumer`, which a real `TagConsumer[String]` value does not satisfy under Scala 3's own type rules.
- **Action taken:** Per the plan's own explicit instruction, tried the one allowed fallback (`HashMap` instead of `Collections.emptyMap`); it did not change the outcome (the blocker is on the `TagConsumer` parameter, not the `Map` parameter). The candidate fixture folder was deleted (it was never committed, so no call site is lost) rather than pinned as a kotlinx-html tripwire, since the blocker is unrelated to the toplevel collision.
- **Files not modified:** no fixture committed for this candidate.

**4. KotlinxDatetimeConsumerProofTest's UtcOffset/toLocalDateTime narrative: measured inconclusive, left as an open question**

- **Found during:** Task 2, Step 3
- **What was checked:** The plan's own prescribed 3-class combined sweep (`KotlinxDatetimeConsumerProofTest`/`ArrowConsumerProofTest`/`MultiFileFacadeFixtureTest`) showed `0` `"Toplevel definition"` occurrences on BOTH the pre-phase base (`ebff1d58`) and HEAD -- no measured change, because no live test method in `KotlinxDatetimeConsumerProofTest` actually calls the `offsetAt`/`offsetIn`/`toLocalDateTime` site its own KDoc narrates (that sub-check was explicitly "DROPPED" per the class's own pre-existing KDoc, well before this plan).
- **Extra check beyond the plan's own requirement:** A direct probe against the real derived `kotlinx-datetime-jvm` jar found that NO `$package$` class currently declares a callable `UtcOffset(...)` factory method at all (searched every derived `$package$` class's own method list for one starting with `UtcOffset(`). This neither confirms nor refutes the KDoc's specific historical collision claim -- it may mean the factory is exposed under a different JVM name/shape than expected, or that the collision this KDoc describes was never between literal `$package$` facades in the way `body`/`div`/`p` or Arrow's `flatMap` are.
- **Action taken:** Per the plan's own conditional trigger ("if the KDoc is now contradicted by measured output, update it"), which did not fire, the KDoc was left untouched. Reported here as an honest, unresolved finding rather than silently assumed either way, for 102-04 or a later pass to investigate if it matters.
- **Files not modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt`.

---

**Total deviations:** 2 auto-fixed (Rule 1, both the same root-cause call-shape mismatch in the plan's own drafted/pre-existing fixture sources) + 2 disclosed, unfixed findings (one dropped candidate fixture, one genuinely inconclusive measurement reported as open rather than resolved either way).
**Impact on plan:** The auto-fixes were both necessary to deliver the plan's own stated primary proof (the real-jar end-to-end resolution of `body`/`div`/`p`) using a call shape that actually compiles against the real jar; no scope creep. The disclosed findings widen 102-04's disclosure material without touching any file outside this plan's own `files_modified`.

## Cross-Library Effects (Task 2)

| Library | Test | Pre-phase outcome | HEAD outcome | "Toplevel definition" count before/after | Action taken |
|---|---|---|---|---|---|
| Arrow (`arrow-core-jvm:2.2.3`) | `ArrowConsumerProofTest > Arrow's Result flatMap bridge is runtime-backed with the correct descriptor` | PASS (reads `Result$package$`) | FAILED pre-fix (`no entry 'arrow/core/Result$package$.class'`), then PASS after reading the real new host | 0 / 0 (no toplevel-collision text involved; this is a facade-rename, not a merge-refusal) | Updated test to read `arrow/core/EitherKt$package$.class`; rewrote KDoc to the measured fact. Committed `3b8a69af`. |
| Arrow (same jar) | `AllLibrariesCollisionTest`, `CollectionsLoggingHtmlKoinCollisionTest` (cross-JAR collision checks) | PASS | PASS | n/a (these assert ABSENCE of collision; unaffected) | None needed. |
| kotlinx-datetime (`kotlinx-datetime-jvm:0.8.0`) | `KotlinxDatetimeConsumerProofTest` (all methods) | PASS | PASS | 0 / 0 (combined 3-class sweep) | None needed; KDoc narrative unexercised by any live test, left untouched (see Disclosed finding 4 above). |
| Multifile-class synthetic fixture | `MultiFileFacadeFixtureTest` (all methods) | PASS | PASS | 0 / 0 | None needed; this is a different, already-fixed mechanism (`@JvmMultifileClass` parts), untouched by this phase's own fix. |

Arrow's `flatMap` is now "measured co-located, Scala call unexercised" into `EitherKt$package$` (Either/Ior/Result-typed overloads together) -- no new Scala call test was added, per the plan's own explicit scope guard.

## Issues Encountered

- A session-limit reset interrupted this plan mid-Task-2 (after the Arrow fix was already measured, applied, and locally re-verified, but before the final full-suite confirmation run and the STATE/ROADMAP/SUMMARY bookkeeping). Resumed from the coordinator's own verified-on-disk state description; no work was redone, no file was re-edited unnecessarily.
- Running a filtered `--tests` Gradle invocation after a prior filtered invocation on the SAME module clears `build/test-results/test/` for classes not included in the new filter (Gradle's own `Test` task output-directory-clean behavior) -- the Step 3 cross-library comparison had to be re-run as one COMBINED 3-class filter (exactly as the plan itself specifies) rather than reusing the broader full-suite run's now-overwritten per-class XML files.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- HTMLDSL-01 is proven end-to-end on the real `kotlinx-html-jvm:0.12.0` jar: `body`/`div`/`p` all resolve from one derived package object, both generic and `FlowContent`-receiver overloads reachable, real JVM execution confirmed (`true|true|true`). `REQUIREMENTS.md` deliberately left untouched -- HTMLDSL-01 stays Pending; the closing plan (102-04) owns the tick.
- 102-04 should know, for its own disclosure/ROADMAP-premise-correction work:
  1. The literal `createHTML().html { body { p { ... } } }` SC3 shape named in the ROADMAP's own Success Criterion 3 is NOT fully reachable with a curried call -- but the underlying `body`/`div`/`p` resolution it was meant to demonstrate IS proven, via the single-argument-list call shape (`kotlinx-html-nested-chain-generic-body-root`). The ROADMAP's SC3 wording likely needs a premise correction naming the real call shape, not a reopening of HTMLDSL-01's own fix.
  2. A second, independent, newly-exposed mechanism (curried trailing-block sugar vs. Kettle's single-list default-argument overload shape) generalizes the already-disclosed FIDELITY-01 scope boundary; still out of scope to fix, but now understood to be broader than just `html`'s own block overload.
  3. The HTML-receiver-body-via-direct-construction finding (item 3 above) and the kotlinx-datetime UtcOffset/toLocalDateTime open question (item 4 above) are both new, disclosed, unfixed findings for `docs/FEATURE_PARITY.md` or a later pass.
  4. `ArrowModuleCompileSmokeTest`'s stale ratchet baseline (flagged by 102-02, not touched by this plan either -- `ARROW-COVERAGE-BASELINE.md` is still owned elsewhere) remains open.
- `ROADMAP.md` hand-edited (102-03 ticked `[x]`, Progress row advanced to "3/4 In Progress") and `STATE.md` hand-edited (`Current Position`, `Session Continuity`) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own standing discipline.

## Self-Check: PASSED

- Commits `5a3c8905` and `3b8a69af` both resolve in `git log` (confirmed via `git cat-file -e` at the time of this check).
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-chain-generic-body-root/` and `kotlinx-html-generic-receiver-omitted-default-gap/` both exist on disk with their three files each.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-html-receiver-body/` does NOT exist (confirmed deleted, never committed).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` contains `EitherKt\$package\$` and no longer contains `Result\$package\$.class` (re-checked this session via `grep`).
- This session's own fresh, cache-cleared `ConsumerFixtureFactoryTest` run showed `tests="91" skipped="0" failures="0" errors="0"`.
- This session's own fresh, cache-cleared full `:kettle-testkit:test` run showed `356` tests summed across all `TEST-*.xml` files, `1` skipped (pre-existing `ContextReuseCanaryTest` wall-clock test), `0` failures, `0` errors, and `BUILD SUCCESSFUL` in the console log.
- `git diff --stat 5a3c8905..HEAD -- '*/src/main/*'` is empty (re-checked this session).
- `git worktree list` shows only the main tree (both detached worktrees used during this plan's own measurement were removed and confirmed gone).
- `git status --short` shows no change to any file outside this plan's own committed set, beyond the pre-existing, explicitly out-of-scope dirty-tree noise named in this plan's own prompt (re-checked this session).

---
*Phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization*
*Completed: 2026-10-24*
