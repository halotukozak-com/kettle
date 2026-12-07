# Compatibility

A "Kotlin line" below means the version of `kotlinc` that compiled the Kotlin code Kettle reads
(consumer-side), or the compiler Kettle's own plugin runs inside while that code is being compiled
(author-side). Kettle's own build always uses one Kotlin version (`kettleKotlinVersion`), regardless of
which line it is testing against.

## Tested combinations

| Kotlin line | Kind | Scala 3 versions | Consumer-side (derive from a published jar) | Author-side compiler plugin |
|---|---|---|---|---|
| `1.9.25` | representative line (1.9.x) | `3.9.0` | tested: all seven construct categories | tested in this repository via kctfork `0.4.1`: 596 run, 0 failures, 57 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 3 files not applicable (API absent, not compiled); not yet published, see below |
| `2.0.21` | representative line (2.0.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.6.0`: 593 run, 0 failures, 57 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 2 files not applicable (API absent, not compiled); served by the same plugin jar as the current line, through its compat bands |
| `2.1.21` | representative line (2.1.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.7.1`: 598 run, 65 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 0 files not compiled; served by the same plugin jar as the current line, through its compat bands |
| `2.2.21` | representative line (2.2.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.9.0`, with `-Xcontext-parameters` passed: 629 run, 1 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 33 not supported (vendored Arrow's `holdsIn` contract needs a compiler flag the harness does not thread), 0 files not compiled; served by the same plugin jar as the current line, through its compat bands |
| `2.3.21` | representative line (2.3.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.12.1` (bundles 2.3.0, forced to the exact `2.3.21` patch), with `-Xcontext-parameters` passed: 665 run, 1 not applicable (construct absent on this line), 0 files not compiled; served by the same plugin jar as the current line, through its compat bands |
| `2.4.21` | representative line (2.4.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0` (forced to the exact `2.4.21` patch): 666 run, nothing not applicable, nothing not supported, 0 files not compiled; served by the same plugin jar as the current line, through its compat bands |
| `2.5.0-Beta2` | current line (Kettle's own build version) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0`: full suite (666), nothing not applicable, nothing not supported; published (see the in-process compiler note below) |

## "Not supported" versus "not applicable"

Two different things can keep a cell of the matrix from running, and this page never mixes them:

- **Not supported** means the construct or version exists, but Kettle (or its test harness) cannot handle it
  today. It is a limitation, a candidate to close, and it counts against coverage. Examples: a K1 front-end
  behaviour Kettle does not reproduce, a compiler flag the harness does not thread.
- **Not applicable** means the case does not exist on that Kotlin line or Scala version at all: context
  parameters before Kotlin 2.2, `ExperimentalExtendedContracts` before Kotlin 2.2, a Scala 3 feature introduced
  after 3.3 on the 3.3 floor leg. It is not a hole in support, not a gap and not an exclusion that lowers coverage.

In the tested-combinations table, the plugin cell reads `N run, N not applicable (...), N not supported (...)`.
The `kotlin-line-exclusions` category tokens map as follows:

| Ledger category | Reads as | Why |
|---|---|---|
| `CONSTRUCT-ABSENT` | not applicable | the construct does not exist on this line (or only behind an experimental flag the line does not enable) |
| `API-ABSENT` | not applicable | the compiler API the test probes does not exist on this line, so its file is not compiled |
| `K1-BEHAVIOURAL` | not supported | a real front-end or compiler-release behaviour difference that Kettle does not reconcile |
| `OTHER` | not supported | an environment gap, for example a compiler flag the harness does not thread |
| `CEILING` | not supported | a measured upper limit of the line or tooling; no entry uses it today |
| `FIXTURE-CLASSPATH` | neither | a test-harness classpath matter; no entry uses it today |

## Scala 3 legs

CI runs three Scala 3 legs, generated from `kettleScalaPushLegs` in `gradle.properties`:

- **`3.3.9`, the TASTy floor leg** (the newest 3.3.x patch; the leg is not pinned to 3.3.8 itself). It is the only
  CI check that Kettle's TASTy 28.3-0 output is accepted by the Scala 3.3 compiler line, the oldest one Kettle
  targets. On every push it runs the same jobs as the other legs, including the six Kotlin-line jobs; pull requests
  skip it.
- **`3.9.0`, the LTS leg.** The full suite plus the six frozen-Kotlin-line jobs. It is the only leg pull requests
  run, and the run counts in the Kotlin-line table above are recorded on it.
- **`3.10.1`, the newest release leg.** The newest Scala 3 release the repository has been checked against,
  pinned in `kettleScalaPushLegs` so that a new release candidate cannot turn the run red unannounced. It is a
  blocking leg: a failure there fails the run like any other leg. It is moved forward by editing the pin.

Manually triggered nightly builds (3.3, 3.9, main) make no claim either.

Some fixtures are version-gated on the Scala side (`minScalaVersion`/`maxScalaVersion` in the fixture's
`setup.properties`). These are **not applicable**, not unsupported, on the legs where scalac itself lacks, or has
already dropped, the behaviour they exercise; JUnit reports each as skipped with a reason:

| Fixture group | Behaviour | Not applicable on |
|---|---|---|
| Multi-source extension overloads (3 fixtures, `minScalaVersion=3.4`) | SIP-54 overloads exist from Scala 3.4 and were never backported to 3.3.x | the `3.3.9` floor leg |
| Multi-file facade statics reachable (1 fixture, `minScalaVersion=3.10`) | Java statics inherited from a superclass resolve from Scala 3.10 | `3.3.9` and `3.9.0` |
| Multi-file facade statics blocked (1 fixture, `maxScalaVersion=3.9`) | pins the limitation that exists only up to 3.9 | `3.10.1` |

Nothing else in the Scala legs is gated by version, so the other cases run on all three legs.

Every cell above is a real test run on every push to `main`, not a claim read off release notes.

## What "representative line" means

Each older Kotlin minor line is represented by one fixed patch release — the final patch of that minor line:
`1.9.25` for 1.9.x, `2.0.21` for 2.0.x, `2.1.21` for 2.1.x, `2.2.21` for 2.2.x, `2.3.21` for 2.3.x, and
`2.4.21` for 2.4.x. These are deliberately pinned historical test targets: they do not move when Kotlin ships
new releases. Listing a line here says nothing about whether JetBrains still supports or patches it — Kettle
makes no claim either way. Other patch releases of the same minor line are expected to behave the same but
are not tested. The current line moves forward with routine Kotlin upgrades, together with its kctfork
pairing.

## Known gap: the current line's in-process compiler

The pinned `kettleKotlinVersion` (`2.5.0-Beta2`) drives the compiler-plugin SPI and puts
`kotlin-compiler:2.5.0-Beta2` on the default test classpath. kctfork `0.14.0`, the newest kctfork release,
pulls in its own, unforced `kotlin-compiler-embeddable:2.4.20` as a transitive dependency, and kctfork drives
that embeddable compiler in-process — so the default suite's in-process compiler is one minor behind the
pin. The two artifacts have different Maven coordinates (`kotlin-compiler` vs `kotlin-compiler-embeddable`),
so Gradle's conflict resolution never reconciles them, which is also why no version-literal grep catches
this.

Measured with `./gradlew -q :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath`:

```
+--- org.jetbrains.kotlin:kotlin-compiler:2.5.0-Beta2
...
+--- dev.zacsweers.kctfork:core:0.14.0
|    ...
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20
|    |    +--- org.jetbrains.kotlin:kotlin-build-tools-api:2.4.20 -> 2.5.0-Beta2
|    |    +--- org.jetbrains.kotlin:kotlin-stdlib:2.4.20 -> 2.5.0-Beta2 (*)
```

No kctfork release targets Kotlin 2.5.x yet, so there is nothing to pair with: forcing an override onto a
compiler kctfork itself has never built against would trade a disclosed, known skew for an undiagnosed one.
Closing this gap waits on an upstream kctfork release that supports 2.5.x; see
[`version-configuration.md`](contributing/version-configuration.md)'s "Known ceiling" section.

## Not covered

- The published `com.halotukozak:kettle-compiler-plugin` jar serves Kotlin 2.0 and newer: the plugin's own code is
  compiled once against the current line, and one small compat band per older line (2.0 to 2.2, 2.3 and 2.4) carries the
  compiler calls whose binary shape differs. Kotlin 1.9 is not served by it; a 1.9 plugin build is compiled and tested
  in this repository but not published, so an author-side build on 1.9 does not get a matching published plugin yet.
- The compiler-plugin tests that do not run on older lines are listed with a category and reason in
  `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt` through `kt24.txt`. Only the "not supported" entries
  (K1 behavioural, harness gaps) are limitations; the "not applicable" entries are constructs that do not exist on
  that line and are not a coverage gap.
- On `1.9.25` and `2.0.21` the one `context(...)` parameter Result-receiver case is not applicable, because context
  parameters do not exist on those front ends (they arrive in 2.2): the `ResultValueClassRuntimeRoundTripTest`
  context-parameter derive test is a `CONSTRUCT-ABSENT` ledger entry and its plugin-derive fixture
  `resultvc-result-context-receiver-executes-from-a-real-scala-call` is reported SKIPPED. The remaining Result
  receiver shapes (generic, plain, function-typed, member) run and pass on both lines.
- Scala 3 versions other than the three legs listed under "Scala 3 legs" (`3.3.9`, `3.9.0`, `3.10.1`) are not tested. The Kotlin-line table above is measured on the `3.9.0` leg only.

## Real-world validation

Kettle is validated against real Arrow on both delivery paths:

- **Author-side**: a pinned subset of real `arrow-core` source (Arrow 2.2.3, commit `5b3db44`), fetched at
  test time by `:kettle-compiler-plugin:prepareArrowSources`. The pin is `kettleArrowPin` in `gradle.properties`;
  the 28 files used are listed in
  [`arrow-sources.manifest`](../kettle-compiler-plugin/arrow-sources.manifest). The tests fetch Apache-2.0 `arrow-core`
  sources and nothing is redistributed.
  [`examples/feature-showcase/`](../examples/feature-showcase/README.md) demonstrates every shipped Kotlin construct
  end to end (real kotlinc, real Kettle plugin, real `scalac`, real JVM execution).
- **Consumer-side**: real `io.arrow-kt:arrow-core:2.2.3` from Maven Central, with no Kettle anywhere in Arrow's own
  build, consumed through the Gradle `com.halotukozak.kettle.consumer` plugin and through `kettle-sbt-plugin`. Both
  compile with `-Werror` and execute `Either`/`Option`/`Ior`/extension-function/variance usage on a real JVM on the
  3.9.0 LTS leg, on the 3.3 floor leg (TASTy acceptance) and on `next`.

What a Scala 3 consumer can do today, on either path: construct and pattern-match data classes and sealed hierarchies
(including exhaustiveness checking) with genuine `unapply` destructuring; call extension functions with Scala 3
dot-syntax; call top-level functions and properties with no wrapper class; use declaration-site variance, named and
default arguments, operator overloading, companion factory patterns, delegated and mutable properties, `internal`
visibility, context parameters, `fun interface`/SAM conversion, and function-typed parameters and returns. The
per-construct tables are in [`guide/supported.md`](guide/supported.md) and
[`guide/feature-parity.md`](guide/feature-parity.md).

What it cannot do yet is listed in [`guide/feature-parity.md`](guide/feature-parity.md).
[`ARROW-COVERAGE-BASELINE.md`](../kettle-compiler-plugin/src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md) is the
measured, per-construct list for the pinned Arrow subset (a ratcheted regression test, not only documentation).

Run it yourself:

```bash
./gradlew :kettle-compiler-plugin:test --tests "halotukozak.kettle.plugin.Arrow*" -PscalaTestVersion=3.9.0
cd examples/feature-showcase && ./run.sh
```

## How CI runs the matrix

The Scala 3 legs are generated from `kettleScalaPushLegs` in `gradle.properties` (see "Scala 3 legs" above). The
main jobs per leg are:

- `build`: compiles everything, including the six older-line test source sets (`testKt19Classes` through
  `testKt24Classes`).
- `plugin on Kotlin X`: runs the plugin suite on one older Kotlin line (`testKt19` through `testKt24`).
- `test-plugin` and `test-rest`: run the current-line plugin suite and the remaining module suites.

On pushes, schedules and manual runs every job runs on every Scala 3 leg. On pull requests only the primary leg
runs, so a pull request does not exercise the `3.3.9` floor or `3.10.1` legs; those run once the change is on
`main`. Locally, `./gradlew :kettle-compiler-plugin:testAllKotlinLines` runs the default suite and all six line
suites in one invocation.

## Where the versions come from

`gradle.properties` is the single source of truth for every version in the table above — see
[`version-configuration.md`](contributing/version-configuration.md) for the full knob-by-knob breakdown. Update this table
when those values change.
