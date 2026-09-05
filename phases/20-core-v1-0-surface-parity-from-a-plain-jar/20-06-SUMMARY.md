---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 06
subsystem: testing
tags: [tasty, scala3, consumer-jar-proof, kettle-metadata-frontend, kotlin-metadata-jvm, cparity-01]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "20-04's MetadataModuleExtractor (the front-end's public entry point) and 20-05's differential-equivalence proof that the metadata path already matches the IR oracle for all four locked constructs"
  - phase: 19-consumer-side-feasibility-spike
    provides: "19-02's throwaway DerivedJarAssembler + ConsumerJarOracle, reused unchanged as this plan's derived-jar mechanism"
provides:
  - "CoreSurfaceProofTest — CPARITY-01's rung-3 evidence, both legs: a real Scala 3 consumer compiles -Werror and a real JVM executes a concrete value against a derived jar assembled from the REAL metadata front-end's KModule, for all four locked constructs (plain class, out/in variance, object+companion, JvmMultifileClass facade) plus the contingent interface-inheritance construct"
  - "A genuine, previously-latent ConsumerJarOracle gap found and fixed: kotlin-stdlib now on the runtime execution classpath (a real Kotlin-compiled class with a reference-typed member calls kotlin.jvm.internal.Intrinsics at JVM execution time, which Phase 19's Int-only toy fixture never exercised)"
  - "The measured TastyAttributionPass.Report for the whole core fixture (patched/created/alreadyAttributed/runtimeBacking.backed/skipped), recorded verbatim for Phase 21's real assembler to inherit"
affects: [20-07, 21, 22, 23, 24]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "the REAL metadata front-end drives the derived-jar assembler end to end: MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar]).module feeds DerivedJarAssembler.assemble/assembleReporting directly, no hand-built KModule stand-in anywhere in this test"
    - "a synthetic @JvmMultifileClass $package module class (e.g. UtilsA$package$.class) is what RuntimeBackingPass backs with a thin INVOKESTATIC forwarder onto the shared real host (kettle/core/Utils.class) -- the real host class itself is never patched or backed, only the two per-file synthetic module classes are, and they coexist against the same host without conflict"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt

key-decisions:
  - "Fixed ConsumerJarOracle.run to include kotlin-stdlib (borrowed via kotlin.Unit's own class file, the same trick 20-02/20-04/20-05/20-06's own tests already use) on the JVM execution classpath ScalaOracle.invokeObjectMethod is given. Root cause: EnglishGreeter's String-parameter primary constructor compiles to bytecode that calls kotlin.jvm.internal.Intrinsics.checkNotNullParameter at construction time -- real Kotlin-compiled bytecode a Scala 3 consumer resolves entirely through TASTY at COMPILE time still needs kotlin-stdlib on the classpath at EXECUTION time. Phase 19's toy fixture (Point/Box, Int-only members) never had a reference-typed member and so never exercised this path; it was a genuine, previously-latent gap, not something this plan's fixture set introduced. Fixed as Rule 3 (blocking issue) inside kettle-testkit/src/main, which is outside the forbidden kettle-model/kettle-mapper/kettle-tasty-emitter src/main list; backward-compatible (Phase 19's own ConsumerJarProofTest/DerivedJarAssemblyTest re-verified green after the change)."
  - "Test 9's runtimeBacking.backed assertion targets the two synthetic UtilsA\\$package\\$.class/UtilsB\\$package\\$.class module classes, not a literal Utils.class entry -- measured directly (first attempt asserted the wrong target and failed loudly with the real Report printed), confirming ModuleFacadeRuntimeBacking's documented shape: the forwarder method is added to the freshly-built SYNTHETIC module class, which INVOKESTATICs the real, un-touched host class; the real facade class itself is never itself in runtimeBacking.backed."
  - "Test 5 (Greeter/EnglishGreeter interface + inheritance) held on the first real run on both legs -- the plan's own documented contingency (remove it if refused) was never triggered, consistent with 20-05's differential-equivalence proof already showing Greeter/EnglishGreeter matching the IR oracle exactly."

