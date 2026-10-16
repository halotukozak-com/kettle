package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Real-JVM round trips for a value class used as a class property or constructor parameter type.
 */
class ValueClassMemberPositionAcceptanceTest {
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
        const val PROPERTY_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            class Box(val m: Meters) {
                var mutM: Meters = m
                val plainCount: Int = 7
            }

            data class Pointy(val m: Meters)

            fun makeBox(v: Double): Box = Box(Meters(v))
            fun makePointy(v: Double): Pointy = Pointy(Meters(v))
            """

        //language=kotlin
        const val SWEEP_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            interface HasM { val m: Meters }
            class ImplM(override val m: Meters) : HasM
            class NullableHolder(val om: Meters?)
            enum class Lane(val w: Meters) { A(Meters(1.0)) }
            val topM: Meters = Meters(2.0)
            object Holder { val om: Meters = Meters(3.0) }

            fun makeImpl(v: Double): HasM = ImplM(Meters(v))
            fun makeNullable(v: Double): NullableHolder = NullableHolder(Meters(v))
            """
    }

    @Test
    fun `a value-class-typed val property reads back its underlying value on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Box.kt" to PROPERTY_FIXTURE.trimIndent())
        val evidence = "kettleWarnings=${out.kettleWarnings}, " +
            "runtimeBacking.skipped=${out.attribution.runtimeBacking.skipped}"

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcprop
                    import kettle.sample.{makeBox, makePointy}

                    object Consumer:
                      def readM: Double = makeBox(5.0).m
                      def writeM: Double =
                        val b = makeBox(5.0)
                        b.mutM = 9.0
                        b.mutM
                      def readPointy: Double = makePointy(4.0).m
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "the erased property round trip must compile under -Werror ($evidence):\n" + compiled.output)

        assertEquals(
            5.0,
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vcprop.Consumer",
                "readM",
            ),
        )
        assertEquals(
            9.0,
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vcprop.Consumer",
                "writeM",
            ),
        )
        assertEquals(
            4.0,
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vcprop.Consumer",
                "readPointy",
            ),
        )
    }

    @Test
    fun `the non-value-class property on the same class is backed -- control`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Box.kt" to PROPERTY_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcpropctl
                    import kettle.sample.makeBox

                    object Consumer:
                      def control: Int = makeBox(5.0).plainCount
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "the control (non-value-class) property must compile under -Werror:\n" + compiled.output)

        assertEquals(
            7,
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vcpropctl.Consumer",
                "control",
            ),
        )
    }

    // Generality sweep (measured verdicts recorded in SUMMARY.md): a nullable class property (b) and a
    // parameterised enum ctor-param/property (c) are in-scope AND measured working/typecheck-only.
    // An interface's own abstract property (a), a top-level property (d), and an object property (e) are
    // either in-scope-but-broken for an emitter-side reason, or out of this plan's own opt-in owner set --
    // none of them is pinned here; see SUMMARY.md's verdict table.

    @Test
    fun `a nullable value-class-typed class property stays boxed and toStrings correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Sweep.kt" to SWEEP_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("sweepb"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    """
                    package kettle.consumer.sweepb
                    import kettle.sample.makeNullable

                    object C:
                      def run: String = makeNullable(8.0).om.toString
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "a nullable value-class property must compile under -Werror:\n" + compiled.output)
        assertEquals(
            "Meters(value=8.0)",
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.sweepb.C",
                "run",
            ),
        )
    }

    @Test
    fun `a parameterised enum's value-class-typed constructor parameter typechecks -- runtime execution is a pre-existing, unrelated enum gap`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Sweep.kt" to SWEEP_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("sweepc"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    """
                    package kettle.consumer.sweepc

                    object C:
                      def run: Double = kettle.sample.Lane.A.w
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "a parameterised enum's erased property must typecheck under -Werror:\n" + compiled.output)
    }
}
