package dev.kettle.plugin.support

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KModule
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail

fun captureIrModule(fileName: String, source: String): IrModuleFragment {
    var captured: IrModuleFragment? = null
    val result = KettleCompilation.compile(fileName to source, onIrModule = { captured = it })
    check(result.success) { "reference compile failed:\n" + result.messages }
    return captured ?: error("onIrModule never fired for fixture $fileName")
}

/** Every `IrSimpleFunction` reachable from [this]: top-level file declarations plus one level into class bodies. */
fun IrModuleFragment.allFunctions(): List<IrSimpleFunction> {
    val topLevel = files.flatMap { it.declarations }
    val classMembers = topLevel.filterIsInstance<IrClass>().flatMap { it.declarations }
    return (topLevel + classMembers).filterIsInstance<IrSimpleFunction>()
}

fun List<IrSimpleFunction>.named(simpleName: String): IrSimpleFunction =
    firstOrNull { it.name.asString() == simpleName }
        ?: error("no function named $simpleName; found: " + map { it.name.asString() })

/**
 * The same `IrType -> qualified name` idiom `IrModuleExtractor.toKTypeRef` already uses
 * (`classOrNull!!.owner.classIdOrFail`), re-implemented here (test-side) since that function is
 * `private` in production code -- not invented from scratch.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
fun IrType.qualifiedName(): String {
    val classId = classOrNull?.owner?.classIdOrFail ?: error("$this: type has no class classifier")
    return "${classId.packageFqName}.${classId.relativeClassName}"
}

fun allClasses(modules: List<KModule>): List<KClassDecl> {
    fun flatten(c: KClassDecl): List<KClassDecl> = listOf(c) + c.nested.flatMap(::flatten)
    return modules.flatMap { it.files }.flatMap { it.classes }.flatMap(::flatten)
}
