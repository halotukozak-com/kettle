package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.model.MinimalClassDef
import halotukozak.kettle.emitter.pickle.TastyVersionTarget
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.emitter.support.openEmitter
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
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
        layout.toolingVersion shouldContain "Kettle"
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
        withClue("reference compile failed:\n" + result.output) { result.success.shouldBeTrue() }
        val scalacMinor = TastyDump.parse(Files.readAllBytes(out.resolve("kettle/emitted/Bar.tasty"))).minorVersion
        val kettleMinor = TastyDump.parse(emitter.emit(BAR).tastyBytes).minorVersion

        kettleMinor shouldBe 3
        scalacMinor shouldBe ScalaVersions.parse(ScalaOracle.scalaVersion).minor
    }
}
