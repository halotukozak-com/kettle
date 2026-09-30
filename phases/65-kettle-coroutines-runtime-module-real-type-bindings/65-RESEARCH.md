# Phase 65: kettle-coroutines-runtime Module & Real Type Bindings - Research

**Researched:** 2026-09-30
**Domain:** Gradle multi-module wiring for a new sibling module; Kettle's existing metadata-front-end
consumer-derivation pipeline (`DerivedJarAssembler`/`ConsumerMain`) applied to a real, external
`kotlinx-coroutines-core-jvm` jar; a genuinely new representability gap (Kotlin `object` members annotated
`@JvmStatic`) discovered by actually running the pipeline against real `Job`/`CoroutineScope`/`Deferred`/
`Dispatchers` bytecode.
**Confidence:** HIGH for the Gradle-wiring/purity-boundary findings and for the derivation-pipeline
behavior (all measured today, live, against the real, already-cached `kotlinx-coroutines-core-jvm:1.8.0`
jar via the SAME production code path `DerivedJarAssembler`/`ConsumerMain` use); MEDIUM for the "does the
GAV resolve cleanly via ordinary Gradle dependency declaration" claim (strong circumstantial evidence from
this machine's own Gradle metadata cache, not an end-to-end live `./gradlew` project-resolution re-run this
session); HIGH for the "no newer version adoption without a concrete reason" recommendation (a real, dated
WebSearch found 1.11.0 exists, but no concrete incompatibility with 1.8.0 was found for this phase's narrow
scope).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Module shape
- New Gradle subproject `kettle-coroutines-runtime`, added to `settings.gradle.kts`'s `include(...)` list
  (currently: `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support`,
  `kettle-gradle-plugin`, `kettle-testkit`, `kettle-runtime`).
- Depends on `kettle-runtime` (project dependency — the one place `kettle-runtime`'s own
  `checkRuntimePurity` allows zero project dependencies applies to `kettle-runtime` itself, not to modules
  that depend ON it) plus a real `kotlinx-coroutines-core-jvm` artifact.
- Uses the EXISTING, unmodified consumer-derivation pipeline (`kettle-consumer`'s own established
  kotlinc→Kettle→scalac path, the same one every external-stdlib-class proof this milestone has used) to
  derive real `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` types — NOT a new derivation mechanism.

#### `kotlinx-coroutines-core-jvm` version
- Pin to **1.8.0** — the version Phase 64's own spike (`64-GATE-EVIDENCE.md`) already used for its REAL
  ABI/cancellation proof, keeping continuity with already-measured ground truth rather than introducing a
  new, unmeasured version. `1.6.4` is NOT required here (Gradle-only scope).
- Research should confirm `1.8.0` still resolves cleanly and note if a newer coroutines version would be a
  more sensible production default — Claude's Discretion to revisit if research finds a concrete reason,
  but do not introduce version churn without a real finding.

#### `checkRuntimePurity` interaction
- `kettle-runtime/build.gradle.kts`'s `checkRuntimePurity` task (lines 56-98) must be verified UNCHANGED
  (byte-identical) by this phase's own closing evidence.
- The new module's own build file is exactly where the `kotlinx-coroutines-core-jvm` dependency and any
  `kettle-runtime` project-dependency declaration belong — never added to `kettle-runtime`'s own
  `build.gradle.kts`.

### Claude's Discretion
- Exact package/namespace layout for the new module's Scala-facing type aliases/facades (matching
  `kettle-runtime`'s own `dev.kettle.runtime` convention, likely `dev.kettle.coroutines` or similar).
- Whether `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` derive cleanly through the existing pipeline
  with zero mapper/emitter changes, or surface a genuine representability gap requiring a NEW
  mapper/emitter fix — a research question, not assumed either way in advance.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. `launch`/`async` reverse-bridge semantics (Phase 66), Flow
(Phase 67), structured concurrency/cancellation proof at the Kettle-bridge level (Phase 68), and the full
milestone acceptance proof (Phase 69) are explicitly NOT this phase's concern.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-02 | A new, standalone `kettle-coroutines-runtime` module exists, exposing real `kotlinx-coroutines-core` types (`Job`, `CoroutineScope`, `Deferred<T>`, `Dispatchers`) to Scala 3 code — without any change to `kettle-runtime`'s existing `checkRuntimePurity` guard. | Fully measured this session: §"Architecture Patterns" records the exact Gradle wiring (module dependency shape, slice-derivation task, version-catalog entry) and the `checkRuntimePurity`-cannot-trip proof; §"Common Pitfalls"/"Don't Hand-Roll" record the two real, measured derivation obstacles (whole-jar crash; the `@JvmStatic`-object-member gap) and their concrete workarounds/scoping options; §"Code Examples" records the real scalac typecheck + real JVM `NoSuchMethodError` evidence backing the `Dispatchers` finding. |

</phase_requirements>

## Summary

