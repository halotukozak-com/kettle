package dev.kettle.metadata

import dev.kettle.model.intermediate.KVisibility
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.kettle.util.Name

/**
 * Proves the metadata-path `@JvmInline value class` exclusion is lifted against the REAL, pinned
 * `kotlin-stdlib`'s own `kotlin.time.Duration` -- the one path that class is reachable through at all,
 * since it is only ever consumed as a pre-compiled dependency, never IR-plugin-compiled from source.
 */
class ValueClassMetadataExtractionTest {
    private val index = ClasspathIndex.of([kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val members = MetadataMemberExtractor(types, diagnostics)
    private val extractor = MetadataClassExtractor(index, types, members, diagnostics)

    @Test
    fun `real kotlin time Duration is extracted as a genuine value-class KClassDecl`() {
        val resolved = index.resolve(Name("kotlin/time/Duration")) as ResolvedClassifier.KotlinAuthored

        val decl = extractor.extractClass(resolved.classFile, resolved.kmClass)

        requireNotNull(decl) { "Duration must no longer be dropped at extraction" }
        assertTrue(decl.isValueClass, "Duration's own KClassDecl must carry isValueClass=true")
        assertEquals(
            KVisibility.INTERNAL,
            decl.primaryConstructorVisibility,
            "Duration's real primary constructor is internal",
        )

        val compareTo = decl.functions.single { it.name == Name("compareTo") }
        assertTrue(
            compareTo.hasDispatchableTwin,
            "compareTo (a real declared Comparable override) must carry hasDispatchableTwin=true",
        )

        val plus = decl.functions.single { it.name == Name("plus") }
        assertFalse(
            plus.hasDispatchableTwin,
            "plus (an ordinary arithmetic member) must carry hasDispatchableTwin=false",
        )

        val equals = decl.functions.single { it.name == Name("equals") }
        assertTrue(
            equals.hasDispatchableTwin,
            "equals' real jvmMethodName points at its own unrelated static \"-impl\" companion " +
                "function (measured: \"equals-impl\"), which is itself static -- hasDispatchableTwin must " +
                "still resolve true by also checking the bare declared name, under which the real " +
                "instance equals(Object) genuinely exists; jvmMethodName=${equals.jvmMethodName}",
        )
    }
}
