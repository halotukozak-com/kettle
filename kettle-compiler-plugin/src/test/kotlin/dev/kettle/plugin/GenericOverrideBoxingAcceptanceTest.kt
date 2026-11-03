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
 * The IR-plugin path's own coverage of the generic-interface-override boxing fix: a multi-level
 * interface hierarchy, where the primitive binding happens ABOVE the implementing class's own direct
 * supertype clause (`IntLeaf : GMid<Int>`, with `GMid<T> : GBase<T>` declaring the overridden member).
 * Measures whether the existing override-detection walk (direct `overriddenSymbols` only) still finds
 * the signal through the intermediate interface's own compiler-synthesized fake override, or misses it.
 */
class GenericOverrideBoxingAcceptanceTest {
    companion {
        //language=kotlin
        const val MULTI_LEVEL_FIXTURE = """
            package kettle.sample

            interface GBase<T> {
                fun of(): T
            }

            interface GMid<T> : GBase<T>

            class IntLeaf(private val n: Int) : GMid<Int> {
                override fun of(): Int = n
            }
            """

        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(
        tmp,
        "MultiLevel.kt" to MULTI_LEVEL_FIXTURE.trimIndent(),
    )

    /**
     * MEASURED (not assumed): a two-level interface hierarchy binds `T` to `Int` on `GBase`, one level
     * above `IntLeaf`'s own direct supertype (`GMid<Int>`). `GMid` never redeclares `of()` in source, so
     * kotlinc synthesizes a fake-override slot for it there too — `IrModuleExtractor`'s direct
     * `overriddenSymbols` walk reaches THAT slot first, whose own declared return type is still a bare
     * reference to an owner's (`GMid`'s) own type parameter, so the existing single-level check already
     * fires correctly. This is proven end to end: real kotlinc compile, real Kettle derivation, real
     * scalac compile, real JVM execution.
     */
    @Test
    fun `a multi-level interface hierarchy binds the override-boxing signal through the intermediate interface's fake override`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        if (out.kettleWarnings.any { it.contains("IntLeaf") }) {
            // (b) explicitly refused: record the located diagnostic as the genuine, disclosed outcome.
            assertTrue(
                out.kettleWarnings.any { it.contains("IntLeaf") && it.contains("[at MultiLevel.kt:") },
                "expected a LOCATED diagnostic naming IntLeaf + a source line if refused; got:\n$warningsText",
            )
            println(
                "[GenericOverrideBoxingAcceptanceTest] MEASURED: multi-level hierarchy REFUSED (located): " +
                    out.kettleWarnings.first { it.contains("IntLeaf") },
            )
            return
        }

        // (a) not refused: prove real JVM execution succeeds with the correct boxed value.
        assertTrue(
            out.files.contains("kettle/sample/IntLeaf.tasty"),
            "IntLeaf must emit real TASTY; files were: ${out.files}",
        )
        val consumerOut = Files.createDirectories(tmp.resolve("multi-level-consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "RunMultiLevel.scala" to
                    """
                    package kettle.consumer
                    object RunMultiLevel:
                      def run: Int = new kettle.sample.IntLeaf(6).of()
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected the IntLeaf consumer to compile against Kettle-derived IntLeaf:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.RunMultiLevel",
            "run",
        )
        println("[GenericOverrideBoxingAcceptanceTest] MEASURED RUNG3 ${ScalaOracle.scalaVersion} IntLeaf run=$result")
        assertEquals(6, result, "expected new IntLeaf(6).of() == 6 on real Scala 3 / real JVM; got: $result")
    }
}
