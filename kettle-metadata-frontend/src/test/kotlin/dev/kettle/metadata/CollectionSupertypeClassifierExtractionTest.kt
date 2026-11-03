package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * Regression fixture generalizing the unresolved-`kotlin.collections.*`-supertype-classifier bug beyond
 * kotlinx-collections-immutable's own exercised MutableList/Collection/Map classifiers: a bare interface
 * extending List<E>/Set<E> with zero local redeclaration, plus a negative control proving an explicitly
 * declared member on the same shape stays a single, correctly-overriding property, unaffected either way.
 */
class CollectionSupertypeClassifierExtractionTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.collectionSupertypeFixture.jar")
            ?: error(
                "system property kettle.collectionSupertypeFixture.jar is not set -- see " +
                    "kettle-metadata-frontend/build.gradle.kts",
            ),
    )

    private fun extract(internalName: String): Pair<KClassDecl, MetadataDiagnostics> {
        val index = ClasspathIndex.of([fixtureJar, kotlinStdlibJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(Name(internalName)) as ResolvedClassifier.KotlinAuthored
        val decl = requireNotNull(extractor.extractClass(resolved.classFile, resolved.kmClass))
        return decl to diagnostics
    }

    @Test
    fun `BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/BareListSupertype")

        assertEquals(
            listOf(
                KTypeRef(
                    packageName = Name("kotlin.collections"),
                    simpleName = Name("List"),
                    isInterface = true,
                    typeArguments = listOf(KTypeRef.typeParameter(Name("E"))),
                ),
            ),
            decl.superInterfaces,
        )
        assertTrue(
            diagnostics.all.none { it.reason == "unresolved supertype classifier on the classpath" },
            "expected zero unresolved-supertype-classifier diagnostics, got: ${diagnostics.all}",
        )
    }

    @Test
    fun `BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/BareSetSupertype")

        assertEquals(
            listOf(
                KTypeRef(
                    packageName = Name("kotlin.collections"),
                    simpleName = Name("Set"),
                    isInterface = true,
                    typeArguments = [KTypeRef.typeParameter(Name("E"))],
                ),
            ),
            decl.superInterfaces,
        )
        assertTrue(
            diagnostics.all.none { it.reason == "unresolved supertype classifier on the classpath" },
            "expected zero unresolved-supertype-classifier diagnostics, got: ${diagnostics.all}",
        )
    }

    @Test
    fun `ExplicitOverrideOnBareListSupertype's explicitly declared size stays a single, correctly-overriding property -- stability control`() {
        val (decl, _) = extract("kettle/collectionsupertype/ExplicitOverrideOnBareListSupertype")

        val sizeProperties = decl.properties.filter { it.name.toString() == "size" }
        assertEquals(
            1,
            sizeProperties.size,
            "expected exactly one 'size' property, got: ${decl.properties.map { it.name }}",
        )
        assertTrue(
            sizeProperties.single().isOverride,
            "expected the explicitly declared 'size' to be flagged as an override",
        )
    }
}
