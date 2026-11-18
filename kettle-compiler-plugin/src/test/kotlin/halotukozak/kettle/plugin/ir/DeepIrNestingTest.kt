package halotukozak.kettle.plugin.ir

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.plugin.support.captureIrModule
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.name.Name
import org.junit.jupiter.api.Test

private const val STACK_BYTES = 262144L
private const val TYPE_DEPTH = 20000
private const val NESTED_DEPTH = 2000

//language=kotlin
private val SOURCE = """
    package deep
    class Box<T>
    class Holder { fun probe(b: Box<Int>): Int = 1 }
    class Spine
""".trimIndent()

class DeepIrNestingTest {
    private fun IrModuleFragment.classNamed(name: String): IrClass = files
        .single()
        .declarations
        .filterIsInstance<IrClass>()
        .single { it.name.asString() == name }

    @Test
    fun `an IrType nested through type arguments 20000 deep converts on a 256 KiB stack`() {
        val module = captureIrModule("Deep.kt", SOURCE)
        val box = module.classNamed("Box")
        val probe = module
            .classNamed("Holder")
            .declarations
            .filterIsInstance<IrSimpleFunction>()
            .single { it.name.asString() == "probe" }
        val parameter = probe.regularParameters().single()
        val innermost = (parameter.type as IrSimpleType)
            .arguments
            .single()
            .typeOrNull
            .shouldNotBeNull()
        var deep = innermost
        repeat(TYPE_DEPTH) { deep = box.symbol.typeWith(deep) }
        parameter.type = deep

        onSmallStack(STACK_BYTES) {
            val file = IrModuleExtractor().extract(module).files.single()
            val holder = file.classes.single { it.simpleName.toString() == "Holder" }
            var type: KTypeRef = holder.functions
                .single()
                .valueParameters
                .single()
                .type
            var depth = 0
            while (type.typeArguments.isNotEmpty()) {
                type = type.typeArguments.single()
                depth++
            }
            depth shouldEqual TYPE_DEPTH
            type.simpleName.toString() shouldEqual "Int"
        }
    }

    @Test
    fun `a nested class chain 2000 deep extracts on a 256 KiB stack`() {
        val module = captureIrModule("Deep.kt", SOURCE)
        val spine = module.classNamed("Spine")
        var child: IrClass? = null
        for (level in NESTED_DEPTH downTo 1) {
            val level = spine.factory.buildClass { name = Name.identifier("N$level") }
            level.parent = spine
            child?.let { level.declarations += it }
            child = level
        }
        spine.declarations += child.shouldNotBeNull()

        onSmallStack(STACK_BYTES) {
            val file = IrModuleExtractor().extract(module).files.single()
            var current: KClassDecl = file.classes.single { it.simpleName.toString() == "Spine" }
            var depth = 0
            while (current.nested.isNotEmpty()) {
                current = current.nested.single()
                depth++
            }
            depth shouldEqual NESTED_DEPTH
        }
    }
}
