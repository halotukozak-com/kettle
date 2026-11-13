---
phase: 132-sweep-wave1-reflection-suspend-cluster
plan: 01
subsystem: testing
tags: [community-build, ktor, ktor-server-core-jvm, ktor-server-test-host-jvm, derived-jar, scala3-consumer]

requires:
  - phase: 131-foundation-candidate-lock-harness
    provides: ktorServerCoreProbe / ktorServerTestHostProbe resolvable probes and their kettle.*.files system properties
provides:
  - ktorGlueFixture source set + jar + -Dkettle.ktorGlueFixture.jar wiring in kettle-testkit/build.gradle.kts
  - KtorServerCoreRealLibraryConsumerProofTest (real derive + direct TASTY-surface call + in-process routing round trip)
affects: [132-02, 132-03, 132-04, 132-05, docs/FEATURE_PARITY.md community-build rows]

tech-stack:
  added: []
  patterns:
    - "Never-derived plain-kotlinc glue fixture carries a nested suspend driver (testApplication + suspend handler) so the Scala call site is a plain static method"
    - "Direct calls into a derived jar's top-level Kotlin extension go through the derived Scala 3 extension method (root.route(...)), never the untouched *Kt JVM facade class"

key-files:
  created:
    - kettle-testkit/src/ktorGlueFixture/kotlin/kettle/ktorglue/KtorGlue.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorServerCoreRealLibraryConsumerProofTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Direct call builds a real root RoutingNode (ApplicationEnvironmentBuilder().build() + RootRouteSelector) instead of the plan's TestApplicationBuilder.routing{}, which only queues its block until the suspend testApplication driver starts the app"
  - "Direct call uses the derived extension method root.route(path, (r: Route) => ()) -- the derived signature takes Function1[Route, scala.Unit] and Route.selector is a Scala val"
  - "Front-end health assertions rebound to the measured report key format (RoutingBuilder.route, not RoutingBuilderKt.route; diagnostic location file, not a JVM internal name), with a non-empty positive control"

patterns-established:
  - "Measure the derived TASTY (dotc TastyPrinter on the derived $package entry) before writing a direct Scala call into a real derived library"

requirements-completed: [COMMUNITY2-02]

duration: ~1h active (wall clock longer: one session rate-limit pause mid-Task-2)
completed: 2026-11-09
---

# Phase 132 Plan 01: Ktor server-core real-library sweep Summary

**The real `ktor-server-core-jvm-3.6.1.jar` derives through `DerivedJarAssembler`. A Scala 3 consumer calls the derived `route` extension method directly (returns `"admin"`), and drives a full in-process `testApplication` routing round trip through a never-derived Kotlin glue (returns `"hello, kettle"`). Verdict: FULL PASS, 3/3 green, no engine gap on any exercised call site.**

## Performance

- **Completed:** 2026-11-09
- **Tasks:** 2/2
- **Files:** 3 (2 created, 1 modified)

## Accomplishments

- `ktorGlueFixture` source set, jar task, consumable configuration and `tasks.test` wiring (`inputs.files`, a configuration-time captured `Provider`, and `-Dkettle.ktorGlueFixture.jar`). The configuration cache stored cleanly.
- `KtorGlue.kt`: `runRoutingSmokeTest(): String`. It runs `runBlocking { testApplication { application { routing { get("/greet/{name}") { respondText } } }; client.get(...) } }`, with the body captured through a closure `var`.
- `KtorServerCoreRealLibraryConsumerProofTest` has 3 tests. Each derives per method against its own `@TempDir` and prints the full report (frontEndDiagnostics, skipped, mapperUnsupported, `.tasty` keys) before any assertion.
  1. Front-end health of the route/routing surface (skip-free, not refused, no diagnostic in `RoutingBuilder.kt`), with a positive control proving the refusal key format matches.
  2. Direct, non-suspend Scala call into the derived headline jar's own TASTY surface: `new RoutingNode(null, new RootRouteSelector(""), false, new ApplicationEnvironmentBuilder().build()).route("/admin", (r: Route) => ()).selector.toString()` == `"admin"`.
  3. Full in-process routing round trip via the glue (no socket bind): `KtorGlueKt.runRoutingSmokeTest()` == `"hello, kettle"`.

