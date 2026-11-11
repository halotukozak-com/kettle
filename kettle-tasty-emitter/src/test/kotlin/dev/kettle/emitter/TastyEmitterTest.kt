package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.stdlib.StdlibResolutionException
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.emitter.support.openEmitter
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyEmitterTest {
    companion {
        private val emitter: TastyEmitter = openEmitter()

        val BAR: MinimalClassDef = MinimalClassDef(NES("kettle.emitted"), NES("Bar"))
    }

    private fun stubClassBytes(tmp: Path): ByteArray =
        Files.readAllBytes(
            JavaClassStub.compile(
                BAR.packageName.toString(),
                BAR.simpleName.toString(),
                tmp.resolve("stub"),
            ),
        )

    @Test
    fun `emitted bytes are a well-formed 28_3-0 file with an ASTs section plus the zero-length KettlePadding section`() {
        val emitted = emitter.emit(BAR)
        val layout = TastyDump.parse(emitted.tastyBytes)

        layout.majorVersion shouldBe 28
        layout.minorVersion shouldBe 3
        layout.experimentalVersion shouldBe 0
        // Every Kettle .tasty now carries a trailing zero-length KettlePadding
        // section after ASTs (see TastyFileWriter).
        layout.sectionNames shouldBe listOf("ASTs", "KettlePadding")
        layout.section("KettlePadding")!!.byteLength shouldBe 0
        withClue("names") { layout.names shouldContain "kettle.emitted" }
        withClue("names") { layout.names shouldContain "Bar" }
    }

    @Test
    fun `the reported uuid is the one embedded in the header`() {
        val emitted = emitter.emit(BAR)
        val headerEnd = TastyDump.headerByteLength(emitted.tastyBytes)
        emitted.tastyBytes.copyOfRange(headerEnd - 16, headerEnd) shouldBe emitted.uuid
    }

    @Test
    fun `emission is deterministic`() {
        emitter.emit(BAR).tastyBytes shouldBe emitter.emit(BAR).tastyBytes
    }

    @Test
    fun `writeTo lays out both files where MinimalClassDef says they go`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val tastyPath = emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        tastyPath shouldBe outDir.resolve("kettle/emitted/Bar.tasty")
        withClue("no companion class written") { outDir.resolve("kettle/emitted/Bar.class").shouldExist() }

        val tastyBytes = Files.readAllBytes(tastyPath)
        val classBytes = Files.readAllBytes(outDir.resolve("kettle/emitted/Bar.class"))
        val headerEnd = TastyDump.headerByteLength(tastyBytes)
        val uuid = tastyBytes.copyOfRange(headerEnd - 16, headerEnd)
        val embedded = (0..classBytes.size - 16).any { classBytes.copyOfRange(it, it + 16).contentEquals(uuid) }
        withClue("the companion class does not carry the .tasty header UUID") { embedded.shouldBeTrue() }
    }

    @Test
    fun `tasty-query reads the emitted class back as a real symbol`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        val inspector = TastyInspector.open(listOf(outDir) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass(BAR.fullName.toString())
        cls.name().toString() shouldBe "Bar"
        inspector.parentNames(cls).shouldExist { "Object" in it }
        inspector.declaredNames(cls).shouldExist { "<init>" in it }
    }

    @Test
    fun `an emitter whose resolver cannot see the stdlib fails loudly`() {
        val blind = TastyEmitter(StdlibSymbols.open([]))
        shouldThrow<StdlibResolutionException> {
            blind.emit(BAR.copy(parents = [QualifiedRef.PRODUCT]))
        }
    }
}
