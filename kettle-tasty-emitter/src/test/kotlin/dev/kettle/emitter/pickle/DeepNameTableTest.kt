package dev.kettle.emitter.pickle

import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DeepNameTableTest {
    @Test
    fun `qualified interns a dotted name 20000 segments deep on a 256 KiB stack`() {
        val dottedName = NES(List(DEPTH) { "a" }.joinToString("."))
        onSmallStack(STACK_BYTES) {
            val writer = NameTableWriter()
            writer.qualified(dottedName)
            assertEquals(DEPTH + 1, writer.size)
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 20_000
    }
}
