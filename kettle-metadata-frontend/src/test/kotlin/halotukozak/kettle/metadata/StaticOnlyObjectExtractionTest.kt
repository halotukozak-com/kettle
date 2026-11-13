package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.testing.shouldHaveDispatchableTwin
import halotukozak.kettle.model.testing.shouldNotHaveDispatchableTwin
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * Regression fixture generalizing koin-core's `KoinJavaComponent` static-only-object runtime-backing bug
 * beyond that one real library: a plain object whose every member is `@JvmStatic` (zero instance twin at
 * any arity), a sibling proving the fix is member-level not object-level, and a companion stability
 * control proving a companion's own `@JvmStatic` member is unaffected either way.
 */
class StaticOnlyObjectExtractionTest {
    private val fixtureJar: Path = Path.of(
        withClue(
            "system property kettle.staticOnlyObjectFixture.jar is not set -- see " +
                "kettle-metadata-frontend/build.gradle.kts",
        ) {
            System.getProperty("kettle.staticOnlyObjectFixture.jar").shouldNotBeNull()
        },
    )

    private fun extract(internalName: String): KClassDecl {
        val index = ClasspathIndex.of([fixtureJar, kotlinStdlibJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(NES(internalName)) as ResolvedClassifier.KotlinAuthored
        return extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()
    }

    @Test
    fun `StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false -- generality`() {
        val decl = extract("kettle/staticonly/StaticOnlyObject")
        val greet = decl.functions.single { it.name == NES("greet") }
        val answer = decl.functions.single { it.name == NES("answer") }

        greet.shouldNotHaveDispatchableTwin()
        answer.shouldNotHaveDispatchableTwin()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME object -- per-member granularity`() {
        val decl = extract("kettle/staticonly/MixedStaticAndInstanceObject")
        val staticOnly = decl.functions.single { it.name == NES("staticOnly") }
        val ordinary = decl.functions.single { it.name == NES("ordinary") }

        staticOnly.shouldNotHaveDispatchableTwin()
        ordinary.shouldHaveDispatchableTwin()
    }

    @Test
    fun `a companion's own JvmStatic fun member stays hasDispatchableTwin true -- stability control`() {
        val decl = extract("kettle/staticonly/CompanionJvmStaticHost\$Companion")
        val create = decl.functions.single { it.name == NES("create") }

        withClue(
            "expected a companion's own @JvmStatic member to keep hasDispatchableTwin == true " +
                "(a real instance twin always exists on the companion's own class file); decl.functions=${decl.functions}",
        ) {
            create.shouldHaveDispatchableTwin()
        }
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a companion's own JvmName-renamed function keeps hasDispatchableTwin true -- real compiled name must be checked`() {
        val decl = extract("kettle/staticonly/JvmNameDivergentCompanionHost\$Companion")
        val apiName = decl.functions.single { it.name == NES("apiName") }

        apiName.jvmMethodName shouldBe NES("realCompiledName")
        withClue(
            "expected apiName to keep hasDispatchableTwin == true -- the real compiled method is named " +
                "\"realCompiledName\" (an @JvmName divergence), and a real instance twin exists under that " +
                "name on the companion's own class file; decl.functions=${decl.functions}",
        ) {
            apiName.shouldHaveDispatchableTwin()
        }
    }
}
