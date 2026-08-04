package dev.kettle.plugin.ir

import dev.kettle.model.intermediate.KModule
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

/**
 * Reads a finished Kotlin IR module into the language-neutral [KModule] the mapper consumes.
 *
 * STUB for 03-04 Task 1 — real extraction (classes, generics, objects/companions, top-level
 * declarations) lands in Task 2 of this plan. Deliberately returns an empty module so
 * [dev.kettle.plugin.KettleIrGenerationExtension] has something to call while the registrar/service-loader
 * wiring is proven end to end.
 */
class IrModuleExtractor {
    fun extract(module: IrModuleFragment): KModule = KModule(files = emptyList())
}
