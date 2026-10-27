---
phase: 86-nothing-to-void-erasure
plan: 02
subsystem: emitter
tags: [arrow, raise-dsl, jvm-descriptors, runtime-backing, consumer-proof, docs]

# Dependency graph
requires:
  - phase: 86-01
    provides: kotlincHost erasure mode, KOTLINC_HOST_ALIASES table, host/facade descriptorsOf split,
      CHECKCAST bridge in ModuleFacadeRuntimeBacking, the .kettle-backing sidecar hostdesc token
provides:
  - "Measured confirmation that the real arrow-core-jvm:2.2.3 jar's getValue/raise Nothing-typed skips are
    gone post-fix, with the 8 unrelated skips pinned present and unchanged"
  - "A real Scala 3 consumer call through Arrow's own context-parameter raise, executing on a real JVM"
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected to the measured boundary"
  - "ERASURE-02 Complete"
affects: [phase-88-raise-dsl-reach]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A narrow marker-substring constant pins a measured skip-list entry's absence/presence rather than
      asserting on d.skipped.size, so an unrelated future skip doesn't silently break the pin"
    - "A Kotlin test borrows a sibling module's own real compiled class via Class.forName(...)
      .protectionDomain.codeSource.location to extend a consumer-proof classpath, mirroring
      SuspendAbiConstructionAcceptanceTest's own kettleRuntimeJar pattern"

key-files:
  created:
    - .planning/phases/86-nothing-to-void-erasure/86-GATE-EVIDENCE.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt
    - kettle-testkit/src/arrowGlueFixture/kotlin/com/example/arrowglue/ArrowGlue.kt
    - kettle-testkit/build.gradle.kts
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/phases/86-nothing-to-void-erasure/86-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Added testImplementation(project(\":kettle-runtime\")) to kettle-testkit/build.gradle.kts (test-only,
    not production): the facade package object carrying raise also carries an unrelated suspend sibling
    (bind), whose pickled signature references kettle-runtime's CoroutineSuspended marker type, so scalac
    needs it on the classpath to resolve the facade at all -- even though the consumer never calls bind"
  - "Recorded the Nothing-typed class/interface-member gap (including implementing/calling Arrow's own
    Raise.raise directly) as a measured, named Known gap rather than folding it into ERASURE-02's own fix
    -- it is a structurally different mechanism (no class/interface-member forwarder path exists at all)"
  - "Added a dated Note under Phase 88's own ROADMAP section naming this residual, since Phase 88's Raise
    DSL usability goal may need a Scala type to implement Raise.raise itself -- without changing Phase 88's
    requirements or success criteria"

requirements-completed: [ERASURE-02]

# Metrics
duration: ~2h (including the ~50min single-leg closing gate)
completed: 2026-10-17
---

# Phase 86 Plan 2: Nothing-to-Void Erasure (Arrow re-measurement and close) Summary

**Re-measured the real arrow-core-jvm:2.2.3 jar before/after 86-01's fix (10-entry pre-fix skip list with 2 Nothing$-naming entries gone post-fix, 8 unrelated entries unchanged), drove a real Scala 3 consumer through Arrow's own context-parameter `raise` on a real JVM, corrected the stale docs boundary, and closed Phase 86 with a PASS (disclosed) gate.**

## Performance

- **Duration:** ~2h (Task 1-2 active work plus a ~50-minute single-leg closing gate)
- **Tasks:** 3 (Arrow re-measurement + consumer proof, docs correction, gate + bookkeeping)
- **Files modified:** 9 (2 test/fixture files, 1 build file, 2 docs files, 4 planning/bookkeeping files) + 1 new gate-evidence file

## Accomplishments

- Measured the real pre-fix and post-fix `arrow-core-jvm:2.2.3` derivation skip lists by temporarily
  reverting 86-01's five production files to the Task-2 fix commit's parent, clearing the consumer cache,
  and re-deriving — then restoring and re-deriving again. Pre-fix: 10 entries, exactly 2 naming
  `Lscala/runtime/Nothing$;` (`RaiseKt.getValue`, `RaiseContextualKt.raise`). Post-fix: the other 8,
  byte-identical, confirmed programmatically — zero new entries, zero `Nothing$`-naming entries.
