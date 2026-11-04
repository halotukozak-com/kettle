package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FreshNamesTest {
    @Test
    fun `the base itself is returned when nothing collides`() {
        assertEquals("outer", freshName("outer", []))
    }

    @Test
    fun `one underscore is appended when the base alone is taken`() {
        assertEquals("outer_", freshName("outer", ["outer"]))
    }

    @Test
    fun `two underscores are appended when the base and its single suffix are both taken`() {
        assertEquals("outer__", freshName("outer", ["outer", "outer_"]))
    }

    @Test
    fun `only the exact base being taken forces a suffix`() {
        assertEquals("outer", freshName("outer", ["outer_", "x"]))
    }

    @Test
    fun `OUTER_BASE_NAME is the literal outer`() {
        assertEquals("outer", OUTER_BASE_NAME)
    }
}
