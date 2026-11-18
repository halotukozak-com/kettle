package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.support.JavaClassStub
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldNotCompile
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldStartWith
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
            withClue("reference compile failed:\n" + result.output) { result.success.shouldBeTrue() }
            referenceTasty = Files.readAllBytes(out.resolve("kettle/ref/Foo.tasty"))
        }
    }

    @Test
    fun `scalac stamps its own tasty minor version, which is why the emitter must hardcode its target`() {
        val layout = TastyDump.parse(referenceTasty)
        layout.majorVersion shouldEqual 28
        val expectedMinor = ScalaVersions.parse(ScalaOracle.scalaVersion).minor
        withClue("tooling was " + layout.toolingVersion) { layout.minorVersion shouldEqual expectedMinor }
        layout.experimentalVersion shouldEqual 0
        layout.toolingVersion shouldStartWith "Scala "
    }

    @Test
    fun `section layout starts ASTs then Positions then Comments, and name index 0 is ASTs`() {
        val layout = TastyDump.parse(referenceTasty)
        // scalac writes a trailing "Attributes" section after ASTs/Positions/Comments from Scala 3.4 on.
        val hasAttributes = ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)
        layout.sectionNames shouldEqual
            listOf("ASTs", "Positions", "Comments") + if (hasAttributes) listOf("Attributes") else []
        layout.names[0] shouldEqual "ASTs"
        layout.sections[0].nameRef shouldEqual 0
    }

    @Test
    fun `an ASTs-only tasty next to a javac class is accepted under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        JavaClassStub.compile("kettle.ref", "Foo", dep)
        val stripped = TastyDump.retainSections(referenceTasty, ["ASTs"])
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), stripped)
        stripped.size shouldBeLessThan referenceTasty.size

        val result = ScalaOracle.compile(
            sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        result.shouldCompile()
        result.errorCount shouldEqual 0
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
        // From Scala 3.8 scalac natively resolves a lone .tasty file with no companion .class. The emitter
        // still always ships a companion class regardless: on Scala 3.3.x a bare .tasty with no companion
        // .class is invisible -- scalac's classpath scanner only considers a package member present when a
        // .class file backs it, so it never even attempts to read the .tasty.
        if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 8)) {
            result.shouldCompile()
            result.errorCount shouldEqual 0
        } else {
            result.shouldNotCompile()
        }
    }
}
