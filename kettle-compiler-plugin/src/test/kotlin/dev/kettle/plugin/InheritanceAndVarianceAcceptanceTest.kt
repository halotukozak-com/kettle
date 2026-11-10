package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proven the way ROADMAP.md words it: from REAL Kotlin source, through the real
 * Kettle compiler plugin, into TASTY a real Scala 3 compiler resolves and typechecks.
 *
 * The Scala-consumer legs (the inheritance-hierarchy compile checks and the Cov/Con/Inv widen/narrow
 * variance matrix, where a compile/reject pair proves the flag was written from Kotlin's `out` AND
 * interpreted by the consumer) live in the `variance-*` plugin-derive fixtures. What stays here is the
 * TASTY-level inspection of the emitted parent edges, which needs no Scala compile.
 */
class InheritanceAndVarianceAcceptanceTest {
    @Test
    fun `a multi-level Kotlin interface hierarchy is consumable from Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(
            tmp,
            "Shapes.kt" to
                //language=kotlin
                """
                package kettle.sample

                interface Shape
                interface Round : Shape
                class Circle : Round
                """.trimIndent(),
        )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val circle = inspector.topLevelClass("kettle.sample.Circle")
        assertTrue(
            inspector.parentNames(circle).any { "Round" in it },
            "Circle's parents were: " + inspector.parentNames(circle),
        )
        val round = inspector.topLevelClass("kettle.sample.Round")
        assertTrue(
            inspector.parentNames(round).any { "Shape" in it },
            "Round's parents were: " + inspector.parentNames(round),
        )
    }
}
