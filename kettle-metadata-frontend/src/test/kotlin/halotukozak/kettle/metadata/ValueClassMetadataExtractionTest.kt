package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.testing.shouldHaveDispatchableTwin
import halotukozak.kettle.model.testing.shouldNotHaveDispatchableTwin
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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
        val resolved = index.resolve(JvmInternalName("kotlin/time/Duration")) as ResolvedClassifier.KotlinAuthored

        val decl = withClue("Duration must no longer be dropped at extraction") {
            extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()
        }
        decl.isValueClass.shouldBeTrue()
        decl.primaryConstructorVisibility shouldEqual KVisibility.INTERNAL

        val compareTo = decl.functions.single { it.name == NES("compareTo") }
        compareTo.shouldHaveDispatchableTwin()

        val plus = decl.functions.single { it.name == NES("plus") }
        plus.shouldNotHaveDispatchableTwin()

        val equals = decl.functions.single { it.name == NES("equals") }
        withClue(
            "equals' real jvmMethodName points at its own unrelated static \"-impl\" companion " +
                "function (measured: \"equals-impl\"), which is itself static -- hasDispatchableTwin must " +
                "still resolve true by also checking the bare declared name, under which the real " +
                "instance equals(Object) genuinely exists; jvmMethodName=${equals.jvmMethodName}",
        ) {
            equals.shouldHaveDispatchableTwin()
        }
    }
}
