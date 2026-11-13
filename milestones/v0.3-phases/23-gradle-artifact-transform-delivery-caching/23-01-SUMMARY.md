---
phase: 23-gradle-artifact-transform-delivery-caching
plan: 01
subsystem: infra
tags: [gradle, artifact-transform, gradle-plugin, exec-operations, scala-plugin, consumer-side-tasty, maven-publish]

requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "kettle-consumer module — DerivedJarAssembler + ConsumerMain headless entry point (ConsumerMain <plainJar> <outJar> [classpathRoot...])"
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "signed-jar / MRJAR hygiene in DerivedJarAssembler; the extContext/dataEnumSealed plain-kotlinc fixtures in kettle-testkit"
  - phase: 19-consumer-side-feasibility-spike
    provides: "19-SPIKE-VERDICT — delivery is a build-tool pre-step / artifact transform, never a scalac -Xplugin; substitution not prepend"
provides:
  - "KettleConsumerGradlePlugin — the dev.kettle.consumer Gradle plugin id (plain Plugin<Project>): dev.kettle.derived custom Boolean attribute, jar-artifactType default false, registerTransform, compileClasspath+runtimeClasspath attribute requests behind plugins.withId(\"scala\")"
  - "KettleDerivedJarTransform — @CacheableTransform TransformAction shelling out to ConsumerMain via @Inject ExecOperations.javaexec; @Metadata-marker pass-through for non-Kotlin jars"
  - "publishing-chain fix — kettle-consumer + kettle-metadata-frontend in root publishableModules; :kettle-consumer in kettle-gradle-plugin's kettleTestRepoPublishTasks"
  - "KettleConsumerSampleProject — the nested-GradleRunner Scala 3 consumer fixture writer every later 23-0N acceptance/caching test builds on"
  - "ConsumerTransformSanityProbeTest — one green combined scala-plugin + real transform compile-together check"
affects: [23-02, 23-03, 23-04, 23-05, phase-24]

tech-stack:
  added:
    - "org.gradle.api.artifacts.transform.TransformAction / registerTransform (Gradle 9.6.1 bundled)"
    - "org.gradle.process.ExecOperations (@Inject core service inside a TransformAction)"
    - "Gradle built-in scala plugin scala { scalaVersion } extension (in the nested fixture)"
  patterns:
    - "plugin-owned custom Attribute<Boolean> + default on artifactTypes.getByName(JAR_TYPE) + explicit request on BOTH compileClasspath and runtimeClasspath — never a same-value jar->jar self-transform"
    - "TransformAction shells out out-of-process via @Inject ExecOperations.javaexec; tool classpath is an @Classpath ConfigurableFileCollection param resolved from a detachedConfiguration, mirroring KettleGradlePlugin.registerAttributionTask"
    - "a plugin sharing a jar with a KotlinCompilerPluginSupportPlugin must NOT reference that class — read the shared version-resource file through an independent lazy property instead"
    - "the transform is applied to every classpath jar, so it MUST gracefully pass through any jar with no Kotlin @Metadata (constant-pool marker scan)"

key-files:
  created:
    - "kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt"
    - "kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt"
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt"
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformSanityProbeTest.kt"
  modified:
    - "build.gradle.kts (root — publishableModules)"
    - "kettle-gradle-plugin/build.gradle.kts (gradlePlugin id, kettleTestRepoPublishTasks, consumerFixture config + test sysprop)"

key-decisions:
  - "KettleConsumerGradlePlugin reads its own KETTLE_VERSION from the shared version-resource file, NOT via KettleGradlePlugin.KETTLE_VERSION — referencing that class NoClassDefFoundErrors in a Scala-only consumer (kotlin-gradle-plugin-api is compileOnly)"
  - "non-Kotlin jars (scala3-library_3, scala-library, plain-Java transitives) are passed through unchanged by the transform via a kotlin/Metadata constant-pool marker scan — CONTEXT.md's locked 'no-op silently on any jar with no @Metadata', implemented in the transform to keep kettle-consumer/src/main byte-unchanged"
  - "the fixture's generated build.gradle.kts declares the kettleTestRepo maven repo at PROJECT level (not just settings) — a project-level repositories {} block makes Gradle ignore settings-level dependencyResolutionManagement repos entirely"
  - "kettle-metadata-frontend added to root publishableModules — it is a real <dependency> in kettle-consumer's published POM and must resolve from kettleTestRepo"

patterns-established:
  - "KettleConsumerSampleProject.write(...) full parameter surface (fixtureJar, testRepo, kettleVersion, scalaVersion, overrideRuntimeClasspathAttribute) — the interface 23-02/03/04 consume unmodified"
  - "java { toolchain { languageVersion = JavaLanguageVersion.of(21) } } is MANDATORY in the fixture for the Scala 3.8.4 leg (-Xunchecked-java-output-version), per 23-RESEARCH.md Q3"

