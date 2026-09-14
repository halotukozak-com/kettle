package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClass
import kotlin.metadata.MemberKind
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind

/**
 * **MEASUREMENT ONLY — carries no requirement ID.**
 *
 * Answers 21-RESEARCH.md's Open Question 1 ("Does `MemberKind.SYNTHESIZED` cleanly distinguish Kotlin's
 * synthesized data-class/enum members from user-declared ones on the pinned `kotlin-metadata-jvm 2.4.0`?")
 * against the real Phase-21 fixture (`kettle.dataenum.*`). Takes NO position in advance about the answer —
 * every assertion below PINS a MEASURED value, not an assumption. `MetadataMemberExtractor`/
 * `MetadataClassExtractor` stay byte-unchanged in this plan; this probe writes zero production code.
 *
 * 21-02 Task 1 consumes this test's FILTER DECISION (recorded verbatim in 21-01-SUMMARY.md).
 */
class SynthesizedMemberKindProbeTest {
    private fun kmClassOf(entry: String): KmClass {
        val file = MetadataReader.read(dataEnumEntry(entry))
        val metadata = file.metadata as? KotlinClassMetadata.Class ?: error("$entry has no KotlinClassMetadata.Class")
        return metadata.kmClass
    }

    private fun printTable(label: String, kmClass: KmClass) {
        val functionKinds = kmClass.functions.map { it.name to it.kind }.sortedBy { it.first }
        val propertyNames = kmClass.properties.map { it.name }.sorted()
        println("MEASURED $label functions (name -> kind): $functionKinds")
        println("MEASURED $label properties (name): $propertyNames")
    }

    @Test
    fun `Money data class synthesized member kinds`() {
        val money = kmClassOf("kettle/dataenum/Money.class")
        printTable("Money", money)

        val functionKinds = money.functions.map { it.name to it.kind }.sortedBy { it.first }
        // MEASURED (this test, real kotlinc 2.4.0): all six synthesized data-class members appear in
        // KmClass.functions (Phase 19 probe 1 precedent), every one of them SYNTHESIZED.
        assertEquals(
            listOf(
                "component1" to MemberKind.SYNTHESIZED,
                "component2" to MemberKind.SYNTHESIZED,
                "copy" to MemberKind.SYNTHESIZED,
                "equals" to MemberKind.SYNTHESIZED,
                "hashCode" to MemberKind.SYNTHESIZED,
                "toString" to MemberKind.SYNTHESIZED,
            ),
            functionKinds,
            "OBSERVED Money functions (name -> kind)",
        )
    }

    @Test
    fun `Ratio's user-overridden toString reads DECLARATION, not SYNTHESIZED`() {
        val ratio = kmClassOf("kettle/dataenum/Ratio.class")
        printTable("Ratio", ratio)

        val functionKinds = ratio.functions.map { it.name to it.kind }.sortedBy { it.first }
        // MEASURED: the decisive comparison against Money — copy/componentN/equals/hashCode stay
        // SYNTHESIZED (Kotlin still generates them), but the user-written toString reads DECLARATION.
        assertEquals(
            listOf(
                "component1" to MemberKind.SYNTHESIZED,
                "component2" to MemberKind.SYNTHESIZED,
                "copy" to MemberKind.SYNTHESIZED,
                "equals" to MemberKind.SYNTHESIZED,
                "hashCode" to MemberKind.SYNTHESIZED,
                "toString" to MemberKind.DECLARATION,
            ),
            functionKinds,
            "OBSERVED Ratio functions (name -> kind) — toString is user-overridden",
        )
    }

