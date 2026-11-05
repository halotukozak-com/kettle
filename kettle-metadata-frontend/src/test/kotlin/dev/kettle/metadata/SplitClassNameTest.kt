package dev.kettle.metadata

import dev.kettle.util.NES
import dev.kettle.util.substringAfterLast
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SplitClassNameTest {
    @Test
    fun `a nested class type reference keeps the dot-qualified simple name`() {
        val (packageName, simpleName) = splitClassName("com/widget/Outer.Companion")
        assertEquals(NES("com.widget"), packageName)
        assertEquals(NES("Outer.Companion"), simpleName)
    }

    @Test
    fun `a top-level class in a package splits on the last slash`() {
        val (packageName, simpleName) = splitClassName("a/b/C")
        assertEquals(NES("a.b"), packageName)
        assertEquals(NES("C"), simpleName)
    }

    @Test
    fun `a default-package top-level class has no package name`() {
        val (packageName, simpleName) = splitClassName("Top")
        assertNull(packageName)
        assertEquals(NES("Top"), simpleName)
    }

    @Test
    fun `a default-package nested class stays dot-qualified with no package name`() {
        val (packageName, simpleName) = splitClassName("Outer.Inner")
        assertNull(packageName)
        assertEquals(NES("Outer.Inner"), simpleName)
    }

    @Test
    fun `a declaration's own bare simple name strips to the last dot segment`() {
        assertEquals(
            NES("Companion"),
            splitClassName("com/widget/Outer.Companion").simpleName.substringAfterLast('.'),
        )
        assertEquals(NES("D"), splitClassName("a/B.C.D").simpleName.substringAfterLast('.'))
        assertEquals(
            NES("Entry"),
            splitClassName("kotlin/collections/Map.Entry").simpleName.substringAfterLast('.'),
        )
        assertEquals(NES("Top"), splitClassName("Top").simpleName.substringAfterLast('.'))
        assertEquals(NES("Inner"), splitClassName("Outer.Inner").simpleName.substringAfterLast('.'))
    }

    @Test
    fun `a blank simple name after the last slash is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { splitClassName("a/b/") }
    }
}
