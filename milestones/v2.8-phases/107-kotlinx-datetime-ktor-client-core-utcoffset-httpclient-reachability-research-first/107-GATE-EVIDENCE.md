# Phase 107 gate evidence

Pre-phase base: `a0f06d13` (`docs(phase-107): add validation strategy`, HEAD before 107-01's first commit).
107-01 commit SHAs: `0267e537` (`test(107-01): pin UtcOffset's merged factory arities and its single
synthesized-copy skip`), `40108394` (`test(107-01): pin HttpClient's merged engine-factory overload and two
star-projection tripwires`), `df0bb524` (`docs(107-01): record plan summary`). This gate's own HEAD:
`df0bb5245ed6ce78715a1e872cf8f87f1710fb0b` (confirmed via `git rev-parse HEAD` at the start of this gate).

**Working-tree note:** the main tree carries a large set of the owner's own uncommitted edits, present since
before this plan started (`git status --short`: `build.gradle.kts`, `buildSrc/.../KettleGradleHelpers.kt`,
`gradle.properties`, every module's own `build.gradle.kts`, and many `*/src/main/*`/`*/src/test/*` files
across `kettle-compiler-plugin`, `kettle-consumer*`, `kettle-coroutines-runtime`, `kettle-mapper`,
`kettle-metadata-frontend`, `kettle-tasty-emitter`), confirmed to be live, separate-session work (`git
rev-parse HEAD` stayed `df0bb524` throughout this gate). Because of this, both the sweep and the module gate
ran in disposable detached worktrees pinned to this gate's own HEAD, never against the dirty main tree
directly, per this plan's own Task 1 instruction.

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run before the sweep, before the module gate, and before each base/HEAD
attribution run below.

Scala matrix: `grep -n "kettleScalaLtsVersion=\|kettleScalaLatestVersion=" gradle.properties` ->
`kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No
`-PscalaTestVersion` override was run anywhere in this gate.

## Step 1 -- src/main empty-diff proof and gate-scope premise

```
$ git log --oneline a0f06d13..HEAD -- '*/src/main/*'
(empty)

$ git diff --stat a0f06d13..HEAD -- '*/src/main/*'
(empty)
```

`git diff --name-only a0f06d13..HEAD` (16 files, all under `.planning/` or
`kettle-testkit/src/test/`, none other):

```
.planning/ROADMAP.md
.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-01-PLAN.md
.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-01-SUMMARY.md
.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-02-PLAN.md
.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-VALIDATION.md
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
kettle-testkit/src/test/resources/consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/UtcOffsetProbe.scala
kettle-testkit/src/test/resources/consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/expected.check
kettle-testkit/src/test/resources/consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/setup.properties
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-block-only-overload-gap/HttpClientBlockOnlyProbe.scala
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-block-only-overload-gap/expected.check
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-block-only-overload-gap/setup.properties
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-block-star-projection-gap/HttpClientEngineBlockProbe.scala
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-block-star-projection-gap/expected.check
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-block-star-projection-gap/setup.properties
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/HttpClientFactoryProbe.scala
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/expected.check
kettle-testkit/src/test/resources/consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/setup.properties
```

Every path is under `kettle-testkit/src/test/` or `.planning/`; none touch `docs/` yet (Task 2 of this plan
adds those). This confirms the gate-scope premise: Phase 107 changes only `kettle-testkit/src/test/**`,
`docs/` and `.planning/`, so the phase gate is the full `:kettle-testkit:test --rerun` module run, not the
whole-repo `./gradlew build --continue`.

## Sweep (Task 1 step 2a)

Disposable detached worktree `p107-head`, pinned to `df0bb524`. Command:
`rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*"
--tests "*KtorClientCoreRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --tests
"*ExpectActual*" --tests "*AtomicfuRealLibraryConsumerProofTest*" --tests
"*SerializationCoreRealLibraryConsumerProofTest*" --rerun`. `BUILD SUCCESSFUL in 3m 18s`.

| Class | Tests | Failures | Errors | Skipped | XML timestamp |
| --- | --- | --- | --- | --- | --- |
| `KotlinxDatetimeConsumerProofTest` | 7 | 0 | 0 | 0 | 2026-10-26T20:34:46.978Z |
| `KtorClientCoreRealLibraryConsumerProofTest` | 1 | 0 | 0 | 0 | 2026-10-26T20:35:01.075Z |
| `ConsumerFixtureFactoryTest` | 102 | 0 | 0 | 0 | 2026-10-26T20:35:03.358Z |
| `KotlinxDatetimeExpectActualShapesTest` (matched by `*ExpectActual*`) | 1 | 0 | 0 | 0 | 2026-10-26T20:35:00.523Z |
| `AtomicfuRealLibraryConsumerProofTest` | 1 | 0 | 0 | 0 | 2026-10-26T20:34:45.664Z |
| `SerializationCoreRealLibraryConsumerProofTest` | 1 | 0 | 0 | 0 | 2026-10-26T20:35:02.551Z |

Zero failures, zero errors, zero skips across every targeted class. The four new Phase 107 fixture folders
each appear as a passing testcase inside `ConsumerFixtureFactoryTest`'s own fresh XML
(`grep -oE 'name="[^"]*(utcoffset-factory-arities|httpclient-engine-factory-overload|httpclient-engine-block-star-projection-gap|httpclient-block-only-overload-gap)[^"]*"'`):

- `kotlinx-datetime-utcoffset-factory-arities -- UtcOffset's factory, declared in two files of
  kotlinx.datetime, is one merged Scala term: the declared zero-arg form and the 1-, 2- and 3-arg forms all
  compile and run on a real JVM` -- PASSED
- `ktor-client-core-httpclient-engine-factory-overload -- HttpClient(engineFactory) { ... }, declared beside
  three more HttpClient overloads in two files of io.ktor.client, resolves through the merged term and
  compiles under -Werror (compile-time only: no engine ships with ktor-client-core)` -- PASSED
- `ktor-client-core-httpclient-engine-block-star-projection-gap -- gap -- HttpClient(engine, block) is merged
  with the other HttpClient overloads, but its block takes HttpClientConfig<*> of an invariant type
  parameter, a star projection Kettle drops to a bare unapplied type, so the call does not compile; when this
  tripwire fails, restore expect=success with the value "compiled"` -- PASSED
- `ktor-client-core-httpclient-block-only-overload-gap -- gap -- HttpClient(block) is merged with the other
  HttpClient overloads, but its block takes HttpClientConfig<*> of an invariant type parameter, which Kettle
  cannot represent, and an untyped lambda then matches more than one overload, so the call does not compile;
  when this tripwire fails, restore expect=success with the value "compiled"` -- PASSED

## Module gate (Task 1 step 2b)

Same worktree `p107-head`, cache cleared again. Command: `rm -rf ~/.kettle/consumer-cache && ./gradlew
:kettle-testkit:test --rerun --continue`. `BUILD FAILED in 7m 41s`; console: `369 tests completed, 1 failed,
1 skipped`. Summed from every fresh `kettle-testkit/build/test-results/test/TEST-*.xml`:

| Total | Tests | Failures | Errors | Skipped |
| --- | --- | --- | --- | --- |
| `:kettle-testkit:test` | 369 | 1 | 0 | 1 |

The one standing skip is `ContextReuseCanaryTest`'s own wall-clock micro-benchmark (`skipped="1"` inside
`TEST-dev.kettle.testkit.spike.ContextReuseCanaryTest.xml`), the same skip every prior phase's gate evidence
since Phase 103 has recorded.

The one failing testcase: `KoinCoreRealLibraryConsumerProofTest > the real jar derives, its non-reified
startup surface is unskipped, and all seven reified registrations and retrievals are refused by exact
name(Path)`. First message line: `org.opentest4j.AssertionFailedError: a mapperUnsupported entry mentions
GlobalContext/KoinApplication: [function org.koin.core.Koin.inject: has a reified type parameter -- only
reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback
method has no representable runtime shape [at Koin.kt] [reified type parameter; tracked as FUTURE-01], ...`.
Worktree `p107-head` removed after both runs (`git worktree remove --force` -- the `--force` was required
only because of the four pre-existing, untracked, explicitly-do-not-touch leftover legacy phase directories
named in this plan's own Scope guard, never staged or modified).

## Attribution (Task 1 step 3)

This is the exact standing failure this plan's own objective names: "Known standing failure on that base:
`KoinCoreRealLibraryConsumerProofTest` (one failure, a disclosed declared-first refusal in koin-core's
`koinApplication`, recorded in the previous phase's gate evidence)." Per this project's own
`kettle-gsd-phase-workflow` skill ("Citing an earlier phase's reproduction is allowed only when that
reproduction ran on this phase's own pre-phase commit ... A reproduction taken on another base does not
count"), Phase 106's own gate evidence reproduced it on Phase 106's base (`c95cd2e2`), not Phase 107's own
base (`a0f06d13`) -- so this gate re-reproduced it fresh, on Phase 107's own base, rather than citing Phase
106's evidence.

Reproduction method: a disposable detached worktree `p107-base` pinned to `a0f06d13`, cache cleared, running
`:kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` (`BUILD FAILED in 37s`,
`TEST-dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest.xml`: `tests="1" failures="1"
errors="0"`). A second disposable detached worktree `p107-head2`, pinned to this gate's own HEAD (`df0bb524`,
the same commit the module gate above already measured), re-ran the identical targeted command fresh
(`BUILD FAILED in 30s`, `tests="1" failures="1" errors="0"`) so both XML files could be compared side by
side without the original `p107-head`'s already-removed build output.

Both runs produced the identical `<testcase name="...">` text and, verified by extracting each run's
`<failure message="...">` attribute (54974 characters each) and hashing it (`sha256`), the **identical
SHA-256 digest** (`d6b3ca5e70a94a2f353bea6c71d0a6a8d8700cebbb0072f1b8c1830d5cab78e0`) on both base `a0f06d13`
and HEAD `df0bb524` -- byte-for-byte identical. **Pre-existing, not a regression.** Both worktrees removed
(`git worktree remove`), confirmed via `git worktree list` (only the main tree and the owner's own
pre-existing `agent-aecb8e3ae47d30fce` worktree remain).

## Verdict (Task 1 step 4)

`PASS`: every new Phase 107 test passes (sweep table above, zero failures); the module gate's one failure is
reproduced byte-for-byte on the pre-phase base (attribution above); step 1 shows no Phase 107 commit under
`*/src/main/*` (empty log and diff).

## Confirmed non-defect: UtcOffset

Measured value: `Z|+01:00|+01:30|+01:30` (the four real-JVM results of `UtcOffset()`, `UtcOffset(1)`,
`UtcOffset(1, 30)`, `UtcOffset(1, 30, 0)` against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar,
compiled `-Werror`, per 107-RESEARCH.md and re-pinned permanently by 107-01's `UtcOffsetProbe.scala` /
`kotlinx-datetime-utcoffset-factory-arities` fixture). The single skip-list entry that proves the merge
mechanism correctly keeps the real 1-/2-/3-arg forms and skips only the one synthesized zero-arg copy
(quoted verbatim from 107-RESEARCH.md, re-confirmed by the fixture's own non-vacuous skip-list assertion
pair in `KotlinxDatetimeConsumerProofTest.kt`):

```
function kotlinx.datetime.UtcOffsetJvm$package.UtcOffset: is declared in another file of package
kotlinx.datetime with the same erased JVM signature UtcOffset(); Scala 3 cannot hold both in one package,
so this copy is skipped [at UtcOffsetJvm.kt] [member name collision with a synthesized member; tracked as
v1 representability limit]
```

Pinned by: the `kotlinx-datetime-utcoffset-factory-arities` fixture (`expected.check`:
`Z|+01:00|+01:30|+01:30`) and `KotlinxDatetimeConsumerProofTest`'s new test method ("UtcOffset's cross-file
factory merge skips only the synthesized zero-arg copy"), both landed by 107-01 (`0267e537`) and re-confirmed
green in this gate's own fresh sweep above.

## Confirmed non-defect: HttpClient

`HttpClient`'s four top-level overloads (declared across two files, `HttpClientKt`/`HttpClientJvmKt`, of
`io.ktor.client`) are merged into one callable Scala term by the existing `mergeCrossFileToplevelCollisions`
pass -- not a naming-collision gap. The generic `HttpClient(engineFactory) { ... }` overload, the shape every
real `HttpClient(CIO) { ... }`-style call uses, resolves through the merged term and **compiles** under
`-Werror` against the real, unmodified `ktor-client-core-jvm:3.6.0` jar (as shipped by 107-01: variant B,
compile-time-only reachability -- no real engine implementation ships with `ktor-client-core` itself, so no
real-JVM run is possible for this overload; measured value `compiled`, pinned by the
`ktor-client-core-httpclient-engine-factory-overload` fixture, `40108394`).

The other two overloads (`HttpClient(block)` and `HttpClient(engine, block)`) are merged too, but each is
blocked by a separate, pre-existing, already-disclosed boundary -- not by a name collision. Both tripwire
fragments, verbatim, as measured and pinned by 107-01's two tripwire fixtures:

- `ktor-client-core-httpclient-engine-block-star-projection-gap`: `Missing type parameter for io.ktor.client.HttpClientConfig`
- `ktor-client-core-httpclient-block-only-overload-gap`: `Ambiguous overload`

Cause: `io.ktor.client.HttpClientConfig<T extends HttpClientEngineConfig>` is an **invariant** type parameter
(no `in`/`out`, confirmed via `javap`). Both blocked overloads' `block` parameter is
`Function1<HttpClientConfig<*>, Unit>`; per Kettle's existing, already-disclosed star-projection
representability rule, a star on an invariant parameter of a non-stdlib class makes the entire reference
unrepresentable (a bare, unapplied type a real value cannot satisfy), which is exactly the measured
`scalac` symptom above. This is the *same* boundary `docs/FEATURE_PARITY.md` already names ("A star-projected
type argument (`Box<*>`) ... is still dropped ... for an invariant parameter ... and every argument of a
reference in which any one star falls in those cases") -- observed here at a new call site (nested inside a
`Function1` type argument), not new, tractable DATETIME-01 scope.

**HttpClient verdict line:** 1 overload proven (compile-time reachability, variant B), 2 pinned (star-
projection boundary, already-disclosed, not fixed).

## Scope Decision -- gate is the testkit module

Per the "Step 1" premise above, every file this phase's own commits touch (both 107-01 and this closing
plan) lives under `kettle-testkit/src/test/`, `docs/`, or `.planning/`. No other module's inputs change, so
the phase gate is the full `:kettle-testkit:test --rerun` module run (this file's "Module gate" section),
not the ~1 hour whole-repo `./gradlew build --continue`.

## Scope Decision -- star-projected HttpClient overloads stay disclosed, not fixed

`HttpClient(block)` and `HttpClient(engine, block)` remain blocked by the pre-existing invariant
star-projection boundary (`docs/FEATURE_PARITY.md`'s existing bullet). Generalizing that boundary (for
example, synthesizing a usable widened bound for an invariant-parameterized class) is out of this phase's own
scope -- the research document explicitly recommends against attempting it here, since the measurement
closed both DATETIME-01 questions without needing any mapper/emitter change. Any future fix belongs to a
separately-scoped star-projection milestone, not Phase 107.

PHASE107-GATE: PASS
