package halotukozak.kettle.util

import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThan
import org.junit.jupiter.api.Test

class AllocatedBytesTest {
    @Test
    fun `reports at least the size of a 1 MiB array allocated in the block and less than twice that`() {
        var sink = 0
        val bytes = allocatedBytes { sink += ByteArray(MIB).size }
        bytes shouldBeGreaterThanOrEqual MIB.toLong()
        bytes shouldBeLessThan 2L * MIB
        check(sink > 0)
    }

    @Test
    fun `reports less than 64 KiB for an empty block`() {
        allocatedBytes { } shouldBeLessThan 64L * 1024
    }

    private companion object {
        const val MIB = 1024 * 1024
    }
}
