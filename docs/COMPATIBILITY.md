# Compatibility

A "Kotlin line" below means the version of `kotlinc` that compiled the Kotlin code Kettle reads (consumer-side), or the compiler Kettle's own plugin runs inside while that code is being compiled (author-side). Kettle's own build always uses one Kotlin version, whichever line it is testing against.

## Tested combinations

| Kotlin line | Kind | Scala 3 versions | Consumer-side (derive from a published jar) | Author-side compiler plugin |
|---|---|---|---|---|
| `1.9.25` | representative line (1.9.x) | `3.9.0` | tested: every construct category | tested: 596 run, 0 failures, 57 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 2 files not applicable (API absent, not compiled) |
| `2.0.21` | representative line (2.0.x) | `3.9.0` | tested: every construct category | tested: 593 run, 0 failures, 57 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 2 files not applicable (API absent, not compiled) |
| `2.1.21` | representative line (2.1.x) | `3.9.0` | tested: every construct category | tested: 598 run, 65 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 0 files not compiled |
| `2.2.21` | representative line (2.2.x) | `3.9.0` | tested: every construct category | tested, with `-Xcontext-parameters` passed: 629 run, 1 not applicable (construct absent on this line), 0 not supported (K1 behavioural), 33 not supported (vendored Arrow's `holdsIn` contract needs a compiler flag the harness does not thread), 0 files not compiled |
| `2.3.21` | representative line (2.3.x) | `3.9.0` | tested: every construct category | tested, with `-Xcontext-parameters` passed: 665 run, 1 not applicable (construct absent on this line), 0 files not compiled |
| `2.4.21` | representative line (2.4.x) | `3.9.0` | tested: every construct category | tested: 666 run, nothing not applicable, nothing not supported, 0 files not compiled |
| `2.5.0-Beta2` | current line (Kettle's own build version) | `3.9.0` | tested: every construct category | tested: full suite (666), nothing not applicable, nothing not supported |

Each older minor line is represented by one pinned patch release. Pins do not move when Kotlin ships new releases, and listing a line says nothing about whether JetBrains still patches it. Other patch releases of a line are expected to behave the same but are not tested. The current line moves forward with routine Kotlin upgrades.

The published `com.halotukozak:kettle-compiler-plugin` is built for the current Kotlin line only. The older-line plugin builds are compiled and tested in the repository but not published, so an author-side build on an older line has no matching published plugin.

## "Not supported" versus "not applicable"

Two different things can keep a cell of the matrix from running:

- **Not supported**: the construct or version exists, but Kettle (or its test harness) cannot handle it. It is a limitation and counts against coverage. Examples: a K1 front-end behaviour Kettle does not reproduce, a compiler flag the harness does not thread.
- **Not applicable**: the case does not exist on that Kotlin line or Scala version at all, such as context parameters before Kotlin 2.2 or a Scala 3 feature introduced after 3.3 on the 3.3 floor leg. It is not a gap and does not lower coverage.

In the table, the plugin cell reads `N run, N not applicable (...), N not supported (...)`. Each test that does not run on an older line is listed with a category and a reason in `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt` through `kt24.txt`:

| Ledger category | Reads as |
|---|---|
| `CONSTRUCT-ABSENT` | not applicable: the construct does not exist on this line, or only behind an experimental flag the line does not enable |
| `API-ABSENT` | not applicable: the compiler API the test probes does not exist on this line, so its file is not compiled |
| `K1-BEHAVIOURAL` | not supported: a front-end or compiler-release behaviour difference Kettle does not reconcile |
| `OTHER` | not supported: an environment gap, such as a compiler flag the harness does not thread |
| `CEILING` | not supported: a measured upper limit of the line or tooling |
| `FIXTURE-CLASSPATH` | neither: a test-harness classpath matter |

## Scala 3 legs

CI runs three Scala 3 legs, taken from `kettleScalaPushLegs` in `gradle.properties`:

- **`3.3.9`, the TASTy floor leg.** The only check that Kettle's TASTy 28.3-0 output is accepted by the Scala 3.3 compiler line, the oldest Kettle targets. It runs on every push; pull requests skip it.
- **`3.9.0`, the LTS leg.** The full suite plus the six frozen-Kotlin-line jobs. It is the only leg pull requests run, and the run counts in the table above are recorded on it.
- **`3.10.1`, the newest release leg.** The newest Scala 3 release the repository has been checked against, pinned so that a new release cannot turn the run red unannounced. It is blocking: a failure there fails the run.

Manually triggered nightly builds (3.3, 3.9, main) make no claim either.

Some fixtures are gated by Scala version (`minScalaVersion` and `maxScalaVersion` in the fixture's `setup.properties`). They are not applicable on the legs where scalac lacks, or has already dropped, the behaviour they exercise, and JUnit reports each as skipped with a reason:

| Fixture group | Behaviour | Not applicable on |
|---|---|---|
| Multi-source extension overloads (3 fixtures) | SIP-54 overloads exist from Scala 3.4 and were never backported to 3.3.x | `3.3.9` |
| Multi-file facade statics reachable (1 fixture) | Java statics inherited from a superclass resolve from Scala 3.10 | `3.3.9` and `3.9.0` |
| Multi-file facade statics blocked (1 fixture) | pins a limitation that exists only up to 3.9 | `3.10.1` |

Scala 3 versions other than these three legs are not tested. The Kotlin-line table is measured on the `3.9.0` leg only.

## Real-world validation

Kettle is validated against real Arrow on both delivery paths:

- **Author-side**: a pinned subset of real `arrow-core` source (28 files), fetched at test time and compiled with the Kettle plugin. Nothing is redistributed.
- **Consumer-side**: real `io.arrow-kt:arrow-core` from Maven Central, with no Kettle anywhere in Arrow's own build, consumed through the Gradle `com.halotukozak.kettle.consumer` plugin and through `kettle-sbt-plugin`. Both compile with `-Werror` and execute `Either`, `Option`, `Ior`, extension-function and variance usage on a real JVM on the `3.9.0` leg, the `3.3.9` floor leg and the newest release leg.

What a Scala 3 consumer can do is listed in [Features](guide/features.md), and what it cannot in [Unsupported features](guide/unsupported-constructs.md).