    @Test
    fun `Palette's KmClass surface carries only the user-declared label, never values-valueOf-entries`() {
        val palette = kmClassOf("kettle/dataenum/Palette.class")
        printTable("Palette", palette)

        val functionKinds = palette.functions.map { it.name to it.kind }.sortedBy { it.first }
        val propertyNames = palette.properties.map { it.name }.sorted()
        // MEASURED (this test, real kotlinc 2.4.0): unlike a data class's copy/componentN, an enum's
        // compiler-synthesized statics (values/valueOf) and the entries property do NOT appear in
        // KmClass.functions/.properties AT ALL — only the user-declared `label` does, and it reads
        // DECLARATION (a kind-only filter must never eat a real member). This means
        // MetadataMemberExtractor needs NO enum-specific synthesized-member filter: there is nothing
        // synthesized to filter out on the metadata surface for an enum's own KmClass.
        assertEquals(
            listOf("label" to MemberKind.DECLARATION),
            functionKinds,
            "OBSERVED Palette functions (name -> kind)",
        )
        assertEquals(emptyList<String>(), propertyNames, "OBSERVED Palette properties (name)")
    }

    @Test
    fun `Suit (minimal enum, no bodied entry, no declared member) has an EMPTY KmClass functions-properties surface`() {
        val suit = kmClassOf("kettle/dataenum/Suit.class")
        printTable("Suit", suit)

        val functionKinds = suit.functions.map { it.name to it.kind }.sortedBy { it.first }
        val propertyNames = suit.properties.map { it.name }.sorted()
        // MEASURED: confirms Palette's finding on a minimal enum with zero declared members — values/
        // valueOf/entries never surface in KmClass at all, so KClassDecl.functions/.properties for an
        // enum with no declared member is correctly EMPTY, not merely correctly filtered.
        assertEquals(emptyList<Pair<String, MemberKind>>(), functionKinds, "OBSERVED Suit functions (name -> kind)")
        assertEquals(emptyList<String>(), propertyNames, "OBSERVED Suit properties (name)")
    }

    @Test
    fun `Circle (data class AND sealed subclass) has no interference from the sealed parent`() {
        val circle = kmClassOf("kettle/dataenum/Circle.class")
        printTable("Circle", circle)

        val functionKinds = circle.functions.map { it.name to it.kind }.sortedBy { it.first }
        // MEASURED: identical shape to Money's — being a sealed subclass does not change the synthesized
        // data-class member kinds.
        assertEquals(
            listOf(
                "component1" to MemberKind.SYNTHESIZED,
                "copy" to MemberKind.SYNTHESIZED,
                "equals" to MemberKind.SYNTHESIZED,
                "hashCode" to MemberKind.SYNTHESIZED,
                "toString" to MemberKind.SYNTHESIZED,
            ),
            functionKinds,
            "OBSERVED Circle functions (name -> kind)",
        )
    }

    /**
     * FILTER DECISION: kind-based — because every Kotlin-generated data-class member measured above
     * (copy/componentN/equals/hashCode/toString on Money and Circle) reads SYNTHESIZED, AND Ratio's
     * user-overridden toString reads DECLARATION — the decisive discriminator the decision rule
     * (21-01-PLAN.md Task 3) names as the `kind-based` trigger condition. A SECOND measured finding,
     * beyond what the decision rule anticipated: an enum's `values`/`valueOf`/`entries` do not appear in
     * `KmClass.functions`/`.properties` AT ALL (Palette/Suit both measured empty besides the user-declared
     * `label`) — so `MetadataMemberExtractor` needs NO enum-specific filter, only the data-class one.
     * 21-02 Task 1 filters `MetadataMemberExtractor` on `fn.kind == MemberKind.SYNTHESIZED` /
     * `property.kind == MemberKind.SYNTHESIZED` for data classes; no name-heuristic fallback needed.
     */
    @Test
    fun `FILTER DECISION is recorded`() {
        println(
            "FILTER DECISION: kind-based — every measured Kotlin-generated data-class member reads " +
                "SYNTHESIZED (Money/Circle: copy,component1,component2,equals,hashCode,toString) and " +
                "Ratio's user-overridden toString reads DECLARATION; enums need no filter at all — " +
                "values/valueOf/entries never appear in KmClass.functions/.properties (Palette/Suit measured)",
        )
    }
}
