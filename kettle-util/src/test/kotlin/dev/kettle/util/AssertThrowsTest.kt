package dev.kettle.util

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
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
        thrown.shouldBeInstanceOf<IllegalArgumentException>()
        thrown.message shouldBe "sub"
    }

    @Test
    fun `fails when nothing is thrown`() {
        val failure = assertThrows<AssertionFailedError> {
            assertThrows<IllegalStateException> { 42 }
        }
        failure.message.orEmpty() shouldContain "nothing was thrown"
    }

    @Test
    fun `fails when a different type is thrown`() {
        val boom = IllegalArgumentException("wrong")
        val failure = assertThrows<AssertionFailedError> {
            assertThrows<IllegalStateException> { throw boom }
        }
        assertSame(boom, failure.cause)
    }

    @Test
    fun `accepts a lambda ending in a non-Unit expression`() {
        val thrown = assertThrows<NumberFormatException> { "kettle".toInt() }
        thrown.message.orEmpty() shouldContain "kettle"
        assertThrows<NumberFormatException> { "kettle".toInt() }
    }
}
