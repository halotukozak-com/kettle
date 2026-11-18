package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.model.MinimalClassDef
import halotukozak.kettle.emitter.model.QualifiedRef
import halotukozak.kettle.emitter.stdlib.StdlibResolutionException
import halotukozak.kettle.emitter.stdlib.StdlibSymbols
import halotukozak.kettle.emitter.support.JavaClassStub
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.emitter.support.openEmitter
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.equals.shouldEqual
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

        layout.majorVersion shouldEqual 28
        layout.minorVersion shouldEqual 3
        layout.experimentalVersion shouldEqual 0
        // Every Kettle .tasty now carries a trailing zero-length KettlePadding
        // section after ASTs (see TastyFileWriter).
        layout.sectionNames shouldEqual listOf("ASTs", "KettlePadding")
        layout.section("KettlePadding").shouldNotBeNull().byteLength shouldEqual 0
        layout.names shouldContain "kettle.emitted"
        layout.names shouldContain "Bar"
    }

    @Test
    fun `the reported uuid is the one embedded in the header`() {
        val emitted = emitter.emit(BAR)
        val headerEnd = TastyDump.headerByteLength(emitted.tastyBytes)
        emitted.tastyBytes.copyOfRange(headerEnd - 16, headerEnd).toList() shouldEqual emitted.uuid.toList()
    }

    @Test
    fun `emission is deterministic`() {
        emitter.emit(BAR).tastyBytes.toList() shouldEqual emitter.emit(BAR).tastyBytes.toList()
    }

    @Test
    fun `writeTo lays out both files where MinimalClassDef says they go`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val tastyPath = emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        tastyPath shouldEqual outDir.resolve("kettle/emitted/Bar.tasty")
        outDir.resolve("kettle/emitted/Bar.class").shouldExist()

        val tastyBytes = Files.readAllBytes(tastyPath)
        val classBytes = Files.readAllBytes(outDir.resolve("kettle/emitted/Bar.class"))
        val headerEnd = TastyDump.headerByteLength(tastyBytes)
        val uuid = tastyBytes.copyOfRange(headerEnd - 16, headerEnd)
        val embedded = (0..classBytes.size - 16).any { classBytes.copyOfRange(it, it + 16).contentEquals(uuid) }
        embedded.shouldBeTrue()
    }

    @Test
    fun `tasty-query reads the emitted class back as a real symbol`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        val inspector = TastyInspector.open(listOf(outDir) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass(BAR.fullName.toString())
        cls.name().toString() shouldEqual "Bar"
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
