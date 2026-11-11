package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.emitter.support.TastyDump
import dev.kettle.emitter.support.openEmitter
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dotty.tools.tasty.TastyFormat
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** The emitted TASTY version is a Kettle decision, not a property of the local toolchain. */
class TastyHeaderVersionTest {
    companion {
        private val emitter: TastyEmitter = openEmitter()

        val BAR: MinimalClassDef = MinimalClassDef(NES("kettle.emitted"), NES("Bar"))
    }

    @Test
    fun `emitted header is 28_3-0 regardless of which oracle version runs the suite`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        layout.majorVersion shouldBe 28
        withClue("emitted under oracle " + ScalaOracle.scalaVersion) { layout.minorVersion shouldBe 3 }
        layout.experimentalVersion shouldBe 0
        layout.majorVersion shouldBe TastyVersionTarget.MAJOR
        layout.minorVersion shouldBe TastyVersionTarget.MINOR
    }

    @Test
    fun `the emitted version does not follow tasty-core's own version`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        TastyFormat.MajorVersion() shouldBe 28
        withClue(
            "tasty-core_3 and Kettle's target now agree, which makes the hardcoding guard vacuous — " +
                "re-check 02-RESEARCH.md Pitfall 1 before relaxing this",
        ) {
            layout.minorVersion shouldNotBe TastyFormat.MinorVersion()
        }
    }

    @Test
    fun `emitted output is attributable to Kettle, not to a Scala release`() {
        val layout = TastyDump.parse(emitter.emit(BAR).tastyBytes)
        layout.toolingVersion shouldBe TastyVersionTarget.TOOLING
        withClue("tooling string") { layout.toolingVersion shouldContain "Kettle" }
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

        kettleMinor shouldBe 3
        check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion }
        withClue("the oracle compiler should stamp 28.9") { scalacMinor shouldBe 9 }
    }
}