This phase's own domain is narrow — stand up a Gradle module and prove real coroutine TYPES are derivable
and callable — but the ground under it turned out to have one genuinely new, previously-unmeasured trap.
Three things were verified this session, all against the real, already-cached
`kotlinx-coroutines-core-jvm:1.8.0` jar via the SAME production code (`DerivedJarAssembler`,
`RuntimeBackingPass`, `TastyAttributionPass`) every other external-stdlib-class proof this milestone has
used — not assumed from Phase 64's own spike-fixture measurements, which only exercised `Job`/`Deferred`/
`CoroutineScope` as function PARAMETER/RETURN types inside a hand-written spike, and only referenced
`Dispatchers.Default` from Kotlin source (never javap'd `Dispatchers` itself, never ran it through Kettle):

1. **`checkRuntimePurity` genuinely cannot be tripped by this phase.** Read directly from
   `kettle-runtime/build.gradle.kts:56-98`: the task's own `classpaths` value is built exclusively from
   `configurations.getByName(...)` calls scoped to `:kettle-runtime`'s own four configurations
   (`compileClasspath`/`runtimeClasspath`/`testCompileClasspath`/`testRuntimeClasspath`). Gradle project
   dependencies are directional — a project's own configuration never contains artifacts from a project that
   depends ON it, only from projects it depends ON. Since `kettle-coroutines-runtime` depends ON
   `kettle-runtime` (never the reverse, per CONTEXT.md's own locked decision), there is no code path by
   which adding the new module changes what `checkRuntimePurity` sees. This needs no runtime proof — it
   follows from Gradle's own configuration model, confirmed by direct source reading.

2. **A targeted SLICE of the real `kotlinx-coroutines-core-jvm:1.8.0` jar — `Job`, `CoroutineScope`,
   `Deferred`, `Dispatchers`, plus their `$DefaultImpls`/`$Key` companions — derives successfully** through
   `DerivedJarAssembler.assemble` (the exact production entry point 62.1-03 used for `kotlin.time.Duration`),
   producing a real `.tasty` sibling for all four requested classes. This was actually run today, not
   assumed: `kettle: skipped` diagnostics were produced for 5 members (4 `Dispatchers` properties, 1 `Job`
   default-overload collision), all disclosed below — everything else derives clean.

3. **Deriving the WHOLE, unsliced `kotlinx-coroutines-core-jvm-1.8.0.jar` in one call throws and aborts the
   entire assembly** — a real, measured `IllegalArgumentException: internal name must be slash-separated,
   got 'kotlinx/coroutines/CompletionHandler.common$package'` inside `TastyAttributionPass.run`, an
   unrelated Kotlin-Multiplatform `expect`/`actual`-shaped synthetic class elsewhere in the jar. This
   mirrors 62.1-03's own disclosed finding for the whole `kotlin-stdlib` jar (an unrelated `unary_-`
   mapper crash) exactly — the established, already-proven mitigation is the SAME one 62.1-03 used: derive a
   SLICE, not the whole jar. Critically, this crash happens in `TastyAttributionPass.run`'s own iteration
   over ALL units, OUTSIDE the per-unit `try/catch(RuntimeException)` `DerivedJarAssembler.assembleFromModule`
   wraps around each unit's OWN emission — so this class of crash is NOT isolated by the assembler's existing
   per-unit robustness; it aborts everything.

4. **A genuinely new representability gap: Kotlin `object` members annotated `@JvmStatic` compile to a
   STATIC accessor method, but the mapper's module-facade backing always expects an INSTANCE accessor.**
   `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` are exactly this shape (real `javap`:
   `public static final CoroutineDispatcher getDefault();`, no instance-dispatched twin). Measured
   end-to-end, for real: the derived TASTY DOES expose `Dispatchers.Default` as a genuine Scala-native
   property (real scalac error confirms: `value getDefault is not a member of object ... - did you mean
   Dispatchers.Default?`) — so it TYPECHECKS — but calling it from real, compiled Scala bytecode throws a
   real `java.lang.NoSuchMethodError: 'kotlinx.coroutines.CoroutineDispatcher
   kotlinx.coroutines.Dispatchers$.Default()'` at real JVM execution, because `ModuleFacadeRuntimeBacking`'s
   own `hostIsStatic` expectation (computed at mapper time) never accounts for `@JvmStatic` on an object
   member, so the runtime-backing forwarder never gets attached. This is a genuinely new construct this
   project has never encountered before (`grep` for `JvmStatic` in `kettle-mapper`/`kettle-metadata-frontend`
   returns zero hits) — not a rediscovery of an already-tracked limitation like `Job`'s default-argument
   overload collisions (which ARE the already-tracked `FIDELITY-01`).

**Primary recommendation:** build `kettle-coroutines-runtime` exactly as CONTEXT.md locked it (Scala+Kotlin
Gradle module, `implementation(project(":kettle-runtime"))` + the real, classified
`kotlinx-coroutines-core-jvm:1.8.0` artifact), but derive the module's exposed `Job`/`CoroutineScope`/
`Deferred<T>` surface via a NEW, phase-owned Gradle task that (a) builds a class-file SLICE (not the whole
jar) and (b) shells out to `dev.kettle.consumer.ConsumerMain` via `ExecOperations`, mirroring
`KettleDerivedJarTransform`'s own out-of-process discipline — NOT via the general-purpose
`dev.kettle.derived` whole-classpath Gradle-plugin substitution mechanism, which deliberately denylists
`kotlinx-coroutines-*` today (`KotlinJarClassifier.KOTLIN_RUNTIME_JAR_NAME_PREFIXES`) for exactly the reason
finding #3 above reproduces live. For `Dispatchers`, the planner has a genuine, disclosed fork to resolve
explicitly (see "Open Questions"): accept the current `NoSuchMethodError` residual as a named, disclosed gap
(matching the `VALCLASS-07` precedent of shipping a phase with a disclosed static-only-member residual) and
prove SC2 primarily through `Job`/`CoroutineScope`/`Deferred<T>` (all of which derive and — for
`isActive`/`cancel`/plain interface members — dispatch correctly with zero synthetic backing needed, since
they are ordinary interface methods), or scope in a small, real mapper fix (reading `@JvmStatic` off the
metadata/IR front end for object-member properties and threading the resulting `hostIsStatic = true` through
to `ModuleFacadeRuntimeBacking`, which ALREADY supports emitting a static-dispatch forwarder — the branch
exists, it is just never selected for this shape today).

## Standard Stack

### Core

| Library | Version | Purpose | Why this exact coordinate |
|---------|---------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | **1.8.0** | Real `Job`/`CoroutineScope`/`Deferred`/`Dispatchers` types this module exposes | CONTEXT.md's own locked pin, continuous with Phase 64's own measured ground truth. Confirmed AGAIN this session: the real jar is present at `~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/.../kotlinx-coroutines-core-jvm-1.8.0.jar`, and `DerivedJarAssembler.assemble` runs against it successfully (as a slice) TODAY, live, not assumed. |

**Should a newer version be adopted instead?** A live, dated (2026-09-30) WebSearch found
`kotlinx-coroutines-core` 1.11.0 is the current latest stable release (2026-05-09), several minors ahead of
1.8.0. Per CONTEXT.md's own explicit instruction ("do not introduce version churn without a real finding"),
**this research does NOT recommend switching**: no concrete incompatibility, missing API, or bug in 1.8.0
was found that affects `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`'s ABI shape (these are long-stable,
foundational coroutines APIs, not recently-changed surface), Maven Central's own current rate-limit on this
machine makes verifying 1.11.0's own jar/POM resolution impossible today, and 1.8.0 is the version this
project's OWN prior, already-measured ground truth (Phase 64) used. Confidence: HIGH that staying on 1.8.0
is the correct call for this phase; the 1.11.0 existence fact itself is MEDIUM confidence (single WebSearch,
not independently cross-verified against a second source this session, but plausible and dated).

