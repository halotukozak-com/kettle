package dev.kettle.plugin

import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.plugin.ir.regularParameters
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.allFunctions
import dev.kettle.plugin.support.captureIrModule
import dev.kettle.plugin.support.named
import dev.kettle.plugin.support.qualifiedName
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.ir.types.IrType
import org.junit.jupiter.api.Test

/**
 * Measures the real Kotlin IR shape of a `vararg` value parameter against the pinned
 * `kotlin-compiler:2.4.0` -- `IrValueParameter.varargElementType` is non-null exactly when the parameter
 * is `vararg`, and hands back the ELEMENT type directly (`String`, not `Array<out String>`), mirroring
 * `ContextParameterIrProbeTest`'s own "capture IR, freeze measured facts" template.
 *
 * The second test additionally drives the real extraction pipeline (`IrModuleExtractor`, via
 * `KettleCompilation.compile`) to pin the model-level shape `KValueParam.varargElementType` must carry --
 * this fails to COMPILE until Task 2 adds that field (the RED signal for this task).
 */
class VarargIrProbeTest {
    companion {
        //language=kotlin
        private val VARARG_SOURCE = """
            package kettle.probe

            fun echo(vararg parts: String): Int = parts.size
            fun echoPairs(vararg pairs: Pair<String, Int>): Int = pairs.size
            fun echoInts(vararg ns: Int): Int = ns.size
            fun countArray(parts: Array<String>): Int = parts.size
            fun plain(name: String): Int = name.length
        """.trimIndent()
    }

    @Test
    fun `a vararg parameter's varargElementType is the element type, not the array shape`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echo")
            .regularParameters()
            .single { it.name.asString() == "parts" }
        val elementType = withClue("echo's vararg parameter must carry a non-null varargElementType") {
            param.varargElementType.shouldNotBeNull()
        }
        // MEASURED against the pinned kotlin-compiler:2.4.0.
        elementType.qualifiedName() shouldBe "kotlin.String"
        param.type.qualifiedName() shouldBe "kotlin.Array"
    }

    @Test
    fun `a vararg of a parametrized type carries the raw element classifier -- generic arguments erased`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoPairs")
            .regularParameters()
            .single { it.name.asString() == "pairs" }
        val elementType = withClue("echoPairs's vararg parameter must carry a non-null varargElementType") {
            param.varargElementType.shouldNotBeNull()
        }
        // MEASURED: kotlin.Pair, not kotlin.Pair<String, Int> -- IrType itself still carries the generic
        // arguments (unread here), matching KmValueParameter's own documented "Type of the vararg value
        // parameter" contract.
        elementType.qualifiedName() shouldBe "kotlin.Pair"
        param.type.qualifiedName() shouldBe "kotlin.Array"
    }

    @Test
    fun `a vararg of a primitive element type is measured, not assumed`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoInts")
            .regularParameters()
            .single { it.name.asString() == "ns" }
        val elementType = withClue("echoInts's vararg parameter must carry a non-null varargElementType") {
            param.varargElementType.shouldNotBeNull()
        }
        // MEASURED: the element type IR reports is kotlin.Int -- the parameter's own `type` is the
        // primitive-specialized kotlin.IntArray (not kotlin.Array<Int>), a JVM-ABI concern of `type`
        // alone, orthogonal to `varargElementType`.
        elementType.qualifiedName() shouldBe "kotlin.Int"
        param.type.qualifiedName() shouldBe "kotlin.IntArray"
    }

    @Test
    fun `an ordinary Array parameter at the same position carries no varargElementType -- negative control`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("countArray")
            .regularParameters()
            .single { it.name.asString() == "parts" }
        param.varargElementType.shouldBeNull()
    }

    @Test
    fun `an ordinary non-array parameter carries no varargElementType -- negative control`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("plain")
            .regularParameters()
            .single { it.name.asString() == "name" }
        param.varargElementType.shouldBeNull()
    }

    @Test
    fun `IrModuleExtractor carries the vararg element type into KValueParam, null for non-vararg parameters`() {
        val result = KettleCompilation.compile("Vararg.kt" to VARARG_SOURCE)
        check(result.success) { "compilation failed:\n" + result.messages }
        val file = result.extractedModules
            .single()
            .files
            .single { it.fileName == NES("Vararg.kt") }

        val echo = file.topLevelFunctions.single { it.name == NES("echo") }
        echo.valueParameters.single().varargElementType shouldBe KTypeRef.STRING

        val countArray = file.topLevelFunctions.single { it.name == NES("countArray") }
        countArray.valueParameters.single().varargElementType.shouldBeNull()

        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        plain.valueParameters.single().varargElementType.shouldBeNull()
    }
}
