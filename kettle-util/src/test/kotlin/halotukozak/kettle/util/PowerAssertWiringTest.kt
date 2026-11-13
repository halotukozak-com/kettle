package halotukozak.kettle.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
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
        val failure = shouldThrow<AssertionError> {
            assert(x == y)
        }
        val message = failure.message.orEmpty()
        message shouldContain "x == y"
        message shouldContain "1"
        message shouldContain "2"
    }
}
