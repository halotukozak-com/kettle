package dev.kettle.plugin

import dev.kettle.plugin.support.allFunctions
import dev.kettle.plugin.support.captureIrModule
import dev.kettle.plugin.support.named
import dev.kettle.plugin.support.qualifiedName
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.ints.shouldBeLessThan
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Measures the real Kotlin IR shape of an extension-receiver parameter against the pinned
 * `kotlin-compiler:2.4.0`, rather than assuming it from training data. Mirrors `DataClassIrOriginTest`'s
 * "probe real IR facts through `onIrModule`, freeze them as constants" template.
 *
 * Zero production code is touched.
 *
 * Measured 2026-08-26 against `kotlin-compiler:2.4.0`.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
class ExtensionReceiverIrProbeTest {
    companion {
        //language=kotlin
        private val EXT_SOURCE = """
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
         * against `kotlin-compiler:2.4.0` (measured 2026-08-26): MEASURED, not assumed.
         */
        const val MEASURED_EXTENSION_RECEIVER_IR_NAME: String = "<this>"

        /**
         * Whether [MEASURED_EXTENSION_RECEIVER_IR_NAME] is a legal, plain Scala/Java identifier
         * (`^[A-Za-z_][A-Za-z0-9_]*$`). `<this>` contains `<`/`>`, so this is `false`: the extractor must
         * synthesize a deterministic legal name instead of reusing the raw IR name (e.g. `$this` or
         * similar), and the chosen name needs to be usable later to reference the receiver inside a
         * translated method body.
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
         * either way.
         */
        const val MEASURED_OBJECT_MEMBER_HAS_DISPATCH_RECEIVER: Boolean = true
    }

    @Test
    fun `a top-level extension function carries exactly one ExtensionReceiver parameter and no DispatchReceiver`() {
        val module = captureIrModule("Ext.kt", EXT_SOURCE)
        val double = module.allFunctions().named("double")
        assertEquals(1, double.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })
        double.parameters.filter { it.kind == IrParameterKind.DispatchReceiver }.shouldBeEmpty()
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

        fun receiverTypeOf(fn: IrSimpleFunction): IrType = fn.parameters
            .single { it.kind == IrParameterKind.ExtensionReceiver }
            .type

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
        withClue("expected the ExtensionReceiver to precede the Regular parameter") {
            receiverIndex shouldBeLessThan regularIndex
        }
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
        objectMemberDispatchCount shouldBeIn listOf(0, 1)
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
        plain.parameters.filter { it.kind == IrParameterKind.ExtensionReceiver }.shouldBeEmpty()
    }
}
