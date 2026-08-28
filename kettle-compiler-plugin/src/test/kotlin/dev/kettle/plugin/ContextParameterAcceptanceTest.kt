package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * CTXREC-01 (`.planning/REQUIREMENTS.md`), proven the way `ROADMAP.md` words it: from REAL Kotlin source,
 * through the real Kettle compiler plugin, into TASTY a real scalac resolves, EXECUTED on a real JVM.
 *
 * Encoding decision (10-02/10-03, measured): Kotlin's stable `context(name: Type)` context PARAMETERS
 * (not the old, being-removed `context(Foo)` context RECEIVER syntax) are translated to an ordinary Scala 3
 * `using`-clause method (`def f(using logger: Logger): R`) — a `GIVEN`-flagged `PARAM` on the exact
 * `PARAM`/`SPLITCLAUSE` shape `Scala3TreePickler.defDef()` already writes for EXT-01's receiver clause — NOT
 * the literal `Foo ?=> R` context-function-VALUE encoding. 10-02 measured both erase to a byte-identical JVM
 * descriptor and support byte-identical caller syntax (implicit `given` auto-supply AND explicit
 * `f(using x)` application); the `using`-clause shape was chosen because it reuses EXT-01's proven pickler
 * machinery with a single new flag byte, at zero measured caller-visible cost.
 *
 * This class proves the TOP-LEVEL (module-facade-forwarded) shape only — a real Kotlin file-level
 * `context(...)` function, forwarded through [dev.kettle.emitter.classfile.RuntimeBackingSpec]'s
 * `facadeForwarders` (10-05 Task 1's descriptor-leading-context-params change), executed via the real
 * `MODULE$` forwarder path `ExtensionRuntimeRoundTripTest` established. `ContextParameterAcceptanceTest`
 * (this file, extended by 10-05 Task 3) additionally proves the class-member (non-forwarded) shape, the
 * zero-own-parameter clause shape, and the context+extension-receiver combination.
 *
 * **What this class proves:** top-level (module-facade-forwarded) execution via implicit `given` and
 * explicit `using`, a two-context-parameter clause, a genuine negative control, class-member (non-forwarded)
 * execution, the zero-own-parameter `[PARAM(GIVEN), EMPTYCLAUSE]` clause shape, and — since 10-04 measured
 * the context+extension-receiver combination is MAPPED, not refused — that combination's own execution too.
 *
 * **What this class does NOT prove:** `arrow.core.raise`'s own context-receiver-shaped `Raise` DSL
 * translation (explicitly out of scope per 10-CONTEXT.md and FIDELITY-07's tracked residual note), and it
 * does not prove the literal `Foo ?=> R` context-function-VALUE encoding (deliberately not implemented —
 * 10-02 measured identical erasure and identical caller syntax for the cheaper `using`-clause shape, see
 * above). Only 10-06, this phase's closing plan, may tick CTXREC-01 in `.planning/REQUIREMENTS.md`.
 */
class ContextParameterAcceptanceTest {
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
        const val CTX_FIXTURE =
            """
            package kettle.sample

            class Logger {
                val seen = StringBuilder()
                fun log(message: String) { seen.append(message) }
            }

            context(logger: Logger)
            fun greet(name: String): String { logger.log("greeting " + name); return "hello " + name }

            context(logger: Logger, extra: String)
            fun greetTwo(name: String): String { logger.log(extra); return "hi " + name }

            context(logger: Logger)
            fun noOwnParams(): String { logger.log("bare"); return "bare" }
            """

        //language=kotlin
        const val CTX_MEMBER_FIXTURE =
            """
            package kettle.sample

            class Logger2 {
                val seen = StringBuilder()
                fun log(message: String) { seen.append(message) }
            }

            class Service(val prefix: String) {
                context(logger: Logger2)
                fun handle(n: Int): String { logger.log("h" + n); return prefix + n }
            }

            class Box(val value: Int)

            context(logger: Logger2)
            fun Box.described(): String { logger.log("d"); return "box:" + value }
            """

        private fun fixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "Ctx.kt" to CTX_FIXTURE.trimIndent())

        private fun memberFixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "CtxMember.kt" to CTX_MEMBER_FIXTURE.trimIndent())

        private fun compile(
            out: KettleEmittedOutput,
            tmp: Path,
            fileName: String,
            source: String,
            werror: Boolean = true,
        ): ScalaCompileResult =
            ScalaOracle.compile(
                mapOf(fileName to source),
                Files.createTempDirectory(tmp, "scala-out"),
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )

        /** Runs [name].scala's `run` method, real kotlinc -> real Kettle plugin -> real scalac -> real JVM. */
        fun run(
            tmp: Path,
            out: KettleEmittedOutput,
            name: String,
            @Language("Scala") source: String,
        ): Any? {
            val consumerOut = Files.createDirectories(tmp.resolve(name))
            val compiled = compile(out, consumerOut, "$name.scala", source)
            assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ctx.$name",
                "run",
            )
        }
    }

    @Test
    fun `the fixture compiles through the real Kettle plugin with zero Kettle warnings`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        // Measured (not assumed): the real file-facade `.tasty` name is `Ctx$package.tasty` -- the
        // synthetic `$package` module object's own TASTY unit, not `CtxKt.tasty` (kotlinc's REAL CLASS
        // FILE host, which greet/greetTwo/noOwnParams forward to at runtime, per RuntimeBackingSpec).
        assertTrue(
            out.files.any { it == $$"kettle/sample/Ctx$package.tasty" },
            $$"expected a kettle/sample/Ctx$package.tasty file facade; got: " + out.files,
        )
    }

    @Test
    fun `a top-level context-parameter function executes with the context supplied by an implicit given`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger, greet}

            object GivenConsumer:
              def run: String =
                val l = new Logger()
                given Logger = l
                val r = greet("bob")
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "GivenConsumer", consumerSource)
        assertEquals("LOG:greeting bob|hello bob", result)
    }

    @Test
    fun `the same context-parameter function executes with an explicit using application`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger, greet}

            object ExplicitUsingConsumer:
              def run: String =
                val l = new Logger()
                val r = greet(using l)("bob")
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "ExplicitUsingConsumer", consumerSource)
        assertEquals("LOG:greeting bob|hello bob", result)
    }

    @Test
    fun `a function with two context parameters executes with both context parameters supplied by given`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger, greetTwo}

            object TwoContextConsumer:
              def run: String =
                val l = new Logger()
                given Logger = l
                given String = "X"
                val r = greetTwo("bob")
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "TwoContextConsumer", consumerSource)
        assertEquals("LOG:X|hi bob", result)
    }

    @Test
    fun `a negative control -- removing the given from scope genuinely fails to compile`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger, greet}

            object MissingGivenConsumer:
              def run: String = greet("bob")
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("MissingGivenConsumer"))
        // no -Werror: a genuine "no given instance" error is expected, not a warning promoted to an error.
        val compiled = compile(out, consumerOut, "MissingGivenConsumer.scala", consumerSource, werror = false)
        assertFalse(
            compiled.success,
            "expected greet(\"bob\") with no given Logger in scope to be rejected:\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("Logger"),
            "expected the diagnostic to name Logger:\n" + compiled.output,
        )
    }

    // ---- 10-05 Task 3: class-member, zero-own-parameter, and the context+extension-receiver combination ----

    @Test
    fun `a Kotlin class-member context-parameter function executes from Scala 3 with the context supplied by given`(
        @TempDir tmp: Path,
    ) {
        val out = memberFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger2, Service}

            object MemberConsumer:
              def run: String =
                val l = new Logger2()
                given Logger2 = l
                val s = new Service("id-")
                val r = s.handle(7)
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "MemberConsumer", consumerSource)
        assertEquals("LOG:h7|id-7", result)
    }

    @Test
    fun `a zero-own-parameter contextual function executes with the context supplied by given`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Logger, noOwnParams}

            object BareConsumer:
              def run: String =
                val l = new Logger()
                given Logger = l
                val r = noOwnParams()
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "BareConsumer", consumerSource)
        assertEquals("LOG:bare|bare", result)
    }

    @Test
    fun `a contextual extension function -- the context+extension-receiver combination -- executes correctly, MAPPED per 10-04's verdict`(
        @TempDir tmp: Path,
    ) {
        // 10-04-SUMMARY.md: the context+extension-receiver combination is MAPPED, not refused (10-02
        // measured EXTENSION_WITH_USING_IS_REPRODUCIBLE == true, 10-03 wired the pickler for it, 10-04's
        // mapper adds zero refusal logic). This is the positive execution proof: a real Kotlin
        // `context(logger: Logger2) fun Box.described(): String`, forwarded through Kettle's real
        // MODULE_FACADE runtime backing, called with `given Logger2` in scope.
        val out = memberFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.ctx
            import kettle.sample.{Box, Logger2, described}

            object DescribedConsumer:
              def run: String =
                val l = new Logger2()
                given Logger2 = l
                val box = new Box(5)
                val r = box.described()
                "LOG:" + l.seen.toString + "|" + r
            """.trimIndent()
        val result = run(tmp, out, "DescribedConsumer", consumerSource)
        assertEquals("LOG:d|box:5", result)
    }
}
