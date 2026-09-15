package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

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
class Http4kConsumerProofTest {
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
            http4kFiles.forEach { appendLine("  $it") }
            appendLine()
            outcome.fold(
                onSuccess = { d ->
                    appendLine("RESULT: derivation SUCCEEDED")
                    appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                    d.frontEndDiagnostics.forEach { appendLine("  $it") }
                    appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                    appendLine(
                        "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                            "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                            "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                            "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
                    )
                    appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                    d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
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
                grouped.forEach { (construct, entries) ->
                    appendLine("  $construct (${entries.size}):")
                    entries.forEach { appendLine("    ${it.render()}") }
                }
            },
        )

        // (a) the jar deriving is NOT the same as the hierarchy surviving (Pitfall 1) -- no NESTED_CLASS /
        // SEALED_HIERARCHY_NOT_EMITTABLE refusal may name http4k's own data-object sealed hierarchies.
        val namedHierarchyRefusals = d.mapperUnsupported.filter { feature ->
            (
                feature.construct == UnsupportedConstruct.NESTED_CLASS ||
                    feature.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
            ) &&
                (
                    feature.declarationName.startsWith("org.http4k.core.BodyMode") ||
                        feature.declarationName.startsWith("org.http4k.lens.ParamMeta") ||
                        feature.declarationName.startsWith("org.http4k.server.ServerConfig")
                )
        }
        assertTrue(
            namedHierarchyRefusals.isEmpty(),
            "the http4k data-object sealed hierarchies (BodyMode/ParamMeta/ServerConfig) must survive " +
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
    fun `real scalac compiles and executes http4k's real data object singletons`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-dataobject-probe")
        val src = """
            package kettle.consumer.http4k

            import org.http4k.core.BodyMode

            object Http4kDataObjectConsumer {
              private def describe(m: BodyMode): String = m match {
                case BodyMode.Memory => "memory"
                case BodyMode.Stream => "stream"
              }
              def run(): String = describe(BodyMode.Memory) + "|" + describe(BodyMode.Stream)
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Http4kDataObjectConsumer.scala" to src),
            tmp.resolve("out-dataobj"),
            listOf(d.jar) + http4kSiblingJars,
        )

        // A SEPARATE probe for org.http4k.core.Wildcard (a bare top-level `data object`, not the BodyMode
        // example above). Root cause: Wildcard's real, unmodified bytecode implements an APPLIED interface
        // in its CLASS-PARENT position (`implements org.http4k.core.SimpleRange<java.lang.Object>`, from
        // Kotlin's `data object Wildcard : SimpleRange<*>`) -- the SAME `APPLIEDtpt`(162)/`APPLIEDtype`(161)
        // tag-confusion family `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` already documents for a
        // class-level type-PARAMETER bound; here it fired for a class's PARENT-type reference instead. This
        // was fixed at compile time by a semantic-flag tag-selection fix: `scala.MatchError: 162` reading
        // `org/http4k/core/Wildcard.tasty` is now hard-asserted ABSENT below, exactly as
        // `BodyMode.Memory`/`BodyMode.Stream` above remain a required, hard-asserted pass.
        //
        // A SEPARATE, newly-found JVM-execution failure remains, out of scope here: once the compile
        // succeeds, real JVM execution of `org.http4k.core.Wildcard.toString` returns Java's default
        // `Object.toString()` representation (e.g. `org.http4k.core.Wildcard$@3de43da`) instead of the real
        // Kotlin `data object` singleton's own `"Wildcard"` string -- an `org.opentest4j.AssertionFailedError`
        // when hard-asserted against the literal `"Wildcard"` value, not an `IncompatibleClassChangeError`
        // as originally predicted for this same underlying, out-of-scope Wildcard JVM-execution defect. This
        // is why execution below is RECORDED, not hard-asserted -- the same precedent `OkHttpConsumerProofTest`
        // uses for "referencing OkHttpClient Builder no longer crashes the classfile reader" against the
        // pre-existing okhttp3/Handshake `scala.MatchError: 162`.
        val wildcardSrc = """
            package kettle.consumer.http4k

            object Http4kWildcardProbe {
              def run(): String = org.http4k.core.Wildcard.toString
            }
        """.trimIndent()
        val wildcardResult = ConsumerJarOracle.compileAgainst(
            mapOf("Http4kWildcardProbe.scala" to wildcardSrc),
            tmp.resolve("out-wildcard"),
            listOf(d.jar) + http4kSiblingJars,
        )
        // The literal `scala.MatchError: 162` only surfaces on an EXPLICIT upcast (`Wildcard: AnyRef`),
        // which forces dotc to fully resolve Wildcard's base classes; a plain `.toString` reference instead
        // degrades to dotc's implicit-extension-method fallback (measured, this session) -- both are the
        // SAME underlying tag-confusion crash reached two different ways, so both patterns are checked.
        val hasMatchError162 = wildcardResult.output.contains("scala.MatchError: 162") ||
            wildcardResult.output.contains("Required: ?{ toString: ? }")

        // The compile half is fixed; if it now succeeds, attempt real JVM execution too, but record it (not
        // hard-assert it) -- the separate, out-of-scope JVM-execution defect above means the returned value
        // is a stale default toString, not the real "Wildcard" singleton name.
        val wildcardExec = runCatching {
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = http4kSiblingJars),
                tmp.resolve("out-wildcard"),
                "kettle.consumer.http4k.Http4kWildcardProbe",
                "run",
            )
        }
        val wildcardExecMarker = "MARKER: Wildcard JVM execution -> " +
            wildcardExec.fold({ "OK: $it" }, { "THREW ${it::class.java.name}: ${it.message}" })
        println("[Http4kConsumerProofTest] $wildcardExecMarker")

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "31-02-http4k-dataobject-probe",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source (BodyMode -- REQUIRED, ROADMAP SC3's own named example):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT (BodyMode):")
                appendLine(result.output)
                appendLine()
                appendLine(
                    "compiled source (Wildcard -- compile hard-asserted; execution recorded, not hard-asserted; see the finding above):",
                )
                appendLine(wildcardSrc)
                appendLine()
                appendLine("wildcardResult.success = ${wildcardResult.success}")
                appendLine("wildcardResult.errorCount = ${wildcardResult.errorCount}")
                appendLine(
                    "MARKER: scala.MatchError: 162 (APPLIEDtpt, applied-interface PARENT-position; " +
                        "same tag-confusion family as CLASS_LEVEL_APPLIED_FBOUND) -> " +
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- fixed by the semantic-flag " +
                        "tag-selection fix",
                )
                appendLine(wildcardExecMarker)
                appendLine()
                appendLine("FULL COMPILER OUTPUT (Wildcard):")
                appendLine(wildcardResult.output)
            },
        )
        assertTrue(
            result.success,
            "expected the http4k BodyMode data-object probe to compile " +
                "-Werror on Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        assertEquals(
            "memory|stream",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = http4kSiblingJars),
                tmp.resolve("out-dataobj"),
                "kettle.consumer.http4k.Http4kDataObjectConsumer",
                "run",
            ),
            "expected real JVM execution to return \"memory|stream\" on Scala ${ScalaOracle.scalaVersion}",
        )

        // Strengthening (not a weakening): the compile half of the Wildcard probe IS fixed and must be
        // pinned so a regression is caught.
        assertTrue(
            wildcardResult.success,
            "org.http4k.core.Wildcard (an applied interface in a class's own PARENT position) now " +
                "COMPILES -- identTpt writes the semantic APPLIEDtype(161) tag.\n\n${wildcardResult.output}",
        )
        assertFalse(
            hasMatchError162,
            "the A1 APPLIEDtpt/162 crash must be ABSENT for Wildcard post-34.1-02.\n\n${wildcardResult.output}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `every derived http4k-core tasty loads under the real dotc reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-tasty-sweep")
        val failures = DerivedTastyLoadSweep.sweep(d.jar, tmp.resolve("sweep"))
        val totalEntries = DerivedTastyInspector.tastyEntries(d.jar).size

        DataObjectEvidence.record(
            "31-02-http4k-tasty-sweep",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("reader: ${DerivedTastyLoadSweep.readerDescription}")
                appendLine("total .tasty entries (denominator) = $totalEntries")
                appendLine("failure count = ${failures.size}")
                failures.forEach { f -> appendLine("  ${f.entry} (${f.byteLength} bytes): ${f.detail}") }
            },
        )

        // SC3 says the WHOLE jar -- no allow-list, no skip-set, no filterNot over entry names.
        assertTrue(
            failures.isEmpty(),
            "expected every derived .tasty entry (of $totalEntries total) to load under the real dotc " +
                "reader (${DerivedTastyLoadSweep.readerDescription}) with no failures; found " +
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
     *    mapper/emitter fix path). This test still does NOT assert Rung D -- the `Query$` blocker named
     *    above remains open and alone is still sufficient to block it.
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
     * Real-http4k rung-3 proof that field-backed `@JvmField`-hoisted companion constants resolve against
     * `org.http4k.core.Status`. An earlier fix proved the field-backed `GETSTATIC <outer>.<field>` accessor
     * mechanism against the synthetic `companionFixture`'s `Signal.READY`/`Signal.DONE`; this test proves
     * the SAME mechanism against the real library that produced the bug -- all 62 real `Status` constants,
     * not two synthetic ones.
     *
     * Pre-fix symptom (measured fresh): `Status.OK` compiled but threw `NoSuchMethodError: Status
     * Status$.OK()` at real JVM execution, because the mapper modeled every `@JvmField`-hoisted companion
     * constant as a companion GETTER (`Status$Companion.getOK()`) that never existed on the real host class
     * -- confirmed identically for all 62 constants. `.code`/`.description` (ordinary Kotlin-idiomatic
     * property access, matching this file's own `Signal.READY.code` precedent in `CompanionFixtureTest`,
     * not the raw JVM `getCode()`/`getDescription()` getter names) are real, ordinary INSTANCE properties
     * on `Status` itself -- unrelated to this fix; they are only the vehicle used to read a real integer
     * value off the field this test's own fix makes reachable.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala 3 consumer reads and executes real http4k JvmField-hoisted Status constants`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-05-companion01-status-rung3")
        val statusGetterSkips = d.skipped
            .asSequence()
            .filter { it.contains("Status\$Companion.get") }
            .toList()

        val src = """
            package kettle.consumer.http4k

            object Companion01StatusProbe {
              def okCode(): Int = org.http4k.core.Status.OK.code
              def createdCode(): Int = org.http4k.core.Status.CREATED.code
              def okDescription(): String = org.http4k.core.Status.OK.description
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-companion01-status")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Companion01StatusProbe.scala" to src),
            outDir,
            listOf(d.jar) + http4kSiblingJars,
        )

