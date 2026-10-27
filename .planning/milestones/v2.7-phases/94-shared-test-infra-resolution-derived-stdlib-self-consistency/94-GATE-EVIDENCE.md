# Phase 94 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache`, then `./gradlew :kettle-runtime:deriveStdlibJar --rerun-tasks --console=plain`:
log contains `> Task :kettle-runtime:deriveStdlibJar` (executed, not `UP-TO-DATE`), `BUILD SUCCESSFUL in 18s`.

Derived jar sha256: `d99b7db29094444308beda16595f9e6b138085c0dd12e91e92ef10c2e3db507f` -- byte-identical to
94-02-SUMMARY.md's recorded post-fix value, confirming the fresh, cache-cleared re-derivation reproduces the
same fix, not a stale cached copy.

Derivation report header: `Kettle: derived .../kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar —
patched=194 created=0 backed=264 skipped=5481`. `grep -ciE "IncompatibleClassChange|overrides final"
derivation-report.txt` = 0.

## Success criteria re-confirmation

- **SC1** (`ConsumerJarOracleKotlinStdlibJarTest`): 2/2, 0 failures, 0 errors (XML timestamp
  `2026-10-20T20:30:50.193Z`) -- the sha256-identity regression test still holds against the real,
  Gradle-resolved stdlib jar, from inside `kettle-testkit`'s own test JVM.
- **SC2** (`DerivedStdlibSelfConsistencyTest`): 3/3, 0 failures, 0 errors (XML timestamp
  `2026-10-20T20:32:17.061Z`). System-out: whole-jar load scan L1 `classes=1251 failures=0` (the freshly
  re-derived stdlib jar), control L2 `classes=994 failures=0` (the real `kotlin-stdlib-2.4.20.jar`); S1 (the
  real Scala 3 `ArrayDeque`-through-`AbstractMutableList` consumer) passes, producing the `"3:zac"` result
  string pinned in 94-02-SUMMARY.md. Single Scala leg only: `grep -n "kettleScala" gradle.properties` shows
  `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0` -- identical, so no second leg exists to
  run.
- **SC3** (workaround removal, Task 1 of this plan): both real-library proof tests' local stdlib-ordering
  workarounds removed; every method's PASSED/FAILED outcome before and after the removal is identical (full
  tables below).
- **SC4** (fresh cache-cleared suite-wide sweep): see "Module runs" and the linkage-error sweep below -- zero
  `IncompatibleClassChangeError`/`overrides final method` anywhere, zero remaining
  `Unit::class.java.protectionDomain` lookup anywhere in `kettle-testkit/src`.

### Task 1 before/after tables (SC3)

`KoinCoreRealLibraryConsumerProofTest` -- baseline (workaround present, cache cleared,
`TEST-dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest.xml` timestamp
`2026-10-20T20:27:26.437Z`): 5 tests, 0 failures, 0 errors.

| Test method | Baseline | After removal |
|---|---|---|
| Koin-get's KClass overload retrieves a qualifier-scoped binding from the same fixture Module | PASSED | PASSED |
| Koin-get's own JvmOverloads-defaulted qualifier and parameters arity resolves to the same default binding as the fully-explicit-arguments overload | PASSED | PASSED |
| UNEXPECTED GAP -- KoinJavaComponent's object members are compiled static-only, so a real retrieval call throws NoSuchMethodError | PASSED | PASSED |
| the fixture's real reified single-T DSL registers a default binding that GlobalContext plus Koin-get retrieves correctly | PASSED | PASSED |
| the real jar derives, its non-reified startup surface is unskipped, and all seven reified registrations and retrievals are refused by exact name | PASSED | PASSED |

After-removal XML timestamp: `2026-10-20T20:28:39.665Z`, 5 tests, 0 failures, 0 errors -- identical outcome set.

`KotlinxSerializationJsonRealLibraryConsumerProofTest` -- baseline (workaround present, cache cleared,
XML timestamp `2026-10-20T20:27:58.950Z`): 5 tests, 0 failures, 0 errors.

| Test method | Baseline | After removal |
|---|---|---|
| Json Default round-trips built-in serializers | PASSED | PASSED |
| JsonObject's own Map element access is unreachable from Scala due to unemitted interface delegation | PASSED | PASSED |
| a sealed hierarchy encodes and decodes polymorphically through the real Json builder | PASSED | PASSED |
| Json Default itself is unreachable from Scala due to a real name collision with the builder function | PASSED | PASSED |
| the real jar derives and none of the JSON smoke call sites is skipped or refused | PASSED | PASSED |

After-removal XML timestamp: `2026-10-20T20:29:07.780Z`, 5 tests, 0 failures, 0 errors -- identical outcome set.

Zero methods flipped PASSED -> FAILED. `git diff --stat b18cb422~1..b18cb422` lists exactly the two test
files (see Task 1 commit `b18cb422`).

## Module runs

Fresh, cache-cleared (`~/.kettle/consumer-cache` removed before the `deriveStdlibJar --rerun-tasks` above),
one module per invocation, `--rerun --continue`:

