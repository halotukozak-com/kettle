package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertTrue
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
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue("kettle/sample/Solo.tasty" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Solo$.class" in out.files, "files were: " + out.files)

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.sample.Solo")
        assertTrue(
            "greet" in inspector.declaredNames(module),
            "module declarations were: " + inspector.declaredNames(module),
        )
    }
}
