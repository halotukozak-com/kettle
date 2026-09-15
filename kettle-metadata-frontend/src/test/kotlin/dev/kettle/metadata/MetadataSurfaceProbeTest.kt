package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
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
 * **MEASUREMENT ONLY — carries no requirement ID.**
 *
 * Answers Audit 1's ("`KotlinDecls.kt` field-by-field walk") "measure first" probe list against the REAL
 * toy jar (`kettle-testkit`'s `toyFixture` source set: `Pair2`, `Color`, `Name`, `Out<out T>`,
 * `describe(...)`). Every assertion here prints the concrete observed value so `19-SPIKE-VERDICT.md`
 * (19-04) can transcribe it directly into Audit 1's table without re-measuring.
 */
class MetadataSurfaceProbeTest {
    private fun readClass(entry: String): KotlinClassMetadata.Class =
        classNodeOf(classBytesFromJar(PINNED_TOY_JAR, entry)).readMetadataLenient() as KotlinClassMetadata.Class

    private fun readFileFacade(entry: String): KotlinClassMetadata.FileFacade =
        classNodeOf(classBytesFromJar(PINNED_TOY_JAR, entry)).readMetadataLenient() as KotlinClassMetadata.FileFacade

    @Test
    fun `data class synthesized members in KmClass functions`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        assertTrue(pair2.isData, "expected kettle.sample.Pair2 to be a data class")

