package halotukozak.kettle.metadata

import halotukozak.kettle.util.classBytesFromJar
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.declaresDefaultValue
import kotlin.metadata.isData
import kotlin.metadata.isNullable
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.fieldSignature
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.signature

/**
 * **MEASUREMENT ONLY.**
 *
 * Walks `KotlinDecls.kt` field-by-field against the REAL toy jar (`kettle-testkit`'s `toyFixture` source
 * set: `Pair2`, `Color`, `Name`, `Out<out T>`, `describe(...)`). Every assertion here prints the concrete
 * observed value so it can be transcribed directly into decision tables without re-measuring.
 */
class MetadataSurfaceProbeTest {
    private fun readClass(entry: String): KotlinClassMetadata.Class =
        classNodeOf(classBytesFromJar(PINNED_TOY_JAR, entry)).readMetadataLenient() as KotlinClassMetadata.Class

    private fun readFileFacade(entry: String): KotlinClassMetadata.FileFacade =
        classNodeOf(classBytesFromJar(PINNED_TOY_JAR, entry)).readMetadataLenient() as KotlinClassMetadata.FileFacade

    @Test
    fun `data class synthesized members in KmClass functions`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        pair2.isData.shouldBeTrue()

        val functionNames = pair2.functions.map { it.name }
        // OBSERVED (2026-09-04, kotlin-metadata-jvm 2.4.0): ALL SIX synthesized data-class members are
        // present in KmClass.functions — copy, both componentN accessors, AND equals/hashCode/toString.
        // This decides KFunctionDecl.isSynthesizedDataClassMember: on the metadata path it is a pure NAME
        // filter (no IR-style "was this member compiler-synthesized" flag needed or available).
        val expectedSynthesized = setOf("copy", "component1", "component2", "equals", "hashCode", "toString")
        functionNames.toSet() shouldEqual expectedSynthesized
    }

    @Test
    fun `constructor value parameters carry names and declaresDefaultValue`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val ctor = pair2.constructors.single()
        val params = ctor.valueParameters
        params.map { it.name } shouldEqual listOf("a", "b")
        params.filter { it.declaresDefaultValue }.shouldBeEmpty()
    }

    @Test
    fun `nullability is first-class and per-position`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val describe = probesKt.functions.single { it.name == "describe" }
        val (nameParam, nParam) = describe.valueParameters

        nameParam.name shouldEqual "name"
        nParam.name shouldEqual "n"
        nameParam.type.isNullable.shouldBeFalse()
        nParam.type.isNullable.shouldBeTrue()
    }

    @Test
    fun `declaration-site variance is carried verbatim`() {
        val out = readClass("kettle/sample/Out.class").kmClass
        val typeParam = out.typeParameters.single()
        typeParam.name shouldEqual "T"
        typeParam.variance shouldEqual kotlin.metadata.KmVariance.OUT
    }

    @Test
    fun `a typealias is carried natively and its expansion is observable`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val alias = probesKt.typeAliases.single { it.name == "Name" }

        // OBSERVED: Name's underlyingType AND expandedType both classify as kotlin/String — Name is a
        // direct (non-chained) alias, so there is nothing further to expand.
        alias.underlyingType.classifier shouldEqual KmClassifier.Class("kotlin/String")
        alias.expandedType.classifier shouldEqual KmClassifier.Class("kotlin/String")

        // OBSERVED: a USE of the alias (describe's first parameter, declared as `name: Name`) reports its
        // classifier as the FULLY EXPANDED kotlin/String — Fir2Ir-style expansion happens in metadata too —
        // while the alias reference survives ONLY in KmType.abbreviatedType.
        val nameParam = probesKt.functions
            .single { it.name == "describe" }
            .valueParameters
            .first()
        nameParam.type.classifier shouldEqual KmClassifier.Class("kotlin/String")
        val abbreviated = nameParam.type.abbreviatedType.shouldNotBeNull()
        abbreviated.classifier shouldEqual KmClassifier.TypeAlias("kettle/sample/Name")
    }

    @Test
    fun `enum entries are listed and a bodied entry's distinguishability is recorded`() {
        val color = readClass("kettle/sample/Color.class").kmClass
        val entryNames = color.kmEnumEntries.map { it.name }
        entryNames shouldEqual listOf("RED", "GREEN")

        // OBSERVED: nothing in the @Metadata-level KmClass distinguishes GREEN (which overrides label() in
        // an anonymous body) from RED — KmClass.nestedClasses is EMPTY and KmClass.functions carries only
        // the base declared `label`, never a per-entry override. This pins KEnumEntry.hasBodyOverride as
        // needing the ASM nested-class fallback (KotlinDecls.kt's own documented needs-fallback verdict).
        color.nestedClasses.shouldBeEmpty()
        color.functions.map { it.name } shouldEqual listOf("label")

        // The ASM fallback: real bytecode's InnerClasses attribute DOES list the bodied entry's anonymous
        // subclass, `Color$GREEN` — this is the mechanical signal to use instead.
        val colorNode = classNodeOf(classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Color.class"))
        val innerClassNames = colorNode.innerClasses.map { it.name }
        innerClassNames shouldContain $$"kettle/sample/Color$GREEN"
    }

    @Test
    fun `the JVM signature extension gives the real erased descriptor for free`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val component1 = pair2.functions.single { it.name == "component1" }
        val copy = pair2.functions.single { it.name == "copy" }

        component1.signature.shouldNotBeNull()
        component1.signature.toString() shouldEqual "component1()I"
        copy.signature.shouldNotBeNull()
        copy.signature.toString() shouldEqual "copy(ILjava/lang/String;)Lkettle/sample/Pair2;"

        val propertyA = pair2.properties.single { it.name == "a" }
        propertyA.fieldSignature.shouldNotBeNull()
        propertyA.getterSignature.shouldNotBeNull()
        println(
            "OBSERVED Pair2.a fieldSignature=${propertyA.fieldSignature} getterSignature=${propertyA.getterSignature}",
        )
    }
}
