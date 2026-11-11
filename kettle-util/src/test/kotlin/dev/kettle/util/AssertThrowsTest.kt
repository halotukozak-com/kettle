package dev.kettle.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AssertThrowsTest {
    @Test
    fun `returns the thrown exception instance`() {
        val boom = IllegalStateException("boom")
        assertThrows<IllegalStateException> { throw boom } shouldBeSameInstanceAs boom
    }

    @Test
    fun `accepts a subtype of the expected type`() {
        val thrown = assertThrows<RuntimeException> { throw IllegalArgumentException("sub") }
        thrown.shouldBeInstanceOf<IllegalArgumentException>()
        thrown.message shouldBe "sub"
    }

    @Test
    fun `fails when nothing is thrown`() {
        val failure = shouldThrow<AssertionFailedError> {
            assertThrows<IllegalStateException> { 42 }
        }
        failure.message.orEmpty() shouldContain "no exception was thrown"
    }

    @Test
    fun `fails when a different type is thrown`() {
        val boom = IllegalArgumentException("wrong")
        val failure = shouldThrow<AssertionFailedError> {
            assertThrows<IllegalStateException> { throw boom }
        }
        failure.cause shouldBeSameInstanceAs boom
    }

    @Test
    fun `accepts a lambda ending in a non-Unit expression`() {
        val thrown = assertThrows<NumberFormatException> { "kettle".toInt() }
        thrown.message.orEmpty() shouldContain "kettle"
        assertThrows<NumberFormatException> { "kettle".toInt() }
    }
}
