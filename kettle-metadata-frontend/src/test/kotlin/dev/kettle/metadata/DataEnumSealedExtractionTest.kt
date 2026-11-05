package dev.kettle.metadata

import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmFunction
import kotlin.metadata.KmType
import kotlin.metadata.MemberKind
import kotlin.metadata.kind

/**
 * Proves `MetadataMemberExtractor`'s synthesized data-class member filter and
 * `MetadataClassExtractor`'s `KEnumEntry.hasBodyOverride` ASM `InnerClasses` fallback against the
 * real `dataEnumSealedFixture` jar (`kettle.dataenum.*`), driving the REAL
 * `MetadataModuleExtractor.extractFrom` -- never a hand-built `KmClass` -- for every behavior that fixture
 * can exercise. The one narrow exception is the owner-conditioning negative control below: no real fixture
 * class happens to declare a member literally named `copy`/`values` outside a data class/enum, so that one
 * test hand-builds the isolating `KmFunction`/`OwnerFacts` combination directly, mirroring
 * `MetadataMemberExtractionTest`'s own precedent for a case no real fixture carries.
 */
class DataEnumSealedExtractionTest {
    private fun extract(): MetadataExtractionResult =
        MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, [kotlinStdlibJar])

    private fun classNamed(result: MetadataExtractionResult, simpleName: String) = result.module.files
        .flatMap { it.classes }
        .single { it.simpleName == NES(simpleName) }

    // --- Task 1: the synthesized data-class / enum member filter ---

    @Test
    fun `Money extracts with functions EMPTY -- all six Kotlin-synthesized members filtered -- and both constructor params intact`() {
        val money = classNamed(extract(), "Money")

        assertTrue(money.functions.isEmpty(), "expected Money.functions empty, got ${money.functions.map { it.name }}")
        assertEquals(
            listOf(NES("amount"), NES("currency")),
            money.primaryConstructorParams.map {
                it.name
            },
        )
        assertEquals(setOf("amount", "currency"), money.properties.map { it.name.toString() }.toSet())
    }

    @Test
    fun `Ratio's user-overridden toString SURVIVES -- FILTER DECISION is kind-based (21-01-SUMMARY), DECLARATION is never filtered`() {
        val ratio = classNamed(extract(), "Ratio")

        assertEquals(listOf(NES("toString")), ratio.functions.map { it.name })
        assertEquals(setOf("numerator", "denominator"), ratio.properties.map { it.name.toString() }.toSet())
    }

    @Test
    fun `Palette keeps its user-declared label and drops nothing else -- Suit's functions are empty`() {
        val result = extract()
        val palette = classNamed(result, "Palette")
        val suit = classNamed(result, "Suit")

        assertEquals(listOf(NES("label")), palette.functions.map { it.name })
        assertTrue(suit.functions.isEmpty())
    }

    @Test
    fun `Palette and Suit carry no entries-shaped synthesized property`() {
        val result = extract()
        val palette = classNamed(result, "Palette")
        val suit = classNamed(result, "Suit")

        assertTrue(
            palette.properties.isEmpty(),
            "expected Palette.properties empty, got ${palette.properties.map { it.name }}",
        )
        assertTrue(suit.properties.isEmpty(), "expected Suit.properties empty, got ${suit.properties.map { it.name }}")
    }

    @Test
    fun `a non-data, non-enum owner keeps a member literally named copy or values -- the filter is owner-conditioned, never a blanket name ban`() {
        // No real fixture class happens to declare a member literally named "copy"/"values" outside a data
        // class/enum -- this isolates owner-conditioning directly: MemberKind.SYNTHESIZED (the filter's OWN
        // trigger value) on a non-data owner must still survive, proving the filter checks owner.isData, not
        // merely the member's kind or name.
        val index = ClasspathIndex.of([dataEnumSealedFixtureJar, kotlinStdlibJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataMemberExtractor(types, diagnostics)
        val intType = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") }
        val copy = KmFunction("copy").apply {
            returnType = intType
            kind = MemberKind.SYNTHESIZED
        }
        val values = KmFunction("values").apply {
            returnType = intType
            kind = MemberKind.SYNTHESIZED
        }
        val nonDataOwner = OwnerFacts(isData = false, kind = KDeclKind.CLASS)

        val copyDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(
                copy,
                "kettle/dataenum/NotAData",
                owner = nonDataOwner,
            )
        }
        val valuesDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(
                values,
                "kettle/dataenum/NotAData",
                owner = nonDataOwner,
            )
        }

        assertNotNull(copyDecl, "a non-data owner's own 'copy' member must survive the filter")
        assertNotNull(valuesDecl, "a non-data owner's own 'values' member must survive the filter")
    }

    @Test
    fun `every filtered synthesized member is dropped SILENTLY -- MetadataModuleExtractor's diagnostics stay EMPTY for the clean fixture`() {
        val result = extract()

        assertTrue(result.diagnostics.isEmpty(), "expected zero diagnostics, got ${result.diagnostics}")
    }

    // --- Task 2: KEnumEntry.hasBodyOverride via the ASM InnerClasses fallback ---

    @Test
    fun `Palette's enumEntries are RED(false), GREEN(true), BLUE(false), in that semantic (ordinal) order`() {
        val palette = classNamed(extract(), "Palette")

        assertEquals(
            listOf(NES("RED") to false, NES("GREEN") to true, NES("BLUE") to false),
            palette.enumEntries.map { it.name to it.hasBodyOverride },
        )
    }

    @Test
    fun `Suit's three entries all have hasBodyOverride false -- no bodied entry, no InnerClasses record to match`() {
        val suit = classNamed(extract(), "Suit")

        assertEquals(
            listOf(
                NES("HEARTS") to false,
                NES("SPADES") to false,
                NES("CLUBS") to false,
            ),
            suit.enumEntries.map { it.name to it.hasBodyOverride },
        )
    }
}
