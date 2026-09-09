package dev.kettle.model.intermediate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Phase 31 / DATAOBJ-01 — pins BOTH directions of `KClassDecl.init`'s data-class guards. A Kotlin
 * `data object` (1.9+) legitimately has `isData = true`, `kind = KDeclKind.OBJECT` and ZERO
 * primary-constructor parameters; two separate `require`s (`KotlinDecls.kt:404` and `:408`) reject exactly
 * that shape today and abort the WHOLE containing jar's derivation (31-RESEARCH.md § Summary, reproduced
 * against real `org.http4k:http4k-core:6.58.0.0`). 31-03 relaxes both. This test exists so that relaxation
 * can never become over-broad: a `data class` with an empty primary constructor, a `data interface` and a
 * `data enum class` must ALL still throw.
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
    ): KClassDecl =
        KClassDecl(
            packageName = "kettle.dataobj",
            simpleName = "Fixture",
            kind = kind,
            isData = isData,
            primaryConstructorParams = params,
        )

    @Test
    fun `isData OBJECT with zero primary-constructor params constructs -- a real Kotlin data object`() {
        // RED today: KotlinDecls.kt:404's `require(!isData || primaryConstructorParams.isNotEmpty())` has
        // no OBJECT exception yet, so this throws `IllegalArgumentException` before 31-03 lands. This is
        // the ONE test this plan expects to fail -- an uncaught exception here fails the test directly,
        // exactly the RED signature this file documents.
        val decl = decl(KDeclKind.OBJECT)
        assertTrue(decl.isData)
        assertEquals(KDeclKind.OBJECT, decl.kind)
        assertTrue(decl.primaryConstructorParams.isEmpty())
    }

    @Test
    fun `isData CLASS with zero primary-constructor params still throws -- a data class needs at least one param`() {
        // GREEN today and GREEN after 31-03: `KotlinDecls.kt:404`'s message-bearing branch is completely
        // unaffected by adding an OBJECT exception -- a `data class` with zero constructor params remains
        // exactly as illegal as it always was.
        val exception = assertThrows(IllegalArgumentException::class.java) { decl(KDeclKind.CLASS) }
        assertNotNull(exception.message)
        assertTrue(
            exception.message!!.contains("has no primary-constructor parameters"),
            "expected the :404 message, got: ${exception.message}",
        )
    }

    @Test
    fun `isData INTERFACE still throws -- data applies only to CLASS or OBJECT`() {
        // A non-empty primary constructor isolates KotlinDecls.kt:408 specifically -- :404 passes first
        // (params is not empty), so the failure this test pins is unambiguously the KIND guard, not the
        // arity one. GREEN today and GREEN after 31-03 (which only adds OBJECT, never INTERFACE, to :408's
        // permitted kinds).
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
        // Kotlin's own compiler NEVER emits `data object Foo(val x: Int)` -- a real `data object` is always
        // a zero-arg singleton (31-RESEARCH.md's own bytecode measurement: no constructor params, ever).
        // This combination is therefore synthetic, and this test deliberately does NOT require either
        // direction: today (pre-31-03) `:408`'s `kind == CLASS` check still fires for `kind == OBJECT`
        // regardless of a non-empty constructor, so this THROWS with "is marked data but its kind is
        // OBJECT". After 31-03 relaxes `:408` to `kind == CLASS || kind == OBJECT` this will instead
        // SUCCEED -- an ACCEPTABLE side effect of fixing the real bug, not a regression, since Kotlin can
        // never actually produce this shape. Both outcomes are accepted below; only a DIFFERENT exception
        // type would be a genuine failure.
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
