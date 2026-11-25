package halotukozak.kettle.plugin.support

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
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
            allClasses([module]) shouldHaveSize DEPTH + 1
        }
    }

    @Test
    fun `KModuleNormalizer normalize keeps a nested class chain 20000 deep on a 256 KiB stack`() {
        val module = chainModule(DEPTH)
        onSmallStack(STACK_BYTES) {
            val normalized = KModuleNormalizer.normalize(module)
            nestingDepth(
                normalized.files
                    .single()
                    .classes
                    .single(),
            ) shouldEqual DEPTH
        }
    }

    @Test
    fun `classIn finds the deepest class of a nested chain 20000 deep on a 256 KiB stack`() {
        val module = chainModule(DEPTH)
        onSmallStack(STACK_BYTES) {
            classIn(module, "Leaf").simpleName.toString() shouldEqual "Leaf"
        }
    }
}
