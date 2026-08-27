package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves TYPE-02 and TYPE-03 through a real Scala 3 compiler: [dev.kettle.emitter.pickle.Scala3TreePickler]
 * output is not merely byte-shaped correctly, it round-trips through scalac and is enforced at typecheck.
 *
 * The variance matrix is the whole point of this class. A test that only checked "a COVARIANT byte is
 * present in the output" would pass for a file scalac cannot even read. Only the compile/reject pair below
 * proves each flag was written correctly AND interpreted correctly by a real compiler.
 */
class ClassShapeAcceptanceTest {
    private fun dependencyWith(
        tmp: Path,
        vararg units: Scala3SourceUnit,
    ): Path = EmittedDependency.write(units.toList(), tmp.resolve("dep-${units.joinToString("-") { it.rootName }}"))

    // ---- inheritance hierarchy ------------------------------------------------------------

    @Test
    fun `an inheritance hierarchy round-trips through a real Scala 3 compiler`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, SHAPE, CIRCLE)
        val ok =
            ScalaOracle.compile(
                mapOf(
                    "C.scala" to
                        //language=Scala
                        """
                        package kettle.consumer

                        object C {
                          val c: kettle.emitted.Circle = new kettle.emitted.Circle
                          val s: kettle.emitted.Shape = c
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the emitted hierarchy:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val circle = inspector.topLevelClass("kettle.emitted.Circle")
        assertTrue(
            inspector.parentNames(circle).any { it.contains("Shape") },
            "parents were: " + inspector.parentNames(circle),
        )
    }

    @Test
    fun `the supertype direction is real, not merely present`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, SHAPE, CIRCLE)
        val bad =
            ScalaOracle.compile(
                mapOf(
                    "D.scala" to
                        //language=Scala
                        """
                        package kettle.consumer.bad

                        object D {
                          def f(s: kettle.emitted.Shape): kettle.emitted.Circle = s
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a Shape must not be assignable to a Circle:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    // ---- variance matrix -------------------------------------------------------------------
    // | unit                          | widen Box[String] -> Box[Any] | narrow Box[Any] -> Box[String] |
    // |--------------------------------|--------------------------------|----------------------------------|
    // | box("Cov", COVARIANT)         | compiles                       | rejected                          |
    // | box("Contra", CONTRAVARIANT)  | rejected                       | compiles                          |
    // | box("Inv", INVARIANT)         | rejected                       | rejected                          |

    private fun widen(
        tmp: Path,
        dep: Path,
        boxName: String,
    ) = ScalaOracle.compile(
        mapOf(
            "Widen.scala" to
                //language=Scala
                """
                package kettle.consumer

                object Widen {
                  def widen(b: kettle.emitted.$boxName[String]): kettle.emitted.$boxName[Any] = b
                }
                """.trimIndent(),
        ),
        tmp.resolve("widen-out"),
        extraClasspath = listOf(dep),
        options = listOf("-Werror"),
    )

    private fun narrow(
        tmp: Path,
        dep: Path,
        boxName: String,
    ) = ScalaOracle.compile(
        mapOf(
            "Narrow.scala" to
                //language=Scala
                """
                package kettle.consumer

                object Narrow {
                  def narrow(b: kettle.emitted.$boxName[Any]): kettle.emitted.$boxName[String] = b
                }
                """.trimIndent(),
        ),
        tmp.resolve("narrow-out"),
        extraClasspath = listOf(dep),
        options = listOf("-Werror"),
    )

    @Test
    fun `COVARIANT widening compiles and narrowing is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Cov", Scala3Variance.COVARIANT))
        val wide = widen(tmp, dep, "Cov")
        assertTrue(wide.success, "widening a covariant Box must compile:\n" + wide.output)

        val narrowed = narrow(tmp, dep, "Cov")
        assertFalse(narrowed.success, "narrowing a covariant Box must be rejected:\n" + narrowed.output)
        assertTrue(narrowed.errorCount >= 1)
    }

    @Test
    fun `CONTRAVARIANT narrowing compiles and widening is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Contra", Scala3Variance.CONTRAVARIANT))
        val wide = widen(tmp, dep, "Contra")
        assertFalse(wide.success, "widening a contravariant Box must be rejected:\n" + wide.output)
        assertTrue(wide.errorCount >= 1)

        val narrowed = narrow(tmp, dep, "Contra")
        assertTrue(narrowed.success, "narrowing a contravariant Box must compile:\n" + narrowed.output)
    }

    @Test
    fun `INVARIANT rejects both widening and narrowing`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Inv", Scala3Variance.INVARIANT))
        val wide = widen(tmp, dep, "Inv")
        assertFalse(wide.success, "widening an invariant Box must be rejected:\n" + wide.output)
        assertTrue(wide.errorCount >= 1)

        val narrowed = narrow(tmp, dep, "Inv")
        assertFalse(narrowed.success, "narrowing an invariant Box must be rejected:\n" + narrowed.output)
        assertTrue(narrowed.errorCount >= 1)
    }

    companion object {
        private const val PKG = "kettle.emitted"

        private val SHAPE =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Shape",
                classDef = Scala3ClassDef(PKG, "Shape", isTrait = true, traitParents = listOf(Scala3TypeRef.OBJECT)),
            )

        private val CIRCLE =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Circle",
                classDef =
                    Scala3ClassDef(
                        PKG,
                        "Circle",
                        classParent = Scala3TypeRef.OBJECT,
                        traitParents = listOf(Scala3TypeRef(PKG, "Shape")),
                    ),
            )

        private fun box(
            name: String,
            variance: Scala3Variance,
        ) = Scala3SourceUnit(
            packageName = PKG,
            rootName = name,
            classDef =
                Scala3ClassDef(
                    PKG,
                    name,
                    typeParams = listOf(Scala3TypeParam("A", variance)),
                    classParent = Scala3TypeRef.OBJECT,
                    methods = listOf(Scala3DefDef("get", Scala3TypeRef.typeParam("A"))),
                ),
        )
    }
}
