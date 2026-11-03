package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import dev.kettle.util.Name

/**
 * Regression fixture generalizing koin-core's `KoinJavaComponent` static-only-object runtime-backing bug
 * beyond that one real library: a plain object whose every member is `@JvmStatic` (zero instance twin at
 * any arity), a sibling proving the fix is member-level not object-level, and a companion stability
 * control proving a companion's own `@JvmStatic` member is unaffected either way.
 */
class StaticOnlyObjectExtractionTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.staticOnlyObjectFixture.jar")
            ?: error(
                "system property kettle.staticOnlyObjectFixture.jar is not set -- see " +
                    "kettle-metadata-frontend/build.gradle.kts",
            ),
    )

    private fun extract(internalName: String): KClassDecl {
        val index = ClasspathIndex.of([fixtureJar, kotlinStdlibJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(Name(internalName)) as ResolvedClassifier.KotlinAuthored
        return requireNotNull(extractor.extractClass(resolved.classFile, resolved.kmClass))
    }

    @Test
    fun `StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false -- generality`() {
        val decl = extract("kettle/staticonly/StaticOnlyObject")
        val greet = decl.functions.single { it.name == Name("greet") }
        val answer = decl.functions.single { it.name == Name("answer") }

        assertFalse(
            greet.hasDispatchableTwin,
            "expected greet to extract with hasDispatchableTwin == false (static-only); decl.functions=${decl.functions}",
        )
        assertFalse(
            answer.hasDispatchableTwin,
            "expected answer to extract with hasDispatchableTwin == false (static-only); decl.functions=${decl.functions}",
        )
    }

    @Test
    fun `MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME object -- per-member granularity`() {
        val decl = extract("kettle/staticonly/MixedStaticAndInstanceObject")
        val staticOnly = decl.functions.single { it.name == Name("staticOnly") }
        val ordinary = decl.functions.single { it.name == Name("ordinary") }

        assertFalse(
            staticOnly.hasDispatchableTwin,
            "expected staticOnly to extract with hasDispatchableTwin == false; decl.functions=${decl.functions}",
        )
        assertTrue(
            ordinary.hasDispatchableTwin,
            "expected ordinary to stay hasDispatchableTwin == true -- per-member granularity, not an object-level flag",
        )
    }

    @Test
    fun `a companion's own JvmStatic fun member stays hasDispatchableTwin true -- stability control`() {
        val decl = extract("kettle/staticonly/CompanionJvmStaticHost\$Companion")
        val create = decl.functions.single { it.name == Name("create") }

        assertTrue(
            create.hasDispatchableTwin,
            "expected a companion's own @JvmStatic member to keep hasDispatchableTwin == true " +
                "(a real instance twin always exists on the companion's own class file); decl.functions=${decl.functions}",
        )
    }

    @Test
    fun `a companion's own JvmName-renamed function keeps hasDispatchableTwin true -- real compiled name must be checked`() {
        val decl = extract("kettle/staticonly/JvmNameDivergentCompanionHost\$Companion")
        val apiName = decl.functions.single { it.name == Name("apiName") }

        assertTrue(
            apiName.jvmMethodName == Name("realCompiledName"),
            "expected apiName's jvmMethodName to already be populated as \"realCompiledName\"; was ${apiName.jvmMethodName}",
        )
        assertTrue(
            apiName.hasDispatchableTwin,
            "expected apiName to keep hasDispatchableTwin == true -- the real compiled method is named " +
                "\"realCompiledName\" (an @JvmName divergence), and a real instance twin exists under that " +
                "name on the companion's own class file; decl.functions=${decl.functions}",
        )
    }
}
