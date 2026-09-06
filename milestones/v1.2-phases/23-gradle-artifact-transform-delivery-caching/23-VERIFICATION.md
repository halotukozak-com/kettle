---
phase: 23-gradle-artifact-transform-delivery-caching
verified: 2026-09-06T00:00:00Z
status: passed
score: 5/5 must-haves verified (DELIVER-01, DELIVER-02, DELIVER-03, ROADMAP criterion 4, production-code boundary)
verdict: PASS
re_verification:
  previous_status: none
  note: initial verification
concerns:
  - id: C1
    severity: minor
    summary: >-
      DELIVER-02 ROADMAP criterion-2's "a dependency-version bump invalidates exactly the right
      targets under Zinc/Bloop incremental compilation" is proven only at transform-cache-invalidation
      granularity, never at Zinc per-file granularity. Consciously descoped and documented in
      23-GATE-EVIDENCE.md + every 23-0N-SUMMARY. The narrower REQUIREMENTS.md DELIVER-02 text
      ("incremental compilation treats the derived jar as a stable binary dependency") IS satisfied.
  - id: C2
    severity: minor
    summary: >-
      No dedicated Kettle-version-bump cache-miss test — the version is pinned at 0.1.0-SNAPSHOT so a
      real bump cannot be exercised in-repo. Mitigated: params.kettleVersion IS wired as @get:Input on
      KettleDerivedJarTransform.Parameters, and the scalaVersion-bump test (marker >= 1 on the second
      build, isolated user home) proves @Input parameters genuinely participate in Gradle's transform
      cache key.
  - id: C3
    severity: minor
    summary: >-
      Criterion 4's "with the original Kotlin jar also transitively present, the derived jar wins" is
      proven via the "exactly one *-kettle-derived.jar / exactly one fixture artifact" count assertion
      (a prepend would leave two entries) rather than an explicit transitive-diamond fixture. The
      substitution negative control reverts only runtimeClasspath, not compileClasspath. Same
      precedent as Phase 21's SubstitutionControlTest — acceptable.
  - id: C4
    severity: informational
    summary: >-
      The real-kotlin-stdlib-on-a-consumer-classpath transform path is still not exercised — the
      acceptance/caching fixture's only implementation dependency is the plain fixture jar itself.
      The transform's @Metadata-marker scan makes non-Kotlin jars (scala3-library, plain-Java
      transitives) proven no-ops, but a real kotlin-stdlib would be sent to ConsumerMain. First
      measured in Phase 24 (Arrow-as-plain-jars). Explicitly carried forward in 23-01-SUMMARY.
human_verification: []
---

# Phase 23: Gradle Artifact-Transform Delivery + Caching — Verification Report

**Phase Goal:** A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin
dependencies are automatically substituted with derived jars before `scalac` runs — generated once per
`(jar content hash, Kettle version, Scala 3 version)` and cached — while the headless `kettle-consumer`
pipeline stays independently testable so pipeline bugs and delivery bugs remain separable.

