package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Characterization tests for `reason`/`assume(pred){}`/`nn{}`/`abort{}`/`success`, including nesting
 * `reason` inside `nullable` and vice versa. Written BEFORE the `context(...)`-to-receiver-based rewrite
 * (75-03) to pin the CURRENT observable behaviour. Deliberately uses only call-site syntax -- never
 * declares `context(...)` itself -- so this same source compiles unchanged against both the old and the
 * new implementation.
 */
class ReasonTest {
    @Test
    fun `reason returns null when nothing fails`() {
        assertNull(reason { })
    }

    @Test
    fun `reason returns the diagnostic when assume fails`() {
        assertEquals("bad", reason { assume(false) { "bad" } })
    }

    @Test
    fun `reason returns the diagnostic when abort is called directly`() {
        assertEquals("x", reason { abort { "x" } })
    }

    @Test
    fun `reason returns null when success is called`() {
        assertNull(reason { success() })
    }

    @Test
    fun `reason's nn returns the diagnostic when the receiver is null`() {
        assertEquals("missing", reason { (null as String?).nn { "missing" } })
    }

    @Test
    fun `reason's assume does not fail when the predicate is true`() {
        assertNull(reason { assume(true) { "never" } })
    }

    @Test
    fun `assume's diagnostic lambda is not invoked when the predicate is true`() {
        var invocations = 0
        reason {
            assume(true) {
                invocations++
                "never"
            }
        }
        assertEquals(0, invocations)
    }

    @Test
    fun `a nested reason's own failure is caught by that inner reason, not propagated outward`() {
        assertEquals("inner", nullable { reason { assume(false) { "inner" } } })
    }

    @Test
    fun `nullable can assume on a nested reason's null result and keep going`() {
        assertEquals(7, nullable { val r = reason { }; assume(r == null); 7 })
    }

    @Test
    fun `reason can run a nested nullable block and then abort on its own terms`() {
        assertEquals("after", reason { nullable { assume(false) }; abort { "after" } })
    }
}
