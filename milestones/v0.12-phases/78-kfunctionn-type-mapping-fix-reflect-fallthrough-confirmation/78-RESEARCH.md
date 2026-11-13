# Phase 78: KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation - Research

**Researched:** 2026-10-09
**Domain:** `kettle-mapper` type mapping (`Scala3TypeMapping.kt`) + acceptance-test harness conventions
(`kettle-compiler-plugin`, `kettle-consumer`, `kettle-testkit`) + Gradle test-classpath wiring for a new
`kotlin-reflect.jar` dependency
**Confidence:** HIGH — every claim below is a direct file read, grep, or Gradle invocation against this
repo's live state on 2026-10-09, not a restatement of the feasibility spike's own (now one-day-stale)
measurements.

## Summary

This phase has two independent engineering strands, both bounded by a prior spike
(`.planning/research/kotlin-reflect-feasibility.md`): (1) one real `kettle-mapper` code change — a
`^KFunction[0-9]+$` → arity-less `kotlin.reflect.KFunction<R>` collapsing rule in `Scala3TypeMapping.kt`,
mirroring the already-shipped `isKotlinFunctionType` mechanism almost verbatim — and (2) three new,
permanent acceptance-test suites (no production code expected for #2 and #3). This research's job was to
turn the spike's "what and why" into an exact "how": real line numbers, real test-harness APIs, and a
corrected understanding of which Gradle module can even host which test, since one incorrect assumption
here (`kettle-consumer` can use `ScalaOracle`) would send a planner down a dead end.

Three findings correct or sharpen the spike's own assumptions, not just confirm them:

1. **The project's live Kotlin pin is `2.4.20`, not `2.4.0`.** The feasibility spike measured everything
   against `kotlinc 2.4.0`; `gradle.properties` now pins `kettleKotlinVersion=2.4.20`. The underlying
   mechanism (KFunctionN erasure, KProperty real classes, the `kotlin-reflect.jar` boundary) is Kotlin
   runtime behavior stable since Kotlin 1.1, so this does not change any conclusion, but every acceptance
   test and Gradle coordinate in this phase MUST resolve the version from `gradle.properties`
   (`$kettleKotlinVersion`/`$kettlePinnedKotlinVersion`), never hardcode a literal `2.4.0` string.
2. **`kettle-consumer` cannot use `ScalaOracle` at all.** `kettle-consumer/build.gradle.kts` deliberately
   never depends on `kettle-testkit` ("would invert the dependency direction... kettle-testkit's own tests
   depend on kettle-consumer, not vice versa"). A real-Scala-consumer acceptance test for the
   consumer-metadata-frontend path must live in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`,
   which already depends on `kettle-mapper` + `kettle-metadata-frontend` + `kettle-consumer` (confirmed,
   `kettle-testkit/build.gradle.kts` lines 938/946/950) and owns `ScalaOracle`/`ConsumerJarOracle` in its own
   `src/main`.
3. **No `kotlin-reflect.jar` matching the project's pin is on any default test classpath today.** A real
   `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` run shows only a
   stale, transitively-pulled `kotlin-reflect:1.6.10` (dragged in by `kotlin-compiler:2.4.20`'s own internal
   dependency declaration — unrelated to the project's pin). KREFLECT-03 needs a *new* Gradle detached
   configuration resolving `org.jetbrains.kotlin:kotlin-reflect:$kettlePinnedKotlinVersion` (= 2.4.20),
   wired exactly like the existing `okhttpProbe`/`kctforkFixtureKt19` pattern.

**Primary recommendation:** make the one mapper change in `Scala3TypeMapping.kt` (new `when` branch next to
`isKotlinFunctionType`'s, ~10 lines); write the KREFLECT-01/02 acceptance tests as TWO files each (one in
`kettle-compiler-plugin/src/test` mirroring `CallableReferenceAcceptanceTest.kt`, one in
`kettle-testkit/src/test/.../consumer/` mirroring `MirrorFormalValidationTest.kt`'s self-contained-fixture
shape, not the okhttp-scale ones); write KREFLECT-03 as a single new file in
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` (the Addendum's own stronger,
in-place-patched-class proof), gated by one new Gradle detached configuration for the matched-version
`kotlin-reflect.jar`.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KREFLECT-01 | A Kettle-derived `KFunctionN<...>`-typed member maps to a valid, resolvable `kotlin.reflect.KFunction<R>` TASTY reference, proven on both the compiler-plugin and consumer-metadata-frontend paths. | Exact `Scala3TypeMapping.kt` insertion point (lines 471-539), exact regex/branch shape to add, confirmation that `Scala3TypeMapping.kt` is the literal same object consumed by both `kettle-compiler-plugin` (via IR) and `kettle-consumer` (via `kettle-metadata-frontend`), and concrete test-harness APIs/file locations for both paths' acceptance tests. |
| KREFLECT-02 | A permanent acceptance test proves `KProperty0/1/2`/`KMutableProperty0/1/2`/`KClass`/`KCallable`-typed members already flow through the fallthrough cleanly on both paths, with zero `RuntimeBackingPass` misfire. | Confirmed `unrepresentableReason`/`toScala3` have no special-case for these names today (ordinary dotted-name-free fallthrough applies) and `RuntimeBackingPass`'s dispatch is purely structural (`RuntimeBackingKind`, sourced from a sidecar, never a member's declared type) — re-confirmed directly against the live file, not just cited from the spike. |
| KREFLECT-03 | A permanent acceptance test proves the rich `kotlin-reflect` surface works with the real jar present and throws `KotlinReflectionNotSupportedError` when absent, against a genuinely Kettle-derived (in-place-patched) class. | Confirmed no version-matched `kotlin-reflect.jar` exists on any default test classpath today (measured via a real dependency-tree run); exact Gradle wiring pattern to add one (mirrors `okhttpProbe`'s create/add/wire triad in `kettle-compiler-plugin/build.gradle.kts` or `kettle-testkit/build.gradle.kts`), and confirmation that `KClass.getMembers()`/`KCallable` members are declared directly on the `kotlin-stdlib` interfaces (compile identically with or without the jar — only the runtime classpath needs to vary between the two test legs). |
</phase_requirements>

## Standard Stack

No new production dependency. One new **test-only** dependency: `org.jetbrains.kotlin:kotlin-reflect`, at
the project's existing pin (`kettleKotlinVersion` / `kettlePinnedKotlinVersion` in `gradle.properties`,
currently `2.4.20`) — resolved via a new Gradle detached configuration, never added to any module's
`implementation`/`compileOnly` scope (would violate `kettle-consumer`'s/`kettle-metadata-frontend`'s purity
guards if added there; it is not needed there anyway since neither module runs a real Scala compiler).

**Version verification:**
```
$ grep kettleKotlinVersion gradle.properties
kettleKotlinVersion=2.4.20
```
This is the live pin as of 2026-10-09 — one patch bump since the feasibility spike's `2.4.0` measurement
(2026-10-08). The erasure/reflection mechanism itself is unaffected (stable since Kotlin 1.1); only literal
version strings in new test/Gradle code must track this live value, never a hardcoded `"2.4.0"`.

## Architecture Patterns

### Where the one real code change goes — `Scala3TypeMapping.kt`

File: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (540 lines total).

The existing, already-shipped precedent this phase mirrors (verbatim quote, lines 201-232):
```kotlin
    private val KOTLIN_FUNCTION_TYPE_NAME: Regex = Regex("^Function[0-9]+$")

    /* ... ~25-line KDoc on isKotlinFunctionType, documents the exact `MissingType` crash this phase's
       KFunctionN bug reproduces identically, one level up ... */
    private fun KTypeRef.isKotlinFunctionType(): Boolean =
        packageName == "kotlin" && KOTLIN_FUNCTION_TYPE_NAME.matches(simpleName)

    /** The real, `.class`-backed package [isKotlinFunctionType] renames a Kotlin function type reference into. */
    private const val KOTLIN_REAL_FUNCTION_PACKAGE: String = "kotlin.jvm.functions"
```

The dispatch site, `toScala3()` (lines 471-539). `mappedArguments` is computed ONCE, eagerly, for every
type argument, BEFORE the `when` dispatch runs (line 488: `val mappedArguments = typeArguments.map { it.toScala3() }`).
The existing `isKotlinFunctionType` branch (lines 519-524, quoted verbatim):
```kotlin
            // kotlin.FunctionN -> the REAL kotlin.jvm.functions.FunctionN -- see isKotlinFunctionType.
            this.isKotlinFunctionType() -> Scala3TypeRef(
                packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                simpleName = simpleName,
                typeArguments = mappedArguments,
            )
```

**The new branch differs from this precedent in exactly one way**: `kotlin.FunctionN` keeps ALL its mapped
arguments (every `Pn` plus `R`, since the real `kotlin.jvm.functions.FunctionN` class is itself
arity-specific and arity-preserving); `kotlin.reflect.KFunctionN` must keep ONLY the LAST mapped argument
(`R`) — the real compiled `kotlin.reflect.KFunction<R>` class is arity-LESS and has exactly one type
parameter. Concretely, add (immediately before or after the `isKotlinFunctionType` branch — order does not
matter, the package-name guard (`"kotlin"` vs `"kotlin.reflect"`) makes the two mutually exclusive):
```kotlin
    private val KOTLIN_REFLECT_FUNCTION_TYPE_NAME: Regex = Regex("^KFunction[0-9]+$")

    private fun KTypeRef.isKotlinReflectFunctionType(): Boolean =
        packageName == "kotlin.reflect" && KOTLIN_REFLECT_FUNCTION_TYPE_NAME.matches(simpleName)
```
and in the `when` block:
```kotlin
            // kotlin.reflect.KFunctionN -> the REAL, arity-less kotlin.reflect.KFunction<R> -- KFunctionN
            // has NO .class file for any arity (measured: kotlin-reflect-feasibility.md); real kotlinc
            // erases every arity to this single class, keeping only the return-type argument.
            this.isKotlinReflectFunctionType() -> Scala3TypeRef(
                packageName = "kotlin.reflect",
                simpleName = "KFunction",
                typeArguments = listOf(mappedArguments.last()),
            )
```
`mappedArguments.last()` is safe without an arity check: a `KFunctionN<P1..Pn-1, R>` reference always
carries at least one type argument (`R`) by construction of the regex match (arity `N >= 0` means `N`
parameter slots + 1 return slot = at least 1 argument total; `KFunction0<R>` has exactly one argument, `R`
itself, and `.last()` correctly returns it).

**`unrepresentableReason` needs NO change.** Verified directly (lines 332-372): there is no
`kotlin.reflect`/`KFunction`-specific branch today; a `KFunction1<Int, Int>`-shaped reference already falls
to the generic `else` branch (`ref.typeArguments.firstNotNullOfOrNull { unrepresentableReason(it) }`), and
since ordinary argument types (`Int`, `Int`) are already representable, `unrepresentableReason` already
returns `null` for this shape today — `require(reason == null)` in `toScala3()` already passes. This is a
genuine, un-gated path today (falls through the OLD generic case, producing a wrong, unresolvable
`TYPEREF KFunction1 -> TERMREFpkg kotlin.reflect` — the bug), not a refused one.

**Known edge case, not required by this phase's scope, worth flagging for the planner (see Open
Questions):** because `mappedArguments` is computed eagerly for ALL type arguments including the
about-to-be-discarded parameter types (`P1..Pn-1`), a `KFunctionN` reference whose PARAMETER type (not its
return type) is itself unrepresentable (e.g., a higher-kinded parameter type) would be refused by
`unrepresentableReason`'s existing recursive check even though the final mapped type only needs `R` to be
representable. This mirrors no existing precedent (`kotlin.FunctionN` keeps every argument, so this never
arose there) and is not exercised by KREFLECT-01's own scope (ordinary primitive/reference parameter types).