## Verification (genuinely measured)

- `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KtorServerCoreRealLibraryConsumerProofTest' --rerun --info`: **BUILD SUCCESSFUL**.
- JUnit XML `TEST-dev.kettle.testkit.consumer.KtorServerCoreRealLibraryConsumerProofTest.xml`: `tests="3" failures="0" errors="0" skipped="0"`, timestamp `2026-11-09T15:10:08Z`.
- The XML system-out contains `KTOR-SERVER-CORE-DIRECT-CALL-RESULT: admin` and `KTOR-SERVER-CORE-GLUE-ROUND-TRIP-RESULT: hello, kettle`.
- Runs were in a private detached worktree (`git worktree add --detach`, since removed). A concurrent `wt-138-01` Gradle run was live on the shared daemon, and the main tree carries foreign WIP.
- Signatures were re-confirmed against the real jars with `javap -p` at execution time, unchanged from the plan's `<interfaces>`: `RoutingBuilderKt.route(Route,String,Function1)`, `PathSegmentConstantRouteSelector.toString()`, `TestApplicationBuilder()`, and `routing(Function1)`.
- Scope guard: `git diff --stat 57ad9676..HEAD -- '*/src/main/*'` is empty. There was zero engine change.

## Task Commits

1. **Task 1: ktorGlueFixture source set + glue + wiring**: `eb929de9` (build). The 2 files were `kettle-testkit/build.gradle.kts` and `KtorGlue.kt`.
2. **Task 2: KtorServerCoreRealLibraryConsumerProofTest**: `48957528` (test). This was the 1 file.

## Measured derivation report (for 132-05's disclosure)

Headline `ktor-server-core-jvm-3.6.1.jar`, with siblings = the Path-distinct union of both probes minus the headline:

- **skipped: 0**
- **frontEndDiagnostics: 34.** 31 are `extension property (has a receiver type) is not representable here`, for example `ApplicationCallPipeline.kt` `call`/`application`, `RoutingRoot.kt` `application`, and `RoutingNode.kt` `path`. 1 is `unresolved classifier on the classpath` (`BaseApplicationResponseKt$ERROR_CONTENT$1`). 1 is `out of scope: ANNOTATION_CLASS/ENUM_ENTRY`. 1 is `unhandled ClassKind ANNOTATION_CLASS`.
- **mapperUnsupported: 69.** These break down as: 25 reified type parameter (FUTURE-01); 24 suspend function with a default-valued parameter (SUSPEND-02); 7 default argument (FIDELITY-01); 6 unsupported construct, of which the vararg-not-last cases include `RoutingBuilder.accept`/`contentType`, `HostsRoutingBuilder.port` and `EmbeddedServer.embeddedServer`; 3 type alias; 2 nested class; 1 nested-class type reference; 1 class-level applied type-parameter bound (BOUNDS-02 residual).
- RoutingBuilder refusals specifically: `accept`, `contentType` (vararg not last), and the reified-body `post`/`put`/`patch`/`query` overloads. **`route` and `routing` are not refused.**

Every one of these is an already-tracked, pre-existing limit category, and none touches a call site this plan exercises. **No new engine gap was found.** Taxonomy: FULL PASS for the floor. These counts are context for the closing disclosure, not new Known-gap rows.

Observation (works as designed, not a gap): the cross-file top-level merge pass ran correctly here. `RoutingBuilder.kt` and `RegexRouting.kt` both declare top-level `route`/`get`/`post`/... in `io.ktor.server.routing`. All of them were co-located on `RegexRouting$package` (4 `route` defs = 2 String-path + 2 Regex-path), and `RoutingBuilder$package` keeps only the non-colliding `method`/`param`/`optionalParam`/`header`/`contentType`/`createRouteFromPath`.

## Deviations from Plan

### Auto-fixed Issues (test-harness authoring only; in scope under the override)

**1. [Rule 1 - Bug] The plan's direct-call shape could never execute its lambda**
- **Found during:** Task 2 (Test 2 returned `""` instead of `"admin"` after compiling)
- **Issue:** `TestApplicationBuilder.routing(block)` only does `applicationModules.add(...)` (confirmed with `javap -c`). The block runs only once the suspend `testApplication` driver starts the app, so `selectorText` stayed empty.
- **Fix:** Build a real root `RoutingNode` directly: `new RoutingNode(null, new RootRouteSelector(""), false, new ApplicationEnvironmentBuilder().build())`. All three types are in the derived headline jar's own `.tasty` set. The call stays plain and non-suspend, and the test-host class is no longer needed for this half.
- **Commit:** `48957528`

