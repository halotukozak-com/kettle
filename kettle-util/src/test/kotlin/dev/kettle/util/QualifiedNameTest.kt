package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QualifiedNameTest {
    @Test
    fun `a null package leaves the simple name unchanged`() {
        assertEquals(NES("Foo"), qualifiedName(null, NES("Foo")))
    }

    @Test
    fun `a present package is dot-joined before the simple name`() {
        assertEquals(NES("kettle.sample.Foo"), qualifiedName(NES("kettle.sample"), NES("Foo")))
    }

    @Test
    fun `a dollar-suffixed facade-object simple name joins the same way`() {
        assertEquals(NES($$"kettle.sample.Box$package"), qualifiedName(NES("kettle.sample"), NES("Box\$package")))
    }

    @Test
    fun `a non-nullable package value passes in directly`() {
        val pkg: NonEmptyString = NES("kettle.emitted")
        assertEquals(NES("kettle.emitted.Foo"), qualifiedName(pkg, NES("Foo")))
    }
}
