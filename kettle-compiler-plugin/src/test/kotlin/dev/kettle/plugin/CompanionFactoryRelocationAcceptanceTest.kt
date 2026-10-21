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
 * A Kotlin top-level function named like a class that also declares a companion object must not hide that
 * companion from a Scala 3 caller. This fixture pins the end-to-end shape: the class and its same-named
 * factory live in separate files, the factory keeps both a non-trailing and a trailing default argument, and
 * an enum plus a companion-less class act as controls for the cases the fix does not reach.
 */
class CompanionFactoryRelocationAcceptanceTest {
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
        const val CFG_SOURCE = """
            package kettle.sample

            abstract class Cfg(val tag: String, val width: Int) {
                companion object Default : Cfg("type", 0)
            }

            internal class CfgImpl(tag: String, width: Int) : Cfg(tag, width)
            """

        //language=kotlin
        const val CFG_FACTORY_SOURCE = """
            package kettle.sample

            fun Cfg(from: Cfg = Cfg.Default, width: Int, build: (StringBuilder) -> Unit = {}): Cfg {
                val sb = StringBuilder(from.tag)
                build(sb)
                return CfgImpl(sb.toString(), width)
            }
            """

        //language=kotlin
        const val CONTROLS_SOURCE = """
            package kettle.sample

            enum class Mode { A, B }
            fun Mode(i: Int): Mode = Mode.entries[i]

            class Plain(val n: Int)
            fun Plain(s: String): Plain = Plain(s.length)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(
        tmp,
        "Cfg.kt" to CFG_SOURCE.trimIndent(),
        "CfgFactory.kt" to CFG_FACTORY_SOURCE.trimIndent(),
        "Controls.kt" to CONTROLS_SOURCE.trimIndent(),
    )

    private data class ProbeOutcome(
        val emitted: KettleEmittedOutput,
        val compiled: ScalaCompileResult,
        val result: Any?,
    )

    /** Compiles the fixture, then compiles and (if that succeeds) runs one probe against it. Prints every
     *  observable signal before any assertion runs, so a failing run keeps its own evidence. */
    private fun compileAndRun(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): ProbeOutcome {
        val out = fixture(tmp)
        println("[$name] kettleWarnings: ${out.kettleWarnings}")
        println("[$name] runtimeBacking.skipped: ${out.attribution.runtimeBacking.skipped}")
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        println("[$name] scalac success=${compiled.success}")
        println("[$name] scalac output:\n${compiled.output}")
        val result = if (compiled.success) {
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.relocation.$name",
                "run",
            )
        } else {
            null
        }
        return ProbeOutcome(out, compiled, result)
    }

    private fun assertCleanEmission(outcome: ProbeOutcome) {
        assertTrue(
            outcome.emitted.kettleWarnings.isEmpty(),
            "expected no Kettle warnings; got: ${outcome.emitted.kettleWarnings}",
        )
        assertTrue(
            outcome.emitted.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${outcome.emitted.attribution.runtimeBacking.skipped}",
        )
    }

    @Test
    fun `a bare qualified reference to the companion named like the factory resolves and returns the real singleton`(
        @TempDir tmp: Path,
    ) {
        val outcome = compileAndRun(
            tmp,
            "CfgDefaultReferenceProbe",
            """
            package kettle.consumer.relocation

            object CfgDefaultReferenceProbe:
              def run: String =
                val d: AnyRef = kettle.sample.Cfg.Default
                d.getClass.getName + "|" + (d eq classOf[kettle.sample.Cfg].getField("Default").get(null)) + "|" + d.asInstanceOf[kettle.sample.Cfg].tag
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("kettle.sample.Cfg\$Default|true|type", outcome.result)
    }

    @Test
    fun `an explicit import of the companion resolves`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "CfgDefaultImportProbe",
            """
            package kettle.consumer.relocation

            import kettle.sample.Cfg.Default

            object CfgDefaultImportProbe:
              def run: String =
                val d: AnyRef = Default
                d.getClass.getName + "|" + d.asInstanceOf[kettle.sample.Cfg].tag
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("kettle.sample.Cfg\$Default|type", outcome.result)
    }

    @Test
    fun `the reduced-arity factory still drops both the non-trailing and trailing defaults`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "CfgReducedArityProbe",
            """
            package kettle.consumer.relocation

            object CfgReducedArityProbe:
              def run: String =
                val c = kettle.sample.Cfg(3)
                c.tag + ":" + c.width
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("type:3", outcome.result)
    }

    @Test
    fun `the full-arity factory still executes`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "CfgFullArityProbe",
            """
            package kettle.consumer.relocation

            object CfgFullArityProbe:
              def run: String =
                val base = kettle.sample.Cfg(0)
                val c = kettle.sample.Cfg(base, 4, (sb: java.lang.StringBuilder) => { sb.append("!"); kotlin.Unit.INSTANCE })
                c.tag + ":" + c.width
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("type!:4", outcome.result)
    }

    @Test
    fun `the full-arity factory accepts the companion singleton itself`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "CfgFullArityFromDefaultProbe",
            """
            package kettle.consumer.relocation

            object CfgFullArityFromDefaultProbe:
              def run: String =
                val c = kettle.sample.Cfg(kettle.sample.Cfg.Default.asInstanceOf[kettle.sample.Cfg], 5, (sb: java.lang.StringBuilder) => { sb.append("?"); kotlin.Unit.INSTANCE })
                c.tag + ":" + c.width
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("type?:5", outcome.result)
    }

    // The companion handle's own static type is a member-less nested type (it declares no members at
    // all), so a real member of the companion singleton is reached through an explicit
    // `asInstanceOf[Cfg]`, never through a bare selection on the handle itself. When this tripwire fails
    // (the handle starts exposing Cfg's members), restore a real value assertion.
    @Test
    fun `the companion handle's own static type does not expose the companion's members`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "CfgDefaultMemberAccessProbe",
            """
            package kettle.consumer.relocation

            object CfgDefaultMemberAccessProbe:
              def run: String = kettle.sample.Cfg.Default.tag
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            !outcome.compiled.success,
            "expected the measured member-less-handle compile failure to still reproduce; if it now " +
                "compiles, the handle exposes Cfg's members again -- restore a real value assertion\n\n" +
                outcome.compiled.output,
        )
        assertTrue(
            outcome.compiled.output.contains("value tag is not a member of kettle.sample.Cfg.Default"),
            "expected the real measured 'is not a member' error fragment; actual output:\n\n" + outcome.compiled.output,
        )
    }

    @Test
    fun `an enum with a same-named factory keeps today's behaviour`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "ModeControlProbe",
            """
            package kettle.consumer.relocation

            object ModeControlProbe:
              def run: String = kettle.sample.Mode(1).toString
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("B", outcome.result)
    }

    @Test
    fun `a class without a companion keeps its same-named package-level factory`(@TempDir tmp: Path) {
        val outcome = compileAndRun(
            tmp,
            "PlainControlProbe",
            """
            package kettle.consumer.relocation

            object PlainControlProbe:
              def run: String =
                val p = kettle.sample.Plain("abc")
                p.n.toString + "|" + new kettle.sample.Plain(7).n
            """.trimIndent(),
        )
        assertCleanEmission(outcome)
        assertTrue(
            outcome.compiled.success,
            "consumer compilation against Kettle TASTY failed:\n" + outcome.compiled.output,
        )
        assertEquals("3|7", outcome.result)
    }
}