### Front-ends both feed this one shared object — confirming KREFLECT-01's "both paths" wording

`Scala3TypeMapping` is a single `object` in `kettle-mapper`, depended on by exactly two consumer modules
(confirmed via `kettle-mapper` dependency grep + each module's `build.gradle.kts`):

- **Compiler-plugin path**: `kettle-compiler-plugin/build.gradle.kts` → `kettlePluginMainDeps` adds
  `project(":kettle-mapper")` to every main-shaped source set. The front-end here is
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`, reading Kotlin's
  **IR** (pre-JVM-backend-lowering) type representation — this is WHY it sees the fictitious,
  arity-preserving `KFunction1`/`Function1` source-level marker name rather than the erased JVM descriptor
  (documented precedent: `isKotlinFunctionType`'s own KDoc, lines 204-214, "Kotlin's own IR represents
  identically as `kotlin.FunctionN<..., R>`... NOT what the JVM backend actually lowers the call site to").
- **Consumer-metadata-frontend path**: `kettle-consumer/build.gradle.kts` depends on BOTH
  `project(":kettle-metadata-frontend")` AND `project(":kettle-mapper")` (confirmed, lines 22-25). The
  front-end here is `kettle-metadata-frontend`'s `MetadataClassExtractor`/`MetadataTypeMapperImpl`, reading the
  compiled class's `@kotlin.Metadata` protobuf blob — which ALSO preserves the full, arity-specific
  Kotlin-level declared type (this is the exact mechanism `kotlin-reflect` itself uses at the consumer's own
  runtime to reconstruct `.parameters`/`.returnType` even though the JVM descriptor erased them — the
  spike's own Research Question 1 finding).

Both front-ends therefore independently need to hand `Scala3TypeMapping.toScala3()` a `KTypeRef` with
`packageName="kotlin.reflect"`, `simpleName="KFunction1"` (arity intact) for the SAME Kotlin source — the
mapper fix is shared code, but each front-end's own extraction path is a SEPARATE piece of code that could
independently mis-extract this shape, which is exactly why KREFLECT-01 requires two separate acceptance
tests, not one.

### Test harness pattern 1 — compiler-plugin path (`KettleEmittedClasspath` + `ScalaOracle`)

File to mirror almost verbatim: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt`.

Exact shape (already read in full):
```kotlin
private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "SomeFixture.kt" to FIXTURE_SOURCE.trimIndent())

private fun run(tmp: Path, name: String, @Language("Scala") source: String): Any? {
    val out = fixture(tmp)
    assertTrue(out.kettleWarnings.isEmpty(), ...)
    assertTrue(out.attribution.runtimeBacking.skipped.isEmpty(), ...)
    val consumerOut = Files.createDirectories(tmp.resolve(name))
    val compiled = ScalaOracle.compile(
        mapOf("$name.scala" to source), consumerOut,
        extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        options = listOf("-Werror"),
    )
    assertTrue(compiled.success, ...)
    return ScalaOracle.invokeObjectMethod(listOf(consumerOut, out.classesDir, kotlinStdlibJar), "kettle.consumer...$name", "run")
}
```

`KettleEmittedClasspath.from(tmp, vararg sources, jvmTarget=null, extraArgs=emptyList())` (full API read,
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt`): runs the real
Kettle pipeline (kctfork + `KettlePluginRegistrar` → kotlinc writes `.class` → `TastyAttributionPass` patches
them in place) and returns `KettleEmittedOutput(classesDir, compilerMessages, attribution)` with
`.kettleWarnings` and `.attribution.runtimeBacking.skipped` (both must be empty for a clean fixture).

`ScalaOracle` (full API read, `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`):
- `ScalaOracle.compile(sources: Map<String,String>, outDir: Path, extraClasspath: List<Path> = emptyList(), options: List<String> = emptyList()): ScalaCompileResult` — real in-process `dotty.tools.dotc.Driver`, isolated classloader.
- `ScalaOracle.invokeObjectMethod(classpath: List<Path>, objectFqn: String, methodName: String): Any?` — loads the compiled Scala `object` in a FRESH isolated `URLClassLoader` built from EXACTLY the given classpath list (parent = platform classloader) — nothing not explicitly listed is visible. This isolation is what makes the KREFLECT-03 "absent" leg trustworthy without any special-case code: simply don't put `kotlin-reflect.jar` in the list.
- `ScalaOracle.scalaVersion: String` — the matrix leg's Scala version, useful in assertion messages.

This file needs NO new Gradle wiring for KREFLECT-01/02 (no new jar dependency — only `kotlinStdlibJar`,
already resolved via the existing `Class.forName("kotlin.jvm.internal.Intrinsics").protectionDomain...`
trick). KREFLECT-03 needs ONE addition — see "Gradle wiring for `kotlin-reflect.jar`" below.

### Test harness pattern 2 — consumer-metadata-frontend path (`DerivedJarAssembler` + `ConsumerJarOracle`, self-compiled fixture)

`kettle-consumer` cannot host this test (see Summary finding #2). The correct home is
`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` — confirmed depends on `kettle-mapper`,
`kettle-metadata-frontend`, `kettle-consumer` (lines 938/946/950 of `kettle-testkit/build.gradle.kts`) and
owns `ScalaOracle`/`ConsumerJarOracle` in its own `src/main`.

**Do not add a new `kettle-testkit` fixture-jar Gradle configuration** (the `coreFixture`/`companionFixture`/
`...FixtureElements` pattern used by many existing tests) — that machinery exists for fixtures reused across
MANY tests and costs real Gradle-wiring surface. For a single, self-contained, narrowly-scoped acceptance
test, the cheaper and equally-precedented pattern is **inline self-compilation**, exactly as
`kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt`'s `compileFixtureJar`
helper already does (full body already read): a bare `KotlinCompilation()` (`inheritClassPath = true`, NO
`compilerPluginRegistrars` — i.e., no Kettle plugin, an ordinary plugin-less kotlinc compile) writes
`.class` files to a temp dir, which are then zipped into a plain jar. That plain jar is exactly the right
shape of input for `DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)` (the real,
production, static-metadata-driven path).

Then drive it through `ConsumerJarOracle` (full API read,
`kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt`), whose single-call convenience
method is exactly what this phase's tests want:
```kotlin
fun assertRoundTrips(
    sources: Map<String, String>, outDir: Path, derived: DerivedJarResult,
    objectFqn: String, methodName: String, expected: Any?, options: List<String> = listOf("-Werror"),
): Any?
```
— checks `derived.skipped.isEmpty()`, compiles `-Werror` against ONLY `derived.derivedJar` (never the
original, undiscovered-TASTY-silently-ignored shape), then executes and asserts the exact expected value.
`DerivedJarResult(derivedJar: Path, skipped: List<String> = emptyList(), extraRuntimeJars: List<Path> = emptyList())`
is the plain data carrier; `extraRuntimeJars` is exactly the hook needed to add `kotlin-reflect.jar` to the
EXECUTION classpath only, for KREFLECT-03's consumer-path analog if the planner chooses to also prove the
rich surface there (the Addendum's own closed loop used the compiler-plugin path specifically, which this
research also recommends as the primary proof site — see next section).

### Gradle wiring for `kotlin-reflect.jar` (KREFLECT-03)

Measured today (`./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath`):
only `org.jetbrains.kotlin:kotlin-reflect:1.6.10` resolves, transitively, via `kotlin-compiler:2.4.20`'s own
internal dependency declaration — NOT version-matched to this project's pin, and not something a test
should rely on (it's an implementation detail of the compiler artifact, not a declared test dependency, and
using an unmatched Kotlin-reflect version against 2.4.20-compiled `@Metadata` is exactly the kind of
"assumed, not measured" shortcut this project's own skills (`kettle-api-version-presence-validation`) warn
against).

Add a new detached configuration, mirroring the EXACT pattern already used for `okhttpProbe`
(`kettle-testkit/build.gradle.kts`, confirmed at lines 883-895/990-991/1043/1082/1148) or `kctforkFixtureKt19`
(`kettle-compiler-plugin/build.gradle.kts`, lines 374-379/565-568/658-669). Recommended home:
`kettle-compiler-plugin/build.gradle.kts`, since the Addendum's own closed-loop proof used the
compiler-plugin (in-place-patched) path and this keeps the new wiring local to the module that runs the
test:

```kotlin
// New, alongside the existing scalaOracle/kctforkFixtureKt19/kctforkFixtureKt20 configurations:
val kotlinReflectProbe = configurations.create("kotlinReflectProbe") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    "kotlinReflectProbe"("org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
}
```
Then, inside `configureKettlePluginTest()` (shared by `test`/`testKt19`/`testKt20`), add exactly one more
`inputs.files(...)` + one more `jvmArgumentProviders` line, mirroring every other entry already there:
```kotlin
inputs.files(kotlinReflectProbe).withPropertyName("kotlinReflectProbeFile")
...
val kotlinReflectProbeFiles = files(kotlinReflectProbe)
...
jvmArgumentProviders.add(CommandLineArgumentProvider {
    listOf("-Dkettle.kotlinReflect.jar=${kotlinReflectProbeFiles.asPath}")
})
```
Consumed in the new test file exactly like `RequestBodyConsumerProofTest`'s `okhttpFiles` property read:
```kotlin
private val kotlinReflectJar: Path = Path.of(
    System.getProperty("kettle.kotlinReflect.jar")
        ?: error("kettle.kotlinReflect.jar is not set -- the test task must inject the resolved kotlin-reflect jar"),
)
```
Then for the "jar present" leg, pass `extraClasspath = listOf(out.classesDir, kotlinStdlibJar, kotlinReflectJar)`
to `ScalaOracle.compile` / the matching `invokeObjectMethod` classpath list; for the "jar absent" leg, simply
omit `kotlinReflectJar` from both lists — `ScalaOracle`'s isolated `URLClassLoader` guarantees nothing else
leaks in.

### `RuntimeBackingPass` dispatch — re-confirmed, and the enum has grown since the spike's Addendum

File: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`. Confirmed
directly (not just cited): the single `run(rootDir: Path): Report` entry point reads each `.kettle-backing`
sidecar, parses a `RuntimeBackingSpec` with a `.kind: RuntimeBackingKind`, and dispatches via `when (spec.kind)`.
The live enum values actually dispatched on (grep against the real file, 2026-10-09) are: `CASE_CLASS`,
`PLAIN_ACCESSORS`, `DEFAULT_FORWARD`, `OPERATOR_ALIAS`, `DIRECT_BOX_BRIDGE`, `CTOR_DEFAULT_FORWARD`, `ENUM`,
`SUSPEND_FORWARD`, `VALUE_CLASS`, `VALUE_CLASS_MEMBER_BRIDGE`, `MODULE_FACADE` — three more
(`DIRECT_BOX_BRIDGE`, `VALUE_CLASS`, `VALUE_CLASS_MEMBER_BRIDGE`) than the spike's own Addendum quoted,
added by the value-class work that shipped since. **None of these branches inspect a member's own declared
TYPE** — the `kind` comes from the sidecar the compiler-plugin's IR extraction step writes, keyed on the
DECLARATION's structural shape (is it a data class / enum / suspend fun / operator / value class / ...),
never on what a plain `val`'s return type happens to be. This re-confirms, against the LIVE file (which has
grown since the spike measured it), that a `KFunction1`/`KClass`/`KProperty0`-typed ordinary property has no
code path here that could single it out — "zero `RuntimeBackingPass` misfire" (KREFLECT-02) is a structural
non-event, not something this phase's test needs to discover a new mechanism for; it only needs to assert
`out.attribution.runtimeBacking.skipped.isEmpty()` (compiler-plugin path) /
`d.skipped.isEmpty()` (consumer path), exactly as every existing acceptance test already does.

