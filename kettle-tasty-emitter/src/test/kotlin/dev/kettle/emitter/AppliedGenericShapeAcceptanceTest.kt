package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves 08-06 Task 1's `Scala3TypeMapping`/pickler shapes (applied generic types, method-level type
 * parameters) through a REAL scalac, over hand-built `Scala3SourceUnit`s only — mirrors
 * `ExtensionShapeAcceptanceTest`'s structure and `ScalaOracle` usage.
 *
 * This proves the TASTY shape and typecheck-time resolution from HAND-BUILT fixtures only; it proves
 * NOTHING about real Kotlin source (that is `GenericSignatureAcceptanceTest`'s job, 08-06 Task 4) and
 * NOTHING about runtime execution (method bodies remain out of scope, per Phase 7). Every consumer takes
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
        val consumer =
            """
            package kettle.consumer

            object C {
              def use(b: kettle.emitted.Box[String]): String = kettle.emitted.Ops.unwrap(b)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected unwrap(Box[String]):\n" + ok.output)
    }

    @Test
    fun `unwrap called with a Box of Int fails to compile -- the argument really reached scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object D {
              def use(b: kettle.emitted.Box[Int]): String = kettle.emitted.Ops.unwrap(b)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("D.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
            )
        assertFalse(
            ok.success,
            "expected unwrap(Box[Int]) to be rejected -- a Box[String] parameter is not a Box[Int] -- " +
                "but it compiled:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("Box"),
            "expected the diagnostic to name Box:\n" + ok.output,
        )
    }

    @Test
    fun `identity resolves generically for a real argument type under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object E {
              def use(a: String): String = kettle.emitted.Ops.identity(a)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("E.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the method-level-type-parameter identity call:\n" + ok.output)
    }

    @Test
    fun `Box keeps declaration-site variance -- a Box of String is usable where a Box of Any is expected`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object F {
              def widen(b: kettle.emitted.Box[String]): kettle.emitted.Box[Any] = b
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("F.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected widening Box[String] to Box[Any] -- declaration-site +A is not reaching scalac:\n" +
                ok.output,
        )
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(BOX_UNIT, OPS_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        // ---- Box[+A](value: A) -- the applied-generic-with-variance receiver ----------------------

        val BOX_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Box",
                typeParams = listOf(Scala3TypeParam("A", variance = Scala3Variance.COVARIANT)),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = listOf(Scala3Param("value", Scala3TypeRef.typeParam("A"))),
            )
        val BOX_UNIT = Scala3SourceUnit(PKG, "Box", classDef = BOX_CLASS)

        val BOX_STRING = Scala3TypeRef(PKG, "Box", typeArguments = listOf(Scala3TypeRef.STRING))

        // ---- Ops: unwrap(b: Box[String]): String, identity[A](a: A): A ---------------------------

        val OPS_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Ops",
                methods =
                    listOf(
                        Scala3DefDef("unwrap", Scala3TypeRef.STRING, params = listOf(Scala3Param("b", BOX_STRING))),
                        Scala3DefDef(
                            "identity",
                            Scala3TypeRef.typeParam("A"),
                            typeParams = listOf(Scala3TypeParam("A")),
                            params = listOf(Scala3Param("a", Scala3TypeRef.typeParam("A"))),
                        ),
                    ),
            )
        val OPS_UNIT = Scala3SourceUnit(PKG, "Ops", objectDef = OPS_OBJECT)
    }
}