requirements-completed: []  # This plan ticks nothing (matches its own <verification> block) -- CPARITY-01's tick, alongside EXTRACT-01/02/03/05/06, is deferred to 20-07 per this phase's established per-plan discipline

# Metrics
duration: ~50min
completed: 2026-09-05
---

# Phase 20 Plan 06: CoreSurfaceProofTest — Rung-3 Both-Legs Proof (CPARITY-01) Summary

**A real Scala 3 consumer compiles `-Werror` and a real JVM executes a concrete value against a derived jar built from the REAL `MetadataModuleExtractor` front-end's `KModule` — plain class, both variance directions, object+companion, the `@JvmMultifileClass` facade, and interface inheritance — proven independently on Scala 3.3.8 LTS and 3.8.4, closing CPARITY-01's evidence loop end to end.**

## Performance

- **Duration:** ~50 min
- **Started:** 2026-09-05T08:50:00Z (approx, continuing from 20-05's completion)
- **Completed:** 2026-09-05T09:06:10Z
- **Tasks:** 3/3 completed
- **Files modified:** 2 (1 created, 1 modified)

## Accomplishments
- **`CoreSurfaceProofTest`** (`kettle-testkit/src/test`, 9 tests) drives the REAL metadata front-end
  (`MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])`) — never a hand-built `KModule`
  stand-in — over the plain, un-Kettle'd `coreFixture` jar, and feeds the extracted `KModule` straight into
  Phase 19's throwaway `DerivedJarAssembler` (unchanged `KotlinToScala3Mapper` + `Scala3TastyEmitter` +
  `TastyAttributionPass`). Every rung-3 test uses `ConsumerJarOracle.assertRoundTrips` (never stopping at
  `.success`) and asserts a concrete executed value:
  - **Test 1**: front-end `diagnostics` empty + `assembleReporting`'s `runtimeBacking.skipped` empty.
  - **Test 2 (Point, plain class)**: `p.x + p.sum()` executes to `4` — `p.x` is a native Scala field, the
    flip of Phase 19's pinned Java-interop "before" control.
  - **Tests 3/4 (`Crate<out T>`/`Sink<in T>`, both variance directions)**: `Crate[Any]` widening and
    `Sink[Int]` narrowing both TYPECHECK (declaration-site variance) and execute to `7`/`1`.
  - **Test 5 (`Greeter`/`EnglishGreeter`, contingent)**: interface-typed dispatch executes to `"hi bob"` —
    held on the first real run, the documented refusal contingency was never triggered.
  - **Test 6 (`Registry` object)**: `Registry.greet()` → `"registry"`, `Registry.size` → `3`.
  - **Test 7 (`Widget` companion)**: `Widget.create(5).id` → `5`, the companion reached as `Widget`'s real
    Scala companion, never a nested `Widget.Companion` value.
  - **Test 8 (`UtilsA.kt`/`UtilsB.kt` `@JvmMultifileClass` facade)**: a bare wildcard import resolves
    `alpha(1) + beta(3) + alphaTag.length` to `13`, with the consumer SOURCE asserted (not just the compile
    outcome) to never name Kotlin's own facade (`"Utils"`) or Scala's synthesized module (`"$package"`).
  - **Test 9**: the measured `TastyAttributionPass.Report` for the WHOLE core fixture, recorded verbatim
    below — both `UtilsA$package`/`UtilsB$package` synthetic module classes backed against the shared
    `kettle/core/Utils` host without conflict.
