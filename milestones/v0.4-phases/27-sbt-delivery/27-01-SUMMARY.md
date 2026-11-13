---
phase: 27-sbt-delivery
plan: 01
subsystem: infra
tags: [sbt, autoplugin, ivy, cross-version, publishing, classpath-isolation, kettle-consumer-support]

# Dependency graph
requires:
  - phase: 25-shared-consumer-support-extraction
    provides: "dev.kettle:kettle-consumer-support (KotlinJarClassifier, DerivedJarCache) as a published, tool-agnostic Maven coordinate"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock
    provides: "26-SPIKE-VERDICT.md: hidden config(kettle-tool).hide + Fork.java isolation PASS; LOCKED sbt 1.x (1.10.7 / scala 2.12.20); measured _2.12_1.0 cross-suffix; ExternalLauncher/SbtScratchProject harness"
provides:
  - "kettle-sbt-plugin/ -- a real sbt-native module (build.sbt + project/build.properties pinned sbt.version=1.10.7 + minimal real AutoPlugin), OUTSIDE settings.gradle.kts's include(...) list"
  - "KettlePlugin: trigger=allRequirements, hidden KettleTool Ivy config, injected resolver (resolvers ++=), kettleToolClasspath/kettleToolRepo/kettleCacheRoot keys, NO substitution logic yet"
  - "SbtPluginFixture.publishOnce() -- runs a real `sbt publish` against the REAL module dir; writeConsumer()/publishedPomOrIvy() reused by every later Phase 27 test"
  - "ExternalLauncher.recordDeliveryEvidence + runSbt(extraEnv=...) extensions"
  - "MEASURED: 27-RESEARCH Open Question 1 CONFIRMED; 27-RESEARCH Pitfall A CLOSED"
affects: [27-02, 27-03, 27-04, 27-05, sbt-substitution, sbt-cache-wiring, sbt-arrow-validation]

# Tech tracking
tech-stack:
  added: ["sbt 1.10.7 (native module build, not via Gradle)", "sbt AutoPlugin / Ivy hidden Configuration / Classpaths.managedJars"]
  patterns:
    - "sbt-native module outside the Gradle build: own build.sbt + project/build.properties, built/published only via the real sbt launcher"
    - "kettle-consumer carried as a ModuleID VALUE inside a Setting scoped to a hidden config -- never a compile dependency of the plugin artifact (String main-class name, zero dev.kettle.consumer.* imports)"
    - "kettle-consumer-support IS a real compile dependency (in-process classifier/cache calls); its only transitive kotlin-stdlib is not on SBT-03's denylist"
    - "two-phase test topology: SbtPluginFixture.publishOnce() publishes the REAL module, then a scratch consumer addSbtPlugins the resulting artifact"
    - "per-run test isolation (cache dir) supplied as ENV (KETTLE_CACHE_DIR), never a build setting -- keeps the consumer's build.sbt Kettle-line-free"

key-files:
  created:
    - kettle-sbt-plugin/build.sbt
    - kettle-sbt-plugin/project/build.properties
    - kettle-sbt-plugin/project/plugins.sbt
    - kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginPurityTest.kt
    - .planning/phases/27-sbt-delivery/evidence/27-01-plugin-own-classpath.txt
    - .planning/phases/27-sbt-delivery/evidence/27-01-resolver-injection.txt
  modified:
    - .gitignore
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt

key-decisions:
  - "Published descriptor is Maven-POM (publishMavenStyle := true honoured): build/kettle-test-repo/dev/kettle/kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-plugin-0.1.0-SNAPSHOT.pom -- POM declares scala-library(provided), sbt(provided), kettle-consumer-support(compile) and NOTHING else"
  - "27-RESEARCH Open Question 1 CONFIRMED by measurement: the published plugin's own Compile/dependencyClasspath (86 entries) carries kettle-consumer-support and ZERO kettle-consumer/asm/kotlin-metadata/engine-module entries -- SBT-03's isolation is met by construction, not by extra ceremony"
  - "27-RESEARCH Pitfall A CLOSED: a from-scratch consumer with NO Kettle line in its own build.sbt resolves the hidden kettle-tool config (asm-9.10.1 + kotlin-metadata-jvm-2.4.0 + kettle-consumer + transitives) via the plugin's injected resolver; injected URL = file:/<repo>/kettle-sbt-plugin/../build/kettle-test-repo/"
  - "build.sbt's kettleRepoDir made a settingKey[File] rather than the plan's `lazy val kettleRepoDir: File = ... .value` (which does not compile -- .value is macro-only)"
  - "Phase 26 evidence files regenerated cosmetically by the full-spike-suite verification run were reverted (git checkout) -- 26-SPIKE-VERDICT.md citations kept byte-verbatim, same precedent as 26-04-SUMMARY"