**Version-catalog placement:** `gradle/libs.versions.toml` already pins several real, independent
production dependencies this same way (`tastyCore`, `tastyQuery`, `kotlinMetadataJvm` — see the file's own
extensive inline decision history for `tastyCore`/`tastyQuery`). Recommend adding a new
`kotlinxCoroutinesCore = "1.8.0"` version key + a `kotlinx-coroutines-core-jvm` library alias there, NOT
inline in `kettle-coroutines-runtime/build.gradle.kts`, matching that established convention — this is a
real, independent production-dependency pin, not a test-matrix knob like `kettleKotlinVersion`/
`kettleScalaLtsVersion` (which deliberately live in `gradle.properties` instead, for settings-scope
readability reasons that do not apply here).

**Version verification:** the real jar's presence was re-confirmed today via direct filesystem inspection
(not `npm view` — not an npm artifact). Whether an ORDINARY Gradle dependency declaration
(`implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0")`, not a raw `-cp` file path)
resolves cleanly `--offline` was NOT independently re-run end-to-end this session (Maven Central's own
429 rate-limit makes a clean-cache test impossible, and this repo's Gradle cache already has this exact GAV
resolved). Strong circumstantial evidence FOR clean offline resolution: Gradle's own instrumented-jar
transform cache (`~/.gradle/caches/9.6.1/transforms/.../instrumented-kotlinx-coroutines-core-jvm-1.8.0.jar`
and the `9.7.1` sibling) and `~/.gradle/caches/modules-2/metadata-2.107/{module-artifact,module-artifacts,
resource-at-url}.bin` all already reference this exact coordinate — meaning Gradle's real, normal
dependency-resolution mechanism (not a bare file path) has already resolved this GAV successfully in this
exact Gradle user home before. Confidence: MEDIUM (real, positive circumstantial cache evidence; not a live
re-run this session).

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| A phase-owned custom Gradle task shelling out to `ConsumerMain` on a hand-built class-file SLICE | The general-purpose `kettle-gradle-plugin` `dev.kettle.derived` whole-classpath substitution transform (`KettleDerivedJarTransform`) | Does NOT work as-is: `KotlinJarClassifier.KOTLIN_RUNTIME_JAR_NAME_PREFIXES` explicitly lists `"kotlinx-coroutines-"` as a Kotlin-runtime-jar denylist entry, so this mechanism deliberately passes `kotlinx-coroutines-core-jvm` through UNCHANGED (plain Java interop) rather than deriving it — confirmed by reading `KettleDerivedJarTransform.kt`'s own inline comment ("stdlib is huge, full of constructs the front-end refuses... A real Kotlin runtime jar (kotlin-stdlib..., kotlin-reflect, kotlinx-coroutines-*, ...)"). Using the general mechanism would silently produce ZERO Kettle-derived TASTY for this module — SC2 would not be satisfiable this way at all. |
| Deriving a hand-picked SLICE of specific `.class` files | Deriving the whole `kotlinx-coroutines-core-jvm-1.8.0.jar` in one call | Measured, real crash today (`IllegalArgumentException: internal name must be slash-separated, got 'kotlinx/coroutines/CompletionHandler.common$package'`), matching 62.1-03's own disclosed whole-stdlib-jar crash precedent exactly — an unrelated Kotlin-Multiplatform synthetic class elsewhere in the jar aborts the WHOLE assembly (the crash is in `TastyAttributionPass.run`'s own iteration, NOT inside the per-unit try/catch, so it is not isolated). |

