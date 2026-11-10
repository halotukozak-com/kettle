package dev.kettle.metadata

import dev.kettle.util.NES
import dev.kettle.util.ZipFile
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves `MetadataModuleExtractor` -- the front-end's public entry point -- against the real core fixture
 * jar: correct `KFileDecl` grouping -- per-source-file for ordinary classes and ordinary file facades
 * (reconstructed from the ASM `SourceFile` attribute), per-shared-facade for multi-file-class parts
 * (reconstructed from `@Metadata`'s own `facadeClassName`) -- companion reachable only through `nested`,
 * multifile-facade routing (the facade-vs-part distinction), deterministic ordering, exploded-directory
 * parity with the jar, and a located (never thrown) refusal for a stripped-`@Metadata` class.
 */
class MetadataModuleExtractionTest {
    private fun extractCoreFixture(): MetadataExtractionResult =
        MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])

    @Test
    fun `extract returns exactly the four fixture file groups, no facade or companion-derived file`() {
        val result = extractCoreFixture()

        assertEquals(
            setOf(
                NES("Shapes.kt"),
                NES("Variance.kt"),
                NES("Registry.kt"),
                NES("Utils.kt"),
            ),
            result.module.files
                .map {
                    it.fileName
                }.toSet(),
        )
        assertEquals(4, result.module.files.size)
    }

    @Test
    fun `Shapes kt groups exactly Greeter, Point and EnglishGreeter, one KFileDecl per source file`() {
        val result = extractCoreFixture()

        val shapes = result.module.files.single { it.fileName == NES("Shapes.kt") }
        assertEquals(
            setOf("Greeter", "Point", "EnglishGreeter"),
            shapes.classes.map { it.simpleName.toString() }.toSet(),
        )
    }

    @Test
    fun `Widget Companion does not appear as a top-level entry in any KFileDecl, only through nested`() {
        val result = extractCoreFixture()

        val allTopLevelSimpleNames = result.module.files
            .flatMap { it.classes }
            .map { it.simpleName }
        // A DECLARATION's own simpleName is the BARE relative name ("Companion", never "Widget.Companion") --
        // the differential test caught the pre-fix dot-qualified value as a genuine divergence from the IR
        // oracle.
        allTopLevelSimpleNames shouldNotContain NES("Companion")
        val registryFile = result.module.files.single { it.fileName == NES("Registry.kt") }
        val widget = registryFile.classes.single { it.simpleName == NES("Widget") }
        widget.nested.shouldExist { it.simpleName == NES("Companion") && it.isCompanion }
    }

    /**
     * Before the multi-file-facade fix, this fixture produced TWO `KFileDecl`s (`UtilsA.kt`, `UtilsB.kt`),
     * one per part's own ASM `SourceFile` -- which is the BUG, not the contract. The two
     * `@file:JvmMultifileClass` parts (`UtilsA.kt`/`UtilsB.kt`, both `@file:JvmName("Utils")`) now merge
     * into ONE `Utils.kt` `KFileDecl` carrying both halves' members, grouped by the shared
     * `facadeClassName`. The fixture SOURCES themselves are byte-unchanged.
     */
    @Test
    fun `the two JvmMultifileClass parts merge into ONE Utils kt KFileDecl carrying both halves`() {
        val result = extractCoreFixture()

        val utils = result.module.files.single { it.fileName == NES("Utils.kt") }
        assertEquals(listOf("alpha", "beta"), utils.topLevelFunctions.map { it.name.toString() }.sorted())
        assertEquals(listOf("alphaTag", "betaTag"), utils.topLevelProperties.map { it.name.toString() }.sorted())
        assertEquals(NES("kettle/core/Utils"), utils.jvmFacadeInternalName)
        assertEquals(NES("Utils"), utils.facadeBaseName)
        for (function in utils.topLevelFunctions) {
            assertEquals(NES("kettle/core/Utils"), function.jvmOwnerInternalName)
        }
        for (property in utils.topLevelProperties) {
            assertEquals(NES("kettle/core/Utils"), property.jvmOwnerInternalName)
        }

        // Per-member source locations are PRESERVED across the merge -- grouping changed, diagnostic
        // location quality did not.
        val alpha = utils.topLevelFunctions.single { it.name == NES("alpha") }
        val beta = utils.topLevelFunctions.single { it.name == NES("beta") }
        assertEquals(NES("UtilsA.kt"), alpha.location.fileName)
        assertEquals(NES("UtilsB.kt"), beta.location.fileName)
    }

    @Test
    fun `Shapes, Variance and Registry all have a null jvmFacadeInternalName -- no top-level declarations`() {
        val result = extractCoreFixture()

        for (name in ["Shapes.kt", "Variance.kt", "Registry.kt"]) {
            val file = result.module.files.single { it.fileName == NES(name) }
            assertNull(file.jvmFacadeInternalName)
            file.topLevelFunctions.shouldBeEmpty()
            file.topLevelProperties.shouldBeEmpty()
        }
    }

    @Test
    fun `extraction is deterministic -- two calls on the same jar produce equal, stably sorted KModules`() {
        val first = extractCoreFixture()
        val second = extractCoreFixture()

        assertEquals(first.module, second.module)
        assertEquals(
            first.module.files.map { it.fileName },
            first.module.files
                .sortedWith(compareBy({ it.packageName }, { it.fileName.toString() }))
                .map { it.fileName },
        )
    }

    @Test
    fun `an exploded directory target works identically to the jar`(
        @TempDir explodedDir: Path,
    ) {
        ZipFile(coreFixtureJar.toFile()).use { zip ->
            for (entry in zip.files()) {
                val out = explodedDir.resolve(entry.name)
                Files.createDirectories(out.parent)
                zip.getInputStream(entry).use { input -> Files.copy(input, out) }
            }
        }

        val jarResult = extractCoreFixture()
        val dirIndex = ClasspathIndex.of([explodedDir, kotlinStdlibJar])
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

        val index = ClasspathIndex.of([tempDir, kotlinStdlibJar])
        val result = MetadataModuleExtractor(index).extract(tempDir)

        val shapes = result.module.files.single { it.fileName == NES("Shapes.kt") }
        assertEquals(setOf("Greeter", "EnglishGreeter"), shapes.classes.map { it.simpleName.toString() }.toSet())
        result.diagnostics.shouldExist { it.subject == "kettle/core/Point" }
        assertNotNull(result.module.files.single { it.fileName == NES("Variance.kt") })
    }
}
