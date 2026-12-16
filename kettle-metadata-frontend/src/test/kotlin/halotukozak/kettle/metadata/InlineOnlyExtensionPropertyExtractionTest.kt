package halotukozak.kettle.metadata

import halotukozak.kettle.util.JvmInternalName
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * kotlinc compiles the getter of an `@InlineOnly` extension property to a private method although its metadata says
 * public, so no caller outside the class can link it and the extractor declares none.
 */
class InlineOnlyExtensionPropertyExtractionTest {
    private val index = ClasspathIndex.of([kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val extractor =
        MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)

    private fun extract(internalName: String) = extractor
        .extractClass(
            (index.resolve(JvmInternalName(internalName)) as ResolvedClassifier.KotlinAuthored).classFile,
            (index.resolve(JvmInternalName(internalName)) as ResolvedClassifier.KotlinAuthored).kmClass,
        ).shouldNotBeNull()

    @Test
    fun `the Int-days style extension getters of Duration Companion, private in the class file, are not declared`() {
        val companion = extract($$"kotlin/time/Duration$Companion")

        companion.functions
            .filter { it.name.toString().startsWith("get") && it.name.toString().contains("-") }
            .shouldBeEmpty()
    }

    @Test
    fun `a public function of the same companion is still declared`() {
        val companion = extract($$"kotlin/time/Duration$Companion")

        companion.functions.filter { it.name.toString() == "convert" }.shouldNotBeEmpty()
    }
}
