# Phase 98 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run before any module invocation. The directory did not exist beforehand
either (`ls ~/.kettle/consumer-cache` -> "No such file or directory" both before and after the `rm -rf`),
confirming a genuinely fresh, cache-free run for every module below.

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## Gate commands, base hash, HEAD hash

Per `98-VALIDATION.md`'s own "Full suite command", one module per `--rerun` invocation, run sequentially
(never concurrently in this tree):

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-model:test --rerun --continue --console=plain
./gradlew :kettle-metadata-frontend:test --rerun --continue --console=plain
./gradlew :kettle-mapper:test --rerun --continue --console=plain
./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain
./gradlew :kettle-consumer:test --rerun --continue --console=plain
./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain
./gradlew :kettle-testkit:test --rerun --continue --console=plain
```

- **Pre-phase base:** `1ebb3ec0` (the commit immediately before `768c5334`, 98-01's first commit).
- **HEAD at gate time:** `1e1694b4` (98-03's own plan-summary commit; this plan's own Task 1 has not yet
  committed anything at the time this run was taken).

Decided only from each log's own `grep -n '^BUILD'` line, never a job's exit code:

| Module | BUILD line |
|---|---|
| `kettle-model` | `BUILD SUCCESSFUL in 5s` |
| `kettle-metadata-frontend` | `BUILD SUCCESSFUL in 5s` |
| `kettle-mapper` | `BUILD SUCCESSFUL in 4s` |
| `kettle-tasty-emitter` | `BUILD SUCCESSFUL in 1m 44s` |
| `kettle-consumer` | `BUILD SUCCESSFUL in 17s` |
| `kettle-compiler-plugin` | `BUILD SUCCESSFUL in 12m 50s` |
| `kettle-testkit` | `BUILD SUCCESSFUL in 4m 43s` |

All 7 `BUILD SUCCESSFUL` -- zero `BUILD FAILED` anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- clean derivation, zero exception, zero skips

`MoshiKotlinRealLibraryConsumerProofTest > the real jar derives cleanly with zero exception, zero skips, and
both units carry a tasty entry` -- PASSED (confirmed in THIS fresh run's own XML, not merely cited from
98-03's earlier run). System-out, this run:

```
[MoshiKotlinRealLibraryConsumerProofTest] frontEndDiagnostics (1):
  MetadataDiagnostic(subject=kotlin/collections/MutableMap.MutableEntry, reason=unresolved classifier on the classpath, location=KotlinJsonAdapter.kt)
[MoshiKotlinRealLibraryConsumerProofTest] skipped (0):
[MoshiKotlinRealLibraryConsumerProofTest] mapperUnsupported (0):
[MoshiKotlinRealLibraryConsumerProofTest] derived .tasty entries: [com/squareup/moshi/KotlinJsonAdapterFactory.tasty, com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterFactory.tasty]
```

`d.skipped.isEmpty()` holds (printed `skipped (0)`), and both of moshi-kotlin's two real classes carry a
`.tasty` entry in the derived jar -- `DerivedJarAssembler.assemble` returns a normal report instead of
throwing, closing ROADMAP Phase 98's SC1.

### SC2 -- the guard distinguishes legitimate-zero from genuine-failure (both fixtures)

`DerivedJarAssemblerTest` (Fixture A, positive -- a genuinely all-plain jar), this run's own fresh XML:

```
<testsuite name="dev.kettle.consumer.DerivedJarAssemblerTest" tests="9" skipped="0" failures="0" errors="0" timestamp="2026-10-22T23:32:01.190Z" ...>
<testcase name="a genuinely all-plain jar derives with zero exception and zero runtime-backing skips(Path)"/>
<testcase name="the derived jar for a genuinely all-plain jar still carries at least one tasty entry(Path)"/>
```

All 9/9 green -- the 7 pre-existing fixture cases plus both Fixture-A cases.

`WholeJarSidecarGuardTest` (Fixture B, negative control -- a genuinely non-plain `MappedModule` with the
sidecar deliberately absent still throws), this run's own fresh XML:

```
<testsuite name="dev.kettle.consumer.WholeJarSidecarGuardTest" tests="2" skipped="0" failures="0" errors="0" timestamp="2026-10-22T23:32:12.629Z" ...>
<testcase name="does not throw when zero sidecars were expected, even with none on disk(Path)"/>
<testcase name="throws when a sidecar was expected but none exists on disk(Path)"/>
```

Both 2/2 green -- the guard's original protection (throwing when a sidecar was expected but absent) is
unweakened, and the legitimate-zero case does not throw. Single Scala leg only, confirmed above
(`kettleScalaLtsVersion` == `kettleScalaLatestVersion`, both `3.9.0`).

### SC3 -- both real classes reachable and usable from a real Scala 3 consumer

All 3 flipped probe tests, this run's own fresh XML, exact value assertions (zero `assertThrows` anywhere
in the file, confirmed by test name text below):

- `AdapterProbe -- the reflective Kotlin adapter constructs a data class applying its constructor default` --
  PASSED. Asserts `"7|g|{\"label\":\"g\",\"weight\":3}|true"` (weight|label|toJson|equals(g, Gadget(g,7))).
- `FactoryProbe -- the factory itself produces an adapter only for Kotlin classes` -- PASSED. Asserts
  `"KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()|null"` (factory.create for a Kotlin class
  vs. a non-Kotlin class).
- `MissingProbe -- a missing required property is reported by the reflective adapter` -- PASSED. Asserts
  `"Required value 'label' missing at $"` (the real `JsonDataException` message when `label` is omitted).

All compiled under `-Werror` via `ConsumerJarOracle.compileAgainst` and executed on a real JVM via
`ConsumerJarOracle.run`, against the real, unmodified `moshi-kotlin:1.15.2` jar. Both of moshi-kotlin's two
real classes (`com.squareup.moshi.KotlinJsonAdapterFactory`,
`com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory`) are reachable and usable, closing ROADMAP Phase
98's SC3.

### Full class confirmation

`MoshiKotlinRealLibraryConsumerProofTest`'s full class run, this fresh gate's own XML:

```
<testsuite name="dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest" tests="5" skipped="0" failures="0" errors="0" timestamp="2026-10-22T23:49:15.524Z" ...>
```

5/5 green: the 3 SC3 probes, the SC1 derivation test, and 98-01's own measurement test (`moshi-kotlin's own
two real units need zero RuntimeBackingSpec sidecars -- the guard's positive signal, measured directly`,
system-out `MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: 0`, unchanged from 98-01/98-02).

