package halotukozak.kettle.util

import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class FreshNamesTest {
    @Test
    fun `the base itself is returned when nothing collides`() {
        freshName(NES("outer"), []) shouldEqual NES("outer")
    }

    @Test
    fun `one underscore is appended when the base alone is taken`() {
        freshName(NES("outer"), [NES("outer")]) shouldEqual NES("outer_")
    }

    @Test
    fun `two underscores are appended when the base and its single suffix are both taken`() {
        freshName(NES("outer"), [NES("outer"), NES("outer_")]) shouldEqual NES("outer__")
    }

    @Test
    fun `only the exact base being taken forces a suffix`() {
        freshName(NES("outer"), [NES("outer_"), NES("x")]) shouldEqual NES("outer")
    }

    @Test
    fun `OUTER_BASE_NAME is the literal outer`() {
        OUTER_BASE_NAME shouldEqual NES("outer")
    }
}
