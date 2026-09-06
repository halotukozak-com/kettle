# Phase 23 — Gate Evidence

**Phase:** 23-gradle-artifact-transform-delivery-caching
**Closed:** 2026-09-06
**Milestone:** v1.2 — Consumer-Side TASTY Generation
**Requirements ticked here:** DELIVER-01, DELIVER-02, DELIVER-03

---

## Both-legs phase gate

| Leg | Command | Result |
|---|---|---|
| Scala 3.3.8 LTS | `./gradlew build --continue -PscalaTestVersion=3.3.8` | `BUILD SUCCESSFUL in 6m 41s` — 81 actionable tasks: 29 executed, 4 from cache, 48 up-to-date |
| Scala 3.8.4 | `./gradlew build --continue -PscalaTestVersion=3.8.4` | `BUILD SUCCESSFUL in 6m 58s` — 81 actionable tasks: 26 executed, 3 from cache, 52 up-to-date |

Run strictly sequentially (3.3.8 to full completion, then 3.8.4) — never concurrent. Doubly important
this phase: its own tests run nested `GradleRunner` builds.

On-disk aggregate test XML after the run: **1415 tests, 0 failures, 0 errors, 0 skipped**
(Phase 22 closed at 1407; +8 = the eight new `ConsumerTransform*` test methods).

Purity gates — all three executed and green on **both** legs:
`:kettle-metadata-frontend:checkFrontendPurity`, `:kettle-model:checkModelPurity`,
`:kettle-consumer:checkConsumerPurity`.

Pre-existing library-author-path tests unregressed on both legs:
`ScalaConsumerDependencyTest` (5 tests, incl. "the consumer executes against the jar and returns the
right value" and "the built jar contains tasty beside class and no sidecar"),
`KettleGradlePluginFunctionalTest`, `KettleGradlePluginTest` — this phase's production changes to
`kettle-gradle-plugin/build.gradle.kts` (the new `gradlePlugin` entry + the extended
`kettleTestRepoPublishTasks`) did not regress the library-author plugin.

---

## Criterion 1 — one plugin + a normal dependency, no manual step, `scalac` typechecks and executes against consumer-generated TASTY, both legs, via an artifact transform

**Evidence:** `ConsumerTransformAcceptanceTest` (plan 23-02), one `@Test`:
"a real scala 3 gradle consumer compiles and executes against the transform-derived runtimeClasspath jar".

A real nested `GradleRunner` build of a Scala 3 project (`KettleConsumerSampleProject`) that applies
`dev.kettle.consumer` + a normal `implementation("com.example:kettle-dataenum-fixture:1.0")` of a
**plain-kotlinc-built (NOT Kettle-built)** Kotlin jar, with no manual invocation:

1. `:compileScala` outcome `SUCCESS` inside the nested build.
2. `ScalaOracle.invokeObjectMethod(listOf(scalaClassesDir, derivedJar, kotlinStdlibJar),
   "kettle.consumer.transform.TransformConsumer", "run")` returns **`8`** — a real JVM executed the
   compiled Scala program (`Money(5,"USD").copy(amount = 8)` pattern-matched back to `8`, a TASTY-only
   shape) against the transform's derived jar.
3. Delivery is a Gradle **artifact transform** (`KettleDerivedJarTransform`, a `@CacheableTransform`
   `TransformAction`), NOT a scalac compiler plugin — the transform runs before `scalac`'s frontend
   at classpath-resolution time, invoking `dev.kettle.consumer.ConsumerMain` out of process via
   `@Inject ExecOperations`.

**Both legs:**
- `-PscalaTestVersion=3.3.8` → `BUILD SUCCESSFUL in 43s` (first acceptance run); full-pattern rerun
  `BUILD SUCCESSFUL in 37s`.
- `-PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 24s`; full-pattern rerun `BUILD SUCCESSFUL in 30s`.
- Executed value `8` identical on both legs.
- In the phase gate: `ConsumerTransformAcceptanceTest > ... PASSED` on both 3.3.8 and 3.8.4.

The `dev.kettle.derived` custom `Attribute<Boolean>` is the registration mechanism (research measured
that a same-value `jar→jar` `artifactType` self-transform silently never fires): default `false` on the
`jar` artifact type, `true` requested explicitly on the consuming configurations inside
`plugins.withId("scala") { }` (inert in a non-Scala project).

---

## Criterion 2 — derived jar generated once and cached; second build a no-op; unchanged dependency does not regenerate; a version bump invalidates exactly the right target

**Evidence:** `ConsumerTransformCachingTest` (plan 23-03), four `@Test` methods, each an isolated
`@TempDir` Gradle user home (so a warm machine cache cannot mask a broken cache key). The transform-run
signal is `markerCount(BuildResult.output)` over `ConsumerMain`'s own literal `"Kettle: derived"`
stdout substring — **no transform code change** (`ConsumerMain` already prints it). This is
**transform-cache invalidation**, not a Zinc per-file-recompilation-granularity claim (that
granularity was deliberately not measured this phase).

1. **`a second consecutive build does not re-run the transform`** — build 1: `:compileScala` `SUCCESS`,
   marker count `>= 1`. Build 2 (no changes): `:compileScala` `UP_TO_DATE`, marker count **`0`** — the
   derived jar was served from the local transform cache, not re-executed.
2. **`touching an unrelated source file does not re-run the transform`** — after a first build, write a
   new `Unrelated.scala` into the consumer source tree and rebuild: `:compileScala` `SUCCESS` (a new
   source exists) but marker count **`0`** — the transform's `@InputArtifact` (the jar) is unchanged.
3. **`a dependency jar content-hash change re-runs the transform for that jar`** — project A against
   the original fixture jar (marker `>= 1`), then project B against `bumpedCopyOf(...)` — the same jar
   with one extra `META-INF/kettle-bump-marker.txt` entry, same `Money` class, different content hash
   — **sharing the same isolated Gradle user home**. Project B: `:compileScala` `SUCCESS`, marker
   count **`>= 1`** — the new content hash is a cache MISS, the transform re-runs for the changed jar.
4. **`a Scala-version parameter change re-runs the transform`** — two fresh project dirs pointing at
   the **identical** fixture jar, one written with `scalaVersion = "3.3.8"`, one with `"3.8.4"`,
   **sharing one isolated Gradle user home**. Both builds: `:compileScala` `SUCCESS`, marker count
   **`>= 1`** (`3.3.8` build → 1, `3.8.4` build → 1) — the differing `scalaVersion` transform `@Input`
   parameter is a cache MISS even though the jar content hash is identical. A broken cache key omitting
   `scalaVersion` as `@Input` would have shown `0` on the second build.

Gradle's transform-output cache key is `(input artifact content hash + normalized @Input parameter
values)` — putting the Kettle version + Scala 3 version as transform `@Input` parameters satisfies
DELIVER-02's `(jar content hash, Kettle version, Scala 3 version)` triple with no hand-rolled cache.

`./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformCachingTest*"` →
`BUILD SUCCESSFUL in 5m 33s`, all 4 methods green (each isolated Gradle user home re-downloads the
Scala toolchain). In the phase gate: all four `ConsumerTransformCachingTest > ... PASSED` on both legs.