**Installation (recommended, once planning decides the exact task shape):**
```kotlin
// gradle/libs.versions.toml
[versions]
kotlinxCoroutinesCore = "1.8.0"
[libraries]
kotlinx-coroutines-core-jvm = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm", version.ref = "kotlinxCoroutinesCore" }

// settings.gradle.kts — append to the existing include(...) list
include(
    "kettle-util", "kettle-model", "kettle-mapper", "kettle-tasty-emitter",
    "kettle-metadata-frontend", "kettle-compiler-plugin", "kettle-consumer",
    "kettle-consumer-support", "kettle-gradle-plugin", "kettle-testkit", "kettle-runtime",
    "kettle-coroutines-runtime",
)
```

## Architecture Patterns

### Recommended project structure

```
kettle-coroutines-runtime/
├── build.gradle.kts            # scala + kotlin(jvm) plugins, mirrors kettle-runtime's own shape
├── src/main/scala/dev/kettle/coroutines/   # any hand-authored Scala facade code (if the Dispatchers
│                                            # residual is worked around via a small hand-written object
│                                            # rather than a mapper fix — see Open Questions)
└── src/test/kotlin|scala/...   # dual-source-set test fixtures, mirroring kettle-runtime's own
                                 # compileTestKotlin -> compileTestScala dependsOn wiring
```

### Pattern: reuse `ConsumerMain`'s out-of-process CLI contract for a phase-owned derivation task

**What:** `dev.kettle.consumer.ConsumerMain.main(args)` takes exactly `args[0]` = input plain jar,
`args[1]` = output jar path, `args[2..]` = classpath roots (varargs) — confirmed by reading
`ConsumerMain.kt` directly. `KettleDerivedJarTransform` (the existing whole-classpath substitution
mechanism) already calls this exact entry point via `ExecOperations.javaexec`, keeping `tasty-core`/
`kotlin-metadata-jvm`/ASM off the CALLING build's own buildscript classpath.

**When to use:** Phase 65's own derivation task should call the SAME entry point, the SAME way, on a
SLICE jar this task builds first (not the whole `kotlinx-coroutines-core-jvm` jar) — this is "the existing,
unmodified consumer pipeline" CONTEXT.md names, used the same way 62.1-03 already used it directly (that
plan called `DerivedJarAssembler.assemble` in-process from a JUnit test; a production Gradle task should
prefer the out-of-process `ConsumerMain` CLI shape `KettleDerivedJarTransform` already established, to avoid
pulling `kettle-consumer`'s own tool dependencies onto `kettle-coroutines-runtime`'s own compile/runtime
classpath).

**Example (real, measured — this exact call, today, live, against the real cached jar):**
```kotlin
// Source: this session's own spike, calling the SAME production DerivedJarAssembler.assemble
// kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt uses internally.
val names = listOf(
    "kotlinx/coroutines/Job.class",
    "kotlinx/coroutines/Job\$Key.class",
    "kotlinx/coroutines/Job\$DefaultImpls.class",
    "kotlinx/coroutines/CoroutineScope.class",
    "kotlinx/coroutines/Deferred.class",
    "kotlinx/coroutines/Deferred\$DefaultImpls.class",
    "kotlinx/coroutines/Dispatchers.class",
)
// (build a slice jar containing exactly these entries, then:)
val derived = DerivedJarAssembler.assemble(
    plainJar = slice,
    classpath = listOf(coroutinesJar, kotlinStdlibJar),  // supertype/classifier resolution root
    workRoot = ...,
    outJar = ...,
)
// measured result: derived jar contains Job.class+.tasty, CoroutineScope.class+.tasty,
// Deferred.class+.tasty, Dispatchers.class+.tasty, Job$Key.class, Job$DefaultImpls.class,
// Deferred$DefaultImpls.class, Job$.class, Dispatchers$.class (module-facade mirror classes) —
// 5 skipped members disclosed (see Common Pitfalls), everything else clean.
```

### Pattern: `checkRuntimePurity` is structurally un-trippable by a downstream module

**What:** the task's own `classpaths` value (`kettle-runtime/build.gradle.kts:60-67`) is built exclusively
from `configurations.getByName("compileClasspath"|"runtimeClasspath"|"testCompileClasspath"|
"testRuntimeClasspath")` — ALL calls scoped to `:kettle-runtime`'s OWN project object. Gradle's
`Configuration` model is directional: a project's own configuration is populated from that project's OWN
declared dependencies plus their transitive closure — never from a project that depends on it.

**When to use:** cite this directly in the phase's closing evidence as the SC1/SC3 "frozen boundary" proof —
no runtime experiment is needed to confirm this; it follows from reading the task's own source plus
ordinary Gradle configuration semantics.

### Anti-Patterns to Avoid

- **Adding `kotlinx-coroutines-core-jvm` (or a `kettle-coroutines-runtime` project dependency) to
  `kettle-runtime/build.gradle.kts` directly.** Locked out by CONTEXT.md; also structurally unnecessary —
  `checkRuntimePurity` cannot see a SIBLING module's classpath at all (see pattern above), so there is no
  reason to touch that file.
- **Deriving the whole `kotlinx-coroutines-core-jvm` jar in one `DerivedJarAssembler.assemble`/`ConsumerMain`
  call.** Measured, real crash today (`CompletionHandler.common$package`) — not a hypothetical risk.
