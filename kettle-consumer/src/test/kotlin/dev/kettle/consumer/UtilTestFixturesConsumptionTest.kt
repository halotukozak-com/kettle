package dev.kettle.consumer

import dev.kettle.util.assertThrows
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class UtilTestFixturesConsumptionTest {
    @Test
    fun `kettle-util test fixtures assertThrows is callable from this module`() {
        val thrown = assertThrows<NumberFormatException> { "kettle".toInt() }
        thrown.message.orEmpty() shouldContain "kettle"
    }
}
