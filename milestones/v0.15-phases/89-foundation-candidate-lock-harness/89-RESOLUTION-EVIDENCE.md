# Phase 89 Plan 01 — Resolution Evidence

Measured 2026-10-18, against the real `kettle-testkit/build.gradle.kts` probes this plan added (9 new) plus
the pre-existing `kotlinxDatetimeProbe` (10th candidate). Every number below is a fresh Gradle resolution or
a real file inspected in the local Gradle cache — nothing here is copied from 89-RESEARCH.md without
re-measurement.

## Verdict

PHASE89-RESOLUTION: PASS (10/10 probes resolve to the expected JVM headline jar)

## Version re-check

Re-read `repo1.maven.org/maven2/.../maven-metadata.xml` for all 9 new coordinates immediately before editing
the build script (2026-10-18):

| Candidate | `<release>`/`<latest>` read | Pin used | Verdict |
|---|---|---|---|
| `kotlinx-serialization-json-jvm` | `1.12.0-RC` | `1.11.0` | Newer GA observed? No — `1.12.0-RC` is an RC, not adopted. `1.11.0` is the last real GA. |
| `jackson-module-kotlin` | `2.22.4` | `2.22.4` | Matches, adopted. |
| `moshi-kotlin` | `1.15.2` | `1.15.2` | Matches, adopted. |
| `exposed-core` | `1.6.0` | `1.6.0` | Matches, adopted. |
| `kotlinx-collections-immutable-jvm` | `0.5.2` | `0.5.2` | Matches, adopted. |
| `kotlin-logging-jvm` | `8.0.4` | `8.0.4` | Matches, adopted. |
| `kotlinx-html-jvm` | `0.12.0` | `0.12.0` | Matches, adopted. |
| `koin-core-jvm` | `4.2.2` | `4.2.2` | Matches, adopted. |
| `kotlinx-coroutines-core-jvm` | `1.11.0` | `1.11.0` | Matches, adopted. |

`kotlinxDatetimeProbe` (10th candidate, untouched by this plan): Central's `<release>`/`<latest>` tag now
reads `0.8.0-0.6.x-compat` — a compatibility-shim line, not a newer GA over the existing `0.8.0` pin. Not
adopted; re-pinning is Phase 92's decision, per the plan's own scope guard.

No coordinate needed a swap. All 9 new pins matched their re-checked Central metadata exactly.

## Per-probe resolved manifest

Headline jar + every resolved sibling, from the real `./gradlew :kettle-testkit:dependencies --configuration
<name>` graphs (Step A) cross-checked against the exact resolved filenames from the throwaway
`printProbeFiles` init-script task (Step B, verbatim output in `## Raw output` below). "Denylisted" =
matched by `KotlinJarClassifier`'s filename-prefix denylist (`kotlin-stdlib*`, `kotlin-reflect`,
`annotations-`). "Kotlin @Metadata" = measured via `unzip -l <jar> | grep -c
'META-INF/.*\.kotlin_module'` against the real jar in `~/.gradle/caches/modules-2`, non-zero count = yes.

### kotlinxSerializationJsonProbe
Coordinate: `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0`
System property: `kettle.kotlinxSerializationJsonJvm.files`
Headline FILE: `kotlinx-serialization-json-jvm-1.11.0.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | org.jetbrains:annotations |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from the POM's `2.3.20` by the explicit `kotlin("stdlib")` line |
| `kotlinx-serialization-core-jvm-1.11.0.jar` | No | Yes (1) | already-covered-ground (v0.10, same exact version) |

### jacksonModuleKotlinProbe
Coordinate: `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4`
System property: `kettle.jacksonModuleKotlinJvm.files`
Headline FILE: `jackson-module-kotlin-2.22.4.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `jackson-annotations-2.22.jar` | No | No (0) | plain Java |
| `jackson-core-2.22.4.jar` | No | No (0) | plain Java |
| `jackson-databind-2.22.4.jar` | No | No (0) | plain Java |
| `kotlin-reflect-2.1.21.jar` | Yes | — | POM-declared `compile` scope |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.1.21` |

### moshiKotlinProbe
Coordinate: `com.squareup.moshi:moshi-kotlin:1.15.2`
System property: `kettle.moshiKotlinJvm.files`
Headline FILE: `moshi-kotlin-1.15.2.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-reflect-1.8.21.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `1.8.21`/`1.9.21` |
| `kotlin-stdlib-jdk7-1.8.21.jar` | Yes | — | |
| `kotlin-stdlib-jdk8-1.8.21.jar` | Yes | — | |
| `moshi-1.15.2.jar` | No | **Yes (1)** | **real finding, see Prediction vs measurement**: the plain "Java core" moshi jar carries `META-INF/moshi.kotlin_module` plus `_MoshiKotlinExtensionsKt`/`_MoshiKotlinTypesExtensionsKt` classes |
| `okio-jvm-3.7.0.jar` | No | Yes (1) | not denylisted, carries real `@Metadata` |

