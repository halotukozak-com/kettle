package dev.kettle.metadata

import dev.kettle.util.classBytesFromJar
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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
        withClue("expected kettle.sample.Pair2 to be a data class") { pair2.isData.shouldBeTrue() }

        val functionNames = pair2.functions.map { it.name }
        // OBSERVED (2026-09-04, kotlin-metadata-jvm 2.4.0): ALL SIX synthesized data-class members are
        // present in KmClass.functions — copy, both componentN accessors, AND equals/hashCode/toString.
        // This decides KFunctionDecl.isSynthesizedDataClassMember: on the metadata path it is a pure NAME
        // filter (no IR-style "was this member compiler-synthesized" flag needed or available).
        val expectedSynthesized = setOf("copy", "component1", "component2", "equals", "hashCode", "toString")
        withClue(
            "OBSERVED functions on data class Pair2(a: Int, b: String): $functionNames — expected exactly the six synthesized members",
        ) {
            functionNames.toSet() shouldBe expectedSynthesized
        }
    }

    @Test
    fun `constructor value parameters carry names and declaresDefaultValue`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val ctor = pair2.constructors.single()
        val params = ctor.valueParameters
        withClue("OBSERVED primary-constructor parameter names for Pair2") {
            params.map { it.name } shouldBe listOf("a", "b")
        }
        withClue("OBSERVED: expected no primary-constructor parameter of Pair2 to declare a default value") {
            params.filter { it.declaresDefaultValue }.shouldBeEmpty()
        }
    }

    @Test
    fun `nullability is first-class and per-position`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val describe = probesKt.functions.single { it.name == "describe" }
        val (nameParam, nParam) = describe.valueParameters

        nameParam.name shouldBe "name"
        nParam.name shouldBe "n"
        withClue("OBSERVED: describe's first value parameter (name: Name) must be non-nullable") {
            nameParam.type.isNullable.shouldBeFalse()
        }
        withClue("OBSERVED: describe's second value parameter (n: Int?) must be nullable") {
            nParam.type.isNullable.shouldBeTrue()
        }
    }

    @Test
    fun `declaration-site variance is carried verbatim`() {
        val out = readClass("kettle/sample/Out.class").kmClass
        val typeParam = out.typeParameters.single()
        typeParam.name shouldBe "T"
        withClue(
            "OBSERVED: kettle.sample.Out<out T>'s single type parameter's variance=${typeParam.variance}, expected OUT",
        ) {
            typeParam.variance shouldBe kotlin.metadata.KmVariance.OUT
        }
    }

    @Test
    fun `a typealias is carried natively and its expansion is observable`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val alias = probesKt.typeAliases.single { it.name == "Name" }

        // OBSERVED: Name's underlyingType AND expandedType both classify as kotlin/String — Name is a
        // direct (non-chained) alias, so there is nothing further to expand.
        withClue("OBSERVED underlyingType.classifier for typealias Name = String") {
            alias.underlyingType.classifier shouldBe KmClassifier.Class("kotlin/String")
        }
        withClue("OBSERVED expandedType.classifier for typealias Name = String") {
            alias.expandedType.classifier shouldBe KmClassifier.Class("kotlin/String")
        }

        // OBSERVED: a USE of the alias (describe's first parameter, declared as `name: Name`) reports its
        // classifier as the FULLY EXPANDED kotlin/String — Fir2Ir-style expansion happens in metadata too —
        // while the alias reference survives ONLY in KmType.abbreviatedType.
        val nameParam = probesKt.functions
            .single { it.name == "describe" }
            .valueParameters
            .first()
        withClue("OBSERVED: describe's 'name' parameter classifier (should be the fully-expanded kotlin/String)") {
            nameParam.type.classifier shouldBe KmClassifier.Class("kotlin/String")
        }
        val abbreviated = withClue(
            "OBSERVED: expected describe's 'name' parameter to carry a non-null abbreviatedType (the alias reference)",
        ) {
            nameParam.type.abbreviatedType.shouldNotBeNull()
        }
        withClue("OBSERVED abbreviatedType.classifier for a USE of typealias Name") {
            abbreviated.classifier shouldBe KmClassifier.TypeAlias("kettle/sample/Name")
        }
    }

    @Test
    fun `enum entries are listed and a bodied entry's distinguishability is recorded`() {
        val color = readClass("kettle/sample/Color.class").kmClass
        val entryNames = color.kmEnumEntries.map { it.name }
        withClue("OBSERVED enum entries for kettle.sample.Color") { entryNames shouldBe listOf("RED", "GREEN") }

        // OBSERVED: nothing in the @Metadata-level KmClass distinguishes GREEN (which overrides label() in
        // an anonymous body) from RED — KmClass.nestedClasses is EMPTY and KmClass.functions carries only
        // the base declared `label`, never a per-entry override. This pins KEnumEntry.hasBodyOverride as
        // needing the ASM nested-class fallback (KotlinDecls.kt's own documented needs-fallback verdict).
        withClue(
            "OBSERVED: expected KmClass.nestedClasses to be EMPTY for Color (metadata carries no per-entry " +
                "body marker)",
        ) {
            color.nestedClasses.shouldBeEmpty()
        }
        withClue(
            "OBSERVED: expected only the base declared function 'label' in KmClass.functions, got ${
                color.functions.map {
                    it.name
                }
            }",
        ) {
            color.functions.map { it.name } shouldBe listOf("label")
        }

        // The ASM fallback: real bytecode's InnerClasses attribute DOES list the bodied entry's anonymous
        // subclass, `Color$GREEN` — this is the mechanical signal to use instead.
        val colorNode = classNodeOf(classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Color.class"))
        val innerClassNames = colorNode.innerClasses.map { it.name }
        withClue(
            $$"OBSERVED: expected the ASM InnerClasses attribute of Color.class to list kettle/sample/Color$GREEN " +
                "(the bodied entry's anonymous subclass) — this is the needs-fallback mechanism",
        ) {
            innerClassNames shouldContain $$"kettle/sample/Color$GREEN"
        }
    }

    @Test
    fun `the JVM signature extension gives the real erased descriptor for free`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val component1 = pair2.functions.single { it.name == "component1" }
        val copy = pair2.functions.single { it.name == "copy" }

        withClue("OBSERVED: expected a non-null JVM signature for Pair2.component1") {
            component1.signature.shouldNotBeNull()
        }
        withClue("OBSERVED erased descriptor for Pair2.component1") {
            component1.signature.toString() shouldBe "component1()I"
        }
        withClue("OBSERVED: expected a non-null JVM signature for Pair2.copy") { copy.signature.shouldNotBeNull() }
        withClue("OBSERVED erased descriptor for Pair2.copy") {
            copy.signature.toString() shouldBe "copy(ILjava/lang/String;)Lkettle/sample/Pair2;"
        }

        val propertyA = pair2.properties.single { it.name == "a" }
        withClue("OBSERVED: expected a non-null fieldSignature for Pair2.a") {
            propertyA.fieldSignature.shouldNotBeNull()
        }
        withClue("OBSERVED: expected a non-null getterSignature for Pair2.a") {
            propertyA.getterSignature.shouldNotBeNull()
        }
        println(
            "OBSERVED Pair2.a fieldSignature=${propertyA.fieldSignature} getterSignature=${propertyA.getterSignature}",
        )
    }
}