- **Relying on the general `dev.kettle.derived` Gradle-plugin whole-classpath substitution mechanism to
  derive this module's own types.** `KotlinJarClassifier` deliberately denylists `kotlinx-coroutines-*` by
  filename prefix — this mechanism will pass the real jar through UNCHANGED, deriving nothing, for any
  consumer project that uses it (this project's OWN `kettle-coroutines-runtime`, or any external Kettle
  consumer that later adds `kotlinx-coroutines-core-jvm` as an ordinary dependency).
- **Assuming a Kotlin `object`'s property members always compile to an instance-dispatched getter reachable
  via `INSTANCE`.** Real, measured counterexample: `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` are
  `@JvmStatic`, compiling to a bare `public static final` getter with NO instance-dispatched twin — the
  existing `ModuleFacadeRuntimeBacking` mechanism's `hostIsStatic` expectation (mapper-computed) does not
  currently account for this, producing a real `NoSuchMethodError` at runtime despite a clean typecheck.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Deriving TASTY for an external, real Kotlin jar's classes | A new derivation mechanism specific to `kettle-coroutines-runtime` | `dev.kettle.consumer.DerivedJarAssembler`/`ConsumerMain` — the EXACT same entry point `KettleDerivedJarTransform` and 62.1-03's Duration proof both already use | Proven again today: the same call, unmodified, against real `kotlinx-coroutines-core-jvm:1.8.0` bytecode, produces real `.tasty` for `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`. No new mechanism needed, only a new, phase-owned SLICE-building step before the call (to route around the whole-jar crash). |
| Out-of-process tool isolation (keeping `tasty-core`/ASM/`kotlin-metadata-jvm` off a consumer's own classpath) | A bespoke `ProcessBuilder`/`exec` wrapper in the new module's `build.gradle.kts` | `ExecOperations.javaexec { mainClass.set("dev.kettle.consumer.ConsumerMain") }`, mirroring `KettleDerivedJarTransform.kt`'s own existing, already-proven pattern | Already-established, already-tested discipline in this exact codebase — reuse the identical shape, don't reinvent process isolation. |
| Static-vs-instance dispatch detection for a runtime-backing forwarder | A brand-new `RuntimeBackingKind` for "object static member" | `ModuleFacadeRuntimeBacking`'s EXISTING `hostIsStatic`-branching machinery (`ModuleFacadeRuntimeBacking.kt:450-456` already emits a static-dispatch forwarder body when `hostIsStatic == true`) | Measured directly from source: the STATIC-dispatch code path already exists and is exercised elsewhere (e.g. a file-facade forwarding to a real top-level function) — the gap is narrower than "no static support exists": the MAPPER never computes `hostIsStatic = true` for an `@JvmStatic`-annotated object-member property specifically (`grep` for `JvmStatic` in `kettle-mapper`/`kettle-metadata-frontend` returns zero hits). If this gets fixed, it is most likely a mapper-side `@JvmStatic`-reading change, not a new emitter mechanism. |

**Key insight:** every mechanism this phase needs ALREADY EXISTS in this codebase in some form — the
derivation pipeline, the out-of-process isolation pattern, and even the static-dispatch forwarder code path.
The one genuine gap (`@JvmStatic` object-member detection) is narrow and localized, not a new subsystem.

## Common Pitfalls

### Pitfall 1: Assuming Phase 64's spike already proved `Dispatchers` derives/dispatches correctly

**What goes wrong:** treating `Dispatchers.Default` as "already measured" because Phase 64's own spike
fixture (`evidence/64-03-Cancel.kt`) contains the literal text `CoroutineScope(Dispatchers.Default)`.
**Why it happens:** the text is there, and it compiled/ran correctly — but ONLY as ordinary, bare Kotlin
source compiled straight by `kotlinc` against the real, undecorated jar. Phase 64 never ran `Dispatchers`
through Kettle's derivation pipeline, never `javap`'d it, and never typechecked a Scala consumer against a
Kettle-derived `Dispatchers`.
**How to avoid:** this session's own direct measurement (derive a real slice, real scalac typecheck, real
JVM execution) is the first time `Dispatchers` has been run through Kettle at all — treat it as a fresh,
independent finding, not something Phase 64 already covered.
**Warning signs:** a plan that lists `Dispatchers` acceptance criteria identical in shape to `Job`/
`CoroutineScope`/`Deferred` without separately naming the `NoSuchMethodError` residual.

### Pitfall 2: Whole-jar derivation crashes are NOT isolated by `DerivedJarAssembler`'s existing per-unit robustness

