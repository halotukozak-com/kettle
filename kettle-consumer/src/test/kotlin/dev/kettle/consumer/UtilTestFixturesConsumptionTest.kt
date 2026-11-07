package dev.kettle.consumer

import dev.kettle.util.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UtilTestFixturesConsumptionTest {
    @Test
    fun `kettle-util test fixtures assertThrows is callable from this module`() {
        val thrown = assertThrows<NumberFormatException> { "kettle".toInt() }
        assertTrue("kettle" in thrown.message.orEmpty(), thrown.message)
    }
}