- **A genuine, previously-latent `ConsumerJarOracle` gap found and fixed**: a real Kotlin-compiled class
  with a reference-typed member (`EnglishGreeter(who: String)`) calls
  `kotlin.jvm.internal.Intrinsics.checkNotNullParameter` at JVM EXECUTION time — bytecode a Scala 3 consumer
  resolves entirely through TASTY at COMPILE time still needs kotlin-stdlib on the classpath at EXECUTION
  time. Phase 19's toy fixture (`Point`/`Box`, Int-only members) never exercised this path. Fixed by adding
  kotlin-stdlib (borrowed via `kotlin.Unit`'s own class file) to the classpath
  `ScalaOracle.invokeObjectMethod` is given — confirmed backward-compatible (Phase 19's own
  `ConsumerJarProofTest`/`DerivedJarAssemblyTest` re-verified green after the change).
- **Both matrix legs, strictly sequential** (3.3.8 fully completed before 3.8.4 started — confirmed via the
  on-disk XML test-report timestamps, `09:04:11`→`09:04:22` for 3.3.8 then `09:04:39`→`09:04:52` for 3.8.4,
  never overlapping): `CoreSurfaceProofTest` 9/9 green on BOTH legs, `ConsumerJarProofTest` (Phase 19's own
  proof, re-run as a regression guard) 6/6 green on BOTH legs. No per-leg divergence was found or needed —
  every construct held identically on 3.3.8 and 3.8.4.

## Measured `TastyAttributionPass.Report` for the whole core fixture (Test 9, verbatim, either leg)

```
patched=[Crate.class, EnglishGreeter.class, Greeter.class, Point.class, Registry.class, Sink.class, Widget.class]
created=[]
alreadyAttributed=[UtilsA$package.class, UtilsB$package.class]
runtimeBacking.backed=[Crate.class, EnglishGreeter.class, Point.class, Registry$.class, UtilsA$package$.class, UtilsB$package$.class, Widget$.class, Widget.class]
runtimeBacking.skipped=[]
```

Confirms `ModuleFacadeRuntimeBacking`'s documented shape end to end against the real front-end's `KModule`
for the first time: the real facade host class (`Utils.class`) is never itself patched or backed — only the
two per-file synthetic `$package` module classes are, each carrying a thin `INVOKESTATIC` forwarder onto the
shared host, and they coexist without any collision. This is exactly the shape Phase 21's real assembler
inherits.

## Per-leg concrete executed values (Task 3)

| Construct | 3.3.8 | 3.8.4 |
|---|---|---|
| Point (`p.x + p.sum()`) | `4` | `4` |
| Crate (`c.item` after `Crate[Any]` widening) | `7` | `7` |
| Sink (`narrowed.accept(7)` after `Sink[Int]` narrowing) | `1` | `1` |
| Greeter/EnglishGreeter (`g.greet()`) | `"hi bob"` | `"hi bob"` |
| Registry (`greet()` / `size`) | `"registry"` / `3` | `"registry"` / `3` |
| Widget (`Widget.create(5).id`) | `5` | `5` |
| Utils facade (`alpha(1)+beta(3)+alphaTag.length`) | `13` | `13` |

No per-leg divergence — every construct held identically on both matrix legs. Both Gradle invocations for
Task 3 were run one after the other (3.3.8 to completion, then 3.8.4), never concurrently, confirmed by the
on-disk XML report timestamps quoted above.

## Task Commits

Each task was committed atomically:

1. **Task 1: `CoreSurfaceProofTest` — plain class, interface/inheritance, both variance directions** -
   `11a431a` (test, RED — `Greeter`/`EnglishGreeter` failed with `NoClassDefFoundError`) /
   `4e87aaf` (feat, GREEN — `ConsumerJarOracle.run` fix)
2. **Task 2: object/companion object + the `@JvmMultifileClass` top-level facade** - `41db3dc` (feat)
3. **Task 3: both matrix legs, strictly sequential** - no code change (verification only; see per-leg
   table above) — folded into this plan's own docs commit

**Plan metadata:** (this commit) `docs(20-06): complete rung-3 both-legs proof plan`

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt` - the CPARITY-01
  rung-3 proof, 9 tests, both legs
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` - `run` now includes kotlin-stdlib
  on the JVM execution classpath

## Decisions Made
See `key-decisions` in the frontmatter for the full reasoning behind the `ConsumerJarOracle` fix, the Test 9
`runtimeBacking.backed` target correction, and the (uneventful) Test 5 contingency check.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `ConsumerJarOracle.run`'s execution classpath lacked kotlin-stdlib**
- **Found during:** Task 1, first real run (`Greeter`/`EnglishGreeter` test)
- **Issue:** `EnglishGreeter(who: String)`'s real kotlinc-compiled constructor calls
  `kotlin.jvm.internal.Intrinsics.checkNotNullParameter` at JVM execution time. Phase 19's toy fixture
  (`Point`/`Box`, Int-only members) never had a reference-typed member and so never hit this path — a
  genuine, previously-latent gap this plan's fixture (the first with a `String` constructor parameter)
  surfaced.
- **Fix:** `ConsumerJarOracle.run` now passes kotlin-stdlib (borrowed via `kotlin.Unit`'s own class file) to
  `ScalaOracle.invokeObjectMethod`'s classpath, alongside the derived jar and the output dir.
- **Files modified:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt`
- **Verification:** All 9 `CoreSurfaceProofTest` tests green on both legs; Phase 19's own
  `ConsumerJarProofTest` (6 tests) and `DerivedJarAssemblyTest` (4 tests) re-verified green after the change
  — no regression.
- **Committed in:** `4e87aaf` (Task 1's GREEN commit)

**2. [Not a bug — a self-authoring correction found by running the real Report] Test 9's own initial
`runtimeBacking.backed` assertion targeted the wrong class name**
- **Found during:** Task 2, first real run of Test 9
- **Issue:** The test initially asserted `runtimeBacking.backed` contains `"Utils.class"` (the real facade
  host); the MEASURED `Report` never patches or backs the real host at all — only the two synthetic
  `UtilsA$package$.class`/`UtilsB$package$.class` module classes are backed, each forwarding onto the host
  via `INVOKESTATIC`.
- **Fix:** Rewrote the assertion to check for both synthetic module class names, matching
  `ModuleFacadeRuntimeBacking`'s documented shape exactly.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt`
  (same commit as the rest of Task 2, no separate commit needed — corrected before the GREEN state was ever
  committed)
- **Verification:** Test 9 green with the real, non-mocked `Report`, verbatim-quoted above.
- **Committed in:** `41db3dc` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 3 — a genuine, previously-latent runtime-classpath gap) + 1
self-correction while iterating toward the test's own first green run (not a production-code deviation).
**Impact on plan:** No scope creep. The `ConsumerJarOracle` fix is confined to `kettle-testkit/src/main`
(outside the forbidden `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` list), backward-compatible, and
necessary for correctness — without it, ANY derived-jar consumer test exercising a Kotlin class with a
reference-typed member would fail at execution time with a misleading `NoClassDefFoundError`, not a real
Kettle defect.

## Issues Encountered
None beyond the two deviations above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- CPARITY-01's rung-3 evidence is now complete and both-legs-confirmed: all four locked constructs (plain
  class, both variance directions, object+companion, `@JvmMultifileClass` facade) plus interface inheritance
  execute a concrete value against a derived jar built from the REAL metadata front-end's `KModule`, with
  `runtimeBacking.skipped` empty and zero front-end diagnostics, on both Scala 3.3.8 and 3.8.4 independently.