- Added `RAISE_GET_VALUE_NOTHING_SKIP_MARKER`/`RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER` (absence pins)
  and `UNRELATED_RAISE_DSL_SKIP_MARKERS` (an explicit 8-entry presence/no-growth guard, not a silent
  ignore) to `ArrowConsumerProofTest.kt`.
- Added a test reading the derived facade's `RaiseKt$package$.getValue`/`RaiseContextualKt$package$.raise`
  descriptors directly via `ClassFileFacts`, confirming each keeps the scalac-erased `Nothing$`-typed shape
  a real Scala call site links against.
- Added `ArrowGlue.kt`'s `throwingRaise(): Raise<String>` (a Kotlin-implemented `Raise` that throws instead
  of short-circuiting) and a new consumer test driving a real `-Werror` Scala 3 compile through
  `arrow.core.raise.context.raise(using throwingRaise())("boom")`, executing on a real JVM and confirmed via
  a compiled-class reference check (`ClassFileFacts.referencesFrom`) to resolve to the package-facade
  `raise`, never the `Raise` interface's own abstract member.
- Corrected `docs/FEATURE_PARITY.md` (removed the stale `Nothing`-erasure Known-gap bullet, extended the
  bounded-method-type-parameter supported row, added two measured residual bullets) and `docs/SUPPORT.md`
  (moved `getValue`/context `raise` into the working list, named the class/interface-member residual).
- Ran the single-leg closing gate (`./gradlew build --continue`, 49m 8s): the same 5 pre-existing failure
  clusters as Phases 83/84/85, each freshly reproduced on this phase's own pre-phase base commit
  `57db84f8` in a disposable worktree — none touch this phase's surface.
- ERASURE-02 ticked Complete, refined to what actually shipped; `REQUIREMENTS.md` coverage footer now 5/8.

## Task Commits

