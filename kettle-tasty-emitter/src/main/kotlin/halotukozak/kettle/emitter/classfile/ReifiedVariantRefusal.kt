package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule

/**
 * This module with every reified function in [refused] marked as having markers the variant rewrite cannot
 * replay, so the mapper refuses it with a located diagnostic instead of declaring a variant that has no body.
 */
public fun KModule.refusingReifiedVariants(refused: List<RuntimeBackingPass.RefusedReifiedHost>): KModule {
    val hosts = refused.map { it.owner to it.name }.toSet()
    return refusingReifiedVariantsOf { function ->
        val owner = function.jvmOwnerInternalName
        owner != null && owner to (function.jvmMethodName ?: function.name) in hosts
    }
}

/**
 * This module with no reified function declaring an evidence-taking variant: what the compiler plugin emits as the
 * fallback of a unit, for when the bytecode rewrite later refuses a variant the plugin declared.
 */
public fun KModule.refusingEveryReifiedVariant(): KModule = refusingReifiedVariantsOf { true }

private fun KModule.refusingReifiedVariantsOf(isRefused: (KFunctionDecl) -> Boolean): KModule {
    fun KFunctionDecl.refused(): KFunctionDecl = if (isRefused(this)) copy(reifiedMarkersAreSimple = false) else this

    fun KClassDecl.refused(): KClassDecl =
        copy(functions = functions.map { it.refused() }, nested = nested.map { it.refused() })

    return copy(
        files = files.map { file ->
            file.copy(
                classes = file.classes.map { it.refused() },
                topLevelFunctions = file.topLevelFunctions.map { it.refused() },
            )
        },
    )
}
