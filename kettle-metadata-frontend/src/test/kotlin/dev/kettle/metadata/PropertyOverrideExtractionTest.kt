package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.util.NES
import dev.kettle.util.asInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * `KPropertyDecl.isOverride` off a plain jar, where `@Metadata` has no override flag: a fresh abstract
 * property must read `false` (the emitter bridges its name), while an inherited, still-abstract one must
 * read `true` (it keeps its `@targetName` and gets no bridge). The `true` side is what keeps a re-declared
 * `abstract override val size` off the bridge path that collided with `AbstractCollection`'s final
 * `size()` with an `IncompatibleClassChangeError`. Only abstract properties get the flag from this
 * detection; a concrete one keeps `false` on the jar path.
 */
class PropertyOverrideExtractionTest {
    private val overrideFixtureJar: Path = Path.of(
        System.getProperty("kettle.overrideFixture.jar") ?: error(
            "system property kettle.overrideFixture.jar is not set -- see kettle-metadata-frontend/build.gradle.kts",
        ),
    )

    private fun extract(internalName: String, classpath: List<Path>): KClassDecl {
        val index = ClasspathIndex.of(classpath)
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(NES(internalName)) as ResolvedClassifier.KotlinAuthored
        return requireNotNull(extractor.extractClass(resolved.classFile, resolved.kmClass))
    }

    private fun overrideFlags(internalName: String, classpath: List<Path> = [overrideFixtureJar, kotlinStdlibJar]) =
        extract(internalName, classpath).properties.associate { it.name.toString() to it.isOverride }

    @Test
    fun `fresh abstract and concrete properties of a root class are not overrides`() {
        assertEquals(mapOf("label" to false, "note" to false), overrideFlags("kettle/overridefixture/FreshRoot"))
    }

    @Test
    fun `an inherited still-abstract property is an override, a fresh sibling is not`() {
        assertEquals(
            mapOf("label" to true, "extra" to false, "note" to false),
            overrideFlags("kettle/overridefixture/StillAbstract"),
        )
    }

    @Test
    fun `a concrete override is detected but only an abstract property's flag is set from it`() {
        val classpath = listOf(overrideFixtureJar, kotlinStdlibJar)
        val index = ClasspathIndex.of(classpath)
        val km = (
            index.resolve(
                NES("kettle/overridefixture/StillAbstract"),
            ) as ResolvedClassifier.KotlinAuthored
        ).kmClass
        assertEquals(true, InheritedPropertyNames.of(km, index).overrides("note", "getNote"))
        assertEquals(
            false,
            extract("kettle/overridefixture/StillAbstract", classpath)
                .properties
                .single { it.name.toString() == "note" }
                .isOverride,
        )
    }

    @Test
    fun `an abstract property re-declaring an interface member is an override`() {
        assertEquals(mapOf("tagLine" to true), overrideFlags("kettle/overridefixture/FromInterface"))
    }

    @Test
    fun `abstract override val size over the stdlib AbstractList is an override`() {
        assertEquals(mapOf("size" to true, "own" to false), overrideFlags("kettle/overridefixture/SizedList"))
    }

    @Test
    fun `the real stdlib AbstractList size is an override`() {
        val size = extract("kotlin/collections/AbstractList", listOf(kotlinStdlibJar)).properties.single {
            it.name.toString() == "size"
        }
        assertEquals(true to true, size.isAbstract to size.isOverride)
    }

    @Test
    fun `a property overriding a Java supertype's accessor is an override`() {
        assertEquals(mapOf("size" to true), overrideFlags("kettle/overridefixture/SizedJavaCollection"))
        assertEquals(mapOf("entries" to true), overrideFlags("kettle/overridefixture/EntriesMap"))
    }

    @Test
    fun `an unreadable supertype leaves the answer unknown and an abstract property counts as an override`() {
        val withoutStdlib = [overrideFixtureJar]
        val km =
            ClasspathIndex
                .of(withoutStdlib)
                .resolve(NES("kettle/overridefixture/SizedList"))
                .asInstanceOf<ResolvedClassifier.KotlinAuthored>()
                ?.kmClass
        val inherited = InheritedPropertyNames.of(requireNotNull(km), ClasspathIndex.of(withoutStdlib))
        assertNull(inherited.overrides("size", "getSize"))
        assertNull(inherited.overrides("own", "getOwn"))

        assertEquals(
            mapOf("size" to true, "own" to false),
            overrideFlags("kettle/overridefixture/SizedList", withoutStdlib),
        )
    }
}
