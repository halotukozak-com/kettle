package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FreshNamesTest {
    @Test
    fun `the base itself is returned when nothing collides`() {
        assertEquals(NES("outer"), freshName(NES("outer"), []))
    }

    @Test
    fun `one underscore is appended when the base alone is taken`() {
        assertEquals(NES("outer_"), freshName(NES("outer"), [NES("outer")]))
    }

    @Test
    fun `two underscores are appended when the base and its single suffix are both taken`() {
        assertEquals(NES("outer__"), freshName(NES("outer"), [NES("outer"), NES("outer_")]))
    }

    @Test
    fun `only the exact base being taken forces a suffix`() {
        assertEquals(NES("outer"), freshName(NES("outer"), [NES("outer_"), NES("x")]))
    }

    @Test
    fun `OUTER_BASE_NAME is the literal outer`() {
        assertEquals(NES("outer"), OUTER_BASE_NAME)
    }
}
