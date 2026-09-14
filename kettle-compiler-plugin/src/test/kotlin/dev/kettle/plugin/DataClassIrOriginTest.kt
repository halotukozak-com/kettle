package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `IrDeclarationOrigin` for synthesized vs user-authored data-class members — measured directly against a
 * real kotlinc, per 04-RESEARCH.md Open Question 1, not assumed from training data (03-RESEARCH.md
 * Pitfall B). [IrModuleExtractor][dev.kettle.plugin.ir.IrModuleExtractor] (04-03 Task 2) reads
 * [SYNTHESIZED_MEMBER_ORIGIN_NAME] back as its own `SYNTHESIZED_MEMBER_ORIGIN` constant — the two must
 * never drift apart unnoticed.
 *
 * This test inspects raw Kotlin IR, not [dev.kettle.model.intermediate.KModule] — the already-converted
 * model. At this point in Phase 4 (Task 1, before Task 2), [dev.kettle.plugin.ir.IrModuleExtractor] still
 * *throws* `UnsupportedOperationException` for `ClassKind.ENUM_CLASS`, so a plain
 * [KettleCompilation.compile] call would crash before ever reaching this test's assertions for the enum
 * fixtures. [captureIrModule] works around that: [KettlePluginRegistrar]'s `onIrModule` seam fires with
 * the raw, unconverted `IrModuleFragment` BEFORE `IrModuleExtractor.extract` ever runs, so the capture
 * always succeeds even when the (unrelated, not-yet-fixed) extraction step later blows up the compilation.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
class DataClassIrOriginTest {
    private fun captureIrModule(fileName: String, source: String): IrModuleFragment {
        var captured: IrModuleFragment? = null
        try {
            KettleCompilation.compile(fileName to source, onIrModule = { captured = it })
        } catch (_: Throwable) {
            // IrModuleExtractor may still throw for ClassKind.ENUM_CLASS (04-03 Task 2 fixes this); the
            // onIrModule callback above already fired with the raw IR before that throw could happen.
        }
        return captured
            ?: error(
                "onIrModule never fired for fixture $fileName; the compilation must have failed before IR generation:\n$source",
            )
    }

    private fun IrModuleFragment.findClass(simpleName: String): IrClass = files
        .asSequence()
        .flatMap { it.declarations.asSequence() }
        .filterIsInstance<IrClass>()
        .firstOrNull { it.name.asString() == simpleName }
        ?: error("no class named $simpleName in module; top-level declarations were: " + describeDeclarations())

    private fun IrModuleFragment.describeDeclarations(): String = files.flatMap {
        it.declarations
    }.joinToString("\n") { it.describe() }

    private fun IrClass.member(simpleName: String): IrSimpleFunction = declarations
        .filterIsInstance<IrSimpleFunction>()
        .firstOrNull { it.name.asString() == simpleName }
        ?: error(
            "no function named $simpleName on ${name.asString()}; declarations were:\n" + describeDeclarations(),
        )

    private fun IrClass.describeDeclarations(): String = declarations.joinToString("\n") { it.describe() }

    /**
     * `IrEnumEntry` nodes are NOT stable across the rest of the compile pipeline the way member functions
     * are: [KettleCompilation.compile] runs `IrGenerationExtension.generate` and then keeps going through
     * real backend lowering (enum-class lowering rewrites each `IrEnumEntry` into a static `IrField`,
     * origin `FIELD_FOR_ENUM_ENTRY`, before code generation). By the time a test method resumes after
     * `compile()` returns, `IrClass.declarations` no longer contains any `IrEnumEntry` at all — measured
     * directly (both enum tests failed with an empty entry list before this fix). So entry shape must be
     * read and captured to a plain data snapshot INSIDE the [onIrModule] callback, synchronously, before
     * `generate()` returns and lowering gets a chance to run.
     */
    private data class CapturedEnumEntry(
        val name: String,
        val hasInitializer: Boolean,
        val hasCorrespondingClass: Boolean,
    )

