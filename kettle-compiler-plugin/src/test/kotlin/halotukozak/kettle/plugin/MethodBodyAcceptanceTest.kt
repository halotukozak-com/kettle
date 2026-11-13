package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.KettleEmittedOutput
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A real Kotlin method with `if`/call control flow, compiled through the real `KettlePluginRegistrar`,
 * emits `Calc.tasty` with no Kettle diagnostics. The Scala consumer halves (typecheck, execution and the
 * two negative compiles) live in the `methodbody-*` plugin-derive fixtures.
 *
 * Kettle emits a BODY-LESS `DEFDEF`: TASTY drives the caller's typechecking while the JVM resolves the
 * call against kotlinc's own real `.class` bytecode, shipped untouched beside the TASTY sidecar.
 */
class MethodBodyAcceptanceTest {
    companion {
        private fun calcFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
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
    }

    @Test
    fun `a Kotlin class with a control-flow method body compiles through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = calcFixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        out.files shouldContain "kettle/sample/Calc.tasty"
    }
}
