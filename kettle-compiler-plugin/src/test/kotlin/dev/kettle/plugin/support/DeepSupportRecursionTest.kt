package dev.kettle.plugin.support

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000

private fun chainModule(depth: Int): KModule {
    val leaf = KClassDecl(packageName = NES("deep"), simpleName = NES("Leaf"), shape = KPlainClass())
    val outermost = (1..depth).fold(leaf) { inner, level ->
        KClassDecl(
            packageName = NES("deep"),
            simpleName = NES("N$level"),
            shape = KPlainClass(),
            nested = [inner],
        )
    }
    return KModule(files = [KFileDecl(packageName = NES("deep"), fileName = NES("Deep.kt"), classes = [outermost])])
}

private fun nestingDepth(root: KClassDecl): Int {
    var current = root
    var depth = 0
    while (current.nested.isNotEmpty()) {
        current = current.nested.single()
        depth++
    }
    return depth
}

class DeepSupportRecursionTest {
    @Test
    fun `allClasses flattens a nested class chain 20000 deep on a 256 KiB stack`() {
        val module = chainModule(DEPTH)
        onSmallStack(STACK_BYTES) {
            assertEquals(DEPTH + 1, allClasses([module]).size)
        }
    }

    @Test
    fun `KModuleNormalizer normalize keeps a nested class chain 20000 deep on a 256 KiB stack`() {
        val module = chainModule(DEPTH)
        onSmallStack(STACK_BYTES) {
            val normalized = KModuleNormalizer.normalize(module)
            assertEquals(DEPTH, nestingDepth(normalized.files.single().classes.single()))
        }
    }

    @Test
    fun `classIn finds the deepest class of a nested chain 20000 deep on a 256 KiB stack`() {
        val module = chainModule(DEPTH)
        onSmallStack(STACK_BYTES) {
            assertTrue(classIn(module, "Leaf").simpleName.toString() == "Leaf")
        }
    }
}
