package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Verifies, from real Kotlin source through the real Kettle compiler plugin, that a Kotlin object is
 * emitted into TASTY whose module declares its member. The Scala consumer halves live in the
 * `toplevel-*` plugin-derive fixtures.
 */
class TopLevelAndObjectAcceptanceTest {
    @Test
    fun `a Kotlin object is a Scala 3 object`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(
            tmp,
            "Solo.kt" to
                //language=kotlin
                """
                package kettle.sample

                object Solo {
                  fun greet(): String = "hi"
                }
                """.trimIndent(),
        )
        out.kettleWarnings.shouldBeEmpty()
        out.files shouldContain "kettle/sample/Solo.tasty"
        out.files shouldContain "kettle/sample/Solo.class"

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val module = inspector.topLevelClass("kettle.sample.Solo")
        inspector.declaredNames(module) shouldContain "greet"
    }
}