1. **Task 1: Re-measure real Arrow; pin the Nothing skips absent, the unrelated skips present, and a real Scala raise call** - `45d57dc5` (test)
2. **Task 2: Correct docs to the measured boundary** - `f35d96e1` (docs)
3. **Task 3: Single-leg closing gate, gate evidence, ERASURE-02 tick, bookkeeping** - (this commit, immediately following)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` — new skip markers, 3 new test methods, stale KDoc narrative corrected
- `kettle-testkit/src/arrowGlueFixture/kotlin/com/example/arrowglue/ArrowGlue.kt` — `throwingRaise()` helper
- `kettle-testkit/build.gradle.kts` — `testImplementation(project(":kettle-runtime"))`, a blocking-issue deviation fix
- `docs/FEATURE_PARITY.md` / `docs/SUPPORT.md` — corrected to the measured boundary
- `.planning/phases/86-nothing-to-void-erasure/86-GATE-EVIDENCE.md` — new, single-leg closing gate evidence
- `.planning/phases/86-nothing-to-void-erasure/86-VALIDATION.md` — closed, Scope Decision added
- `.planning/REQUIREMENTS.md` / `.planning/ROADMAP.md` / `.planning/STATE.md` — hand-edited bookkeeping

## Decisions Made

See `key-decisions` in the frontmatter above. In short: fix the test-classpath gap (kettle-runtime) rather
than avoid the real consumer call; record the class/interface-member Nothing gap as a named residual
instead of silently absorbing or fixing it; flag it for Phase 88 without touching Phase 88's own scope.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `kettle-testkit` lacked `kettle-runtime` on its test classpath**
- **Found during:** Task 1, while proving the real context-parameter `raise` consumer call.
- **Issue:** The first compile attempt failed with `Cannot resolve reference to type
  dev.kettle.runtime.type.CoroutineSuspended. The classfile defining the type might be missing from the
  classpath.` The facade package object carrying `raise` (`arrow.core.raise.context.RaiseContextualKt$package$`)
  also carries an unrelated suspend sibling (`bind`), whose pickled TASTY signature references
  kettle-runtime's `CoroutineSuspended` opaque-type marker. Resolving the facade at all — even to call only
  the non-suspend `raise` member — forces scalac to decode the whole object's member signatures, including
  `bind`'s.
- **Fix:** Added `testImplementation(project(":kettle-runtime"))` to `kettle-testkit/build.gradle.kts`
  (mirroring the identical, already-sanctioned pattern in `kettle-compiler-plugin/build.gradle.kts`'s own
  `kettlePluginTestDeps`), then located the real jar via `Class.forName("dev.kettle.runtime
  .FutureContinuation").protectionDomain.codeSource.location.toURI()` and added it to the one test's
  `extraRuntimeJars`.
- **Files modified:** `kettle-testkit/build.gradle.kts`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`.
- **Verification:** The targeted test went from a compile-time classpath error to PASSED; the full
  `ArrowConsumerProofTest` + `ArrowGlueFixtureHygieneTest` suite (19 methods) stayed green afterward.
- **Committed in:** `45d57dc5`

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Necessary to make the real-library `raise` consumer proof real rather than impossible to
compile — a test-infra-only classpath addition, no production source touched, no scope creep beyond this
plan's own file list intent.

## Issues Encountered

- A subtle Kotlin stdlib trap while wiring the extra classpath entry: `derived.extraRuntimeJars + kettleRuntimeJar`
  silently resolved to the `List<Path>.plus(elements: Iterable<Path>)` overload instead of `plus(element: Path)`,
  because `java.nio.file.Path` itself implements `Iterable<Path>` (its own path segments) — the jar path got
  spread into its individual filesystem-segment strings instead of appended as one element. Caught via a
  debug println showing the corrupted classpath list, fixed by wrapping in `listOf(kettleRuntimeJar)`.

## Residuals (measured, not fixed, named per this plan's own scope guards)

- A `Nothing`-typed member of a Kotlin class or interface has no forwarder at all, including implementing or
  calling Arrow's own `Raise.raise` interface member directly. Recorded in `docs/FEATURE_PARITY.md`'s
  Known-gaps and in a dated Note under Phase 88's own ROADMAP section (Phase 88's requirements/success
  criteria left untouched).
- A Kotlin `Nothing?` parameter stays typed as Scala `Nothing`, not `Null` — a Scala caller cannot pass
  `null` directly (owned by `Scala3TypeMapping.kt`, untouched per this phase's own scope guard).
- The 8 unrelated pre-fix skip entries (`kotlin.Result` direct-position, `RaiseContextualKt.bind` ambiguity)
  are owned by Phase 88 (`VALCLASS-12`/`RAISE-01`) — pinned present and unchanged, not fixed here.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 87 (Default-Argument Arbitrary-Subset Omission, DEFARG-06) already has its research, validation
  strategy, and 3 plans drafted by a separate, concurrent process that committed into this same working
  tree while this plan's gate ran (`b4db2659`, `62bfeec9`, `6fbc5881`, `d7bc9017`) — confirmed docs-only, no
  `*/src/main/*` file touched, so this plan's own gate result is unaffected by it.
- No blockers. `git status --short` at close shows only the pre-existing untracked
  `.planning/phases/{38,39,40,40.1,57}-*` directories.

---
*Phase: 86-nothing-to-void-erasure*
*Completed: 2026-10-17*

## Self-Check: PASSED

Both cited commits (`45d57dc5`, `f35d96e1`) resolve in `git log --oneline --all`. Every cited key file
exists on disk, confirmed in this session. `86-GATE-EVIDENCE.md` quotes `BUILD FAILED in 49m 8s` and
`PHASE86-GATE: PASS (disclosed)`, matching this session's own gate log.
