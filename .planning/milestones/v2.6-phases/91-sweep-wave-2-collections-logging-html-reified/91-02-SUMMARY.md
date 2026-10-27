---
phase: 91-sweep-wave-2-collections-logging-html-reified
plan: 02
subsystem: testing
tags: [kotlin-logging, oshai, reified-generics, kettle-testkit, scala3, scalac-compiler-bug]

# Dependency graph
requires:
  - phase: 89-foundation-candidate-lock-harness
    provides: "kotlinLoggingProbe Gradle Configuration, kettle.kotlinLoggingJvm.files system property, and the resolved zero-SLF4J/Logback/JUL-transitive sibling classpath (89-RESOLUTION-EVIDENCE.md)"
provides:
  - "KotlinLoggingRealLibraryConsumerProofTest.kt -- real kotlin-logging-jvm-8.0.4.jar derived through the production DerivedJarAssembler, re-confirmed non-reified call-site gate, and 6 value-asserted Scala-3 smoke assertions exercising both KotlinLogging.logger overloads"
  - "91-EVIDENCE-kotlin-logging.md -- re-confirmed javap -p reified-absence measurement, verbatim derivation report, call-site gate, smoke results table, one incidentally-found and pinned scalac-crash gap, and the template's own evidence row with a PARTIAL verdict"