**Verified:** 2026-09-06
**Status:** passed
**Verdict:** PASS (4 minor/informational concerns, none blocking)
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | --- | --- | --- |
| 1 | DELIVER-01 — one plugin + a normal dependency, no manual step, delivered by a genuine Gradle artifact transform (not a scalac plugin), `scalac` typechecks + real JVM executes | ✓ VERIFIED | `KettleConsumerSampleProject` generated build script is `plugins { scala; id("dev.kettle.consumer") }` + `dependencies { implementation("com.example:kettle-dataenum-fixture:1.0") }` — no manual Kettle call. `KettleDerivedJarTransform : TransformAction`, registered via `dependencies.registerTransform` keyed on a `dev.kettle.derived` custom `Attribute<Boolean>`; invokes `dev.kettle.consumer.ConsumerMain` out of process via `@Inject ExecOperations.javaexec`. No `Xplugin`/`KotlinCompilerPluginSupportPlugin`/`scalac` reference in the plugin or transform source. **Live re-run 2026-09-06: `ConsumerTransformAcceptanceTest` PASSED on `-PscalaTestVersion=3.8.4` (`BUILD SUCCESSFUL in 44s`)** — `:compileScala` `SUCCESS` in the nested build, `ScalaOracle.invokeObjectMethod` loads the compiled Scala `object` in a fresh `URLClassLoader` and reflectively invokes `run()` → returns `8` (genuine JVM execution, not `.compile().success`). |
| 2 | DELIVER-02 — derived jar generated once per `(jar hash, Kettle version, Scala version)`, cached; second build a no-op; content-hash bump + Scala-version-param bump both re-run | ✓ VERIFIED | `@CacheableTransform`; `@InputArtifact @PathSensitive(NONE)`; `Parameters` carries `@get:Input kettleVersion`, `@get:Input scalaVersion`, `@get:Classpath toolClasspath`. Cache key is Gradle's own transform-output cache `(input content hash + normalized @Input params)` — no hand-rolled cache. `ConsumerTransformCachingTest`, 4 methods, each an isolated `withTestKitDir` Gradle user home: second consecutive build → `:compileScala` `UP_TO_DATE`, `"Kettle: derived"` marker count **0**; unrelated-source touch → marker **0**; dependency-jar content-hash bump (one extra zip entry) → marker **≥ 1**; `scalaVersion` `@Input` bump on the byte-identical jar → marker **≥ 1**. Marker is `ConsumerMain`'s own genuine `println("Kettle: derived …")`. See concern C1 (Zinc granularity) and C2 (no Kettle-version-bump test). |
| 3 | DELIVER-03 — the consumer pipeline runs headless, independent of the Gradle plugin | ✓ VERIFIED | `grep -rn "org.gradle" kettle-consumer/src/main/` → none; `ConsumerMain` / `DerivedJarAssembler` import only `java.nio` + `kettle-*` modules. New `checkConsumerPurity` task in `kettle-consumer/build.gradle.kts`, wired into `check`, four-classpath (compile/runtime/testCompile/testRuntime) artifact-filename scan against `["gradle-api-", "gradle-test-kit-", "gradle-installation-beacon-", "gradle-core-api-", "gradle-base-services-"]` — first three measured-real against Gradle 9.6.1 API jar filenames (23-04 `--init-script` probe on `:kettle-gradle-plugin`), so the gate genuinely can fire. The plan's proposed never-firing `"org.gradle"` substring was correctly dropped. The transform action (in `kettle-gradle-plugin`) shells out to `ConsumerMain` as a plain `main()` — pipeline and delivery stay in separate failure domains. |
| 4 | ROADMAP criterion 4 — both `compileClasspath` and `runtimeClasspath` substituted, each with its own registration; derived jar wins by attribute-driven substitution, not prepend; loaded class carries `TASTY` | ✓ VERIFIED | Plugin: `listOf("compileClasspath", "runtimeClasspath").forEach { config.attributes { attribute(kettleDerived, true) } }` inside `plugins.withId("scala")` — each `Configuration` explicitly requested (23-RESEARCH Q4: one does not inherit from the other). `runtimeClasspath` proven by `ConsumerTransformAcceptanceTest` (exactly one `*-kettle-derived.jar`, `Money.class` bytes contain `"TASTY"`, executes to `8`); `compileClasspath` proven by `ConsumerTransformSanityProbeTest` (exactly one `*-kettle-derived.jar`, has `.tasty` entry). Negative control `ConsumerTransformSubstitutionControlTest`: re-requesting `dev.kettle.derived=false` on `runtimeClasspath` after `apply()` reverts resolution to the exact original `kettle-dataenum-fixture-1.0.jar` — substitution is genuinely attribute-driven, not a prepend or always-on hack. See concern C3. |
| 5 | Production-code boundary — `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` byte-unchanged this phase (NO pre-blessed exception) | ✓ VERIFIED | `git diff --stat 213833d^..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-consumer/src/main` → **completely empty** (verified live). Phase-base commit `213833d` ("docs(23): phase context…"). All new production code: `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` + `consumer/KettleDerivedJarTransform.kt`, plus `build.gradle.kts` edits (root `publishableModules` += `kettle-consumer`, `kettle-metadata-frontend`; `kettle-gradle-plugin` `gradlePlugin` entry + `kettleTestRepoPublishTasks`; `kettle-consumer` `checkConsumerPurity`). Working tree clean; all 9 task commits present. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
| --- | --- | --- | --- |
| `kettle-gradle-plugin/.../KettleConsumerGradlePlugin.kt` | `dev.kettle.consumer` plain `Plugin<Project>`, custom attribute, `registerTransform`, both classpaths | ✓ VERIFIED | 100 lines; registers `Attribute.of("dev.kettle.derived", Boolean)`, default `false` on `jar` artifactType, `registerTransform`, requests `true` on both `compileClasspath`+`runtimeClasspath` behind `plugins.withId("scala")`; reads own `KETTLE_VERSION` from resource (never references `KettleGradlePlugin`). |
| `kettle-gradle-plugin/.../consumer/KettleDerivedJarTransform.kt` | `@CacheableTransform` `TransformAction`, out-of-process `ConsumerMain`, `@Input` version params, `@Metadata` pass-through | ✓ VERIFIED | 124 lines; `@Input kettleVersion`/`scalaVersion`, `@Classpath toolClasspath`, `@InputArtifact @PathSensitive(NONE)`, `@Inject ExecOperations.javaexec`, `ExecException` propagates on non-zero exit; non-Kotlin jars passed through via `outputs.file(input)` after a `kotlin/Metadata` constant-pool scan. |
| `kettle-consumer/build.gradle.kts` `checkConsumerPurity` | permanent `org.gradle`-free gate wired into `check` | ✓ VERIFIED | Present, wired via `tasks.named("check") { dependsOn(checkConsumerPurity) }`; denylist keyed on measured-real Gradle 9.6.1 jar names. |
| root `build.gradle.kts` `publishableModules` | `kettle-consumer` + `kettle-metadata-frontend` added | ✓ VERIFIED | Both present with load-bearing comments (transform tool classpath resolves `kettle-consumer` by coordinate; `kettle-metadata-frontend` is a transitive POM dependency). |
| `kettle-gradle-plugin/build.gradle.kts` | `dev.kettle.consumer` gradlePlugin id + `:kettle-consumer` in publish tasks | ✓ VERIFIED | `create("kettleConsumer") { id = "dev.kettle.consumer" }`; `:kettle-consumer` in `kettleTestRepoPublishTasks`. |
| `ConsumerTransformAcceptanceTest` | real nested build, compile + JVM execute + TASTY, both legs | ✓ VERIFIED | Live re-run PASSED on 3.8.4; gate evidence records both legs (3.3.8 `43s`, 3.8.4 `24s`). |
| `ConsumerTransformCachingTest` | 4 isolated-user-home caching proofs | ✓ VERIFIED | File present, 4 `@Test`, `withTestKitDir`, marker-count assertions. Gate evidence: `BUILD SUCCESSFUL in 5m 33s`, all 4 green; green on both legs in the phase gate. |
| `ConsumerTransformSubstitutionControlTest` | attribute-revert negative control | ✓ VERIFIED | File present; asserts revert to exact original jar name. |
| `ConsumerTransformVerificationTest` | dependency-verification regression guard | ✓ VERIFIED | File present; `verify-metadata=true`, negative-lookahead trust rule, one pinned sha256, asserts no `kettle-derived` entry; `compileScala` `SUCCESS`. |
| `ConsumerTransformSanityProbeTest` | combined scala-plugin + transform compile-together | ✓ VERIFIED | File present; asserts one `*-kettle-derived.jar` with a `.tasty` entry on `compileClasspath`. |
| `KettleConsumerSampleProject` fixture | plain-kotlinc dep, no hidden Kettle step | ✓ VERIFIED | Generated build script confirmed: only `implementation("com.example:kettle-dataenum-fixture:1.0")`; the fixture jar is the `dataEnumSealedFixture` source set (`org.jetbrains.kotlin.jvm` only, dep `kotlin("stdlib")`, no `dev.kettle` plugin), proven un-Kettled by the permanent `DataEnumSealedFixtureHygieneTest` (asserts no `TASTY`, no `dev/kettle` in any class byte). |

