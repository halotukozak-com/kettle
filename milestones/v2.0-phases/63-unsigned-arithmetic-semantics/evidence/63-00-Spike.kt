package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * TEMPORARY RESEARCH SPIKE for Phase 63 (unsigned-arithmetic-semantics). Not a permanent fixture --
 * deleted after evidence capture. Writes every measured raw value to a scratch file so the real,
 * ground-truth result is captured verbatim regardless of gradle console verbosity. See
 * .planning/phases/63-unsigned-arithmetic-semantics/63-RESEARCH.md.
 */
class UnsignedArithmeticResearchSpikeTest {
    companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val resultsFile: Path =
            Paths.get(
                "/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/" +
                    "29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/63-unsigned-results.txt",
            )

        fun record(line: String) {
            Files.writeString(
                resultsFile,
                line + "\n",
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND,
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

        // Same boundary values, but at a NULLABLE (non-direct) position -- SANCTIONED_UNSIGNED_PRIMITIVES'
        // erase exemption only fires at a DIRECT position (tableStakesValueClassUnderlying's own nullable
        // guard excludes a PRIMITIVE-underlying value class); UInt's underlying (Int) is primitive, so a
        // nullable UInt? falls through to Phase 62's ordinary class-derivation path instead, exactly like
        // Meters? in MAYBE_SHOW_FIXTURE / Duration's own real Comparable dispatch.
        //language=kotlin
        const val SHAPE2B_FIXTURE = """
            package kettle.sample

            fun bigUIntN(): UInt? = 0x80000000u
            fun smallUIntN(): UInt? = 1u
            """
    }

    @Test
    fun `shape 1 -- boundary comparison and arithmetic INSIDE a derived Kotlin function body, forwarder-mediated`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to SHAPE1_FIXTURE.trimIndent())
        record("shape1.kettleWarnings=${out.kettleWarnings}")
        record("shape1.runtimeBackingSkipped=${out.attribution.runtimeBacking.skipped}")
        record("shape1.files=${out.files}")
        val shape1HostClass = out.files.first { it.endsWith("VCKt.class") }
        val shape1Javap = ProcessBuilder("javap", "-p", "-c", shape1HostClass)
            .directory(out.classesDir.toFile())
            .redirectErrorStream(true)
            .start()
            .let {
                it.waitFor()
                it.inputStream.readBytes().decodeToString()
            }
        record("shape1.javap.$shape1HostClass=\n$shape1Javap")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsigned63shape1

                    object Consumer:
                      // 0x80000000 raw Int bit pattern == Int.MinValue == UInt 2147483648u (unsigned)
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
        record("shape1.compileSuccess=${compiled.success}")
        record("shape1.compileOutput=${compiled.output}")
        assertTrue(compiled.success, "shape1 consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        val methods = listOf(
            "uintLessBoundary",
            "uintCompareBoundary",
            "uintDivBoundary",
            "uintRemBoundary",
            "uintPlusRegression",
            "uintMinusRegression",
            "ulongLessBoundary",
            "ulongCompareBoundary",
            "ulongDivBoundary",
            "ubyteLessBoundary",
            "ushortLessBoundary",
        )
        for (m in methods) {
            val result = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.unsigned63shape1.Consumer", m)
            record("shape1.$m=$result")
        }
    }

    @Test
    fun `shape 2 -- direct Scala comparison of two separately-obtained erased UInt values, NO forwarder involved`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to SHAPE2_FIXTURE.trimIndent())
        record("shape2.kettleWarnings=${out.kettleWarnings}")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsigned63shape2

                    object Consumer:
                      def rawBig: Int = kettle.sample.bigUInt()
                      def rawSmall: Int = kettle.sample.smallUInt()
                      // Directly compares two erased-to-Int UInt values with Scala's OWN native `<` --
                      // no Kettle-emitted forwarder call happens at this expression at all.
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
        record("shape2.compileSuccess=${compiled.success}")
        record("shape2.compileOutput=${compiled.output}")
        assertTrue(compiled.success, "shape2 consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        for (m in listOf("rawBig", "rawSmall", "directLess")) {
            val result = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.unsigned63shape2.Consumer", m)
            record("shape2.$m=$result")
        }
    }

    @Test
    fun `shape 2b -- two separately-obtained NULLABLE UInt values, boxed via Phase 62's class-derivation, compareTo dispatch`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to SHAPE2B_FIXTURE.trimIndent())
        record("shape2b.kettleWarnings=${out.kettleWarnings}")
        record("shape2b.runtimeBackingSkipped=${out.attribution.runtimeBacking.skipped}")
        record("shape2b.files=${out.files}")
        val uintClass = out.files.firstOrNull { it.endsWith("UInt.class") }
        if (uintClass != null) {
            val javap = ProcessBuilder("javap", "-p", "-c", uintClass)
                .directory(out.classesDir.toFile())
                .redirectErrorStream(true)
                .start()
                .let {
                    it.waitFor()
                    it.inputStream.readBytes().decodeToString()
                }
            record("shape2b.javap.$uintClass=\n$javap")
        }

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.unsigned63shape2b

                    object Consumer:
                      def rawBigToString: String = kettle.sample.bigUIntN().toString
                      // Two SEPARATELY-obtained, NULLABLE UInt values -- each a real, boxed instance if
                      // Phase 62's class-derivation mechanism applies to UInt at this position -- compared
                      // via the REAL Comparable[UInt] dispatch (classParentApply), not Scala's own native `<`.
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
        record("shape2b.compileSuccess=${compiled.success}")
        record("shape2b.compileOutput=${compiled.output}")
        assertTrue(compiled.success, "shape2b consumer must compile under -Werror:\n" + compiled.output)

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        for (m in listOf("rawBigToString", "dispatchedCompare")) {
            val result = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.unsigned63shape2b.Consumer", m)
            record("shape2b.$m=$result")
        }
    }
}
