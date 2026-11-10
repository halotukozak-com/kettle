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
 * Real kotlinc-to-Kettle-to-scalac-to-JVM boundary-value fixtures for unsigned comparison, division,
 * and remainder -- proving the mangled-name forwarder dispatches to Kotlin's own compiled unsigned
 * operators, not a naive signed substitute.
 */
class UnsignedArithmeticAcceptanceTest {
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
        const val SHAPE1_FIXTURE = """
            package kettle.sample

            fun uintLess(a: UInt, b: UInt): Boolean = a < b
            fun uintCompare(a: UInt, b: UInt): Int = a.compareTo(b)
            fun uintDiv(a: UInt, b: UInt): UInt = a / b
            fun uintRem(a: UInt, b: UInt): UInt = a % b
            fun uintPlus(a: UInt, b: UInt): UInt = a + b
            fun uintMinus(a: UInt, b: UInt): UInt = a - b

            fun ulongLess(a: ULong, b: ULong): Boolean = a < b
            fun ulongCompare(a: ULong, b: ULong): Int = a.compareTo(b)
            fun ulongDiv(a: ULong, b: ULong): ULong = a / b

            fun ubyteLess(a: UByte, b: UByte): Boolean = a < b
            fun ushortLess(a: UShort, b: UShort): Boolean = a < b
            """

        //language=kotlin
        const val SHAPE2_FIXTURE = """
            package kettle.sample

            fun bigUInt(): UInt = 0x80000000u
            fun smallUInt(): UInt = 1u
            """

        //language=kotlin
        const val SHAPE2B_FIXTURE = """
            package kettle.sample

            fun bigUIntN(): UInt? = 0x80000000u
            fun smallUIntN(): UInt? = 1u
            """
    }

    @Test
    fun `boundary comparison, division, and remainder inside a derived Kotlin function body route to Kotlin's real compiled unsigned operators`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Unsigned.kt" to SHAPE1_FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "no unsigned fixture should be refused; got:\n${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the forwarder must resolve kotlinc's real mangled host method for every unsigned op; " +
                "got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsignedshape1

                    object Consumer:
                      // Sign-bit/high-bit boundary values: an operand read as unsigned differs from its
                      // signed reading here (e.g. Int.MinValue == 2147483648u unsigned).
                      def uintLessBoundary: Boolean = kettle.sample.uintLess(Int.MinValue, 1)
                      def uintCompareBoundary: Int = kettle.sample.uintCompare(Int.MinValue, 1)
                      def uintDivBoundary: Int = kettle.sample.uintDiv(Int.MinValue, 2)
                      def uintRemBoundary: Int = kettle.sample.uintRem(-2147483647, 10)
                      def uintPlusRegression: Int = kettle.sample.uintPlus(Int.MaxValue, 1)
                      def uintMinusRegression: Int = kettle.sample.uintMinus(0, 1)
                      def ulongLessBoundary: Boolean = kettle.sample.ulongLess(Long.MinValue, 1L)
                      def ulongCompareBoundary: Int = kettle.sample.ulongCompare(Long.MinValue, 1L)
                      def ulongDivBoundary: Long = kettle.sample.ulongDiv(Long.MinValue, 2L)
                      def ubyteLessBoundary: Boolean = kettle.sample.ubyteLess((-128).toByte, 1.toByte)
                      def ushortLessBoundary: Boolean = kettle.sample.ushortLess((-32768).toShort, 1.toShort)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "shape1 consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)

        assertEquals(
            false,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintLessBoundary",
            ) as Boolean,
        )
        assertEquals(
            1,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintCompareBoundary",
            ) as Int,
        )
        assertEquals(
            1073741824,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintDivBoundary",
            ) as Int,
        )
        assertEquals(
            9,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintRemBoundary",
            ) as Int,
        )
        assertEquals(
            -2147483648,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintPlusRegression",
            ) as Int,
        )
        assertEquals(
            -1,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "uintMinusRegression",
            ) as Int,
        )
        assertEquals(
            false,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "ulongLessBoundary",
            ) as Boolean,
        )
        assertEquals(
            1,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "ulongCompareBoundary",
            ) as Int,
        )
        assertEquals(
            4611686018427387904L,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "ulongDivBoundary",
            ) as Long,
        )
        assertEquals(
            false,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "ubyteLessBoundary",
            ) as Boolean,
        )
        assertEquals(
            false,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape1.Consumer",
                "ushortLessBoundary",
            ) as Boolean,
        )
    }

    @Test
    fun `a Scala consumer's own direct comparison of two separately-obtained UInt values is naive-signed and WRONG -- a permanent, by-design residual, not a bug fixed here`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Unsigned.kt" to SHAPE2_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsignedshape2

                    object Consumer:
                      def rawBig: Int = kettle.sample.bigUInt()
                      def rawSmall: Int = kettle.sample.smallUInt()
                      def directLess: Boolean =
                        val x = kettle.sample.bigUInt()
                        val y = kettle.sample.smallUInt()
                        x < y
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "shape2 consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        assertEquals(
            -2147483648,
            ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.unsignedshape2.Consumer", "rawBig") as Int,
        )
        assertEquals(
            1,
            ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.unsignedshape2.Consumer", "rawSmall") as Int,
        )

        // UInt erases to a bare Int at this direct position by design, so Scala's own native signed `<`
        // is all that runs here. This asserts the WRONG value ON PURPOSE: the true unsigned answer is
        // `false`, but this is not fixable without a much larger change to how UInt is represented.
        assertTrue(
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape2.Consumer",
                "directLess",
            ) as Boolean,
        )
    }

    @Test
    fun `a nullable-position UInt is boxed, not erased, so compareTo dispatches through the real Kotlin bridge and is already correct`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Unsigned.kt" to SHAPE2B_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "no nullable-UInt fixture should be refused; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsignedshape2b

                    object Consumer:
                      def rawBigToString: String = kettle.sample.bigUIntN().toString
                      def dispatchedCompare: Int =
                        val x = kettle.sample.bigUIntN()
                        val y = kettle.sample.smallUIntN()
                        x.compareTo(y)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "shape2b consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        assertEquals(
            "2147483648",
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape2b.Consumer",
                "rawBigToString",
            ) as String,
        )
        assertEquals(
            1,
            ScalaOracle.invokeObjectMethod(
                classpath,
                "kettle.consumer.unsignedshape2b.Consumer",
                "dispatchedCompare",
            ) as Int,
        )
    }
}