### exposedCoreProbe
Coordinate: `org.jetbrains.exposed:exposed-core:1.6.0`
System property: `kettle.exposedCoreJvm.files`
Headline FILE: `exposed-core-1.6.0.jar` (plain-JVM, non-KMP artifact by design — there is no `-jvm` coordinate for this one)

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | newer than the `13.0` other probes get; pulled in via coroutines' own `org.jetbrains:annotations:23.0.0` dependency winning conflict resolution |
| `kotlin-reflect-2.3.20.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.3.20` |
| `kotlinx-coroutines-core-jvm-1.11.0.jar` | No | Yes (1) | already-covered-ground; classpath-only sibling here, not independently derived/smoke-tested by this plan |
| `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar` | No | Yes (1) | **flagged**: different version string than the `0.8.0` already pinned to `kotlinxDatetimeProbe` — classpath-only here, see `## Flagged for later phases` |
| `slf4j-api-2.0.9.jar` | No | No (0) | plain Java |

### kotlinxCollectionsImmutableProbe
Coordinate: `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2`
System property: `kettle.kotlinxCollectionsImmutableJvm.files`
Headline FILE: `kotlinx-collections-immutable-jvm-0.5.2.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.3.0` |

Cleanest candidate — zero extra Kotlin-metadata siblings, matching the prediction exactly.

### kotlinLoggingProbe
Coordinate: `io.github.oshai:kotlin-logging-jvm:8.0.4`
System property: `kettle.kotlinLoggingJvm.files`
Headline FILE: `kotlin-logging-jvm-8.0.4.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.1.21` |

Zero extra siblings, zero SLF4J transitive — matches the prediction exactly.

### kotlinxHtmlProbe
Coordinate: `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0`
System property: `kettle.kotlinxHtmlJvm.files`
Headline FILE: `kotlinx-html-jvm-0.12.0.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.0.21` |

Zero extra siblings — matches the prediction exactly.

### koinCoreProbe
Coordinate: `io.insert-koin:koin-core-jvm:4.2.2`
System property: `kettle.koinCoreJvm.files`
Headline FILE: `koin-core-jvm-4.2.2.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.3.20` |
| `stately-concurrency-jvm-2.1.0.jar` | No | Yes (1) | predicted |
| `stately-concurrent-collections-jvm-2.1.0.jar` | No | Yes (1) | predicted |
| `stately-strict-jvm-2.1.0.jar` | No | **Yes (1)** | **real finding, NOT in the predicted sibling list**: a third Touchlab jar, pulled in transitively by `stately-concurrency-jvm`, see `## Prediction vs measurement` |

### kotlinxCoroutinesCoreProbe
Coordinate: `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0`
System property: `kettle.kotlinxCoroutinesCoreJvm.files`
Headline FILE: `kotlinx-coroutines-core-jvm-1.11.0.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | newer than other probes' `13.0`; this probe's own direct `org.jetbrains:annotations:23.0.0` dependency |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.2.20` |

Zero extra siblings.