    private fun captureEnumEntries(
        fileName: String,
        source: String,
        className: String,
    ): List<CapturedEnumEntry> {
        var captured: List<CapturedEnumEntry>? = null
        try {
            KettleCompilation.compile(
                fileName to source,
                onIrModule = { module ->
                    val owner = module.findClass(className)
                    captured =
                        owner.declarations.filterIsInstance<IrEnumEntry>().map {
                            CapturedEnumEntry(
                                name = it.name.asString(),
                                hasInitializer = it.initializerExpression != null,
                                hasCorrespondingClass = it.correspondingClass != null,
                            )
                        }
                },
            )
        } catch (_: Throwable) {
            // IrModuleExtractor may still throw for ClassKind.ENUM_CLASS (04-03 Task 2 fixes this); the
            // onIrModule callback above already fired and captured the snapshot before that throw could
            // happen.
        }
        return captured
            ?: error(
                "onIrModule never fired for fixture $fileName; the compilation must have failed before IR generation:\n$source",
            )
    }

    private fun IrDeclaration.describe(): String {
        val name = (this as? IrDeclarationWithName)?.name?.asString() ?: this::class.simpleName.orEmpty()
        return "$name origin=$origin"
    }

    @Test
    fun `a data class has isData true and real equals, hashCode, toString, copy and componentN declarations before extraction`() {
        val module =
            captureIrModule(
                "Point.kt",
                //language=kotlin
                """
                package kettle.sample
                data class Point(val x: Int, val y: Int)
                """.trimIndent(),
            )
        val point = module.findClass("Point")

        assertTrue(point.isData, "Point.isData was false; declarations were:\n" + point.describeDeclarations())
        // Presence alone proves these exist as real IrSimpleFunction declarations, independent of origin.
        point.member("equals")
        point.member("hashCode")
        point.member("toString")
        point.member("copy")
        point.member("component1")
        point.member("component2")
    }

    @Test
    fun `synthesized equals, hashCode and toString are tagged with the measured synthesized-member origin`() {
        val module =
            captureIrModule(
                "Point.kt",
                //language=kotlin
                """
                package kettle.sample
                data class Point(val x: Int, val y: Int)
                """.trimIndent(),
            )
        val point = module.findClass("Point")

        for (name in listOf("equals", "hashCode", "toString")) {
            val origin = point.member(name).origin.toString()
            assertEquals(
                SYNTHESIZED_MEMBER_ORIGIN_NAME,
                origin,
                "$name origin was '$origin'; full declaration list:\n" + point.describeDeclarations(),
            )
        }
    }

    @Test
    fun `a user-authored toString override is tagged with a different, user-defined origin`() {
        val module =
            captureIrModule(
                "Named.kt",
                //language=kotlin
                """
                package kettle.sample
                data class Named(val n: String) {
                    override fun toString(): String = n
                }
                """.trimIndent(),
            )
        val named = module.findClass("Named")
        val toStringOrigin = named.member("toString").origin.toString()

        assertEquals(
            USER_DEFINED_MEMBER_ORIGIN_NAME,
            toStringOrigin,
            "user-overridden toString origin was '$toStringOrigin'; full declaration list:\n" +
                named.describeDeclarations(),
        )
        assertNotEquals(
            SYNTHESIZED_MEMBER_ORIGIN_NAME,
            toStringOrigin,
            "a user override must be distinguishable from Kotlin's own synthesized toString",
        )
    }

