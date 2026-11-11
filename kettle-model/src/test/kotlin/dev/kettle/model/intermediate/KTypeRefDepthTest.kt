package dev.kettle.model.intermediate

import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class KTypeRefDepthTest {
    @Test
    fun `toString follows a type-argument chain 5000 deep on a 256 KiB stack`() {
        val leaf = KTypeRef(NES("p"), NES("Leaf"))
        val ref = (1..DEPTH).fold(leaf) { argument, _ -> KTypeRef(NES("p"), NES("A"), typeArguments = [argument]) }
        onSmallStack(STACK_BYTES) {
            assertEquals("p.A<".repeat(DEPTH) + "p.Leaf" + ">".repeat(DEPTH), ref.toString())
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 5000