### `UnsupportedFeature.kt` — reconfirmed empty

File: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`. Direct grep for
`kotlin.reflect`/`KFunction`/`KClass`/`KProperty`/`KCallable`: zero matches. Reconfirmed, not just carried
forward from the spike: no refusal entry exists for any of this phase's target types today.

## Don't Hand-Roll

(Carried from the feasibility spike, re-confirmed still correct — no new findings change this.)

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Reconstructing a Kotlin declaration's reflective shape from `@Metadata` | A Kettle-specific metadata-to-reflection bridge | The real `kotlin-reflect.jar`, added as an ordinary consumer dependency | Already exists, JetBrains-maintained; Kettle never touches the `@Metadata` it reads |
| Making `KClass`/`KProperty`/`KFunction`/`KCallable` "reflectable from Scala" | A `scala.quoted`/`scala.reflect`-based facade | Nothing — ordinary JVM interfaces, already callable once the type resolves | `scala.reflect`/`scala.quoted` solve Scala's own compile-time macro reflection, unrelated here |
| A new `kettle-testkit` fixture-jar Gradle configuration for this phase's one-off fixture | A new `...FixtureElements` consumable configuration + source set | Inline self-compilation via bare `KotlinCompilation()`, zip to a jar in-test (the `PerUnitEmissionRobustnessTest` pattern) | The fixture config machinery exists for fixtures reused across many tests; a single narrowly-scoped acceptance test doesn't need the Gradle-wiring cost |

## Common Pitfalls

### Pitfall 1: Assuming `KFunctionN`/`KPropertyN` are symmetric (carried from the spike, still correct)
**What goes wrong:** treating `KFunction1<P1,R>` the same as `KProperty1<D,V>` — assuming both have real,
arity-preserving backing classes.
**How to avoid:** measured directly (spike): `KFunction` has exactly one arity-less real class;
`KProperty`/`KMutableProperty` have real classes for arity 0/1/2.
**Warning sign:** a `MissingType`/`Cannot resolve reference` crash at consumer-side full-completion time.

### Pitfall 2: Hardcoding the measured Kotlin version into new test/Gradle code
**What goes wrong:** copying the spike's `kotlinc 2.4.0`/`kotlin-reflect-2.4.0.jar` literal strings into a
new acceptance test or Gradle coordinate.
**Why it happens:** the spike's own prose repeats "2.4.0" throughout; it's tempting to transcribe it
verbatim.
**How to avoid:** the live pin is `kettleKotlinVersion=2.4.20` (`gradle.properties`, re-measured
2026-10-09) — ALWAYS resolve via the existing `kotlinVersion`/`kettlePinnedKotlinVersion` Gradle val, never
a literal.
**Warning sign:** a hardcoded Kotlin or `kotlin-reflect` version string anywhere in new `.kt`/`.kts` code
for this phase.

### Pitfall 3: Assuming `kettle-consumer` can run a real Scala compiler
**What goes wrong:** writing a `ScalaOracle`-based acceptance test file inside
`kettle-consumer/src/test/kotlin/...`.
**Why it happens:** `kettle-consumer` already depends on `kctfork.core` and already has
`PerUnitEmissionRobustnessTest` driving `DerivedJarAssembler` directly, which looks like "the" place for
consumer-path tests.
**How to avoid:** `kettle-consumer/build.gradle.kts`'s own comment (line 19-20) states the dependency
direction is deliberately one-way; `ScalaOracle`/`ConsumerJarOracle` live in `kettle-testkit`, which depends
ON `kettle-consumer`, never the reverse. Any test needing a real Scala compile+execute round trip over a
`DerivedJarAssembler` output belongs in `kettle-testkit/src/test/.../consumer/`.
**Warning sign:** `project(":kettle-testkit")` added to `kettle-consumer/build.gradle.kts`'s `dependencies`
block — this alone should be treated as a design-direction red flag, not merely a build error to fix.

### Pitfall 4: Assuming the eagerly-mapped `mappedArguments` list is free to slice without consequence
**What goes wrong:** `mappedArguments.last()` is correct for the HAPPY path, but `unrepresentableReason`'s
existing recursive check runs over ALL original `typeArguments` (including the ones about to be discarded)
before `toScala3` ever computes `mappedArguments` — so a `KFunctionN` reference whose PARAMETER type (not
its return type) is unrepresentable would be refused today, even though the final collapsed type doesn't
need that parameter type to be representable at all.
**How to avoid:** out of this phase's required scope (KREFLECT-01 only requires ordinary primitive/class
parameter types to work); flag explicitly rather than silently build extra logic nobody asked for — see
Open Questions.

## Code Examples

### The one mapper change (full diff shape)

```kotlin
// Scala3TypeMapping.kt -- new constant + helper, placed near KOTLIN_FUNCTION_TYPE_NAME (~line 201):
private val KOTLIN_REFLECT_FUNCTION_TYPE_NAME: Regex = Regex("^KFunction[0-9]+$")

