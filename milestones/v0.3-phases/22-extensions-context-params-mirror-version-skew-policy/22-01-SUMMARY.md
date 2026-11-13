---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 01
subsystem: testing
tags: [rung-3, consumer-jar-oracle, kettle-consumer, extension-function, context-parameter, operator-alias-gap, contextReceiverTypes, both-legs]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "the real kettle-consumer DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)
      production entry point this plan drives for a fourth fixture family"
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "MetadataMemberExtractor's already-shipped extensionReceiver/contextParameters population,
      unmodified and reused here against a NEW fixture for the first time"
provides:
  - "extContextFixture -- a fourth parallel plain-kotlinc fixture jar (kettle.extctx.*: Point/doubled/plus,
    Logger/weight) mirroring dataEnumSealedFixture's source-set/jar/consumable-configuration pattern,
    wired into both :kettle-testkit:test and :kettle-consumer:test"
  - "ExtContextFixtureHygieneTest -- permanent CI regression guard for the new fixture jar"
  - "ExtensionContextParamProofTest -- rung-3 proof (both legs) that a plain extension function resolves
    via Scala 3 dot-syntax and a context(logger: Logger) function resolves via both implicit given and
    explicit using, plus the MEASURED, recorded (not fixed) symbolic-operator gap `p1 + p2`"
  - "ContextReceiverTypesMeasurementTest -- permanent, measurement-only regression pin of 22-RESEARCH.md
    Finding 1 (contextReceiverTypes vacuous satisfaction), reading the real compiled @Metadata directly"
