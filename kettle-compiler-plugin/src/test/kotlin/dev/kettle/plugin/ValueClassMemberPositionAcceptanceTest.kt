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
}
