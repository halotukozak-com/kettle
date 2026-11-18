package halotukozak.kettle.emitter

import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.emitter.support.EmittedDependency
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldNotCompile
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves the object/companion TASTY shape through a real Scala 3 compiler over hand-built [Scala3SourceUnit]
 * values: [halotukozak.kettle.emitter.pickle.Scala3TreePickler.pickle]'s object/companion/`$package` output is not
 * merely byte-shaped correctly — it round-trips through scalac, is really read (not silently ignored), and
 * a consumer can call its members. This does NOT close the shape end to end: that still needs the Kotlin
 * IR extractor driving the pickler, not hand-built fixtures.
 *
 * The `-Werror` + plain package-import test for the `$package` facade is the whole point of the top-level
 * def/val work: a test that merely asserted a `SYNTHETIC` byte is present would pass for a file scalac
 * cannot resolve anything from.
 */
class ObjectShapeAcceptanceTest {
    @Test
    fun `a standalone object round-trips through a real Scala 3 compiler`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([SOLO], tmp.resolve("dep"))
        val ok = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    //language=Scala
                    """
                    package kettle.consumer

                    object C {
                      val s: String = kettle.emitted.Solo.greet()
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.emitted.Solo")
        inspector.declaredNames(module) shouldContain "greet"
    }

    @Test
    fun `the emitted tasty is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([SOLO], tmp.resolve("dep"))
        val bad = ScalaOracle.compile(
            mapOf(
                "D.scala" to
                    //language=Scala
                    """
                    package kettle.consumer.bad

                    object D {
                      val s: String = kettle.emitted.Solo.notDeclared()
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out"),
            extraClasspath = [dep],
        )
        bad.shouldNotCompile()
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    @Test
    fun `a class and its companion object are linked`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([PAIR], tmp.resolve("dep"))
        val ok = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    //language=Scala
                    """
                    package kettle.consumer

                    object C {
                      val direct: kettle.emitted.Pair = new kettle.emitted.Pair
                      val viaCompanion: kettle.emitted.Pair = kettle.emitted.Pair.make()
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
        // One .tasty holds both halves (03-01 Shape 5) — assert the file layout, not just the compile.
        dep.resolve("kettle/emitted/Pair.tasty").shouldExist()
        dep.resolve($$"kettle/emitted/Pair$.tasty").shouldNotExist()
    }

    @Test
    fun `top-level defs resolve through the package, with no wrapper class named`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([TOPS], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kettle.emitted.*

            object C {
              val a: Int = topFun(1)
              val b: Int = topVal
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
        // The actual ask: no wrapper class is exposed to the consumer.
        consumer shouldNotContain "Tops"
        dep.resolve($$"kettle/emitted/Tops$package.tasty").shouldExist()
    }

    companion {
        val PKG = NES("kettle.emitted")

        val SOLO = Scala3ObjectUnit(
            packageName = PKG,
            rootName = NES("Solo"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Solo"),
                methods = [Scala3DefDef(NES("greet"), Scala3TypeRef.STRING)],
            ),
        )

        // A class and its companion share ONE .tasty (03-01 Shape 5).
        val PAIR = Scala3ClassAndObjectUnit(
            packageName = PKG,
            rootName = NES("Pair"),
            classDef = Scala3ClassDef(PKG, NES("Pair"), classParent = Scala3TypeRef.OBJECT),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Pair"),
                methods = [Scala3DefDef(NES("make"), Scala3TypeRef(PKG, NES("Pair")))],
            ),
        )

        val TOPS = Scala3ObjectUnit(
            packageName = PKG,
            rootName = NES($$"Tops$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES($$"Tops$package"),
                isSynthetic = true,
                methods = [
                    Scala3DefDef(NES("topFun"), Scala3TypeRef.INT, params = [Scala3Param(NES("x"), Scala3TypeRef.INT)]),
                ],
                values = [Scala3ValDef(NES("topVal"), Scala3TypeRef.INT)],
            ),
        )
    }
}
