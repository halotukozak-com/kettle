package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** EMIT-03: the emitted TASTY version is a Kettle decision, not a property of the local toolchain. */
class TastyHeaderVersionTest {
    companion {
        private lateinit var emitter: TastyEmitter

        @BeforeAll
        fun openEmitter() {
            emitter = TastyEmitter(StdlibSymbols.open(ScalaOracle.classpathEntries))
        }

        val BAR: MinimalClassDef = MinimalClassDef(NES("kettle.emitted"), NES("Bar"))
    }

    @Test
    fun `emitted header is 28_3-0 regardless of which oracle version runs the suite`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        assertEquals(28, layout.majorVersion)
        assertEquals(3, layout.minorVersion, "emitted under oracle " + ScalaOracle.scalaVersion)
        assertEquals(0, layout.experimentalVersion)
        assertEquals(TastyVersionTarget.MAJOR, layout.majorVersion)
        assertEquals(TastyVersionTarget.MINOR, layout.minorVersion)
    }

    @Test
    fun `the emitted version does not follow tasty-core's own version`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        assertEquals(28, TastyFormat.MajorVersion())
        assertNotEquals(
            TastyFormat.MinorVersion(),
            layout.minorVersion,
            "tasty-core_3 and Kettle's target now agree, which makes the hardcoding guard vacuous — " +
                "re-check 02-RESEARCH.md Pitfall 1 before relaxing this",
        )
    }

    @Test
    fun `emitted output is attributable to Kettle, not to a Scala release`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        assertEquals(TastyVersionTarget.TOOLING, layout.toolingVersion)
        assertTrue(
            layout.toolingVersion.contains("Kettle"),
            "tooling string was: " + layout.toolingVersion,
        )
    }

    @Test
    fun `Kettle emits the LTS floor while the oracle stamps its own version`(
        @TempDir tmp: Path,
    ) {
        val out = tmp.resolve("ref")
        val result = ScalaOracle.compile(
            mapOf("Bar.scala" to "package kettle.emitted\n\nclass Bar\n"),
            out,
        )
        check(result.success) { "reference compile failed:\n" + result.output }
        val scalacMinor = TastyDump.parse(Files.readAllBytes(out.resolve("kettle/emitted/Bar.tasty"))).minorVersion
        val kettleMinor = TastyDump.parse(emitter.emit(BAR).tastyBytes).minorVersion

        assertEquals(3, kettleMinor)
        check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion }
        assertEquals(9, scalacMinor, "the oracle compiler should stamp 28.9")
    }
}
