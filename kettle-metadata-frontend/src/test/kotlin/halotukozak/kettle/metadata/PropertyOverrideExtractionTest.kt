package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * `KPropertyDecl.isOverride` off a plain jar, where `@Metadata` has no override flag: a fresh abstract
 * property must read `false` (the emitter bridges its name), while an inherited, still-abstract one must
 * read `true` (it keeps its `@targetName` and gets no bridge). The `true` side is what keeps a re-declared
 * `abstract override val size` off the bridge path that collided with `AbstractCollection`'s final
 * `size()` with an `IncompatibleClassChangeError`. A concrete property gets the flag too when its
 * type is a plain reference type; a primitive, `Nothing` or value-class one keeps `false` and its alias.
 */
class PropertyOverrideExtractionTest {
    private val overrideFixtureJar: Path = Path.of(
        withClue(
            "system property kettle.overrideFixture.jar is not set -- see kettle-metadata-frontend/build.gradle.kts",
        ) {
            System.getProperty("kettle.overrideFixture.jar").shouldNotBeNull()
        },
    )

    private fun extract(internalName: String, classpath: List<Path>): KClassDecl {
        val index = ClasspathIndex.of(classpath)
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val resolved = index.resolve(JvmInternalName(internalName)) as ResolvedClassifier.KotlinAuthored
        return extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()
    }

    private fun overrideFlags(internalName: String, classpath: List<Path> = [overrideFixtureJar, kotlinStdlibJar]) =
        extract(internalName, classpath).properties.associate { it.name.toString() to it.isOverride }

    @Test
    fun `fresh abstract and concrete properties of a root class are not overrides`() {
        overrideFlags("kettle/overridefixture/FreshRoot") shouldEqual mapOf("label" to false, "note" to false)
    }

    @Test
    fun `an inherited still-abstract property is an override, a fresh sibling is not`() {
        overrideFlags("kettle/overridefixture/StillAbstract") shouldEqual
            mapOf("label" to true, "extra" to false, "note" to true)
    }

    @Test
    fun `a concrete reference-typed override is detected and flagged, a primitive one is detected but not flagged`() {
        val classpath = listOf(overrideFixtureJar, kotlinStdlibJar)
        val index = ClasspathIndex.of(classpath)
        val km =
            (
                index.resolve(
                    JvmInternalName("kettle/overridefixture/StillAbstract"),
                ) as ResolvedClassifier.KotlinAuthored
            ).kmClass
        InheritedPropertyNames.of(km, index).overrides(NES("note"), NES("getNote")).shouldBeTrue()
        extract(
            "kettle/overridefixture/StillAbstract",
            classpath,
        ).properties.single { it.name == NES("note") }.isOverride.shouldBeTrue()

        val primitive = "kettle/overridefixture/PrimitiveOverride"
        val primitiveClass = index.resolve(JvmInternalName(primitive)) as ResolvedClassifier.KotlinAuthored
        val primitiveKm = primitiveClass.kmClass
        InheritedPropertyNames.of(primitiveKm, index).overrides(NES("count"), NES("getCount")).shouldBeTrue()
        val count = extract(primitive, classpath).properties.single { it.name == NES("count") }
        count.isOverride.shouldBeFalse()
    }

    @Test
    fun `an abstract property re-declaring an interface member is an override`() {
        overrideFlags("kettle/overridefixture/FromInterface") shouldEqual mapOf("tagLine" to true)
    }

    @Test
    fun `abstract override val size over the stdlib AbstractList is an override`() {
        overrideFlags("kettle/overridefixture/SizedList") shouldEqual mapOf("size" to true, "own" to false)
    }

    @Test
    fun `the real stdlib AbstractList size is an override`() {
        val size = extract("kotlin/collections/AbstractList", listOf(kotlinStdlibJar)).properties.single {
            it.name == NES("size")
        }
        (size.isAbstract to size.isOverride) shouldEqual (true to true)
    }

    @Test
    fun `a property overriding a Java supertype's accessor is an override`() {
        overrideFlags("kettle/overridefixture/SizedJavaCollection") shouldEqual mapOf("size" to true)
        overrideFlags("kettle/overridefixture/EntriesMap") shouldEqual mapOf("entries" to true)
    }

    @Test
    fun `an unreadable supertype leaves the answer unknown and a reference-typed property counts as an override`() {
        val withoutStdlib = [overrideFixtureJar]
        val classifier = ClasspathIndex
            .of(withoutStdlib)
            .resolve(JvmInternalName("kettle/overridefixture/SizedList"))
            .shouldBeInstanceOf<ResolvedClassifier.KotlinAuthored>()
        val inherited = InheritedPropertyNames.of(classifier.kmClass, ClasspathIndex.of(withoutStdlib))
        inherited.overrides(NES("size"), NES("getSize")).shouldBeNull()
        inherited.overrides(NES("own"), NES("getOwn")).shouldBeNull()

        overrideFlags("kettle/overridefixture/SizedList", withoutStdlib) shouldEqual
            mapOf("size" to true, "own" to true)
    }
}