affects: [91-05-closing-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Before trusting a research-predicted 'this library hits a reified refusal' framing, re-measure directly against the real cached jar's own javap -p output -- this plan's own re-confirmation overturned the ROADMAP's 'reified-inline-function boundary probe' framing for kotlin-logging 8.0.4: zero reified declarations exist anywhere in its public API."
    - "A real library's own runtime auto-detection logic can crash independent of Kettle when a probe's classpath deliberately omits an optional transitive (here: kotlin-logging's own bundled Slf4jLoggerFactory is unconditionally selected by detectLogger() even with zero real SLF4J on the classpath, crashing with NoClassDefFoundError) -- confirm this is genuine library behavior via a plain javac/java probe with zero Scala/Kettle involvement before trusting it, then look for the library's own documented escape hatch (here: the kotlin-logging-to-direct system property, found via javap -c on detectLogger()) rather than working around it inside Kettle."
    - "Assigning a mutable var property on a Kettle-derived Kotlin `object` from Scala 3 can crash scalac itself with an internal compiler assertion ('setter <name>_= entered in object <Owner> at undeclared phase getters'), escaping compilation entirely rather than surfacing as a plain -Werror diagnostic -- a genuine, disclosed Kettle gap, distinct from reading the same property (which compiles and runs cleanly)."

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt
    - .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlin-logging.md
  modified: []

key-decisions:
  - "Re-confirmed (not merely cited) the ROADMAP's own 'reified-inline-function boundary probe' framing is stale for kotlin-logging 8.0.4: javap -p against every public class and *Kt facade in the real jar found zero inline fun <reified T> declarations anywhere -- KotlinLogging.logger(String)/logger(() -> Unit) are both plain, non-generic methods, and the lambda-overload's name-resolution mechanism (KLoggerNameResolver) inspects the lambda's own compiled class name, never touching reification."
  - "Both smoke probes force the library's own documented 'kotlin-logging-to-direct' JVM system property (confirmed via javap -c on KotlinLoggingConfiguration.detectLogger()) before calling KotlinLogging.logger(...), after independently confirming via a plain Java probe (zero Scala/Kettle) that this probe's deliberately zero-SLF4J classpath makes the library's own auto-detection crash with NoClassDefFoundError on org/slf4j/LoggerFactory -- genuine library behavior, not a Kettle issue, and exactly the in-scope no-backend DirectLoggerFactory path this plan's own scope note calls correct."
  - "Found and pinned (not fixed, per this milestone's binding scope override) an unplanned, incidental Kettle gap: assigning the derived KotlinLoggingConfiguration object's mutable var property (KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory) from Scala 3 crashes scalac with an internal compiler assertion. Verdict is PARTIAL, driven only by this one disclosed, out-of-plan gap -- all 6 planned smoke assertions pass cleanly without ever touching the buggy setter."

patterns-established:
  - "A real library's own classpath-detection bug (confirmed independent of Kettle) and a genuine Kettle derivation/compiler gap can both surface while building a single smoke test; disambiguate each one with its own minimal, Kettle-free reproduction before deciding whether to work around it (library behavior) or disclose-and-pin it (Kettle gap)."

requirements-completed: [COMMUNITY-08]

# Metrics
duration: ~70min active tool-calling (includes rebasing a stale worktree onto the shared Phase 89-91 base before any Gradle wiring existed)
completed: 2026-10-20
---

# Phase 91 Plan 02: kotlin-logging real-library consumer proof Summary

**The real, unmodified kotlin-logging-jvm-8.0.4.jar derives cleanly through the production
DerivedJarAssembler; its logger-factory surface is re-confirmed to carry zero reified declarations
(overturning the ROADMAP's own stale "reified-inline-function boundary probe" framing), both
`KotlinLogging.logger` overloads pass 6 real value-asserted Scala-3 smoke assertions, and one
incidentally-found, unrelated scalac internal-compiler-assertion crash is pinned and disclosed rather than
fixed -- verdict PARTIAL, driven only by that one out-of-plan gap.**

## Performance

- **Duration:** ~70 min of active tool-calling (includes fast-forwarding this worktree's stale branch,
  which predated Phase 89's Gradle wiring and Phase 90/91's planning docs, onto the shared base all three
  sibling wave-2 worktrees already had)
- **Completed:** 2026-10-20
- **Tasks:** 2/2 completed
- **Files modified:** 2 (both created)

## Accomplishments
- Re-confirmed, by direct `javap -p` against every public class and `*Kt` facade in the real, cached
  `kotlin-logging-jvm-8.0.4.jar`, that the ROADMAP's own "reified-inline-function boundary probe" framing
  is stale for this version: zero `inline fun <reified T>` declarations exist anywhere in the library's
  public API. `KotlinLogging.logger(String)`/`logger(() -> Unit)` are both plain, non-generic methods; the
  lambda overload's name-resolution mechanism (`KLoggerNameResolver`) inspects the lambda's own compiled
  class name, never touching reification.
- Derived the real jar through the production `DerivedJarAssembler` (headline jar only;
  `kotlin-stdlib-2.4.20`/`annotations-13.0` classpath-only, zero extra Kotlin-`@Metadata` siblings),
  measured its full report (52 `frontEndDiagnostics` -- all against the library's own out-of-scope
  bundled SLF4J/Logback bridge classes or `module-info`, 2 library-wide `skipped`, 4 library-wide
  `mapperUnsupported`), and gated every smoke-probe call site (`logger`, `getName`, `isInfoEnabled`)
  against the report -- zero related entries, correctly disambiguated from a same-named but unrelated
  `Slf4jMarker.getName` DELEGATION diagnostic via its `location` field.
- Wrote two real Scala 3 `-Werror`-compiled, real-JVM-executed smoke probes (6 value assertions total, all
  passing): `NamedProbe` calls `KotlinLogging.logger("kettle.wave2.named")` and asserts the resolved name,
  non-blank state, and INFO-enabled state; `LambdaProbe` calls `KotlinLogging.logger(() => ())` and asserts
  its name resolves from the lambda's OWN compiled Scala class (`kettle.consumer.kotlinlogging.LambdaProbe`)
  and differs from the explicit-string case -- the real "boundary probe" mechanism the ROADMAP's wording
  names, confirmed to work correctly on ordinary, non-reified grounds.
- Found and independently confirmed (via a plain `javac`/`java` probe against the same two cached jars,
  zero Scala/Kettle involvement) that this probe's deliberately zero-SLF4J classpath makes the library's
  own `KotlinLoggingConfiguration.detectLogger()` auto-detection crash with
  `NoClassDefFoundError: org/slf4j/LoggerFactory` -- genuine library behavior, not a Kettle defect. Both
  smoke probes instead force the library's own documented `kotlin-logging-to-direct` system property
  (confirmed via `javap -c`) to reach the in-scope, no-backend `DirectLoggerFactory` path this plan's own
  scope note names as correct.
- Found and pinned (per this milestone's binding scope override: disclosed, not fixed) a genuine,
  unplanned Kettle gap: assigning the derived `KotlinLoggingConfiguration` object's mutable
  `var loggerFactory` property from Scala 3 crashes `scalac` itself with an internal compiler assertion
  (`assertion failed: setter loggerFactory_= entered in object KotlinLoggingConfiguration at undeclared
  phase getters`), escaping compilation as a bare `AssertionError` wrapped in a
  `java.lang.reflect.InvocationTargetException` -- never a plain `-Werror` diagnostic. Pinned as a fourth
  test (`SetterGapProbe`) asserting the exact exception class and measured message fragment.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the flat kotlin-logging proof class, re-confirm the no-reified-call-site finding, derive the real jar, and gate the smoke call sites against the report** - `f5400e92` (test)
2. **Task 2: Value-asserted Scala smoke tests for KotlinLogging.logger(String)/logger{} and the lambda-class-name resolution mechanism; record the verdict** - `0ef1e1b7` (test)

Per the standing project override for this milestone, no separate plan-metadata commit touches
STATE.md/ROADMAP.md/REQUIREMENTS.md and no `gsd-tools` state-mutating subcommand was invoked -- the
coordinator applies shared bookkeeping centrally after merging this wave's parallel worktrees.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class: `derive()` helper printing the full report, a call-site gate test, two
  value-asserted Scala-3 smoke `@Test`s (`NamedProbe`, `LambdaProbe`), and one pinned-gap `@Test`
  (`SetterGapProbe`)
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlin-logging.md` -
  Re-confirmed `javap -p` reified-absence measurement with the full `KotlinLogging`/`KLogger` excerpt,
  verbatim derivation report, call-site gate rationale, 6-row smoke results table, the one incidentally
  -found and disclosed gap, and the template's own `## Evidence row` with the
  `KOTLIN-LOGGING-VERDICT: PARTIAL` line

## Decisions Made
- Treat the setter-assignment scalac crash as outside this plan's own 6 planned assertions (it was found
  incidentally while building the smoke probes, never named by the plan or research), but still disclose
  it per the milestone's binding scope override rather than silently working around it without a trace --
  pinned as its own named test, and the verdict is PARTIAL to reflect it honestly rather than rounding up
  to FULL PASS.
- Scope the `frontEndDiagnostics` call-site-gate check to each diagnostic's own `subject` AND `location`
  fields, excluding the library's own out-of-scope bundled SLF4J/Logback/JUL bridge files -- a bare
  substring/name match on `getName` would have produced a false positive against `Slf4jMarker.kt`'s own
  unrelated DELEGATION-member diagnostic (same bare name, different declaration), mirroring Phase 90's own
  `KotlinModule`/`Extensions.registerKotlinModule` false-positive lesson.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking issue] Fast-forwarded this worktree's stale branch onto the shared Phase 89-91 base**
- **Found during:** session start, before Task 1
- **Issue:** This worktree's branch (`worktree-agent-a8d105baabdfb9a7e`) was still at the Phase 88 tip; it
  predated Phase 89's `kotlinLoggingProbe` Gradle wiring and Phase 90/91's planning docs entirely (neither
  `.planning/phases/91-...` nor `kettle.kotlinLoggingJvm.files` existed in this worktree), while all three
  sibling wave-2 worktrees were already at the shared base commit `cc61b4c2`.
- **Fix:** Confirmed `git merge-base --is-ancestor HEAD cc61b4c2` (a clean fast-forward, zero divergent
  commits), confirmed `git status` was clean, then `git merge --ff-only cc61b4c2`.
- **Files modified:** none of this plan's own files; a pure fast-forward merge of already-committed,
  already-reviewed upstream history.
- **Verification:** `kettle-testkit/build.gradle.kts` afterward contained the `kotlinLoggingProbe`
  Configuration and system-property wiring; `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-02-PLAN.md`
  existed and matched the plan text in this prompt.
- **Committed in:** not a new commit -- a fast-forward of pre-existing history already committed upstream.

**2. [Rule 1 - bug in this plan's own test code] Switched from `.loggerFactory = DirectLoggerFactory` to the library's own `kotlin-logging-to-direct` system property to reach the in-scope no-backend path**
- **Found during:** Task 2, while building `NamedProbe`
- **Issue:** The original approach (set `KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory`
  from the derived Scala object before calling `KotlinLogging.logger(...)`) crashed `scalac` with the
  internal-compiler-assertion gap described above -- not usable as a workaround at all.
- **Fix:** Measured (via a plain Java probe, zero Kettle/Scala) that the library's own
  `KotlinLoggingConfiguration.detectLogger()` already checks a documented `kotlin-logging-to-direct` JVM
  system property before falling through to its buggy SLF4J auto-detection; both probes now call
  `System.setProperty("kotlin-logging-to-direct", "true")` (a plain `java.lang.System` call, touching
  nothing Kettle derives) before any `KotlinLogging.logger(...)` call.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt`
- **Verification:** Both smoke probes compile and run green with real, measured values; the setter crash
  itself is separately pinned as `SetterGapProbe` rather than silently avoided without a trace.
- **Committed in:** `0ef1e1b7` (Task 2 commit)

---

**Total deviations:** 1 pre-Task-1 worktree-sync fast-forward (no file changes of this plan's own), 1
in-band test-code fix (switching the workaround mechanism after finding it hit a separate, disclosed
engine gap). The engine gap itself (the setter crash) is NOT a "fix" under Rule 1/Rule 3 -- it is disclosed
and pinned per this milestone's binding scope override, exactly as required.
**Impact on plan:** Neither deviation touched `*/src/main/*`, any `*.gradle.kts`, or `docs/`. Both are
confined to this plan's own two `files_modified` files (or, for the fast-forward, to no new file content
at all).

## Issues Encountered
- This worktree's branch did not contain Phase 89's Gradle wiring or Phase 90/91's planning docs at
  session start (see Deviation 1) -- resolved by a clean fast-forward before any Task 1 work began.
- `KotlinLoggingConfiguration.loggerFactory`'s getter reads cleanly from Scala; only the setter crashes
  `scalac`. This asymmetry (read works, write crashes) is the exact shape recorded in the pinned
  `SetterGapProbe` and the evidence file's "Gaps found" section.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `91-EVIDENCE-kotlin-logging.md` carries the template §10 evidence row and a single
  `KOTLIN-LOGGING-VERDICT: PARTIAL` line, ready for `91-05`'s closing disclosure to cite directly (the
  `KotlinLoggingConfiguration.loggerFactory` setter crash as the one `docs/FEATURE_PARITY.md` Known-gap row
  this library contributes).
- This plan touched only its own two `files_modified` files, confirmed via `git diff --stat` against
  `*/src/main/*`, `*.gradle.kts`, and `docs/` all returning empty across both task commits.
- No blockers for sibling wave-2 plans (91-01 kotlinx-collections-immutable, 91-03 kotlinx-html, 91-04
  koin-core): disjoint `files_modified`, no shared fixture touched.
- The `KotlinLoggingConfiguration.loggerFactory` setter-assignment scalac-crash pattern (assigning a
  mutable `var` property on a derived Kotlin `object` from Scala) is worth flagging as a general,
  not-library-specific Kettle gap candidate for a future fix milestone, since it is unlikely to be unique
  to this one property.

---
*Phase: 91-sweep-wave-2-collections-logging-html-reified*
*Completed: 2026-10-20*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlin-logging.md
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-02-SUMMARY.md
- FOUND commit: f5400e92
- FOUND commit: 0ef1e1b7