requirements-completed: []

duration: ~45min
completed: 2026-09-06
---

# Phase 23 Plan 01: KettleConsumerGradlePlugin + KettleDerivedJarTransform + Publishing-Chain Fix Summary

**The whole `dev.kettle.consumer` delivery mechanism stood up cheaply — plugin, `@CacheableTransform` artifact transform shelling out to `ConsumerMain` via `ExecOperations`, the maven-publish wiring its tool classpath needs, the nested-GradleRunner Scala 3 fixture — and proven by one green build where the built-in `scala` plugin and the real `dev.kettle.derived` transform compile together.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-09-06
- **Tasks:** 2
- **Files modified:** 6 (4 created, 2 modified)

## Accomplishments

- `KettleConsumerGradlePlugin` — a plain `Plugin<Project>` (id `dev.kettle.consumer`, NOT a `KotlinCompilerPluginSupportPlugin`): registers `Attribute.of("dev.kettle.derived", Boolean::class.javaObjectType)` on the attributes schema, sets default `false` on `artifactTypes.getByName("jar")`, registers `KettleDerivedJarTransform` (`from` `derived=false`+`artifactType=jar` → `to` `derived=true`+`artifactType=jar` — **artifactType held constant, never a same-value `jar→jar` self-transform**, which `23-RESEARCH.md` Q1 measured as silently never firing), and requests `derived=true` on **both** `compileClasspath` and `runtimeClasspath` inside `plugins.withId("scala") { }` (each Configuration's requested-attribute set is independent — `23-RESEARCH.md` Q4). Inert when no `scala` plugin is applied.
- `KettleDerivedJarTransform` — `@CacheableTransform` `TransformAction<Parameters>`: `@Input kettleVersion` + `@Input scalaVersion` + `@Classpath toolClasspath` params; `@InputArtifact @PathSensitive(NONE)`; `@InputArtifactDependencies @CompileClasspath dependencyArtifacts`; `@Inject ExecOperations`. `transform()` runs `execOperations.javaexec { classpath(toolClasspath); mainClass = "dev.kettle.consumer.ConsumerMain"; args = [in, out] + depRoots }`, letting `ExecException` propagate on non-zero exit (`isIgnoreExitValue` never set). `tasty-core`/`tasty-query`/`kotlin-metadata-jvm`/ASM stay entirely off the consumer's buildscript classpath.
- **Publishing-chain fix**: root `build.gradle.kts` `publishableModules` gained `kettle-consumer` **and** `kettle-metadata-frontend`; `kettle-gradle-plugin/build.gradle.kts` `kettleTestRepoPublishTasks` gained `:kettle-consumer`, and its `gradlePlugin { plugins { } }` block gained the `dev.kettle.consumer` id + a `consumerFixture` resolvable configuration feeding `-Dkettle.dataEnumSealedFixture.jar`.
- `KettleConsumerSampleProject` — nested-GradleRunner Scala 3 consumer fixture writer with the full 23-02/03/04 parameter surface (`flatDir` plain-jar dependency `com.example:kettle-dataenum-fixture:1.0`, `scala { scalaVersion }` + Java toolchain 21, `dev.kettle.consumer` applied, `kettleResolveCompile/RuntimeClasspath` `Copy` tasks, an `overrideRuntimeClasspathAttribute` negative-control knob).
- `ConsumerTransformSanityProbeTest` — GREEN. `compileScala` + `kettleResolveCompileClasspath` succeed; the resolved `compileClasspath` carries **exactly one** file for the fixture dep, named `kettle-dataenum-fixture-1.0-kettle-derived.jar` (direct evidence the attribute transform fired, not a no-op); that jar has ≥1 `.tasty` entry and the original `kettle/dataenum/Money.class`. `ConsumerMain` logged `patched=9 created=0 backed=14 skipped=0`.

## Task Commits

1. **Task 1: KettleConsumerGradlePlugin + KettleDerivedJarTransform + the publishing-chain fix** — `8dc3761` (feat)
2. **Task 2: KettleConsumerSampleProject fixture + the combined sanity probe** — `6238b2f` (test) — also carries the three deviation fixes below (two touch Task 1's plugin/transform files)

**Plan metadata:** _this commit_ (docs)

## Files Created/Modified

- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` — the `dev.kettle.consumer` plugin
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` — the out-of-process `@CacheableTransform`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt` — nested Scala 3 consumer fixture writer
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformSanityProbeTest.kt` — combined scala-plugin + transform sanity probe
- `build.gradle.kts` (root) — `kettle-consumer` + `kettle-metadata-frontend` added to `publishableModules`
- `kettle-gradle-plugin/build.gradle.kts` — `dev.kettle.consumer` plugin id, `:kettle-consumer` in `kettleTestRepoPublishTasks`, `consumerFixture` config + `-Dkettle.dataEnumSealedFixture.jar` test sysprop

## Gradle API import paths that actually compiled (per `<output>` request)

Every import from the plan's draft compiled unchanged on Gradle 9.6.1:

```kotlin
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.InputArtifactDependencies
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileCollection
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.CompileClasspath
import org.gradle.api.tasks.PathSensitive
import org.gradle.process.ExecOperations
import org.gradle.api.attributes.Attribute
import org.gradle.api.artifacts.type.ArtifactTypeDefinition   // JAR_TYPE, ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.plugins.scala.ScalaPluginExtension
```

One import was **added** (deviation 3): `java.util.zip.ZipFile` for the `@Metadata`-marker pass-through scan.

## Observed facts (per `<output>` request)

- **`flatDir` did NOT need an absolute path** — `flatDir { dirs("libs") }` with the relative string resolves correctly relative to the nested project dir inside a `GradleRunner` temp directory. **However**, a project-level `repositories { }` block makes Gradle ignore the settings-level `dependencyResolutionManagement` repos entirely, so the `kettleTestRepo` maven repo had to be re-declared at project level (deviation 2).
- **Resolved derived-jar file name:** `kettle-dataenum-fixture-1.0-kettle-derived.jar` (input `kettle-dataenum-fixture-1.0.jar`, suffix `.jar` stripped, `-kettle-derived.jar` appended).
- **`ExecOperations` in a `TransformAction` works directly**, no `WorkerExecutor` — confirmed by the probe (transform ran once per jar, `ConsumerMain` stdout forwarded into `BuildResult.output`).

## Decisions Made

See frontmatter `key-decisions`. In short: (1) the consumer plugin reads its own version resource to avoid loading `KettleGradlePlugin`; (2) non-Kotlin jars pass through the transform unchanged via a `kotlin/Metadata` marker scan; (3) the fixture declares the test repo at project level; (4) `kettle-metadata-frontend` is now publishable.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `KettleConsumerGradlePlugin` must not reference `KettleGradlePlugin.KETTLE_VERSION`**
- **Found during:** Task 2 (sanity probe — first real `apply()` of the plugin)
- **Issue:** The plan's `<interfaces>` block directed "reuse verbatim, do not re-implement" the `KETTLE_VERSION` loader via `KettleGradlePlugin.KETTLE_VERSION`. But referencing that class forces the JVM to load and verify `KettleGradlePlugin`, which `implements KotlinCompilerPluginSupportPlugin` (`kotlin-gradle-plugin-api`, `compileOnly` on the module). In a Scala-only consumer — no Kotlin JVM plugin applied, exactly this plugin's reason to exist — that interface is absent → `java.lang.NoClassDefFoundError: org/jetbrains/kotlin/gradle/plugin/KotlinCompilerPluginSupportPlugin` at `KettleConsumerGradlePlugin.apply`.
- **Fix:** `KettleConsumerGradlePlugin` has its own private lazy `KETTLE_VERSION` reading the SAME `/dev/kettle/gradle/kettle-version.properties` resource (one file, one jar — both plugin classes ship in `kettle-gradle-plugin`), via `KettleConsumerGradlePlugin::class.java.getResourceAsStream`. It never references `KettleGradlePlugin`.
- **Files modified:** `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt`
- **Verification:** `ConsumerTransformSanityProbeTest` green; the existing `KettleGradlePluginTest` "the generated version resource ships inside the plugin jar" still passes.
- **Committed in:** `6238b2f`

**2. [Rule 1 - Bug] The fixture's generated build script must declare the test repo at project level**
- **Found during:** Task 2 (sanity probe)
- **Issue:** `KettleConsumerSampleProject`'s generated `build.gradle.kts` declares a project-level `repositories { }` block (needed for `flatDir { dirs("libs") }`). Gradle then ignores the settings-level `dependencyResolutionManagement` repositories entirely ("The project declares repositories, effectively ignoring the repositories you have declared in the settings"). The transform's `detachedConfiguration` on `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT` could not resolve — searched `flatDir`'s `libs/` only: `Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT`.
- **Fix:** The generated script now declares `maven { url = uri("$repoUri") }` (the `kettleTestRepo` dir) at project level, alongside `flatDir` and `mavenCentral`.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt`
- **Verification:** `ConsumerTransformSanityProbeTest` green — `detachedConfiguration` resolves `kettle-consumer` + its transitive `kettle-metadata-frontend` POM.
- **Committed in:** `6238b2f`

**3. [Rule 2 - Missing critical functionality] The transform must pass non-Kotlin jars through unchanged**
- **Found during:** Task 2 (sanity probe)
- **Issue:** The plugin requests `derived=true` on the whole compile/runtime classpath, so the transform runs on **every** jar — including `scala3-library_3-3.8.4.jar` and `scala-library-3.8.4.jar`, which the built-in `scala` plugin itself contributes to `compileClasspath`. `ConsumerMain` hard-threw on those: `java.lang.IllegalStateException: emitter wrote no runtime-backing sidecar into <work> -- RuntimeBackingPass would silently no-op` (`DerivedJarAssembler.assembleFromModule:137` — a Pitfall-1 guard that is correct for a Kotlin jar, wrong as a fatal error for a non-Kotlin one). CONTEXT.md's locked decision is "Transform every jar on the Scala compile/runtime classpath; **no-op silently on any jar with no `@Metadata`**". The fixture's own jar derived fine (`patched=9 backed=14`).
- **Fix:** `KettleDerivedJarTransform.transform()` scans the input jar's `.class` entries for the `kotlin/Metadata` constant-pool marker (every Kotlin-compiled class references `Lkotlin/Metadata;`). A jar carrying none is passed through unchanged via `outputs.file(input)` (Gradle's documented no-op-transform result; delivery is by substitution, so the non-Kotlin variant must be the original bytes). Implemented in the transform — `kettle-consumer/src/main` stays byte-unchanged this phase.
- **Files modified:** `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`
- **Verification:** `ConsumerTransformSanityProbeTest` green; `:kettle-gradle-plugin:test :kettle-consumer:test` full suite green (no regression in `ScalaConsumerDependencyTest` / `KettleGradlePluginFunctionalTest`).
- **Committed in:** `6238b2f`

---

**Total deviations:** 3 auto-fixed (2 × Rule 1 bug, 1 × Rule 2 missing critical functionality)
**Impact on plan:** All three were forced by the first real combination of the built-in `scala` plugin with the real transform — exactly what this plan's Wave-0 sanity probe exists to surface before 23-02 builds on top. No scope creep: deviations 1–2 are test/plugin-wiring corrections, deviation 3 implements a CONTEXT.md-locked behavior in the plugin's own new code. All frozen `src/main` trees (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`) **and** `kettle-consumer/src/main` are byte-unchanged.

## Issues Encountered

Documented as deviations above — the three were discovered and fixed within Task 2, each within the 3-attempt limit (deviation 3 on the first fix attempt).

## Scope-Boundary Note (carried from the plan's Task 2 "watch for")

This fixture's only declared `implementation` dependency is the fixture jar itself, and `@InputArtifactDependencies` for it is empty (a plain `isTransitive`-free jar). Whether transforming a real `kotlin-stdlib` on a consumer's classpath stays fast/correct is **still not exercised by this phase's fixture** — sidestepped by construction, not by design. Deviation 3's `@Metadata`-marker pass-through means a plain-Java transitive dep is now also a proven no-op, but a real Kotlin stdlib **would** be sent to `ConsumerMain`. The 23-02+ acceptance fixtures that add real Kotlin dependencies are where that first gets measured.

## Dependency-verification note (`23-RESEARCH.md` Q5)

Not exercised in this plan (that is 23-04's recommended regression guard). Research measured that dependency verification checksums only the repository-downloaded originals, never the transform's build-local output — no consumer-side change needed for a Kettle-derived jar.

## Next Phase Readiness

- `KettleConsumerGradlePlugin`, `KettleDerivedJarTransform`, and `KettleConsumerSampleProject` are the production-code + fixture shapes 23-02 (DELIVER-01 + criterion-4 acceptance, both legs), 23-03 (DELIVER-02 caching), and 23-04 (DELIVER-03 purity gate) build on **unmodified**.
- 23-02 should run strictly after this plan (concurrent nested-`GradleRunner` hazard) and must exercise **both** matrix legs (3.3.8 then 3.8.4) with real `compileScala` + real JVM execution + a `TASTY`-attribute check on the loaded class, plus the substitution-not-prepend negative control via `overrideRuntimeClasspathAttribute`.
- Open for 23-02+: the real-Kotlin-stdlib-on-classpath transform-cost question (scope-boundary note above).

---
*Phase: 23-gradle-artifact-transform-delivery-caching*
*Completed: 2026-09-06*

## Self-Check: PASSED

- All 4 created source/test files exist on disk; `23-01-SUMMARY.md` exists.
- Commits `8dc3761` (Task 1) and `6238b2f` (Task 2 + deviation fixes) present in `git log`.
- `.planning/REQUIREMENTS.md` untouched (`requirements: []` — DELIVER-01/02/03 tick only in 23-05).
- `git status --porcelain` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` — EMPTY.
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformSanityProbeTest*"` — GREEN.
- `./gradlew :kettle-gradle-plugin:test :kettle-consumer:test` — GREEN (all prior tests unregressed).