| Module | Tests | Failures | Errors | Skipped | XML timestamp | BUILD line |
|---|---|---|---|---|---|---|
| kettle-testkit | 342 | 0 | 0 | 1 | 2026-10-20T20:32:01.225Z | `BUILD SUCCESSFUL in 4m 36s` |
| kettle-tasty-emitter | 738 | 0 | 0 | 0 | 2026-10-20T20:36:42.820Z | `BUILD SUCCESSFUL in 1m 47s` |
| kettle-consumer | 40 | 0 | 0 | 0 | 2026-10-20T20:37:22.186Z | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 640 | 0 | 0 | 0 | 2026-10-20T20:41:20.718Z | `BUILD SUCCESSFUL in 12m 21s` |
| kettle-gradle-plugin | 84 | 3 | 0 | 3 | 2026-10-21T08:38:18.930Z | `BUILD FAILED in 48m 53s` |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 | 2026-10-21T09:35:57.527Z | `BUILD SUCCESSFUL in 23s` |
| **Total** | **1859** | **3** | **0** | **4** | | |

The single kettle-testkit skip is the pre-existing `ContextReuseCanaryTest > wall clock` wall-clock canary
spike, unrelated to this phase (named in prior phases' own gate sections as a standing baseline skip). The 3
kettle-gradle-plugin skips are `KettleKmpGroundTruthDualTargetTest`'s own downstream-of-the-failure linuxX64
sub-skips, the same standing cluster named in `93-GATE-EVIDENCE.md`.

**Environment note, not a code finding:** the first `kettle-gradle-plugin:test` invocation stalled after
`ConsumerToolClasspathResolverTest` with zero further test output for over an hour; `nettop -p <pid>` showed
the worker's HTTPS connections to a CDN host stuck at an unchanging byte count across a 10-minute recheck
window (no forward progress), while CPU time was static -- a genuine environment-level network stall, not a
hang in Kettle's own code. The stalled process tree (`gradlew` wrapper + worker) was terminated with `kill
-TERM`, the shared Gradle daemon was left running, and the module was re-run from scratch; the retry
completed cleanly end to end in 48m53s with no further stall. The counts and BUILD line in the table above are
from that completed retry.

**`:kettle-runtime:compileTestScala`** (not a test task; a standing pre-existing compile failure):
`./gradlew :kettle-runtime:compileTestScala --console=plain` -- `BUILD FAILED in <20s>`. Normalised error set
(path-and-timing-normalised, `[Error] ` lines only): exactly 3 lines, same Continuation SPI mismatch recorded
in `93-GATE-EVIDENCE.md`:

```
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:10:8: object creation impossible, since def resumeWith(result: Object): Unit in trait Continuation in package kotlin.coroutines is not defined
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:11:16: error overriding value context in trait Continuation of type kotlin.coroutines.CoroutineContext;
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:13:16: method resumeWith has a different signature than the overridden declaration
```

Reproduced on the pre-phase base (`git worktree add --detach <scratch>/p94-base-rt 820ddc50`,
`./gradlew :kettle-runtime:compileTestScala --console=plain`, `BUILD FAILED in 20s`): the base's own
normalised error set also has exactly 3 lines, and `diff <head-errors> <base-errors>` is empty -- the
identical 3 Continuation SPI errors, unrelated to this phase, unchanged by STDLIB-01's fix. Worktree removed
afterward (`git worktree remove --force --force`); `git worktree list` shows only the primary tree.

## Failure attribution

Every failing test, reproduced on the pre-phase base (`git worktree add --detach <scratch>/p94-base-gp
820ddc50`, same targeted `--tests` filter with `--rerun`, then `git worktree remove --force --force`;
`git worktree list` confirmed clean afterward):

| Test | Module | Reproduces on 820ddc50? | Classification |
|---|---|---|---|
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.`) | kettle-gradle-plugin | YES -- byte-for-byte identical exception text | Pre-existing (standing baseline cluster, named in `93-GATE-EVIDENCE.md`) |
| `MillPluginArrowValidationTest > real published Arrow consumed through only the KettleModule mixin compiles and executes on a real JVM` (`kotlin-stdlib-2.4.0.jar` sha256 `expected: <2226de46...>` vs `was: <ccb14ff8...>`) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair | Pre-existing (standing baseline cluster) |
| `SbtPluginArrowValidationTest > real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM` (same sha256 pair) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair | Pre-existing (standing baseline cluster) |

Zero rows classified as regression. The linkage-error sweep
(`grep -rlE "IncompatibleClassChangeError|overrides final method" kettle-testkit/build/test-results
kettle-tasty-emitter/build/test-results kettle-consumer/build/test-results
kettle-compiler-plugin/build/test-results kettle-gradle-plugin/build/test-results
kettle-coroutines-runtime/build/test-results`) returned no file (exit 1, zero matches) across all six modules'
fresh JUnit XML. `grep -rln "Unit::class.java.protectionDomain" kettle-testkit/src` also returned nothing
(exit 1) -- zero remaining shadowing lookups anywhere in the module's sources.

## PHASE94-GATE

PHASE94-GATE: PASS (disclosed: local module runs, not hosted CI; one transient network-level stall in the
kettle-gradle-plugin invocation was retried and completed cleanly, recorded above as an environment note, not
a code finding) -- SC1/SC2 re-confirmed fresh against the freshly re-derived stdlib jar; SC3 holds (zero
outcome change across 10 real-library proof methods after the workaround removal); SC4 holds (zero linkage
error anywhere across 1859 tests in 6 modules, zero remaining shadowing lookup); the only 3 test failures and
the 1 standing compile failure all reproduce byte-for-byte on the pre-phase base `820ddc50`, confirmed
pre-existing and out of this phase's scope.