**2. [Rule 1 - Bug] The plan's Scala spelling bypassed the derived TASTY surface**
- **Found during:** Task 2
- **Issue:** The plan's spellings were `io.ktor.server.routing.RoutingBuilderKt.route(root, ...)` with a `kotlin.Unit.INSTANCE`-returning lambda, plus `admin.getSelector()`. These address the untouched JVM facade class through scalac's Java classfile reader, not Kettle's derived TASTY. `getSelector` also does not exist on the derived surface: `Route.selector` is a Kotlin `val`, exposed as a Scala `val`.
- **Fix:** Measured the derived signature with dotc's `TastyPrinter` on the derived `RegexRouting$package.tasty`. It is `extension (self: Route) def route(path: String, build: kotlin.jvm.functions.Function1[Route, scala.Unit]): Route`. The test now calls `root.route("/admin", (r: Route) => ())` and reads `admin.selector`.
- **Commit:** `48957528`

**3. [Rule 1 - Bug] Test 1's negative assertions were vacuous as planned**
- **Found during:** Task 2 (first run)
- **Issue:** The report's `declarationName` uses the source-file stem (`RoutingBuilder.post`), not the facade class (`RoutingBuilderKt.route`). `MetadataDiagnostic.subject` is a simple member name, and the file is in `location`. So the plan's keys `"RoutingBuilderKt.route"` and `subject == "io/ktor/server/routing/RoutingBuilderKt"` could never match anything.
- **Fix:** Rebound the checks to `RoutingBuilder.route`/`RoutingRoot.routing` and to `location.fileName == "RoutingBuilder.kt"` (or `RoutingRoot.kt` with subject `routing`). Added a positive control asserting that the `RoutingBuilder.*` refusal set is non-empty. Measured: `[accept, contentType, post×2, put×2, patch×2, query×2]`.
- **Commit:** `48957528`

None of the three is an engine gap. The engine's output was correct in every case, and only the plan's prescribed harness shapes were wrong. Plans 132-02..04 may want to note fixes 2 and 3: direct calls into derived top-level functions should use the derived `$package` extension/def surface, and refusal keys use file-stem names.

## Foreign dirty files (disclosure)

The working tree carried ~73-75 dirty files from other concurrent sessions throughout. These include the idiomatic-cleanup sweep across `kettle-compiler-plugin`/`kettle-consumer`/`kettle-gradle-plugin`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-testkit`/`kettle-util`, a pre-staged `kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` (`AM`), a staged deletion of `kettle-util/src/testFixtures/.../AssertThrows.kt`, and `KtorClientCoreRealLibraryConsumerProofTest.kt`, which became dirty mid-run. None were staged, edited, stashed or committed. Both commits used `git commit -- <pathspec>`, and the pre-staged `IO.kt` stayed out of `eb929de9` (verified with `git show --stat`).

## Issues Encountered

- The first Gradle invocation in a fresh worktree took ~4 min, mostly daemon startup and config. A daemon was busy with a concurrent `wt-138-01` run.

## Next Phase Readiness

- 132-02 can proceed. `kettle-testkit/build.gradle.kts` is committed, and later plans in this chain do not edit it.
- The `~/.kettle/consumer-cache` holds a derived `ktor-server-core-jvm` entry from these runs (no engine change, so it is valid).

## Self-Check: PASSED

- FOUND: kettle-testkit/src/ktorGlueFixture/kotlin/kettle/ktorglue/KtorGlue.kt
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorServerCoreRealLibraryConsumerProofTest.kt
- FOUND: commit eb929de9 (2 files), commit 48957528 (1 file)
- FOUND: `sourceSets.create("ktorGlueFixture")` ×1 and `kettle.ktorGlueFixture.jar` ×1 in build.gradle.kts, with 0 GSD-ID citations in the added lines
- Committed test file is byte-identical to the copy that produced the green XML (tests=3, failures=0, errors=0)
