package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the TASTY shape `Scala3TreePickler.defDef()` learned in 10-03 Task 2 (CTXREC-01's leading `using`
 * clause) — through a REAL scalac, over hand-built `Scala3SourceUnit`s only. Mirrors
 * `ExtensionShapeAcceptanceTest`'s exact structure and `ScalaOracle` usage: every unit is emitted once into
 * one shared `dep` directory, then a real Scala 3 consumer is compiled against it.
 *
 * This proves the TASTY shape and `given`-resolution from HAND-BUILT `Scala3SourceUnit`s only; it proves
 * NOTHING about real Kotlin source (10-04/10-05's job) and NOTHING about runtime execution (10-05's job,
 * once `RuntimeBackingSpec` builds a forwarder with the right descriptor). `CTXREC-01` deliberately stays
 * `[ ]` Pending in `.planning/REQUIREMENTS.md` after this plan — only 10-06 may close it.
 *
 * `Logger` is emitted as an EMPTY marker trait (`Scala3ClassDef(isTrait = true)` with no members): the
 * context mechanism under test is `using`/`given` resolution, not any of `Logger`'s own members, and an
 * empty trait sidesteps needing an abstract-member shape this model's `Scala3DefDef` (deliberately
 * body-less, per its own KDoc) does not distinguish from a concrete one.
 */
class ContextClauseShapeAcceptanceTest {
    @Test
    fun `a Kettle-emitted contextual method is callable with a given in implicit scope`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object CtxGiven:
              given kettle.emitted.Logger = new kettle.emitted.Logger {}
              def use: String = kettle.emitted.Ctx.greet()
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("CtxGiven.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected given-resolution of the emitted contextual method:\n" + ok.output)
    }

    @Test
    fun `a Kettle-emitted contextual method is callable with an explicit using application`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object CtxExplicit:
              val l: kettle.emitted.Logger = new kettle.emitted.Logger {}
              def use: String = kettle.emitted.Ctx.greet(using l)()
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("CtxExplicit.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected explicit using-application of the emitted contextual method:\n" + ok.output,
        )
    }

    @Test
    fun `a Kettle-emitted contextual method with a mixed clause is callable with the own param supplied and the context implicit`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object CtxMixed:
              given kettle.emitted.Logger = new kettle.emitted.Logger {}
              def use: String = kettle.emitted.Ctx.greetMixed("bob")
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("CtxMixed.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected the mixed using-plus-regular-param clause of the emitted contextual method:\n" + ok.output,
        )
    }

    @Test
    fun `the SAME method call WITHOUT a given in scope is rejected -- negative control proving GIVEN is load-bearing`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object CtxMissingGiven:
              def use: String = kettle.emitted.Ctx.greet()
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("CtxMissingGiven.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
            )
        assertFalse(
            ok.success,
            "expected the call to be rejected for lack of a given Logger in scope, but it compiled:\n" + ok.output,
        )
        val lower = ok.output.lowercase()
        assertTrue(
            lower.contains("logger") && (lower.contains("given") || lower.contains("implicit")),
            "expected the diagnostic to mention the missing Logger given/implicit:\n" + ok.output,
        )
    }

    @Test
    fun `a Kettle-emitted method with two context parameters is callable with both givens in scope`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object CtxTwo:
              given kettle.emitted.Logger = new kettle.emitted.Logger {}
              given String = "extra"
              def use: String = kettle.emitted.Ctx.greetTwo()
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("CtxTwo.scala" to consumer),
                tmp.resolve("out5"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected given-resolution of an emitted method with two context parameters:\n" + ok.output,
        )
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(LOGGER_UNIT, CTX_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val LOGGER = Scala3TypeRef(PKG, "Logger")
        val STRING = Scala3TypeRef.STRING

        // ---- Logger: an empty marker trait -- only the `using`/`given` mechanism is under test ----

        val LOGGER_CLASS =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Logger",
                isTrait = true,
                classParent = null,
                // Mandatory: 03-08 measured a trait needs java.lang.Object explicit in its own parents.
                traitParents = listOf(Scala3TypeRef.OBJECT),
            )
        val LOGGER_UNIT = Scala3SourceUnit(PKG, "Logger", classDef = LOGGER_CLASS)

        // ---- Ctx: the contextual methods this plan proves resolve via given/using -----------------

        val CTX_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Ctx",
                methods =
                    listOf(
                        Scala3DefDef(
                            "greet",
                            STRING,
                            contextParams = listOf(Scala3Param("logger", LOGGER)),
                            params = emptyList(),
                            hasParamClause = true,
                        ),
                        Scala3DefDef(
                            "greetMixed",
                            STRING,
                            contextParams = listOf(Scala3Param("logger", LOGGER)),
                            params = listOf(Scala3Param("name", STRING)),
                        ),
                        Scala3DefDef(
                            "greetTwo",
                            STRING,
                            contextParams = listOf(Scala3Param("logger", LOGGER), Scala3Param("extra", STRING)),
                            params = emptyList(),
                        ),
                    ),
            )
        val CTX_UNIT = Scala3SourceUnit(PKG, "Ctx", objectDef = CTX_OBJECT)
    }
}
