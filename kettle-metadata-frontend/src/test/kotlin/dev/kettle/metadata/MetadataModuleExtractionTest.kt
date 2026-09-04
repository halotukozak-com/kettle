package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Proves `MetadataModuleExtractor` -- the front-end's public entry point -- against the real Phase-20 core
 * fixture jar: correct per-source-file `KFileDecl` grouping (reconstructed from the ASM `SourceFile`
 * attribute), companion reachable only through `nested`, multifile-facade routing (Audit 1's facade-vs-part
 * distinction), deterministic ordering, exploded-directory parity with the jar, and a located (never
 * thrown) refusal for a stripped-`@Metadata` class.
 */
class MetadataModuleExtractionTest {
    private fun extractCoreFixture(): MetadataExtractionResult = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))

    @Test
    fun `extract returns exactly the five fixture source files, no facade or companion-derived file`() {
        val result = extractCoreFixture()

        assertEquals(setOf("Shapes.kt", "Variance.kt", "Registry.kt", "UtilsA.kt", "UtilsB.kt"), result.module.files.map { it.fileName }.toSet())
        assertEquals(5, result.module.files.size)
    }

    @Test
    fun `Shapes kt groups exactly Greeter, Point and EnglishGreeter, one KFileDecl per source file`() {
        val result = extractCoreFixture()

        val shapes = result.module.files.single { it.fileName == "Shapes.kt" }
        assertEquals(setOf("Greeter", "Point", "EnglishGreeter"), shapes.classes.map { it.simpleName }.toSet())
    }

    @Test
    fun `Widget Companion does not appear as a top-level entry in any KFileDecl, only through nested`() {
        val result = extractCoreFixture()

        val allTopLevelSimpleNames = result.module.files.flatMap { it.classes }.map { it.simpleName }
        // A DECLARATION's own simpleName is the BARE relative name ("Companion", never "Widget.Companion") --
        // EXTRACT-05's differential test (20-05-PLAN.md) caught the pre-fix dot-qualified value as a genuine
        // divergence from the IR oracle.
        assertTrue("Companion" !in allTopLevelSimpleNames)
        val registryFile = result.module.files.single { it.fileName == "Registry.kt" }
        val widget = registryFile.classes.single { it.simpleName == "Widget" }
        assertTrue(widget.nested.any { it.simpleName == "Companion" && it.isCompanion })
    }

    @Test
    fun `UtilsA kt carries alpha, alphaTag, and the FACADE jvmOwnerInternalName on both members`() {
        val result = extractCoreFixture()

        val utilsA = result.module.files.single { it.fileName == "UtilsA.kt" }
        assertEquals(listOf("alpha"), utilsA.topLevelFunctions.map { it.name })
        assertEquals(listOf("alphaTag"), utilsA.topLevelProperties.map { it.name })
        assertEquals("kettle/core/Utils", utilsA.jvmFacadeInternalName)
        assertEquals("kettle/core/Utils", utilsA.topLevelFunctions.single().jvmOwnerInternalName)
        assertEquals("kettle/core/Utils", utilsA.topLevelProperties.single().jvmOwnerInternalName)

        val utilsB = result.module.files.single { it.fileName == "UtilsB.kt" }
        assertEquals(listOf("beta"), utilsB.topLevelFunctions.map { it.name })
        assertEquals(listOf("betaTag"), utilsB.topLevelProperties.map { it.name })
        assertEquals("kettle/core/Utils", utilsB.jvmFacadeInternalName)
        assertEquals("kettle/core/Utils", utilsB.topLevelFunctions.single().jvmOwnerInternalName)
    }

    @Test
    fun `Shapes, Variance and Registry all have an empty jvmFacadeInternalName -- no top-level declarations`() {
        val result = extractCoreFixture()

        for (name in listOf("Shapes.kt", "Variance.kt", "Registry.kt")) {
            val file = result.module.files.single { it.fileName == name }
            assertEquals("", file.jvmFacadeInternalName)
            assertTrue(file.topLevelFunctions.isEmpty())
            assertTrue(file.topLevelProperties.isEmpty())
        }
    }

    @Test
    fun `extraction is deterministic -- two calls on the same jar produce equal, stably sorted KModules`() {
        val first = extractCoreFixture()
        val second = extractCoreFixture()

        assertEquals(first.module, second.module)
        assertEquals(
            first.module.files.map { it.fileName },
            first.module.files.sortedWith(compareBy({ it.packageName }, { it.fileName })).map { it.fileName },
        )
    }

    @Test
    fun `an exploded directory target works identically to the jar`(
        @TempDir explodedDir: Path,
    ) {
        ZipFile(coreFixtureJar.toFile()).use { zip ->
            zip.entries().asSequence().filter { !it.isDirectory }.forEach { entry ->
                val out = explodedDir.resolve(entry.name)
                Files.createDirectories(out.parent)
                zip.getInputStream(entry).use { input -> Files.copy(input, out) }
            }
        }

        val jarResult = extractCoreFixture()
        val dirIndex = ClasspathIndex.of(listOf(explodedDir, kotlinStdlibJar))
        val dirResult = MetadataModuleExtractor(dirIndex).extract(explodedDir)

        assertEquals(jarResult.module, dirResult.module)
    }

    @Test
    fun `a Metadata-less class is a located refusal, not a crash -- other files still extract`(
        @TempDir tempDir: Path,
    ) {
        for (name in coreEntryNames()) {
            val out = tempDir.resolve(name)
            Files.createDirectories(out.parent)
            val bytes = if (name == "kettle/core/Point.class") stripMetadata(coreEntry(name)) else coreEntry(name)
            Files.write(out, bytes)
        }

        val index = ClasspathIndex.of(listOf(tempDir, kotlinStdlibJar))
        val result = MetadataModuleExtractor(index).extract(tempDir)

        val shapes = result.module.files.single { it.fileName == "Shapes.kt" }
        assertEquals(setOf("Greeter", "EnglishGreeter"), shapes.classes.map { it.simpleName }.toSet())
        assertTrue(result.diagnostics.any { it.subject == "kettle/core/Point" })
        assertNotNull(result.module.files.single { it.fileName == "Variance.kt" })
    }
}