private fun KTypeRef.isKotlinReflectFunctionType(): Boolean =
    packageName == "kotlin.reflect" && KOTLIN_REFLECT_FUNCTION_TYPE_NAME.matches(simpleName)

// New `when` branch inside toScala3() (~line 519, next to the existing isKotlinFunctionType branch):
this.isKotlinReflectFunctionType() -> Scala3TypeRef(
    packageName = "kotlin.reflect",
    simpleName = "KFunction",
    typeArguments = listOf(mappedArguments.last()),
)
```

### Mapper-level unit test (RED-first, cheapest signal — mirrors `Scala3TypeMappingTest.kt`'s existing `FunctionN` tests verbatim)

Source: `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` already has this EXACT
shape for `kotlin.FunctionN` (lines 223-234, quoted above in Architecture Patterns) — a new sibling test for
this phase:
```kotlin
@Test
fun `a kotlin reflect KFunctionN type collapses to the real arity-less KFunction`() {
    val ref = KTypeRef(
        "kotlin.reflect", "KFunction1",
        typeArguments = listOf(KTypeRef("kotlin", "Int"), KTypeRef("kotlin", "Int")), // P1=Int, R=Int
    )
    assertNull(Scala3TypeMapping.unrepresentableReason(ref))
    val result = ref.toScala3()
    assertEquals("kotlin.reflect", result.packageName)
    assertEquals("KFunction", result.simpleName)
    assertEquals(listOf(Scala3TypeRef("scala", "Int")), result.typeArguments) // ONLY R kept
}
```

### Compiler-plugin acceptance test skeleton (KREFLECT-01, mirrors `CallableReferenceAcceptanceTest.kt`)

```kotlin
class KReflectFunctionTypeAcceptanceTest {
    // ... kotlinStdlibJar companion-object trick, identical to CallableReferenceAcceptanceTest ...

