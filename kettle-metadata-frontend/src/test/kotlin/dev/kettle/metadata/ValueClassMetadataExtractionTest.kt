package dev.kettle.metadata

import dev.kettle.model.intermediate.KVisibility
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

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
        val resolved = index.resolve(NES("kotlin/time/Duration")) as ResolvedClassifier.KotlinAuthored

        val decl = extractor.extractClass(resolved.classFile, resolved.kmClass)

        requireNotNull(decl) { "Duration must no longer be dropped at extraction" }
        withClue("Duration's own KClassDecl must carry isValueClass=true") { decl.isValueClass.shouldBeTrue() }
        assertEquals(
            KVisibility.INTERNAL,
            decl.primaryConstructorVisibility,
            "Duration's real primary constructor is internal",
        )

        val compareTo = decl.functions.single { it.name == NES("compareTo") }
        withClue("compareTo (a real declared Comparable override) must carry hasDispatchableTwin=true") {
            compareTo.hasDispatchableTwin.shouldBeTrue()
        }

        val plus = decl.functions.single { it.name == NES("plus") }
        withClue("plus (an ordinary arithmetic member) must carry hasDispatchableTwin=false") {
            plus.hasDispatchableTwin.shouldBeFalse()
        }

        val equals = decl.functions.single { it.name == NES("equals") }
        withClue(
            "equals' real jvmMethodName points at its own unrelated static \"-impl\" companion " +
                "function (measured: \"equals-impl\"), which is itself static -- hasDispatchableTwin must " +
                "still resolve true by also checking the bare declared name, under which the real " +
                "instance equals(Object) genuinely exists; jvmMethodName=${equals.jvmMethodName}",
        ) {
            equals.hasDispatchableTwin.shouldBeTrue()
        }
    }
}
