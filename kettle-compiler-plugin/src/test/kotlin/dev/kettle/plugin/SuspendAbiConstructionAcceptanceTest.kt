package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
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
 * Phase 51's closing acceptance proof (SUSPEND-02): `suspend fun` support, tested end to end -- real kotlinc
 * 2.4.0 -> real Kettle plugin -> real scalac -> real JVM, driven through `kettle-runtime`'s own real
 * `dev.kettle.runtime.FutureContinuation.callSuspend` adapter (Phase 50's output). Every prior 51-0N plan
 * (51-01 pickler primitives, 51-02 mapper wiring, 51-03 runtime backing) is proven only at the unit/golden-byte
 * level -- ROADMAP SC3/SC4 both require REAL execution, which is what this class proves.
 *
 * **SC3** (this project's own named highest-probability regression class -- forced boxing/erasure-descriptor
 * mismatch on a PRIMITIVE suspend return): `answer()`/`greetString()`/`triple(x)` below.
 *
 * **SC4 scenario 2 of 3** (suspend+context-param): `greetSuspend`, proven working here.
 *
 * SC4 scenarios 1 and 3 (suspend+default-argument, suspend+value-class-parameter) are Task 2's own job.
 */
class SuspendAbiConstructionAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        // kettle-runtime is needed only on the CONSUMER's own classpath, to call FutureContinuation.callSuspend
        // -- never on the derived facade's own compile classpath (the trailing `using` clause references
        // kotlin.coroutines.Continuation[T] directly, per 51-CONTEXT.md's locked decision).
        val kettleRuntimeJar: Path by lazy {
            Paths.get(
                Class
                    .forName("dev.kettle.runtime.FutureContinuation")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        // The clean, zero-refusal fixture: SC3's primitive/reference/non-zero-arity shapes plus SC4's
        // context+suspend compounding. Kept separate from the two deliberately-refusing/measured fixtures
        // Task 2 adds, so `out.kettleWarnings.isEmpty()` stays a meaningful assertion for every test using it.
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            interface Logger { fun log(msg: String) }

            suspend fun answer(): Int = 42

            suspend fun greetString(): String = "hi"

            suspend fun triple(x: Int): Int = x * 3

            context(logger: Logger)
            suspend fun greetSuspend(name: String): String {
                logger.log("hi " + name)
                return "hello " + name
            }
            """

        fun fixture(tmp: Path, @Language("kotlin") source: String = FIXTURE_SOURCE): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "Suspend.kt" to source.trimIndent())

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
                extraClasspath = listOf(classesDir, kotlinStdlibJar, kettleRuntimeJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        }

        /** Real kotlinc -> real Kettle plugin -> real scalac -> real JVM, against the clean [FIXTURE_SOURCE]. */
        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
        ): Any? {
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped.isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
                "kettle.consumer.suspend.$name",
                "run",
            )
        }
    }

    // ---- Task 1: SC3 primitive-return + SC4 suspend+context-param ----

    @Test
    fun `suspend fun answer() Int returns 42 on a real JVM via FutureContinuation`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "PrimitiveReturn",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.answer
            import dev.kettle.runtime.FutureContinuation
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object PrimitiveReturn:
              def run: Int = Await.result(FutureContinuation.callSuspend[Int](c => answer()(using c)), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(42, result, "expected suspend fun answer(): Int to return 42; got: $result")
    }

    @Test
    fun `suspend fun greetString() String returns hi -- the reference-return differential half of SC3`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ReferenceReturn",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.greetString
            import dev.kettle.runtime.FutureContinuation
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ReferenceReturn:
              def run: String = Await.result(FutureContinuation.callSuspend[String](c => greetString()(using c)), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals("hi", result, "expected suspend fun greetString(): String to return \"hi\"; got: $result")
    }

    @Test
    fun `suspend fun triple(x) composes correctly with a non-empty ordinary param clause on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "NonZeroArity",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.triple
            import dev.kettle.runtime.FutureContinuation
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object NonZeroArity:
              def run: Int = Await.result(FutureContinuation.callSuspend[Int](c => triple(7)(using c)), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(21, result, "expected suspend fun triple(7): Int to return 7 * 3 = 21; got: $result")
    }

    @Test
    fun `SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME function`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ContextSuspend",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{Logger, greetSuspend}
            import dev.kettle.runtime.FutureContinuation
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ContextSuspend:
              def run: String =
                val l = new Logger { def log(msg: String): Unit = () }
                given Logger = l
                Await.result(FutureContinuation.callSuspend[String](c => greetSuspend("bob")(using c)), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(
            "hello bob",
            result,
            "expected the composed context+suspend call to return \"hello bob\"; got: $result",
        )
    }
}
