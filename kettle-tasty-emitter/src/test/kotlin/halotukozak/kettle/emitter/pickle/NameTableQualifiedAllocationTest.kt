package halotukozak.kettle.emitter.pickle

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeLessThan
import org.junit.jupiter.api.Test

/** Interning a dotted name must allocate in proportion to its length, not to the square of its segment count. */
class NameTableQualifiedAllocationTest {
    private fun allocationFor(segments: Int): Long {
        val dottedName = NES(List(segments) { "a" }.joinToString("."))
        var bytes = 0L
        onSmallStack(STACK_BYTES) {
            bytes = allocatedBytes { NameTableWriter().qualified(dottedName) }
        }
        return bytes
    }

    @Test
    fun `allocation at most doubles with the segment count`() {
        val allocations = listOf(2_500, 5_000, 10_000).map(::allocationFor)
        for ((smaller, larger) in allocations.zipWithNext()) {
            withClue("allocation $smaller then $larger bytes for a doubled segment count") {
                (larger.toDouble() / smaller) shouldBeLessThan MAX_RATIO_PER_DOUBLING
            }
        }
    }

    @Test
    fun `a name 20000 segments deep allocates under 40 MB`() {
        val bytes = allocationFor(20_000)
        withClue("allocated $bytes bytes") { bytes shouldBeLessThan MAX_BYTES_AT_20000 }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val MAX_RATIO_PER_DOUBLING = 2.2
        const val MAX_BYTES_AT_20000 = 40_000_000L
    }
}
