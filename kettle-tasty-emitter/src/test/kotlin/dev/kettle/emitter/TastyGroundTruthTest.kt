package dev.kettle.emitter

import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyGroundTruthTest {
    companion {
        //language=Scala
        val REFERENCE_SOURCE: String = """
            package kettle.ref

            class Foo

        """.trimIndent()

        //language=Scala
        val CONSUMER_SOURCE: String = """
            package kettle.consumer

            object GroundTruthConsumer {
              def run(): String = { val f = new kettle.ref.Foo; "ok:" + f.getClass.getSimpleName }
            }

        """.trimIndent()

        private lateinit var referenceTasty: ByteArray

        @BeforeAll
        fun compileReference() {
            val out = Files.createTempDirectory("kettle-groundtruth")
            val result = ScalaOracle.compile(mapOf("Foo.scala" to REFERENCE_SOURCE), out)
            check(result.success) { "reference compile failed:\n" + result.output }
            referenceTasty = Files.readAllBytes(out.resolve("kettle/ref/Foo.tasty"))
        }
    }

    @Test
    fun `scalac stamps its own tasty minor version, which is why the emitter must hardcode its target`() {
        val layout = TastyDump.parse(referenceTasty)
        assertEquals(28, layout.majorVersion)
        check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion }
        assertEquals(9, layout.minorVersion, "tooling was " + layout.toolingVersion)
        assertEquals(0, layout.experimentalVersion)
        withClue("tooling") { layout.toolingVersion shouldStartWith "Scala " }
    }

    @Test
    fun `section layout starts ASTs then Positions then Comments, and name index 0 is ASTs`() {
        val layout = TastyDump.parse(referenceTasty)
        check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion }
        // Measured against real scalac 3.9.0: a trailing "Attributes" section follows ASTs/Positions/Comments.
        assertEquals(listOf("ASTs", "Positions", "Comments", "Attributes"), layout.sectionNames)
        assertEquals("ASTs", layout.names[0])
        assertEquals(0, layout.sections[0].nameRef)
    }

    @Test
    fun `an ASTs-only tasty next to a javac class is accepted under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        JavaClassStub.compile("kettle.ref", "Foo", dep)
        val stripped = TastyDump.retainSections(referenceTasty, ["ASTs"])
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), stripped)
        withClue("stripping removed nothing") { stripped.size shouldBeLessThan referenceTasty.size }

        val result = ScalaOracle.compile(
            sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("ASTs-only tasty was rejected:\n" + result.output) { result.success.shouldBeTrue() }
        assertEquals(0, result.errorCount)
    }

    @Test
    fun `companion-class requirement for a bare tasty is version-dependent, so the emitter must always ship one`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        Files.createDirectories(dep.resolve("kettle/ref"))
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), TastyDump.retainSections(referenceTasty, ["ASTs"]))

        val result = ScalaOracle.compile(
            sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [dep],
        )
        check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion }
        // scalac 3.9.0 natively resolves a lone .tasty file with no companion .class. The emitter still
        // always ships a companion class regardless: on the project's former 3.3.8 LTS floor (no longer
        // exercised by the matrix) a bare .tasty with no companion .class was invisible -- scalac's
        // classpath scanner only considered a package member present when a .class file backed it, so it
        // never even attempted to read the .tasty.
        withClue(
            "expected 3.9.0 to resolve a bare .tasty with no companion class:\n" + result.output,
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(0, result.errorCount)
    }
}