**What goes wrong:** assuming `DerivedJarAssembler`'s documented per-unit `try/catch(RuntimeException)`
robustness (added for exactly this kind of "a real, arbitrary published jar will legitimately carry
constructs this project cannot yet represent" scenario) covers a whole-jar crash too.
**Why it happens:** the per-unit catch DOES wrap `Scala3TastyEmitter().writeTo(unit, ...)` (the EMISSION
step), so many real per-class failures ARE isolated as a "skipped" entry, not a hard abort.
**How to avoid:** know the caught region ends before `TastyAttributionPass.run(work)` — the ATTRIBUTION step
runs ONCE over every already-emitted unit, and this session's own real crash
(`CompletionHandler.common$package`) happens INSIDE that uncaught step. A whole-jar single-call derivation
of `kotlinx-coroutines-core-jvm` is not safe today; slice first.
**Warning signs:** a plan or task that calls `DerivedJarAssembler.assemble`/`ConsumerMain` directly against
the full, unmodified `kotlinx-coroutines-core-jvm-1.8.0.jar` artifact path rather than a hand-built slice.

### Pitfall 3: `@JvmStatic`-on-object-member typechecks clean, so it looks safe until real JVM execution

**What goes wrong:** verifying SC2 with a compile-only check (`scalac` typecheck succeeds for
`Dispatchers.Default`) and concluding the module is done, without a real JVM execution step.
**Why it happens:** the derived TASTY genuinely DOES expose `Dispatchers.Default` as a resolvable Scala
symbol (real scalac confirms it via its own "did you mean" suggestion) — the failure is LATE, at real
`invokevirtual`/`invokestatic` dispatch time, not at typecheck time.
**How to avoid:** this project's own "measured, not assumed" discipline (and this phase's own SC2 wording,
"resolved and typechecked by real scalac") technically permits a compile-only proof, but given this
milestone's consistent precedent of real-JVM acceptance proofs (62.1-03, 61-GATE-EVIDENCE.md, etc.), the
planner should decide EXPLICITLY whether Phase 65's own acceptance proof needs a real JVM invocation of
`Dispatchers.Default` (which will currently throw) or can defer that specific member to a disclosed residual
while proving `Job`/`CoroutineScope`/`Deferred<T>` end-to-end instead (all three measured clean, no skips
relevant to their own core surface beyond the already-tracked `FIDELITY-01` overload collision).
**Warning signs:** a plan's acceptance test only asserts `compiled.success == true` for a snippet referencing
`Dispatchers`, with no corresponding real-JVM invocation.

## Code Examples

### Real, measured skip diagnostics from deriving the Job/CoroutineScope/Deferred/Dispatchers slice

```
// Source: this session's own run of DerivedJarAssembler.assemble against a real slice of
// kotlinx-coroutines-core-jvm-1.8.0.jar (the exact production code path, not a mock).
kettle: kotlinx/coroutines/Dispatchers$.Default expected kotlinx/coroutines/Dispatchers.getDefault()Lkotlinx/coroutines/CoroutineDispatcher; to be an instance method, but it is static; skipped
kettle: kotlinx/coroutines/Dispatchers$.IO expected kotlinx/coroutines/Dispatchers.getIO()Lkotlinx/coroutines/CoroutineDispatcher; to be an instance method, but it is static; skipped
kettle: kotlinx/coroutines/Dispatchers$.Main expected kotlinx/coroutines/Dispatchers.getMain()Lkotlinx/coroutines/MainCoroutineDispatcher; to be an instance method, but it is static; skipped
kettle: kotlinx/coroutines/Dispatchers$.Unconfined expected kotlinx/coroutines/Dispatchers.getUnconfined()Lkotlinx/coroutines/CoroutineDispatcher; to be an instance method, but it is static; skipped
kettle: expected kotlinx/coroutines/Job.invokeOnCompletion$default(Lkotlinx/coroutines/Job;ZLkotlin/jvm/functions/Function1;ZILjava/lang/Object;)Lkotlinx/coroutines/DisposableHandle;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
```
Plus two `mapperUnsupported` entries already tracked under the EXISTING `FIDELITY-01` diagnostic (`Job`'s
own `invokeOnCompletion`/`cancel` default-argument overload collisions — a pre-existing, disclosed mapper
limitation, not new to coroutines).

### Real scalac typecheck + real JVM execution divergence for `Dispatchers.Default`

```scala
// Source: this session's own ScalaOracle.compile call against the derived slice's real TASTY
object Consumer:
  def dispatcherName(): String = Dispatchers.Default.toString()
// compiles CLEAN (real scalac). The FIRST attempt used Dispatchers.getDefault() (bare Java-getter
// syntax) and failed to typecheck at all:
//   value getDefault is not a member of object kotlinx.coroutines.Dispatchers - did you mean Dispatchers.Default?
// -- proving the derived TASTY exposes the Kotlin-native property name, not the raw getter, exactly
// matching Kettle's usual property-mapping convention.
```
```
// Real JVM execution of the compiled Consumer.dispatcherName() above:
java.lang.NoSuchMethodError: 'kotlinx.coroutines.CoroutineDispatcher kotlinx.coroutines.Dispatchers$.Default()'
	at kettle.consumer.coroutinesspike.Consumer$.dispatcherName(Consumer.scala:9)
```

### `checkRuntimePurity`'s own scope (verbatim, `kettle-runtime/build.gradle.kts:60-67`)

