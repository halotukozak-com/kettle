package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Proves the Power Assert compiler plugin (`build.gradle.kts`'s `powerAssert {}` block) is actually wired
 * for this module's test source: a plain `assert(...)` failure must report the real sub-expression values,
 * not Kotlin's bare default "Assertion failed" message. If this test ever starts failing with that bare
 * message, the plugin stopped applying to this source set.
 */
class PowerAssertWiringTest {
    @Test
    fun `a plain assert failure reports the actual sub-expression values`() {
        val x: Any = 1
        val y: Any = 2
        val failure = assertThrows<AssertionError> {
            assert(x == y)
        }
        val message = failure.message.orEmpty()
        assertTrue("x == y" in message, message)
        assertTrue("1" in message, message)
        assertTrue("2" in message, message)
    }
}
