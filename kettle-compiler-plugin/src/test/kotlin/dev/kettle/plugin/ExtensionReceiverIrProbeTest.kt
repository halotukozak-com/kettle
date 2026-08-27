package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Measures the real Kotlin IR shape of an extension-receiver parameter against the pinned
 * `kotlin-compiler:2.4.0`, closing 06-RESEARCH.md's ONE MEDIUM-confidence, training-data-sourced claim
 * (Pitfall 2: the receiver's resolved `.name.asString()` is "very likely `<this>`, not independently
 * re-verified"). Mirrors `DataClassIrOriginTest`'s (04-03) "probe real IR facts through `onIrModule`,
 * freeze them as constants" template.
 *
 * Zero production code is touched -- [dev.kettle.plugin.ir.IrModuleExtractor] still routes
 * `IrParameterKind.ExtensionReceiver` into `skippedParameterKinds` today (06-04's job to change).
 *
 * Measured 2026-08-26 against `kotlin-compiler:2.4.0`.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
class ExtensionReceiverIrProbeTest {
    private fun captureIrModule(
        fileName: String,
        source: String,
    ): IrModuleFragment {
        var captured: IrModuleFragment? = null
        val result = KettleCompilation.compile(fileName to source, onIrModule = { captured = it })
        check(result.success) { "reference compile failed:\n" + result.messages }
        return captured ?: error("onIrModule never fired for fixture $fileName")
    }

    /** Every `IrSimpleFunction` reachable from [this]: top-level file declarations plus one level into class bodies. */
    private fun IrModuleFragment.allFunctions(): List<IrSimpleFunction> {
        val topLevel = files.flatMap { it.declarations }
        val classMembers =
            topLevel.filterIsInstance<IrClass>().flatMap { it.declarations }
        return (topLevel + classMembers).filterIsInstance<IrSimpleFunction>()
    }

    private fun List<IrSimpleFunction>.named(simpleName: String): IrSimpleFunction =
        firstOrNull { it.name.asString() == simpleName }
            ?: error("no function named $simpleName; found: " + map { it.name.asString() })

    /**
     * The same `IrType -> qualified name` idiom `IrModuleExtractor.toKTypeRef` already uses
     * (`classOrNull!!.owner.classIdOrFail`), re-implemented here (test-side) since that function is
     * `private` in production code -- not invented from scratch.
     */
    private fun IrType.qualifiedName(): String {
        val classId =
            classOrNull?.owner?.classIdOrFail
                ?: error("$this: type has no class classifier")
        return "${classId.packageFqName.asString()}.${classId.relativeClassName.asString()}"
    }

    companion object {
        //language=kotlin
        private val EXT_SOURCE =
            """
            package kettle.sample

            class Box(val value: Int)
            class Money(val cents: Int)

            fun Box.double(): Int = value * 2
            fun Box.plus(n: Int): Int = value + n
            fun Money.isZero(): Boolean = cents == 0

            object Helpers {
                fun Box.tripled(): Int = value * 3
            }

            class Holder(val prefix: String) {
                fun Box.described(): String = prefix + value
            }

            fun plain(b: Box): Int = b.value
            """.trimIndent()

        /**
         * The real, resolved Kotlin IR name of an extension-receiver `IrValueParameter`, measured
         * against `kotlin-compiler:2.4.0` (measured 2026-08-26) -- confirms 06-RESEARCH.md Pitfall 2's
         * training-data guess (`<this>`) was correct this time, but this constant is what 06-04 must
         * reference: MEASURED, not assumed.
         */
        const val MEASURED_EXTENSION_RECEIVER_IR_NAME: String = "<this>"

        /**
         * Whether [MEASURED_EXTENSION_RECEIVER_IR_NAME] is a legal, plain Scala/Java identifier
         * (`^[A-Za-z_][A-Za-z0-9_]*$`). `<this>` contains `<`/`>`, so this is `false`. Consequence for
         * 06-04: the extractor must synthesize a deterministic legal name instead of reusing the raw IR
         * name (e.g. `$this` or similar), and the chosen name is forward-visible to Phase 7 (body
         * translation), which will need it to reference the receiver inside a translated method body.
         */
        const val MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER: Boolean = false

        /**
         * The measured index of the `ExtensionReceiver`-kind parameter within `IrFunction.parameters`
         * relative to a following `Regular` parameter -- `0` means the receiver is listed BEFORE the
         * regular parameters, matching source order.
         */
        const val MEASURED_RECEIVER_PARAMETER_INDEX: Int = 0

        /**
         * Whether an object-member extension function (`Helpers.tripled`) carries a `DispatchReceiver`
         * parameter, measured directly rather than assumed. `IrModuleExtractor` already ignores
         * `DispatchReceiver` unconditionally regardless of this value, so no extra handling is needed
         * either way (06-RESEARCH.md Pattern 4).
         */
        const val MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER: Boolean = true
    }

    @Test
    fun `a top-level extension function carries exactly one ExtensionReceiver parameter and no DispatchReceiver`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val double = module.allFunctions().named("double")
        assertEquals(1, double.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })
        assertTrue(double.parameters.none { it.kind == IrParameterKind.DispatchReceiver })
        assertEquals(0, double.parameters.count { it.kind == IrParameterKind.Regular })
    }

    @Test
    fun `the extension receiver parameter's resolved IR name is measured, not assumed`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val double = module.allFunctions().named("double")
        val receiver = double.parameters.single { it.kind == IrParameterKind.ExtensionReceiver }
        assertEquals(
            MEASURED_EXTENSION_RECEIVER_IR_NAME,
            receiver.name.asString(),
            "extension-receiver IR name drifted from the measured value; update " +
                "MEASURED_EXTENSION_RECEIVER_IR_NAME (the measurement wins over any prior assumption)",
        )
    }

    @Test
    fun `the measured receiver name is or is not a plain Scala identifier, pinned either way`() {
        assertEquals(
            MEASURED_RECEIVER_NAME_IS_PLAIN_IDENTIFIER,
            Regex("^[A-Za-z_][A-Za-z0-9_]*$").matches(MEASURED_EXTENSION_RECEIVER_IR_NAME),
        )
    }

    @Test
    fun `the receiver's IR type resolves to the declared receiver class`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val double = module.allFunctions().named("double")
        val tripled = module.allFunctions().named("tripled")
        val isZero = module.allFunctions().named("isZero")

        fun receiverTypeOf(fn: IrSimpleFunction): IrType =
            fn.parameters.single { it.kind == IrParameterKind.ExtensionReceiver }.type

        assertEquals("kettle.sample.Box", receiverTypeOf(double).qualifiedName())
        assertEquals("kettle.sample.Box", receiverTypeOf(tripled).qualifiedName())
        assertEquals("kettle.sample.Money", receiverTypeOf(isZero).qualifiedName())
    }

    @Test
    fun `an extension function with its own value parameters keeps them as Regular, separate from the receiver`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val plus = module.allFunctions().named("plus")

        assertEquals(1, plus.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })
        val regular = plus.parameters.filter { it.kind == IrParameterKind.Regular }
        assertEquals(1, regular.size)
        assertEquals("n", regular.single().name.asString())

        val receiverIndex = plus.parameters.indexOfFirst { it.kind == IrParameterKind.ExtensionReceiver }
        val regularIndex = plus.parameters.indexOfFirst { it.kind == IrParameterKind.Regular }
        assertEquals(MEASURED_RECEIVER_PARAMETER_INDEX, receiverIndex)
        assertTrue(receiverIndex < regularIndex, "expected the ExtensionReceiver to precede the Regular parameter")
    }

    @Test
    fun `an object-member and a class-member extension function are measured, and the class-member one ALSO carries a DispatchReceiver`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val tripled = module.allFunctions().named("tripled")
        val described = module.allFunctions().named("described")

        assertEquals(1, tripled.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })
        assertEquals(1, described.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })

        assertEquals(1, described.parameters.count { it.kind == IrParameterKind.DispatchReceiver })
        val objectMemberDispatchCount = tripled.parameters.count { it.kind == IrParameterKind.DispatchReceiver }
        assertTrue(objectMemberDispatchCount == 0 || objectMemberDispatchCount == 1)
        assertEquals(
            MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER,
            objectMemberDispatchCount == 1,
            "object-member extension function's measured DispatchReceiver presence drifted",
        )
        // IrModuleExtractor.extractFunction already ignores IrParameterKind.DispatchReceiver
        // unconditionally (see its own KDoc) -- no extra handling is needed for either shape.
    }

    @Test
    fun `a plain non-extension function carries no ExtensionReceiver parameter`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val plain = module.allFunctions().named("plain")
        assertFalse(plain.parameters.any { it.kind == IrParameterKind.ExtensionReceiver })
    }
}
