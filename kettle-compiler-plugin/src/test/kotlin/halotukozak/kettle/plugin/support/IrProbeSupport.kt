package halotukozak.kettle.plugin.support

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KModule
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail

fun captureIrModule(fileName: String, source: String): IrModuleFragment {
    var captured: IrModuleFragment? = null
    val result = KettleCompilation.compile(fileName to source, onIrModule = { captured = it })
    result.shouldCompile()
    return withClue("onIrModule never fired for fixture $fileName") { captured.shouldNotBeNull() }
}

/** Every `IrSimpleFunction` reachable from [this]: top-level file declarations plus one level into class bodies. */
fun IrModuleFragment.allFunctions(): List<IrSimpleFunction> {
    val topLevel = files.flatMap { it.declarations }
    val classMembers = topLevel.filterIsInstance<IrClass>().flatMap { it.declarations }
    return (topLevel + classMembers).filterIsInstance<IrSimpleFunction>()
}

fun List<IrSimpleFunction>.named(simpleName: String): IrSimpleFunction =
    withClue({ "no function named $simpleName; found: " + map { it.name.asString() } }) {
        firstOrNull { it.name.asString() == simpleName }.shouldNotBeNull()
    }

/**
 * The same `IrType -> qualified name` idiom `IrModuleExtractor.toKTypeRef` already uses
 * (`classOrNull!!.owner.classIdOrFail`), re-implemented here (test-side) since that function is
 * `private` in production code -- not invented from scratch.
 */
fun IrType.qualifiedName(): String {
    val classId =
        withClue({ "$this: type has no class classifier" }) { classOrNull?.owner?.classIdOrFail.shouldNotBeNull() }
    return "${classId.packageFqName}.${classId.relativeClassName}"
}

fun allClasses(modules: List<KModule>): List<KClassDecl> {
    val flatten = DeepRecursiveFunction<KClassDecl, List<KClassDecl>> { c ->
        listOf(c) + c.nested.flatMap { callRecursive(it) }
    }
    return modules.flatMap { it.files }.flatMap { it.classes }.flatMap { flatten(it) }
}
