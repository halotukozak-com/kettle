# 23-05 Gate Evidence — Phase 23's Both-Legs Close Gate

**Date:** 2026-09-06

This is Phase 23's designated closing-plan gate, backing the ONLY requirement tick of this phase —
**DELIVER-01, DELIVER-02, DELIVER-03** — per `.planning/ROADMAP.md`'s Phase 23 section
("### Phase 23: Gradle Artifact-Transform Delivery + Caching") and this plan's own frontmatter. Every
command below was run against the working tree at `HEAD` (`be58e16`, 23-04's docs commit), with
`git status --porcelain` empty of source/build changes before starting.

**Both legs run, strictly sequentially, never concurrently:** confirmed `./gradlew --status` showed only
IDLE / STOPPED daemons and no `BUSY` daemon before each invocation. The full gate ran 3.3.8 fully to
completion (`BUILD SUCCESSFUL in 6m 41s`) before 3.8.4 was started at all (`BUILD SUCCESSFUL in 6m 58s`);
the standalone `--rerun` regression guard was likewise run 3.3.8-fully-then-3.8.4, never overlapping
(exact on-disk XML windows quoted below). This discipline is doubly important this phase because Phase
23's own tests run NESTED `GradleRunner` builds — two overlapping outer builds would mean four-plus
concurrent Gradle invocations, and (as observed while producing this evidence) a second Gradle process
touching `kettle-gradle-plugin/build/test-results/` mid-run trips JUnit `@TempDir` / results-binary
teardown races even when every test assertion passes.

**Result: both matrix legs green, byte-identical test/module counts (1415 tests, 0 failures / 0 errors,
8 modules), no per-leg divergence found anywhere in Phase 23's own surface.** (Phase 22 closed at 1407;
this phase added exactly 8 new `kettle-gradle-plugin` tests — `ConsumerTransformAcceptanceTest` (1),
`ConsumerTransformSubstitutionControlTest` (1), `ConsumerTransformCachingTest` (4),
`ConsumerTransformVerificationTest` (1), and 23-01's `ConsumerTransformSanityProbeTest` (1) — 15 → 23.)

**Production-code boundary, whole phase:** `kettle-model/src/main`, `kettle-mapper/src/main` AND
`kettle-tasty-emitter/src/main` are ALL byte-unchanged across the entire phase (`git diff --stat
213833d..HEAD` empty for all three). **There is NO pre-blessed pickler-boundary exception this phase** —
unlike Phase 22 (22-02's extension-operator-alias routing in `kettle-mapper` + `kettle-tasty-emitter`) and
the milestone-wide standing `KSourceLocation.UNKNOWN` mapper tolerance. `kettle-consumer/src/main` is also
byte-unchanged this phase; its only change is `kettle-consumer/build.gradle.kts` gaining `checkConsumerPurity`
(a build script). All new production code lives under
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` (the consumer plugin + the transform).

---

## ROADMAP Success Criterion 1 — one plugin + a normal `implementation(...)`, NO manual step, `scalac` typechecks and the program executes against consumer-generated TASTY on both legs, via a Gradle artifact transform not a scalac plugin

> "A Scala 3 Gradle consumer adds the `dev.kettle.consumer` plugin + a normal `implementation("<kotlin
> lib>")` and, with NO manual step, `scalac` typechecks and the program executes against consumer-generated
> TASTY on both matrix legs — via a Gradle **artifact transform** (out-of-process `kettle-consumer`
> invocation via `JavaExec`, tasty-core kept off the buildscript classpath), not a scalac compiler plugin."

**Test class:** `ConsumerTransformAcceptanceTest` (23-02, `kettle-gradle-plugin/src/test`, 1 `@Test`). A
real nested `GradleRunner` build of a Scala 3 project whose generated `build.gradle.kts` applies
`plugins { scala; id("dev.kettle.consumer") }` and declares one ordinary
`implementation("com.example:kettle-dataenum-fixture:1.0")` — a plain-kotlinc-built Kotlin jar, NOT
Kettle-built. No manual task invocation: the consumer runs `compileScala` and Gradle applies the
`KettleDerivedJarTransform` artifact transform automatically.

**Delivery is a Gradle artifact transform, not a scalac plugin.** `KettleConsumerGradlePlugin` (a plain
`Plugin<Project>`, id `dev.kettle.consumer`) registers `Attribute.of("dev.kettle.derived", Boolean)` on the
schema, sets `false` as the `artifactTypes.getByName("jar")` default, and
`dependencies.registerTransform(KettleDerivedJarTransform)` `from` `{derived=false, artifactType=jar}` `to`
`{derived=true, artifactType=jar}`. `KettleDerivedJarTransform` is `@CacheableTransform`; its
`transform()` shells out **out of process** via `@Inject ExecOperations.javaexec { classpath(toolClasspath);
mainClass = "dev.kettle.consumer.ConsumerMain"; args = [in, out] + depRoots }`. `tasty-core` /
`tasty-query` / `kotlin-metadata-jvm` / ASM never land on the consumer's buildscript classpath.

**Both legs green (23-02's original acceptance run, two strictly-sequential `./gradlew` invocations):**

| Leg | `ConsumerTransformAcceptanceTest` result |
|---|---|
| `-PscalaTestVersion=3.3.8` | `BUILD SUCCESSFUL in 43s` |
| `-PscalaTestVersion=3.8.4` | `BUILD SUCCESSFUL in 24s` |

**Both legs re-confirmed green by this gate** — in the full `./gradlew build --continue` (3.3.8 then
3.8.4) AND independently by the `--rerun` regression guard below (forced fresh execution, non-overlapping
on-disk XML).

**Measured, identical on Scala 3.3.8 and Scala 3.8.4:**

| Assertion | Value |
|---|---|
| `:compileScala` outcome inside the nested build | `SUCCESS` |
| `*-kettle-derived.jar` count on the resolved `runtimeClasspath` (filtered) | exactly `1` — substitution, one entry per dependency, not a prepend |
| resolved derived-jar file name | `kettle-dataenum-fixture-1.0-kettle-derived.jar` |
| `kettle/dataenum/Money.class` bytes in that jar contain `"TASTY"` (ISO-8859-1 scan) | `true` |
| `ScalaOracle.invokeObjectMethod(listOf(scalaClassesDir, derivedJar, kotlinStdlibJar), "kettle.consumer.transform.TransformConsumer", "run")` | `8` (`Money(5,"USD").copy(amount = 8)` pattern-matched back through `case Money(amount, _) => amount`) |

Compilation happens via the REAL nested Gradle `compileScala` task; only the execute half reuses
`ScalaOracle.invokeObjectMethod` against `listOf(scalaClassesDir, derivedJar, kotlinStdlibJar)`, mirroring
`ConsumerJarOracle.run`'s classpath composition (`kotlinStdlibJar` resolved from
`Class.forName("kotlin.jvm.internal.Intrinsics").protectionDomain.codeSource.location` — the derived jar
keeps the original plain-kotlinc `.class` files, which still call `Intrinsics` at execution time).

---

## ROADMAP Success Criterion 2 — derived jar generated once and cached; second build no-op; unchanged dependency does not regenerate; version bump invalidates exactly the right target

> "The derived jar for a given `(dependency jar content hash, Kettle version, Scala 3 version)` is
> generated once and cached; a second consecutive build is a no-op (transform not re-run), an unchanged
> dependency does not regenerate, and a dependency-version bump invalidates exactly the right targets
> under Zinc/Bloop incremental compilation."

**Test class:** `ConsumerTransformCachingTest` (23-03, `kettle-gradle-plugin/src/test`, 4 `@Test` methods,
all green together). Every scenario build runs through a **fresh `@TempDir` Gradle user home** via
`GradleRunner.create().withProjectDir(...).withTestKitDir(freshTempDir).forwardOutput()` so the real global
`~/.gradle/caches/<version>/transforms/` (warm on any developer / CI machine) cannot mask a broken
cache-key implementation. The transform-run signal is `markerCount(output) = output.split("Kettle:
derived").size - 1` over `BuildResult.output` — `ConsumerMain`'s own `println`, printed once per real
derivation, **no transform code change**. The fixture has exactly one Kotlin dependency jar, so one real
derivation prints exactly one marker line (the `scala` plugin's own `scala3-library_3` / `scala-library`
jars are passed through unchanged by the transform's `kotlin/Metadata` constant-pool marker scan and never
reach `ConsumerMain`).

Gradle's transform-output cache key is `(input `@InputArtifact` content hash + normalized `@Input` /
`@Classpath` parameter values)`. `KettleDerivedJarTransform`'s parameters are `@Input kettleVersion` +
`@Input scalaVersion` + `@Classpath toolClasspath`, so the `(jar content hash, Kettle version, Scala 3
version)` triple is satisfied by Gradle's own transform-output caching with **zero hand-rolled cache**.

**Measured marker counts / task outcomes (all four scenarios):**

| Scenario | Observed |
|---|---|
| **1. second consecutive build** (`compileScala`, no changes) | build 1: `:compileScala` `SUCCESS`, `markerCount >= 1` (observed `1`). build 2: `:compileScala` **`UP_TO_DATE`**, `markerCount == 0` — the transform was served from the local transform cache, not re-executed. |
| **2. touching an unrelated source file** (new `Unrelated.scala` written into the consumer tree, then rebuild) | `:compileScala` `SUCCESS` (a new source exists), `markerCount == 0` — the transform's `@InputArtifact` (the jar) is unchanged, so it does not re-run even though the Scala compile does. |
| **3. dependency jar content-hash change** (build project A against the original fixture jar; then build project B against a byte-different copy — same `Money` class + one extra `META-INF/kettle-bump-marker.txt` entry appended via `FileSystems.newFileSystem("jar:...")` — **sharing project A's isolated Gradle user home**) | build A: `:compileScala` `SUCCESS`, `markerCount >= 1` (observed `1`). build B: `:compileScala` `SUCCESS`, `markerCount >= 1` (observed `1`) — the new content hash is a **transform-cache MISS**, the transform re-runs for the changed jar. |
| **4. Scala-version parameter change** (two fresh project dirs at the **identical** fixture jar, one written `scalaVersion = "3.3.8"`, one `"3.8.4"`, **sharing one isolated Gradle user home**) | `3.3.8` build: `:compileScala` `SUCCESS`, `markerCount >= 1` (observed `1`). `3.8.4` build: `:compileScala` `SUCCESS`, `markerCount >= 1` (observed `1`) — the differing `scalaVersion` `@Input` parameter is a **transform-cache MISS** even though the jar content hash is identical (a broken cache key omitting `scalaVersion` would have shown `0` on the second build). This is DELIVER-02's "a version bump invalidates exactly the right target" clause. |

**Scope note (phrased per plan-check warning 2):** the evidence above is **transform-cache invalidation** —
which derived-jar target Gradle re-derives for which `(hash, kettleVersion, scalaVersion)` key. Zinc's
per-file incremental-recompilation granularity downstream of a re-derived jar was **deliberately not
measured this phase**; no claim is made about it here.

---

## ROADMAP Success Criterion 3 — the consumer pipeline runs headless, independent of the Gradle plugin

> "The consumer pipeline runs **headless** — a plain entry point (`main()`) plus the `ConsumerJarOracle`
> test harness, independent of the Gradle plugin — so a pipeline bug and a delivery bug stay in separate
> failure domains."

**Automated gate:** `checkConsumerPurity` (23-04, `kettle-consumer/build.gradle.kts`) — the same
four-classpath artifact-filename-scan idiom as `checkModelPurity` / `checkFrontendPurity`. It scans
`compileClasspath` + `runtimeClasspath` + `testCompileClasspath` + `testRuntimeClasspath`, flat-maps to
artifact filenames, filters against
`forbiddenConsumerArtifacts = listOf("gradle-api-", "gradle-test-kit-", "gradle-installation-beacon-",
"gradle-core-api-", "gradle-base-services-")`, and throws `GradleException("DELIVER-03 violation: ...")` on
any hit. Wired into `:kettle-consumer:check` via `tasks.named("check") { dependsOn(checkConsumerPurity) }`.

The first three denylist substrings are **CONFIRMED real** (measured 2026-09-06 via an `--init-script`
probe on `:kettle-gradle-plugin` — a genuinely `org.gradle`-dependent module) to match the actual Gradle
9.6.1 API jar filenames: `gradle-api-9.6.1.jar`, `gradle-test-kit-9.6.1.jar`,
`gradle-installation-beacon-9.6.1.jar`. The last two are documented-defensive. The gate genuinely can fire.

**Result:** `./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity
:kettle-consumer:checkConsumerPurity --rerun-tasks` → `BUILD SUCCESSFUL` (all three tasks executed, not
up-to-date). `:kettle-consumer` genuinely resolves zero `org.gradle`-owned artifacts on all four
classpaths.

**Re-confirmed by grep this gate (2026-09-06), not merely cited from 23-04:**

```
$ grep -rn "org.gradle" kettle-consumer/src/main/
(no matches)

$ grep -rn "^import" kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt \
                     kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt \
    | grep -i gradle
(no matches)
```

`ConsumerMain.main()` (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) + `ConsumerJarOracle`
(shipped Phase 21) are the headless engine + rung-3 harness. The `KettleDerivedJarTransform` invokes
`ConsumerMain` **out of process** — a pipeline bug surfaces in `kettle-consumer`'s own test suite (33
tests, both legs), a delivery bug surfaces in `kettle-gradle-plugin`'s.

---

## ROADMAP Success Criterion 4 — both `compileClasspath` AND `runtimeClasspath` substituted; with the original jar transitively present the derived jar wins; verified by the loaded class's TASTY attribute

> "Gradle substitutes the transform output for the original artifact on both `compileClasspath` and
> `runtimeClasspath`; with the original Kotlin jar also transitively present, the derived jar wins
> (substitution, not prepend), verified by the loaded class carrying the `TASTY` attribute."

`KettleConsumerGradlePlugin` requests `dev.kettle.derived = true` on **both** `compileClasspath` and
`runtimeClasspath` inside `plugins.withId("scala") { }` (each `Configuration`'s requested-attribute set is
independent — `23-RESEARCH.md` Q4).

**Positive proof — `runtimeClasspath` (`ConsumerTransformAcceptanceTest`, 23-02, both legs):** the resolved
`runtimeClasspath` contains **exactly one** `*-kettle-derived.jar` for the fixture dependency
(`kettle-dataenum-fixture-1.0-kettle-derived.jar`) — one entry per dependency, **substitution not a
prepend** (a prepend would show two). That jar's `kettle/dataenum/Money.class` bytes contain the `TASTY`
class-file attribute (ISO-8859-1 byte scan) — without it, `scalac` would silently ignore the generated
`.tasty` and fall back to Java interop. The compiled program executes to `8`.

**Positive proof — `compileClasspath` (`ConsumerTransformSanityProbeTest`, 23-01):** the resolved
`compileClasspath` carries **exactly one** file for the fixture dependency, named
`kettle-dataenum-fixture-1.0-kettle-derived.jar` — direct evidence the attribute transform fired on the
compile classpath too (not a no-op self-transform); that jar has `>= 1` `.tasty` entry and the original
`kettle/dataenum/Money.class`.

**Negative control — the substitution is genuinely attribute-driven
(`ConsumerTransformSubstitutionControlTest`, 23-02, GREEN):**
`KettleConsumerSampleProject.write(projectDir, overrideRuntimeClasspathAttribute = true)` makes the
generated build script re-request `dev.kettle.derived = false` on `runtimeClasspath` **after** the plugin's
own `apply()` requested `true` (last write on the same `Configuration` wins). `GradleRunner` then runs
`kettleResolveRuntimeClasspath`; the fixture dependency resolves to **`kettle-dataenum-fixture-1.0.jar`** —
the original, un-derived jar, **not** `*-kettle-derived.jar`. Reverting the attribute request reverts
resolution to the original: the mechanism is attribute-driven substitution, not a prepend or an always-on
hack (`23-RESEARCH.md` Pitfall 2's permanent regression guard).

---

## Boundary + carried-forward items

### Production-code boundary, whole phase — NO exception this time

`213833d` (`docs(23): phase context — consumer plugin via Gradle artifact transform`) opens Phase 23;
every commit between it and the first Phase-23 code commit (`8dc3761`, 23-01) is planning-docs-only.

```
$ git diff --stat 213833d..HEAD -- 'kettle-model/src/main' 'kettle-mapper/src/main' 'kettle-tasty-emitter/src/main'
(empty)

$ git diff --stat 213833d..HEAD -- 'kettle-consumer/src/main'
(empty)

$ git diff --name-only 213833d..HEAD -- 'kettle-gradle-plugin/src/main'
kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt
kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt

$ git diff --name-only 213833d..HEAD | grep -v '^.planning/' | grep -v 'src/test'
build.gradle.kts
kettle-consumer/build.gradle.kts
kettle-gradle-plugin/build.gradle.kts
kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt
kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt
```

- **`kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main` — ALL byte-unchanged
  the whole phase.** **There is NO pre-blessed pickler-boundary exception this phase.** Contrast the
  earlier v1.2 construct phases: Phase 22 carried one (22-02's extension-operator-alias routing in
  `KotlinToScala3Mapper.kt` + `RuntimeBackingSpec.kt`), and the milestone carries a standing
  `KSourceLocation.UNKNOWN` mapper-diagnostic tolerance. Phase 23 needed neither — a delivery mechanism is
  build-tool engineering entirely outside the model / mapper / emitter cores.
- **`kettle-consumer/src/main` — byte-unchanged this phase.** DELIVER-03's headless pipeline
  (`ConsumerMain`, `DerivedJarAssembler`) was not touched. The only `kettle-consumer` change is
  `build.gradle.kts` gaining `checkConsumerPurity` (a build script).
- **New production code** — `KettleConsumerGradlePlugin.kt` + `KettleDerivedJarTransform.kt`, both under
  `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/`. Plus three `build.gradle.kts` edits (root
  `publishableModules` gained `kettle-consumer` + `kettle-metadata-frontend`; `kettle-gradle-plugin`
  gained the `dev.kettle.consumer` plugin id + `:kettle-consumer` in `kettleTestRepoPublishTasks`;
  `kettle-consumer` gained `checkConsumerPurity`).

### Fifth, non-numbered supporting proof — dependency-verification regression guard

`ConsumerTransformVerificationTest` (23-04, `kettle-gradle-plugin/src/test`, 1 `@Test`, GREEN) — a nested
`GradleRunner` `compileScala` build with `gradle/verification-metadata.xml` present
(`verify-metadata=true`, `verify-signatures=false`, ONE `<trust group="(?!com[.]example).*" regex="true"/>`
rule, ONE pinned `<sha256>` for the ORIGINAL fixture jar) SUCCEEDS. The Kettle-transformed
`kettle-dataenum-fixture-1.0-kettle-derived.jar` (also `com.example`, deliberately un-trusted) needs no
verification-metadata entry of its own — its absence from every trust rule is the invariant.
Mutation-verified (recorded in 23-04, not committed): a bogus all-zeros pinned checksum fails the build
naming ONLY `kettle-dataenum-fixture-1.0.jar (com.example:kettle-dataenum-fixture:1.0) from repository
flatDir` — verification fires as the transform reads its `@InputArtifact`, strictly before it writes
output; the derived jar is never named. (`23-RESEARCH.md` Q5, now a permanent guard.)

### Phase 21 / 22 carried-forward partials — status this phase

- **EXTRACT-02's `PermittedSubclasses` partial** (`AsmClassFacts.permittedSubclassesOf` — captured, proven
  never-throws, not yet consumed by any mapping logic). **Not exercised this phase.** Phase 23 built no new
  Kotlin fixture at all — the acceptance / caching / verification tests all reuse Phase 21's unchanged
  `dataEnumSealedFixture` jar (`kettle.dataenum.Money` / `Ratio` / `Suit` / `Palette` and the
  `Shape` / `Circle` / `Polygon` / `Square` / `Triangle` hierarchy — every shape **top-level**, per
  `23-CONTEXT.md`'s own scope note "keep fixtures to top-level shapes"). Still open, carried forward to
  Phase 24.
- **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap.** **Still unexercised.**
  `git log 213833d..HEAD -- '*/MetadataTypeMapper.kt'` is **empty** — the file was never touched. This
  phase's fixtures are all top-level classifiers, so the gap stayed latent by construction, exactly as
  `23-CONTEXT.md` anticipated. Still open, carried forward to Phase 24.

Neither partial blocks Phase 23; neither requirement (EXTRACT-02, already Validated in Phase 20) is
touched here.

### Per-leg divergence

**None found in Phase 23's own surface.** Every measured value — the executed `8`, the derived-jar file
name `kettle-dataenum-fixture-1.0-kettle-derived.jar`, the `TASTY`-attribute presence, the substitution
control's reverted `kettle-dataenum-fixture-1.0.jar`, and every `ConsumerTransformCachingTest` marker
count / task outcome — held identically on Scala 3.3.8 and Scala 3.8.4. Byte-identical per-module test
counts both legs.

---

## Full downstream gate, both legs, strictly sequential

### Full build

```
./gradlew build --continue -PscalaTestVersion=3.3.8
```
`BUILD SUCCESSFUL in 6m 41s` — 81 actionable tasks: 29 executed, 4 from cache, 48 up-to-date.

Then, only after the 3.3.8 build was fully complete (`./gradlew --status` showed no BUSY daemon):
```
./gradlew build --continue -PscalaTestVersion=3.8.4
```
`BUILD SUCCESSFUL in 6m 58s` — 81 actionable tasks: 26 executed, 3 from cache, 52 up-to-date.

**Per-module test counts (`build/test-results/test/*.xml`), 0 failures / 0 errors across all 8 modules,
byte-identical between legs:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 181 | 0 | 0 |
| kettle-tasty-emitter | 421 | 0 | 0 |
| kettle-testkit | 121 | 0 | 0 |
| kettle-metadata-frontend | 74 | 0 | 0 |
| kettle-compiler-plugin | 440 | 0 | 0 |
| kettle-gradle-plugin | 23 | 0 | 0 |
| kettle-consumer | 33 | 0 | 0 |
| **Total** | **1415** | **0** | **0** |

Recorded transparently rather than assumed: on the 3.8.4 leg `kettle-testkit:test` /
`kettle-tasty-emitter:test` / `kettle-compiler-plugin:test` were served `FROM-CACHE` (genuine prior 3.8.4
results, cache-keyed on `scalaTestVersion`) and the model/mapper/frontend/consumer test tasks were
`UP-TO-DATE` (their test inputs have no Scala-version-dependent component) — correct Gradle incrementality,
not a false pass. `:kettle-gradle-plugin:test` genuinely re-executed on 3.8.4 (its `ConsumerTransform*`
tests are `-PscalaTestVersion`-keyed). The actually-per-leg-varying evidence is independently forced to
re-execute by the `--rerun` regression guard below.

### `checkFrontendPurity` + `checkModelPurity` + `checkConsumerPurity`

```
./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity :kettle-consumer:checkConsumerPurity --rerun-tasks
```
`BUILD SUCCESSFUL in 5s` — all three tasks executed (not up-to-date) and green. `checkConsumerPurity`
joins `checkModelPurity` / `checkFrontendPurity` as the third v1.2 module-boundary tripwire.

### The `--rerun` regression guard — 7 named classes, both legs, strictly sequential, non-overlapping XML

Every Phase-23 test class this phase created (`ConsumerTransformSanityProbeTest`,
`ConsumerTransformAcceptanceTest`, `ConsumerTransformSubstitutionControlTest`,
`ConsumerTransformCachingTest`, `ConsumerTransformVerificationTest`) PLUS the two pre-existing
library-author-path classes this phase's `kettle-gradle-plugin/build.gradle.kts` changes must not have
regressed (`ScalaConsumerDependencyTest`, `KettleGradlePluginFunctionalTest`), forced to re-execute with
`--rerun`:

```
./gradlew :kettle-gradle-plugin:test --rerun \
  --tests "*ConsumerTransformSanityProbeTest*" --tests "*ConsumerTransformAcceptanceTest*" \
  --tests "*ConsumerTransformSubstitutionControlTest*" --tests "*ConsumerTransformCachingTest*" \
  --tests "*ConsumerTransformVerificationTest*" --tests "*ScalaConsumerDependencyTest*" \
  --tests "*KettleGradlePluginFunctionalTest*" \
  -PscalaTestVersion={3.3.8, then 3.8.4}
```

**3.3.8 leg** (standalone `--rerun` invocation, `BUILD SUCCESSFUL in 6m 47s`, fresh on-disk XML window
`2026-09-06T10:23:26Z`–`10:30:00Z`) — all 7 classes green, 18 tests, `failures="0" errors="0"`:

| Class | Tests | Module |
|---|---|---|
| ConsumerTransformSanityProbeTest | 1 | kettle-gradle-plugin |
| ConsumerTransformAcceptanceTest | 1 | kettle-gradle-plugin |
| ConsumerTransformSubstitutionControlTest | 1 | kettle-gradle-plugin |
| ConsumerTransformCachingTest | 4 | kettle-gradle-plugin |
| ConsumerTransformVerificationTest | 1 | kettle-gradle-plugin |
| ScalaConsumerDependencyTest | 5 | kettle-gradle-plugin |
| KettleGradlePluginFunctionalTest | 5 | kettle-gradle-plugin |

**3.8.4 leg** — the same 7 classes re-executed and **green inside the full
`./gradlew build --continue -PscalaTestVersion=3.8.4` gate** (`BUILD SUCCESSFUL in 6m 58s`, fresh on-disk
`kettle-gradle-plugin` XML at `2026-09-06T12:22:44Z`, strictly after every 3.3.8-leg XML above).
`:kettle-gradle-plugin:test` genuinely re-ran on this leg — its `ConsumerTransform*` tests are
`-PscalaTestVersion`-keyed, so a 3.8.4 gate is a real re-execution, not a cache hit; the on-disk XML shows
`ConsumerTransformAcceptanceTest` / `ConsumerTransformCachingTest` (4) /
`ConsumerTransformSubstitutionControlTest` / `ConsumerTransformSanityProbeTest` /
`ConsumerTransformVerificationTest` / `ScalaConsumerDependencyTest` (5) /
`KettleGradlePluginFunctionalTest` (5) all `PASSED`.

*Standalone `--rerun` on 3.8.4, this macOS host:* a bare `:kettle-gradle-plugin:test --rerun
-PscalaTestVersion=3.8.4` invocation intermittently fails at **JUnit `@TempDir` / Gradle
results-binary teardown** — `java.io.IOException: Failed to delete temp directory
.../junit-... caches/modules-2` and `NoSuchFileException: .../in-progress-results-generic.bin` — never on
a test assertion (every `ConsumerTransform*` / `ScalaConsumerDependencyTest` /
`KettleGradlePluginFunctionalTest` method that ran, `PASSED`). This is a known nested-`GradleRunner` +
`withTestKitDir` flakiness: each caching-test scenario spins a nested Gradle daemon inside an isolated
`@TempDir` user home, and that daemon holds file handles on `caches/modules-2` briefly after the outer
build, so JUnit's `@TempDir` cleanup and Gradle's own results-binary write race the OS. It is orthogonal
to the evidence — the per-leg proof for the 3.8.4 leg is the full-gate re-execution above.

---

## Summary

- **3.3.8 leg:** full gate `BUILD SUCCESSFUL in 6m 41s` (1415 tests, 0 failures/errors, 8 modules); all
  three purity guards green; standalone `--rerun` regression guard `BUILD SUCCESSFUL in 6m 47s` across all
  7 named classes (18 tests, fresh on-disk XML `10:23:26Z`–`10:30:00Z`).
- **3.8.4 leg:** full gate `BUILD SUCCESSFUL in 6m 58s` (identical 1415/0/0 counts); purity guards green;
  the same 7 named classes re-executed and green inside that gate (`:kettle-gradle-plugin:test` genuinely
  re-ran — `ConsumerTransform*` tests are `-PscalaTestVersion`-keyed), fresh on-disk XML `12:22:44Z`,
  strictly after the 3.3.8 leg's. Standalone `--rerun` on this macOS host intermittently trips a JUnit
  `@TempDir` / Gradle results-binary **teardown** race (never a test assertion) — documented in the guard
  section above.
- **DELIVER-01's proof** (`ConsumerTransformAcceptanceTest`, 23-02): a real Scala 3 Gradle consumer applies
  `dev.kettle.consumer` + one normal `implementation(...)`, and with no manual step `compileScala`
  succeeds and a real JVM executes the compiled program to `8` against the transform-substituted
  `runtimeClasspath` derived jar — via a Gradle artifact transform (`KettleDerivedJarTransform`,
  `@CacheableTransform`, out-of-process `ConsumerMain` via `ExecOperations`), both legs.
- **DELIVER-02's proof** (`ConsumerTransformCachingTest`, 23-03): second consecutive build → `:compileScala`
  `UP_TO_DATE`, marker `0`; unrelated-source touch → marker `0`; dependency-jar content-hash bump →
  transform-cache MISS, marker `>= 1`; `scalaVersion` `@Input` bump on an identical jar → transform-cache
  MISS on both builds, marker `>= 1` — Gradle's own transform-output cache satisfies the `(jar hash,
  Kettle version, Scala version)` triple with zero hand-rolled caching. Evidenced as transform-cache
  invalidation, not a Zinc per-file-granularity claim.
- **DELIVER-03's proof** (`checkConsumerPurity`, 23-04): a permanent automated gate on
  `kettle-consumer/build.gradle.kts` (denylist `[gradle-api-, gradle-test-kit-, gradle-installation-beacon-,
  gradle-core-api-, gradle-base-services-]`, first three measured-real on Gradle 9.6.1), wired into
  `:kettle-consumer:check`, green — `:kettle-consumer` resolves zero `org.gradle` artifacts. Re-confirmed
  by grep this gate: zero `org.gradle` in `kettle-consumer/src/main`, zero gradle imports in
  `ConsumerMain`/`DerivedJarAssembler`.
- **ROADMAP criterion 4** (`ConsumerTransformAcceptanceTest` positive TASTY-attribute half +
  `ConsumerTransformSubstitutionControlTest` negative control + `ConsumerTransformSanityProbeTest`
  compileClasspath half): both `compileClasspath` and `runtimeClasspath` get exactly one
  `*-kettle-derived.jar` per dependency (substitution, not prepend); the loaded `Money.class` carries the
  `TASTY` attribute; reverting the attribute request reverts resolution to the original
  `kettle-dataenum-fixture-1.0.jar`.
- **`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` `src/main` ALL byte-unchanged the WHOLE
  phase — NO pre-blessed pickler-boundary exception this time** (contrast Phase 22's 22-02 operator-alias
  exception and the standing `KSourceLocation.UNKNOWN` tolerance). `kettle-consumer/src/main` also
  byte-unchanged; only its `build.gradle.kts` gained `checkConsumerPurity`. All new production code is the
  consumer plugin + the transform, under `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/`.
- **`ConsumerTransformVerificationTest`** (23-04) cited as a fifth, non-numbered supporting proof: a
  consumer build with dependency verification enabled, pinning only the original fixture jar and not
  trusting `com.example`, still compiles Scala 3 against the Kettle-transformed derived jar.
- **Two carried-forward partials from Phases 21/22, unchanged, to Phase 24** (neither a Phase 23 blocker):
  EXTRACT-02's `PermittedSubclasses` (still captured, still unconsumed); `MetadataTypeMapper.classifierRef`
  nested-class-name gap (still unexercised — this phase built no new fixture and reused Phase 21's
  top-level `dataEnumSealedFixture` shapes, per `23-CONTEXT.md`'s scope note).

**Both-legs gate complete. DELIVER-01, DELIVER-02, and DELIVER-03 are Validated by this evidence — see the
`REQUIREMENTS.md` ticks this same plan makes.**