    @Test
    fun `a Kettle-derived KFunction1-typed member resolves and compiles from Scala 3`(@TempDir tmp: Path) {
        val src = """
            package kettle.sample.reflectfn
            fun square(x: Int): Int = x * x
            val squareRef: kotlin.reflect.KFunction1<Int, Int> = ::square
        """.trimIndent()
        val out = KettleEmittedClasspath.from(tmp, "ReflectFn.kt" to src)
        assertTrue(out.kettleWarnings.isEmpty())
        assertTrue(out.attribution.runtimeBacking.skipped.isEmpty())
        val consumerOut = Files.createDirectories(tmp.resolve("ReflectFnConsumer"))
        val compiled = ScalaOracle.compile(
            mapOf("ReflectFnConsumer.scala" to """
                package kettle.consumer.reflectfn
                object ReflectFnConsumer:
                  def run: Boolean = kettle.sample.reflectfn.ReflectFnKt.getSquareRef() != null
            """.trimIndent()),
            consumerOut, extraClasspath = listOf(out.classesDir, kotlinStdlibJar), options = listOf("-Werror"),
        )
        assertTrue(compiled.success, compiled.output)
    }
}
```
(Exact top-level-property accessor name/shape needs confirming against real kotlinc output at
implementation time — `KettleEmittedClasspath`'s own `.kettleWarnings`/compile failure will surface any
mismatch immediately, consistent with this project's own `kettle-red-first-stable-assertions` skill.)

### Consumer-path acceptance test skeleton (KREFLECT-01/02, self-compiled fixture, lives in `kettle-testkit`)

```kotlin
// kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KReflectConsumerAcceptanceTest.kt
private fun compileFixtureJar(tmp: Path, source: String, fileName: String): Path {
    val compilation = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin(fileName, source))
        compilerPluginRegistrars = emptyList()
        inheritClassPath = true
        workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
        jvmTarget = "21"
    }
    val result = compilation.compile()
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    // ... zip result.outputDirectory into a plain jar, exactly like PerUnitEmissionRobustnessTest ...
}

