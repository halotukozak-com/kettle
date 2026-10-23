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
    fun `facadeBaseName turns extra dots into underscores the way kotlinc names the facade class`() {
        assertEquals(
            "CompletionHandler_common",
            KFileDecl("kotlinx.coroutines", "CompletionHandler.common.kt").facadeBaseName,
        )
        assertEquals("AtomicFU_common", KFileDecl("kotlinx.atomicfu", "AtomicFU.common.kt").facadeBaseName)
        assertEquals(
            "PlatformStaticConfig_jvm",
            KFileDecl("io.ktor.client.io", "src/jvm/PlatformStaticConfig.jvm.kt").facadeBaseName,
        )
        assertEquals("Tops_common", KFileDecl("com.x", "tops.common.kt").facadeBaseName)
        assertEquals("Tops", KFileDecl("com.x", "Tops.kt").facadeBaseName)
    }

    @Test
    fun `facadeBaseName turns hyphens into underscores the way kotlinc names the facade class`() {
        assertEquals("Gen_consumer_tags", KFileDecl("kotlinx.html", "gen-consumer-tags.kt").facadeBaseName)
        assertEquals("Gen_tags_h", KFileDecl("kotlinx.html", "gen-tags-h.kt").facadeBaseName)
        assertEquals(
            "Gen_tag_groups",
            KFileDecl("kotlinx.html", "src/commonMain/kotlin/gen-tag-groups.kt").facadeBaseName,
        )
        assertEquals("My_file_common", KFileDecl("com.x", "my-file.common.kt").facadeBaseName)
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

    // --- data classes ---

    @Test
    fun `data class with primary-constructor params exposes caseFieldNames in order`() {
        val decl = KClassDecl(
            packageName = "com.x",
            simpleName = "Point",
            kind = KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))),
        )
        assertEquals(listOf("x"), decl.caseFieldNames)
    }

    @Test
    fun `data class with zero primary-constructor params is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "com.x",
                simpleName = "Empty",
                kind = KDeclKind.CLASS,
                isData = true,
                primaryConstructorParams = emptyList(),
            )
        }
        assertTrue(exception.message!!.contains("data class"))
        assertTrue(exception.message!!.contains("at least one"))
    }

    @Test
    fun `enum entries on a non-ENUM_CLASS kind are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "com.x",
                simpleName = "NotAnEnum",
                kind = KDeclKind.CLASS,
                enumEntries = listOf(KEnumEntry("RED")),
            )
        }
    }

    // --- enum classes ---

    @Test
    fun `enum entries expose their ordinal via enumEntriesWithOrdinal`() {
        val decl = KClassDecl(
            packageName = "com.x",
            simpleName = "Color",
            kind = KDeclKind.ENUM_CLASS,
            enumEntries = listOf(KEnumEntry("RED"), KEnumEntry("GREEN")),
        )
        val withOrdinal = decl.enumEntriesWithOrdinal
        assertEquals(listOf(0, 1), withOrdinal.map { it.second })
        assertEquals(listOf("RED", "GREEN"), withOrdinal.map { it.first.name })
    }

    @Test
    fun `KEnumEntry with a body override is out of scope, a plain entry is not`() {
        val waiting = KEnumEntry("WAITING", hasBodyOverride = true)
        val red = KEnumEntry("RED")
        assertTrue(waiting.isOutOfScope)
        assertFalse(red.isOutOfScope)
    }

    @Test
    fun `KEnumEntry requires a non-blank name`() {
        assertThrows(IllegalArgumentException::class.java) {
            KEnumEntry("")
        }
    }

    // --- regression: existing KClassDecl construction is unaffected ---

    @Test
    fun `plain KClassDecl with no Phase 4 arguments has all-default Phase 4 fields`() {
        val decl = KClassDecl(packageName = "com.x", simpleName = "Foo", kind = KDeclKind.CLASS)
        assertFalse(decl.isData)
        assertTrue(decl.primaryConstructorParams.isEmpty())
        assertTrue(decl.enumEntries.isEmpty())
    }

    // --- sealed hierarchies ---

    @Test
    fun `a KClassDecl with isSealed false and no sealedSubclasses constructs exactly as before`() {
        val decl = KClassDecl(packageName = "com.x", simpleName = "Foo", kind = KDeclKind.CLASS)
        assertFalse(decl.isSealed)
        assertTrue(decl.sealedSubclasses.isEmpty())
    }

    @Test
    fun `a sealed CLASS with sealedSubclasses constructs and exposes both children in declaration order`() {
        val circle = KSealedSubclass(KTypeRef("kettle.sample", "Circle"))
        val square = KSealedSubclass(KTypeRef("kettle.sample", "Square"))
        val decl = KClassDecl(
            packageName = "kettle.sample",
            simpleName = "Shape",
            kind = KDeclKind.CLASS,
            isSealed = true,
            sealedSubclasses = listOf(circle, square),
        )
        assertTrue(decl.isSealed)
        assertEquals(listOf(circle, square), decl.sealedSubclasses)
    }

    @Test
    fun `a sealed INTERFACE constructs -- Kotlin allows sealed interface`() {
        val decl = KClassDecl(
            packageName = "kettle.sample",
            simpleName = "Shape",
            kind = KDeclKind.INTERFACE,
            isSealed = true,
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef("kettle.sample", "Circle"))),
        )
        assertTrue(decl.isSealed)
    }

    @Test
    fun `a sealed OBJECT is rejected -- Kotlin has no sealed object`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "kettle.sample",
                simpleName = "Foo",
                kind = KDeclKind.OBJECT,
                isSealed = true,
            )
        }
    }

    @Test
    fun `a sealed ENUM_CLASS is rejected -- enum classes are modelled by enumEntries, never sealedSubclasses`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "kettle.sample",
                simpleName = "Foo",
                kind = KDeclKind.ENUM_CLASS,
                isSealed = true,
            )
        }
    }

    @Test
    fun `sealedSubclasses without isSealed is rejected -- children without sealedness is a contradiction`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = "kettle.sample",
                simpleName = "Shape",
                kind = KDeclKind.CLASS,
                isSealed = false,
                sealedSubclasses = listOf(KSealedSubclass(KTypeRef("kettle.sample", "Circle"))),
            )
        }
    }

    @Test
    fun `KSealedSubclass defaults to isObject false and isTopLevel true`() {
        val subclass = KSealedSubclass(KTypeRef("kettle.sample", "Circle"))
        assertFalse(subclass.isObject)
        assertTrue(subclass.isTopLevel)
    }

    @Test
    fun `KSealedSubclass rejects a type-parameter ref -- a subclass is always a named type`() {
        assertThrows(IllegalArgumentException::class.java) {
            KSealedSubclass(KTypeRef.typeParameter("T"))
        }
    }

    // --- KFunctionDecl.extensionReceiver ---

    @Test
    fun `a KFunctionDecl with an extensionReceiver constructs and reports isExtension true`() {
        val fn = KFunctionDecl(
            name = "double",
            returnType = KTypeRef("kotlin", "Int"),
            extensionReceiver = KValueParam("self", KTypeRef("kettle.sample", "Box")),
        )
        assertTrue(fn.isExtension)
    }

    @Test
    fun `a KFunctionDecl with no extensionReceiver reports isExtension false`() {
        val fn = KFunctionDecl(name = "greet", returnType = KTypeRef("kotlin", "Unit"))
        assertFalse(fn.isExtension)
    }

    @Test
    fun `an extensionReceiver whose name collides with a value parameter is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = "double",
                returnType = KTypeRef("kotlin", "Int"),
                valueParameters = listOf(KValueParam("self", KTypeRef("kotlin", "Int"))),
                extensionReceiver = KValueParam("self", KTypeRef("kettle.sample", "Box")),
            )
        }
        assertTrue(exception.message!!.contains("double"))
        assertTrue(exception.message!!.contains("self"))
    }

    @Test
    fun `an extension function with a represented receiver and no skipped kinds is not out of scope`() {
        val fn = KFunctionDecl(
            name = "double",
            returnType = KTypeRef("kotlin", "Int"),
            extensionReceiver = KValueParam("self", KTypeRef("kettle.sample", "Box")),
        )
        assertTrue(fn.isExtension)
        assertFalse(fn.isOutOfScope)
    }

    @Test
    fun `an extension function that also carries a Context parameter is both extension and out of scope`() {
        val fn = KFunctionDecl(
            name = "double",
            returnType = KTypeRef("kotlin", "Int"),
            extensionReceiver = KValueParam("self", KTypeRef("kettle.sample", "Box")),
            skippedParameterKinds = listOf("Context"),
        )
        assertTrue(fn.isExtension)
        assertTrue(fn.isOutOfScope)
    }

    // --- KFunctionDecl.contextParameters ---

    @Test
    fun `a KFunctionDecl with a contextParameters entry constructs and reports isContextual true`() {
        val fn = KFunctionDecl(
            name = "greet",
            returnType = KTypeRef("kotlin", "String"),
            contextParameters = listOf(KValueParam("logger", KTypeRef("kettle.sample", "Logger"))),
        )
        assertTrue(fn.isContextual)
    }

    @Test
    fun `a KFunctionDecl with no contextParameters reports isContextual false`() {
        val fn = KFunctionDecl(name = "greet", returnType = KTypeRef("kotlin", "Unit"))
        assertFalse(fn.isContextual)
    }

    @Test
    fun `a context parameter whose name collides with a value parameter is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = "greet",
                returnType = KTypeRef("kotlin", "String"),
                valueParameters = listOf(KValueParam("logger", KTypeRef("kotlin", "String"))),
                contextParameters = listOf(KValueParam("logger", KTypeRef("kettle.sample", "Logger"))),
            )
        }
        assertTrue(exception.message!!.contains("greet"))
        assertTrue(exception.message!!.contains("logger"))
    }

    @Test
    fun `a context parameter whose name collides with the extension receiver is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = "greet",
                returnType = KTypeRef("kotlin", "String"),
                extensionReceiver = KValueParam("logger", KTypeRef("kettle.sample", "Box")),
                contextParameters = listOf(KValueParam("logger", KTypeRef("kettle.sample", "Logger"))),
            )
        }
        assertTrue(exception.message!!.contains("greet"))
        assertTrue(exception.message!!.contains("logger"))
    }

    @Test
    fun `two context parameters sharing the same name are rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = "greet",
                returnType = KTypeRef("kotlin", "String"),
                contextParameters = listOf(
                    KValueParam("logger", KTypeRef("kettle.sample", "Logger")),
                    KValueParam("logger", KTypeRef("kettle.sample", "Logger")),
                ),
            )
        }
        assertTrue(exception.message!!.contains("greet"))
        assertTrue(exception.message!!.contains("logger"))
    }

    // --- value-class ABI fields ---

    @Test
    fun `KFunctionDecl defaults hasDispatchableTwin to true`() {
        val fn = KFunctionDecl(name = "plus", returnType = KTypeRef("kotlin", "Unit"))
        assertTrue(fn.hasDispatchableTwin)
    }

    @Test
    fun `KFunctionDecl carries an explicit false hasDispatchableTwin`() {
        val fn = KFunctionDecl(name = "plus", returnType = KTypeRef("kotlin", "Unit"), hasDispatchableTwin = false)
        assertFalse(fn.hasDispatchableTwin)
    }

    @Test
    fun `KClassDecl defaults primaryConstructorVisibility to PUBLIC`() {
        val decl = KClassDecl(packageName = "com.x", simpleName = "Foo", kind = KDeclKind.CLASS)
        assertEquals(KVisibility.PUBLIC, decl.primaryConstructorVisibility)
    }

    @Test
    fun `KClassDecl carries an explicit PRIVATE primaryConstructorVisibility`() {
        val decl = KClassDecl(
            packageName = "com.x",
            simpleName = "Foo",
            kind = KDeclKind.CLASS,
            primaryConstructorVisibility = KVisibility.PRIVATE,
        )
        assertEquals(KVisibility.PRIVATE, decl.primaryConstructorVisibility)
    }
}
