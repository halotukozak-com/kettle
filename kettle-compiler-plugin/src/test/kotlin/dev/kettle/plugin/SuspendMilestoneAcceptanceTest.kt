package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * End-to-end proof: a purpose-built Kotlin fixture using suspend functions, compiled through kotlinc and the
 * Kettle plugin, is called from real scalac-compiled Scala 3 and executed on a real JVM, across every CPS
 * outcome.
 */
class SuspendMilestoneAcceptanceTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kettleRuntimeJar: Path by lazy {
            Paths.get(
                Class
                    .forName("dev.kettle.runtime.FutureContinuation")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kettleRuntimeDerivedStdlibJars: List<Path> by lazy {
            (System.getProperty("kettle.runtime.derivedStdlibJar") ?: "")
                .split(java.io.File.pathSeparator)
                .filter { it.isNotBlank() }
                .map(Paths::get)
        }

        // Purpose-built acceptance fixture, not a real library: a toy warehouse stock ledger.
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample.warehouse

            import java.util.concurrent.CountDownLatch
            import kotlin.coroutines.resume
            import kotlin.coroutines.suspendCoroutine

            class LoadingDock {
                private val arrived = CountDownLatch(1)
                fun signalArrival() { arrived.countDown() }
                fun awaitArrival() { arrived.await() }
            }

            suspend fun binLabel(sku: String, bin: Int): String = sku + "/bin-" + bin

            class StockLedger(val onHand: Int) {
                suspend fun unitsOnHand(sku: String): Int = onHand

                suspend fun restock(sku: String, units: Int, dock: LoadingDock): String = suspendCoroutine { cont ->
                    Thread({
                        dock.awaitArrival()
                        cont.resume(sku + ":" + (onHand + units) + "@" + Thread.currentThread().name)
                    }, "kettle-dock-worker").start()
                }

                suspend fun rejectShipment(sku: String, dock: LoadingDock): String = suspendCoroutine { cont ->
                    Thread({
                        dock.awaitArrival()
                        cont.resumeWith(Result.failure(IllegalStateException("shipment rejected for " + sku + "@" + Thread.currentThread().name)))
                    }, "kettle-dock-worker").start()
                }
            }
        """

        fun fixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "Warehouse.kt" to FIXTURE_SOURCE.trimIndent())

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path,
            werror: Boolean = true,
        ): ScalaCompileResult {
            val consumerOut = Files.createDirectories(tmp.resolve(name))
            return ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = [classesDir, kotlinStdlibJar, kettleRuntimeJar],
                options = if (werror) ["-Werror"] else [],
            )
        }

        // kctfork needs the plain jar first; the derived-only synthetic facades (e.g. EmptyCoroutineContext$)
        // still need to be reachable via fallthrough (BISECT: reordering derived-first, or excluding plain
        // entirely, both make things WORSE -- the derived-stdlib jar has an internal AbstractCollection/
        // AbstractList inconsistency that only misbehaves once something actually resolves those classes
        // from it; plain-first never exercises that path at all).
        fun runClasspath(consumerOut: Path, out: KettleEmittedOutput): List<Path> =
            listOf(consumerOut, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) + kettleRuntimeDerivedStdlibJars

        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
        ): Any? {
            println("scalac leg: ${ScalaOracle.scalaVersion}")
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped
                    .isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                runClasspath(compiled.outDir, out),
                "kettle.consumer.acceptance.$name",
                "run",
            )
        }
    }

    @Test
    fun `fixture derives cleanly through the real Kettle pipeline`(
        @TempDir tmp: Path
    ) {
        val out = fixture(tmp)
        println("scalac leg: ${ScalaOracle.scalaVersion}")
        println("derived files: ${out.files}")
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        assertTrue(
            out.files.contains("kettle/sample/warehouse/StockLedger.tasty"),
            "expected kettle/sample/warehouse/StockLedger.tasty; files were: ${out.files}",
        )
        assertTrue(
            out.files.contains("kettle/sample/warehouse/LoadingDock.tasty"),
            "expected kettle/sample/warehouse/LoadingDock.tasty; files were: ${out.files}",
        )
        val facadeFiles = out.files.filter {
            it.startsWith("kettle/sample/warehouse/") && it.endsWith("\$package.tasty")
        }
        println("facade files: $facadeFiles")
        assertEquals(1, facadeFiles.size, "expected exactly one top-level facade file; got: $facadeFiles")
    }

    @Test
    fun `the fixture and its consumer run without kotlinx-coroutines`(
        @TempDir tmp: Path
    ) {
        assertTrue(!FIXTURE_SOURCE.contains("kotlinx"), "fixture source must never mention kotlinx")
        val out = fixture(tmp)
        URLClassLoader(
            (listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar) + ScalaOracle.classpathEntries)
                .map { it.toUri().toURL() }
                .toTypedArray(),
            ClassLoader.getPlatformClassLoader(),
        ).use { loader ->
            assertThrows<ClassNotFoundException> { Class.forName("kotlinx.coroutines.CoroutineScope", false, loader) }
            Class.forName("kotlin.coroutines.Continuation", false, loader)
        }
    }

    @Test
    fun `did-not-suspend fast path returns the real value`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "FastPath",
            //language=Scala
            $$"""
            package kettle.consumer.acceptance
            import kettle.sample.warehouse.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object FastPath:
              def run: String =
                val ledger = new StockLedger(12)
                val label = Future.fromSuspend(binLabel("WIDGET-7", 3))
                val count = Future.fromSuspend(ledger.unitsOnHand("WIDGET-7"))
                s"${label.isCompleted}:${Await.result(label, 10.seconds)}|${count.isCompleted}:${Await.result(count, 10.seconds) + 1}"
            """.trimIndent(),
        )
        assertEquals("true:WIDGET-7/bin-3|true:13", result)
    }

    @Test
    fun `genuinely suspends and resumes later on another thread`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "SuspendResume",
            //language=Scala
            $$"""
            package kettle.consumer.acceptance
            import kettle.sample.warehouse.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object SuspendResume:
              def run: String =
                val ledger = new StockLedger(12)
                val dock = new LoadingDock()
                val f = Future.fromSuspend(ledger.restock("WIDGET-7", 30, dock))
                val completedOnReturn = f.isCompleted
                dock.signalArrival()
                s"$completedOnReturn:${Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:WIDGET-7:42@kettle-dock-worker", result)
    }

    @Test
    fun `cross-thread resumeWith failure surfaces as a failed Future`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "CrossThreadFailure",
            //language=Scala
            $$"""
            package kettle.consumer.acceptance
            import kettle.sample.warehouse.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object CrossThreadFailure:
              def run: String =
                val ledger = new StockLedger(12)
                val dock = new LoadingDock()
                val f = Future.fromSuspend(ledger.rejectShipment("WIDGET-7", dock))
                val completedOnReturn = f.isCompleted
                dock.signalArrival()
                val e = Await.result(f.failed, 10.seconds)
                val caller = Thread.currentThread().getName
                val failed = f.value.exists(_.isFailure)
                val crossThread = !e.getMessage.endsWith("@" + caller)
                s"$completedOnReturn:$failed:${e.getClass.getName}:${e.getMessage}|cause=${e.getCause}|crossThread=$crossThread"
            """.trimIndent(),
        )
        assertEquals(
            "false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|crossThread=true",
            result,
        )
    }
}
