package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.stdlib.StdlibResolutionException
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyEmitterTest {
    companion {
        private lateinit var emitter: TastyEmitter

        @BeforeAll
        fun openEmitter() {
            emitter = TastyEmitter(StdlibSymbols.open(ScalaOracle.classpathEntries))
        }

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

        assertEquals(28, layout.majorVersion)
        assertEquals(3, layout.minorVersion)
        assertEquals(0, layout.experimentalVersion)
        // Every Kettle .tasty now carries a trailing zero-length KettlePadding
        // section after ASTs (see TastyFileWriter).
        assertEquals(listOf("ASTs", "KettlePadding"), layout.sectionNames)
        assertEquals(0, layout.section("KettlePadding")!!.byteLength)
        assertTrue("kettle.emitted" in layout.names, "names were: " + layout.names)
        assertTrue("Bar" in layout.names, "names were: " + layout.names)
    }

    @Test
    fun `the reported uuid is the one embedded in the header`() {
        val emitted = emitter.emit(BAR)
        val headerEnd = TastyDump.headerByteLength(emitted.tastyBytes)
        assertArrayEquals(emitted.uuid, emitted.tastyBytes.copyOfRange(headerEnd - 16, headerEnd))
    }

    @Test
    fun `emission is deterministic`() {
        assertArrayEquals(emitter.emit(BAR).tastyBytes, emitter.emit(BAR).tastyBytes)
    }

    @Test
    fun `writeTo lays out both files where MinimalClassDef says they go`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val tastyPath = emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        assertEquals(outDir.resolve("kettle/emitted/Bar.tasty"), tastyPath)
        assertTrue(Files.exists(outDir.resolve("kettle/emitted/Bar.class")), "no companion class written")

        val tastyBytes = Files.readAllBytes(tastyPath)
        val classBytes = Files.readAllBytes(outDir.resolve("kettle/emitted/Bar.class"))
        val headerEnd = TastyDump.headerByteLength(tastyBytes)
        val uuid = tastyBytes.copyOfRange(headerEnd - 16, headerEnd)
        val embedded = (0..classBytes.size - 16).any { classBytes.copyOfRange(it, it + 16).contentEquals(uuid) }
        assertTrue(embedded, "the companion class does not carry the .tasty header UUID")
    }

    @Test
    fun `tasty-query reads the emitted class back as a real symbol`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        emitter.writeTo(BAR, outDir, stubClassBytes(tmp))

        val inspector = TastyInspector.open(listOf(outDir) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass(BAR.fullName.toString())
        assertEquals("Bar", cls.name().toString())
        assertTrue(
            inspector.parentNames(cls).any { "Object" in it },
            "parents were: " + inspector.parentNames(cls),
        )
        assertTrue(
            inspector.declaredNames(cls).any { "<init>" in it },
            "declared names were: " + inspector.declaredNames(cls),
        )
    }

    @Test
    fun `an emitter whose resolver cannot see the stdlib fails loudly`() {
        val blind = TastyEmitter(StdlibSymbols.open([]))
        assertThrows<StdlibResolutionException> {
            blind.emit(BAR.copy(parents = [QualifiedRef.PRODUCT]))
        }
    }
}
