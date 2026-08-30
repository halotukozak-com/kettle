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
 * FUTURE-11 (`.planning/FEATURE-PARITY.md`): a Kotlin `fun interface` (functional interface / SAM) is
 * usable from Scala 3 with an ordinary Scala lambda literal, WITHOUT any special Kettle-side support.
 *
 * Verification-first probe (the MIRROR-01/named-argument precedent): a Kotlin `fun interface` compiles to an
 * ORDINARY JVM interface with exactly one abstract method -- `fun interface` is a purely Kotlin-source-level
 * marker enabling SAM conversion at KOTLIN call sites; kotlinc emits no different bytecode than a plain
 * `interface` with one abstract method. Kettle already represents ordinary Kotlin interfaces as Scala 3
 * traits (TYPE-02, Phase 3) with no special casing for arity-one ones, and Scala 3's own SAM conversion (the
 * exact mechanism FIDELITY-07 already proved for `kotlin.jvm.functions.FunctionN`) should already turn a
 * Scala lambda literal into an instance of any one-abstract-method type with zero Kettle-side bridging.
 */
class FunInterfaceAcceptanceTest {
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            fun interface IntTransformer {
                fun transform(x: Int): Int
            }

            fun applyTransformer(x: Int, t: IntTransformer): Int = t.transform(x)

            class Applier {
                fun apply(x: Int, t: IntTransformer): Int = t.transform(x)
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "FunIface.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.funiface.$name",
            "run",
        )
    }

    @Test
    fun `a top-level function taking a fun interface is called with a real Scala lambda literal`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "TopLevelFunIface",
                //language=Scala
                """
                package kettle.consumer.funiface
                import kettle.sample.applyTransformer

                object TopLevelFunIface:
                  def run: Int = applyTransformer(5, x => x * 2)
                """.trimIndent(),
            )
        assertEquals(10, result, "expected applyTransformer(5, x => x*2) = 10; got: $result")
    }

    @Test
    fun `an instance method taking a fun interface is called with a real Scala lambda literal`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "MemberFunIface",
                //language=Scala
                """
                package kettle.consumer.funiface
                import kettle.sample.Applier

                object MemberFunIface:
                  def run: Int =
                    val a = new Applier()
                    a.apply(5, x => x + 100)
                """.trimIndent(),
            )
        assertEquals(105, result, "expected Applier().apply(5, x => x+100) = 105; got: $result")
    }

    @Test
    fun `an explicit anonymous class instance of the fun interface also works, not just SAM conversion`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "ExplicitFunIface",
                //language=Scala
                """
                package kettle.consumer.funiface
                import kettle.sample.{IntTransformer, applyTransformer}

                object ExplicitFunIface:
                  def run: Int =
                    val t = new IntTransformer:
                      def transform(x: Int): Int = x - 1
                    applyTransformer(5, t)
                """.trimIndent(),
            )
        assertEquals(4, result, "expected applyTransformer(5, explicit t) = 4; got: $result")
    }
}
