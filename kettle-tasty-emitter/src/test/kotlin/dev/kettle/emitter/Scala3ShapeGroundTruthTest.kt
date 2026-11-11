package dev.kettle.emitter

import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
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
    private fun compile(fileName: String, source: String): Path {
        val out = Files.createTempDirectory("kettle-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        withClue({ "reference compile failed:\n" + result.output }) { result.success.shouldBeTrue() }
        return out
    }

    @Test
    fun `real scalac attributes TASTY onto the root class file, and the measurement is recorded`() {
        fun carriesTasty(path: Path): Boolean =
            Files.exists(path) && "TASTY" in Files.readAllBytes(path).toString(Charsets.ISO_8859_1)

        val solo = compile("Solo.scala", "package kettle.ref\n\nobject Solo\n")
        val pair = compile("Pair.scala", "package kettle.ref\n\nclass Pair\nobject Pair\n")
        val tops = compile(
            "Tops.scala",
            "package kettle.ref\n\ndef topFun(x: Int): Int = x\nval topVal: Int = 2\n",
        )

        // The root class file — the one whose base name matches the .tasty — always carries the attribute.
        carriesTasty(solo.resolve("kettle/ref/Solo.class")).shouldBeTrue()
        carriesTasty(pair.resolve("kettle/ref/Pair.class")).shouldBeTrue()
        carriesTasty(tops.resolve($$"kettle/ref/Tops$package.class")).shouldBeTrue()

        // Record, do not assume, whether the module class file carries it too. Whatever this prints is
        // what Kettle's emitter must mirror; paste the three booleans into the plan summary.
        println(
            "TASTY-attribute placement: Solo$=" + carriesTasty(solo.resolve("kettle/ref/Solo$.class")) +
                " Pair$=" + carriesTasty(pair.resolve("kettle/ref/Pair$.class")) +
                $$" Tops$package$=" + carriesTasty(tops.resolve($$"kettle/ref/Tops$package$.class")),
        )
    }

    @Test
    fun `the oracle version under test is the single matrix leg`() {
        withClue("unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion) {
            ScalaOracle.scalaVersion shouldBe "3.9.0"
        }
    }
}
