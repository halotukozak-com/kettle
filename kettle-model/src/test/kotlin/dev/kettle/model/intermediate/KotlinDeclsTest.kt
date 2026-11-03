package dev.kettle.model.intermediate

import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KotlinDeclsTest {
    @Test
    fun `dottedName for a packaged type`() {
        val ref = KTypeRef.STRING
        assertEquals(Name("kotlin.String"), ref.dottedName)
        assertFalse(ref.isTypeParameterRef)
    }

    @Test
    fun `dottedName for a type-parameter reference`() {
        val ref = KTypeRef.typeParameter(Name("T"))
        assertEquals(Name("T"), ref.dottedName)
        assertNull(ref.packageName)
        assertTrue(ref.isTypeParameterRef)
    }

    @Test
    fun `type-parameter ref with non-empty package is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeRef(Name("kotlin"), Name("T"), isTypeParameterRef = true)
        }
    }

    @Test
    fun `non-parameter ref with empty package is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeRef(null, Name("T"))
        }
    }

    @Test
    fun `nested type arguments round-trip as List of String`() {
        val ref = KTypeRef(Name("kotlin.collections"), Name("List"), [KTypeRef.STRING])
        assertEquals("kotlin.collections.List<kotlin.String>", ref.toString())
        assertEquals(listOf(KTypeRef.STRING), ref.typeArguments)
    }

    @Test
    fun `facadeBaseName capitalises the file name without extension`() {
        assertEquals(Name("Tops"), KFileDecl(Name("com.x"), Name("Tops.kt")).facadeBaseName)
        assertEquals(Name("Tops"), KFileDecl(Name("com.x"), Name("tops.kt")).facadeBaseName)
        assertEquals(Name("Tops"), KFileDecl(Name("com.x"), Name("src/main/kotlin/com/x/Tops.kt")).facadeBaseName)
    }

    @Test
    fun `facadeBaseName turns extra dots into underscores the way kotlinc names the facade class`() {
        assertEquals(
            Name("CompletionHandler_common"),
            KFileDecl(Name("kotlinx.coroutines"), Name("CompletionHandler.common.kt")).facadeBaseName,
        )
        assertEquals(
            Name("AtomicFU_common"),
            KFileDecl(Name("kotlinx.atomicfu"), Name("AtomicFU.common.kt")).facadeBaseName,
        )
        assertEquals(
            Name("PlatformStaticConfig_jvm"),
            KFileDecl(Name("io.ktor.client.io"), Name("src/jvm/PlatformStaticConfig.jvm.kt")).facadeBaseName,
        )
        assertEquals(Name("Tops_common"), KFileDecl(Name("com.x"), Name("tops.common.kt")).facadeBaseName)
        assertEquals(Name("Tops"), KFileDecl(Name("com.x"), Name("Tops.kt")).facadeBaseName)
    }

    @Test
    fun `facadeBaseName turns hyphens into underscores the way kotlinc names the facade class`() {
        assertEquals(
            Name("Gen_consumer_tags"),
            KFileDecl(Name("kotlinx.html"), Name("gen-consumer-tags.kt")).facadeBaseName,
        )
        assertEquals(Name("Gen_tags_h"), KFileDecl(Name("kotlinx.html"), Name("gen-tags-h.kt")).facadeBaseName)
        assertEquals(
            Name("Gen_tag_groups"),
            KFileDecl(Name("kotlinx.html"), Name("src/commonMain/kotlin/gen-tag-groups.kt")).facadeBaseName,
        )
        assertEquals(Name("My_file_common"), KFileDecl(Name("com.x"), Name("my-file.common.kt")).facadeBaseName)
    }

    @Test
    fun `hasTopLevelDeclarations is false when both lists are empty`() {
        val file = KFileDecl(Name("com.x"), Name("Tops.kt"))
        assertFalse(file.hasTopLevelDeclarations)
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level function exists`() {
        val file = KFileDecl(
            Name("com.x"),
            Name("Tops.kt"),
            topLevelFunctions = [KFunctionDecl(Name("greet"), KTypeRef.UNIT)],
        )
        assertTrue(file.hasTopLevelDeclarations)
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level property exists`() {
        val file = KFileDecl(
            Name("com.x"),
            Name("Tops.kt"),
            topLevelProperties = [KPropertyDecl(Name("name"), KTypeRef.STRING)],
        )
        assertTrue(file.hasTopLevelDeclarations)
    }

    @Test
    fun `INTERFACE rejects a declared superClass`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = Name("com.x"),
                simpleName = Name("Foo"),
                shape = KInterface(),
                superClass = KTypeRef.ANY,
            )
        }
    }

    // isCompanion on a CLASS can no longer be constructed -- isCompanion lives only on KObject, so the
    // exclusion is a compile error, not a runtime IllegalArgumentException.

    @Test
    fun `isCompanion on an OBJECT is accepted and kind stays OBJECT`() {
        val companion = KClassDecl(
            packageName = Name("com.x"),
            simpleName = Name("Companion"),
            shape = KObject(isCompanion = true),
        )
        assertTrue(companion.isCompanion)
        assertEquals(KDeclKind.OBJECT, companion.kind)
    }

    @Test
    fun `companion finds the nested companion object`() {
        val companion = KClassDecl(
            packageName = Name("com.x"),
            simpleName = Name("Companion"),
            shape = KObject(isCompanion = true),
        )
        val owner = KClassDecl(
            packageName = Name("com.x"),
            simpleName = Name("Foo"),
            shape = KPlainClass(),
            nested = [companion],
        )
        assertEquals(companion, owner.companion)
    }

    @Test
    fun `companion returns null when there is none`() {
        val owner = KClassDecl(
            packageName = Name("com.x"),
            simpleName = Name("Foo"),
            shape = KPlainClass(),
        )
        assertNull(owner.companion)
    }

    @Test
    fun `KTypeParam carries variance and upper bounds`() {
        val param = KTypeParam(Name("T"), KVariance.OUT, [KTypeRef.ANY])
        assertEquals(KVariance.OUT, param.variance)
        assertEquals(listOf(KTypeRef.ANY), param.upperBounds)
    }

    @Test
    fun `KTypeParam requires a non-blank name`() {
        assertThrows(IllegalArgumentException::class.java) {
            KTypeParam(Name(" "))
        }
    }

    @Test
    fun `KFunctionDecl marks out-of-scope parameter kinds`() {
        val fn = KFunctionDecl(
            name = Name("extFn"),
            returnType = KTypeRef.UNIT,
            skippedParameterKinds = ["ExtensionReceiver"],
        )
        assertTrue(fn.isOutOfScope)
    }

    @Test
    fun `KFunctionDecl with only regular params is in scope`() {
        val fn = KFunctionDecl(name = Name("greet"), returnType = KTypeRef.UNIT)
        assertFalse(fn.isOutOfScope)
    }

    // --- data classes ---

    @Test
    fun `data class with zero primary-constructor params is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = Name("com.x"),
                simpleName = Name("Empty"),
                shape = KPlainClass(isData = true),
                primaryConstructorParams = [],
            )
        }
        assertTrue("data class" in exception.message!!)
        assertTrue("at least one" in exception.message!!)
    }

    // enumEntries on a non-ENUM_CLASS shape can no longer be constructed -- the entries parameter
    // lives only on KEnumClass, so the exclusion is a compile error, not a runtime check.

    // --- enum classes ---

    @Test
    fun `KEnumEntry with a body override is out of scope, a plain entry is not`() {
        val waiting = KEnumEntry(Name("WAITING"), hasBodyOverride = true)
        val red = KEnumEntry(Name("RED"))
        assertTrue(waiting.isOutOfScope)
        assertFalse(red.isOutOfScope)
    }

    @Test
    fun `KEnumEntry requires a non-blank name`() {
        assertThrows(IllegalArgumentException::class.java) {
            KEnumEntry(Name(""))
        }
    }

    // --- regression: existing KClassDecl construction is unaffected ---

    @Test
    fun `plain KClassDecl with no Phase 4 arguments has all-default Phase 4 fields`() {
        val decl = KClassDecl(packageName = Name("com.x"), simpleName = Name("Foo"), shape = KPlainClass())
        assertFalse(decl.isData)
        assertTrue(decl.primaryConstructorParams.isEmpty())
        assertTrue(decl.enumEntries.isEmpty())
    }

    // --- sealed hierarchies ---

    @Test
    fun `a KClassDecl with isSealed false and no sealedSubclasses constructs exactly as before`() {
        val decl = KClassDecl(packageName = Name("com.x"), simpleName = Name("Foo"), shape = KPlainClass())
        assertFalse(decl.isSealed)
        assertTrue(decl.sealedSubclasses.isEmpty())
    }

    @Test
    fun `a sealed CLASS with sealedSubclasses constructs and exposes both children in declaration order`() {
        val circle = KSealedSubclass(KTypeRef(Name("kettle.sample"), Name("Circle")))
        val square = KSealedSubclass(KTypeRef(Name("kettle.sample"), Name("Square")))
        val decl = KClassDecl(
            packageName = Name("kettle.sample"),
            simpleName = Name("Shape"),
            shape = KPlainClass(isSealed = true, sealedSubclasses = [circle, square]),
        )
        assertTrue(decl.isSealed)
        assertEquals(listOf(circle, square), decl.sealedSubclasses)
    }

    @Test
    fun `a sealed INTERFACE constructs -- Kotlin allows sealed interface`() {
        val decl = KClassDecl(
            packageName = Name("kettle.sample"),
            simpleName = Name("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(Name("kettle.sample"), Name("Circle")))],
            ),
        )
        assertTrue(decl.isSealed)
    }

    // A sealed OBJECT can no longer be constructed -- isSealed lives only on KPlainClass and
    // KInterface, so the exclusion is a compile error, not a runtime IllegalArgumentException.

    // A sealed ENUM_CLASS can no longer be constructed for the same reason -- isSealed does not
    // exist on KEnumClass.

    @Test
    fun `sealedSubclasses without isSealed is rejected -- children without sealedness is a contradiction`() {
        assertThrows(IllegalArgumentException::class.java) {
            KPlainClass(
                isSealed = false,
                sealedSubclasses = [KSealedSubclass(KTypeRef(Name("kettle.sample"), Name("Circle")))],
            )
        }
    }

    @Test
    fun `KSealedSubclass defaults to isObject false and isTopLevel true`() {
        val subclass = KSealedSubclass(KTypeRef(Name("kettle.sample"), Name("Circle")))
        assertFalse(subclass.isObject)
        assertTrue(subclass.isTopLevel)
    }

    @Test
    fun `KSealedSubclass rejects a type-parameter ref -- a subclass is always a named type`() {
        assertThrows(IllegalArgumentException::class.java) {
            KSealedSubclass(KTypeRef.typeParameter(Name("T")))
        }
    }

    // --- KFunctionDecl.extensionReceiver ---

    @Test
    fun `a KFunctionDecl with an extensionReceiver constructs and reports isExtension true`() {
        val fn = KFunctionDecl(
            name = Name("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(Name("self"), KTypeRef(Name("kettle.sample"), Name("Box"))),
        )
        assertTrue(fn.isExtension)
    }

    @Test
    fun `a KFunctionDecl with no extensionReceiver reports isExtension false`() {
        val fn = KFunctionDecl(name = Name("greet"), returnType = KTypeRef.UNIT)
        assertFalse(fn.isExtension)
    }

    @Test
    fun `an extensionReceiver whose name collides with a value parameter is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = Name("double"),
                returnType = KTypeRef.INT,
                valueParameters = [KValueParam(Name("self"), KTypeRef.INT)],
                extensionReceiver = KValueParam(Name("self"), KTypeRef(Name("kettle.sample"), Name("Box"))),
            )
        }
        assertTrue("double" in exception.message!!)
        assertTrue("self" in exception.message!!)
    }

    @Test
    fun `an extension function with a represented receiver and no skipped kinds is not out of scope`() {
        val fn = KFunctionDecl(
            name = Name("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(Name("self"), KTypeRef(Name("kettle.sample"), Name("Box"))),
        )
        assertTrue(fn.isExtension)
        assertFalse(fn.isOutOfScope)
    }

    @Test
    fun `an extension function that also carries a Context parameter is both extension and out of scope`() {
        val fn = KFunctionDecl(
            name = Name("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(Name("self"), KTypeRef(Name("kettle.sample"), Name("Box"))),
            skippedParameterKinds = ["Context"],
        )
        assertTrue(fn.isExtension)
        assertTrue(fn.isOutOfScope)
    }

    // --- KFunctionDecl.contextParameters ---

    @Test
    fun `a context parameter whose name collides with a value parameter is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = Name("greet"),
                returnType = KTypeRef.STRING,
                valueParameters = [KValueParam(Name("logger"), KTypeRef.STRING)],
                contextParameters = [KValueParam(Name("logger"), KTypeRef(Name("kettle.sample"), Name("logger")))],
            )
        }
        assertTrue("greet" in exception.message!!)
        assertTrue("logger" in exception.message!!)
    }

    @Test
    fun `a context parameter whose name collides with the extension receiver is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = Name("greet"),
                returnType = KTypeRef.STRING,
                extensionReceiver = KValueParam(Name("logger"), KTypeRef(Name("kettle.sample"), Name("Box"))),
                contextParameters = [KValueParam(Name("logger"), KTypeRef(Name("kettle.sample"), Name("logger")))],
            )
        }
        assertTrue("greet" in exception.message!!)
        assertTrue("logger" in exception.message!!)
    }

    @Test
    fun `two context parameters sharing the same name are rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                name = Name("greet"),
                returnType = KTypeRef.STRING,
                contextParameters = [
                    KValueParam(Name("logger"), KTypeRef(Name("kettle.sample"), Name("logger"))),
                    KValueParam(Name("logger"), KTypeRef(Name("kettle.sample"), Name("logger"))),
                ],
            )
        }
        assertTrue("greet" in exception.message!!)
        assertTrue("logger" in exception.message!!)
    }

    // --- value-class ABI fields ---

    @Test
    fun `KFunctionDecl defaults hasDispatchableTwin to true`() {
        val fn = KFunctionDecl(name = Name("plus"), returnType = KTypeRef.UNIT)
        assertTrue(fn.hasDispatchableTwin)
    }

    @Test
    fun `KFunctionDecl carries an explicit false hasDispatchableTwin`() {
        val fn = KFunctionDecl(name = Name("plus"), returnType = KTypeRef.UNIT, hasDispatchableTwin = false)
        assertFalse(fn.hasDispatchableTwin)
    }

    @Test
    fun `KClassDecl defaults primaryConstructorVisibility to PUBLIC`() {
        val decl = KClassDecl(packageName = Name("com.x"), simpleName = Name("Foo"), shape = KPlainClass())
        assertEquals(KVisibility.PUBLIC, decl.primaryConstructorVisibility)
    }

    @Test
    fun `KClassDecl carries an explicit PRIVATE primaryConstructorVisibility`() {
        val decl = KClassDecl(
            packageName = Name("com.x"),
            simpleName = Name("Foo"),
            shape = KPlainClass(),
            primaryConstructorVisibility = KVisibility.PRIVATE,
        )
        assertEquals(KVisibility.PRIVATE, decl.primaryConstructorVisibility)
    }
}
