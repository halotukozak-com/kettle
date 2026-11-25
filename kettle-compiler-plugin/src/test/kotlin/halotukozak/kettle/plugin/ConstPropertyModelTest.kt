package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A `const val` compiles to a public static final field and NO getter. The IR extractor and the metadata
 * front end must therefore agree on that shape: no `jvmGetterName`, the real field name in `jvmFieldName`.
 * Both models are built from the same compile, so any divergence is the IR extractor's.
 */
class ConstPropertyModelTest {
    private fun models(
        fileName: String,
        source: String,
        tmp: Path,
    ): Pair<KFileDecl, KFileDecl> {
        val result = KettleCompilation.compile(fileName to source, outputDir = tmp.resolve("out").toFile())
        result.shouldCompile()
        val stdlib = Path.of(
            Unit::class.java.protectionDomain.codeSource.location
                .toURI(),
        )
        val metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [stdlib]).module
        return fileOf(result.extractedModules.single(), fileName) to fileOf(metadata, fileName)
    }

    private fun fileOf(module: KModule, fileName: String): KFileDecl =
        module.files.single { it.fileName == NES(fileName) }

    private fun List<KPropertyDecl>.named(name: String): KPropertyDecl = single { it.name == NES(name) }

    private fun KPropertyDecl.shape() = Triple(jvmGetterName, jvmFieldName, jvmOwnerInternalName)

    private fun assertConstShape(irProperty: KPropertyDecl, metadataProperty: KPropertyDecl,) {
        withClue("IR vs metadata for ${irProperty.name}") { irProperty.shape() shouldEqual metadataProperty.shape() }
        irProperty.jvmGetterName.shouldBeNull()
        irProperty.jvmFieldName shouldEqual irProperty.name
    }

    @Test
    fun `a top-level const val has a field and no getter in both models`(
        @TempDir tmp: Path,
    ) {
        val (ir, metadata) = models("Limits.kt", "package cm1\nconst val MAX = 8\nval PLAIN = 1\n", tmp)
        assertConstShape(ir.topLevelProperties.named("MAX"), metadata.topLevelProperties.named("MAX"))
        ir.topLevelProperties.named("PLAIN").jvmGetterName shouldEqual NES("getPLAIN")
    }

    @Test
    fun `an object const val has a field and no getter in both models`(
        @TempDir tmp: Path,
    ) {
        val source = "package cm2\nobject Config { const val LIMIT = 42; val plain = 1 }\n"
        val (ir, metadata) = models("Config.kt", source, tmp)
        val irProperties = ir.classes.single().properties
        assertConstShape(
            irProperties.named("LIMIT"),
            metadata.classes
                .single()
                .properties
                .named("LIMIT"),
        )
        irProperties.named("plain").jvmGetterName shouldEqual NES("getPlain")
    }

    @Test
    fun `a companion const val has a field and no getter in both models`(
        @TempDir tmp: Path,
    ) {
        val source = "package cm3\nclass Cfg { companion object { const val DEFAULT = 3; val plain = 1 } }\n"
        val (ir, metadata) = models("Cfg.kt", source, tmp)
        val irCompanion = ir.classes
            .single()
            .nested
            .single { it.isCompanion }
        val metadataCompanion = metadata.classes
            .single()
            .nested
            .single { it.isCompanion }
        assertConstShape(irCompanion.properties.named("DEFAULT"), metadataCompanion.properties.named("DEFAULT"))
        irCompanion.properties.named("plain").jvmGetterName shouldEqual NES("getPlain")
    }
}
