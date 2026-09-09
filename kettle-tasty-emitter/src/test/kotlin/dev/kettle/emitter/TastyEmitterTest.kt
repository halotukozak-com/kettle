package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.stdlib.StdlibResolutionException
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.JavaClassStub
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyEmitterTest {
    companion object {
        private lateinit var emitter: TastyEmitter

        @JvmStatic
        @BeforeAll
        fun openEmitter() {
            emitter = TastyEmitter(StdlibSymbols.open(ScalaOracle.classpathEntries))
        }

        val BAR: MinimalClassDef = MinimalClassDef("kettle.emitted", "Bar")
    }

    private fun stubClassBytes(tmp: Path): ByteArray =
        Files.readAllBytes(JavaClassStub.compile(BAR.packageName, BAR.simpleName, tmp.resolve("stub")))

    @Test
    fun `emitted bytes are a well-formed 28_3-0 file with an ASTs section plus the zero-length KettlePadding section`() {
        val emitted = emitter.emit(BAR)
        val layout = TastyDump.parse(emitted.tastyBytes)

        assertEquals(28, layout.majorVersion)
        assertEquals(3, layout.minorVersion)
        assertEquals(0, layout.experimentalVersion)
        // Phase 30 / CORRUPT-01: every Kettle .tasty now carries a trailing zero-length KettlePadding
        // section after ASTs (see TastyFileWriter / 30-RESEARCH.md).
        assertEquals(listOf("ASTs", "KettlePadding"), layout.sectionNames)
        assertEquals(0, layout.section("KettlePadding")!!.byteLength)
        assertTrue(layout.names.contains("kettle.emitted"), "names were: " + layout.names)
        assertTrue(layout.names.contains("Bar"), "names were: " + layout.names)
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
        val cls = inspector.topLevelClass(BAR.fullName)
        assertEquals("Bar", cls.name().toString())
        assertTrue(
            inspector.parentNames(cls).any { it.contains("Object") },
            "parents were: " + inspector.parentNames(cls),
        )
        assertTrue(
            inspector.declaredNames(cls).any { it.contains("<init>") },
            "declared names were: " + inspector.declaredNames(cls),
        )
    }

    @Test
    fun `an emitter whose resolver cannot see the stdlib fails loudly`() {
        val blind = TastyEmitter(StdlibSymbols.open(emptyList()))
        assertThrows(StdlibResolutionException::class.java) {
            blind.emit(BAR.copy(parents = listOf(QualifiedRef.PRODUCT)))
        }
    }
}