affects: [22-02, 22-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A real top-level Kotlin extension function/operator maps to a genuine Scala 3 top-level `extension`
      member -- dot-syntax resolution needs the extension method IMPORTED into scope
      (import kettle.extctx.doubled), exactly like any other Scala 3 extension method; this is standard
      Scala 3 semantics, not a Kettle representability gap."
    - "Kotlin context parameters map to a LEADING Scala 3 using clause -- the real emitted signature is
      def weight(using logger: Logger)(x: Int): Int, so an EXPLICIT using call must match clause order
      (weight(using myLogger)(5)), not trailing-clause syntax (weight(5)(using myLogger))."
    - "When no compiler-embeddable dependency exists in any module a permanent measurement test could live
      in, pin the measurement as a dated, quoted citation of the research pass that DID perform the live
      invocation, rather than adding a new Gradle dependency to reproduce it — the load-bearing regression
      pin still needs to be a LIVE read of real compiled artifacts, just not a live re-invocation of the
      compiler CLI itself."

key-files:
  created:
    - kettle-testkit/src/extContextFixture/kotlin/kettle/extctx/Point.kt
    - kettle-testkit/src/extContextFixture/kotlin/kettle/extctx/Weighing.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ExtContextFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-consumer/build.gradle.kts

key-decisions:
  - "Test 4's explicit-using call site was written as weight(using myLogger)(5), not weight(5)(using
    myLogger) as originally drafted -- MEASURED that context parameters emit as a LEADING using clause
    (KotlinToScala3Mapper's own comment), so clause order in the explicit call must match; the trailing
    form fails because Scala eagerly auto-fills the leading using clause via implicit search before ever
    reaching the explicit trailing clause."
  - "Tests 2 and 5 (dot-syntax extension calls) require import kettle.extctx.doubled / import
    kettle.extctx.plus -- MEASURED real Scala 3 extension-method resolution semantics (dotc's own
    diagnostic literally suggests the import), not a Kettle gap; Phase 20's CoreSurfaceProofTest never
    exercised this because its own sum() fixture is a genuine Kotlin class MEMBER, not an extension
    function."
  - "ContextReceiverTypesMeasurementTest's test 1 (the -Xcontext-receivers CLI rejection) is implemented
    as a dated, quoted citation of 22-RESEARCH.md's own live measurement, not a live re-invocation --
    kotlin-compiler-embeddable is absent from kettle-testkit (and from every other module this
    fixture-jar-consuming test could live in; kctfork, which wraps it, is scoped to
    kettle-compiler-plugin only) -- per this plan's own documented fallback, no new compiler dependency
    was added. Test 2 (the load-bearing regression pin) IS a live measurement, reading the real compiled
    @Metadata off this plan's own extContextFixtureJar."

patterns-established:
  - "A fourth parallel fixture family (extContextFixture) added identically to dataEnumSealedFixture's
    established source-set/jar/consumable-configuration/cross-module-wiring shape, confirming that
    pattern generalizes cleanly to a fourth iteration with zero structural surprises."

requirements-completed: []

# Metrics
duration: ~35min
completed: 2026-09-05
---

# Phase 22 Plan 01: Extension-Function/Context-Parameter Fixture + Rung-3 Proof + contextReceiverTypes Regression Pin Summary

**A plain Kotlin extension function and a `context(logger: Logger)` function, consumed from a real plain-published jar via the REAL `kettle-consumer` assembler, resolve and execute on both Scala 3 matrix legs -- dot-syntax needs the extension imported, explicit `using` must match the mapper's leading-clause order, the symbolic operator `p1 + p2` is measured and recorded as NOT yet resolving, and the `contextReceiverTypes` legacy field is pinned as permanently, vacuously empty on this toolchain.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 3/3 complete
- **Files modified:** 7 (5 created, 2 build files modified)

## Accomplishments

- **`extContextFixture`** — a fourth parallel plain-kotlinc fixture jar (`kettle.extctx.*`), mirroring
  `dataEnumSealedFixture`'s source-set/jar/consumable-configuration pattern line for line: `Point`
  (`doubled()` plain extension function, `plus()` extension operator), `Logger`/`weight` (`context(logger:
  Logger) fun weight(x: Int): Int`). Wired into both `:kettle-testkit:test` and `:kettle-consumer:test` as
  a second, analogous fixture-jar-as-file configuration alongside `dataEnumSealedFixture` (neither removed
  nor reordered).
- **`ExtContextFixtureHygieneTest`** (4 tests, permanent): the fixture jar is unsigned, single-release, has
  no `dev/kettle` entry, and carries the EXACT class-entry set (`Point`, `PointKt`, `WeighingKt`, `Logger`
  — no `Point$Companion`, confirmed absent).
- **`ExtensionContextParamProofTest`** (6 tests, `kettle-testkit`), driving the REAL
  `dev.kettle.consumer.DerivedJarAssembler` — both Scala 3 matrix legs, strictly sequential:
  - Assembly: zero front-end diagnostics.
  - `Point(3, 4).doubled().x` == `6` (plain extension function, dot-syntax, `derived.skipped` empty —
    confirming Pattern 2's "no runtime-backing forwarder needed" claim against a metadata-sourced fixture
    for the first time).
  - `weight(5)` with an implicit `given Logger` (`tag()=10`) == `15`.
  - `weight(using myLogger)(5)` (explicit `using`, no `given` in scope) == `15` — SAME result, confirming
    the mapper's `using`-clause shape accepts both call styles.
  - `Point(1, 1).plus(Point(2, 2)).x` == `3` (the operator's plain dot-syntax name resolves fine).
  - **MEASURED GAP, recorded not fixed:** `Point(1, 1) + Point(2, 2)` FAILS to compile on both legs,
    byte-identical error text: `value + is not a member of kettle.extctx.Point` — the starting-point
    22-02 fixes.
- **`ContextReceiverTypesMeasurementTest`** (2 tests, permanent, measurement-only, ticks no requirement):
  test 1 pins the `-Xcontext-receivers` CLI rejection as a dated, quoted citation of 22-RESEARCH.md's own
  live measurement; test 2 reads the REAL compiled `@Metadata` off `kettle/extctx/WeighingKt.class` and
  measures `KmFunction.contextParameters == ["logger"]` while `contextReceiverTypes` is EMPTY.
- **Two genuine measured findings, both real Scala 3 semantics rather than Kettle bugs**, corrected in this
  plan's own test call-sites (never in production code) — see Decisions Made below.
- Both Scala 3 matrix legs, strictly sequential (no `BUSY` daemon confirmed before starting): the full
  verification block (`ExtContextFixtureHygieneTest` + `ExtensionContextParamProofTest` +
  `ContextReceiverTypesMeasurementTest` + the Phase 19/20/21 hygiene regression guards
  `ToyFixtureHygieneTest`/`CoreFixtureHygieneTest`/`DataEnumSealedFixtureHygieneTest`, `--rerun`) — 26/26
  green on 3.3.8, then 26/26 green on 3.8.4. `checkFrontendPurity`/`checkModelPurity` both green.

## Task Commits

Each task was committed atomically:

1. **Task 1: the extContextFixture source set, its jar, and cross-module wiring** - `20729c4` (feat)
2. **Task 2: rung-3 proof — dot-syntax extension call and given/using context-parameter call, both legs** - `a56babf` (test)
3. **Task 3: pin the contextReceiverTypes vacuous-satisfaction finding as a permanent regression test** - `532d160` (test)

**Plan metadata:** commit for this SUMMARY/STATE update follows separately.

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - new `extContextFixture` source set/jar/consumable configuration
  (Task 1), `testImplementation(libs.kotlin.metadata.jvm)` added (Task 3).
- `kettle-consumer/build.gradle.kts` - new `extContextFixture` resolvable/non-consumable/non-transitive
  configuration, alongside `dataEnumSealedFixture` (Task 1).
- `kettle-testkit/src/extContextFixture/kotlin/kettle/extctx/Point.kt` - `Point` data class, `doubled()`
  plain extension function, `plus()` extension operator.
- `kettle-testkit/src/extContextFixture/kotlin/kettle/extctx/Weighing.kt` - `Logger` interface,
  `context(logger: Logger) fun weight(x: Int): Int`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ExtContextFixtureHygieneTest.kt` - new, 4 tests.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt` - new,
  6 tests, drives the real `kettle-consumer` `DerivedJarAssembler` end to end.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt` -
  new, 2 tests, permanent measurement-only regression pin.

## Measured Evidence (recorded verbatim per this plan's own output spec)

### Per-leg executed values (tests 2-4), identical both legs

| Test | Consumer expression | Value |
|---|---|---|
| Plain extension function, dot-syntax | `Point(3, 4).doubled().x` | `6` |
| Context parameter, implicit `given` | `weight(5)` with `given Logger(tag()=10)` | `15` |
| Context parameter, explicit `using` | `weight(using myLogger)(5)`, `myLogger.tag()=10` | `15` |
| Extension operator, dot-syntax | `Point(1, 1).plus(Point(2, 2)).x` | `3` |

### Both legs' verbatim symbolic-operator compiler error text (test 5)

**Scala 3.3.8:**
```
-- [E008] Not Found Error: .../PlusSymbolicConsumer.scala:4:32
4 |  def run(): Int = (Point(1, 1) + Point(2, 2)).x
  |                    ^^^^^^^^^^^^^
  |                    value + is not a member of kettle.extctx.Point
1 error found
```

**Scala 3.8.4:**
```
-- [E008] Not Found Error: .../PlusSymbolicConsumer.scala:4:32
4 |  def run(): Int = (Point(1, 1) + Point(2, 2)).x
  |                    ^^^^^^^^^^^^^
  |                    value + is not a member of kettle.extctx.Point
1 error found
```

Byte-identical on both legs (unlike some prior per-leg severity divergences, e.g. 21-04's `E029`
exhaustivity diagnostic). **Explicitly stated per this plan's own acceptance bar: `p1 + p2` does NOT yet
resolve — this is the recorded starting point 22-02's mapper/emitter work fixes.**

### Measured `TastyAttributionPass.Report` for the whole ext-context fixture (identical both legs)

```
patched=[Logger.class, Point.class]
created=[]
alreadyAttributed=[Point$package.class, Weighing$package.class]
runtimeBacking.backed=[Point$package$.class, Point.class, Point$.class, Weighing$package$.class]
runtimeBacking.skipped=[]
mapperUnsupported=[]
```

`runtimeBacking.skipped == []` — confirming Pattern 2's claim that the plain extension function needs no
runtime-backing forwarder, even against a metadata-sourced (not IR-sourced) fixture, on the first try.

### Measured `contextParameters`/`contextReceiverTypes` values (Task 3), real compiled `@Metadata`

```
weight.contextParameters=[logger]
weight.contextReceiverTypes=[]
```

Read directly off `kettle/extctx/WeighingKt.class` inside the `extContextFixtureJar` via
`kotlin.metadata.jvm.KotlinClassMetadata.readLenient` — `KmFunction.contextParameters` is populated
(`["logger"]`), `KmFunction.contextReceiverTypes` is EMPTY even though a context parameter genuinely
exists. The front-end's documented decision not to implement a `contextReceiverTypes` fallback
(`MetadataMemberExtractor`'s own comment) is therefore vacuously correct on this pinned toolchain — there
is no artifact `kettleKotlinVersion = 2.4.0` can ever produce that populates the legacy field.

### Both-legs regression counts

| Test class | 3.3.8 | 3.8.4 |
|---|---|---|
| `ExtContextFixtureHygieneTest` | 4/4 | 4/4 |
| `ExtensionContextParamProofTest` | 6/6 | 6/6 |
| `ContextReceiverTypesMeasurementTest` | 2/2 | 2/2 |
| `ToyFixtureHygieneTest` | 3/3 | 3/3 |
| `CoreFixtureHygieneTest` | 5/5 | 5/5 |
| `DataEnumSealedFixtureHygieneTest` | 6/6 | 6/6 |

26/26 green on both legs, run strictly sequentially (3.3.8 fully completed before 3.8.4 started; no `BUSY`
Gradle daemon confirmed before either run via `./gradlew --status`). `checkFrontendPurity`/
`checkModelPurity` both green throughout.

## Decisions Made

1. **Explicit-`using` call-site order corrected to match the mapper's LEADING context clause**:
   `weight(using myLogger)(5)`, not the originally-drafted `weight(5)(using myLogger)`. MEASURED (first
   test run failed with "No given instance of type kettle.extctx.Logger was found for parameter logger"):
   Kotlin context parameters map to a leading Scala 3 `using` clause
   (`def weight(using logger: Logger)(x: Int): Int`), so an explicit call must supply the `using` clause
   FIRST; the trailing form fails because Scala eagerly tries to auto-fill the leading `using` clause via
   implicit search the instant it sees the first argument list, and no `given` is deliberately in scope in
   that test. This is real, correct Scala 3 call-site syntax, not a Kettle-side representability gap.
2. **Dot-syntax extension calls (`doubled()`, `plus()`) need an explicit import**
   (`import kettle.extctx.doubled` / `import kettle.extctx.plus`). MEASURED (first test run failed with
   dotc's own "value doubled is not a member of kettle.extctx.Point, but could be made available as an
   extension method... The following import might fix the problem"): a genuine top-level Kotlin extension
   function maps to a genuine Scala 3 top-level `extension` member, and Scala 3's own extension-method
   resolution requires the extension be in scope via import (or the receiver's companion/implicit scope) —
   standard Scala 3 semantics. Phase 20's `CoreSurfaceProofTest.sum()` never exercised this path because
   that fixture's `sum()` is a genuine Kotlin class MEMBER method, not an extension function.
3. **`ContextReceiverTypesMeasurementTest` test 1 implemented as a quoted citation, not a live
   re-invocation** — confirmed by grep that no module this test could live in (`kettle-testkit`,
   `kettle-consumer`) has a `kotlin-compiler-embeddable`/K2JVMCompiler dependency; `kctfork` (which wraps
   it) is scoped to `kettle-compiler-plugin` only. Per the plan's own documented fallback, no new compiler
   dependency was added; the citation is dated and reproduces 22-RESEARCH.md's own measurement verbatim.
   Test 2 (the load-bearing regression pin) is a genuine live measurement against real compiled bytes.

## Deviations from Plan

### Auto-fixed Issues (Rule 1 — genuine bugs in this plan's own draft test source, not production code)

**1. [Rule 1 - Test bug] Explicit-`using` call site written in the wrong clause order**
- **Found during:** Task 2, first test run (3.3.8)
- **Issue:** `weight(5)(using myLogger)` failed to compile — "No given instance of type kettle.extctx.Logger
  was found for parameter logger of method weight in package kettle.extctx".
- **Fix:** Rewrote the call as `weight(using myLogger)(5)`, matching the mapper's measured leading-`using`-
  clause emission order; documented the finding in the test's own KDoc.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt`
- **Verification:** Re-ran the full test class on both legs — green.
- **Committed in:** `a56babf` (Task 2 commit; the fix was folded into the same commit since the bug was
  found and corrected before the task's own first commit).

**2. [Rule 1 - Test bug] Dot-syntax extension calls missing a required import**
- **Found during:** Task 2, first test run (3.3.8)
- **Issue:** `Point(3, 4).doubled().x` and `Point(1, 1).plus(Point(2, 2)).x` both failed to compile —
  "value doubled/plus is not a member of kettle.extctx.Point, but could be made available as an extension
  method".
- **Fix:** Added `import kettle.extctx.doubled` / `import kettle.extctx.plus` to the respective consumer
  sources; documented the finding (real Scala 3 extension-method resolution semantics, not a Kettle gap)
  in the test's own KDoc.
- **Files modified:** same file as above.
- **Verification:** Re-ran the full test class on both legs — green.
- **Committed in:** `a56babf` (same commit, same reasoning).

---

**Total deviations:** 2 auto-fixed (both Rule 1, both in this plan's own draft test source, never in
production code — `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` confirmed untouched
throughout).
**Impact on plan:** Neither fix touched production code or changed what this plan measures; both are
corrections to this plan's OWN test call-sites to match real, already-shipped Scala 3 / Kettle-mapper
semantics. No scope creep.

## Issues Encountered

None beyond the two auto-fixed test-authoring issues above, both resolved before either task's commit.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- CPARITY-04's "extension function + context parameter, both legs" half now has concrete, both-legs
  rung-3 evidence via the REAL `kettle-consumer` production assembler — ready for this phase's closing
  plan (22-07) to cite alongside 22-02 through 22-06's own evidence when it ticks the requirement.
- The `contextReceiverTypes` tension (22-CONTEXT.md's flagged open question) is now closed by a permanent,
  falsifiable regression test, not merely prose in 22-RESEARCH.md — a future kotlinc/`kotlin-metadata-jvm`
  bump that starts populating the legacy field again will fail this test loudly.
- **The symbolic extension-operator gap (`p1 + p2`) is now measured, quoted (both legs, byte-identical),
  and recorded as the explicit starting point for 22-02's mapper/emitter work** — 22-02 has a concrete
  "before" state to diff its own "after" against, per this plan's own load-bearing purpose.
- This plan ticks NO requirement IDs (`requirements: []`, confirmed by `git diff --exit-code -- 
  .planning/REQUIREMENTS.md` returning clean) — the phase's closing plan (22-07) ticks EXTRACT-04, DJAR-04,
  CPARITY-04, CPARITY-05 together, only after all four ROADMAP success criteria hold with evidence.
- No blockers identified. `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*'` confirmed empty across all three tasks.

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*

## Self-Check: PASSED

All 5 created source files plus this SUMMARY.md found on disk; all 3 task commits (`20729c4`, `a56babf`,
`532d160`) found in git history.