- The measured `TastyAttributionPass.Report` for the whole core fixture (quoted verbatim above) is ready for
  Phase 21's real assembler to inherit as its own expected shape — the two-multifile-part-sharing-one-host
  case (the load-bearing new risk this plan carried) is confirmed to compose without conflict.
- The `ConsumerJarOracle.run` fix (kotlin-stdlib now on the execution classpath) benefits every future
  derived-jar consumer test in Phases 21-24 that exercises a Kotlin class with any reference-typed member —
  this was a latent gap in shared test infrastructure, not specific to this plan's own fixture.
- `./gradlew :kettle-testkit:test :kettle-metadata-frontend:test :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DifferentialEquivalenceTest"` green; `checkFrontendPurity`/`checkModelPurity` both green.
  `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` and `.planning/REQUIREMENTS.md` both confirmed empty.
- No blockers identified. Next: `20-07-PLAN.md` (phase close — EXTRACT-01/02/03/05/06 + CPARITY-01 requirement bookkeeping).

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-05*

## Self-Check: PASSED

Both created/modified files (`CoreSurfaceProofTest.kt`, `ConsumerJarOracle.kt`) plus this SUMMARY.md
confirmed present on disk. All 3 task commit hashes (`11a431a`, `4e87aaf`, `41db3dc`) confirmed present in
`git log --oneline --all`.
