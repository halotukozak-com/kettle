package halotukozak.kettle.emitter.pickle

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DeepNameTableTest {
    @Test
    fun `qualified interns a dotted name 20000 segments deep on a 256 KiB stack`() {
        val dottedName = NES(List(DEPTH) { "a" }.joinToString("."))
        onSmallStack(STACK_BYTES) {
            val writer = NameTableWriter()
            writer.qualified(dottedName)
            writer.size shouldBe DEPTH + 1
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 20_000
    }
}