---

## Criterion 3 — the consumer pipeline runs headless, independent of the Gradle plugin

**Evidence:** `checkConsumerPurity` (plan 23-04), a new task on `kettle-consumer/build.gradle.kts`
using the exact four-classpath (compile/runtime/testCompile/testRuntime) artifact-filename-substring
scan idiom as `checkModelPurity` / `checkFrontendPurity`, wired into `check`.

- **Denylist:** `listOf("gradle-api-", "gradle-test-kit-", "gradle-installation-beacon-",
  "gradle-core-api-", "gradle-base-services-")`. The first three are **confirmed** (measured
  2026-09-06 via an `--init-script` probe on `:kettle-gradle-plugin`'s own resolved
  `testCompileClasspath`) to match the real Gradle 9.6.1 API jar filenames — `gradle-api-9.6.1.jar`,
  `gradle-test-kit-9.6.1.jar`, `gradle-installation-beacon-9.6.1.jar` — so the gate genuinely *can*
  fire. The last two are documented-defensive for a "consumer depends on a published `org.gradle:*`
  module" shape that does not occur today. (The plan's proposed literal `"org.gradle"` substring was
  dropped: no Gradle artifact *filename* contains it — the coordinate group is `org.gradle`, the jars
  are `gradle-*.jar` — so it would be a rule that can never fire.)
- `./gradlew :kettle-consumer:checkConsumerPurity` → `BUILD SUCCESSFUL` — `:kettle-consumer` resolves
  **zero** `org.gradle` artifacts on all four classpaths. Green on both legs in the phase gate.
- Re-confirmed by grep this close: `grep -rn "org.gradle" kettle-consumer/src/main/` → **(none)**.
  `ConsumerMain` / `DerivedJarAssembler` / `SignedJarHygiene` / `MultiReleaseJarSupport` have zero
  Gradle imports — the transform action (in `kettle-gradle-plugin`) shells out to `ConsumerMain` as a
  plain `main()`, so a pipeline bug and a delivery bug stay in separate failure domains.
