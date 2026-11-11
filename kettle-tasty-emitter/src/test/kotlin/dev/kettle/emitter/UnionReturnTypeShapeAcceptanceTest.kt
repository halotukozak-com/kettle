package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Proves real scalac 3.8.4 unpickles Kettle's suspend-shaped `Scala3DefDef` -- a trailing
 * `using Continuation[T]` clause plus an `ORtype`-wrapped `T | CoroutineSuspended` return -- over hand-built
 * `Scala3SourceUnit`s only, exactly the way [IntersectionBoundShapeAcceptanceTest] proves the existing
 * `ANDtype` shape. [Scala3TypeRef.COROUTINE_SUSPENDED] (`dev.kettle.runtime.CoroutineSuspended`) is a
 * HARDCODED constant the pickler always wraps the return type against (`Scala3TreePickler.defDef()`'s
 * `orTypePicked` call), so this test hand-emits a plain stand-in trait at that EXACT dotted name (mirroring
 * [IntersectionBoundShapeAcceptanceTest]'s own `A_UNIT`/`B_UNIT`), never the real `kettle-runtime` module
 * -- this test proves the TASTY SHAPE compiles, not `kettle-runtime` interop. `kotlin.coroutines.Continuation`
 * is the REAL kotlin-stdlib type, borrowed onto the classpath the same way [TypeAliasShapeAcceptanceTest]
 * borrows it for `kotlin.jvm.functions.Function1`.
 *
 * The negative control (a non-suspend `Scala3DefDef` pickles byte-identically to before this feature) is
 * [IntersectionBoundShapeAcceptanceTest] itself, run unchanged alongside this file.
 */
class UnionReturnTypeShapeAcceptanceTest {
    @Test
    fun `arity-0 suspend-shaped def carries a trailing using clause and ORtype return real scalac accepts`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kotlin.coroutines.Continuation
            import dev.kettle.runtime.CoroutineSuspended

            object UseArity0:
              given ct: Continuation[String] = null.asInstanceOf[Continuation[String]]

              def go(): String | CoroutineSuspended = kettle.emitted.SuspendFacade.arity0()
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseArity0.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue("scalac rejected the arity-0 suspend-shaped def:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `arity-N suspend-shaped def carries a trailing using clause after two ordinary params`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kotlin.coroutines.Continuation
            import dev.kettle.runtime.CoroutineSuspended

            object UseArityN:
              given ct: Continuation[String] = null.asInstanceOf[Continuation[String]]

              def go(): String | CoroutineSuspended =
                kettle.emitted.SuspendFacade.arityN(1, "y")
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseArityN.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue("scalac rejected the arity-N suspend-shaped def:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `primitive-T suspend-shaped def unions Int with CoroutineSuspended, not merely reference types`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kotlin.coroutines.Continuation
            import dev.kettle.runtime.CoroutineSuspended

            object UsePrimitiveT:
              given ct: Continuation[Int] = null.asInstanceOf[Continuation[Int]]

              def go(): Int | CoroutineSuspended = kettle.emitted.SuspendFacade.primitiveT()
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UsePrimitiveT.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue("scalac rejected the primitive-T suspend-shaped def:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `a real consumer can pattern-match the union result against CoroutineSuspended-shaped and T-shaped branches`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kotlin.coroutines.Continuation
            import dev.kettle.runtime.CoroutineSuspended

            object UseMatch:
              given ct: Continuation[Int] = null.asInstanceOf[Continuation[Int]]

              def classify(v: Int | CoroutineSuspended): String = v match
                case i: Int => "int:" + i
                case _: CoroutineSuspended => "suspended"

              def go(): String = classify(kettle.emitted.SuspendFacade.primitiveT())
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UseMatch.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected a pattern match over the suspend union result:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        [COROUTINE_SUSPENDED_UNIT, FACADE_UNIT].forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )

        /**
         * A hand-emitted stand-in for [Scala3TypeRef.COROUTINE_SUSPENDED] -- SAME package + simple name
         * (`dev.kettle.runtime.CoroutineSuspended`) the production pickler hardcodes, but a plain trait
         * rather than the real `kettle-runtime` opaque type (see class KDoc for why).
         */
        val COROUTINE_SUSPENDED_UNIT = Scala3SourceUnit(
            Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
            Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
            classDef = Scala3ClassDef(
                Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
                Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
                kind = Scala3Trait,
                traitParents = [Scala3TypeRef.OBJECT],
            ),
        )

        // object SuspendFacade { def arity0(using c: Continuation[String]): String | CoroutineSuspended; ... }
        val FACADE_UNIT = Scala3SourceUnit(
            PKG,
            NES("SuspendFacade"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("SuspendFacade"),
                methods = [
                    Scala3DefDef(
                        name = NES("arity0"),
                        returnType = Scala3TypeRef.STRING,
                        params = [],
                        hasParamClause = true,
                        suspendClause = SuspendClause(
                            Scala3Param(
                                NES("c"),
                                Scala3TypeRef.continuation(Scala3TypeRef.STRING),
                            ),
                        ),
                    ),
                    Scala3DefDef(
                        name = NES("arityN"),
                        returnType = Scala3TypeRef.STRING,
                        params = [
                            Scala3Param(NES("x"), Scala3TypeRef.INT),
                            Scala3Param(NES("y"), Scala3TypeRef.STRING),
                        ],
                        hasParamClause = true,
                        suspendClause = SuspendClause(
                            Scala3Param(
                                NES("c"),
                                Scala3TypeRef.continuation(Scala3TypeRef.STRING),
                            ),
                        ),
                    ),
                    Scala3DefDef(
                        name = NES("primitiveT"),
                        returnType = Scala3TypeRef.INT,
                        params = [],
                        hasParamClause = true,
                        suspendClause = SuspendClause(
                            Scala3Param(
                                NES("c"),
                                Scala3TypeRef.continuation(Scala3TypeRef.INT),
                            ),
                        ),
                    ),
                ],
            ),
        )
    }
}
