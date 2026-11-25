package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldNotCompile
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves — through a real scalac, over hand-built `Scala3SourceUnit`s only — that a `Scala3Param` marked
 * `isVararg = true` pickles a `scala.<repeated>[T]` type tree, and that Scala 3's `T*` call syntax
 * TYPECHECKS against it. Mirrors `AppliedGenericShapeAcceptanceTest`'s structure and `ScalaOracle` usage.
 *
 * COMPILE-ONLY, deliberately: this plan's own proof bar is a real-scalac TYPECHECK, not execution — per
 * `40-SPIKE-FINDINGS.md`'s `VERDICT: C`, a hand-built unit has no real kotlinc host classfile, so no
 * module-facade forwarder is emitted for it at all, and the Seq-vs-array runtime ABI bridge is plan
 * 40-05's own job. Executing any of these consumers here would fail for a reason this plan is not
 * responsible for.
 *
 * The spread-call consumer (C2) picks its own splice syntax via `ScalaVersions.atLeast` — measured, not
 * assumed: on this session's resolved 3.9.0 leg, the older `xs: _*` syntax is REJECTED under `-Werror`
 * ("The syntax `x: _*` is no longer supported for vararg splices; use `x*` instead", a deprecation
 * warning promoted to an error), so the newer bare `xs*` postfix form is required at and above 3.4; below
 * that floor `xs: _*` is the only form that parses at all.
 *
 * The negative control (C4, `countArray` built with `isVararg = false`) is the discriminator that makes
 * this test meaningful: without it, a pickler that marked EVERY param repeated would still pass every
 * positive assertion here.
 */
class RepeatedParamShapeAcceptanceTest {
    @Test
    fun `echo accepts direct T-star call syntax and typechecks under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C1 {
              def go(): Int = kettle.emitted.Echo.echo("a", "b", "c")
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C1.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    @Test
    fun `echo accepts a spread call and typechecks under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        val spliceCall = if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)) {
            "kettle.emitted.Echo.echo(xs*)"
        } else {
            "kettle.emitted.Echo.echo(xs: _*)"
        }
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C2 {
              def go(xs: Array[String]): Int = $spliceCall
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C2.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    @Test
    fun `echoLists accepts T-star call syntax for an applied element type and typechecks under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C3 {
              def go(a: java.util.List[String], b: java.util.List[String]): Int =
                kettle.emitted.Echo.echoLists(a, b)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C3.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        ok.shouldCompile()
    }

    @Test
    fun `countArray -- the negative control -- rejects T-star call syntax on its plain Array param`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C4 {
              def go(): Int = kettle.emitted.Echo.countArray("a", "b")
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C4.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep],
        )
        withClue(
            "expected countArray(\"a\", \"b\") to be rejected -- countArray's parts param is NOT " +
                "repeated -- but it compiled:\n" + ok.output,
        ) {
            ok.shouldNotCompile()
        }
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(ECHO_UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")

        // A JDK type, not kotlin.Pair -- spike Arm C's kotlin.Pair probe failed with "could not resolve
        // reference kotlin.Pair ... might be missing from the classpath" because kotlin-stdlib was absent
        // from that probe's scalac classpath, a harness confound this test must not reproduce.
        val JAVA_LIST_OF_STRING = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])

        val ECHO_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Echo"),
            methods = [
                Scala3DefDef(
                    NES("echo"),
                    Scala3TypeRef.INT,
                    params = [Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true)],
                ),
                Scala3DefDef(
                    NES("echoLists"),
                    Scala3TypeRef.INT,
                    params = [
                        Scala3Param(NES("xs"), Scala3TypeRef.array(JAVA_LIST_OF_STRING), isVararg = true),
                    ],
                ),
                // The negative control: same array-of-String shape as echo, but NOT marked repeated.
                Scala3DefDef(
                    NES("countArray"),
                    Scala3TypeRef.INT,
                    params = [Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = false)],
                ),
            ],
        )
        val ECHO_UNIT = Scala3ObjectUnit(PKG, NES("Echo"), objectDef = ECHO_OBJECT)
    }
}
