package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.ktor:ktor-server-core-jvm:3.6.1` jar is derived through the real production
 * [DerivedJarAssembler] (headline jar only). A real Scala 3 consumer makes one direct, non-suspend call
 * into the derived headline jar's own `route` extension method -- proving the jar's own TASTY surface is
 * Scala-callable without any suspend/`Continuation` interop -- and drives one full, in-process
 * routing round trip (request in, response body out) through `ktor-server-test-host-jvm`'s `testApplication`
 * via a thin, never-derived, plain-Kotlin glue fixture (`kettle.ktorglue.KtorGlue`). `testApplication` and
 * the route handler body are both suspend, nested two levels deep -- a shape Kettle's existing
 * single-suspend-call bridge has never been exercised at on the Scala side -- so the glue fixture carries
 * that nesting entirely in plain Kotlin, and the Scala consumer's own call site stays a plain, zero-argument
 * static method.
 *
 * `ktor-server-core-jvm-3.6.1.jar` is byte-identical whether resolved via the dedicated
 * `kettle.ktorServerCoreJvm.files` probe or as a transitive sibling of `kettle.ktorServerTestHostJvm.files`
 * (confirmed in `131-RESOLUTION-EVIDENCE.md`'s own manifest) -- the combined sibling classpath is the plain
 * union of both lists, de-duplicated by [Path] equality, with the single headline file removed.
 */
class KtorServerCoreRealLibraryConsumerProofTest {
    private val coreFiles: List<Path> = withClue(
        "kettle.ktorServerCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.ktorServerCoreJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val testHostFiles: List<Path> = withClue(
        "kettle.ktorServerTestHostJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.ktorServerTestHostJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val ktorGlueFixtureJar: Path = Path.of(
        withClue("kettle.ktorGlueFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.ktorGlueFixture.jar").shouldNotBeNull()
        },
    )

    private val libJar: Path = withClue({
        "expected exactly one ktor-server-core-jvm-3.6.1.jar (exact filename) in the resolved core " +
            "file list: $coreFiles"
    }) {
        coreFiles.singleOrNull { it.fileName.toString() == "ktor-server-core-jvm-3.6.1.jar" }.shouldNotBeNull()
    }

    // ktor-server-core-jvm-3.6.1.jar is byte-identical in both probes' resolved lists (same Maven
    // coordinate/version, same Ktor 3.6.1 release line) -- a plain Path-equality distinct() removes the
    // duplicate without needing per-file version reconciliation.
    private val siblings: List<Path> = (coreFiles + testHostFiles).distinct().filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs. The glue fixture jar is never passed to [DerivedJarAssembler.assemble] -- it is a
     *  classpath-only, never-derived sibling for the Scala consumer's own round-trip call. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("ktor-server-core-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[KtorServerCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[KtorServerCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KtorServerCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KtorServerCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KtorServerCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KtorServerCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KtorServerCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KtorServerCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and the routing-DSL surface this plan exercises is runtime-backing-skip-free`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        println("KTOR-SERVER-CORE-SKIPPED: ${d.skipped.size}")
        println("KTOR-SERVER-CORE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        println("KTOR-SERVER-CORE-FRONTEND-DIAGNOSTICS: ${d.frontEndDiagnostics.size}")

        d.skipped.filter { "RoutingBuilder" in it || "RoutingRoot" in it }.shouldBeEmpty()

        // The report names a top-level member by its source file stem ("RoutingBuilder.post"), not by the
        // JVM facade class ("RoutingBuilderKt"). Other RoutingBuilder members (the vararg-not-last
        // accept/contentType and the reified-body post/put/patch overloads) really are refused, so a
        // non-empty RoutingBuilder.* set proves the exact-name check below is matching the real key format.
        val routingBuilderRefusals = d.mapperUnsupported
            .map { it.declarationName.toString() }
            .filter { it.startsWith("RoutingBuilder.") }
        println("KTOR-SERVER-CORE-ROUTINGBUILDER-REFUSALS: $routingBuilderRefusals")
        routingBuilderRefusals.shouldNotBeEmpty()
        withClue("a mapperUnsupported entry names route/routing exactly: ${d.mapperUnsupported.map { it.render() }}") {
            d.mapperUnsupported
                .filter {
                    it.declarationName.toString() in listOf("RoutingBuilder.route", "RoutingRoot.routing")
                }.shouldBeEmpty()
        }

        // A front-end diagnostic's subject is the refused member's simple name; its file is the location.
        d.frontEndDiagnostics
            .filter {
                it.location.fileName.toString() == "RoutingBuilder.kt" ||
                    (it.location.fileName.toString() == "RoutingRoot.kt" && it.subject.toString() == "routing")
            }.shouldBeEmpty()
    }

    /**
     * Builds a real root [io.ktor.server.routing.RoutingNode] by hand and calls the derived `route`
     * extension method on it, so the whole call stays plain and non-suspend. `TestApplicationBuilder.routing`
     * is not usable for this: it only queues its block as an application module, which never runs until the
     * suspend `testApplication` driver starts the app. The call goes through the derived TASTY extension
     * method (`root.route(...)`), not the untouched `RoutingBuilderKt` JVM facade class, so the block's
     * result type is the derived `scala.Unit`, not `kotlin.Unit`, and `Route.selector` is read as the
     * Kotlin `val` it is, not through its JVM getter name.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer calls the derived route extension method directly on the headline jar`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = siblings)

        val sources = mapOf(
            "KtorDirectRouteConsumer.scala" to """
                package kettle.consumer.ktor

                import io.ktor.server.engine.ApplicationEnvironmentBuilder
                import io.ktor.server.routing.{RootRouteSelector, Route, RoutingNode, route}

                object KtorDirectRouteConsumer {
                  def run(): String = {
                    val environment = new ApplicationEnvironmentBuilder().build()
                    val root: Route = new RoutingNode(null, new RootRouteSelector(""), false, environment)
                    val admin = root.route("/admin", (r: Route) => ())
                    admin.selector.toString()
                  }
                }
            """.trimIndent(),
        )

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("direct-call-out"),
            derived = derived,
            objectFqn = "kettle.consumer.ktor.KtorDirectRouteConsumer",
            methodName = "run",
            expected = "admin",
        )
        println("KTOR-SERVER-CORE-DIRECT-CALL-RESULT: $value")
        value shouldEqual "admin"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer drives a full in-process routing round trip through the glue fixture`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(
            derivedJar = ktorGlueFixtureJar,
            skipped = d.skipped,
            extraRuntimeJars = listOf(d.jar) + siblings,
        )

        val sources = mapOf(
            "KtorGlueRoundTripConsumer.scala" to """
                package kettle.consumer.ktor

                object KtorGlueRoundTripConsumer {
                  def run(): String = kettle.ktorglue.KtorGlueKt.runRoutingSmokeTest()
                }
            """.trimIndent(),
        )

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("glue-round-trip-out"),
            derived = derived,
            objectFqn = "kettle.consumer.ktor.KtorGlueRoundTripConsumer",
            methodName = "run",
            expected = "hello, kettle",
        )
        println("KTOR-SERVER-CORE-GLUE-ROUND-TRIP-RESULT: $value")
        value shouldEqual "hello, kettle"
    }
}
