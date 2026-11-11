package dev.kettle.model.scala3

import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class Scala3TypeRefDepthTest {
    private val root = Scala3TypeRef(NES("p"), NES("Root"))

    @Test
    fun `dottedName follows an owner chain 5000 deep on a 256 KiB stack`() {
        val ref = (1..DEPTH).fold(root) { owner, _ -> Scala3TypeRef.Nested(owner, NES("a")) }
        onSmallStack(STACK_BYTES) {
            assertEquals("p.Root" + ".a".repeat(DEPTH), ref.dottedName.toString())
        }
    }

    @Test
    fun `toString follows a type-argument chain 5000 deep on a 256 KiB stack`() {
        val leaf = Scala3TypeRef(NES("p"), NES("Leaf"))
        val ref = (1..DEPTH).fold(leaf) { argument, _ -> Scala3TypeRef(NES("p"), NES("A"), typeArguments = [argument]) }
        onSmallStack(STACK_BYTES) {
            assertEquals("p.A[".repeat(DEPTH) + "p.Leaf" + "]".repeat(DEPTH), ref.toString())
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 5000
