package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldNotCompile
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves `Scala3TypeMapping`/pickler shapes (applied generic types, method-level type
 * parameters) through a REAL scalac, over hand-built `Scala3SourceUnit`s only — mirrors
 * `ExtensionShapeAcceptanceTest`'s structure and `ScalaOracle` usage.
 *
 * This proves the TASTY shape and typecheck-time resolution from HAND-BUILT fixtures only; it proves
 * NOTHING about real Kotlin source (that is `GenericSignatureAcceptanceTest`'s job) and
 * NOTHING about runtime execution (method bodies remain out of scope, emitted separately from signatures).
 * Every consumer takes
 * `Box` as a function PARAMETER instead of instantiating it — the same idiom `ExtensionShapeAcceptanceTest`
 * established — so this test needs no primary-constructor body.
 *
 * The negative control (`unwrap` called with `Box[Int]` where `Box[String]` is required) is the
 * discriminator that makes this test meaningful: without it, a mapper that silently dropped type
 * ARGUMENTS (the exact bug 08-06 Task 1 fixed in `toScala3`) would still pass every positive assertion here.
 */
class AppliedGenericShapeAcceptanceTest {
    @Test
    fun `unwrap accepts a Box of String and typechecks under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              def use(b: kettle.emitted.Box[String]): String = kettle.emitted.Ops.unwrap(b)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    @Test
    fun `unwrap called with a Box of Int fails to compile -- the argument really reached scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object D {
              def use(b: kettle.emitted.Box[Int]): String = kettle.emitted.Ops.unwrap(b)
            }

        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("D.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
        )
        ok.shouldNotCompile()
        ok.output shouldContain "Box"
    }

    @Test
    fun `identity resolves generically for a real argument type under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object E {
              def use(a: String): String = kettle.emitted.Ops.identity(a)
            }

        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("E.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    @Test
    fun `Box keeps declaration-site variance -- a Box of String is usable where a Box of Any is expected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object F {
              def widen(b: kettle.emitted.Box[String]): kettle.emitted.Box[Any] = b
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("F.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        [BOX_UNIT, OPS_UNIT].forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        // ---- Box[+A](value: A) -- the applied-generic-with-variance receiver ----------------------

        val BOX_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Box"),
            typeParams = [Scala3TypeParam(NES("A"), variance = Scala3Variance.COVARIANT)],
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.typeParam(NES("A")))],
        )
        val BOX_UNIT = Scala3ClassUnit(PKG, NES("Box"), classDef = BOX_CLASS)

        val BOX_STRING = Scala3TypeRef(PKG, NES("Box"), typeArguments = [Scala3TypeRef.STRING])

        // ---- Ops: unwrap(b: Box[String]): String, identity[A](a: A): A ---------------------------

        val OPS_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Ops"),
            methods = [
                Scala3DefDef(NES("unwrap"), Scala3TypeRef.STRING, params = [Scala3Param(NES("b"), BOX_STRING)]),
                Scala3DefDef(
                    NES("identity"),
                    Scala3TypeRef.typeParam(NES("A")),
                    typeParams = [Scala3TypeParam(NES("A"))],
                    params = [Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A")))],
                ),
            ],
        )
        val OPS_UNIT = Scala3ObjectUnit(PKG, NES("Ops"), objectDef = OPS_OBJECT)
    }
}
