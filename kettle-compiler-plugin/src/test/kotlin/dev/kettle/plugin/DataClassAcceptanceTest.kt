package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertTrue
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
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue("kettle/sample/Point.tasty" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Point.class" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Point$.class" in out.files, "files were: " + out.files)
    }

    @Test
    fun `tasty-query sees the case-class protocol surface`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)

        val cls = inspector.topLevelClass("kettle.sample.Point")
        val parents = inspector.parentNames(cls)
        assertTrue(parents.any { "Product" in it }, "parents were: $parents")
        assertTrue(parents.any { "Serializable" in it }, "parents were: $parents")

        val declared = inspector.declaredNames(cls)
        listOf("copy", "canEqual", "productArity", "productElement", "productElementName", "_1", "_2").forEach {
            assertTrue(it in declared, "missing declared member $it, declared were: $declared")
        }

        val module = inspector.moduleClass("kettle.sample.Point")
        val moduleDeclared = inspector.declaredNames(module)
        listOf("apply", "unapply", "fromProduct", "MirroredMonoType").forEach {
            assertTrue(it in moduleDeclared, "missing companion member $it, declared were: $moduleDeclared")
        }
    }

}
