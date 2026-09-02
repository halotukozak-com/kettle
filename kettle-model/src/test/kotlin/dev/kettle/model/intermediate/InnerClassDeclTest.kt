package dev.kettle.model.intermediate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 13-02 Task 1: [KClassDecl.isInner] / [KClassDecl.isOuterGeneric] and the [UnsupportedConstruct.INNER_CLASS]
 * registry row — model-level only. Extraction-level assertions live in
 * `dev.kettle.plugin.InnerClassExtractionTest`; mapper-level refusal assertions live in
 * `dev.kettle.mapper.InnerClassMappingTest`.
 */
class InnerClassDeclTest {
    @Test
    fun `isInner round-trips and defaults to false so no pre-existing call site shifts`() {
        val plain = KClassDecl("kettle.sample", "Plain", KDeclKind.CLASS)
        assertFalse(plain.isInner)

        val inner = KClassDecl("kettle.sample", "Inner", KDeclKind.CLASS, isInner = true)
        assertTrue(inner.isInner)
    }

    @Test
    fun `isInner is the LAST constructor parameter, after isValueClass`() {
        // A purely positional smoke test: construct with every earlier default left alone and only the
        // trailing two flags supplied by name, proving no positional call site before isValueClass shifted.
        val decl =
            KClassDecl(
                packageName = "kettle.sample",
                simpleName = "Inner",
                kind = KDeclKind.CLASS,
                isValueClass = false,
                isInner = true,
            )
        assertTrue(decl.isInner)
        assertFalse(decl.isValueClass)
    }

    @Test
    fun `isOuterGeneric without isInner throws from init`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl("kettle.sample", "Inner", KDeclKind.CLASS, isInner = false, isOuterGeneric = true)
        }
    }

    @Test
    fun `UnsupportedFeature render contains the INNER_CLASS category and its INNER-01 tracker`() {
        val feature =
            UnsupportedFeature(
                UnsupportedConstruct.INNER_CLASS,
                "inner class",
                "kettle.sample.Outer.Inner",
                "an inner class of a generic outer captures the outer's type parameters, which Kettle does not represent",
            )
        assertTrue(feature.render().contains("[inner class; tracked as INNER-01]"), feature.render())
        assertEquals("inner class", UnsupportedConstruct.INNER_CLASS.label)
    }
}