@Test
fun `KFunction1-typed member derives cleanly via the consumer-metadata-frontend path`(@TempDir tmp: Path) {
    val jar = compileFixtureJar(tmp, """ ... """, "ReflectFn.kt")
    val d = DerivedJarAssembler.assemble(plainJar = jar, classpath = listOf(kotlinStdlibJar), workRoot = tmp, outJar = tmp.resolve("out.jar"))
    check(d.frontEndDiagnostics.isEmpty())
    ConsumerJarOracle.assertRoundTrips(
        mapOf("Consumer.scala" to "..."), tmp.resolve("out"),
        DerivedJarResult(d.jar, d.skipped), "kettle.consumer....Consumer", "run", /* expected */ true,
    )
}
```

## State of the Art

| Old (spike-time) | Current (re-measured 2026-10-09) | Impact |
|---|---|---|
| `kettleKotlinVersion=2.4.0` assumed throughout the spike | `kettleKotlinVersion=2.4.20` (live `gradle.properties`) | No mechanism change; new test/Gradle code must read the version, never hardcode it |
| `RuntimeBackingKind` enum (Addendum): `CASE_CLASS`/`ENUM`/`PLAIN_ACCESSORS`/`DEFAULT_FORWARD`/`OPERATOR_ALIAS`/`CTOR_DEFAULT_FORWARD`/`SUSPEND_FORWARD`/`MODULE_FACADE` | Same 8 PLUS `DIRECT_BOX_BRIDGE`, `VALUE_CLASS`, `VALUE_CLASS_MEMBER_BRIDGE` (value-class work shipped since) | Still purely structural dispatch; conclusion ("zero type-based misfire") unchanged and now re-confirmed against the grown enum |
| Addendum's throwaway `kotlin-reflect-2.4.0.jar` sourced "from the Gradle distribution's own bundled copy" | No such jar needed if a proper Gradle detached configuration is added (this research's recommended wiring) | Avoids reaching into Gradle's own internals for a durable, permanent test |

## Open Questions

1. **Should the "parameter type of a `KFunctionN` is itself unrepresentable" edge case (Pitfall 4) be
   fixed in this phase, or explicitly deferred?**
   - What we know: today `unrepresentableReason` would wrongly refuse such a reference even though the
     collapsed type only needs `R` to be representable.
   - What's unclear: whether any realistic Kotlin source hits this (needs an unrepresentable TYPE used only
     as a `KFunctionN` parameter, never directly) — speculative, not demonstrated by the spike or this
     research.
   - Recommendation: defer; out of KREFLECT-01's literal scope ("maps to a valid, resolvable TASTY type
     reference" — not "every conceivable parameter-type shape"). Note it in the phase's own CLOSING summary
     if untouched.

2. **Where should KREFLECT-03's "kotlin-reflect.jar absent" and "present" legs each assert the rich surface
   (`.members`/`.parameters`/`.call(...)`) — one shared compiled Scala object run twice with different
   runtime classpaths, or two separately-compiled objects?**
   - What we know: the Addendum confirmed `KClass.getMembers()` is declared on the `KClass` INTERFACE
     itself (in `kotlin-stdlib`), so the identical Scala source compiles successfully with or without
     `kotlin-reflect.jar` on the classpath — only execution behavior differs.
   - Recommendation: one shared compiled object, executed twice via `ScalaOracle.invokeObjectMethod` with
     two different classpath lists (with/without `kotlinReflectJar`) — cheaper than compiling twice, and
     directly exercises the real "same bytecode, different runtime outcome" boundary the spike measured.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), `useJUnitPlatform()` — every module in this phase's scope already uses this |
| Config file | Per-module `build.gradle.kts` (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-testkit`) — no central config file |
| Quick run command | `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| KREFLECT-01 | `KFunctionN` type ref collapses to arity-less `kotlin.reflect.KFunction<R>` (mapper-level contract) | unit | `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` | ❌ Wave 0 (new test method, existing file) |
| KREFLECT-01 | A Kettle-derived `KFunction1/2`-typed member resolves+compiles from Scala, compiler-plugin path | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "KReflectFunctionTypeAcceptanceTest"` | ❌ Wave 0 (new file) |
| KREFLECT-01 | Same, consumer-metadata-frontend path | acceptance | `./gradlew :kettle-testkit:test --tests "KReflectConsumerAcceptanceTest"` | ❌ Wave 0 (new file) |
| KREFLECT-02 | `KPropertyN`/`KMutablePropertyN`/`KClass`/`KCallable`-typed members derive cleanly, zero `RuntimeBackingPass` misfire, both paths | acceptance | same two test files above, additional test methods | ❌ Wave 0 (extends the two new files above) |
| KREFLECT-03 | Rich `kotlin-reflect` surface works with the real jar, throws `KotlinReflectionNotSupportedError` without it | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "KReflectRichSurfaceAcceptanceTest"` | ❌ Wave 0 (new file + new Gradle wiring) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` (fast unit-level signal for the one real code change)
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] New test method in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` — covers KREFLECT-01's mapper-level contract
- [ ] New file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectFunctionTypeAcceptanceTest.kt` — covers KREFLECT-01/02 (compiler-plugin path)
- [ ] New file `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KReflectConsumerAcceptanceTest.kt` — covers KREFLECT-01/02 (consumer-metadata-frontend path)
- [ ] New file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt` — covers KREFLECT-03
- [ ] New Gradle detached configuration (`kotlinReflectProbe`) + wiring in `kettle-compiler-plugin/build.gradle.kts` — resolves the version-matched `kotlin-reflect.jar`, required before KREFLECT-03's test can run its "present" leg

## Sources

### Primary (HIGH confidence — read/measured directly in this session, 2026-10-09)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (full file, 540 lines) — exact
  `isKotlinFunctionType`/`toScala3`/`unrepresentableReason` shapes and line numbers quoted above
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` — exact unit-test shape to mirror
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt` (full file) — the named test-harness-shape precedent
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` (full file) — exact API
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (full file) — exact API
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (full file) — exact API
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` — the bare-kctfork-compile-to-jar pattern
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt`,
  `RequestBodyConsumerProofTest.kt` — self-contained and real-library consumer-path acceptance test shapes
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` — live dispatch, re-confirmed structural
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — grep, zero `kotlin.reflect` entries
- `kettle-consumer/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`,
  `kettle-compiler-plugin/build.gradle.kts`, `kettle-testkit/build.gradle.kts` (all read in full or targeted) —
  dependency direction, purity guards, existing Gradle-wiring precedents (`okhttpProbe`, `kctforkFixtureKt19/20`)
- `gradle.properties` — live `kettleKotlinVersion=2.4.20` (corrects the spike's `2.4.0`)
- Real `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` run — confirms
  only a stale, unmatched `kotlin-reflect:1.6.10` resolves transitively today
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 78 section), `.planning/STATE.md` (frontmatter + recent entries)

### Secondary (MEDIUM confidence)
- `.planning/research/kotlin-reflect-feasibility.md` — the prior spike this phase's scope is drawn from; HIGH
  confidence for its own measured JVM-level claims, but its literal Kotlin-version citations are now one
  patch-bump stale (see State of the Art table)

## Metadata

**Confidence breakdown:**
- Mapper change location/shape: HIGH — exact lines quoted from the live file, new branch structurally
  identical to an already-shipped, already-tested precedent
- Test harness APIs (`KettleEmittedClasspath`, `ScalaOracle`, `ConsumerJarOracle`, `DerivedJarAssembler`): HIGH — every signature quoted from a full file read, not inferred
- Module dependency-direction constraints (`kettle-consumer` can't see `ScalaOracle`): HIGH — stated explicitly in the module's own `build.gradle.kts` comment, cross-checked against actual dependency declarations
- Gradle wiring for `kotlin-reflect.jar`: HIGH — confirmed absent today via a real dependency-tree run; new wiring mirrors an exact existing pattern (`okhttpProbe`) rather than inventing a new one
- `RuntimeBackingPass` structural-dispatch claim: HIGH — re-confirmed directly against the live file, which has grown since the spike's own Addendum measured it

**Research date:** 2026-10-09
**Valid until:** ~30 days, or immediately upon any further `kettleKotlinVersion` bump (re-verify the exact
version string before implementation if this phase is picked up later)