## Module runs

(Counts summed directly from each module's `build/test-results/test/*.xml`, immediately after the gate run,
before any other Gradle invocation touched those directories.)

| Module | Tests | Failures | Errors | Skipped | Newest XML timestamp | BUILD line |
|---|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | 2026-10-23 01:29:12 | `BUILD SUCCESSFUL in 5s` |
| kettle-metadata-frontend | 134 | 0 | 0 | 0 | 2026-10-23 01:29:26 | `BUILD SUCCESSFUL in 5s` |
| kettle-mapper | 404 | 0 | 0 | 0 | 2026-10-23 01:29:49 | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-23 01:31:50 | `BUILD SUCCESSFUL in 1m 44s` |
| kettle-consumer | 44 | 0 | 0 | 0 | 2026-10-23 01:32:12 | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | 2026-10-23 01:45:07 | `BUILD SUCCESSFUL in 12m 50s` |
| kettle-testkit | 349 | 0 | 0 | 1 | 2026-10-23 01:49:59 | `BUILD SUCCESSFUL in 4m 43s` |
| **Total** | **2482** | **0** | **0** | **1** | | |

`kettle-consumer`'s 44 (vs. 97-GATE-EVIDENCE.md's 40) reflects this phase's own 4 new tests: 98-01's 2
Fixture-A cases folded into `DerivedJarAssemblerTest` (7 -> 9) and 98-02's 2 new `WholeJarSidecarGuardTest`
cases. `kettle-testkit`'s 1 skip is `ContextReuseCanaryTest` (confirmed via
`grep -A2 '<skipped' TEST-dev.kettle.testkit.spike.ContextReuseCanaryTest.xml`), the same standing,
pre-existing skip `95-/96-/97-05-/97-GATE-EVIDENCE.md` already recorded -- unrelated to this phase's own
fixtures.

Zero failures and zero errors anywhere: `grep -l 'failures="[1-9]'` and `grep -l 'errors="[1-9]'` across every
`TEST-*.xml` in all 7 modules both returned empty.

## Failure attribution

None -- every one of the 2482 tests across all 7 modules either passed or was the single standing
`ContextReuseCanaryTest` skip (confirmed pre-existing by name against the prior phases' own gate evidence; no
base-worktree reproduction was needed because zero failures or errors occurred in this run, so no
`git worktree add`/`git worktree remove` cycle was required). `git worktree list` was already confirmed clean
(only the main working tree) before this gate began, and nothing in this task added a worktree.

## Known residuals (carried forward, non-gating)

- The 3 standing baseline failures named in Phase 97's own gate evidence
  (`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) live
  in `kettle-coroutines-runtime`/`kettle-gradle-plugin`, neither of which is in this phase's own 7-module full
  suite (`98-VALIDATION.md`'s "Full suite command" names exactly `kettle-model`, `kettle-metadata-frontend`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-compiler-plugin`, `kettle-testkit`) --
  expected and non-gating per the plan's own standing-constraint note; not reproduced or re-confirmed by this
  gate because they are out of this gate's own module scope.

## PHASE98-GATE: PASS

Every row of this phase's own measured scope (SC1 clean derivation / SC2 guard distinguishes legitimate-zero
from genuine-failure, proven by both Fixture A and Fixture B / SC3 both real classes reachable and usable
from a real Scala 3 consumer) is GREEN on a fresh, cache-cleared run against the real, unmodified
`moshi-kotlin:1.15.2` jar, single Scala leg (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` ==
`3.9.0`). All 7 touched modules report `BUILD SUCCESSFUL` with zero failures and zero errors (2482 tests
total); the only skip is the standing, pre-existing `ContextReuseCanaryTest`. The 3 standing baseline failures
named in Phase 97's own gate evidence live outside this phase's own 7-module full-suite scope and are
expected and non-gating.

PHASE98-GATE: PASS (disclosed: local module runs, not hosted CI)
