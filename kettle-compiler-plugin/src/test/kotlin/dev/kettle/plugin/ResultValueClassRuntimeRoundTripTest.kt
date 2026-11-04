package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.contextParametersFlagArgs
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
 * positions, both success and failure bodies -- the new `DIRECT_BOX_BRIDGE` runtime backing genuinely
 * `box-impl`s the raw return / `unbox-impl`s the incoming argument, not merely typechecks.
 *
 * `kotlin.Result` has no INSTANCE-dispatchable `isSuccess`/`getOrThrow` (real kotlinc compiles those
 * `-impl`-suffixed and STATIC-only -- see evidence/62.2-05); its own instance-overridden `toString()` IS
 * real and dispatchable (`Success(42)`/`Failure(<exception>)`, ground-truth measured), so THAT is what a
 * genuine Scala consumer -- unaware of Kotlin's own synthetic instance-dispatch conventions -- can actually
 * call to inspect a returned `Result` instance.
 */
class ResultValueClassRuntimeRoundTripTest {
    companion {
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

        //language=kotlin
        const val RECEIVER_FIXTURE_SOURCE = """
            package kettle.sample.receiver

            class Tag(val label: String)
            class Peeker { fun Result<Int>.peek(): String = "peek:" + getOrNull() }

            fun ok(x: Int): Result<Int> = Result.success(x)
            fun <A, B> Result<A>.flatMapR(transform: (A) -> Result<B>): Result<B> = fold({ transform(it) }, { Result.failure(it) })
            fun Result<Int>.describe(): String = "seen:" + getOrNull()
            fun ((Int) -> Int).asResult(seed: Int): Result<Int> = Result.success(this(seed))
            context(tag: Tag) fun Result<Int>.tagged(): String = tag.label + ":" + getOrNull()
        """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE
        ) = KettleEmittedClasspath.from(
            tmp,
            "OrdinaryResult.kt" to source.trimIndent(),
            extraArgs = contextParametersFlagArgs(),
        )

        /** [ordinaryResultOk]/[ordinaryResultFail]/[ordinaryResultParam]'s own ordinary same-named
         *  [dev.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder] attempt used to be built regardless
         *  of the bridge -- its own descriptor assumed the TASTY-declared `Lkotlin/Result;` shape, which
         *  real kotlinc's bare-`Object` direct-position host never has. `methodForwarders` now suppresses
         *  that duplicate attempt once a `DIRECT_BOX_BRIDGE` actually backs the same def, so this fixture
         *  produces zero diagnostics -- not merely the previously-tolerated, always-expected skip set. */
        fun assertNoSkips(skipped: List<String>) {
            assertTrue(skipped.isEmpty(), "unexpected runtime-backing skips: $skipped")
        }

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path
        ) = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            Files.createDirectories(tmp.resolve(name)),
            extraClasspath = [classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
    }

    @Test
    fun `zero diagnostics -- ordinaryResultOk-Fail-Param are never refused as VALUE_CLASS`(
        @TempDir tmp: Path
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertNoSkips(out.attribution.runtimeBacking.skipped)
    }

    @Test
    fun `a direct-position Result return genuinely round-trips -- success body`(
        @TempDir tmp: Path
    ) {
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
            [compiled.outDir, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.resultvc.OrdinaryResultOk",
            "run",
        )
        assertEquals("Success(42)", result)
    }

    @Test
    fun `a direct-position Result return genuinely round-trips -- failure body`(
        @TempDir tmp: Path
    ) {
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
            [compiled.outDir, out.classesDir, kotlinStdlibJar],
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
            [compiled.outDir, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.resultvc.OrdinaryResultParam",
            "run",
        )
        assertEquals(true, result)
    }

    @Test
    fun `Result receivers derive with zero skips and zero warnings`(
        @TempDir tmp: Path
    ) {
        val out = fixture(tmp, RECEIVER_FIXTURE_SOURCE)
        println("skipped: ${out.attribution.runtimeBacking.skipped}")
        println("kettleWarnings: ${out.kettleWarnings}")
        // Empty kettleWarnings also proves the IR front end raises no CONTEXT_RECEIVER_OR_RAISE refusal for
        // a context-parameter function sharing a receiver -- that gate is checked ahead of emission, so a
        // warning would have appeared here if it had fired.
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertNoSkips(out.attribution.runtimeBacking.skipped)
    }

    @Test
    fun `Result receivers execute from a real Scala call`(
        @TempDir tmp: Path
    ) {
        val out = fixture(tmp, RECEIVER_FIXTURE_SOURCE)
        //language=Scala
        val consumer = """
            package kettle.consumer.resultrecv
            import kettle.sample.receiver.*

            object ResultReceivers:
              def run: String =
                val a = ok(20).flatMapR(x => ok(x + 1)).toString
                val b = ok(5).describe()
                val c = ((n => n * 3): kotlin.jvm.functions.Function1[Int, Int]).asResult(4).toString
                given Tag = Tag("t")
                val d = ok(9).tagged()
                val p = Peeker()
                val e = { import p.*; ok(2).peek() }
                List(a, b, c, d, e).mkString("|")
        """.trimIndent()
        val compiled = compileConsumer(tmp, "ResultReceivers", consumer, out.classesDir)
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            [compiled.outDir, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.resultrecv.ResultReceivers",
            "run",
        )
        assertEquals("Success(21)|seen:5|Success(12)|t:9|peek:2", result)
    }
}
