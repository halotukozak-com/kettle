package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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
        withClue(
            "system property kettle.collectionSupertypeFixture.jar is not set -- see " +
                "kettle-metadata-frontend/build.gradle.kts",
        ) {
            System.getProperty("kettle.collectionSupertypeFixture.jar").shouldNotBeNull()
        },
    )

    private fun extract(internalName: String): Pair<KClassDecl, MetadataDiagnostics> {
        val index = ClasspathIndex.of([fixtureJar, kotlinStdlibJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(JvmInternalName(internalName)) as ResolvedClassifier.KotlinAuthored
        val decl = extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()
        return decl to diagnostics
    }

    @Test
    fun `BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/BareListSupertype")

        decl.superInterfaces shouldEqual
            listOf(
                KTypeRef(
                    packageName = NES("kotlin.collections"),
                    simpleName = NES("List"),
                    isInterface = true,
                    typeArguments = listOf(KTypeRef.typeParameter(NES("E"))),
                ),
            )
        diagnostics.all.filter { it.reason == "unresolved supertype classifier on the classpath" }.shouldBeEmpty()
    }

    @Test
    fun `BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/BareSetSupertype")

        decl.superInterfaces shouldEqual
            listOf(
                KTypeRef(
                    packageName = NES("kotlin.collections"),
                    simpleName = NES("Set"),
                    isInterface = true,
                    typeArguments = [KTypeRef.typeParameter(NES("E"))],
                ),
            )
        diagnostics.all.filter { it.reason == "unresolved supertype classifier on the classpath" }.shouldBeEmpty()
    }

    @Test
    fun `ExplicitOverrideOnBareListSupertype's explicitly declared size stays a single, correctly-overriding property -- stability control`() {
        val (decl, _) = extract("kettle/collectionsupertype/ExplicitOverrideOnBareListSupertype")

        val sizeProperties = decl.properties.filter { it.name.toString() == "size" }
        sizeProperties shouldHaveSize 1
        sizeProperties.single().isOverride.shouldBeTrue()
    }

    @Test
    fun `ThrowableSubclass keeps kotlin Throwable as its superclass with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/ThrowableSubclass")

        decl.superClass.shouldNotBeNull().let {
            it.packageName shouldEqual NES("kotlin")
            it.simpleName shouldEqual NES("Throwable")
        }
        diagnostics.all.filter { it.reason == "unresolved supertype classifier on the classpath" }.shouldBeEmpty()
    }

    @Test
    fun `FunctionSubclass keeps kotlin Function1 as a superInterface with zero unresolved-classifier diagnostic`() {
        val (decl, diagnostics) = extract("kettle/collectionsupertype/FunctionSubclass")

        decl.superInterfaces.map { it.simpleName } shouldEqual listOf(NES("Function1"))
        diagnostics.all.filter { it.reason == "unresolved supertype classifier on the classpath" }.shouldBeEmpty()
    }
}
