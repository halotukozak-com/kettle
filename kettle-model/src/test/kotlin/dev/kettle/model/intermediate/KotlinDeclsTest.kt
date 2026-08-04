package dev.kettle.model.intermediate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KotlinDeclsTest {

    @Test
    fun `dottedName for a packaged type`() {
        val ref = KTypeRef("kotlin", "String")
        assertEquals("kotlin.String", ref.dottedName)
        assertFalse(ref.isTypeParameterRef)
    }

    @Test
    fun `dottedName for a type-parameter reference`() {
        val ref = KTypeRef.typeParameter("T")
        assertEquals("T", ref.dottedName)
        assertEquals("", ref.packageName)
        assertTrue(ref.isTypeParameterRef)
    }

    @Test
    fun `type-parameter ref with non-empty package is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeRef("kotlin", "T", isTypeParameterRef = true)
        }
    }

    @Test
    fun `non-parameter ref with empty package is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeRef("", "T")
        }
    }

    @Test
    fun `nested type arguments round-trip as List of String`() {
        val ref = KTypeRef("kotlin.collections", "List", listOf(KTypeRef("kotlin", "String")))
        assertEquals("kotlin.collections.List<kotlin.String>", ref.toString())
        assertEquals(listOf(KTypeRef("kotlin", "String")), ref.typeArguments)
    }

    @Test
    fun `facadeBaseName capitalises the file name without extension`() {
        assertEquals("Tops", KFileDecl("com.x", "Tops.kt").facadeBaseName)
        assertEquals("Tops", KFileDecl("com.x", "tops.kt").facadeBaseName)
        assertEquals("Tops", KFileDecl("com.x", "src/main/kotlin/com/x/Tops.kt").facadeBaseName)
    }

    @Test
    fun `hasTopLevelDeclarations is false when both lists are empty`() {
        val file = KFileDecl("com.x", "Tops.kt")
        assertFalse(file.hasTopLevelDeclarations)
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level function exists`() {
        val file = KFileDecl(
            "com.x",
            "Tops.kt",
            topLevelFunctions = listOf(KFunctionDecl("greet", KTypeRef("kotlin", "Unit"))),
        )
        assertTrue(file.hasTopLevelDeclarations)
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level property exists`() {
        val file = KFileDecl(
            "com.x",
            "Tops.kt",
            topLevelProperties = listOf(KPropertyDecl("name", KTypeRef("kotlin", "String"))),
        )
        assertTrue(file.hasTopLevelDeclarations)
    }

    @Test
    fun `INTERFACE rejects a declared superClass`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "com.x",
                simpleName = "Foo",
                kind = KDeclKind.INTERFACE,
                superClass = KTypeRef("kotlin", "Any"),
            )
        }
    }

    @Test
    fun `isCompanion on a CLASS is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "com.x",
                simpleName = "Foo",
                kind = KDeclKind.CLASS,
                isCompanion = true,
            )
        }
    }

    @Test
    fun `isCompanion on an OBJECT is accepted and kind stays OBJECT`() {
        val companion = KClassDecl(
            packageName = "com.x",
            simpleName = "Companion",
            kind = KDeclKind.OBJECT,
            isCompanion = true,
        )
        assertTrue(companion.isCompanion)
        assertEquals(KDeclKind.OBJECT, companion.kind)
    }

    @Test
    fun `companion finds the nested companion object`() {
        val companion = KClassDecl(
            packageName = "com.x",
            simpleName = "Companion",
            kind = KDeclKind.OBJECT,
            isCompanion = true,
        )
        val owner = KClassDecl(
            packageName = "com.x",
            simpleName = "Foo",
            kind = KDeclKind.CLASS,
            nested = listOf(companion),
        )
        assertEquals(companion, owner.companion)
    }

    @Test
    fun `companion returns null when there is none`() {
        val owner = KClassDecl(
            packageName = "com.x",
            simpleName = "Foo",
            kind = KDeclKind.CLASS,
        )
        assertNull(owner.companion)
    }

    @Test
    fun `KTypeParam carries variance and upper bounds`() {
        val param = KTypeParam("T", KVariance.OUT, listOf(KTypeRef("kotlin", "Any")))
        assertEquals(KVariance.OUT, param.variance)
        assertEquals(listOf(KTypeRef("kotlin", "Any")), param.upperBounds)
    }

    @Test
    fun `KTypeParam requires a non-blank name`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeParam(" ")
        }
    }

    @Test
    fun `KFunctionDecl marks out-of-scope parameter kinds`() {
        val fn = KFunctionDecl(
            name = "extFn",
            returnType = KTypeRef("kotlin", "Unit"),
            skippedParameterKinds = listOf("ExtensionReceiver"),
        )
        assertTrue(fn.isOutOfScope)
    }

    @Test
    fun `KFunctionDecl with only regular params is in scope`() {
        val fn = KFunctionDecl(name = "greet", returnType = KTypeRef("kotlin", "Unit"))
        assertFalse(fn.isOutOfScope)
    }
}
