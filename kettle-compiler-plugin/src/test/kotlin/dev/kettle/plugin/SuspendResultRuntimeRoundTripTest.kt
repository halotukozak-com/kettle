package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Proves VALCLASS-05's suspend-function shape by real composition: a Kotlin `suspend fun f(): Result<T>`
 * goes through the full real pipeline (real kotlinc -> Kettle plugin -> real scalac -> real JVM) and
 * round-trips correctly on both CPS outcomes -- the synchronous (did-not-suspend) fast path and a genuine
 * suspend-then-resume on another thread -- for all three body shapes: success, legitimate `Result.failure`,
 * and a genuine crash (SC1/SC2/SC3).
 */
class SuspendResultRuntimeRoundTripTest {
    private companion object {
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

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            import java.util.concurrent.CountDownLatch
            import kotlin.coroutines.resume
            import kotlin.coroutines.resumeWithException
            import kotlin.coroutines.suspendCoroutine

            class BoomException(message: String) : RuntimeException(message)

            class Gate {
                private val latch = CountDownLatch(1)
                fun open() { latch.countDown() }
                fun awaitOpen() { latch.await() }
            }

            // Synchronous (did-not-suspend) fast path -- no suspension point at all.
            suspend fun resultOkSync(x: Int): Result<Int> = Result.success(x + 1)
            suspend fun resultFailSync(x: Int): Result<Int> = Result.failure(BoomException("sync failure"))
            suspend fun resultCrashSync(): Result<Int> = throw BoomException("sync crash")

            // Genuine suspend-then-resume on a background thread -- forces the real async resumeWith path.
            suspend fun resultOk(x: Int, gate: Gate): Result<Int> = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resume(Result.success(x + 1)) }, "kettle-resumer").start()
            }

            suspend fun resultFail(gate: Gate): Result<Int> = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resume(Result.failure(BoomException("async failure"))) }, "kettle-resumer").start()
            }

            // resumeWithException (not resume(Result.failure(...))) -- the genuine CPS-level crash signal,
            // distinct from a legitimate Result.failure body value.
            suspend fun resultCrash(gate: Gate): Result<Int> = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resumeWithException(BoomException("async crash")) }, "kettle-resumer").start()
            }
        """

        fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "SuspendResult.kt" to FIXTURE_SOURCE.trimIndent())

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path
        ) = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            Files.createDirectories(tmp.resolve(name)),
            extraClasspath = listOf(classesDir, kotlinStdlibJar, kettleRuntimeJar),
            options = listOf("-Werror"),
        )

        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String
        ): Any? {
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
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspendresult.$name",
                "run",
            )
        }
    }

    @Test
    fun `SC1 sync -- success body genuinely boxes a real kotlin Result on the synchronous fast path`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultOkSync",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.resultOkSync
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ResultOkSync:
              def run: String =
                val f = Future.fromSuspend(resultOkSync(41))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, Duration.Inf).toString}"
            """.trimIndent(),
        )
        assertEquals("true:Success(42)", result)
    }

    @Test
    fun `SC2 sync -- Result-failure body still succeeds the Future, carrying a real boxed failed Result`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultFailSync",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.resultFailSync
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ResultFailSync:
              def run: String =
                val f = Future.fromSuspend(resultFailSync(41))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, Duration.Inf).toString}"
            """.trimIndent(),
        )
        assertEquals("true:Failure(kettle.sample.BoomException: sync failure)", result)
    }

    @Test
    fun `SC3 sync -- a genuine synchronous crash still fails the Future, never a successful Result-failure`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultCrashSync",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.resultCrashSync
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ResultCrashSync:
              def run: String =
                val f = Future.fromSuspend(resultCrashSync())
                val completedOnReturn = f.isCompleted
                val e = Await.result(f.failed, Duration.Inf)
                s"${'$'}completedOnReturn:${'$'}{e.getClass.getName}:${'$'}{e.getMessage}"
            """.trimIndent(),
        )
        assertEquals("true:kettle.sample.BoomException:sync crash", result)
    }

    @Test
    fun `SC1 async -- success body genuinely boxes a real kotlin Result after a real suspend-then-resume`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultOk",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.{Gate, resultOk}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object ResultOk:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend(resultOk(41, gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds).toString}"
            """.trimIndent(),
        )
        assertEquals("false:Success(42)", result)
    }

    @Test
    fun `SC2 async -- Result-failure body still succeeds the Future after a real suspend-then-resume`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultFail",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.{Gate, resultFail}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object ResultFail:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend(resultFail(gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds).toString}"
            """.trimIndent(),
        )
        assertEquals("false:Failure(kettle.sample.BoomException: async failure)", result)
    }

    @Test
    fun `SC3 async -- a genuine crash after a real suspend-then-resume still fails the Future`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ResultCrash",
            //language=Scala
            """
            package kettle.consumer.suspendresult
            import kettle.sample.{resultCrash, Gate}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object ResultCrash:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend(resultCrash(gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                val e = Await.result(f.failed, 10.seconds)
                s"${'$'}completedOnReturn:${'$'}{e.getClass.getName}:${'$'}{e.getMessage}"

            """.trimIndent(),
        )
        assertEquals("false:kettle.sample.BoomException:async crash", result)
    }
}
