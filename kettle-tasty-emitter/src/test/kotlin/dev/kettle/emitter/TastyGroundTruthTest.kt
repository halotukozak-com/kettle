package dev.kettle.emitter

import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyGroundTruthTest {
    companion object {
        //language=Scala
        val REFERENCE_SOURCE: String =
            """
            package kettle.ref

            class Foo

            """.trimIndent()

        //language=Scala
        val CONSUMER_SOURCE: String =
            """
            package kettle.consumer

            object GroundTruthConsumer {
              def run(): String = { val f = new kettle.ref.Foo; "ok:" + f.getClass.getSimpleName }
            }

            """.trimIndent()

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
        val expectedMinor =
            when (ScalaOracle.scalaVersion) {
                "3.3.8" -> 3
                "3.9.0" -> 9
                else -> error("unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion)
            }
        assertEquals(expectedMinor, layout.minorVersion, "tooling was " + layout.toolingVersion)
        assertEquals(0, layout.experimentalVersion)
        assertTrue(layout.toolingVersion.startsWith("Scala "), "tooling was " + layout.toolingVersion)
    }

    @Test
    fun `section layout starts ASTs then Positions then Comments, and name index 0 is ASTs`() {
        val layout = TastyDump.parse(referenceTasty)
        // scalac 3.3.8 emits exactly [ASTs, Positions, Comments]. Re-measured on 2026-09-12 / Phase 35
        // against real scalac 3.9.0 (the current matrix's "latest" leg, replacing 3.8.4): it too emits a
        // trailing "Attributes" section, identical to what 3.8.4 previously measured — confirmed by real
        // test execution, not inherited or assumed.
        val expectedSections =
            when (ScalaOracle.scalaVersion) {
                "3.3.8" -> listOf("ASTs", "Positions", "Comments")
                "3.9.0" -> listOf("ASTs", "Positions", "Comments", "Attributes")
                else -> error("unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion)
            }
        assertEquals(expectedSections, layout.sectionNames)
        assertEquals("ASTs", layout.names[0])
        assertEquals(0, layout.sections[0].nameRef)
    }

    @Test
    fun `an ASTs-only tasty next to a javac class is accepted under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        JavaClassStub.compile("kettle.ref", "Foo", dep)
        val stripped = TastyDump.retainSections(referenceTasty, setOf("ASTs"))
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), stripped)
        assertTrue(stripped.size < referenceTasty.size, "stripping removed nothing")

        val result =
            ScalaOracle.compile(
                sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
                outDir = tmp.resolve("consumer"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(result.success, "ASTs-only tasty was rejected:\n" + result.output)
        assertEquals(0, result.errorCount)
    }

    @Test
    fun `companion-class requirement for a bare tasty is version-dependent, so the emitter must always ship one`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        Files.createDirectories(dep.resolve("kettle/ref"))
        Files.write(dep.resolve("kettle/ref/Foo.tasty"), TastyDump.retainSections(referenceTasty, setOf("ASTs")))

        val result =
            ScalaOracle.compile(
                sources = mapOf("GroundTruthConsumer.scala" to CONSUMER_SOURCE),
                outDir = tmp.resolve("consumer"),
                extraClasspath = listOf(dep),
            )
        when (ScalaOracle.scalaVersion) {
            "3.3.8" -> {
                // Empirically confirmed: on the 3.3.8 LTS floor, a bare .tasty with no companion .class is
                // invisible — scalac's classpath scanner only considers a package member present when a
                // .class file backs it, so it never even attempts to read the .tasty.
                assertFalse(result.success, "a bare .tasty must not be resolvable on 3.3.8:\n" + result.output)
                assertTrue(result.errorCount >= 1)
                assertTrue(
                    result.output.contains("is not a member of"),
                    "unexpected error text:\n" + result.output,
                )
            }

            "3.9.0" -> {
                // Re-measured on 2026-09-12 / Phase 35 against real scalac 3.9.0 (replacing 3.8.4 as the
                // matrix's "latest" leg): the capability is unchanged — scalac still natively resolves a
                // lone .tasty file with no companion .class at all. This means the "ship a companion
                // .class" rule is NOT a universal TASTY-format requirement — it is required to support the
                // 3.3.8 floor this project also targets, so the emitter still always ships one.
                assertTrue(
                    result.success,
                    "expected 3.9.0 to resolve a bare .tasty with no companion class:\n" + result.output,
                )
                assertEquals(0, result.errorCount)
            }

            else -> {
                error("unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion)
            }
        }
    }
}
