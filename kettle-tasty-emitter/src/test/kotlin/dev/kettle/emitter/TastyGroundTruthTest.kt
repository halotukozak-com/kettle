package dev.kettle.emitter

import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class TastyGroundTruthTest {

    companion object {
        const val REFERENCE_SOURCE: String = "package kettle.ref\n\nclass Foo\n"
        const val CONSUMER_SOURCE: String =
            "package kettle.consumer\n\nobject GroundTruthConsumer {\n  def run(): String = { val f = new kettle.ref.Foo; \"ok:\" + f.getClass.getSimpleName }\n}\n"

        private lateinit var referenceTasty: ByteArray

        @JvmStatic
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
        val expectedMinor = if (ScalaOracle.scalaVersion == "3.3.8") 3 else 8
        assertEquals(expectedMinor, layout.minorVersion, "tooling was " + layout.toolingVersion)
        assertEquals(0, layout.experimentalVersion)
        assertTrue(layout.toolingVersion.startsWith("Scala "), "tooling was " + layout.toolingVersion)
    }

    @Test
    fun `section layout is ASTs then Positions then Comments, and name index 0 is ASTs`() {
        val layout = TastyDump.parse(referenceTasty)
        assertEquals(listOf("ASTs", "Positions", "Comments"), layout.sectionNames)
        assertEquals("ASTs", layout.names[0])
        assertEquals(0, layout.sections[0].nameRef)
    }

    @Test
    fun `an ASTs-only tasty next to a javac class is accepted under -Werror`(@TempDir tmp: Path) {
        val dep = tmp.resolve("dep")
        JavaClassStub.compile("kettle.ref", "Foo", dep)
        val stripped = TastyDump.retainSections(referenceTasty, setOf("ASTs"))
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), stripped)
        assertTrue(stripped.size < referenceTasty.size, "stripping removed nothing")

        val result = ScalaOracle.compile(
            sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = listOf(dep),
            options = listOf("-Werror"),
        )
        assertTrue(result.success, "ASTs-only tasty was rejected:\n" + result.output)
        assertEquals(0, result.errorCount)
    }

    @Test
    fun `a tasty with no companion class file is invisible to scalac`(@TempDir tmp: Path) {
        val dep = tmp.resolve("dep")
        Files.createDirectories(dep.resolve("kettle/ref"))
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), TastyDump.retainSections(referenceTasty, setOf("ASTs")))

        val result = ScalaOracle.compile(
            sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = listOf(dep),
        )
        assertFalse(result.success, "a bare .tasty must not be resolvable:\n" + result.output)
        assertTrue(result.errorCount >= 1)
        assertTrue(result.output.contains("is not a member of"), "unexpected error text:\n" + result.output)
    }
}