### Key Link Verification

| From | To | Via | Status | Details |
| --- | --- | --- | --- | --- |
| `KettleConsumerGradlePlugin` | `KettleDerivedJarTransform` | `dependencies.registerTransform(KettleDerivedJarTransform::class.java)` with `from(derived=false)` → `to(derived=true)` | WIRED | artifactType held constant (`jar`→`jar`), never a same-value self-transform (23-RESEARCH Q1). |
| plugin | `compileClasspath` + `runtimeClasspath` | `configurations.named(name) { attributes.attribute(kettleDerived, true) }` for both | WIRED | each independently registered; behind `plugins.withId("scala")` so inert in a non-Scala project. |
| `KettleDerivedJarTransform.transform()` | `dev.kettle.consumer.ConsumerMain` | `execOperations.javaexec { classpath(toolClasspath); mainClass = "dev.kettle.consumer.ConsumerMain"; args = [in, out] + depRoots }` | WIRED | out of process; `toolClasspath` = `detachedConfiguration("dev.kettle:kettle-consumer:$KETTLE_VERSION")`; tasty-core / kotlin-metadata-jvm / ASM kept off the buildscript classpath. |
| transform tool classpath | build-local test repo | `kettleTestRepoPublishTasks` += `:kettle-consumer`; root `publishableModules` += `kettle-consumer`, `kettle-metadata-frontend` | WIRED | `:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` ran in the live test (observed in output). |
| `ConsumerMain` | caching test signal | `println("Kettle: derived …")` → `BuildResult.output` via `forwardOutput()` | WIRED | genuine side-effecting marker, one line per real derivation; count drops to 0 on a cache hit. |
| `check` | `checkConsumerPurity` | `tasks.named("check") { dependsOn(checkConsumerPurity) }` | WIRED | runs in the both-legs phase gate per 23-GATE-EVIDENCE. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| --- | --- | --- | --- | --- |
| DELIVER-01 | 23-05 (tick); 23-02 (proof) | One plugin + normal deps auto-substituted before `scalac`, via a Gradle artifact transform not a compiler plugin | ✓ SATISFIED | `ConsumerTransformAcceptanceTest` (live re-run PASSED 3.8.4); artifact-transform mechanism confirmed in source; fixture jar proven plain-kotlinc. |
| DELIVER-02 | 23-05 (tick); 23-03 (proof) | Derived jar generated once per `(jar hash, Kettle ver, Scala ver)` and cached; unchanged dep does not regenerate | ✓ SATISFIED (REQUIREMENTS.md text); ROADMAP criterion-2 Zinc-granularity clause descoped-and-documented (C1) | `ConsumerTransformCachingTest` 4 methods; `@Input` version params confirmed in `Parameters`. |
| DELIVER-03 | 23-05 (tick); 23-04 (proof) | Consumer pipeline headless — plain entry point + `ConsumerJarOracle`, independent of the Gradle plugin | ✓ SATISFIED | `checkConsumerPurity` gate + `grep` clean; `ConsumerMain` + `ConsumerJarOracle` both present in headless modules; `kettle-consumer/src/main` byte-unchanged. |
| (ROADMAP criterion 4, no own ID) | 23-02 | Both classpaths substituted; derived wins by substitution not prepend; loaded class carries `TASTY` | ✓ SATISFIED (see C3) | acceptance test + sanity probe + substitution negative control. |