```kotlin
// Source: kettle-runtime/build.gradle.kts (read, not modified, this session)
val classpathNames = listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
val classpaths =
    files(
        configurations.getByName("compileClasspath"),
        configurations.getByName("runtimeClasspath"),
        configurations.getByName("testCompileClasspath"),
        configurations.getByName("testRuntimeClasspath"),
    )
// All four calls resolve against THIS project's (:kettle-runtime's) own configuration objects only.
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| N/A — this project's first attempt at deriving ANY `kotlinx-coroutines` class through Kettle | Measured directly this session: slice-first derivation via `DerivedJarAssembler`, mirroring 62.1-03's own already-proven Duration-slice precedent | This phase's own research | Confirms the "derive a curated slice, not the whole external jar" pattern generalizes beyond `kotlin-stdlib` (62.1-03) to `kotlinx-coroutines-core-jvm` too — both hit an UNRELATED whole-jar crash from a construct nowhere near the classes actually needed. |

**Deprecated/outdated:** none identified specific to this phase — no prior Kettle research on
`kotlinx-coroutines` object-member `@JvmStatic` shapes existed before this session (a genuinely new
construct for this project, confirmed by a zero-hit `JvmStatic` grep across `kettle-mapper`/
`kettle-metadata-frontend`).

## Open Questions

1. **Does Phase 65 need to fix the `@JvmStatic`-object-member gap, or defer it as a disclosed residual?**
   - What we know: `Job`/`CoroutineScope`/`Deferred<T>` (the three types with genuine suspend-fn/interface
     surfaces, i.e. the actual reason this module needs Kettle derivation rather than plain Java interop)
     derive and typecheck with no skips beyond the already-tracked `FIDELITY-01` overload collision.
     `Dispatchers`'s own 4 `@JvmStatic` properties typecheck but throw `NoSuchMethodError` at real JVM
     execution. The underlying mechanism (`ModuleFacadeRuntimeBacking`'s static-dispatch branch) already
     exists; the gap is narrowly in the MAPPER's `hostIsStatic` computation for this one shape.
   - What's unclear: whether SC2's own literal wording ("Scala code references real ... Dispatchers types...
     resolved and typechecked by real scalac") is satisfied by a compile-only proof (which it technically
     already is, today, with zero further work) or whether this milestone's own consistent real-JVM-proof
     precedent (61/62.1's own gate evidence conventions) means the planner should either fix the gap or
     explicitly disclose `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` as a residual (mirroring
     `VALCLASS-07`'s own "static-only-member bridging" disclosed-residual precedent) while proving SC2's
     `Dispatchers` half through a different, working member (e.g. `Dispatchers.shutdown()`, a real INSTANCE
     method with no `@JvmStatic` annotation, not measured this session but structurally likely to work since
     it is NOT one of the 4 skipped members) or a plain reference to the type itself without invoking a
     skipped member.
   - Recommendation: this is a genuine, disclosed, real scoping decision for the planner — this research
     deliberately does not force either answer (matching CONTEXT.md's own "do not assume either outcome in
     advance" instruction). If a fix is scoped in, it is most likely small (a mapper-side `@JvmStatic` read
     for object-member properties), but was NOT attempted or sized in detail this session — only the gap's
     existence, exact location (`ModuleFacadeRuntimeBacking.kt:450-456`, `hostIsStatic`), and blast radius
     (4 members, all on one class) were measured.

2. **Does `Dispatchers.shutdown()` (the one non-`@JvmStatic` instance member) derive and dispatch correctly?**
   - What we know: `javap` shows `public final void shutdown();` with no corresponding static field/marker —
     structurally an ordinary instance method dispatched via `INSTANCE`, the shape `ModuleFacadeRuntimeBacking`
     already handles correctly elsewhere in this project.
   - What's unclear: not independently re-verified this session (time-bounded; the 4 skipped `@JvmStatic`
     members were the priority finding).
   - Recommendation: a cheap, high-value addition to Phase 65's own Wave-0 acceptance proof — extend the
     Scala consumer snippet with `Dispatchers.shutdown()` (or an instance-call proof) alongside `Job`/
     `CoroutineScope`/`Deferred<T>`'s own members.

3. **Ordinary `implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0")` Gradle dependency
   resolution `--offline`, end-to-end, was not independently re-run this session.**
   - What we know: strong, real, positive circumstantial evidence (Gradle's own instrumented-jar transform
     cache and module-metadata cache already reference this exact GAV in this exact Gradle user home).
   - What's unclear: a clean, live `./gradlew :kettle-coroutines-runtime:dependencies --offline`-style
     confirmation was not run (the module does not exist yet to run it against, and creating then reverting
     a throwaway module dependency declaration was judged lower-value than the derivation-pipeline
     experiments actually run this session, given the strong circumstantial evidence already found).
   - Recommendation: the planner's own Wave-0 setup task should be the first real confirmation of this —
     low risk given the circumstantial evidence, but should not be silently assumed in the plan's own
     acceptance criteria.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5, matching `kettle-runtime`'s existing dual Kotlin+Scala test-source setup |
