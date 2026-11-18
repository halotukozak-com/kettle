package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.plugin.ir.regularParameters
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.allFunctions
import halotukozak.kettle.plugin.support.captureIrModule
import halotukozak.kettle.plugin.support.named
import halotukozak.kettle.plugin.support.qualifiedName
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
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
        val elementType = param.varargElementType.shouldNotBeNull()
        // MEASURED against the pinned kotlin-compiler:2.4.0.
        elementType.qualifiedName() shouldEqual "kotlin.String"
        param.type.qualifiedName() shouldEqual "kotlin.Array"
    }

    @Test
    fun `a vararg of a parametrized type carries the raw element classifier -- generic arguments erased`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoPairs")
            .regularParameters()
            .single { it.name.asString() == "pairs" }
        val elementType = param.varargElementType.shouldNotBeNull()
        // MEASURED: kotlin.Pair, not kotlin.Pair<String, Int> -- IrType itself still carries the generic
        // arguments (unread here), matching KmValueParameter's own documented "Type of the vararg value
        // parameter" contract.
        elementType.qualifiedName() shouldEqual "kotlin.Pair"
        param.type.qualifiedName() shouldEqual "kotlin.Array"
    }

    @Test
    fun `a vararg of a primitive element type is measured, not assumed`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoInts")
            .regularParameters()
            .single { it.name.asString() == "ns" }
        val elementType = param.varargElementType.shouldNotBeNull()
        // MEASURED: the element type IR reports is kotlin.Int -- the parameter's own `type` is the
        // primitive-specialized kotlin.IntArray (not kotlin.Array<Int>), a JVM-ABI concern of `type`
        // alone, orthogonal to `varargElementType`.
        elementType.qualifiedName() shouldEqual "kotlin.Int"
        param.type.qualifiedName() shouldEqual "kotlin.IntArray"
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
        result.shouldCompile()
        val file = result.extractedModules
            .single()
            .files
            .single { it.fileName == NES("Vararg.kt") }

        val echo = file.topLevelFunctions.single { it.name == NES("echo") }
        echo.valueParameters.single().varargElementType shouldEqual KTypeRef.STRING

        val countArray = file.topLevelFunctions.single { it.name == NES("countArray") }
        countArray.valueParameters
            .single()
            .varargElementType
            .shouldBeNull()

        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        plain.valueParameters
            .single()
            .varargElementType
            .shouldBeNull()
    }
}
