package dev.kettle.plugin

import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.plugin.ir.regularParameters
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.Name
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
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
    private fun captureIrModule(fileName: String, source: String): IrModuleFragment {
        var captured: IrModuleFragment? = null
        val result = KettleCompilation.compile(fileName to source, onIrModule = { captured = it })
        check(result.success) { "reference compile failed:\n" + result.messages }
        return captured ?: error("onIrModule never fired for fixture $fileName")
    }

    private fun IrModuleFragment.allFunctions(): List<IrSimpleFunction> {
        val topLevel = files.flatMap { it.declarations }
        val classMembers = topLevel.filterIsInstance<IrClass>().flatMap { it.declarations }
        return (topLevel + classMembers).filterIsInstance<IrSimpleFunction>()
    }

    private fun List<IrSimpleFunction>.named(simpleName: String): IrSimpleFunction =
        firstOrNull { it.name.asString() == simpleName }
            ?: error("no function named $simpleName; found: " + map { it.name.asString() })

    /** Same `IrType -> qualified name` idiom `IrModuleExtractor.toKTypeRef` uses (test-side re-implementation,
     *  since that function is `private` in production code), matching `ContextParameterIrProbeTest`'s own copy. */
    private fun IrType.qualifiedName(): String {
        val classId = classOrNull?.owner?.classIdOrFail
            ?: error("$this: type has no class classifier")
        return "${classId.packageFqName.asString()}.${classId.relativeClassName.asString()}"
    }

    companion object {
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
        val elementType = param.varargElementType
        assertNotNull(elementType, "echo's vararg parameter must carry a non-null varargElementType")
        // MEASURED against the pinned kotlin-compiler:2.4.0.
        assertEquals("kotlin.String", elementType!!.qualifiedName())
        assertEquals("kotlin.Array", param.type.qualifiedName())
    }

    @Test
    fun `a vararg of a parametrized type carries the raw element classifier -- generic arguments erased`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoPairs")
            .regularParameters()
            .single { it.name.asString() == "pairs" }
        val elementType = param.varargElementType
        assertNotNull(elementType, "echoPairs's vararg parameter must carry a non-null varargElementType")
        // MEASURED: kotlin.Pair, not kotlin.Pair<String, Int> -- IrType itself still carries the generic
        // arguments (unread here), matching KmValueParameter's own documented "Type of the vararg value
        // parameter" contract.
        assertEquals("kotlin.Pair", elementType!!.qualifiedName())
        assertEquals("kotlin.Array", param.type.qualifiedName())
    }

    @Test
    fun `a vararg of a primitive element type is measured, not assumed`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("echoInts")
            .regularParameters()
            .single { it.name.asString() == "ns" }
        val elementType = param.varargElementType
        assertNotNull(elementType, "echoInts's vararg parameter must carry a non-null varargElementType")
        // MEASURED: the element type IR reports is kotlin.Int -- the parameter's own `type` is the
        // primitive-specialized kotlin.IntArray (not kotlin.Array<Int>), a JVM-ABI concern of `type`
        // alone, orthogonal to `varargElementType`.
        assertEquals("kotlin.Int", elementType!!.qualifiedName())
        assertEquals("kotlin.IntArray", param.type.qualifiedName())
    }

    @Test
    fun `an ordinary Array parameter at the same position carries no varargElementType -- negative control`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("countArray")
            .regularParameters()
            .single { it.name.asString() == "parts" }
        assertNull(param.varargElementType)
    }

    @Test
    fun `an ordinary non-array parameter carries no varargElementType -- negative control`() {
        val module = captureIrModule("Vararg.kt", VARARG_SOURCE)
        val param = module
            .allFunctions()
            .named("plain")
            .regularParameters()
            .single { it.name.asString() == "name" }
        assertNull(param.varargElementType)
    }

    @Test
    fun `IrModuleExtractor carries the vararg element type into KValueParam, null for non-vararg parameters`() {
        val result = KettleCompilation.compile("Vararg.kt" to VARARG_SOURCE)
        check(result.success) { "compilation failed:\n" + result.messages }
        val file = result.extractedModules
            .single()
            .files
            .single { it.fileName == Name("Vararg.kt") }

        val echo = file.topLevelFunctions.single { it.name == Name("echo") }
        assertEquals(KTypeRef.STRING, echo.valueParameters.single().varargElementType)

        val countArray = file.topLevelFunctions.single { it.name == Name("countArray") }
        assertNull(countArray.valueParameters.single().varargElementType)

        val plain = file.topLevelFunctions.single { it.name == Name("plain") }
        assertNull(plain.valueParameters.single().varargElementType)
    }
}
