package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Rung 3, real pipeline (real kotlinc + `KettlePluginRegistrar`, into TASTY a real scalac resolves,
 * typechecks under `-Werror`, and EXECUTES), for the three runtime-backing gaps `examples/arrow-showcase`
 * surfaced building a real example project end-to-end (2026-08-28) — each one typechecked cleanly but
 * crashed at runtime BEFORE this fix, with no automated test anywhere in this repository having exercised
 * the exact shape needed to catch it:
 *
 * - FIDELITY-09: a data class's own companion method beyond the synthesized `apply`/`unapply`.
 * - FIDELITY-10: a top-level Kotlin `val` property (as opposed to a `fun`).
 * - FIDELITY-11: a plain (non-data, non-enum) class's own constructor property accessor.
 *
 * See `RuntimeBackingSpecTest`'s own `FIDELITY-09`/`FIDELITY-10`/`FIDELITY-11` tests for the unit-level
 * proof of the [dev.kettle.emitter.classfile.RuntimeBackingSpec]/bytecode-generation mechanism; this class
 * is the real-pipeline rung that proves the whole chain, not just the isolated mechanism.
 */
class PropertyAndAccessorRuntimeBackingAcceptanceTest {
    companion object {
        //language=kotlin
        private val FIXTURE_SOURCE =
            """
            package kettle.sample

            // FIDELITY-10: a top-level val, not just a fun.
            val greeting: String = "hello from kettle"

            // FIDELITY-09: a data class whose companion declares a method beyond apply/unapply.
            data class Point(val x: Int, val y: Int) {
                companion object {
                    fun origin(): Point = Point(0, 0)
                }
            }

            // FIDELITY-11: a plain (non-data) class's own constructor property.
            class Box<out A>(val value: A)
            """.trimIndent()

        private fun fixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
            tmp,
            "Fixture.kt" to FIXTURE_SOURCE,
        )

        /** Test-harness-only classpath addition — same idiom as `ExtensionRuntimeRoundTripTest`. */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    @Test
    fun `FIDELITY-10 -- a top-level val property is readable and returns the real value`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        //language=Scala
        val consumer =
            """
            package kettle.consumer.props

            import kettle.sample.greeting

            object GreetingConsumer:
              def run: String = greeting
            """.trimIndent()

        val compiled =
            ScalaOracle.compile(
                mapOf("GreetingConsumer.scala" to consumer),
                Files.createTempDirectory(tmp, "scala-out"),
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "scalac rejected a top-level val read:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.props.GreetingConsumer",
                "run",
            ) as String
        assertEquals(
            "hello from kettle",
            result,
            "if this fails with NoSuchMethodError rather than returning the real value, FIDELITY-10's " +
                "getter-forwarder fix regressed",
        )
    }

    @Test
    fun `FIDELITY-09 -- a data class companion's own method beyond apply-unapply executes and returns the real value`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(
            out.attribution.runtimeBacking.skipped.none { it.contains("origin") },
            "runtime backing skipped the companion forwarder: " + out.attribution.runtimeBacking.skipped,
        )

        //language=Scala
        val consumer =
            """
            package kettle.consumer.props

            import kettle.sample.Point

            object OriginConsumer:
              def run: String =
                val p = Point.origin()
                s"${'$'}{p.x},${'$'}{p.y}"
            """.trimIndent()

        val compiled =
            ScalaOracle.compile(
                mapOf("OriginConsumer.scala" to consumer),
                Files.createTempDirectory(tmp, "scala-out"),
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "scalac rejected a companion factory call:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.props.OriginConsumer",
                "run",
            ) as String
        assertEquals(
            "0,0",
            result,
            "if this fails with NoSuchMethodError rather than returning the real value, FIDELITY-09's " +
                "CASE_CLASS companion forwarder fix regressed",
        )
    }

    @Test
    fun `FIDELITY-11 -- a plain class's own constructor property is readable and returns the real value`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        //language=Scala
        val consumer =
            """
            package kettle.consumer.props

            import kettle.sample.Box

            object BoxConsumer:
              def run: String =
                val b = new Box[String]("hi")
                b.value
            """.trimIndent()

        val compiled =
            ScalaOracle.compile(
                mapOf("BoxConsumer.scala" to consumer),
                Files.createTempDirectory(tmp, "scala-out"),
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "scalac rejected a plain class's own property read:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.props.BoxConsumer",
                "run",
            ) as String
        assertEquals(
            "hi",
            result,
            "if this fails with NoSuchMethodError rather than returning the real value, FIDELITY-11's " +
                "PLAIN_ACCESSORS fix regressed",
        )
    }
}
