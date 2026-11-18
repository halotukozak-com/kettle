package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.allFunctions
import halotukozak.kettle.plugin.support.compilerAtLeast
import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import halotukozak.kettle.plugin.support.named
import halotukozak.kettle.plugin.support.qualifiedName
import halotukozak.kettle.plugin.support.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.junit.jupiter.api.Test

/**
 * Measures the real Kotlin IR shape of a CONTEXT PARAMETER (`context(name: Type)`) against the pinned
 * `kotlin-compiler:2.4.0`, mirroring `ExtensionReceiverIrProbeTest`'s "probe real IR facts through
 * `onIrModule`, freeze them as constants" template.
 *
 * **Terminology correction, stated explicitly:** Kotlin 2.4.0 ships **context PARAMETERS**
 * (`context(name: Type)` — named, stable, no compiler flag required), NOT the older, unnamed
 * `context(Foo)` **context RECEIVERS** form (`-Xcontext-receivers`, deprecated and being removed
 * upstream). Targeting the unnamed form would mean building support for a feature the project's own
 * pinned compiler is actively phasing out. This test measures the NAMED, stable form only.
 *
 * Zero production code is touched here.
 *
 * Measured 2026-08-28 against `kotlin-compiler:2.4.0`.
 */
class ContextParameterIrProbeTest {
    private fun captureIrModule(
        fileName: String,
        source: String,
        extraArgs: List<String> = contextParametersFlagArgs(),
    ): IrModuleFragment {
        var captured: IrModuleFragment? = null
        val result =
            KettleCompilation.compile(fileName to source, onIrModule = { captured = it }, extraArgs = extraArgs)
        result.shouldCompile()
        return withClue({ "onIrModule never fired for fixture $fileName" }) { captured.shouldNotBeNull() }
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
         * unlike the extension-function `ExtensionReceiver` name (`<this>`, `false`), so the extractor uses the raw
         * IR name DIRECTLY and needs NO `receiverName()`-style synthesis pass.
         */
        const val MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER: Boolean = true

        /** Measured index of the first `Context` parameter within `IrFunction.parameters`. */
        const val MEASURED_CONTEXT_PARAMETER_INDEX: Int = 0

        /** Measured: from Kotlin 2.4 no compiler flag is needed for `context(name: Type)`; earlier lines reject it as experimental. */
        const val MEASURED_REQUIRES_NO_COMPILER_FLAG: Boolean = true
    }

    @Test
    fun `context parameters need the experimental flag exactly on the lines where they are still Preview`() {
        if (!compilerAtLeast(2, 4)) {
            val result = KettleCompilation.compile("Context.kt" to CONTEXT_SOURCE, extraArgs = [])
            result.success.shouldBeFalse()
            result.messages shouldContain "is experimental and should be enabled explicitly"
            return
        }
        // Compiled with no extra compiler args, so a successful capture proves no flag is needed on this line.
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE, extraArgs = [])
        MEASURED_REQUIRES_NO_COMPILER_FLAG.shouldBeTrue()
        val greet = module.allFunctions().named("greet")
        greet.parameters.count { it.kind == IrParameterKind.Context } shouldEqual 1

        val noOwnParams = module.allFunctions().named("noOwnParams")
        noOwnParams.parameters.count { it.kind == IrParameterKind.Context } shouldEqual 1
        noOwnParams.parameters.count { it.kind == IrParameterKind.Regular } shouldEqual 0
    }

    @Test
    fun `the context parameter's resolved IR name is measured, not assumed, and is a plain identifier`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val greet = module.allFunctions().named("greet")
        val context = greet.parameters.single { it.kind == IrParameterKind.Context }
        context.name.asString() shouldEqual MEASURED_CONTEXT_PARAMETER_IR_NAME
        Regex("^[A-Za-z_][A-Za-z0-9_]*$").matches(MEASURED_CONTEXT_PARAMETER_IR_NAME) shouldEqual
            MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER
        context.type.qualifiedName() shouldEqual "kettle.sample.Logger"
    }

    @Test
    fun `parameter order is Context before ExtensionReceiver before Regular`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)

        val greet = module.allFunctions().named("greet")
        val contextIndex = greet.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val regularIndex = greet.parameters.indexOfFirst { it.kind == IrParameterKind.Regular }
        contextIndex shouldEqual MEASURED_CONTEXT_PARAMETER_INDEX
        contextIndex shouldBeLessThan regularIndex

        val greetTwo = module.allFunctions().named("greetTwo")
        val greetTwoRegularIndex = greetTwo.parameters.indexOfFirst { it.kind == IrParameterKind.Regular }
        val greetTwoContextIndices = greetTwo.parameters
            .withIndex()
            .filter { it.value.kind == IrParameterKind.Context }
            .map { it.index }
        greetTwoContextIndices.forAll { it shouldBeLessThan greetTwoRegularIndex }

        val described = module.allFunctions().named("described")
        val describedContextIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val describedReceiverIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.ExtensionReceiver }
        describedContextIndex shouldBeLessThan describedReceiverIndex
    }

    @Test
    fun `two context parameters preserve Kotlin source declaration order`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val greetTwo = module.allFunctions().named("greetTwo")
        val contextParams = greetTwo.parameters.filter { it.kind == IrParameterKind.Context }
        contextParams shouldHaveSize 2
        contextParams.map { it.name.asString() } shouldEqual listOf("logger", "extra")
    }

    @Test
    fun `a function with both a context parameter and an extension receiver carries exactly one of each`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val described = module.allFunctions().named("described")
        described.parameters.count { it.kind == IrParameterKind.Context } shouldEqual 1
        described.parameters.count { it.kind == IrParameterKind.ExtensionReceiver } shouldEqual 1
        val contextIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.Context }
        val receiverIndex = described.parameters.indexOfFirst { it.kind == IrParameterKind.ExtensionReceiver }
        contextIndex shouldBeLessThan receiverIndex
    }

    @Test
    fun `a plain function with the same first parameter type carries zero Context parameters -- negative control`() {
        val module = captureIrModule("Context.kt", CONTEXT_SOURCE)
        val plain = module.allFunctions().named("plain")
        plain.parameters.count { it.kind == IrParameterKind.Context } shouldEqual 0
        plain.parameters.count { it.kind == IrParameterKind.Regular } shouldEqual 2
    }
}