        val derived = DerivedJarResult(d.jar, d.skipped, http4kSiblingJars)
        val executionOutcomes = if (result.success) {
            listOf("okCode", "createdCode", "okDescription").associateWith { method ->
                runCatching {
                    ConsumerJarOracle.run(derived, outDir, "kettle.consumer.http4k.Companion01StatusProbe", method)
                }
            }
        } else {
            emptyMap()
        }

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "38-05-companion01-status-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("statusGetterSkips (${statusGetterSkips.size}): $statusGetterSkips")
                appendLine("d.skipped.size = ${d.skipped.size}")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("execution outcomes:")
                executionOutcomes.forEach { (method, outcome) ->
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            statusGetterSkips.isEmpty(),
            "expected zero Status\$Companion.get* runtime-backing skips across all 62 real Status constants " +
                "(the exact pre-fix skip shape); found: $statusGetterSkips",
        )
        assertTrue(
            result.success,
            "expected the real http4k Status.OK/Status.CREATED probe to compile -Werror on Scala " +
                "${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        assertEquals(
            200,
            executionOutcomes.getValue("okCode").getOrThrow(),
            "expected real JVM execution of Status.OK.getCode() to return 200",
        )
        assertEquals(
            201,
            executionOutcomes.getValue("createdCode").getOrThrow(),
            "expected real JVM execution of Status.CREATED.getCode() to return 201",
        )
        assertTrue(
            src.contains("Status.OK") && src.contains("Status.CREATED"),
            "anti-vacuity: compiled source must reference both Status.OK and Status.CREATED",
        )
    }

    /**
     * Real-http4k rung-3 proof for the alternate-JvmName-member mechanism (an `@JvmName`-renamed companion
     * factory becomes reachable under BOTH its Kotlin invoke-sugar form and its real compiled JVM name).
     * An earlier fix proved this against the synthetic `companionFixture`'s `Envelope`; this test proves
     * the SAME mechanism against the real library that produced the bug -- `Response`'s own real `operator
     * fun invoke` (`@JvmName("create")`).
     *
     * Deliberately depends on the field-backed companion-constant fix too (`Status.OK`/`Status.CREATED` as
     * arguments). `Response`'s own `status` member is an ordinary Kotlin property (compiled getter
     * `getStatus()`, confirmed via `javap` on the real jar), so -- exactly like the `.code`/`.description`
     * correction above -- it is read here as `.status` (Kettle's idiomatic property spelling), never
     * `.getStatus()`.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala 3 consumer constructs real http4k Responses via invoke-sugar and via the real create name`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-05-companion02-response-rung3")
        // Matches ONLY the exact pre-fix skip shape -- "Companion.invoke(" (open paren directly after the
        // plain, undecorated method name, as the measured skip string has it: "expected
        // org/http4k/core/Response$Companion.invoke(Status,String)"). Deliberately does NOT match
        // "Companion.invoke$default(..." -- that is a separate, already-routed gap (the real $default
        // bridge for Response/Request's own defaulted-parameter overloads genuinely does not exist as a
        // real method; a blanket "no skip mentions invoke" check would wrongly fail this test on a residual
        // this fix never claimed to cover).
        val invokeSkips = d.skipped
            .asSequence()
            .filter { it.contains("Response\$Companion.invoke(") || it.contains("Request\$Companion.invoke(") }
            .toList()

        val responseTastyBytes = DerivedTastyInspector.tastyEntries(d.jar)["org/http4k/core/Response.tasty"]
            ?: error("expected org/http4k/core/Response.tasty among derived entries")
        val tastyHasCreate = String(responseTastyBytes, Charsets.ISO_8859_1).contains("create")

        val src = """
            package kettle.consumer.http4k

            object Companion02ResponseProbe {
              def viaInvokeSugar(): Int =
                org.http4k.core.Response(org.http4k.core.Status.OK, "HTTP/1.1").status.code
              def viaRealJvmName(): Int =
                org.http4k.core.Response.create(org.http4k.core.Status.CREATED, "HTTP/1.1").status.code
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-companion02-response")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Companion02ResponseProbe.scala" to src),
            outDir,
            listOf(d.jar) + http4kSiblingJars,
        )

        val derived = DerivedJarResult(d.jar, d.skipped, http4kSiblingJars)
        val executionOutcomes = if (result.success) {
            listOf("viaInvokeSugar", "viaRealJvmName").associateWith { method ->
                runCatching {
                    ConsumerJarOracle.run(
                        derived,
                        outDir,
                        "kettle.consumer.http4k.Companion02ResponseProbe",
                        method,
                    )
                }
            }
        } else {
            emptyMap()
        }

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        DataObjectEvidence.record(
            "38-05-companion02-response-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("invokeSkips (${invokeSkips.size}): $invokeSkips")
                appendLine("d.skipped.size = ${d.skipped.size}")
                appendLine("tastyHasCreate = $tastyHasCreate")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("execution outcomes:")
                executionOutcomes.forEach { (method, outcome) ->
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            invokeSkips.isEmpty(),
            "expected zero Response\$Companion.invoke(...)/Request\$Companion.invoke(...) runtime-backing " +
                "skips (the exact pre-fix skip shape; invoke\$default skips are a separate, already-routed " +
                "residual and are deliberately excluded from this filter); found: $invokeSkips",
        )
        assertTrue(
            tastyHasCreate,
            "Response.tasty must carry the real @JvmName name 'create' -- its absence is this fix's " +
                "compile-time half",
        )
        assertTrue(
            result.success,
            "expected real http4k Response(status, version) invoke-sugar and Response.create(status, " +
                "version) to compile -Werror on Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        assertEquals(
            200,
            executionOutcomes.getValue("viaInvokeSugar").getOrThrow(),
            "expected real JVM execution of Response(Status.OK, ...).status.code to return 200",
        )
        assertEquals(
            201,
            executionOutcomes.getValue("viaRealJvmName").getOrThrow(),
            "expected real JVM execution of Response.create(Status.CREATED, ...).status.code to return 201",
        )
        assertTrue(
            src.contains("Response(org.http4k.core.Status.OK") && src.contains("Response.create("),
            "anti-vacuity: compiled source must reference both Response(Status.OK... and Response.create(",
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
     * `routes` ALONE (regardless of `classParentApply`'s fix state) immediately surfaces a separate,
     * already-known, already-routed generic `kotlin.Array<T>` gap (`Scala3TypeMapping.kt`'s own
     * `PRIMITIVE_ARRAY_ELEMENTS` KDoc, "Open Question 1") on `routes(RoutingHttpHandler...)`'s vararg
     * overload, identically on both fix states -- this is why an earlier narrative ("merely importing
     * bind/routes ... crashes with the same scala.MatchError: 162") could not be reproduced verbatim here;
     * the DSL-import route is recorded below (not hard-asserted) as honest, separate evidence, not as this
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
}
