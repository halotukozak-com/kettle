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
 * Proves VALCLASS-05's ordinary-function shape by real composition: a Kotlin (non-suspend) top-level
 * function returning/taking `kotlin.Result<T>` DIRECTLY goes through the full real pipeline (real kotlinc
 * -> Kettle plugin -> real scalac -> real JVM) and round-trips correctly on both return and parameter
 * positions, both success and failure bodies -- the new `RESULT_DIRECT_BRIDGE` runtime backing genuinely
 * `box-impl`s the raw return / `unbox-impl`s the incoming argument, not merely typechecks.
 *
 * `kotlin.Result` has no INSTANCE-dispatchable `isSuccess`/`getOrThrow` (real kotlinc compiles those
 * `-impl`-suffixed and STATIC-only -- see evidence/62.2-05); its own instance-overridden `toString()` IS
 * real and dispatchable (`Success(42)`/`Failure(<exception>)`, ground-truth measured), so THAT is what a
 * genuine Scala consumer -- unaware of Kotlin's own synthetic instance-dispatch conventions -- can actually
 * call to inspect a returned `Result` instance.
 */
class ResultValueClassRuntimeRoundTripTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            class BoomException(message: String) : RuntimeException(message)

            fun ordinaryResultOk(x: Int): Result<Int> = Result.success(x + 1)
            fun ordinaryResultFail(x: Int): Result<Int> = Result.failure(BoomException("ordinary failure"))
            fun ordinaryResultParam(r: Result<Int>): Boolean = r.isSuccess
        """

        fun fixture(tmp: Path, @Language("kotlin") source: String = FIXTURE_SOURCE) =
            KettleEmittedClasspath.from(tmp, "OrdinaryResult.kt" to source.trimIndent())

        /** [ordinaryResultOk]/[ordinaryResultFail]/[ordinaryResultParam]'s own ordinary same-named
         *  [dev.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder] attempt (built by `methodForwarders`
         *  for every top-level function, independent of the new bridge) is EXPECTED to skip here -- its
         *  own descriptor assumes the TASTY-declared `Lkotlin/Result;` shape, which real kotlinc's
         *  bare-`Object` direct-position host never has. Harmless: the REAL, working method is the new
         *  `RESULT_DIRECT_BRIDGE` bridge, verified separately below via actual invocation. */
        fun assertOnlyExpectedSkips(skipped: List<String>) {
            val unexpected = skipped.filterNot { reason ->
                listOf("ordinaryResultOk", "ordinaryResultFail", "ordinaryResultParam").any { reason.contains(it) } &&
                    reason.contains("declares under")
            }
            assertTrue(unexpected.isEmpty(), "unexpected runtime-backing skips: $unexpected")
        }

        fun compileConsumer(tmp: Path, name: String, @Language("Scala") source: String, classesDir: Path) =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                Files.createDirectories(tmp.resolve(name)),
                extraClasspath = listOf(classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
    }

    @Test
    fun `zero diagnostics -- ordinaryResultOk-Fail-Param are never refused as VALUE_CLASS`(@TempDir tmp: Path) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertOnlyExpectedSkips(out.attribution.runtimeBacking.skipped)
    }

    @Test
    fun `a direct-position Result return genuinely round-trips -- success body`(@TempDir tmp: Path) {
        val out = fixture(tmp)
        val compiled = compileConsumer(
            tmp,
            "OrdinaryResultOk",
            //language=Scala
            """
            package kettle.consumer.resultvc
            import kettle.sample.ordinaryResultOk

            object OrdinaryResultOk:
              def run: String = ordinaryResultOk(41).toString()
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.resultvc.OrdinaryResultOk",
            "run",
        )
        assertEquals("Success(42)", result)
    }

    @Test
    fun `a direct-position Result return genuinely round-trips -- failure body`(@TempDir tmp: Path) {
        val out = fixture(tmp)
        val compiled = compileConsumer(
            tmp,
            "OrdinaryResultFail",
            //language=Scala
            """
            package kettle.consumer.resultvc
            import kettle.sample.ordinaryResultFail

            object OrdinaryResultFail:
              def run: String = ordinaryResultFail(41).toString()
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.resultvc.OrdinaryResultFail",
            "run",
        )
        assertEquals("Failure(kettle.sample.BoomException: ordinary failure)", result)
    }

    @Test
    fun `a direct-position Result parameter genuinely round-trips -- unboxes a real, returned Result instance`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        // Scala code cannot construct a kotlin.Result directly (its own <init> is private) -- the parameter
        // direction obtains its instance via a prior return-position call, exactly like evidence/62.2-00's
        // own fixture never attempts direct Scala-side construction.
        val compiled = compileConsumer(
            tmp,
            "OrdinaryResultParam",
            //language=Scala
            """
            package kettle.consumer.resultvc
            import kettle.sample.{ordinaryResultOk, ordinaryResultParam}

            object OrdinaryResultParam:
              def run: Boolean = ordinaryResultParam(ordinaryResultOk(41))
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.resultvc.OrdinaryResultParam",
            "run",
        )
        assertEquals(true, result)
    }
}
