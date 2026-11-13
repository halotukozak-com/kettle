package halotukozak.kettle.consumer

import halotukozak.kettle.util.onSmallStack
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class UtilTestFixturesConsumptionTest {
    @Test
    fun `kettle-util test fixtures onSmallStack is callable from this module`() {
        val thrown = shouldThrow<NumberFormatException> { onSmallStack(1L shl 20) { val _ = "kettle".toInt() } }
        thrown.message.orEmpty() shouldContain "kettle"
    }
}
