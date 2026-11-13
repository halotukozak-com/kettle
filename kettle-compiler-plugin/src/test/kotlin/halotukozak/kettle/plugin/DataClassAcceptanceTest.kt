package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.KettleEmittedOutput
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Case-class representation, proven from REAL Kotlin source, through the real Kettle compiler plugin, into
 * TASTY a real Scala 3 compiler resolves and typechecks — not from hand-built fixtures.
 *
 * `CaseClassShapeAcceptanceTest` proved the same case-class shape from a hand-built `Scala3SourceUnit`. The
 * difference here is the input: a real `data class` compiled by a real kotlinc with the real
 * `KettlePluginRegistrar` attached.
 *
 * **What this test proves:** the TASTY-representation half — real Kotlin source, through the real plugin,
 * into TASTY a real scalac resolves and typechecks as a genuine Scala 3 case class, including the
 * `Mirror.Product` surface.
 *
 * **What this test does NOT prove:** runtime behaviour. `Point.apply(1, 2)`, `Point.unapply(p)`, `p._1` and
 * `p.productArity` all TYPECHECK here but would throw `NoSuchMethodError` if actually EXECUTED, because
 * Kettle authors `Point$.class` as an empty carrier and Kotlin's own bytecode has none of the Scala
 * protocol members. Runtime backing for the companion, which makes these calls actually runnable, is
 * covered elsewhere.
 */
class DataClassAcceptanceTest {
    private fun pointFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Point.kt" to
            //language=kotlin
            """
                package kettle.sample

                data class Point(val x: Int, val y: Int)
            """.trimIndent(),
    )

    @Test
    fun `a Kotlin data class emits a tasty beside the class with no diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        out.files shouldContain "kettle/sample/Point.tasty"
        out.files shouldContain "kettle/sample/Point.class"
        out.files shouldContain "kettle/sample/Point$.class"
    }

    @Test
    fun `tasty-query sees the case-class protocol surface`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)

        val cls = inspector.topLevelClass("kettle.sample.Point")
        val parents = inspector.parentNames(cls)
        parents.shouldExist { "Product" in it }
        parents.shouldExist { "Serializable" in it }

        val declared = inspector.declaredNames(cls)
        declared shouldContainAll listOf(
            "copy",
            "canEqual",
            "productArity",
            "productElement",
            "productElementName",
            "_1",
            "_2",
        )

        val module = inspector.moduleClass("kettle.sample.Point")
        val moduleDeclared = inspector.declaredNames(module)
        moduleDeclared shouldContainAll listOf("apply", "unapply", "fromProduct", "MirroredMonoType")
    }
}