patterns-established:
  - "SbtPluginFixture: the canonical publish-the-real-module-then-drive-a-scratch-consumer harness for all of Phase 27"
  - "Delivery evidence lives under .planning/phases/27-sbt-delivery/evidence/ via ExternalLauncher.recordDeliveryEvidence -- Phase 26's kettle.spikeEvidence.dir is never touched"

requirements-completed: []

# Metrics
duration: 45min
completed: 2026-09-07
---

# Phase 27 Plan 01: kettle-sbt-plugin Module + Plugin's-Own-Classpath Measurement Summary

**A real `kettle-sbt-plugin` sbt-native module (sbt 1.10.7, hidden `config("kettle-tool").hide` + injected resolver, no substitution logic yet) that publishes for real as `kettle-sbt-plugin_2.12_1.0` and is MEASURED to keep `kettle-consumer`/ASM/`kotlin-metadata-jvm` off its own classpath (27-RESEARCH Open Question 1 CONFIRMED) while a bare `addSbtPlugin` consumer still resolves the hidden tool config (Pitfall A CLOSED).**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-09-07T11:29Z
- **Completed:** 2026-09-07T12:14Z
- **Tasks:** 3
- **Files created:** 8 · **Files modified:** 3

## Accomplishments

- **`kettle-sbt-plugin/` module created** outside the Gradle build: `project/build.properties` pinned `sbt.version=1.10.7` (NOT sbt's own `SbtPlugin` convention default 1.5.8), empty `project/plugins.sbt`, `build.sbt` (`sbtPlugin := true`, `publishMavenStyle := true`, `kettle-consumer-support` the only Kettle compile dep, generated `KettleBuildInfo.scala`), and a minimal-but-real `KettlePlugin` `AutoPlugin` — compiles clean under the real `sbt` launcher.
- **`kettle-consumer` carried only as `ModuleID` setting-data** scoped to the hidden `KettleTool` config; the `ConsumerMain` main-class is a plain `String`; zero `dev.kettle.consumer.*`/`mapper`/`tasty`/`asm`/`kotlin.metadata` imports (27-RESEARCH Pitfall B held by construction).
- **Harness extended, not replaced:** `ExternalLauncher` gained `DELIVERY_EVIDENCE_DIR_PROPERTY` + `recordDeliveryEvidence` (Phase 26's `spikeEvidence.dir` untouched) and a `runSbt(extraEnv=...)` param; new `SbtPluginFixture.publishOnce()` runs a real `sbt publish` against the REAL `kettle-sbt-plugin/` directory.
- **27-RESEARCH Open Question 1 CONFIRMED (measured, not assumed):** published Maven-POM declares only `scala-library`/`sbt` (provided) + `kettle-consumer-support` (compile); the plugin's own `Compile / dependencyClasspath` = 86 entries with `kettle-consumer-support` present and 0 `TOOL_LEAK_DENYLIST` hits.
- **27-RESEARCH Pitfall A CLOSED (measured):** a from-scratch consumer (`build.sbt` has zero Kettle lines; `project/plugins.sbt` = one `resolvers +=` + one `addSbtPlugin`) resolved the hidden `kettle-tool` config to a classpath containing `asm-9.10.1`, `asm-tree-9.10.1`, `kotlin-metadata-jvm-2.4.0`, `kettle-consumer` + all engine transitives + `tasty-core_3`.
- **Full spike suite green:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` → 15/15 PASSED (13 Phase-26 probes + 2 new `SbtPluginPurityTest`), `BUILD SUCCESSFUL in 14m 35s`.

## Task Commits

1. **Task 1: Create the kettle-sbt-plugin module (build files + minimal real AutoPlugin)** — `99c4bdd` (feat)
2. **Task 2: Harness capability — publish the REAL module, and measure the plugin's own classpath** — `b030d26` (test)
3. **Task 3: Resolver injection — a bare addSbtPlugin consumer resolves the hidden tool config** — `55e3533` (test)

**Plan metadata:** _(this commit)_ `docs(27-01)`

## Files Created/Modified

- `kettle-sbt-plugin/build.sbt` — sbt-native plugin build: `sbtPlugin := true`, `publishMavenStyle := true`, `publishTo`/`resolvers` → `build/kettle-test-repo`, `libraryDependencies += "dev.kettle" % "kettle-consumer-support" % kettleVersion`, `sourceGenerators` → `KettleBuildInfo.scala`.
- `kettle-sbt-plugin/project/build.properties` — `sbt.version=1.10.7` (single line).
- `kettle-sbt-plugin/project/plugins.sbt` — empty (zero meta-plugin deps).
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` — `AutoPlugin`, `trigger = allRequirements`, `KettleTool = config("kettle-tool").hide`, `resolvers ++=` injection, `kettleToolClasspath := Classpaths.managedJars(KettleTool, ...)`, `libraryDependencies += "dev.kettle" % "kettle-consumer" % ... % KettleTool.name`. No substitution logic (27-02's job).
- `.gitignore` — scoped `kettle-sbt-plugin/target/`, `kettle-sbt-plugin/project/target/`, `kettle-sbt-plugin/project/project/` (no bare `target/`).
- `kettle-gradle-plugin/build.gradle.kts` — `tasks.test`: `kettle.sbtPluginDir`, `kettle.deliveryEvidence.dir` system props; `inputs.dir(kettle-sbt-plugin/src)` + `inputs.file(kettle-sbt-plugin/build.sbt)`.
- `kettle-gradle-plugin/src/test/.../spike/ExternalLauncher.kt` — `DELIVERY_EVIDENCE_DIR_PROPERTY` + `recordDeliveryEvidence`; `runSbt` trailing `extraEnv: Map<String,String> = emptyMap()` applied after the existing env scrubbing.
- `kettle-gradle-plugin/src/test/.../spike/SbtPluginFixture.kt` — `publishOnce()` (`@Synchronized`, `@Volatile published`, always publishes on first call, persistent isolation under `build/kettle-sbt-isolation`), `publishedPomOrIvy()` (Maven glob + Ivy fallback), `writeConsumer()`.
- `kettle-gradle-plugin/src/test/.../spike/SbtPluginPurityTest.kt` — 2 `@Test`s: published-descriptor + plugin-own-classpath purity (measures Open Question 1); bare-`addSbtPlugin` resolver injection (closes Pitfall A).
- `.planning/phases/27-sbt-delivery/evidence/27-01-plugin-own-classpath.txt` — full POM + 86-entry classpath dump + `CONFIRMED` verdict line.
- `.planning/phases/27-sbt-delivery/evidence/27-01-resolver-injection.txt` — injected resolver URL, verbatim consumer `build.sbt`/`plugins.sbt`, full `show kettleToolClasspath` output + `CLOSED` verdict line.

## Decisions Made

- **Published descriptor format & coordinate (for 27-05's gate evidence):** Maven-POM (not Ivy-XML). Exact published coordinate `dev.kettle:kettle-sbt-plugin_2.12_1.0:0.1.0-SNAPSHOT`; POM at `build/kettle-test-repo/dev/kettle/kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-plugin-0.1.0-SNAPSHOT.pom` (POM `artifactId` = `kettle-sbt-plugin`, directory cross-suffixed). Jars published under both `kettle-sbt-plugin-0.1.0-SNAPSHOT.jar` and `kettle-sbt-plugin_2.12_1.0-0.1.0-SNAPSHOT.jar` (+ sources/javadoc).
- **27-RESEARCH Open Question 1: CONFIRMED.** POM deps = `scala-library`(provided), `sbt`(provided), `kettle-consumer-support`(compile). Plugin's own `Compile / dependencyClasspath` (86 entries): `kettle-consumer-support` present, 0 hits for `asm-` / `kotlin-metadata` / `kettle-consumer`(≠`-support`) / `kettle-metadata-frontend` / `kettle-tasty-emitter` / `kettle-mapper` / `kettle-model` / `tasty-core`.
- **27-RESEARCH Pitfall A: CLOSED.** Injected resolver URL (verbatim from `show kettleToolRepo`): `file:/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-sbt-plugin/../build/kettle-test-repo/`. No `KETTLE_TOOL_REPO` / `kettle.tool.repo` override in effect — this is `KettleBuildInfo.defaultToolRepo`. The hidden scope genuinely resolved (`asm`, `kotlin-metadata-jvm`, `kettle-consumer` + transitives all listed).
- **Real wall-clock cost of one `sbt publish` of the module (for later plans' budgeting):** the full `SbtPluginPurityTest` run (Gradle up-to-date-check + republish of all kettle modules + `publishOnce` [`sbt publish`] + one cold-isolation `sbt export`/`sbt show`) finished in `BUILD SUCCESSFUL in ~1m 55s` on a warm-network machine; individual `sbt` invocations inside it reported `Total time: 8–11 s` once sbt/Scala 2.12 were fetched. Budget ~1–2 min per `publishOnce`, plus first-ever cold isolation bootstrap (~a few min) which then stays warm under `build/kettle-sbt-isolation`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `build.sbt`'s `kettleRepoDir` could not be a `lazy val` using `.value`**
- **Found during:** Task 1 (module creation)
- **Issue:** The plan's literal block was `lazy val kettleRepoDir: File = sys.props.get("kettle.repo.dir").map(file).getOrElse((ThisBuild / baseDirectory).value / ".." / "build" / "kettle-test-repo")`. `(ThisBuild / baseDirectory).value` is a macro that can only appear inside a setting/task initializer (`:=`, `+=`, `Def.task`, `Def.setting`), never in a plain top-level `lazy val` — this does not compile.
- **Fix:** Declared `lazy val kettleRepoDir: SettingKey[File] = settingKey[File](...)` + `kettleRepoDir := sys.props.get("kettle.repo.dir").map(file).getOrElse((ThisBuild / baseDirectory).value / ".." / "build" / "kettle-test-repo")`, then read `kettleRepoDir.value` inside `resolvers +=`, `publishTo :=`, and the `sourceGenerators` task. Behaviour identical to the plan's intent; `-Dkettle.repo.dir` override preserved.
- **Files modified:** `kettle-sbt-plugin/build.sbt`
- **Verification:** `sbt -batch compile` → `[success]`; generated `KettleBuildInfo.scala` contains the expected `kettleVersion`/`defaultToolRepo` values; `sbt publish` produced the expected Maven layout.
- **Committed in:** `99c4bdd`
- **Triggering sbt behaviour:** standard sbt macro error — *"`value` can only be used within a task or setting macro, such as `:=`, `+=`, `++=`, `Def.task`, or `Def.setting`"* (avoided by writing the settingKey form directly rather than committing the known-broken shape first).

**2. [Rule 1 - Bug] Acceptance grep required 0 occurrences of the literal `externalResolvers` in `KettlePlugin.scala`**
- **Found during:** Task 1 (acceptance criteria)
- **Issue:** The plan's own comment text for the `resolvers ++=` block read `... `externalResolvers :=` would REPLACE ...`, but the acceptance criterion is `grep -c 'externalResolvers' ... prints 0`.
- **Fix:** Reworded the comment to `a `:=` on the full-resolver key would REPLACE it` — no code change, still conveys 27-RESEARCH Pitfall A.
- **Files modified:** `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala`
- **Verification:** `grep -c 'externalResolvers'` → `0`; `grep -q 'resolvers ++='` → match; `sbt compile` → `[success]`.
- **Committed in:** `99c4bdd`

**3. [Rule 3 - Blocking] Task 3 step-5 "build.sbt contains no case-insensitive `kettle` substring" is impossible as literally worded**
- **Found during:** Task 3 (resolver-injection test)
- **Issue:** The plan mandates `buildSbtBody` include `libraryDependencies += "com.example" % "kettle-dataenum-fixture" % "1.0"` (the fixture coordinate is fixed by `SbtScratchProject.FIXTURE_NAME = "kettle-dataenum-fixture"`), which itself contains the substring `kettle`. A blanket "no `kettle` substring" assertion would fail on the plan's own required content.
- **Fix:** Asserted instead that (a) the ONLY case-insensitive `kettle` line in the consumer's `build.sbt` is exactly the plain-Kotlin fixture dependency line, AND (b) no Kettle-*plugin*-setting token (`kettletool`, `kettlecache`, `kettleplugin`, `kettle-tool`, `kettle-consumer`, `kettle-sbt-plugin`, `addsbtplugin`) appears anywhere in it. This measures SBT-01's actual bar ("no other Kettle-specific *setting*") on the artifact.
- **Files modified:** `kettle-gradle-plugin/src/test/.../spike/SbtPluginPurityTest.kt`
- **Verification:** `SbtPluginPurityTest` test #2 PASSED; `grep -c '@Test'` → `2`.
- **Committed in:** `55e3533`

---

**Total deviations:** 3 auto-fixed (2 blocking, 1 bug). **No architectural changes.** No research assumption was refuted — both Open Question 1 (CONFIRMED) and Pitfall A (CLOSED) went the way 27-RESEARCH predicted, so no later-plan SBT-03 redesign is triggered.
**Impact on plan:** `build.sbt` and `KettlePlugin.scala` differ from the plan's literal text only in (1) the `kettleRepoDir` settingKey form and (2) one comment word — both are transparently equivalent to the plan's intent and are safe starting points for 27-02/03/04.

## Issues Encountered

- **Phase 26 evidence files rewritten by the mandatory full-spike-suite verification run.** Running `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` re-runs every Phase-26 probe, each of which calls `ExternalLauncher.recordEvidence(...)` → overwrites files under `kettle.spikeEvidence.dir`. The regenerated content is cosmetic-only (fresh marker-jar SHA-256s, temp paths, snapshot timestamps; all outcome/verdict lines identical) — the same behaviour 26-04-SUMMARY documented. Reverted with `git checkout -- .planning/phases/26-.../evidence/` so `26-SPIKE-VERDICT.md`'s verbatim citations stay byte-exact.

## Frozen Boundary

`git status --porcelain` for `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer` / `kettle-consumer-support` `src/main` **plus** `kettle-gradle-plugin/src/main`: **EMPTY** after every task and at plan end. `.planning/REQUIREMENTS.md`: **untouched** (this plan carries `requirements: []`). `grep -c 'kettle-sbt-plugin' settings.gradle.kts`: **0**.

## Next Phase Readiness

- **27-02 (substitution logic)** builds directly on `KettlePlugin.projectSettings` and `SbtPluginFixture` — both are the intended starting points; `kettleToolClasspath`/`kettleCacheRoot`/`kettleToolRepo` keys and the hidden `KettleTool` config are already wired and measured working end-to-end from a real `addSbtPlugin` consumer.
- **No blocker surfaced.** The one genuinely new architectural surface 27-RESEARCH flagged (the plugin's own classpath under a real publish-then-`addSbtPlugin`) is now measured CONFIRMED — later plans do not need a different SBT-03 design.
- `DerivedJarCache.defaultCacheRoot()` is currently duplicated inline in `KettlePlugin.scala` (`~/.kettle/consumer-cache`) rather than called from `kettle-consumer-support` — deliberate, so this plan's plugin compiles before 27-02 wires the support call; 27-02 may switch it.

## Self-Check: PASSED

- All 8 claimed created files exist on disk.
- All 3 task commits (`99c4bdd`, `b030d26`, `55e3533`) present in `git log`.
- Both evidence files carry their verbatim verdict lines (`CONFIRMED` / `CLOSED`).
- Full spike suite 15/15 green; frozen 7-path boundary byte-unchanged; `REQUIREMENTS.md` untouched.

---
*Phase: 27-sbt-delivery*
*Completed: 2026-09-07*
