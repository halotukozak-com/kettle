# Phase 92 gate evidence

## Phase base

`661b646ace93eb0fa299e5587662719349ad7d37` (`docs(92): plan phase 92 -- sweep wave 3 (coroutines/datetime
re-confirmation)`) -- the parent of this phase's own first commit
(`4ded39f5 build(92-01): bump kettle-coroutines-runtime's kotlinxCoroutinesCore pin to 1.11.0, reconciling
it with kettle-testkit's own probe`).

## Library results

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlinx-coroutines-core | FULL PASS | 15/15 | companion/object factory, suspend, generics | 7 (skipped) + 214 (frontend diagnostics) | 0 | none | none (zero extra Kotlin-@Metadata siblings per 89-RESOLUTION-EVIDENCE.md) |
| kotlinx-datetime | FULL PASS | 9/9 | companion/object factory, generics, defaultArgs, valueClass | 4 | 0 | category 3 (non-blocking, disclosed below; not a Kettle derivation gap) | none (zero extra Kotlin-`@Metadata` siblings per `89-RESOLUTION-EVIDENCE.md`) |

Verbatim verdict lines, copied from each library's own evidence file:

```
KOTLINX-COROUTINES-CORE-VERDICT: FULL PASS
KOTLINX-DATETIME-VERDICT: FULL PASS
```

Both verdicts are FULL PASS -- the first sweep wave this milestone to land zero PARTIAL/BLOCKED among its
own libraries. `kotlinx-coroutines-core` is a pure regression re-confirmation (bump 1.8.0 -> 1.11.0,
identical 15/15 test suite, zero new skip/refuse/runtime-failure). `kotlinx-datetime`'s FULL PASS stands
because its one measured finding (the mangled `Instant.plus-LRDsOJo`/`minus-LRDsOJo` reachability probe,
Method 9) is designed to pass given its own measured outcome regardless of which of three outcomes held,
and only Method 8 (the basic `Clock`/`Instant` construction) failing would have forced PARTIAL -- it
passed cleanly, with both its live-invariant and deterministic-exact-value halves green.

## Scope notes

- Divergence (a) (`exposed-core`'s own classpath-only `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` sibling)
  needs no reconciliation with `kotlinxDatetimeProbe`'s independent `0.8.0` pin -- the two are correctly
  independent, and `exposed-core`'s sibling was never independently derived or smoke-tested by Phase 90.
- The three Touchlab `stately-*-jvm` siblings under `koin-core` are unrelated to this phase -- already
  closed by Phase 91.
- `kotlin.time.Duration`'s own full public surface beyond the one representative `Instant`/`Clock` round
  trip (and the one mangled-member reachability probe) is out of scope -- this phase measures one
  representative round trip, not an exhaustive sweep of every `kotlin.time` type.

## Cross-library collision check

Verbatim, from `CoroutinesDatetimeCollisionTest`'s own JUnit `system-out`
(`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.CoroutinesDatetimeCollisionTest.xml`):

```
WAVE3-DERIVED-JARS: [.../kotlinx-datetime-jvm-derived.jar, .../kotlinx-coroutines-core-jvm-derived.jar]
WAVE3-DUPLICATE-ENTRIES: []
WAVE3-SHARED-FACADE-PACKAGES: []
WAVE3-UNION-SIBLINGS: [kotlin-stdlib-2.4.20.jar, annotations-23.0.0.jar]
WAVE3-COMBINED-E2E: 2024-01-01|2024-01-01|true|done
```

Across both jars that derive (`kotlinx-datetime-jvm-0.8.0.jar`, `kotlinx-coroutines-core-jvm-1.11.0.jar`):
zero `.class`/`.tasty` entries are shared by more than one jar, and zero Scala packages receive a
`$package` facade from more than one jar. A combined Scala 3 consumer compiled under `-Werror` against
both derived jars plus the de-duplicated union of both libraries' own siblings (`kotlin-stdlib-2.4.20.jar`,
`annotations-23.0.0.jar` -- no version clash observed across this wave's own two libraries' siblings) plus
`kettle-runtime`'s own jar (needed to resolve the derived coroutines jar's own `CoroutineSuspended`-marker
reference, the same mechanism `ArrowConsumerProofTest.kettleRuntimeJar` already names for an unrelated
library), with zero `Toplevel definition` package-merge errors, executing on a real JVM returned the exact
expected concatenation of each library's own already-passing call (one already-passing call per library:
the `LocalDate` common+jvm round trip, and `CompletableDeferred("done")`'s `isCompleted`/`getCompleted`
round trip).

```
COLLISION-CHECK: ZERO COLLISION
```

## Module gate

Command: `./gradlew :kettle-testkit:test --rerun --console=plain`

```
BUILD SUCCESSFUL in 5m 23s
```

JUnit XML totals (`kettle-testkit/build/test-results/test/TEST-*.xml`): **336 tests, 0 failures, 0 errors,
1 skipped** (`ContextReuseCanaryTest > wall clock - per-compile ContextBase versus shared ContextBase`, a
pre-existing, intentionally-gated wall-clock canary spike, unrelated to this phase -- the same single skip
this project's own standing baseline names; 91-GATE-EVIDENCE.md recorded 333 tests with the identical
single skip, and this phase adds exactly 3 new test methods -- the 2 new `KotlinxDatetimeConsumerProofTest`
methods from 92-02 and this closing plan's own `CoroutinesDatetimeCollisionTest` -- accounting for the
333 -> 336 delta).

Command: `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain`

```
BUILD SUCCESSFUL in 57s
```

JUnit XML totals (`kettle-coroutines-runtime/build/test-results/test/TEST-*.xml`): **15 tests, 0 failures,
0 errors, 0 skipped** (the same 5-class, 15-test suite 92-01 already baselined and re-confirmed at the
bumped `1.11.0` pin).

Per-failure attribution table: **empty -- there are zero failing test classes in either module's run.** No
base-reproduction step is needed because nothing failed here to attribute.

## Zero engine fix

`git log --format='%h %s' 661b646a..HEAD --grep='(92-0'` lists 7 commits (92-01 through this closing
plan's own Task 1 commit). For every one, `git show --stat --format= <sha> -- '*/src/main/*'` is empty:

```
commit 4ded39f5: []
commit 9cfb9a95: []
commit 0a5efd17: []
commit 5d28a020: []
commit 17b87e72: []
commit e593d131: []
commit 60c3ba53: []
```

`git log --format='%h %s' 661b646a..HEAD --grep='(92-0' -- '*.gradle.kts'` lists zero commits -- this
phase's sole Gradle-touching change is `4ded39f5`'s own `gradle/libs.versions.toml` version-catalog bump
(a `.toml` file, not a `.gradle.kts` script), confirmed separately:
`git log --format='%h %s' 661b646a..HEAD --grep='(92-0' -- 'gradle/libs.versions.toml'` lists exactly
`4ded39f5`. Zero `*/src/main/*` changes and zero `*.gradle.kts` changes across all 7 of this phase's own
commits confirm no Kettle engine fix landed anywhere in this phase's diff.

PHASE92-GATE: PASS
