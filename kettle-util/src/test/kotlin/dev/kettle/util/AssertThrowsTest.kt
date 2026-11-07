package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AssertThrowsTest {
    @Test
    fun `returns the thrown exception instance`() {
        val boom = IllegalStateException("boom")
        assertSame(boom, assertThrows<IllegalStateException> { throw boom })
    }

    @Test
    fun `accepts a subtype of the expected type`() {
        val thrown = assertThrows<RuntimeException> { throw IllegalArgumentException("sub") }
        assertTrue(thrown is IllegalArgumentException)
        assertTrue("sub" == thrown.message)
    }

    @Test
    fun `fails when nothing is thrown`() {
        val failure = assertInstanceOf(
            AssertionFailedError::class.java,
            runCatching { assertThrows<IllegalStateException> { 42 } }.exceptionOrNull(),
        )
        assertTrue("nothing was thrown" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `fails when a different type is thrown`() {
        val boom = IllegalArgumentException("wrong")
        val failure = assertInstanceOf(
            AssertionFailedError::class.java,
            runCatching { assertThrows<IllegalStateException> { throw boom } }.exceptionOrNull(),
        )
        assertSame(boom, failure.cause)
    }

    @Test
    fun `accepts a lambda ending in a non-Unit expression`() {
        val thrown = assertThrows<NumberFormatException> { "kettle".toInt() }
        assertTrue("kettle" in thrown.message.orEmpty())
        assertThrows<NumberFormatException> { "kettle".toInt() }
    }
}
