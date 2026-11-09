package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0` jar is derived through the real production
 * [DerivedJarAssembler], and real Scala 3 consumers drive its sealed-shaped `ExitCase` hierarchy (including the
 * companion factory), its generic multi-branch suspend `parZip`, and the suspend `CountDownLatch.await` class
 * member through Kettle's `Future.fromSuspend` bridge.
 *
 * The consumers call the derived Scala surface; `kettle-runtime` rides along on the classpath because a derived
 * suspend-shaped signature references `CoroutineSuspended`.
 */
class ArrowFxCoroutinesRealLibraryConsumerProofTest {
    private val arrowFxFiles: List<Path> = (
        System.getProperty("kettle.arrowFxCoroutinesJvm.files")
            ?: error("kettle.arrowFxCoroutinesJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path =
        arrowFxFiles.singleOrNull { it.fileName.toString() == "arrow-fx-coroutines-jvm-2.3.0.jar" }
            ?: error("expected exactly one arrow-fx-coroutines-jvm-2.3.0.jar (exact filename) in: $arrowFxFiles")

    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("dev.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val siblings: List<Path> = arrowFxFiles.filterNot { it == libJar }

    /**
     * The derived kotlin-stdlib jar that `kettle-runtime` itself runs against: its Scala-side module classes
     * (such as `kotlin.coroutines.EmptyCoroutineContext$`) are needed by `Future.fromSuspend` at run time.
     */
    private val derivedStdlibJar: Path = System.getProperty("java.class.path")
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
        ?: error("expected exactly one kotlin-stdlib-derived.jar on java.class.path")

    private val consumerRuntime: List<Path> = siblings + listOf(kettleRuntimeJar, derivedStdlibJar)

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("arrowfx-work"),
            outJar = tmp.resolve("arrowfx-derived.jar"),
        )
        val prefix = "[ArrowFxCoroutinesRealLibraryConsumerProofTest]"
        println(
            buildString {
                appendLine("$prefix Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("$prefix plain jar: $libJar")
                appendLine("$prefix runtime jar: $kettleRuntimeJar")
                appendLine("$prefix classpath: $siblings")
                appendLine("$prefix derived jar: ${d.jar}")
                appendLine("$prefix frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("$prefix skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("$prefix mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("$prefix derived .tasty entries: ${DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()}")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and the entry points this test drives are not refused`(@TempDir tmp: Path) {
        val d = derive(tmp)
        val refused = d.mapperUnsupported.map { it.declarationName.toString() }
        println("ARROWFX-SKIPPED: ${d.skipped.size}")
        println("ARROWFX-UNSUPPORTED: ${d.mapperUnsupported.size}")
        println("ARROWFX-FRONTEND-DIAGNOSTICS: ${d.frontEndDiagnostics.size}")
        println("ARROWFX-REFUSED-NAMES: ${refused.distinct().sorted()}")

        assertTrue(d.skipped.isEmpty(), "the headline jar skipped entries: ${d.skipped}")
        val entries = DerivedTastyInspector.tastyEntries(d.jar).keys
        for (entry in listOf(
            "arrow/fx/coroutines/ExitCase.tasty",
            "arrow/fx/coroutines/CountDownLatch.tasty",
        )) {
            assertTrue(entry in entries, "no derived $entry in $entries")
        }
        // Refusals carry the source-file facade name (ParZip, not ParZipKt). parZip really is refused (a suspend
        // function with a default-valued parameter), so the exact-name check below demonstrably can match; the
        // test therefore reaches parZip through the plain Java static, not the derived Scala surface.
        assertTrue("ParZip.parZip" in refused, "expected the ParZip.parZip refusal key format to match")
        assertTrue(
            refused.none { it.startsWith("ExitCase") || it.startsWith("CountDownLatch") },
            "a driven declaration is refused: ${d.mapperUnsupported.map { it.render() }}",
        )
        val drivenSubjects = setOf("ExitCase", "arrow/fx/coroutines/ExitCase", "CountDownLatch", "arrow/fx/coroutines/CountDownLatch")
        assertTrue(
            d.frontEndDiagnostics.none { it.subject in drivenSubjects },
            "a driven declaration has a front-end diagnostic: ${d.frontEndDiagnostics}",
        )
        assertTrue(
            d.frontEndDiagnostics.isNotEmpty() &&
                d.frontEndDiagnostics.all { it.subject == "errorOrNull" || it.reason.contains("ANNOTATION_CLASS") },
            "an unexpected front-end diagnostic: ${d.frontEndDiagnostics}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the ExitCase hierarchy is constructed and built through its companion factory`(@TempDir tmp: Path) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "ExitCaseConsumer.scala" to """
                package kettle.consumer.arrowfx

                import arrow.fx.coroutines.ExitCase

                object ExitCaseConsumer:
                  def run(): String =
                    val completed: ExitCase = ExitCase.Completed
                    val cancelled: ExitCase = new ExitCase.Cancelled(new java.util.concurrent.CancellationException("c"))
                    val failed: ExitCase = new ExitCase.Failure(new RuntimeException("boom"))
                    val viaCompanion: ExitCase = ExitCase.ExitCase(new RuntimeException("viaCompanion"))
                    val kinds = List(completed, cancelled, failed, viaCompanion).map(_.getClass.getSimpleName)
                    kinds.mkString(",") + "|" + cancelled.toString
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-exitcase-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.ExitCaseConsumer",
            methodName = "run",
            expected = EXIT_CASE_EXPECTED,
        )
        println("ARROWFX-EXITCASE: $value")
        assertEquals(EXIT_CASE_EXPECTED, value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `parZip runs two suspend branches and combines them through the bridge`(@TempDir tmp: Path) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "ParZipConsumer.scala" to """
                package kettle.consumer.arrowfx

                import dev.kettle.runtime.{CoroutineSuspended, fromSuspend, suspend, suspend3}
                import scala.concurrent.Future
                import kotlinx.coroutines.CoroutineScope

                object ParZipConsumer:
                  def run(): String =
                    val branch1 = suspend[CoroutineScope, Integer](_ => Integer.valueOf(1))
                    val branch2 = suspend[CoroutineScope, Integer](_ => Integer.valueOf(2))
                    val combine = suspend3[CoroutineScope, Integer, Integer, Integer]((_, a, b) => Integer.valueOf(a.intValue() + b.intValue()))
                    val fut = Future.fromSuspend[Integer]: c ?=>
                      arrow.fx.coroutines.ParZipKt.parZip[Integer, Integer, Integer](branch1, branch2, combine, c)
                        .asInstanceOf[Integer | CoroutineSuspended]
                    scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(5).seconds).toString
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-parzip-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.ParZipConsumer",
            methodName = "run",
            expected = "3",
        )
        println("ARROWFX-PARZIP: $value")
        assertEquals("3", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `CountDownLatch counts down and its suspend await completes through the bridge`(@TempDir tmp: Path) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "CountDownLatchConsumer.scala" to """
                package kettle.consumer.arrowfx

                import dev.kettle.runtime.fromSuspend
                import scala.concurrent.Future
                import arrow.fx.coroutines.CountDownLatch

                object CountDownLatchConsumer:
                  def run(): String =
                    val latch = new CountDownLatch(2L)
                    val before = latch.count()
                    latch.countDown()
                    val afterOne = latch.count()
                    val fut = Future.fromSuspend[Unit]:
                      latch.countDown()
                      latch.await()
                    scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(5).seconds)
                    s"${'$'}before|${'$'}afterOne|${'$'}{latch.count()}"
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-latch-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.CountDownLatchConsumer",
            methodName = "run",
            expected = "2|1|0",
        )
        println("ARROWFX-LATCH: $value")
        assertEquals("2|1|0", value)
    }

    private companion object {
        const val EXIT_CASE_EXPECTED =
            "ExitCase\$Completed\$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)"
    }
}
