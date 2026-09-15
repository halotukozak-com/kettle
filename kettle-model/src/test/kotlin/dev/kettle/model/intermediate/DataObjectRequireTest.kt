package dev.kettle.model.intermediate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins both directions of `KClassDecl.init`'s data-class guards. A Kotlin `data object` (1.9+) legitimately
 * has `isData = true`, `kind = KDeclKind.OBJECT`, and ZERO primary-constructor parameters, and the guards
 * must accept exactly that shape without becoming over-broad: a `data class` with an empty primary
 * constructor, a `data interface`, and a `data enum class` must ALL still throw.
 */
class DataObjectRequireTest {
    /**
     * Every `KClassDecl.init` argument this file's five tests do NOT vary gets a value that is legal for
     * every OTHER guard in the `init` block (read in full for this task): a non-blank [simpleName], no
     * [KClassDecl.isOuterGeneric] without [KClassDecl.isInner], no [KClassDecl.isCompanion] unless
     * `kind == OBJECT`, no [KClassDecl.enumEntries] unless `kind == ENUM_CLASS`, no
     * [KClassDecl.sealedSubclasses] unless [KClassDecl.isSealed], and no duplicate parameter names.
     */
    private fun decl(
        kind: KDeclKind,
        params: List<KValueParam> = emptyList(),
        isData: Boolean = true,
    ): KClassDecl = KClassDecl(
        packageName = "kettle.dataobj",
        simpleName = "Fixture",
        kind = kind,
        isData = isData,
        primaryConstructorParams = params,
    )

    @Test
    fun `isData OBJECT with zero primary-constructor params constructs -- a real Kotlin data object`() {
        val decl = decl(KDeclKind.OBJECT)
        assertTrue(decl.isData)
        assertEquals(KDeclKind.OBJECT, decl.kind)
        assertTrue(decl.primaryConstructorParams.isEmpty())
    }

    @Test
    fun `isData CLASS with zero primary-constructor params still throws -- a data class needs at least one param`() {
        val exception = assertThrows(IllegalArgumentException::class.java) { decl(KDeclKind.CLASS) }
        assertNotNull(exception.message)
        assertTrue(
            exception.message!!.contains("has no primary-constructor parameters"),
            "expected the :404 message, got: ${exception.message}",
        )
    }

    @Test
    fun `isData INTERFACE still throws -- data applies only to CLASS or OBJECT`() {
        // A non-empty primary constructor isolates the kind guard: the arity guard passes first, so the
        // failure this test pins is unambiguously about kind, not arity.
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                decl(KDeclKind.INTERFACE, params = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))))
            }
        assertNotNull(exception.message)
        assertTrue(
            exception.message!!.contains("is marked data but its kind is"),
            "expected the :408 message, got: ${exception.message}",
        )
    }

    @Test
    fun `isData ENUM_CLASS still throws -- data applies only to CLASS or OBJECT`() {
        // Same isolation as the INTERFACE case above, for Kotlin's other kind data can never legally mark.
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                decl(KDeclKind.ENUM_CLASS, params = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))))
            }
        assertNotNull(exception.message)
        assertTrue(
            exception.message!!.contains("is marked data but its kind is"),
            "expected the :408 message, got: ${exception.message}",
        )
    }

    @Test
    fun `isData OBJECT with a non-empty primary constructor -- a shape kotlinc never emits -- current behaviour recorded, not pinned`() {
        // Kotlin's own compiler never emits `data object Foo(val x: Int)` -- a real `data object` is always
        // a zero-arg singleton. This combination is therefore synthetic, so this test deliberately does not
        // require a specific outcome: both throwing and succeeding are accepted below; only a different
        // exception type would be a genuine failure.
        val outcome =
            runCatching {
                decl(KDeclKind.OBJECT, params = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))))
            }
        outcome.fold(
            onSuccess = { d -> assertEquals(listOf("x"), d.caseFieldNames) },
            onFailure = { e -> assertTrue(e is IllegalArgumentException, "expected IllegalArgumentException, got $e") },
        )
    }
}