        val functionNames = pair2.functions.map { it.name }
        // OBSERVED (2026-09-04, kotlin-metadata-jvm 2.4.0): ALL SIX synthesized data-class members are
        // present in KmClass.functions — copy, both componentN accessors, AND equals/hashCode/toString.
        // This decides KFunctionDecl.isSynthesizedDataClassMember: on the metadata path it is a pure NAME
        // filter (no IR-style "was this member compiler-synthesized" flag needed or available).
        val expectedSynthesized = setOf("copy", "component1", "component2", "equals", "hashCode", "toString")
        assertEquals(
            expectedSynthesized,
            functionNames.toSet(),
            "OBSERVED functions on data class Pair2(a: Int, b: String): $functionNames — expected exactly the six synthesized members",
        )
    }

    @Test
    fun `constructor value parameters carry names and declaresDefaultValue`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val ctor = pair2.constructors.single()
        val params = ctor.valueParameters
        assertEquals(listOf("a", "b"), params.map { it.name }, "OBSERVED primary-constructor parameter names for Pair2")
        assertTrue(
            params.none { it.declaresDefaultValue },
            "OBSERVED: expected no primary-constructor parameter of Pair2 to declare a default value, got " +
                params.map { it.name to it.declaresDefaultValue },
        )
    }

    @Test
    fun `nullability is first-class and per-position`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val describe = probesKt.functions.single { it.name == "describe" }
        val (nameParam, nParam) = describe.valueParameters

        assertEquals("name", nameParam.name)
        assertEquals("n", nParam.name)
        assertFalse(
            nameParam.type.isNullable,
            "OBSERVED: describe's first value parameter (name: Name) must be non-nullable, isNullable=${nameParam.type.isNullable}",
        )
        assertTrue(
            nParam.type.isNullable,
            "OBSERVED: describe's second value parameter (n: Int?) must be nullable, isNullable=${nParam.type.isNullable}",
        )
    }

    @Test
    fun `declaration-site variance is carried verbatim`() {
        val out = readClass("kettle/sample/Out.class").kmClass
        val typeParam = out.typeParameters.single()
        assertEquals("T", typeParam.name)
        assertEquals(
            kotlin.metadata.KmVariance.OUT,
            typeParam.variance,
            "OBSERVED: kettle.sample.Out<out T>'s single type parameter's variance=${typeParam.variance}, expected OUT",
        )
    }

    @Test
    fun `a typealias is carried natively and its expansion is observable`() {
        val probesKt = readFileFacade("kettle/sample/ProbesKt.class").kmPackage
        val alias = probesKt.typeAliases.single { it.name == "Name" }

        // OBSERVED: Name's underlyingType AND expandedType both classify as kotlin/String — Name is a
        // direct (non-chained) alias, so there is nothing further to expand.
        assertEquals(
            KmClassifier.Class("kotlin/String"),
            alias.underlyingType.classifier,
            "OBSERVED underlyingType.classifier for typealias Name = String",
        )
        assertEquals(
            KmClassifier.Class("kotlin/String"),
            alias.expandedType.classifier,
            "OBSERVED expandedType.classifier for typealias Name = String",
        )

        // OBSERVED: a USE of the alias (describe's first parameter, declared as `name: Name`) reports its
        // classifier as the FULLY EXPANDED kotlin/String — Fir2Ir-style expansion happens in metadata too —
        // while the alias reference survives ONLY in KmType.abbreviatedType.
        val nameParam = probesKt.functions
            .single { it.name == "describe" }
            .valueParameters
            .first()
        assertEquals(
            KmClassifier.Class("kotlin/String"),
            nameParam.type.classifier,
            "OBSERVED: describe's 'name' parameter classifier (should be the fully-expanded kotlin/String)",
        )
        val abbreviated = nameParam.type.abbreviatedType
        assertNotNull(
            abbreviated,
            "OBSERVED: expected describe's 'name' parameter to carry a non-null abbreviatedType (the alias reference)",
        )
        assertEquals(
            KmClassifier.TypeAlias("kettle/sample/Name"),
            abbreviated!!.classifier,
            "OBSERVED abbreviatedType.classifier for a USE of typealias Name",
        )
    }

    @Test
    fun `enum entries are listed and a bodied entry's distinguishability is recorded`() {
        val color = readClass("kettle/sample/Color.class").kmClass
        val entryNames = color.kmEnumEntries.map { it.name }
        assertEquals(listOf("RED", "GREEN"), entryNames, "OBSERVED enum entries for kettle.sample.Color")

        // OBSERVED: nothing in the @Metadata-level KmClass distinguishes GREEN (which overrides label() in
        // an anonymous body) from RED — KmClass.nestedClasses is EMPTY and KmClass.functions carries only
        // the base declared `label`, never a per-entry override. This pins KEnumEntry.hasBodyOverride as
        // needing the ASM nested-class fallback (KotlinDecls.kt's own documented needs-fallback verdict).
        assertTrue(
            color.nestedClasses.isEmpty(),
            "OBSERVED: expected KmClass.nestedClasses to be EMPTY for Color (metadata carries no per-entry " +
                "body marker), got ${color.nestedClasses}",
        )
        assertEquals(
            listOf("label"),
            color.functions.map { it.name },
            "OBSERVED: expected only the base declared function 'label' in KmClass.functions, got ${
                color.functions.map {
                    it.name
                }
            }",
        )

        // The ASM fallback: real bytecode's InnerClasses attribute DOES list the bodied entry's anonymous
        // subclass, `Color$GREEN` — this is the mechanical signal Phase 20 must use instead.
        val colorNode = classNodeOf(classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Color.class"))
        val innerClassNames = colorNode.innerClasses.map { it.name }
        assertTrue(
            innerClassNames.contains("kettle/sample/Color\$GREEN"),
            "OBSERVED: expected the ASM InnerClasses attribute of Color.class to list kettle/sample/Color\$GREEN " +
                "(the bodied entry's anonymous subclass), got $innerClassNames — this is the needs-fallback mechanism",
        )
    }

    @Test
    fun `the JVM signature extension gives the real erased descriptor for free`() {
        val pair2 = readClass("kettle/sample/Pair2.class").kmClass
        val component1 = pair2.functions.single { it.name == "component1" }
        val copy = pair2.functions.single { it.name == "copy" }

        assertNotNull(component1.signature, "OBSERVED: expected a non-null JVM signature for Pair2.component1")
        assertEquals(
            "component1()I",
            component1.signature.toString(),
            "OBSERVED erased descriptor for Pair2.component1",
        )
        assertNotNull(copy.signature, "OBSERVED: expected a non-null JVM signature for Pair2.copy")
        assertEquals(
            "copy(ILjava/lang/String;)Lkettle/sample/Pair2;",
            copy.signature.toString(),
            "OBSERVED erased descriptor for Pair2.copy",
        )

        val propertyA = pair2.properties.single { it.name == "a" }
        assertNotNull(propertyA.fieldSignature, "OBSERVED: expected a non-null fieldSignature for Pair2.a")
        assertNotNull(propertyA.getterSignature, "OBSERVED: expected a non-null getterSignature for Pair2.a")
        println(
            "OBSERVED Pair2.a fieldSignature=${propertyA.fieldSignature} getterSignature=${propertyA.getterSignature}",
        )
    }
}