    @Test
    fun `copy and component1 carry the same origin whether or not the class also overrides toString`() {
        val point =
            captureIrModule(
                "Point.kt",
                //language=kotlin
                """
            package kettle.sample
            data class Point(val x: Int, val y: Int)
                """.trimIndent(),
            ).findClass("Point")
        val named =
            captureIrModule(
                "Named.kt",
                //language=kotlin
                """
                package kettle.sample
                data class Named(val n: String) {
                    override fun toString(): String = n
                }
                """.trimIndent(),
            ).findClass("Named")

        val pointCopyOrigin = point.member("copy").origin.toString()
        val namedCopyOrigin = named.member("copy").origin.toString()
        assertEquals(
            pointCopyOrigin,
            namedCopyOrigin,
            "copy's origin differed between an unmodified data class ('$pointCopyOrigin') and one overriding " +
                "toString ('$namedCopyOrigin') -- Kotlin forbids overriding copy, so its origin must be stable",
        )

        val pointComponent1Origin = point.member("component1").origin.toString()
        val namedComponent1Origin = named.member("component1").origin.toString()
        assertEquals(
            pointComponent1Origin,
            namedComponent1Origin,
            "component1's origin differed between fixtures ('$pointComponent1Origin' vs " +
                "'$namedComponent1Origin') -- Kotlin forbids overriding componentN, so its origin must be stable",
        )
    }

    @Test
    fun `an enum class with constructor-arg entries is ENUM_CLASS with two ordered IrEnumEntry declarations, no anonymous body`() {
        val module =
            captureIrModule(
                "Color.kt",
                //language=kotlin
                """
                package kettle.sample
                enum class Color(val rgb: Int) { RED(0xFF0000), GREEN(0x00FF00) }
                """.trimIndent(),
            )
        assertEquals(ClassKind.ENUM_CLASS, module.findClass("Color").kind)

        val entries =
            captureEnumEntries(
                "Color.kt",
                //language=kotlin
                """
                package kettle.sample
                enum class Color(val rgb: Int) { RED(0xFF0000), GREEN(0x00FF00) }
                """.trimIndent(),
                "Color",
            )
        assertEquals(
            listOf("RED", "GREEN"),
            entries.map { it.name },
            "enum entries were not RED, GREEN in that order; captured entries were:\n$entries",
        )
        for (entry in entries) {
            assertTrue(entry.hasInitializer, "${entry.name}.initializerExpression was null")
            assertFalse(
                entry.hasCorrespondingClass,
                "${entry.name}.correspondingClass was non-null for an entry with no anonymous body",
            )
        }
    }

    @Test
    fun `enum entries with a per-entry anonymous body have a non-null correspondingClass`() {
        //language=kotlin
        val source =
            """
            package kettle.sample
            enum class State {
                WAITING { override fun signal(): State = TALKING },
                TALKING { override fun signal(): State = WAITING };
                abstract fun signal(): State
            }
            """.trimIndent()
        val entries = captureEnumEntries("State.kt", source, "State")
        assertEquals(listOf("WAITING", "TALKING"), entries.map { it.name })

        for (entry in entries) {
            assertTrue(
                entry.hasCorrespondingClass,
                "${entry.name}.correspondingClass was null for an entry with an anonymous body override",
            )
        }
    }

    @Test
    fun `a data class with no fields at all is not representable -- Kotlin requires at least one primary-constructor parameter`() {
        // Documentary regression guard, not an IR-origin measurement: confirms 04-RESEARCH.md's cited
        // kotlinlang.org rule still holds on this exact toolchain, so KClassDecl's own `isData implies
        // primaryConstructorParams.isNotEmpty()` invariant (KotlinDecls.kt) can never see a real
        // zero-field Kotlin data class violate it.
        //language=kotlin
        val emptySource =
            """
            package kettle.sample
            data class Empty()
            """.trimIndent()
        val result = KettleCompilation.compile("Empty.kt" to emptySource)
        assertFalse(result.success, "Kotlin was expected to reject a zero-parameter data class primary constructor")
    }
}

/** Measured against kotlin-compiler 2.4.0 (see IrDeclarationOrigin.kt: origins are named after their own property). */
private const val SYNTHESIZED_MEMBER_ORIGIN_NAME = "GENERATED_DATA_CLASS_MEMBER" // measured, not assumed
private const val USER_DEFINED_MEMBER_ORIGIN_NAME = "DEFINED" // measured, not assumed
