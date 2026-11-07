package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.contextParametersFlagArgs
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Measures the real Kotlin IR shape of a CONTEXT PARAMETER (`context(name: Type)`) against the pinned
 * `kotlin-compiler:2.4.0`, mirroring `ExtensionReceiverIrProbeTest`'s (06-01) "probe real IR facts through
 * `onIrModule`, freeze them as constants" template.
 *
 * **Terminology correction, stated explicitly:** Kotlin 2.4.0 ships **context PARAMETERS**
 * (`context(name: Type)` — named, stable, no compiler flag required), NOT the older, unnamed
 * `context(Foo)` **context RECEIVERS** form (`-Xcontext-receivers`, deprecated and being removed
 * upstream) that `FUTURE-02`'s own label and `UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE`'s label
 * still name. Targeting the unnamed form would mean building support for a feature the project's own
 * pinned compiler is actively phasing out. This test measures the NAMED, stable form only.
 *
 * Zero production code is touched here — [dev.kettle.plugin.ir.IrModuleExtractor] still routes
 * `IrParameterKind.Context` into `skippedParameterKinds` today (10-04's job to change).
 *
 * Measured 2026-08-28 against `kotlin-compiler:2.4.0`.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
class ContextParameterIrProbeTest {
    private fun captureIrModule(
        fileName: String,
        source: String,
        extraArgs: List<String> = contextParametersFlagArgs(),
    ): IrModuleFragment {
        var captured: IrModuleFragment? = null
        val result =
            KettleCompilation.compile(fileName to source, onIrModule = { captured = it }, extraArgs = extraArgs)
        check(result.success) { "reference compile failed:\n" + result.messages }
        return captured ?: error("onIrModule never fired for fixture $fileName")
    }

    /** Every `IrSimpleFunction` reachable from [this]: top-level file declarations plus one level into class bodies. */
    private fun IrModuleFragment.allFunctions(): List<IrSimpleFunction> {
        val topLevel = files.flatMap { it.declarations }
        val classMembers = topLevel.filterIsInstance<IrClass>().flatMap { it.declarations }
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
        val classId = classOrNull?.owner?.classIdOrFail
            ?: error("$this: type has no class classifier")
        return "${classId.packageFqName.asString()}.${classId.relativeClassName.asString()}"
    }

    companion {
        //language=kotlin
        private val CONTEXT_SOURCE = """
            package kettle.sample

            interface Logger { fun log(message: String) }

            class Box(val value: Int)

            context(logger: Logger)
            fun greet(name: String): String { logger.log("greeting " + name); return "hello " + name }

            context(logger: Logger, extra: String)
            fun greetTwo(name: String): String { logger.log(extra); return "hello2 " + name }

            context(logger: Logger)
            fun noOwnParams(): String { logger.log("bare"); return "bare" }

            context(logger: Logger)
            fun Box.described(): String { logger.log("describing"); return "box:" + value }

            fun plain(logger: Logger, name: String): String { logger.log(name); return name }
        """.trimIndent()

        /** The real, resolved Kotlin IR name of a `context(name: Type)` parameter — MEASURED, not assumed. */
        const val MEASURED_CONTEXT_PARAMETER_IR_NAME: String = "logger"

        /**
         * Whether [MEASURED_CONTEXT_PARAMETER_IR_NAME] is a legal, plain Scala/Java identifier. `true` —
         * unlike EXT-01's `ExtensionReceiver` name (`<this>`, `false`), so 10-04's extractor uses the raw
         * IR name DIRECTLY and needs NO `receiverName()`-style synthesis pass.
         */
        const val MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER: Boolean = true

        /** Measured index of the first `Context` parameter within `IrFunction.parameters`. */
        const val MEASURED_CONTEXT_PARAMETER_INDEX: Int = 0

        /** Measured: no compiler flag is needed for `context(name: Type)` under the pinned kotlin-compiler. */
        const val MEASURED_REQUIRES_NO_COMPILER_FLAG: Boolean = true
    }

    @Test
    fun `context parameters compile with no extra compiler flag under the pinned kotlin-compiler`() {
        // Compiled with no extra compiler args, so a successful capture proves no flag is needed on this line.
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE, extraArgs = [])
        assertTrue(MEASURED_REQUIRES_NO_COMPILER_FLAG)
        val greet = module.allFunctions().named("greet")
        assertEquals(1, greet.parameters.count { it.kind == IrParameterKind.Context })

        val noOwnParams = module.allFunctions().named("noOwnParams")
        assertEquals(1, noOwnParams.parameters.count { it.kind == IrParameterKind.Context })
        assertEquals(0, noOwnParams.parameters.count { it.kind == IrParameterKind.Regular })
    }

    @Test
    fun `the context parameter's resolved IR name is measured, not assumed, and is a plain identifier`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val greet = module.allFunctions().named("greet")
        val context = greet.parameters.single { it.kind == IrParameterKind.Context }
        assertEquals(
            MEASURED_CONTEXT_PARAMETER_IR_NAME,
            context.name.asString(),
            "context-parameter IR name drifted from the measured value; update " +
                "MEASURED_CONTEXT_PARAMETER_IR_NAME (the measurement wins over any prior assumption)",
        )
        assertEquals(
            MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER,
            Regex("^[A-Za-z_][A-Za-z0-9_]*$").matches(MEASURED_CONTEXT_PARAMETER_IR_NAME),
            "context-parameter name's plain-identifier-ness drifted from the measured value; update " +
                "MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER (the measurement wins over any prior assumption)",
        )
        assertEquals("kettle.sample.Logger", context.type.qualifiedName())
    }

    @Test
    fun `parameter order is Context before ExtensionReceiver before Regular`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)

        val greet = module.allFunctions().named("greet")
        val contextIndex = greet.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val regularIndex = greet.parameters.indexOfFirst { it.kind == IrParameterKind.Regular }
        assertEquals(
            MEASURED_CONTEXT_PARAMETER_INDEX,
            contextIndex,
            "context-parameter index drifted from the measured value; update " +
                "MEASURED_CONTEXT_PARAMETER_INDEX (the measurement wins over any prior assumption)",
        )
        assertTrue(contextIndex < regularIndex, "expected the Context parameter to precede the Regular parameter")

        val greetTwo = module.allFunctions().named("greetTwo")
        val greetTwoRegularIndex = greetTwo.parameters.indexOfFirst { it.kind == IrParameterKind.Regular }
        val greetTwoContextIndices = greetTwo.parameters
            .withIndex()
            .filter {
                it.value.kind == IrParameterKind.Context
            }.map { it.index }
        assertTrue(
            greetTwoContextIndices.all {
                it < greetTwoRegularIndex
            },
            "expected both Context parameters to precede the Regular parameter",
        )

        val described = module.allFunctions().named("described")
        val describedContextIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val describedReceiverIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.ExtensionReceiver }
        assertTrue(
            describedContextIndex < describedReceiverIndex,
            "expected the Context parameter to precede the ExtensionReceiver parameter",
        )
    }

    @Test
    fun `two context parameters preserve Kotlin source declaration order`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val greetTwo = module.allFunctions().named("greetTwo")
        val contextParams = greetTwo.parameters.filter { it.kind == IrParameterKind.Context }
        assertEquals(2, contextParams.size)
        assertEquals(listOf("logger", "extra"), contextParams.map { it.name.asString() })
    }

    @Test
    fun `a function with both a context parameter and an extension receiver carries exactly one of each`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val described = module.allFunctions().named("described")
        assertEquals(1, described.parameters.count { it.kind == IrParameterKind.Context })
        assertEquals(1, described.parameters.count { it.kind == IrParameterKind.ExtensionReceiver })
        val contextIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val receiverIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.ExtensionReceiver }
        assertTrue(
            contextIndex < receiverIndex,
            "expected Context to be at a strictly lower index than ExtensionReceiver",
        )
    }

    @Test
    fun `a plain function with the same first parameter type carries zero Context parameters -- negative control`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val plain = module.allFunctions().named("plain")
        assertEquals(0, plain.parameters.count { it.kind == IrParameterKind.Context })
        assertEquals(2, plain.parameters.count { it.kind == IrParameterKind.Regular })
    }
}
