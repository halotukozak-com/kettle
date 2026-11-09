package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AssertIsTest {
    @Test
    fun `returns the value narrowed to the reified type`() {
        val value: Any = "kettle"
        val narrowed: String = value.assertIs<String>()
        assertEquals("kettle", narrowed)
    }

    @Test
    fun `accepts a subtype of the expected type`() {
        val value: Any = IllegalArgumentException("sub")
        val narrowed: RuntimeException = value.assertIs<RuntimeException>()
        assertTrue(narrowed is IllegalArgumentException)
    }

    @Test
    fun `fails with a readable message when the value is a different type`() {
        val failure = assertThrows<AssertionFailedError> {
            (42 as Any).assertIs<String>()
        }
        assertTrue("String" in failure.message.orEmpty(), failure.message)
        assertTrue("Int" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `fails with a readable message when the value is null`() {
        val failure = assertThrows<AssertionFailedError> {
            (null as Any?).assertIs<String>()
        }
        assertTrue("null" in failure.message.orEmpty(), failure.message)
    }
}
