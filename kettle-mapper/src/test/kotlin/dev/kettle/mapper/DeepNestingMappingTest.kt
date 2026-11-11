package dev.kettle.mapper

import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DeepNestingMappingTest {
    private val mapper = KotlinToScala3Mapper()

    @Test
    fun `referencesTypeParam finds a parameter at the end of a type-argument chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.typeParameter(NES("T")))
        onSmallStack(STACK_BYTES) {
            context(mapper) {
                assertTrue(ref.referencesTypeParam(NES("T")))
                assertFalse(ref.referencesTypeParam(NES("U")))
            }
        }
    }

    @Test
    fun `referencesOtherTypeParam finds another parameter at the end of a chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.typeParameter(NES("T")))
        onSmallStack(STACK_BYTES) {
            context(mapper) {
                assertTrue(ref.referencesOtherTypeParam(NES("U")))
                assertFalse(ref.referencesOtherTypeParam(NES("T")))
            }
        }
    }

    private fun deepList(depth: Int, leaf: KTypeRef): KTypeRef =
        (1..depth).fold(leaf) { argument, _ ->
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [argument])
        }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
