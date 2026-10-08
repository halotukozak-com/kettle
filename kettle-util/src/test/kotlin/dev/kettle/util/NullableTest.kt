package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Characterization tests for `nullable`/`breakable`/`assume`/`assumeNotNull`/`nn`/`abort`/`getOrAbort`.
 * Written BEFORE the `context(...)`-to-receiver-based rewrite (75-03) to pin the CURRENT observable
 * behaviour. Deliberately uses only call-site syntax (`nullable { ... }`, `x.nn()`, `assume(...)`) --
 * never declares `context(...)` itself -- so this same source compiles unchanged against both the old
 * and the new implementation.
 */
class NullableTest {
    @Test
    fun `nullable returns the block's value when no assumption fails`() {
        assertEquals(42, nullable { 42 })
    }

    @Test
    fun `nullable returns null when assume fails`() {
        assertNull(nullable { assume(false); 1 })
    }

    @Test
    fun `nullable returns the block's value when assume passes`() {
        assertEquals(1, nullable { assume(true); 1 })
    }

    @Test
    fun `assumeNotNull returns null from nullable when the value is null`() {
        assertNull(nullable { assumeNotNull(null as String?) })
    }

    @Test
    fun `assumeNotNull returns the value when it is not null`() {
        assertEquals("a", nullable { assumeNotNull("a") })
    }

    @Test
    fun `nn returns null from nullable when the receiver is null`() {
        assertNull(nullable { (null as String?).nn() })
    }

    @Test
    fun `nn returns the non-null receiver otherwise`() {
        assertEquals(1, nullable { "x".nn().length })
    }

    @Test
    fun `abort makes nullable return null`() {
        assertNull(nullable { abort() })
    }

    @Test
    fun `getOrAbort returns null from nullable on a failed Result`() {
        assertNull(nullable { Result.failure<Int>(RuntimeException()).getOrAbort() })
    }

    @Test
    fun `getOrAbort returns the success value of a successful Result`() {
        assertEquals(3, nullable { Result.success(3).getOrAbort() })
    }

    @Test
    fun `breakable stops executing the block at abort, keeping prior side-effects`() {
        val list = mutableListOf<Int>()
        breakable {
            list += 1
            abort()
            list += 2
        }
        assertEquals(listOf(1), list)
    }

    @Test
    fun `breakable runs to completion when nothing aborts`() {
        val list = mutableListOf<Int>()
        breakable {
            list += 1
            list += 2
        }
        assertEquals(listOf(1, 2), list)
    }
}
