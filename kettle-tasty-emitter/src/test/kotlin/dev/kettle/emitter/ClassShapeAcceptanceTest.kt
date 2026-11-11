package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the variance-flag TASTY shape through a real Scala 3 compiler: [dev.kettle.emitter.pickle.Scala3TreePickler]
 * output is not merely byte-shaped correctly, it round-trips through scalac and is enforced at typecheck.
 *
 * The variance matrix is the whole point of this class. A test that only checked "a COVARIANT byte is
 * present in the output" would pass for a file scalac cannot even read. Only the compile/reject pair below
 * proves each flag was written correctly AND interpreted correctly by a real compiler.
 */
class ClassShapeAcceptanceTest {
    private fun dependencyWith(tmp: Path, vararg units: Scala3SourceUnit): Path =
        EmittedDependency.write(
            units.toList(),
            tmp.resolve("dep-${units.joinToString("-") { it.rootName.toString() }}"),
        )

    // ---- inheritance hierarchy ------------------------------------------------------------

    @Test
    fun `an inheritance hierarchy round-trips through a real Scala 3 compiler`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, SHAPE, CIRCLE)
        val ok = ScalaOracle.compile(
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
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected the emitted hierarchy:\n" + ok.output) { ok.success.shouldBeTrue() }

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val circle = inspector.topLevelClass("kettle.emitted.Circle")
        inspector.parentNames(circle).shouldExist { it.contains("Shape") }
    }

    @Test
    fun `the supertype direction is real, not merely present`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, SHAPE, CIRCLE)
        val bad = ScalaOracle.compile(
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
            extraClasspath = [dep],
        )
        withClue("a Shape must not be assignable to a Circle:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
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
        extraClasspath = [dep],
        options = ["-Werror"],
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
        extraClasspath = [dep],
        options = ["-Werror"],
    )

    @Test
    fun `COVARIANT widening compiles and narrowing is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Cov", Scala3Variance.COVARIANT))
        val wide = widen(tmp, dep, "Cov")
        withClue("widening a covariant Box must compile:\n" + wide.output) { wide.success.shouldBeTrue() }

        val narrowed = narrow(tmp, dep, "Cov")
        withClue("narrowing a covariant Box must be rejected:\n" + narrowed.output) { narrowed.success.shouldBeFalse() }
        narrowed.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    @Test
    fun `CONTRAVARIANT narrowing compiles and widening is rejected`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Contra", Scala3Variance.CONTRAVARIANT))
        val wide = widen(tmp, dep, "Contra")
        withClue("widening a contravariant Box must be rejected:\n" + wide.output) { wide.success.shouldBeFalse() }
        wide.errorCount shouldBeGreaterThanOrEqualTo 1

        val narrowed = narrow(tmp, dep, "Contra")
        withClue("narrowing a contravariant Box must compile:\n" + narrowed.output) { narrowed.success.shouldBeTrue() }
    }

    @Test
    fun `INVARIANT rejects both widening and narrowing`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, box("Inv", Scala3Variance.INVARIANT))
        val wide = widen(tmp, dep, "Inv")
        withClue("widening an invariant Box must be rejected:\n" + wide.output) { wide.success.shouldBeFalse() }
        wide.errorCount shouldBeGreaterThanOrEqualTo 1

        val narrowed = narrow(tmp, dep, "Inv")
        withClue(
            "narrowing an invariant Box must be rejected:\n" + narrowed.output,
        ) {
            narrowed.success.shouldBeFalse()
        }
        narrowed.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    companion {
        private val PKG = NES("kettle.emitted")

        private val SHAPE = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES("Shape"),
            classDef = Scala3ClassDef(PKG, NES("Shape"), kind = Scala3Trait, traitParents = [Scala3TypeRef.OBJECT]),
        )

        private val CIRCLE = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES("Circle"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Circle"),
                classParent = Scala3TypeRef.OBJECT,
                traitParents = [Scala3TypeRef(PKG, NES("Shape"))],
            ),
        )

        private fun box(name: String, variance: Scala3Variance) = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES(name),
            classDef = Scala3ClassDef(
                PKG,
                NES(name),
                typeParams = [Scala3TypeParam(NES("A"), variance)],
                classParent = Scala3TypeRef.OBJECT,
                methods = [Scala3DefDef(NES("get"), Scala3TypeRef.typeParam(NES("A")))],
            ),
        )
    }
}
