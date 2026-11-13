# Phase 93 gate evidence

## Disclosure re-confirmation

Re-run at execution time (HEAD `548fbba0`) against `docs/FEATURE_PARITY.md`'s own
`## Known gaps and limitations found along the way` section, by content search (`grep -F`), not by the
research file's own stale line-anchor numbers.

| # | Gap | grep term | found? | where it lives in docs/FEATURE_PARITY.md |
|---|---|---|---|---|
| 1 | exposed-core: `Table` subclass compile failure | `UuidVersion` | yes | "Any Scala subclass of exposed-core's derived `Table` fails to compile" bullet, citing the `UuidVersion` dangling reference and `ExposedCoreRealLibraryConsumerProofTest.kt` |
| 2 | exposed-core: `ComparisonOp` upcast compile failure | `OpBoolean` | yes | "Upcasting a real exposed-core `Op<Boolean>` result to `ComparisonOp` fails to compile" bullet, citing the `Op$OpBoolean` dangling reference |
| 3 | kotlinx-serialization-json: `Json.Default` unreachable | `Json.Default` | yes | "`kotlinx.serialization.json.Json.Default` is unreachable from Scala" bullet, naming the package-name collision with the `Json` builder function |
| 4 | kotlinx-serialization-json: `JsonObject` Map-delegation members invisible | `JsonObject` | yes | "`JsonObject`'s own Map-style element access is unreachable from Scala" bullet, citing the interface-delegation member gap |
| 5 | jackson-module-kotlin: entire reified-generics family unreachable | `jacksonTypeRef` | yes | "jackson-module-kotlin's entire reified-generics family is unreachable from Scala" bullet, listing `jacksonTypeRef` among the 19 located overloads |
| 6 | moshi-kotlin: whole-jar derivation abort | `RuntimeBackingPass` | yes | "A real published jar whose every class is a plain class aborts whole-jar derivation" bullet, citing the exact `RuntimeBackingPass would silently no-op` message |
| 7 | kotlinx-collections-immutable: unresolved-supertype-classifier member loss | `kotlin.collections` | yes | "Any member a Kotlin interface inherits ONLY through an unresolved `kotlin.collections.*` supertype classifier is invisible..." bullet |
| 8 | kotlin-logging: `var` property assignment crashes `scalac` | `kotlin-logging` | yes | "Assigning a mutable `var` property on a Kettle-derived Kotlin `object` from Scala 3 crashes `scalac` itself..." bullet, citing `io.github.oshai:kotlin-logging-jvm:8.0.4` |
| 9 | kotlinx-html: 3 independent reasons the receiver-lambda DSL is unreachable | `kotlinx-html` | yes | "kotlinx-html's own canonical receiver-lambda tag-builder DSL... is unreachable from Scala, for three independent, separately measured reasons" bullet, citing `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` |
| 10 | koin-core: 7 reified refusals + `KoinJavaComponent` static-only-object gap | `Module.single` | yes | "koin-core's entire registration/retrieval reified-generics family is unreachable from Scala..." bullet, naming `Module.single`/`Module.factory` among the seven refused call sites, plus the separate `KoinJavaComponent` static-only-object bullet immediately below it |
| 11 | koin-core (incidental): `ConsumerJarOracle.kotlinStdlibJar` cross-cutting infra gap | `kotlinStdlibJar` | yes | "A shared `kettle-testkit` test-infrastructure helper resolves the wrong `kotlin-stdlib` jar..." bullet, citing `ConsumerJarOracle.kotlinStdlibJar`'s own documented assumption |
| 12 | kotlinx-coroutines-core / kotlinx-datetime re-confirmation (one disclosed non-Kettle `Instant.plus`/`minus` limitation) | `plus-LRDsOJo` | yes | "`kotlinx-coroutines-core` and `kotlinx-datetime` were both re-measured at their current releases... with zero new Kettle derivation gap found" bullet, citing the backtick-quoted `` `plus-LRDsOJo` ``/`` `minus-LRDsOJo` `` mangled members |

DISCLOSURE-RECONFIRMATION: CLEAN (12/12 already disclosed, 0 restored)

## Cross-library collision check (all 9 derivable libraries)

