package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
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
 * Phase 31 / DATAOBJ-02, ROADMAP Phase 31 SC3 -- the REAL-LIBRARY half of the phase's regression bar (the
 * synthetic half is `DataObjectFixtureTest`, 31-01; per 31-CONTEXT.md both are required, neither
 * substitutes for the other). Drives the REAL production `DerivedJarAssembler` over the REAL published,
 * unmodified `org.http4k:http4k-core:6.58.0.0` resolved from Maven Central (`http4kProbe`, 31-01) -- nothing
 * in this project builds http4k. Root cause and BOTH downstream blockers are established in
 * `31-RESEARCH.md` with HIGH confidence; this file is the committed, re-runnable proof, not a
 * re-investigation.
 *
 * **EXPECTED STATE UNTIL 31-03, 31-04 AND 31-05 LAND: this class is RED.** Today the derivation aborts at
 * extraction (`KotlinDecls.kt:404`, on `BodyMode$Memory`). 31-03's `kettle-model` relaxation lets extraction
 * through and reveals the second blocker; 31-04's `kettle-mapper`/emitter nested-sealed-child route makes
 * `BodyMode.Memory`/`.Stream` referenceable; 31-05's `kettle-mapper` `refuse` for a method type parameter
 * bounded by an enclosing class type parameter stops the three `org.http4k.lens.*` units aborting the whole
 * jar. Per the USER DECISION recorded in `.planning/research/post-v1.4-candidates.md` § "Thread 2"
 * (2026-09-09), the real generics fix for that third item is a **v1.5** candidate -- Phase 31 only refuses
 * it, and this test pins the refusal set to exactly three named types so the refusal can never silently
 * widen.
 */
