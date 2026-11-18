package halotukozak.kettle.metadata

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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

        result.module.files
            .map { it.fileName }
            .toSet() shouldBe
            setOf(
                NES("Shapes.kt"),
                NES("Variance.kt"),
                NES("Registry.kt"),
                NES("Utils.kt"),
            )
        result.module.files shouldHaveSize 4
    }

    @Test
    fun `Shapes kt groups exactly Greeter, Point and EnglishGreeter, one KFileDecl per source file`() {
        val result = extractCoreFixture()

        val shapes = result.module.files.single { it.fileName == NES("Shapes.kt") }
        shapes.classes.map { it.simpleName.toString() }.toSet() shouldBe setOf("Greeter", "Point", "EnglishGreeter")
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
        utils.topLevelFunctions.map { it.name.toString() }.sorted() shouldBe listOf("alpha", "beta")
        utils.topLevelProperties.map { it.name.toString() }.sorted() shouldBe listOf("alphaTag", "betaTag")
        utils.jvmFacadeInternalName shouldEqual JvmInternalName("kettle/core/Utils")
        utils.facadeBaseName shouldBe NES("Utils")
        utils.topLevelFunctions.forAll { it.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/core/Utils") }
        utils.topLevelProperties.forAll { it.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/core/Utils") }

        // Per-member source locations are PRESERVED across the merge -- grouping changed, diagnostic
        // location quality did not.
        val alpha = utils.topLevelFunctions.single { it.name == NES("alpha") }
        val beta = utils.topLevelFunctions.single { it.name == NES("beta") }
        alpha.location.fileName shouldBe NES("UtilsA.kt")
        beta.location.fileName shouldBe NES("UtilsB.kt")
    }

    @Test
    fun `Shapes, Variance and Registry all have a null jvmFacadeInternalName -- no top-level declarations`() {
        val result = extractCoreFixture()

        listOf("Shapes.kt", "Variance.kt", "Registry.kt").forAll { name ->
            val file = result.module.files.single { it.fileName == NES(name) }
            file.jvmFacadeInternalName.shouldBeNull()
            file.topLevelFunctions.shouldBeEmpty()
            file.topLevelProperties.shouldBeEmpty()
        }
    }

    @Test
    fun `extraction is deterministic -- two calls on the same jar produce equal, stably sorted KModules`() {
        val first = extractCoreFixture()
        val second = extractCoreFixture()

        second.module shouldBe first.module
        first.module.files
            .sortedWith(compareBy({ it.packageName }, { it.fileName.toString() }))
            .map { it.fileName } shouldBe first.module.files.map { it.fileName }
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

        dirResult.module shouldBe jarResult.module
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
        shapes.classes.map { it.simpleName.toString() }.toSet() shouldBe setOf("Greeter", "EnglishGreeter")
        result.diagnostics.shouldExist { it.subject == NES("kettle/core/Point") }
        result.module.files
            .single { it.fileName == NES("Variance.kt") }
            .shouldNotBeNull()
    }
}
