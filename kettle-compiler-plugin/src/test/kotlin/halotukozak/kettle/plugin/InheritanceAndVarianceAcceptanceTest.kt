package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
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
        out.kettleWarnings.shouldBeEmpty()

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val circle = inspector.topLevelClass("kettle.sample.Circle")
        inspector.parentNames(circle).shouldExist { "Round" in it }
        val round = inspector.topLevelClass("kettle.sample.Round")
        inspector.parentNames(round).shouldExist { "Shape" in it }
    }
}