class Http4kConsumerProofTest {
    /**
     * The resolved http4k file list (`http4kProbe`, 31-01 Task 1): `http4k-core-6.58.0.0.jar`,
     * `kotlin-stdlib-2.4.0.jar`, and `kotlin-stdlib`'s own transitive `org.jetbrains:annotations` jar.
     * Split exactly the way `OkHttpConsumerProofTest` splits `kettle.okhttpJvm.files`.
     */
    private val http4kFiles: List<Path> =
        (
            System.getProperty("kettle.http4kJvm.files")
                ?: error("kettle.http4kJvm.files is not set -- the test task must inject the resolved http4k file list")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val http4kCoreJar: Path =
        http4kFiles.singleOrNull { it.fileName.toString().startsWith("http4k-core") }
            ?: error("expected exactly one http4k-core-*.jar in the resolved file list: $http4kFiles")

    /** kotlin-stdlib and its own annotations jar -- resolve-only classpath, NEVER a plainJar under test. */
    private val http4kSiblingJars: List<Path> = http4kFiles.filterNot { it == http4kCoreJar }

    /**
     * The three units 31-RESEARCH.md step 9 measured throwing in Scala3TreePickler (`fun <R : OUT>` -- a
     * method type parameter bounded by an ENCLOSING CLASS type parameter). Per the USER DECISION recorded
     * in `.planning/research/post-v1.4-candidates.md` § "Thread 2" (2026-09-09): refused in v1.4, real fix
     * deferred to v1.5.
     */
    private val expectedEnclosingBoundRefusals: Set<String> =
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
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(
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
    private fun deriveRecording(
        tmp: Path,
        baseName: String,
    ): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report =
            buildString {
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
        val namedHierarchyRefusals =
            d.mapperUnsupported.filter { feature ->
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

        // (b) the deferred fun <R : OUT> refusal is bounded to EXACTLY these three named types -- 31-05's
        // job, not this plan's; until it lands there is no such construct at all, so this is RED here.
        val actualEnclosingBoundRefusals =
            d.mapperUnsupported
                .filter {
                    it.reason.contains("enclosing class", ignoreCase = true) &&
                        it.reason.contains("type parameter", ignoreCase = true)
                    // 31-05: declarationName is "<Class>.<method>.<param>" -- reduce to the declaring class.
                }.map { it.declarationName.substringBeforeLast('.').substringBeforeLast('.') }
                .toSet()
        assertEquals(
            expectedEnclosingBoundRefusals,
            actualEnclosingBoundRefusals,
            "expected EXACTLY the three named org.http4k.lens.* enclosing-class-type-parameter-bound " +
                "refusals (31-RESEARCH.md step 9); actual refusal set: $actualEnclosingBoundRefusals. Full " +
                "mapperUnsupported: ${d.mapperUnsupported.map { it.render() }}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `real scalac compiles and executes http4k's real data object singletons`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-02-http4k-dataobject-probe")
        val src =
            """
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
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("Http4kDataObjectConsumer.scala" to src),
                tmp.resolve("out-dataobj"),
                listOf(d.jar) + http4kSiblingJars,
            )

        // A SEPARATE probe for org.http4k.core.Wildcard (a bare top-level `data object`, not the ROADMAP
        // SC3 wording's own named example -- that names BodyMode$Memory specifically). Root cause: Wildcard's
        // real, unmodified bytecode implements an APPLIED interface in its CLASS-PARENT position
        // (`implements org.http4k.core.SimpleRange<java.lang.Object>`, from Kotlin's `data object Wildcard :
        // SimpleRange<*>`) -- the SAME `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion family
        // `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` already documents for a class-level
        // type-PARAMETER bound; here it fired for a class's PARENT-type reference instead. This was ONE of
        // the compile-time A1 tag-confusion family sites (`.planning/research/unsupported-construct-
        // triage.md` § A1) -- FIXED at COMPILE time by v1.4 Phase 34.1's semantic-flag tag-selection fix
        // (A1FIX-01): `scala.MatchError: 162` reading `org/http4k/core/Wildcard.tasty` is now hard-asserted
        // ABSENT below, exactly as `BodyMode.Memory`/`BodyMode.Stream` above (the literal ROADMAP Phase 31
        // SC3 wording) remain a REQUIRED, hard-asserted pass.
        //
        // A SEPARATE, newly-found JVM-EXECUTION failure remains, explicitly OUT of Phase 34.1's scope and
        // routed forward by name as a v1.5 candidate: 34.1-02/34.1-03 measured, real and verbatim
        // (evidence/34.1-03-testkit-sweep-scala-3.8.4.txt), that once the compile succeeds, real JVM
        // execution of `org.http4k.core.Wildcard.toString` returns Java's default `Object.toString()`
        // representation (e.g. `org.http4k.core.Wildcard$@3de43da`) instead of the real Kotlin `data object`
        // singleton's own `"Wildcard"` string -- an `org.opentest4j.AssertionFailedError` when hard-asserted
        // against the literal `"Wildcard"` value, NOT the `IncompatibleClassChangeError` originally predicted
        // by `34.1-RESEARCH.md`'s Pitfall 2 for this same underlying, already-routed, out-of-scope Wildcard
        // JVM-execution defect (`.planning/phases/34.1-a1-tag-confusion-family-fix/34.1-CONTEXT.md`). This is
        // why execution below is RECORDED, not hard-asserted -- the exact `OkHttpConsumerProofTest`
        // "referencing OkHttpClient Builder no longer crashes the classfile reader" precedent for the
        // pre-existing okhttp3/Handshake `scala.MatchError: 162` (30-02).
        val wildcardSrc =
            """
            package kettle.consumer.http4k

            object Http4kWildcardProbe {
              def run(): String = org.http4k.core.Wildcard.toString
            }
            """.trimIndent()
        val wildcardResult =
            ConsumerJarOracle.compileAgainst(
                mapOf("Http4kWildcardProbe.scala" to wildcardSrc),
                tmp.resolve("out-wildcard"),
                listOf(d.jar) + http4kSiblingJars,
            )
        // The literal `scala.MatchError: 162` only surfaces on an EXPLICIT upcast (`Wildcard: AnyRef`),
        // which forces dotc to fully resolve Wildcard's base classes; a plain `.toString` reference instead
        // degrades to dotc's implicit-extension-method fallback (measured, this session) -- both are the
        // SAME underlying tag-confusion crash reached two different ways, so both patterns are checked.
        val hasMatchError162 =
            wildcardResult.output.contains("scala.MatchError: 162") ||
                wildcardResult.output.contains("Required: ?{ toString: ? }")

        // The compile half is FIXED (A1FIX-01); if it now succeeds, attempt real JVM execution too, but
        // RECORD it (not hard-assert it) -- the separate, out-of-scope JVM-execution defect above means the
        // returned value is a stale default toString, not the real "Wildcard" singleton name.
        val wildcardExec =
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = http4kSiblingJars),
                    tmp.resolve("out-wildcard"),
                    "kettle.consumer.http4k.Http4kWildcardProbe",
                    "run",
                )
            }
        val wildcardExecMarker =
            "MARKER: Wildcard JVM execution -> " +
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
                appendLine("compiled source (Wildcard -- compile HARD-asserted post-34.1-02; execution RECORDED, NOT hard-asserted; see the finding above):")
                appendLine(wildcardSrc)
                appendLine()
                appendLine("wildcardResult.success = ${wildcardResult.success}")
                appendLine("wildcardResult.errorCount = ${wildcardResult.errorCount}")
                appendLine(
                    "MARKER: scala.MatchError: 162 (APPLIEDtpt, applied-interface PARENT-position; " +
                        "same tag-confusion family as CLASS_LEVEL_APPLIED_FBOUND) -> " +
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- FIXED by v1.4 Phase 34.1 " +
                        "(A1FIX-01); see 34.1-02-SUMMARY.md",
                )
                appendLine(wildcardExecMarker)
                appendLine()
                appendLine("FULL COMPILER OUTPUT (Wildcard):")
                appendLine(wildcardResult.output)
            },
        )
        assertTrue(
            result.success,
            "expected the http4k BodyMode data-object probe (ROADMAP SC3's own named example) to compile " +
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
            "MEASURED 34.1-02 (A1FIX-01): org.http4k.core.Wildcard (an applied interface in a class's own " +
                "PARENT position) now COMPILES -- identTpt writes the semantic APPLIEDtype(161) " +
                "tag.\n\n${wildcardResult.output}",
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
     * Phase 34.1 / 34.1-01 (A1FIX-01), ROADMAP Phase 34.1 SC2's `RoutingHttpHandler` bar. RED by design
     * pre-fix (this plan); flipped GREEN by 34.1-02's pickler fix. Reuses this class's OWN existing
     * `http4kProbe`/`kettle.http4kJvm.files` wiring and `deriveRecording`/`DataObjectEvidence` machinery --
     * no new Gradle configuration, no new system property, no new recorder.
     *
     * Deliberately a BARE type-reference probe, NOT the full `bind`/`routes` DSL snippet: referencing the
     * type alone forces dotc to fully read `org/http4k/routing/RoutingHttpHandler.tasty` (the exact file
     * the crash is thrown from) without pulling in the rest of `org.http4k.routing`'s surface, which
     * independently touches Phase 32's own routed `kotlin.Array<T>` gap (unrelated to A1). The full
     * `bind`/`routes` DSL compile is instead exercised for real by A1FIX-02's own `EventApi` swap
     * (34.1-05).
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `org http4k routing RoutingHttpHandler no longer crashes the reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-http4k-routinghandler-probe")
        val src =
            """
            package kettle.consumer.http4k

            object RoutingHttpHandlerProbe {
              def run(h: org.http4k.routing.RoutingHttpHandler): org.http4k.routing.RoutingHttpHandler = h
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("RoutingHttpHandlerProbe.scala" to src),
                tmp.resolve("out-routing"),
                listOf(d.jar) + http4kSiblingJars,
            )
        val hasMatchError162 =
            result.output.contains("scala.MatchError: 162") &&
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
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- RED by design pre-fix (34.1-01); " +
                        "flipped GREEN by 34.1-02's pickler fix",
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
}
