package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * LENS-01's emitter-layer proof: http4k's real `class LensInjector<IN, OUT> { fun <R : OUT> invoke(...) }`
 * shape — a METHOD-level type parameter whose upper bound names an ENCLOSING class's own type parameter.
 *
 * The `TYPEREF <R> -> THIS -> TYPEREF <LensInjector>` chain these tests exercise is `Scala3TreePickler.typeRef`'s
 * PRE-EXISTING writer (lines ~1145-1166) — the exact mechanism `identTpt`/`ownerReference` already use for a
 * class-level bound. It is only REACHABLE once `defDef` threads its own real `owner: Scala3ClassDef?` one
 * level deeper, through `selfAwareConstructorLevelTypeParam` -> `upperBoundTreePicked` -> `andTypePicked`
 * -> `selfAwareTypeRef` -> `typeRef`. Nothing new is built; only the `owner` value is threaded.
 *
 * Test 3 is the deliberate ANTI-VACUITY control: it proves `primaryConstructor`'s own call site — which
 * DELIBERATELY keeps passing `owner = null` (a class is not its own enclosing class) — still reaches
 * `typeRef`'s `requireNotNull(owner)` guard and throws for a CLASS-level dangling bound. Without this
 * control, a fix that made `typeRef` never throw at all (too broad) would look identical to the correct,
 * narrow fix from Tests 1-2 alone.
 */
class EnclosingClassTypeParamBoundShapeAcceptanceTest {
    @Test
    fun `scalac resolves a method type parameter bounded by the enclosing class's own type parameter`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp, listOf(LENS_INJECTOR_UNIT))
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object Use {
              def go(li: kettle.emitted.LensInjector[Int, String], s: String): String = li.inject(s)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("Use.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
            )
        assertTrue(
            ok.success,
            "scalac rejected a method type parameter `R <: OUT` bounded by the enclosing class's own " +
                "type parameter:\n" + ok.output,
        )
    }

    @Test
    fun `a method type parameter bounded by an APPLIED type over the enclosing class's type parameter resolves`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp, listOf(LENS_INJECTOR_UNIT))
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object UseList {
              def go(li: kettle.emitted.LensInjector[Int, String], xs: List[String]): List[String] = li.injectList(xs)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("UseList.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
            )
        assertTrue(
            ok.success,
            "scalac rejected a method type parameter `R <: List[OUT]` bounded by an applied type over the " +
                "enclosing class's own type parameter:\n" + ok.output,
        )
    }

    @Test
    fun `a CLASS-level type parameter bound that names no resolvable scope still throws`() {
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                Scala3TastyEmitter().emit(DANGLING_CLASS_BOUND_UNIT)
            }
        assertTrue(
            error.message!!.contains("has no enclosing class to qualify it"),
            "expected the class-level dangling-bound guard to still fire; message was: " + error.message,
        )
    }

    private fun writeUnits(
        tmp: Path,
        units: List<Scala3SourceUnit>,
    ): Path {
        val outDir = tmp.resolve("dep")
        units.forEach { Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true) }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        // class LensInjector[IN, OUT] {
        //   def inject[R <: OUT](x: R): R
        //   def injectList[R <: List[OUT]](x: R): R
        // }
        val OUT_REF = Scala3TypeRef("", "OUT", isTypeParamRef = true)

        val INJECT_METHOD =
            Scala3DefDef(
                "inject",
                returnType = Scala3TypeRef.typeParam("R"),
                typeParams = listOf(Scala3TypeParam("R", upperBound = OUT_REF)),
                params = listOf(Scala3Param("x", Scala3TypeRef.typeParam("R"))),
            )

        val INJECT_LIST_METHOD =
            Scala3DefDef(
                "injectList",
                returnType = Scala3TypeRef.typeParam("R"),
                typeParams =
                    listOf(
                        Scala3TypeParam(
                            "R",
                            upperBound =
                                Scala3TypeRef(
                                    "scala.collection.immutable",
                                    "List",
                                    typeArguments = listOf(OUT_REF),
                                ),
                        ),
                    ),
                params = listOf(Scala3Param("x", Scala3TypeRef.typeParam("R"))),
            )

        val LENS_INJECTOR_UNIT =
            Scala3SourceUnit(
                PKG,
                "LensInjector",
                classDef =
                    Scala3ClassDef(
                        packageName = PKG,
                        simpleName = "LensInjector",
                        typeParams = listOf(Scala3TypeParam("IN"), Scala3TypeParam("OUT")),
                        classParent = Scala3TypeRef.OBJECT,
                        methods = listOf(INJECT_METHOD, INJECT_LIST_METHOD),
                    ),
            )

        // class DanglingBoundHolder[IN <: T999] -- T999 names no enclosing scala/method/class type
        // parameter; primaryConstructor deliberately keeps owner = null for its own class's type params,
        // so this MUST still reach typeRef's requireNotNull(owner) guard and throw.
        val DANGLING_CLASS_BOUND_UNIT =
            Scala3SourceUnit(
                PKG,
                "DanglingBoundHolder",
                classDef =
                    Scala3ClassDef(
                        packageName = PKG,
                        simpleName = "DanglingBoundHolder",
                        typeParams =
                            listOf(
                                Scala3TypeParam("IN", upperBound = Scala3TypeRef("", "T999", isTypeParamRef = true)),
                            ),
                        classParent = Scala3TypeRef.OBJECT,
                    ),
            )
    }
}