REQUIREMENTS.md marks DELIVER-01/02/03 **Validated** with prose + traceability rows; coverage math
internally consistent (19 Validated / 3 Pending — CPARITY-06, CVALID-01/02 all Phase 24 — sum 22). No
orphaned requirements: 23-CONTEXT and ROADMAP both map exactly DELIVER-01/02/03 to this phase, and
23-01..23-04 all carry `requirements: []` with the single tick in 23-05.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| --- | --- | --- | --- | --- |
| `KettleDerivedJarTransform.kt` | 81 | `outputs.file(input)` (no-op return) for non-Kotlin jars | ℹ️ Info | Intentional and correct — CONTEXT.md's locked "no-op silently on any jar with no `@Metadata`"; delivery is by substitution so the un-transformed variant must be the original bytes. Gradle's documented no-op-transform result. |
| `ConsumerMain.kt` | 25 | `println` in a production `main()` | ℹ️ Info | Deliberate — the headless entry point's contract; the caching test consumes it as the transform-run signal. |

No `TODO`/`FIXME`/`PLACEHOLDER`/stub-return anti-patterns in the phase's new production code.

### Human Verification Required

None — every phase behaviour has automated verification (purity gate + rung-3 nested-`GradleRunner`
acceptance with real JVM execution). The both-legs full gate (`./gradlew build --continue` on 3.3.8
then 3.8.4, `1415 tests / 0 / 0`) is recorded in 23-GATE-EVIDENCE.md; a single targeted re-run
(`ConsumerTransformAcceptanceTest` on 3.8.4) was performed live during this verification and PASSED.

### Gaps Summary

No gaps. All five must-haves are verified against the actual codebase, with one live re-run
confirming the load-bearing DELIVER-01 / criterion-4 acceptance path still passes today. The four
recorded concerns are minor or informational:

- **C1** — DELIVER-02's ROADMAP criterion-2 Zinc/Bloop per-file-granularity clause was consciously
  measured only at transform-cache-invalidation granularity; the narrower REQUIREMENTS.md DELIVER-02
  wording is fully satisfied, and the reduction is documented in the gate evidence and every summary.
- **C2** — no Kettle-version-bump cache-miss test (version pinned in-repo); mitigated by `kettleVersion`
  being a real `@get:Input` and the scalaVersion-bump test proving `@Input` params drive the cache key.
- **C3** — criterion 4's transitive-original-present clause is proven by an entry-count assertion
  rather than a diamond fixture; the negative control reverts only `runtimeClasspath`. Matches the
  Phase 21 precedent.
- **C4** — a real `kotlin-stdlib` on a consumer classpath is still not exercised by this phase's
  fixture; first measured in Phase 24 (Arrow). Explicitly carried forward.

The production-code boundary is clean — the first v1.2 phase since Phase 19 with zero frozen-module
`src/main` changes and no pre-blessed exception.

---

_Verified: 2026-09-06_
_Verifier: Claude (gsd-verifier)_
