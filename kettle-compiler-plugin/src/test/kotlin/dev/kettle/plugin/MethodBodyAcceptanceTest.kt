package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * **What this proves:** BODY-01 as ROADMAP.md words it — a real Kotlin method with `if`/call control flow,
 * through a real kotlinc with the real `KettlePluginRegistrar` attached, is typechecked by real scalac from
 * Kettle-emitted TASTY and produces the correct runtime result on a real JVM (rung 3 of the project's three
 * rungs of evidence).
 *
 * **The measured finding this test permanently pins (07-RESEARCH.md Patterns 1-2):** Kettle emits a
 * BODY-LESS `DEFDEF` and this still executes correctly, because TASTY drives the caller's typechecking while
 * the JVM resolves the call against kotlinc's own real `.class` bytecode that Kettle ships untouched beside
 * its TASTY sidecar. No expression/statement IR translation exists in Kettle, and none is needed for BODY-01.
 * If this test ever fails after a toolchain bump, that architectural assumption — not a translator — is what
 * regressed.
 *
 * **What this does NOT prove:** (a) `when`-over-sealed dispatch and Scala-side exhaustiveness — see
 * `WhenOverSealedAcceptanceTest`; (b) anything about top-level functions or extension functions — those are
 * called through Kettle's synthesized `Ext$package$`/`$package$` facade, which
 * `KettleClassFileWriter.emptyClass()` writes with zero members and no `MODULE$` field, so they throw
 * `NoSuchFieldError: ... MODULE$` at runtime (07-RESEARCH.md Pitfall 1). That is a separate, pre-existing
 * module-facade runtime-backing gap, explicitly out of Phase 7's scope and tracked as a Phase 8 (Arrow)
 * risk — it is NOT a body-translation defect. This test deliberately uses an ordinary instance method only.
 *
 * **Bookkeeping:** Task 2 of `07-02-PLAN.md` is the only place BODY-01 may be ticked in
 * `.planning/REQUIREMENTS.md`.
 */
class MethodBodyAcceptanceTest {
    companion object {
        private const val CONSUMER_FQN = "kettle.consumer.body.CalcConsumer"

        /**
         * Test-harness-only classpath addition: `ScalaOracle`'s own invocation classpath is Scala-only, but
         * a real consumer of a Kettle-built Kotlin library gets `kotlin-stdlib` transitively (07-RESEARCH.md
         * Pitfall 2).
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        private fun calcFixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(
                tmp,
                "Calc.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    class Calc {
                        fun negativeLabel(n: Int): String = "negative:" + n

                        fun classify(n: Int): String {
                            if (n > 0) {
                                return "positive"
                            } else if (n == 0) {
                                return "zero"
                            } else {
                                return negativeLabel(n)
                            }
                        }
                    }
                    """.trimIndent(),
            )

        //language=Scala
        private val CONSUMER_SOURCE =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object CalcConsumer:
              def run: String =
                val c = new kettle.sample.Calc
                c.classify(5) + "|" + c.classify(0) + "|" + c.classify(-3)
            """.trimIndent()
    }

    @Test
    fun `a Kotlin class with a control-flow method body compiles through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Calc.tasty"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer of the control-flow method typechecks cleanly under -Werror`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf("CalcConsumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
    }

    @Test
    fun `the Scala 3 caller EXECUTES the Kotlin if-call control flow and gets the correct runtime result`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf("CalcConsumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                CONSUMER_FQN,
                "run",
            ) as String
        assertEquals(
            "positive|zero|negative:-3",
            result,
            "expected all three branches (n > 0, n == 0, else-with-intra-class-call) to be correct; got: $result",
        )
    }

    @Test
    fun `the Scala 3 caller genuinely reads classify's return type from Kettle TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-bad-type"))
        //language=Scala
        val badConsumer =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object BadCalcConsumer:
              def run: Int = (new kettle.sample.Calc).classify(5)
            """.trimIndent()
        val compiled =
            ScalaOracle.compile(
                mapOf("BadCalcConsumer.scala" to badConsumer),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertFalse(compiled.success, "expected a return-type mismatch (String vs Int) to be rejected:\n" + compiled.output)
        assertTrue(
            compiled.output.contains("classify"),
            "expected the diagnostic to mention classify:\n" + compiled.output,
        )
    }

    @Test
    fun `a method Kettle never emitted is genuinely not callable`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-missing-method"))
        //language=Scala
        val missingMethodConsumer =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object MissingMethodConsumer:
              def run: String = (new kettle.sample.Calc).classifyMissing(5)
            """.trimIndent()
        val compiled =
            ScalaOracle.compile(
                mapOf("MissingMethodConsumer.scala" to missingMethodConsumer),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertFalse(compiled.success, "expected classifyMissing to be rejected as unresolved:\n" + compiled.output)
        assertTrue(
            compiled.output.contains("classifyMissing"),
            "expected the diagnostic to mention classifyMissing:\n" + compiled.output,
        )
    }
}
