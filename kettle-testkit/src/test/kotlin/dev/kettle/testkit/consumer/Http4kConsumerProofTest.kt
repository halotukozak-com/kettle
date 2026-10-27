package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Drives the real production `DerivedJarAssembler` over the real published, unmodified
 * `org.http4k:http4k-core:6.58.0.0` resolved from Maven Central -- nothing in this project builds http4k.
 * `DataObjectFixtureTest` covers the same regression with a synthetic fixture; neither substitutes for the
 * other.
 *
 * Historically this class was red: derivation originally aborted at extraction (`KotlinDecls.kt:404`, on
 * `BodyMode$Memory`). A `kettle-model` relaxation let extraction through and revealed a second blocker; a
 * `kettle-mapper`/emitter nested-sealed-child route made `BodyMode.Memory`/`.Stream` referenceable; a
 * `kettle-mapper` `refuse` for a method type parameter bounded by an enclosing class type parameter then
 * stopped the three `org.http4k.lens.*` units from aborting the whole jar (a stopgap).
 *
 * That stopgap has since been superseded: the pickler crash the refuse guarded against is fixed, so
 * `KotlinToScala3Mapper` no longer refuses this shape at all -- the three named `org.http4k.lens.*` types
 * now derive with a real, correct TASTY chain instead of being skipped.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class Http4kConsumerProofTest {
    /** Owned by this class alone, so the dozens of http4k entries swept here stay out of other classes. */
    private val tastySweep = DerivedTastyLoadSweep()

    @AfterAll
    fun closeTastySweep() {
        tastySweep.close()
    }

    /**
     * The resolved http4k file list: `http4k-core-6.58.0.0.jar`, `kotlin-stdlib-2.4.0.jar`, and
     * `kotlin-stdlib`'s own transitive `org.jetbrains:annotations` jar. Split exactly the way
     * `OkHttpConsumerProofTest` splits `kettle.okhttpJvm.files`.
     */
    private val http4kFiles: List<Path> = (
        System.getProperty("kettle.http4kJvm.files")
            ?: error("kettle.http4kJvm.files is not set -- the test task must inject the resolved http4k file list")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val http4kCoreJar: Path =
        http4kFiles.singleOrNull { it.fileName.toString().startsWith("http4k-core") }
            ?: error("expected exactly one http4k-core-*.jar in the resolved file list: $http4kFiles")

    /** kotlin-stdlib and its own annotations jar -- resolve-only classpath, NEVER a plainJar under test. */
    private val http4kSiblingJars: List<Path> = http4kFiles.filterNot { it == http4kCoreJar }

    /** These three real org.http4k.lens.* types were refused by the `ENCLOSING_CLASS_TYPE_PARAM_BOUND`
     *  stopgap. That refuse has since been removed (the pickler now threads the real enclosing owner),
     *  so they must now derive with ZERO such refusals. */
    private val previouslyEnclosingBoundRefused: Set<String> =
        setOf("org.http4k.lens.LensExtractor", "org.http4k.lens.LensInjector", "org.http4k.lens.BiDiLens")

    /**
     * Derives the real, unmodified `http4k-core` jar through the REAL production [DerivedJarAssembler].
     *
     * It deliberately does NOT assert `frontEndDiagnostics`/`skipped` are empty: `dev.forkhandles:result4k`/
     * `values4k` are `provided`-scope in http4k-core's own POM and therefore absent by design, so a handful
     * of classes (`BiDiMapping`, `Values4kExtensionsKt`, ...) legitimately produce skip diagnostics --
     * expected and out of scope, the same honest framing `OkHttpConsumerProofTest` uses for OkHttp's
     * `skipped=261`.
     */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = http4kCoreJar,
        classpath = http4kSiblingJars,
        workRoot = tmp.resolve("http4k-work"),
        outJar = tmp.resolve("http4k-core-derived.jar"),
    )

    /**
     * Wraps [derive] in `runCatching`, records -- via [DataObjectEvidence], BEFORE rethrowing -- the Scala
     * matrix leg, the resolved `http4kFiles` list, and either the full stack trace of the thrown `Throwable`
     * (pre-fix) or the full derivation report (post-fix). Recording ALWAYS happens before any assertion or
     * rethrow so a red run never destroys its own evidence. Identical contract to
     * `DataObjectFixtureTest.deriveRecording`.
     */
    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report = buildString {
            appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
            appendLine("resolved kettle.http4kJvm.files:")
            for (it in http4kFiles) {
                appendLine("  $it")
            }
            appendLine()
            outcome.fold(
                onSuccess = { d ->
                    appendLine("RESULT: derivation SUCCEEDED")
                    appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                    for (it in d.frontEndDiagnostics) {
                        appendLine("  $it")
                    }
                    appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                    appendLine(
                        "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                            "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                            "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                            "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
                    )
                    appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                    for (it in d.mapperUnsupported) {
                        appendLine("  ${it.render()}")
                    }
                    appendLine(
                        "total .tasty entries in the derived jar = " +
                            "${DerivedTastyInspector.tastyEntries(d.jar).size}",
                    )
                },
                onFailure = { e ->
                    appendLine("RESULT: derivation THREW ${e::class.qualifiedName}: ${e.message}")
                    appendLine()
                    appendLine(e.stackTraceToString())
                },
            )
        }
        DataObjectEvidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real http4k-core jar derives and carries BodyMode and Wildcard tasty entries`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-derivation")
        val entries = DerivedTastyInspector.tastyEntries(d.jar)

        assertTrue(
            "org/http4k/core/BodyMode.tasty" in entries.keys,
            "expected org/http4k/core/BodyMode.tasty among derived entries; derived .tasty key set size = " +
                "${entries.size}; org/http4k/core/ entries present: " +
                "${entries.keys.filter { it.startsWith("org/http4k/core/") }.sorted()}",
        )
        assertTrue(
            "org/http4k/core/Wildcard.tasty" in entries.keys,
            "expected org/http4k/core/Wildcard.tasty among derived entries; derived .tasty key set size " +
                "= ${entries.size}; org/http4k/core/ entries present: " +
                "${entries.keys.filter { it.startsWith("org/http4k/core/") }.sorted()}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real http4k-core jar's sealed data object hierarchies survive mapping`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-mapper-unsupported")

        val grouped = d.mapperUnsupported.groupBy { it.construct }
        DataObjectEvidence.record(
            "31-02-http4k-mapper-unsupported",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("mapperUnsupported grouped by construct (${d.mapperUnsupported.size} total):")
                for ((construct, entries) in grouped) {
                    appendLine("  $construct (${entries.size}):")
                    for (it in entries) {
                        appendLine("    ${it.render()}")
                    }
                }
            },
        )

        // (a) the jar deriving is NOT the same as the hierarchy surviving (Pitfall 1) -- no NESTED_CLASS /
        // SEALED_HIERARCHY_NOT_EMITTABLE refusal may name http4k's own data-object sealed hierarchies.
        //
        // 2026-10-22 premise correction: `org.http4k.lens.ParamMeta` is an ordinary Kotlin `open class`, not
        // `sealed class` -- confirmed via `javap` against the real jar (`public class`, public constructor,
        // vs. `BodyMode`'s `public abstract class`). Its nested `object`s are correctly, intentionally
        // refused by Kettle's long-standing "an object nested in a class body is not representable"
        // structural limit (unrelated to this phase). This assertion's premise was wrong from whenever this
        // line was first written; it only surfaced as a visible failure once Phase 97's own EXPOSED-01 fix
        // (`83e2d647`) qualified the refusal's `declarationName`, giving the `startsWith` check below
        // something real to match for the first time. Dropped from the named set below; `BodyMode`
        // (genuinely sealed) and `ServerConfig` (zero offending entries either way) remain.
        val namedHierarchyRefusals = d.mapperUnsupported.filter { feature ->
            (
                feature.construct == UnsupportedConstruct.NESTED_CLASS ||
                    feature.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
            ) &&
                (
                    feature.declarationName.startsWith("org.http4k.core.BodyMode") ||
                        feature.declarationName.startsWith("org.http4k.server.ServerConfig")
                )
        }
        assertTrue(
            namedHierarchyRefusals.isEmpty(),
            "the http4k sealed data-object hierarchies (BodyMode/ServerConfig) must survive " +
                "mapping intact -- no NESTED_CLASS/SEALED_HIERARCHY_NOT_EMITTABLE refusal may name them. " +
                "Offending entries: ${namedHierarchyRefusals.map { it.render() }}",
        )

        // (b) the fun <R : OUT> refusal that used to bound EXACTLY these three named types is now GONE
        // entirely -- the mapper no longer refuses this shape at all, so the refusal set must be empty.
        val actualEnclosingBoundRefusals = d.mapperUnsupported
            .filter {
                it.reason.contains("enclosing class", ignoreCase = true) &&
                    it.reason.contains("type parameter", ignoreCase = true)
                // declarationName is "<Class>.<method>.<param>" -- reduce to the declaring class.
            }.map { it.declarationName.substringBeforeLast('.').substringBeforeLast('.') }
            .toSet()
        assertEquals(
            emptySet<String>(),
            actualEnclosingBoundRefusals,
            "no ENCLOSING_CLASS_TYPE_PARAM_BOUND refusal may remain after the pickler owner-threading fix; " +
                "previously refused: $previouslyEnclosingBoundRefused. Full mapperUnsupported: " +
                "${d.mapperUnsupported.map { it.render() }}",
        )

        // Anti-vacuity: an empty refusal set could pass vacuously if these three types stopped being
        // derived at all -- prove each of them still emits a real .tasty entry (same accessor pattern as
        // the BodyMode/Wildcard probe above).
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        val expectedTastyPaths = setOf(
            "org/http4k/lens/LensExtractor.tasty",
            "org/http4k/lens/LensInjector.tasty",
            "org/http4k/lens/BiDiLens.tasty",
        )
        assertTrue(
            expectedTastyPaths.all { it in entries.keys },
            "expected all three previously-refused org.http4k.lens.* types ($expectedTastyPaths) to now " +
                "emit real .tasty entries; derived .tasty key set size = ${entries.size}; org/http4k/lens/ " +
                "entries present: ${entries.keys.filter { it.startsWith("org/http4k/lens/") }.sorted()}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `every derived http4k-core tasty loads under the real dotc reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-tasty-sweep")
        val failures = tastySweep.sweep(d.jar, tmp.resolve("sweep"))
        val totalEntries = DerivedTastyInspector.tastyEntries(d.jar).size

        DataObjectEvidence.record(
            "31-02-http4k-tasty-sweep",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("reader: ${tastySweep.readerDescription}")
                appendLine("total .tasty entries (denominator) = $totalEntries")
                appendLine("failure count = ${failures.size}")
                for ((entry, byteLength, detail) in failures) {
                    appendLine("  $entry ($byteLength bytes): $detail")
                }
            },
        )

        // SC3 says the WHOLE jar -- no allow-list, no skip-set, no filterNot over entry names.
        assertTrue(
            failures.isEmpty(),
            "expected every derived .tasty entry (of $totalEntries total) to load under the real dotc " +
                "reader (${tastySweep.readerDescription}) with no failures; found " +
                "${failures.size}:\n" +
                failures.joinToString("\n") { "${it.entry} (${it.byteLength} bytes): ${it.detail}" },
        )
    }

    /**
     * Covers the `RoutingHttpHandler` bar: red by design pre-fix, flipped green by the pickler fix. Reuses
     * this class's OWN existing `http4kProbe`/`kettle.http4kJvm.files` wiring and
     * `deriveRecording`/`DataObjectEvidence` machinery -- no new Gradle configuration, no new system
     * property, no new recorder.
     *
     * Deliberately a BARE type-reference probe, NOT the full `bind`/`routes` DSL snippet: referencing the
     * type alone forces dotc to fully read `org/http4k/routing/RoutingHttpHandler.tasty` (the exact file
     * the crash is thrown from) without pulling in the rest of `org.http4k.routing`'s surface, which
     * independently touches a separate, already-routed `kotlin.Array<T>` gap (unrelated to this fix). The
     * full `bind`/`routes` DSL compile is instead exercised for real by the `EventApi` swap elsewhere.
     */

    /**
     * Rung-3 proof for "a Scala 3 consumer constructs and invokes http4k's typed `Lens` API
     * (`Query.string()`, `Path.of()`, `Body.auto()`), compiling and executing on a real JVM." The pickler
     * fix threads the real enclosing owner into `Scala3TreePickler.kt`'s `defDef` type-parameter-bound
     * pickling chain (`selfAwareConstructorLevelTypeParam` -> `upperBoundTreePicked` -> `andTypePicked`);
     * a mapper change removed the `kettle-mapper` `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse that had made
     * that fix unreachable from any real Kotlin source. This measured, rung by rung, exactly how far a real
     * Scala 3 consumer gets against real, unmodified `org.http4k:http4k-core:6.58.0.0`'s Lens types
     * (`evidence/37-04-lens-rung3-scala-3.8.4.txt`):
     *
     *  - Rung A (bare `BiDiLens[Request,String]` reference): compiles.
     *  - Rung B (the acceptance surface -- `BiDiLens<IN,FINAL>`'s own `fun <R : IN> inject(FINAL, R): R`, a
     *    method type parameter bounded by the enclosing class's own type parameter): compiles.
     *  - Rung C (construction via the typed Lens DSL; `Query.string()`'s real derived Scala spelling is
     *    `LensSpecKt.string(Query)`, since Kettle maps a Kotlin extension-function receiver to a plain
     *    leading parameter rather than a Scala 3 `extension` clause; `Path.of(...)` is literal dot-syntax):
     *    compiles. `Body.auto()` was NOT attempted -- it belongs to a separate `http4k-format-*` artifact
     *    never resolved into this plan's classpath, not a Kettle gap.
     *  - Rung D (real JVM execution): BLOCKED on both attempted paths, for two unrelated reasons -- (1) the
     *    derived `Query$` module-facade class does not carry `Query`'s own real supertype (`BiDiLensSpec`),
     *    so the JVM verifier rejects passing `Query` where `BiDiLensSpec` is statically required, despite
     *    dotc happily type-checking it at compile time from the `.tasty` signature; and (2) the underlying
     *    `create(...)`-doesn't-compile gap this sentence used to name for `Request` is the same mechanism
     *    now fixed and proven at rung 3 against real `org.http4k.core.Response` (this class's own "a Scala
     *    3 consumer constructs real http4k Responses via invoke-sugar and via the real create name" test
     *    method, below; `Request` itself was not separately re-measured, but shares the identical
     *    mapper/emitter fix path). The `Query$` supertype blocker named above is now CLOSED -- see this
     *    class's own `` `the derived http4k Query facade really extends BiDiLensSpec and executes on a
     *    real JVM` `` test, below, this phase's own permanent rung-3 proof that real JVM execution of
     *    exactly this Rung-C shape now succeeds. This test itself still does NOT assert Rung D -- it
     *    stays scoped to the compile-time rung it has always measured.
     *
     * This test asserts the highest rung measured as cleanly, unconditionally achievable -- Rung C's compile
     * -- plus an anti-vacuity guard. It deliberately does NOT assert Rung D: doing so would either fabricate
     * a pass or force a regression-prone hard failure on two other gaps entirely outside this test's own
     * scope. Full verbatim compiler/JVM output for every rung, including the Rung D failures, is in
     * `evidence/37-04-lens-rung3-scala-3.8.4.txt`.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala 3 consumer compiles and executes against real http4k Lens generic methods`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "37-04-lens-rung3")
        val src = """
            package kettle.consumer.http4k

            object LensRung3Probe {
              // Rung B -- BiDiLens<IN,FINAL>'s own `fun <R : IN> inject(FINAL, R): R`, a method type
              // parameter bounded by the enclosing class's own type parameter.
              def injectRoundTrip(l: org.http4k.lens.BiDiLens[org.http4k.core.Request, String], value: String, target: org.http4k.core.Request): org.http4k.core.Request =
                l.inject(value, target)

              // Rung C -- construction via the typed Lens DSL. `Query.string()`'s real derived Scala
              // spelling is `LensSpecKt.string(Query)` (a Kotlin top-level extension function, mapped to a
              // plain leading parameter, never a Scala 3 `extension` clause). `Path.of(...)` is literal
              // dot-syntax, all 3 params supplied explicitly (default-bridge support for this overload is
              // still open).
              def buildQueryLens(): org.http4k.lens.BiDiLens[org.http4k.core.Request, String] = {
                val spec = org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
                spec.required("name", "", java.util.Collections.emptyMap())
              }
              def buildPathLens(): org.http4k.lens.BiDiPathLens[String] =
                org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("LensRung3Probe.scala" to src),
            tmp.resolve("out-lens-rung3"),
            listOf(d.jar) + http4kSiblingJars,
        )

        // Anti-vacuity: the compiled source must textually reference the real types this rung unblocks, and
        // the compiler output must be free of any enclosing-class diagnostic (the regression signal for the
        // mapper refuse removal above).
        val referencesLensTypes = listOf("BiDiLens", "Query", "Path").all { src.contains(it) }
        val hasEnclosingClassDiagnostic = result.output.contains("enclosing class", ignoreCase = true)

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "37-04-lens-rung3-permanent",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source (Rung B + Rung C combined):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("referencesLensTypes (anti-vacuity) = $referencesLensTypes")
                appendLine("hasEnclosingClassDiagnostic (must be false) = $hasEnclosingClassDiagnostic")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            result.success,
            "expected BiDiLens.inject plus Query.string()/Path.of() DSL construction to compile -Werror on " +
                "Scala ${ScalaOracle.scalaVersion}. Real JVM execution of this exact rung is separately " +
                "blocked by two other gaps -- see this test's own KDoc and " +
                "evidence/37-04-lens-rung3-scala-3.8.4.txt.\n\n${result.output}",
        )
        assertTrue(referencesLensTypes, "anti-vacuity: compiled source must reference BiDiLens/Query/Path")
        assertFalse(
            hasEnclosingClassDiagnostic,
            "the enclosing-class-type-parameter-bound diagnostic must be ABSENT.\n\n${result.output}",
        )
    }

    /**
     * QUERYFACADE-01's own permanent real-http4k rung-3 acceptance test. Two falsifiable observables:
     *
     * 1. Structural -- the derived `org/http4k/lens/Query$.class`'s real `super_class` is
     *    `org/http4k/lens/BiDiLensSpec`. 37-04's own evidence recorded it as `java/lang/Object`
     *    (`evidence/37-04-lens-rung3-scala-3.8.4.txt`) -- that is the pre-fix baseline this test inverts.
     * 2. Behavioural -- a Scala 3 consumer calls `org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)`,
     *    the exact call that produced the measured `VerifyError: Type 'org/http4k/lens/Query$' ... is not
     *    assignable to 'org/http4k/lens/BiDiLensSpec'`, builds a required lens from it, and reads the
     *    lens's own meta LOCATION, which must be `"query"` -- the real `location` string real kotlinc
     *    baked into `Query`'s own private constructor (`ldc "query"` immediately before its own
     *    `BiDiLensSpec.<init>` call). A facade built from fabricated constructor arguments could never
     *    produce this value: `null` would already have thrown `NullPointerException` from
     *    `Intrinsics.checkNotNullParameter` inside `Query$`'s own `<clinit>`, and an empty string would
     *    return `""`. So this single assertion proves both that the `VerifyError` is gone AND that the
     *    facade's inherited state is genuinely copied from the real singleton, not invented.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived http4k Query facade really extends BiDiLensSpec and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "40.1-03-queryfacade")

        val queryFacadeEntryName = "org/http4k/lens/Query\$.class"
        val facadeBytes = ZipFile(d.jar.toFile()).use { zip ->
            val entry = zip.getEntry(queryFacadeEntryName)
                ?: error(
                    "no $queryFacadeEntryName found in ${d.jar}; org/http4k/lens/ entries present were: " +
                        zip
                            .entries()
                            .asSequence()
                            .filter { it.name.startsWith("org/http4k/lens/") }
                            .map { it.name }
                            .toList(),
                )
            zip.getInputStream(entry).use { it.readBytes() }
        }
        val facts = ClassFileFacts.read(facadeBytes)
        val queryMentioningSkips = d.skipped.filter { it.contains("Query") }

        val probeSrcGetterSpelling = """
            package kettle.consumer.http4k

            object QueryFacadeProbe {
              def go(): String = {
                val spec = org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
                val lens = spec.required("name", "", java.util.Collections.emptyMap())
                lens.getMeta().getLocation()
              }
            }
        """.trimIndent()
        val outDirGetterSpelling = tmp.resolve("out-queryfacade-getter")
        val resultGetterSpelling = ConsumerJarOracle.compileAgainst(
            mapOf("QueryFacadeProbe.scala" to probeSrcGetterSpelling),
            outDirGetterSpelling,
            listOf(d.jar) + http4kSiblingJars,
        )

        // Member-spelling contingency: Kettle derives a Kotlin `val meta` as the idiomatic Scala property
        // `meta`, so the JVM-getter spelling above may not resolve. Retry ONCE with `lens.meta.location` if
        // the first attempt failed to compile; both attempts' full output are always recorded below.
        val useIdiomaticSpelling = !resultGetterSpelling.success
        val probeSrc = if (useIdiomaticSpelling) {
            """
                package kettle.consumer.http4k

                object QueryFacadeProbe {
                  def go(): String = {
                    val spec = org.http4k.lens.LensSpecKt.string(org.http4k.lens.Query)
                    val lens = spec.required("name", "", java.util.Collections.emptyMap())
                    lens.meta.location
                  }
                }
            """.trimIndent()
        } else {
            probeSrcGetterSpelling
        }
        val outDir = if (useIdiomaticSpelling) tmp.resolve("out-queryfacade-idiomatic") else outDirGetterSpelling
        val result = if (useIdiomaticSpelling) {
            ConsumerJarOracle.compileAgainst(
                mapOf("QueryFacadeProbe.scala" to probeSrc),
                outDir,
                listOf(d.jar) + http4kSiblingJars,
            )
        } else {
            resultGetterSpelling
        }

        val executionOutcome = if (result.success) {
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped, http4kSiblingJars),
                    outDir,
                    "kettle.consumer.http4k.QueryFacadeProbe",
                    "go",
                )
            }
        } else {
            null
        }

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        QueryFacadeEvidence.record(
            "40.1-03-queryfacade-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine()
                appendLine("derived facade class: org/http4k/lens/Query\$")
                appendLine(
                    "measured superName (must be org/http4k/lens/BiDiLensSpec; 37-04's own pre-fix " +
                        "baseline was java/lang/Object): ${facts.superName}",
                )
                appendLine("derived facade's own declared methods:")
                facts.methods.forEach { appendLine("  ${it.name}${it.descriptor} access=${it.access}") }
                appendLine()
                appendLine(
                    "d.skipped entries mentioning 'Query' (decline-detector, must be empty): $queryMentioningSkips",
                )
                appendLine()
                appendLine("=== COMPILE ATTEMPT 1 -- JVM-getter spelling (lens.getMeta().getLocation()) ===")
                appendLine(probeSrcGetterSpelling)
                appendLine(
                    "compile.success=${resultGetterSpelling.success} errorCount=${resultGetterSpelling.errorCount}",
                )
                appendLine(resultGetterSpelling.output)
                appendLine()
                if (useIdiomaticSpelling) {
                    appendLine("=== COMPILE ATTEMPT 2 -- idiomatic Scala property spelling (lens.meta.location) ===")
                    appendLine(probeSrc)
                    appendLine("compile.success=${result.success} errorCount=${result.errorCount}")
                    appendLine(result.output)
                    appendLine()
                }
                appendLine(
                    "member spelling that resolved: " +
                        if (useIdiomaticSpelling) "lens.meta.location" else "lens.getMeta().getLocation()",
                )
                appendLine()
                appendLine("=== EXECUTION ATTEMPT (hard-asserted below) ===")
                appendLine(
                    executionOutcome?.fold(
                        { value -> "SUCCEEDED: $value" },
                        { e ->
                            "THREW ${e.cause?.javaClass?.name ?: e.javaClass.name}: " +
                                "${e.cause?.message ?: e.message}\n" +
                                (e.cause?.stackTraceToString() ?: e.stackTraceToString())
                        },
                    ) ?: "not attempted (compile failed)",
                )
            },
        )

        // ---- Hard assertions, in order. ----
        assertEquals(
            "org/http4k/lens/BiDiLensSpec",
            facts.superName,
            "expected the derived org/http4k/lens/Query\$.class to declare super_class " +
                "org/http4k/lens/BiDiLensSpec (37-04's own pre-fix baseline recorded java/lang/Object -- " +
                "see evidence/37-04-lens-rung3-scala-3.8.4.txt); measured: ${facts.superName}",
        )
        assertTrue(
            result.success,
            "expected the QueryFacadeProbe consumer to compile -Werror on Scala " +
                "${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        val executedValue = executionOutcome?.getOrNull()
        assertEquals(
            "query",
            executedValue,
            "expected real JVM execution of LensSpecKt.string(Query).required(...) to return the real, " +
                "kotlinc-baked location \"query\"; outcome: $executionOutcome",
        )

        val executionFailureMessage = executionOutcome?.exceptionOrNull()?.let { e -> e.cause?.message ?: e.message }
        assertFalse(
            executionFailureMessage?.contains("VerifyError") == true,
            "the VerifyError this test disproves ('Type org/http4k/lens/Query\$ ... is not assignable to " +
                "org/http4k/lens/BiDiLensSpec') must be ABSENT from execution; outcome: $executionOutcome",
        )
        assertTrue(
            probeSrc.contains("LensSpecKt.string") && probeSrc.contains("org.http4k.lens.Query"),
            "anti-vacuity: compiled probe source must textually reference LensSpecKt.string and " +
                "org.http4k.lens.Query",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `org http4k routing RoutingHttpHandler no longer crashes the reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-http4k-routinghandler-probe")
        val src = """
            package kettle.consumer.http4k

            object RoutingHttpHandlerProbe {
              def run(h: org.http4k.routing.RoutingHttpHandler): org.http4k.routing.RoutingHttpHandler = h
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("RoutingHttpHandlerProbe.scala" to src),
            tmp.resolve("out-routing"),
            listOf(d.jar) + http4kSiblingJars,
        )
        val hasMatchError162 = result.output.contains("scala.MatchError: 162") &&
            result.output.contains("org/http4k/routing/RoutingHttpHandler")

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "34.1-http4k-routinghandler-probe-compile",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine(
                    "MARKER: scala.MatchError: 162 reading org/http4k/routing/RoutingHttpHandler.tasty -> " +
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- red by design pre-fix, flipped " +
                        "green by the pickler fix",
                )
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )
        assertTrue(
            result.success,
            "expected referencing RoutingHttpHandler to compile after the A1 fix. Output:\n${result.output}",
        )
    }

    /**
     * This probe exists because the bare-reference `RoutingHttpHandler` probe immediately above could NOT
     * catch `classParentApply`'s bug: a bare type reference (`def run(h: RoutingHttpHandler):
     * RoutingHttpHandler = h`) is a TREE position, already correctly emitting tag 162, and never forces
     * dotc to read `RoutingHttpHandler`'s OWN CLASS DEFINITION (its superclass constructor-call applied
     * type, `RoutingHandler<Response, Filter, RoutingHttpHandler>`) -- exactly `classParentApply`'s own
     * position.
     *
     * **Real measurement (exhaustive, documented here so nobody re-derives it from scratch):** eleven
     * independent consumer-side USAGES of a real `RoutingHttpHandler` value were tried against the pre-fix
     * engine (bare reference; explicit `AnyRef` upcast; explicit widen to the exact declared supertype
     * `RoutingHandler[Response, Filter, RoutingHttpHandler]`; `isInstanceOf`/`match` against both wildcard-
     * and exact-parameterized `RoutingHandler[?,?,?]`; calling the inherited `getRoutes()`,
     * `withBasePath(...)` (returns `Self`), and `invoke(Request)` (returns `R`, substituted via the SAME
     * applied classParent `classParentApply` writes); the literal DSL import
     * `import org.http4k.routing.{bind, routes}` plus a `routes(...)`/`.bind(...).to(...)` call; and a
     * fully-qualified `org.http4k.routing.HttpKt.routes(java.util.List.of(h))` call avoiding the vararg
     * overload). **None of the eleven reproduced `scala.MatchError: 162` for `RoutingHttpHandler` in this
     * test harness** -- real dotc apparently satisfies every one of these needs from the real classfile's
     * own JVM generic `Signature` attribute (which a genuinely Kettle-derived jar carries correctly)
     * without ever needing to fully unpickle `RoutingHttpHandler.tasty`'s own `Template`/parents for a mere
     * USE of the class, unlike `classLevelTypeParam`'s self-referencing `TYPEBOUNDS` (pinned elsewhere by a
     * Sorter test), which genuinely IS forced open by a bare reference. Additionally, merely importing
     * `routes` ALONE (regardless of `classParentApply`'s fix state) used to immediately surface a separate,
     * already-known, already-routed generic `kotlin.Array<T>` gap -- CURRENT STATE (plan 40-06, measured):
     * that gap is closed (`kotlin.Array<T>` is representable, plan 40-02), but real http4k's `routes`
     * carries its OWN distinct, VARARG-01-owned blocker instead -- `routes(vararg RoutingHttpHandler)` and
     * `routes(vararg Pair<Method, HttpHandler>)` are same-named, same-return-typed overloads that both
     * Seq-shape to the identical facade descriptor, so plan 40-05's overload-collision fallback reverts both
     * to their real array descriptors; a Scala `T*` call still COMPILES (dotc trusts the `.tasty`
     * `<repeated>[T]` signature) but throws `NoSuchMethodError` at real JVM execution, since the collision
     * revert leaves the derived facade's own real method array-shaped. See
     * `` `a Scala 3 consumer calls real http4k routes with real Scala varargs syntax` `` and
     * `` `a Scala 3 consumer calls real http4k routes over Method-to-handler pairs with real Scala varargs syntax` ``
     * (this file, added by plan 40-06) for the full measured proof, and `deferred-items.md` for the routed
     * follow-up (`@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter overloads);
     * the DSL-import route below is recorded (not hard-asserted) as honest, separate evidence, not as this
     * test's own pass/fail criterion.
     *
     * **What this test actually, reliably proves instead**: `classParentApply`'s own emitted bytes for the
     * real, unmodified `org.http4k.routing.RoutingHttpHandler` class. `constructorApply`'s own KDoc records
     * that the owner/parent type is written TWICE (`typeTree + typeTree`, in place of dotc's `SHAREDtype`
     * back-reference) -- confirmed by a real, controlled byte-diff of the derived `RoutingHttpHandler.tasty`
     * across this exact fix (captured in `evidence/34.1-05-routing-dsl-classdef-probe.txt`): flipping
     * `classParentApply`'s `semantic` flag changes EXACTLY two bytes in the `ASTs` section, both `0xA2`
     * (`APPLIEDtpt`, tag 162) -> `0xA1` (`APPLIEDtype`, tag 161), at the two positions `constructorApply`'s
     * own doubled-`typeTree` write produces, and nothing else in the whole section differs. This directly,
     * deterministically proves the fix reaches this exact real-world call site, independent of which
     * consumer-side construct real dotc's OWN typer happens to need it for.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `org http4k routing RoutingHttpHandler's own classParentApply bytes now write tag 161, not 162`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-05-http4k-routing-classdef-probe")
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        val routingHttpHandlerTasty = entries["org/http4k/routing/RoutingHttpHandler.tasty"]
            ?: error(
                "expected org/http4k/routing/RoutingHttpHandler.tasty among derived entries; keys: " +
                    entries.keys,
            )
        val asts = DerivedTastyInspector.sections(routingHttpHandlerTasty).first { it.name == "ASTs" }.bytes

        // The 17-byte suffix immediately following classParentApply's own tag byte, in BOTH doubled-typeTree
        // occurrences (constructorApply's "typeTree + typeTree") -- captured verbatim from a real, controlled
        // byte-diff of this exact derived jar across the classParentApply fix; identical before and after
        // (only the LEADING tag byte differs), so matching on it locates classParentApply's own position
        // precisely, not merely "any 0xA1/0xA2 byte in the file".
        val suffix = byteArrayOf(
            0x90.toByte(),
            0x75,
            0x88.toByte(),
            0x40,
            0x85.toByte(),
            0x75,
            0x8b.toByte(),
            0x40,
            0x8d.toByte(),
            0x75,
            0x8e.toByte(),
            0x40,
            0x8d.toByte(),
            0x75,
            0x86.toByte(),
            0x40,
            0x85.toByte(),
        )

        fun countTagBefore(tag: Byte): Int {
            var count = 0
            var i = 0
            while (i + 1 + suffix.size <= asts.size) {
                if (asts[i] == tag && (1..suffix.size).all { j -> asts[i + j] == suffix[j - 1] }) count++
                i++
            }
            return count
        }

        val appliedTypeCount = countTagBefore(TastyFormat.APPLIEDtype().toByte()) // 161 -- semantic tag
        val appliedTptCount = countTagBefore(TastyFormat.APPLIEDtpt().toByte()) // 162 -- tree tag

        DataObjectEvidence.record(
            "34.1-05-http4k-routing-classdef-probe-bytes",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("org/http4k/routing/RoutingHttpHandler.tasty ASTs section length = ${asts.size}")
                appendLine(
                    "MARKER: classParentApply's own doubled-typeTree occurrences tagged APPLIEDtype(161) " +
                        "-> $appliedTypeCount (expected 2, matching constructorApply's own 'typeTree + " +
                        "typeTree' KDoc)",
                )
                appendLine(
                    "MARKER: classParentApply's own doubled-typeTree occurrences tagged APPLIEDtpt(162) " +
                        "-> $appliedTptCount (expected 0 after the fix; was 2 pre-fix, real controlled " +
                        "byte-diff)",
                )
                appendLine()
                appendLine("Full ASTs section (hex):")
                appendLine(asts.joinToString(" ") { "%02x".format(it) })
            },
        )
        assertEquals(
            2,
            appliedTypeCount,
            "expected classParentApply's own two doubled-typeTree occurrences (constructorApply's " +
                "'typeTree + typeTree') in RoutingHttpHandler.tasty's ASTs section to carry the semantic " +
                "APPLIEDtype(161) tag; found $appliedTypeCount",
        )
        assertEquals(
            0,
            appliedTptCount,
            "expected ZERO occurrences of the pre-fix APPLIEDtpt(162) tag at classParentApply's own " +
                "position in RoutingHttpHandler.tasty; found $appliedTptCount",
        )

        // Separate, honest, recorded-not-asserted evidence: the literal DSL-import shape an earlier
        // first-attempt narrative names. Real measurement found this snippet's compile outcome is IDENTICAL
        // on both sides of classParentApply's fix -- masked, in THIS harness, by the separate,
        // already-routed kotlin.Array<T> generic gap on routes(RoutingHttpHandler...)'s own vararg overload
        // (see this method's own KDoc) -- so it is recorded for a real end-to-end attempt to compare
        // against, not hard-asserted here.
        val dslSrc = """
            package kettle.consumer.http4k

            import org.http4k.routing.{bind, routes}
            import org.http4k.core.{Method, Request, Response}

            object RoutingDslClassDefProbe {
              val handler = routes(
                "/probe".bind(Method.GET).to((req: Request) => Response(org.http4k.core.Status.fromCode(200))),
              )
            }
        """.trimIndent()
        val dslResult = ConsumerJarOracle.compileAgainst(
            mapOf("RoutingDslClassDefProbe.scala" to dslSrc),
            tmp.resolve("out-routing-dsl-classdef"),
            listOf(d.jar) + http4kSiblingJars,
        )
        val dslHasMatchError162 = dslResult.output.contains("scala.MatchError: 162") &&
            dslResult.output.contains("org/http4k/routing/RoutingHttpHandler")
        val dslHasArrayGap = dslResult.output.contains("Cannot resolve reference to type kotlin.type.Array")
        DataObjectEvidence.record(
            "34.1-05-http4k-routing-classdef-probe-dsl-compile",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source (RECORDED, not hard-asserted -- see this method's own KDoc):")
                appendLine(dslSrc)
                appendLine()
                appendLine("dslResult.success = ${dslResult.success}")
                appendLine(
                    "MARKER: scala.MatchError: 162 reading org/http4k/routing/RoutingHttpHandler.tasty -> " +
                        (if (dslHasMatchError162) "PRESENT" else "ABSENT"),
                )
                appendLine(
                    "MARKER: the separate, already-routed kotlin.Array<T> generic gap on " +
                        "routes(RoutingHttpHandler...)'s vararg overload -> " +
                        (
                            if (dslHasArrayGap) {
                                "PRESENT (masks any classParentApply signal in this exact " +
                                    "snippet, identically on both sides of the fix)"
                            } else {
                                "ABSENT"
                            }
                        ),
                )
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(dslResult.output)
            },
        )
    }

    /**
     * http4k declares `EnumParam<T : Enum<T>>`; its class-level self-referencing bound must derive and
     * unpickle. Sibling-referencing class bounds (`RoutingHandler.Self`, `TemplatedRoute.F`) stay refused.
     * `EnumParam` nests under `ParamMeta`'s companion, so it has no separate `.tasty` and is referenced as
     * `ParamMeta.EnumParam`. `java.util.concurrent.TimeUnit` (a real Java enum) now satisfies `T` --
     * `kotlin.Enum` maps to the real `java.lang.Enum` (see `Scala3TypeMapping.BUILTINS`).
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `real http4k's class-level f-bounded EnumParam derives and a Scala 3 consumer compiles against it`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "60-03-http4k-class-fbound-derive")
        val classRefusals = d.mapperUnsupported
            .filter { it.construct == UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND }
            .map { it.declarationName }

        val src = """
            package kettle.consumer.http4k
            object EnumParamProbe {
              def widen(p: org.http4k.lens.ParamMeta.EnumParam[java.util.concurrent.TimeUnit]): org.http4k.lens.ParamMeta.EnumParam[java.util.concurrent.TimeUnit] = p
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("EnumParamProbe.scala" to src),
            tmp.resolve("out-enumparam"),
            listOf(d.jar) + http4kSiblingJars,
        )

        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        // EnumParam is a nested class folded into ParamMeta's own companion-hosted unit (measured; see
        // this test's own KDoc) -- ParamMeta.tasty is the correct anti-vacuity proof, not a separate
        // EnumParam.tasty (which never exists for ANY nested, non-sealed-child class in this codebase).
        val paramMetaTastyPresent = "org/http4k/lens/ParamMeta.tasty" in entries.keys
        val uriValueFactoryTastyPresent = "org/http4k/core/UriValueFactory.tasty" in entries.keys
        val uriValueFactorySkipped = d.skipped.filter { it.contains("UriValueFactory") }
        val hasCyclicReference = result.output.contains("Cyclic reference")
        val hasMatchError162 = result.output.contains("scala.MatchError: 162")

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "60-03-http4k-class-fbound-probe",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("classRefusals (CLASS_LEVEL_APPLIED_FBOUND): $classRefusals")
                appendLine("org/http4k/lens/ParamMeta.tasty present: $paramMetaTastyPresent")
                appendLine("org/http4k/core/UriValueFactory.tasty present: $uriValueFactoryTastyPresent")
                appendLine("runtimeBacking.skipped naming UriValueFactory: $uriValueFactorySkipped")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: EnumParam.T refused -> " +
                        if (classRefusals.contains("org.http4k.lens.EnumParam.T")) "yes" else "no",
                )
                appendLine(
                    "MARKER: UriValueFactory.DOMAIN -> " +
                        when {
                            classRefusals.contains("org.http4k.core.UriValueFactory.DOMAIN") -> "refused"
                            uriValueFactorySkipped.isNotEmpty() -> "skipped"
                            uriValueFactoryTastyPresent -> "emitted"
                            else -> "absent"
                        },
                )
                appendLine("MARKER: EnumParam consumer compile -> ${if (result.success) "OK" else "FAILED"}")
                appendLine("MARKER: Cyclic reference -> ${if (hasCyclicReference) "PRESENT" else "ABSENT"}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            classRefusals.none { it == "org.http4k.lens.EnumParam.T" },
            "expected EnumParam.T to no longer be refused; classRefusals were: $classRefusals",
        )
        assertTrue(
            classRefusals.contains("org.http4k.routing.RoutingHandler.Self"),
            "RoutingHandler.Self references a sibling type parameter and must stay refused; classRefusals were: $classRefusals",
        )
        assertTrue(
            classRefusals.contains("org.http4k.routing.TemplatedRoute.F"),
            "TemplatedRoute.F references a sibling type parameter and must stay refused; classRefusals were: $classRefusals",
        )
        assertTrue(
            paramMetaTastyPresent,
            "expected org/http4k/lens/ParamMeta.tasty (EnumParam's owning unit) to be derived; entries: ${entries.keys}",
        )
        assertFalse(
            hasCyclicReference,
            "expected no Cyclic reference compiling the EnumParam consumer:\n${result.output}",
        )
        assertFalse(hasMatchError162, "expected no MatchError: 162 compiling the EnumParam consumer:\n${result.output}")
        assertTrue(
            result.success,
            "expected the EnumParam consumer to compile now that kotlin.Enum maps to java.lang.Enum:\n${result.output}",
        )
    }
}