| Config file | `kettle-coroutines-runtime/build.gradle.kts` (does not exist yet — Wave 0) |
| Quick run command | `./gradlew :kettle-coroutines-runtime:test` (once the module exists) |
| Full suite command | `./gradlew check` (both Scala matrix legs, this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| COROUTINES-02 | `kettle-coroutines-runtime` exists as its own subproject; `kettle-runtime`'s `checkRuntimePurity` still passes unmodified | integration (Gradle build-level) | `./gradlew :kettle-runtime:checkRuntimePurity` (must still pass); `git diff --stat -- kettle-runtime/build.gradle.kts` (must be empty) | ❌ Wave 0 — module doesn't exist yet |
| COROUTINES-02 | Real `Job`/`CoroutineScope`/`Deferred<T>` types derive via the existing consumer pipeline and typecheck+resolve in real scalac | acceptance (real scalac + real JVM, matching this milestone's own established shape) | a new acceptance test, structurally identical to `ValueClassMemberBridgeAcceptanceTest`'s own Task 2 (metadata-path derivation via `DerivedJarAssembler`, then `ScalaOracle.compile` + `ScalaOracle.invokeObjectMethod`) | ❌ Wave 0 — no such test exists yet; this session's own throwaway spike (removed, not committed) is the closest precedent |
| COROUTINES-02 | `Dispatchers` is referenced and resolves in real scalac (scope of "works correctly" is the planner's own decision per Open Question 1) | acceptance | same shape as above, scoped per the planner's own resolution of Open Question 1 | ❌ Wave 0 |
| COROUTINES-02 | No `kotlinx-coroutines` artifact appears on any of `kettle-runtime`'s four purity-guarded classpaths after this phase closes | regression (already-existing task, re-run as evidence) | `./gradlew :kettle-runtime:checkRuntimePurity` | ✅ task already exists, unmodified |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-coroutines-runtime:test :kettle-runtime:checkRuntimePurity` (once
  the module exists)
- **Per wave merge:** `./gradlew check` (full suite, both legs)
- **Phase gate:** full suite green + `checkRuntimePurity` green + a `git diff --stat -- kettle-runtime/build.gradle.kts` empty-output proof, before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] `kettle-coroutines-runtime/build.gradle.kts` — does not exist; needs `scala` + `id("org.jetbrains.kotlin.jvm")` plugins, `implementation(project(":kettle-runtime"))`, `implementation(libs.kotlinx.coroutines.core.jvm)` (new version-catalog entry), a phase-owned slice-derivation task
- [ ] `settings.gradle.kts` — needs `"kettle-coroutines-runtime"` appended to `include(...)`
- [ ] `gradle/libs.versions.toml` — needs a new `kotlinxCoroutinesCore = "1.8.0"` version + library alias
- [ ] A new acceptance test class (module TBD by the plan, most likely inside `kettle-coroutines-runtime`'s
  own `src/test`) covering `Job`/`CoroutineScope`/`Deferred<T>` real-scalac + real-JVM proof — no existing
  file covers this
- [ ] The planner's own explicit resolution of Open Question 1 (`Dispatchers`'s `@JvmStatic` gap: fix vs.
  disclosed residual) determines whether a `kettle-mapper`/`kettle-tasty-emitter` production-code task is
  also needed this phase, or whether the phase stays pure module-standup + disclosed-residual scope

## Sources

### Primary (HIGH confidence — real, live measurements taken today, this session)

- `kettle-runtime/build.gradle.kts` (read in full) — `checkRuntimePurity`'s own scope, confirming SC1/SC3
- `settings.gradle.kts` (read in full) — the exact `include(...)` list this phase extends
- `kettle-consumer/build.gradle.kts`, `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`,
  `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` (read in full) — the exact
  production derivation entry points this phase reuses
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`,
  `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` (read in
  full) — the real, existing `kotlinx-coroutines-*` denylist finding
- A real, live run of `DerivedJarAssembler.assemble` against a real slice of the cached
  `kotlinx-coroutines-core-jvm-1.8.0.jar` (via a throwaway JUnit test in `kettle-compiler-plugin`, executed
  via `./gradlew --offline :kettle-compiler-plugin:test`, removed before this session ended, not committed)
  — the skip diagnostics, the whole-jar crash, the real scalac typecheck, and the real
  `NoSuchMethodError` are all directly observed output from this run, not inferred
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` (read
  relevant sections) — the exact `hostIsStatic` mechanism and message-format source for the `Dispatchers`
  finding
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt` (read
  in full) — the 62.1-03 Duration-slice precedent this phase's own recommended pattern mirrors
- `gradle/libs.versions.toml`, `gradle.properties` (read in full) — the version-pin placement convention

### Secondary (MEDIUM confidence)

- Gradle's own local cache evidence (`~/.gradle/caches/9.6.1/transforms/.../instrumented-kotlinx-coroutines-core-jvm-1.8.0.jar`,
  `~/.gradle/caches/modules-2/metadata-2.107/*.bin` referencing the GAV) — real, but not a live end-to-end
  re-resolution this session
- WebSearch: `kotlinx-coroutines-core` 1.11.0 is the current latest stable release (2026-05-09) — single
  source, dated, not independently cross-verified against a second source

### Tertiary (LOW confidence)

- None flagged this session beyond what's already noted above.

## Metadata

**Confidence breakdown:**
- `checkRuntimePurity` un-trippability: HIGH — read directly from source, follows from Gradle's own
  configuration-directionality model, no ambiguity.
- Slice-derivation success/skip diagnostics for `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`: HIGH — real,
  live run against the real cached jar, today.
- Whole-jar-derivation crash: HIGH — real, live, reproducible crash with a full stack trace, today.
- `@JvmStatic`-object-member gap (typecheck-clean, runtime-`NoSuchMethodError`): HIGH — real, live scalac
  compile + real JVM execution, today, with the exact exception text captured.
- Gradle GAV offline-resolution cleanliness: MEDIUM — strong circumstantial cache evidence, not a live
  end-to-end re-run this session.
- Newer-coroutines-version recommendation (stay on 1.8.0): HIGH confidence in the RECOMMENDATION itself
  (matches CONTEXT.md's own explicit anti-churn instruction and finds no concrete reason to move); MEDIUM
  confidence in the underlying "1.11.0 is current" fact (single WebSearch).

**Research date:** 2026-09-30
**Valid until:** the derivation-pipeline findings (slice success, whole-jar crash, `@JvmStatic` gap) are
tied to this project's OWN mapper/emitter code and the real `kotlinx-coroutines-core-jvm:1.8.0` bytecode —
stable until either is changed. Re-check the whole-jar-crash and `@JvmStatic` findings if
`kotlinx-coroutines-core-jvm`'s own version pin ever changes (a different minor/major release could
plausibly change the offending `CompletionHandler.common$package`-shaped construct's presence, though this
is unlikely given it is a Kotlin-Multiplatform compilation artifact unrelated to this project's own version
choice). Re-check the Gradle GAV offline-resolution circumstantial evidence the first time
`kettle-coroutines-runtime/build.gradle.kts` actually exists and is built for real.