### kotlinxDatetimeProbe (existing, unchanged, 10th candidate)
Coordinate: `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`
System property: `kettle.kotlinxDatetimeJvm.files` (unchanged)
Headline FILE: `kotlinx-datetime-jvm-0.8.0.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `kotlin-stdlib-2.4.20.jar` | Yes | — | conflict-resolved up from `2.1.20` |

No change from the probe's pre-existing, already-proven behavior.

**No FILE on any of the 10 probes matches `-(js|wasm|wasmJs|native|metadata|iosarm64|iosx64|linuxx64|
macosarm64)` (case-insensitive)** — every resolved jar is the correct JVM variant. `jackson-module-kotlin`,
`moshi-kotlin`, and `exposed-core` are plain-JVM (non-KMP) artifacts with no `-jvm` suffix by design — this
is expected, not a resolution defect; do not "correct" them to a non-existent `-jvm` coordinate.

## Prediction vs measurement

89-RESEARCH.md's sibling table disagreed with the real measurement in two places:

1. **`moshi-1.15.2.jar` (moshiKotlinProbe's non-headline sibling) carries real Kotlin `@Metadata`.**
   89-RESEARCH.md predicted "moshi: NO" (@Metadata). The real jar in the Gradle cache has
   `META-INF/moshi.kotlin_module` plus two Kotlin-compiled extension classes
   (`_MoshiKotlinExtensionsKt`, `_MoshiKotlinTypesExtensionsKt`). It is not denylisted (filename does not
   start with `kotlin-stdlib`/`kotlin-reflect`/`annotations-`). This is a real, additional Kotlin-metadata-
   carrying sibling the research did not flag — recorded here as measured, not fixed or re-scoped by this
   plan (scope guard: no engine change, no test file).

2. **`koin-core-jvm` pulls THREE Touchlab `stately-*-jvm` siblings, not two.** 89-RESEARCH.md predicted
   `stately-concurrency-jvm-2.1.0` and `stately-concurrent-collections-jvm-2.1.0`. The real resolved graph
   also includes `stately-strict-jvm-2.1.0.jar` (pulled in transitively by `stately-concurrency-jvm`'s own
   POM). All three carry real Kotlin `@Metadata` and are not denylisted.

Everything else matched the prediction exactly: `exposed-core`'s two already-covered-ground siblings
(`kotlinx-coroutines-core-jvm:1.11.0`, `kotlinx-datetime-jvm:0.7.1-0.6.x-compat`) and `slf4j-api` (no
`@Metadata`); the four "cleanest" candidates (`kotlinx-collections-immutable-jvm`, `kotlin-logging-jvm`,
`kotlinx-html-jvm`, `kotlinx-coroutines-core-jvm`) each resolved with zero extra Kotlin-metadata siblings;
`jackson-module-kotlin`'s three plain-Java siblings (`jackson-databind`/`jackson-core`/`jackson-annotations`)
carried no `@Metadata`, as predicted.

`kotlin-stdlib` itself resolved to `2.4.20` on every one of the 10 probes via Gradle conflict resolution
against each probe's own explicit `kotlin("stdlib")` line, even though each library's own POM declares a
different, older stdlib version (`2.3.20`, `2.3.0`, `2.2.20`, `2.1.21`, `2.1.20`, `2.0.21`, `1.9.23`,
`1.8.21`). This is the measured version, per the plan's own instruction to record what Gradle actually
resolved, not the POM version.

## Flagged for later phases (not decided here)

(a) **exposed-core's transitive `kotlinx-datetime-jvm` version vs the existing pin.** `exposedCoreProbe`
resolves `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` as a classpath-only sibling. `kotlinxDatetimeProbe` (the
10th locked candidate) independently pins `kotlinx-datetime-jvm:0.8.0`. These are two different version
strings of the same artifact, present on two different probes' classpaths. Neither is derived/smoke-tested
against the other by this plan. Phase 92 decides whether/how to reconcile.

(b) **`kotlinxCoroutinesCoreProbe`'s `1.11.0` pin vs `gradle/libs.versions.toml`'s** `kotlinxCoroutinesCore = "1.8.0"`. The catalog's `1.8.0` is the version `kettle-coroutines-runtime` actually builds against. This
plan's new probe is pinned to Central's current GA release, `1.11.0`, per the plan's own explicit
instruction not to use the catalog accessor for this probe. Phase 92 decides whether to reconcile the two
pins.

(c) **The three Touchlab `stately-*-jvm` Kotlin-metadata siblings under `koin-core-jvm`.**
`stately-concurrency-jvm-2.1.0`, `stately-concurrent-collections-jvm-2.1.0`, and (newly measured, not
predicted) `stately-strict-jvm-2.1.0` all carry real Kotlin `@Metadata` and are not denylisted. None are
independently derived or smoke-tested by this plan — they are recorded as classpath-only siblings, per the
locked headline-jar-only harness convention. Phase 91 (Koin's own sweep plan) inherits this as context, not
as a decision this plan makes.

## Scoped test run

Command: `./gradlew :kettle-testkit:test --rerun --console=plain`
Result: `BUILD FAILED in 4m 16s`
JUnit XML (aggregated across all 60 suite files under `kettle-testkit/build/test-results/test/`):
**293 tests, 2 failures, 0 errors, 1 skipped** — matches the console summary (`293 tests completed, 2
failed, 1 skipped`) exactly.

Configuration cache: `grep -i "configuration cache"` on the full log returned exactly one line,
`Configuration cache entry stored.` — no line naming a cache problem. **Cache-clean.**

The 2 failures:
- `DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`
- `RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`

Both are named in `kettle-gradle-build-hygiene`'s own standing baseline (dated 2026-10-17, Phases 83-87) as
pre-existing failure clusters. Re-confirmed on this phase's own pre-phase base commit (`b95c2945`, the commit
immediately before this plan's Task 1 commit), in a disposable detached worktree
(`git worktree add --detach <scratch>/89-base b95c2945`), running the exact same two tests with `--rerun`:
both failed identically on the base (`BUILD FAILED in 34s`, same two test names `FAILED`, same surrounding
suite members `PASSED`). The worktree was removed afterward (`git worktree remove`, confirmed via
`git worktree list` showing only the main tree). **Zero new test failures introduced by this plan's 9 new
probes.**

## Raw output

```
> Task :kettle-testkit:printProbeFiles
PROBE kotlinxSerializationJsonProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-serialization-core-jvm-1.11.0.jar
  FILE kotlinx-serialization-json-jvm-1.11.0.jar