- `kettle-consumer/src/main` is **byte-unchanged** this phase — only `kettle-consumer/build.gradle.kts`
  gained the `checkConsumerPurity` task.

---

## Criterion 4 — both `compileClasspath` and `runtimeClasspath` substituted; derived jar wins over the transitively-present original; loaded class carries the `TASTY` attribute

**Positive half** — `ConsumerTransformAcceptanceTest` (plan 23-02):
- `KettleConsumerGradlePlugin.apply()` loops `listOf("compileClasspath", "runtimeClasspath").forEach {
  ... attribute(kettleDerived, true) }` — `runtimeClasspath` gets its **own** explicit registration
  (research measured it does not inherit the requested attribute from `compileClasspath`).
- The copied-out `runtimeClasspath` contains **exactly one** `*-kettle-derived.jar` (filtered) — one
  entry per dependency, substitution not prepend. Observed file name:
  `kettle-dataenum-fixture-1.0-kettle-derived.jar` (input: `kettle-dataenum-fixture-1.0.jar`).
- That jar's `kettle/dataenum/Money.class` bytes contain `"TASTY"` (ISO-8859-1 scan — the
  `KettleGradlePluginFunctionalTest` idiom) — the resolved/loaded class carries the `TASTY` attribute.

**Negative control** — `ConsumerTransformSubstitutionControlTest` (plan 23-02), one `@Test`:
"reverting the plugin's runtimeClasspath attribute request reverts resolution to the original jar".
`write(projectDir, overrideRuntimeClasspathAttribute = true)` re-requests `dev.kettle.derived = false`
on `runtimeClasspath` after the plugin's `apply()`; the fixture dependency then resolves to
`kettle-dataenum-fixture-1.0.jar` — the **original, un-derived** jar, not `*-kettle-derived.jar`.
Substitution is genuinely attribute-driven, not a prepend or an always-on hack. `BUILD SUCCESSFUL`
(default leg — a mechanism check).

`ConsumerMain` logged `patched=9 created=0 backed=14 skipped=0` for the fixture jar during the
transform run (observed in plan 23-01).

---

## Boundary + carried-forward items

**Production-code boundary — NO pre-blessed exception this phase** (unlike Phases 20, 21, 22, each of
which had exactly one):

```
git diff --stat 213833d^..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
```
→ **completely empty**. Phase-base commit: `213833d` ("docs(23): phase context — consumer plugin via
Gradle artifact transform"); its parent `0a0ce51` also gives an empty diff. `kettle-consumer/src/main`
also byte-unchanged. Every new production file lives under
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` (`KettleConsumerGradlePlugin.kt`,
`consumer/KettleDerivedJarTransform.kt`) or is a `build.gradle.kts` edit (root `publishableModules` +=
`kettle-metadata-frontend`, `kettle-consumer`; `kettle-gradle-plugin` gradlePlugin entry +
`kettleTestRepoPublishTasks`; `kettle-consumer` `checkConsumerPurity`).

**Supporting proof (fifth, non-numbered):** `ConsumerTransformVerificationTest` (plan 23-04) —
a consumer build with `dependency-verification` enabled (`verify-metadata=true`, a pinned `<sha256>`
for the original fixture jar, `com.example` deliberately **not** trusted) still compiles Scala 3
against the Kettle-transformed `*-kettle-derived.jar`. The transformed artifact needs no
verification-metadata entry of its own — Gradle verification only checks originally repository-resolved
artifacts, never transform outputs (research Q5, now a permanent regression guard). Mutation-verified:
a bogus all-zeros pin fails the build naming only `kettle-dataenum-fixture-1.0.jar ... from repository
flatDir`, never the derived jar. `BUILD SUCCESSFUL in 33s`, green on both legs in the phase gate.

**Carried-forward partials from Phases 20-22 — confirmed untouched again this phase:**
- **EXTRACT-02's `PermittedSubclasses`** partial (captured-but-unconsumed) — not this phase's
  requirement; this phase built no sealed-hierarchy fixture.
- **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap** — still unexercised.
  This phase's fixtures are the existing top-level `dataEnumSealed` shapes (per 23-CONTEXT.md's scope
  note), so the gap did not surface. Carried to Phase 24.
- The `MetadataClassExtractor`/`MetadataTypeMapper` double-diagnostic redundancy (21-05) — untouched,
  available for cleanup, not required.

---

*Phase 23 closed 2026-09-06 — DELIVER-01, DELIVER-02, DELIVER-03 Validated on both Scala 3 matrix legs.*