`AllLibrariesCollisionTest` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt`)
derives `exposed-core`, `kotlinx-serialization-json`, `jackson-module-kotlin`, `kotlinx-collections-immutable`,
`kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`, and `kotlinx-datetime` together on one
shared classpath (`moshi-kotlin` deliberately excluded -- its whole-jar derivation abort is the already-disclosed
gap #6 above, not re-attempted here).

Run via `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.AllLibrariesCollisionTest" --rerun
--console=plain`: `BUILD SUCCESSFUL`, `AllLibrariesCollisionTest > ... PASSED`, zero `FAILED`. Measured wall-clock:
test body itself 22.72s, full Gradle invocation 27-33s across three runs (`@Timeout(90, MINUTES)` left unchanged --
no need to raise it; this is two orders of magnitude under budget). One prior invocation with the exact same
`--tests "*AllLibrariesCollisionTest*"` wildcard pattern reported `No tests found for given includes` despite the
class compiling successfully in that same invocation (`kettle-testkit:compileTestKotlin` ran and produced fresh
`.class` output, confirmed by file inspection) -- a one-time Gradle test-filter/first-compile ordering quirk on
the very first build to see a brand-new test class matched by a wildcard pattern, not a real "no tests" condition;
every subsequent run of the identical wildcard command passed cleanly. Recorded as an environment note, not a test
or code defect.

The `ALL-LIBRARIES-*` lines (from the JUnit XML's `system-out`, since this project's default `testLogging` does not
echo passing-test stdout to the Gradle console):

```
ALL-LIBRARIES-DERIVED-JARS: [exposed-core-derived.jar, kotlinx-serialization-json-derived.jar, jackson-module-kotlin-derived.jar, kotlinx-collections-immutable-derived.jar, kotlin-logging-derived.jar, kotlinx-html-derived.jar, koin-core-derived.jar, kotlinx-coroutines-core-jvm-derived.jar, kotlinx-datetime-jvm-derived.jar]
ALL-LIBRARIES-DUPLICATE-ENTRIES: []
ALL-LIBRARIES-SHARED-FACADE-PACKAGES: []
ALL-LIBRARIES-UNION-SIBLINGS: [kotlin-reflect-2.3.20.jar, kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar, kotlinx-coroutines-core-jvm-1.11.0.jar, kotlin-stdlib-2.4.20.jar, slf4j-api-2.0.9.jar, annotations-23.0.0.jar, kotlinx-serialization-core-jvm-1.11.0.jar, jackson-databind-2.22.4.jar, jackson-core-2.22.4.jar, jackson-annotations-2.22.jar, stately-concurrent-collections-jvm-2.1.0.jar, stately-concurrency-jvm-2.1.0.jar, stately-strict-jvm-2.1.0.jar]
ALL-LIBRARIES-COMBINED-E2E: users.id|[1,2,3]|5|[1, 2, 3]|[1, 2, 3, 4]|kettle.allwave.named|true|true|true|hello from koin|2024-01-01|2024-01-01|true|done
```

Union-siblings inspection note: the union includes `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar` alongside
`kotlinx-datetime-jvm-0.8.0.jar` being the headline library being derived in its own right -- exposed-core drags
in an older `kotlinx-datetime` compat release as a transitive sibling, exactly the already-known risk named at
lock time (`kettle-gsd-phase-workflow` skill's "Sibling Kotlin jars" note). `dedupeByHighestVersion` keeps the
highest-version jar per artifact by construction, and the combined run executed and returned the exact expected
value with this union in place -- no runtime failure traces to this sibling-version choice (a taxonomy-4 scope
note, not a collision finding). No other new sibling-version surprise beyond what waves 1/2 already resolved.

The combined `-Werror` compile succeeded (`result.success=true`) and the compiler output contains zero occurrences
of the literal string `Toplevel definition`. The combined JVM execution returned the exact expected concatenation
of all 9 libraries' own already-passing calls.

COLLISION-CHECK: ZERO COLLISION

## Blanket gate

**Command:** `./gradlew build --continue --console=plain` (no Scala-version-override property passed --
single-leg, `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` confirmed via `grep -n
"kettleScala" gradle.properties` immediately before launch). Run exactly once, from HEAD `adfe1067`, in the background
with `run_in_background: true`, logged to the scratchpad, decided only from `grep -n '^BUILD'` on the log --
this is the ONE reserved full blanket gate for the entire v0.15 milestone; no prior Phase 89-92 plan ran it
(each only ran the narrower `:kettle-testkit:test`).

**Result:** `BUILD FAILED in 51m 36s`.

**Per-module pass/fail/skip counts** (tallied from each module's own fresh `build/test-results/test/*.xml`,
not from console output alone, per `kettle-gradle-build-hygiene`'s own "Confirm counts from the JUnit XML"
rule):

| Module | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| kettle-gradle-plugin | 84 | 3 | 0 | 3 |
| kettle-model | 144 | 0 | 0 | 0 |
| kettle-metadata-frontend | 127 | 0 | 0 | 0 |
| kettle-consumer | 40 | 0 | 0 | 0 |
| kettle-compiler-plugin | 640 | 0 | 0 | 0 |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 |
| kettle-testkit | 337 | 0 | 0 | 1 |
| kettle-runtime | 28 | 0 | 0 | 0 |
| kettle-mapper | 388 | 0 | 0 | 0 |
| kettle-tasty-emitter | 731 | 0 | 0 | 0 |
| kettle-consumer-support | 29 | 0 | 0 | 0 |
| **Total** | **2563** | **3** | **0** | **4** |

Plus one module-level compile failure outside the JUnit-XML-reported test tree:
`:kettle-runtime:compileTestScala FAILED` (the test task itself never ran, so it contributes zero rows to
any JUnit XML -- it is its own, 4th failing unit, attributed below as cluster 1).

The 4 skipped rows: 3 are `KettleKmpGroundTruthDualTargetTest`'s own downstream-of-the-failure linuxX64
sub-skips (`kettle attaches only to the jvm compilation of a jvm plus linuxX64 module`, `adding a linuxX64
target does not change the tasty kettle derives for the jvm compilation`, `the linuxX64 compilation still
compiles and carries no kettle output`), 1 is `kettle-testkit`'s own standing-baseline
`ContextReuseCanaryTest > wall clock` wall-clock canary spike (named in every prior wave's own gate section
as the "same standing-baseline" skip) -- neither is a new finding, both pre-exist this phase's own fresh run.

**`DataObjectFixtureTest`/`RequestBodyFixtureTest` re-confirmed clean**: both test classes ran to completion
with every sub-test `PASSED` (`DataObjectFixtureTest`: 4/4 PASSED including `a data object case of a sealed
interface participates in an exhaustive match`; `RequestBodyFixtureTest`: 6/6 PASSED including `a Scala
subclass implements only the genuinely abstract members`) -- the two OLD 5-cluster-baseline failures this
milestone's own fix commits (`6aa5b064`, `864fe43c` + `0a8a5aff`) closed did NOT reappear.

**Attribution table** (every failing test class in this fresh gate run, each reproduced fresh on a disposable
worktree at `b95c29455c8a45963051cb05e0391f037fa3f4c7`, `git worktree add --detach
<scratchpad>/p93-base b95c2945`, same targeted `--tests`/module filter with `--rerun`, error text diffed
byte-for-byte against both this run's own output and `87-GATE-EVIDENCE.md`'s own recorded text, then
`git worktree remove --force --force <scratchpad>/p93-base`):

| Test | Module | Reproduces on b95c2945? | Classification |
|---|---|---|---|
| `:kettle-runtime:compileTestScala` (compile failure, 3 `scalac` errors: `Continuation.context` missing `@targetName(getContext)`, `resumeWith(Object)` vs `resumeWith(kotlin.Result[Any])` signature mismatch, overriding-signature mismatch) | kettle-runtime | YES -- byte-for-byte identical 3-error text, `BUILD FAILED in 25s` | Corrected cluster 1 (`kettle-runtime:compileTestScala` Continuation SPI mismatch) |
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.` at `KettleKmpGroundTruthDualTargetTest.kt:287`) | kettle-gradle-plugin | YES -- byte-for-byte identical exception text, `BUILD FAILED in 1m 42s` | Corrected cluster 2 (linuxX64 null-value crash) |
| `MillPluginArrowValidationTest > real published Arrow consumed through only the KettleModule mixin compiles and executes on a real JVM` (`kotlin-stdlib-2.4.0.jar` sha256 `expected: <2226de463d...>` vs `was: <ccb14ff83f...>`) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair, `BUILD FAILED in 5m 42s` (ran with SbtPluginArrowValidationTest in the same invocation) | Corrected cluster 3 (Mill/Sbt `kotlin-stdlib` jar sha256 mismatch) |
| `SbtPluginArrowValidationTest > real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM` (same sha256 pair) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair, same run as above | Corrected cluster 3 (Mill/Sbt `kotlin-stdlib` jar sha256 mismatch) |

Zero rows fall outside the 3 corrected clusters. Zero `REGRESSION` classification fired.

**Reproduction method:** `git worktree add --detach
<scratchpad>/p93-base b95c29455c8a45963051cb05e0391f037fa3f4c7`, then in sequence (same working tree, to
avoid concurrent-Gradle-daemon `build/` contention, per `kettle-gradle-build-hygiene`'s "Parallel builds"):
`./gradlew :kettle-runtime:compileTestScala --rerun --console=plain`; `./gradlew :kettle-gradle-plugin:test
--tests "*KettleKmpGroundTruthDualTargetTest*" --rerun --console=plain`; `./gradlew :kettle-gradle-plugin:test
--tests "*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*" --rerun --console=plain`.
All 4 failing units reproduced the identical failure text recorded above. `git worktree remove --force
--force <scratchpad>/p93-base` afterward; `git worktree list` showed only the main tree.

BLANKET-GATE: 3 CORRECTED CLUSTERS, ZERO REGRESSION

## Zero engine fix

**Range:** `BASE89=b95c29455c8a45963051cb05e0391f037fa3f4c7` (the parent of Phase 89's own first commit) through
current HEAD -- the WHOLE milestone range, not this plan's own phase-tagged commit range and not any single
sweep wave's own narrower range, since both of those structurally cannot see commits that landed before Phase
90 started. No `--grep='(9N-0'` phase-tag filter used anywhere in this check.

```
$ git diff --stat $BASE89..HEAD -- '*/src/main/*'
 .../dev/kettle/mapper/KotlinToScala3Mapper.kt      |  10 +-
 .../dev/kettle/metadata/InheritedPropertyNames.kt  | 141 +++++++++++++++++++++
 .../dev/kettle/metadata/MetadataClassExtractor.kt  |  12 ++
 .../kettle/emitter/classfile/ClassFileEditor.kt    |   6 +-
 .../classfile/DirectBoxBridgeRuntimeBacking.kt     |  25 +++-
 .../kettle/emitter/classfile/RuntimeBackingPass.kt |  18 +--
 .../kettle/emitter/classfile/RuntimeBackingSpec.kt |  23 ++--
 .../dev/kettle/emitter/pickle/Scala3TreePickler.kt |  18 +--
 8 files changed, 210 insertions(+), 43 deletions(-)
```

This diff stat is **NOT empty** -- 8 production files across 3 commits. This is correct and expected, not a
problem: `93-RESEARCH.md`'s own independently-reproduced finding already established these 3 commits fix two
pre-existing, pre-Phase-89 bugs (two of the OLD 5-cluster baseline `kettle-gradle-build-hygiene`'s SKILL.md
still documents), not any Phase-90-92 sweep disclosure. A naive "is the diff empty" check would have wrongly
reported this as a violation of success criterion #4; the correct check (performed below) traces each commit
by hand.

**Commits enumerated** (`git log --format='%h %ad %s' --date=format:'%Y-%m-%d %H:%M' $BASE89..HEAD -- '*/src/main/*'`):

```
0a8a5aff 2026-10-19 16:38 fix(mapper,emitter): bridge a fresh abstract class property instead of aliasing it
864fe43c 2026-10-19 16:38 feat(metadata-frontend): tell inherited abstract properties from fresh ones on jar input
6aa5b064 2026-10-18 19:11 fix(emitter): add object facades to sealed interfaces' PermittedSubclasses
```

Exactly 3 commits, zero others -- confirmed unchanged from `93-RESEARCH.md`'s own count even though 93-01 has
since landed its own 3 commits on top of HEAD (`f7cd375e`, `d8767022`, `006ff7f2`): all 3 of 93-01's commits
touch only `docs/FEATURE_PARITY.md`-adjacent `.planning/` artifacts and
`kettle-testkit/src/test/kotlin/...AllLibrariesCollisionTest.kt` (a `*/src/test/*` path, not `*/src/main/*`),
so they contribute zero rows to this diff by construction.

**Per-commit attribution:**

| Commit | Fixes | Pre-existing cluster closed | Timestamp vs. earliest Phase 90 finding (`c57464bc`, 2026-10-19 17:20) | `docs/FEATURE_PARITY.md` symptom-term match |
|---|---|---|---|---|
| `6aa5b064` | `kettle-tasty-emitter`'s `ClassFileEditor.kt`/`RuntimeBackingPass.kt` -- a Kotlin `object` implementing a sealed interface (`data object Dot : Shape2`) now patches `PermittedSubclasses` on every real supertype the facade declares, not just its superclass | `DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match` (OLD baseline cluster, `IncompatibleClassChangeError` on `Dot$`/`Shape2`) | Predates by ~22 hours (2026-10-18 19:11 vs. 2026-10-19 17:20) | `grep -cF "PermittedSubclasses" docs/FEATURE_PARITY.md` == 0 |
| `864fe43c` | `kettle-metadata-frontend`'s new `InheritedPropertyNames.kt` + `MetadataClassExtractor.kt` -- tells an inherited-but-still-abstract property apart from a fresh one on jar input, since `@Metadata` carries no override flag | Paired with `0a8a5aff` below, together close `RequestBodyFixtureTest` (OLD baseline cluster) | Predates by ~42 min (2026-10-19 16:38 vs. 17:20) | `grep -cF "InheritedPropertyNames" docs/FEATURE_PARITY.md` == 0 |
| `0a8a5aff` | `kettle-mapper`'s `KotlinToScala3Mapper.kt` + `kettle-tasty-emitter`'s `DirectBoxBridgeRuntimeBacking.kt`/`RuntimeBackingSpec.kt`/`Scala3TreePickler.kt` -- bridges a fresh abstract class property (e.g. `AbstractBody.kindLike`) instead of aliasing it, closing the `@targetName` mismatch `dotc` rejected | `RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members` (OLD baseline cluster, missing `@targetName` on `kindLike`) | Predates by ~42 min (2026-10-19 16:38 vs. 17:20) | `grep -cF "kindLike" docs/FEATURE_PARITY.md` == 0, `grep -cF "@targetName" docs/FEATURE_PARITY.md` == 0 |

All 3 commits land chronologically before `c57464bc` (2026-10-19 17:20), the earliest measured Phase 90
sweep verdict (exposed-core's) -- a fix cannot disclose-and-then-secretly-fix a finding that did not exist
yet. All 3 commits' own distinctive mechanism terms (`PermittedSubclasses`, `InheritedPropertyNames`,
`kindLike`, `@targetName`) return zero matches anywhere in `docs/FEATURE_PARITY.md`'s Known-gaps section --
none of the 10 libraries' own disclosed Known-gap text names these mechanisms. Together with the Blanket
Gate section's own confirmation that `DataObjectFixtureTest`/`RequestBodyFixtureTest` both now pass clean
(4/4, 6/6), this closes the loop: these 3 commits are exactly, and only, the fix for 2 of the OLD 5-cluster
baseline, landed before the v0.15 sweep's own first finding, confirmed by both chronology and content.

**Why this wide, unfiltered range is what previous per-phase checks structurally could not do:** Phase 90's
own "Zero engine fix" check ran `git log 0a8a5aff..HEAD --grep='(90-0'` -- a range starting AFTER all 3 of
these commits (excluding them from its own view by construction), filtered additionally by a phase-tag grep
none of the 3 commits' messages match anyway. Phase 91 and 92's own equivalent checks used base commits
(`cc61b4c2`, `661b646a`) chronologically after all 3 fix commits, so they could never have seen them either.
This phase's `$BASE89..HEAD` range (Phase 89's own base, predating every sweep wave) with zero phase-tag
filter is the first and only check in this milestone wide enough to surface them -- exactly the corrected
finding `93-RESEARCH.md` established and this plan independently re-confirmed at HEAD `a6092fb9`.

ZERO-ENGINE-FIX: CONFIRMED (3 pre-existing-bug fix commits, zero sweep-disclosure fix)

PHASE93-GATE: PASS (blanket gate: exactly the 3 corrected pre-existing clusters, zero regression,
`DataObjectFixtureTest`/`RequestBodyFixtureTest` re-confirmed clean; zero-engine-fix: exactly 3 pre-existing-
bug fix commits across the whole, unfiltered milestone range, zero sweep-disclosure fix, zero symptom-term
match against `docs/FEATURE_PARITY.md`)
