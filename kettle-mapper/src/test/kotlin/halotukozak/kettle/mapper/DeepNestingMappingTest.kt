package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test

class DeepNestingMappingTest {
    private val mapper = KotlinToScala3Mapper()

    @Test
    fun `referencesTypeParam finds a parameter at the end of a type-argument chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.typeParameter(NES("T")))
        onSmallStack(STACK_BYTES) {
            context(mapper) {
                ref.referencesTypeParam(NES("T")).shouldBeTrue()
                ref.referencesTypeParam(NES("U")).shouldBeFalse()
            }
        }
    }

    @Test
    fun `referencesOtherTypeParam finds another parameter at the end of a chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.typeParameter(NES("T")))
        onSmallStack(STACK_BYTES) {
            context(mapper) {
                ref.referencesOtherTypeParam(NES("U")).shouldBeTrue()
                ref.referencesOtherTypeParam(NES("T")).shouldBeFalse()
            }
        }
    }

    private fun deepList(depth: Int, leaf: KTypeRef): KTypeRef = (1..depth).fold(leaf) { argument, _ ->
        KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [argument])
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
