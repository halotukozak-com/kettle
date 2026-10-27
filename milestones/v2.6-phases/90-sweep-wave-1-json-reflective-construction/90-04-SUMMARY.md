---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 04
subsystem: testing
tags: [jackson, jackson-module-kotlin, kotlin-reflect, reified-generics, kettle-testkit, scala3]

# Dependency graph
requires:
  - phase: 90-sweep-wave-1-json-reflective-construction
    provides: "reflectiveTargetFixture Gradle source set (kettle.reflectivetarget.Widget(name, priority=5)) and its measured kotlin-reflect compatibility verdict (90-01)"
provides:
  - "JacksonModuleKotlinRealLibraryConsumerProofTest.kt -- real jackson-module-kotlin-2.22.4.jar derived through the production DerivedJarAssembler, gated call sites, and 8 value-asserted Scala-3 smoke assertions"
  - "90-EVIDENCE-jackson-module-kotlin.md -- measured call shapes, verbatim derivation report, call-site gate, reified-family disclosure, smoke results, gaps, and the template's own §10 evidence row"
affects: [90-06-closing-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "List<Path> + Path is a real Kotlin pitfall: java.nio.file.Path implements Iterable<Path> (its own path-name elements), so the stdlib's Iterable<T>.plus(Iterable<T>) overload wins over plus(T) and silently flattens the single Path into its segments. Always wrap a lone Path in listOf(...) before appending to a List<Path>."
    - "Measure a research-predicted library behavior with an independent, Kettle-free plain-jshell probe against the real jars before trusting the prediction in a value assertion -- confirms whether a surprising result is a Kettle gap or genuine library behavior."

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-jackson-module-kotlin.md
  modified: []

key-decisions:
  - "Gate the headline call sites (KotlinModule.Builder/enable/isEnabled/build, KotlinFeature.NullIsSameAsDefault) by matching a mapperUnsupported entry's declaration OWNER only (text before the first '.'), never a bare substring -- Extensions.registerKotlinModule's own member name itself contains the substring 'KotlinModule', which a naive .contains(...) check wrongly flagged as a false positive (caught and fixed before committing)."
  - "The one ambiguous 'Extensions.jacksonObjectMapper' mapperUnsupported entry is the ONE-ARG overload's own default-elided forwarder colliding with the real zero-arg overload, not a refusal of the zero-arg jacksonObjectMapper() function Task 2 calls -- confirmed by the entry's own reason text and by Task 2's real compile+run of that exact spelling succeeding."
  - "Corrected the research's NullIsSameAsDefault prediction (explicit JSON null -> Kotlin default 5) to the measured reality (explicit null on a non-nullable primitive Int coerces to the Java primitive default 0, via plain jackson-databind's own null-to-primitive handling, before NullIsSameAsDefault's missing-property logic would apply) -- confirmed independent of Kettle via a plain Java/jshell probe against the real jars with zero Scala/Kettle involvement, so this is genuine library behavior, not a taxonomy-3 Kettle runtime gap."

patterns-established:
  - "Before trusting a research-file's predicted call-site value, reproduce it (or its surprise) via a Kettle-free plain Java/jshell probe against the real pinned jars -- disambiguates 'real library behavior' from 'Kettle derivation gap' before locking in a value assertion."

requirements-completed: [COMMUNITY-04]

# Metrics
duration: ~90min active tool-calling across a session restart and a limit reset (see Issues Encountered)
completed: 2026-10-19
---

# Phase 90 Plan 04: jackson-module-kotlin reflective default-aware construction Summary

**The real, unmodified jackson-module-kotlin-2.22.4.jar derives cleanly through the production
DerivedJarAssembler; its `jacksonObjectMapper()` facade and `KotlinModule.Builder`-constructed module both
apply the Kotlin constructor default via `kotlin-reflect` when called from a real Scala 3 consumer, while
the library's entire reified `readValue<T>` family is named and disclosed as the permanent
`REIFIED_TYPE_PARAMETER` boundary -- verdict PARTIAL, driven only by that disclosed, expected gap.**

## Performance

- **Duration:** ~90 min of active tool-calling (spread across a session restart mid-Task-1-draft and a
  later context-limit reset mid-Task-2-write; no rework was lost at either checkpoint, confirmed by
  re-reading the on-disk draft each time before continuing)
- **Completed:** 2026-10-19
- **Tasks:** 2/2 completed
- **Files modified:** 2 (both created)

## Accomplishments
- Derived the real `jackson-module-kotlin-2.22.4.jar` through the production `DerivedJarAssembler`
  (headline jar only; `jackson-databind`/`jackson-core`/`jackson-annotations` and
  `kotlin-reflect-2.1.21`/`kotlin-stdlib-2.4.20`/`annotations-13.0` classpath-only), measured its full
  report (6 `frontEndDiagnostics`, 0 `skipped`, 22 `mapperUnsupported`), and gated every headline-jar member
  the smoke tests call (`KotlinModule.Builder`'s constructor/`enable`/`isEnabled`/`build`,
  `KotlinFeature.NullIsSameAsDefault`) -- zero related entries anywhere in the report.
- Named and measured the reified-generics family precisely: 19 located `mapperUnsupported` entries
  (`readValue`/`readValues`/`readValueTyped`/`readValuesTyped`/`treeToValue`/`convertValue`/`addMixIn`/
  `configOverride`/`jacksonTypeRef`, one per overload), each tagged `REIFIED_TYPE_PARAMETER`/`FUTURE-01`,
  disclosed as a permanent, unreachable-from-Scala boundary -- never called from this consumer.
- Wrote two real Scala 3 `-Werror`-compiled, real-JVM-executed smoke probes (8 value assertions total):
  Probe A calls the derived `jacksonObjectMapper()` package facade, confirms the Kotlin constructor default
  (`priority=5`) applies on an omitted JSON field, round-trips `writeValueAsString`, and asserts the
  registered-module-id string; Probe B builds a `KotlinModule` via `KotlinModule.Builder().enable(...)`,
  registers it on a plain `ObjectMapper`, and asserts `isEnabled`, the real (corrected) priority value, data
  class structural equality, and the inherited `Module.getModuleName()`.
- Found and fixed a real `List<Path> + Path` pitfall mid-execution: `java.nio.file.Path` implements
  `Iterable<Path>` (its own path-name segments), so Kotlin's stdlib picked
  `Iterable<T>.plus(elements: Iterable<T>)` over `plus(element: T)` and silently flattened the fixture jar's
  single `Path` into its individual directory-name strings on the classpath -- diagnosed via a bisection
  debug test, fixed with an explicit `listOf(fixtureJar)` wrap at all four call sites.
- Found and corrected a real research-prediction mismatch: `90-RESEARCH.md` predicted
  `KotlinFeature.NullIsSameAsDefault` would substitute the Kotlin default (`5`) for an explicit JSON `null`;
  measured reality (confirmed independent of Kettle via a plain Java/`jshell` probe against the real jars)
  is that a non-nullable primitive `Int` explicit `null` coerces to `0` via plain `jackson-databind`'s own
  null-to-primitive handling first. Corrected the test's expected values and recorded the finding in
  evidence as genuine library behavior, not a Kettle gap.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the flat jackson-module-kotlin proof class, derive the real jar, gate the call sites, and record the reified family** - `7a5e3750` (test)
2. **Task 2: Value-asserted Scala smoke tests for jacksonObjectMapper() and KotlinModule.Builder default-aware construction; record the verdict** - `c0659451` (test)

Per the standing project override for this milestone, no separate plan-metadata commit touches
STATE.md/ROADMAP.md/REQUIREMENTS.md and no `gsd-tools` state-mutating subcommand was invoked -- the
coordinator applies shared bookkeeping centrally after merging this wave's parallel worktrees.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class: `derive()` helper printing the full report, a call-site gate test, and two
  value-asserted Scala-3 smoke `@Test`s (`FacadeProbe`, `BuilderProbe`)
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-jackson-module-kotlin.md` -
  Measured `javap` call shapes, verbatim derivation report, call-site gate rationale, reified-family
  disclosure, 8-row smoke results table (with the two corrected B2/B3 values and their measurement
  rationale), gaps-found section, and the template §10 evidence row with the `JACKSON-MODULE-KOTLIN-VERDICT:
  PARTIAL` line

## Decisions Made
- Gate `d.mapperUnsupported` entries by declaration OWNER only (`declarationName.substringBefore('.')`),
  never a bare `.contains(...)` substring match -- caught a real false positive
  (`Extensions.registerKotlinModule` containing the substring `"KotlinModule"`) before it could hide a
  genuine future regression behind an overly loose check.
- Treat the single ambiguous `Extensions.jacksonObjectMapper` `mapperUnsupported` entry as pertaining to
  the ONE-ARG overload's default-elided forwarder (per its own reason text), not the zero-arg function Task
  2 actually calls, and let Task 2's own real compile+run be the authoritative confirmation rather than a
  stricter string match alone.
- Keep the data-class equality assertion (B3) meaningful by comparing against the *measured* priority
  (`Widget("n", 0)`) rather than asserting `false` against the originally-predicted `Widget("n", 5)` --
  still a real, honest value assertion, just corrected to match reality.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed a `List<Path> + Path` classpath-flattening bug in the test's own smoke probes**
- **Found during:** Task 2 (first `-Werror` compile attempt for both smoke probes failed with "value
  reflectivetarget is not a member of kettle")
- **Issue:** `siblings + fixtureJar` (and `listOf(d.jar) + siblings + fixtureJar`) resolved to Kotlin's
  `Iterable<T>.plus(elements: Iterable<T>)` overload instead of `plus(element: T)`, because
  `java.nio.file.Path` itself implements `Iterable<Path>` (yielding its own path-name segments). This
  silently flattened the fixture jar's single `Path` into its individual directory-name strings on the
  classpath, so `kettle.reflectivetarget.Widget` was never actually resolvable.
- **Fix:** Diagnosed via a throwaway bisection debug test (created, used, then deleted before committing,
  per the project's root-cause-probe discipline) that isolated the exact siblings subset and printed the
  flattened list directly. Wrapped the lone `Path` in `listOf(fixtureJar)` at all four call sites
  (two compile-classpath builds, two `extraRuntimeJars` builds).
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt`
- **Verification:** Both smoke `@Test`s compile and run green; `git diff -- <debug file>` empty (the
  throwaway `ZZDebugProbeTest.kt` was deleted, never committed).
- **Committed in:** `c0659451` (Task 2 commit)

**2. [Rule 1 - Bug, scoped to the test's own expected values, not production code] Corrected the
`NullIsSameAsDefault` smoke assertion's expected values to match measured reality**
- **Found during:** Task 2 (Probe B's smoke assertions failed against the research-predicted values)
- **Issue:** The plan's own source (mirroring `90-RESEARCH.md`) predicted an explicit JSON `null` for the
  Kotlin-defaulted `priority: Int = 5` parameter would, with `NullIsSameAsDefault` enabled, substitute the
  Kotlin default (`5`). Measured actual behavior is `0`.
- **Fix:** Reproduced the exact same `isEnabled=true, priority=0` result via an independent plain
  Java/`kotlin-reflect` `jshell` session against the real cached jars, with zero Kettle or Scala
  involvement, confirming this is genuine `jackson-module-kotlin` library behavior (a non-nullable
  primitive `Int`'s explicit JSON `null` is coerced by plain `jackson-databind`'s own null-to-primitive
  handling before `NullIsSameAsDefault`'s own missing-property logic would apply), not a Kettle derivation
  or runtime defect. Corrected the test's expected values (`parts[1]` to `"0"`, the equality comparison
  target to `Widget("n", 0)`, `parts[3]` to the measured module-name string) and recorded the finding and
  its independent-confirmation method in the evidence file.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt`,
  `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-jackson-module-kotlin.md`
- **Verification:** Plain-`jshell` reproduction (not committed, a throwaway measurement) matched the
  derived-jar/Scala path's own measured values exactly; the smoke test passes with the corrected,
  honestly-measured values.
- **Committed in:** `c0659451` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 real bug in the test's own classpath-construction code, 1 corrected
research prediction in the test's own expected values). Neither touched `*/src/main/*`, `*.gradle.kts`, or
the shared `reflectiveTargetFixture` -- both are Rule-1 in-band fixes to this plan's own two `files_modified`
files, not an engine gap requiring the milestone's scope-override disclosure path.
**Impact on plan:** Both fixes were necessary to produce honest, real value assertions rather than either a
false compile failure or a value assertion that would have silently asserted the wrong (unmeasured) number.
No scope creep -- no Kettle engine gap was found or fixed; both deviations are confined to this plan's own
test-authoring code and its expected values.

## Issues Encountered
- The executing agent's process restarted once mid-draft of Task 1's test file (before any commit existed)
  and hit a context-limit reset once mid-draft of Task 2 (after Task 1 was already committed). Both times,
  the in-progress, uncommitted file on disk was re-read and confirmed consistent with the intended state
  before continuing -- no rework was needed at either checkpoint.
- `KotlinModule.getModuleName` was planned as a conditional gate ("if it is a Kotlin override in this
  jar") -- measured via `javap -p` that it is NOT a Kotlin override at all (inherited unmodified from
  jackson-databind's plain-Java `SimpleModule`), so it was correctly excluded from the Task 1 gate and this
  measurement was recorded verbatim in evidence.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `90-EVIDENCE-jackson-module-kotlin.md` carries the template §10 evidence row and a single
  `JACKSON-MODULE-KOTLIN-VERDICT: PARTIAL` line, ready for 90-06's closing disclosure to cite directly (the
  reified-generics family as the one `docs/FEATURE_PARITY.md` Known-gap row this library contributes).
- No blockers for sibling wave-2 plans (90-03 kotlinx-serialization-json, 90-05 moshi-kotlin): this plan
  touched only its own two `files_modified` files, confirmed via `git diff --stat` against
  `*/src/main/*`, `*.gradle.kts`, `docs/`, and `kettle-testkit/src/reflectiveTargetFixture` all returning
  empty.
- The `List<Path> + Path` pitfall and its `listOf(...)`-wrap fix are worth flagging to 90-05 (moshi-kotlin)
  if that plan's own smoke probes also combine `siblings` with the shared fixture jar via `+`.

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-jackson-module-kotlin.md
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-04-SUMMARY.md
- FOUND commit: 7a5e3750
- FOUND commit: c0659451