PROBE jacksonModuleKotlinProbe
  FILE annotations-13.0.jar
  FILE jackson-annotations-2.22.jar
  FILE jackson-core-2.22.4.jar
  FILE jackson-databind-2.22.4.jar
  FILE jackson-module-kotlin-2.22.4.jar
  FILE kotlin-reflect-2.1.21.jar
  FILE kotlin-stdlib-2.4.20.jar
PROBE moshiKotlinProbe
  FILE annotations-13.0.jar
  FILE kotlin-reflect-1.8.21.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlin-stdlib-jdk7-1.8.21.jar
  FILE kotlin-stdlib-jdk8-1.8.21.jar
  FILE moshi-1.15.2.jar
  FILE moshi-kotlin-1.15.2.jar
  FILE okio-jvm-3.7.0.jar
PROBE exposedCoreProbe
  FILE annotations-23.0.0.jar
  FILE exposed-core-1.6.0.jar
  FILE kotlin-reflect-2.3.20.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-coroutines-core-jvm-1.11.0.jar
  FILE kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar
  FILE slf4j-api-2.0.9.jar
PROBE kotlinxCollectionsImmutableProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-collections-immutable-jvm-0.5.2.jar
PROBE kotlinLoggingProbe
  FILE annotations-13.0.jar
  FILE kotlin-logging-jvm-8.0.4.jar
  FILE kotlin-stdlib-2.4.20.jar
PROBE kotlinxHtmlProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-html-jvm-0.12.0.jar
PROBE koinCoreProbe
  FILE annotations-13.0.jar
  FILE koin-core-jvm-4.2.2.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE stately-concurrency-jvm-2.1.0.jar
  FILE stately-concurrent-collections-jvm-2.1.0.jar
  FILE stately-strict-jvm-2.1.0.jar
PROBE kotlinxCoroutinesCoreProbe
  FILE annotations-23.0.0.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-coroutines-core-jvm-1.11.0.jar
PROBE kotlinxDatetimeProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.4.20.jar
  FILE kotlinx-datetime-jvm-0.8.0.jar

BUILD SUCCESSFUL in 15s
4 actionable tasks: 1 executed, 3 up-to-date
```
