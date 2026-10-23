package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 TASTY shapes Kettle's general pickler must reproduce.
 *
 * Measured on BOTH matrix legs and found byte-identical. These are the spec: if one of these fails
 * after a Scala 3 bump, the pickler — not the test — is what has to change.
 *
 * The declaration-site variance ground truth this file used to pin is now the folder-per-test TASTY-dump
 * fixtures `scala-variance-covariant-typeparam-flag`, `scala-variance-contravariant-typeparam-flag` and
 * `scala-variance-invariant-typeparam-no-flag` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class Scala3ShapeGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Compiled) return false

            if (names != other.names) return false
            if (!asts.contentEquals(other.asts)) return false
            if (outDir != other.outDir) return false
            if (tree != other.tree) return false
            if (root != other.root) return false

            return true
        }

        override fun hashCode(): Int {
            var result = names.hashCode()
            result = 31 * result + asts.contentHashCode()
            result = 31 * result + outDir.hashCode()
            result = 31 * result + tree.hashCode()
            result = 31 * result + root.hashCode()
            return result
        }
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    @Test
    fun `real scalac attributes TASTY onto the root class file, and the measurement is recorded`() {
        fun carriesTasty(path: Path): Boolean =
            Files.exists(path) && String(Files.readAllBytes(path), Charsets.ISO_8859_1).contains("TASTY")

        val solo = compile("Solo.scala", "package kettle.ref\n\nobject Solo\n", "kettle/ref/Solo.tasty")
        val pair = compile("Pair.scala", "package kettle.ref\n\nclass Pair\nobject Pair\n", "kettle/ref/Pair.tasty")
        val tops = compile(
            "Tops.scala",
            "package kettle.ref\n\ndef topFun(x: Int): Int = x\nval topVal: Int = 2\n",
            $$"kettle/ref/Tops$package.tasty",
        )

        // The root class file — the one whose base name matches the .tasty — always carries the attribute.
        assertTrue(carriesTasty(solo.outDir.resolve("kettle/ref/Solo.class")))
        assertTrue(carriesTasty(pair.outDir.resolve("kettle/ref/Pair.class")))
        assertTrue(carriesTasty(tops.outDir.resolve($$"kettle/ref/Tops$package.class")))

        // Record, do not assume, whether the module class file carries it too. Whatever this prints is
        // what Kettle's emitter must mirror; paste the three booleans into the plan summary.
        println(
            $$"TASTY-attribute placement: Solo$=" + carriesTasty(solo.outDir.resolve($$"kettle/ref/Solo$.class")) +
                $$" Pair$=" + carriesTasty(pair.outDir.resolve($$"kettle/ref/Pair$.class")) +
                $$" Tops$package$=" + carriesTasty(tops.outDir.resolve($$"kettle/ref/Tops$package$.class")),
        )
    }

    @Test
    fun `the oracle version under test is the single matrix leg`() {
        assertEquals(
            "3.9.0",
            ScalaOracle.scalaVersion,
            "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion,
        )
    }
}
