package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.support.EmittedDependency
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A class whose class parent is an applied generic class (`class Some[T](value: T) extends Option[T]`) writes
 * its parent constructor call as `APPLY(SELECTin(<init>, NEW <parent type>, <owner type>))`. tasty-query reads the
 * trailing owner type of a `SELECTin` as a plain `TypeRef` (the class that declares the constructor, as dotc
 * writes it), so an applied owner type made the whole `.tasty` file unreadable with a `ClassCastException`
 * even though dotc itself accepted it.
 *
 * Each case pickles a hand-built unit and loads it back through tasty-query, which unpickles the whole file.
 */
class TastyUnreadableGroupsTest {
    private fun dependencyWith(tmp: Path, vararg units: Scala3ClassUnit): Path = EmittedDependency.write(
        units.toList(),
        tmp.resolve("dep-${units.joinToString("-") { it.rootName.toString() }}"),
    )

    private fun classNamed(name: String, classDef: Scala3ClassDef) =
        Scala3ClassUnit(packageName = PKG, rootName = NES(name), classDef = classDef)

    @Test
    fun `a class extending an applied generic class over its own type parameter is readable by tasty-query`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, OPT, SOME)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val some = inspector.topLevelClass("kettle.emitted.Some")
        inspector.declaredNames(some).shouldExist { it == "<init>" }
        inspector.parentNames(some).shouldExist { it.contains("Opt") }
    }

    @Test
    fun `a class extending an applied generic class over Nothing is readable by tasty-query`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, OPT, NONE)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val none = inspector.topLevelClass("kettle.emitted.None")
        inspector.parentNames(none).shouldExist { it.contains("Opt") }
    }

    @Test
    fun `a class extending an applied generic class with two type arguments is readable by tasty-query`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, PAIR, STRING_INT_PAIR)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val sub = inspector.topLevelClass("kettle.emitted.StringIntPair")
        inspector.parentNames(sub).shouldExist { it.contains("Pair") }
    }

    @Test
    fun `an applied class parent still typechecks under -Werror in scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = dependencyWith(tmp, OPT, SOME)
        val ok = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    //language=Scala
                    """
                    package kettle.consumer

                    object C {
                      val o: kettle.emitted.Opt[Int] = new kettle.emitted.Some[Int](1)
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    companion {
        private val PKG = NES("kettle.emitted")

        private fun param(name: String) = Scala3TypeRef.typeParam(NES(name))

        private val OPT = Scala3ClassUnit(
            packageName = PKG,
            rootName = NES("Opt"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Opt"),
                typeParams = [Scala3TypeParam(NES("A"), Scala3Variance.COVARIANT)],
                classParent = Scala3TypeRef.OBJECT,
                isAbstract = true,
            ),
        )

        private val SOME = Scala3ClassUnit(
            packageName = PKG,
            rootName = NES("Some"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Some"),
                typeParams = [Scala3TypeParam(NES("T"), Scala3Variance.COVARIANT)],
                classParent = Scala3TypeRef(PKG, NES("Opt"), typeArguments = [param("T")]),
                ctorParams = [Scala3Param(NES("value"), param("T"))],
            ),
        )

        private val NONE = Scala3ClassUnit(
            packageName = PKG,
            rootName = NES("None"),
            classDef = Scala3ClassDef(
                PKG,
                NES("None"),
                classParent = Scala3TypeRef(PKG, NES("Opt"), typeArguments = [Scala3TypeRef.NOTHING]),
            ),
        )

        private val PAIR = Scala3ClassUnit(
            packageName = PKG,
            rootName = NES("Pair"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Pair"),
                typeParams = [
                    Scala3TypeParam(NES("A"), Scala3Variance.COVARIANT),
                    Scala3TypeParam(NES("B"), Scala3Variance.COVARIANT),
                ],
                classParent = Scala3TypeRef.OBJECT,
                isAbstract = true,
            ),
        )

        private val STRING_INT_PAIR = Scala3ClassUnit(
            packageName = PKG,
            rootName = NES("StringIntPair"),
            classDef = Scala3ClassDef(
                PKG,
                NES("StringIntPair"),
                classParent = Scala3TypeRef(
                    PKG,
                    NES("Pair"),
                    typeArguments = [
                        Scala3TypeRef(NES("java.lang"), NES("String")),
                        Scala3TypeRef(NES("scala"), NES("Int")),
                    ],
                ),
            ),
        )
    }
}
