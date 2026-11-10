package dev.kettle.model.intermediate

import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class KotlinDeclsTest {
    @Test
    fun `dottedName for a packaged type`() {
        val ref = KTypeRef.STRING
        assertEquals(NES("kotlin.String"), ref.dottedName)
        ref.isTypeParameterRef.shouldBeFalse()
    }

    @Test
    fun `dottedName for a type-parameter reference`() {
        val ref = KTypeRef.typeParameter(NES("T"))
        assertEquals(NES("T"), ref.dottedName)
        assertNull(ref.packageName)
        ref.isTypeParameterRef.shouldBeTrue()
    }

    @Test
    fun `type-parameter ref with non-empty package is rejected`() {
        assertThrows<IllegalArgumentException> {
            KTypeRef(NES("kotlin"), NES("T"), isTypeParameterRef = true)
        }
    }

    @Test
    fun `non-parameter ref with empty package is rejected`() {
        assertThrows<IllegalArgumentException> {
            KTypeRef(null, NES("T"))
        }
    }

    @Test
    fun `nested type arguments round-trip as List of String`() {
        val ref = KTypeRef(NES("kotlin.collections"), NES("List"), [KTypeRef.STRING])
        assertEquals("kotlin.collections.List<kotlin.String>", ref.toString())
        assertEquals(listOf(KTypeRef.STRING), ref.typeArguments)
    }

    @Test
    fun `facadeBaseName capitalises the file name without extension`() {
        assertEquals(
            NES("Tops"),
            KFileDecl(NES("com.x"), NES("Tops.kt")).facadeBaseName,
        )
        assertEquals(
            NES("Tops"),
            KFileDecl(NES("com.x"), NES("tops.kt")).facadeBaseName,
        )
        assertEquals(
            NES("Tops"),
            KFileDecl(NES("com.x"), NES("src/main/kotlin/com/x/Tops.kt")).facadeBaseName,
        )
    }

    @Test
    fun `facadeBaseName turns extra dots into underscores the way kotlinc names the facade class`() {
        assertEquals(
            NES("CompletionHandler_common"),
            KFileDecl(
                NES("kotlinx.coroutines"),
                NES("CompletionHandler.common.kt"),
            ).facadeBaseName,
        )
        assertEquals(
            NES("AtomicFU_common"),
            KFileDecl(NES("kotlinx.atomicfu"), NES("AtomicFU.common.kt")).facadeBaseName,
        )
        assertEquals(
            NES("PlatformStaticConfig_jvm"),
            KFileDecl(
                NES("io.ktor.client.io"),
                NES("src/jvm/PlatformStaticConfig.jvm.kt"),
            ).facadeBaseName,
        )
        assertEquals(
            NES("Tops_common"),
            KFileDecl(NES("com.x"), NES("tops.common.kt")).facadeBaseName,
        )
        assertEquals(
            NES("Tops"),
            KFileDecl(NES("com.x"), NES("Tops.kt")).facadeBaseName,
        )
    }

    @Test
    fun `facadeBaseName turns hyphens into underscores the way kotlinc names the facade class`() {
        assertEquals(
            NES("Gen_consumer_tags"),
            KFileDecl(NES("kotlinx.html"), NES("gen-consumer-tags.kt")).facadeBaseName,
        )
        assertEquals(
            NES("Gen_tags_h"),
            KFileDecl(NES("kotlinx.html"), NES("gen-tags-h.kt")).facadeBaseName,
        )
        assertEquals(
            NES("Gen_tag_groups"),
            KFileDecl(
                NES("kotlinx.html"),
                NES("src/commonMain/kotlin/gen-tag-groups.kt"),
            ).facadeBaseName,
        )
        assertEquals(
            NES("My_file_common"),
            KFileDecl(NES("com.x"), NES("my-file.common.kt")).facadeBaseName,
        )
    }

    @Test
    fun `hasTopLevelDeclarations is false when both lists are empty`() {
        val file = KFileDecl(NES("com.x"), NES("Tops.kt"))
        file.hasTopLevelDeclarations.shouldBeFalse()
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level function exists`() {
        val file = KFileDecl(
            NES("com.x"),
            NES("Tops.kt"),
            topLevelFunctions = [KFunctionDecl(NES("greet"), KTypeRef.UNIT)],
        )
        file.hasTopLevelDeclarations.shouldBeTrue()
    }

    @Test
    fun `hasTopLevelDeclarations is true when a top-level property exists`() {
        val file = KFileDecl(
            NES("com.x"),
            NES("Tops.kt"),
            topLevelProperties = [KPropertyDecl(NES("name"), KTypeRef.STRING)],
        )
        file.hasTopLevelDeclarations.shouldBeTrue()
    }

    @Test
    fun `INTERFACE rejects a declared superClass`() {
        assertThrows<IllegalArgumentException> {
            KClassDecl(
                packageName = NES("com.x"),
                simpleName = NES("Foo"),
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
            packageName = NES("com.x"),
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
        )
        companion.isCompanion.shouldBeTrue()
        assertEquals(KDeclKind.OBJECT, companion.kind)
    }

    @Test
    fun `companion finds the nested companion object`() {
        val companion = KClassDecl(
            packageName = NES("com.x"),
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
        )
        val owner = KClassDecl(
            packageName = NES("com.x"),
            simpleName = NES("Foo"),
            shape = KPlainClass(),
            nested = [companion],
        )
        assertEquals(companion, owner.companion)
    }

    @Test
    fun `companion returns null when there is none`() {
        val owner = KClassDecl(
            packageName = NES("com.x"),
            simpleName = NES("Foo"),
            shape = KPlainClass(),
        )
        assertNull(owner.companion)
    }

    @Test
    fun `KTypeParam carries variance and upper bounds`() {
        val param = KTypeParam(NES("T"), KVariance.OUT, [KTypeRef.ANY])
        assertEquals(KVariance.OUT, param.variance)
        assertEquals(listOf(KTypeRef.ANY), param.upperBounds)
    }

    @Test
    fun `KTypeParam requires a non-blank name`() {
        assertThrows<IllegalArgumentException> {
            KTypeParam(NES(" "))
        }
    }

    @Test
    fun `KFunctionDecl marks out-of-scope parameter kinds`() {
        val fn = KFunctionDecl(
            name = NES("extFn"),
            returnType = KTypeRef.UNIT,
            skippedParameterKinds = ["ExtensionReceiver"],
        )
        fn.isOutOfScope.shouldBeTrue()
    }

    @Test
    fun `KFunctionDecl with only regular params is in scope`() {
        val fn = KFunctionDecl(name = NES("greet"), returnType = KTypeRef.UNIT)
        fn.isOutOfScope.shouldBeFalse()
    }

    // --- data classes ---

    @Test
    fun `data class with zero primary-constructor params is rejected`() {
        val exception = assertThrows<IllegalArgumentException> {
            KClassDecl(
                packageName = NES("com.x"),
                simpleName = NES("Empty"),
                shape = KPlainClass(isData = true),
                primaryConstructorParams = [],
            )
        }
        exception.message!! shouldContain "data class"
        exception.message!! shouldContain "at least one"
    }

    // enumEntries on a non-ENUM_CLASS shape can no longer be constructed -- the entries parameter
    // lives only on KEnumClass, so the exclusion is a compile error, not a runtime check.

    // --- enum classes ---

    @Test
    fun `KEnumEntry with a body override is out of scope, a plain entry is not`() {
        val waiting = KEnumEntry(NES("WAITING"), hasBodyOverride = true)
        val red = KEnumEntry(NES("RED"))
        waiting.isOutOfScope.shouldBeTrue()
        red.isOutOfScope.shouldBeFalse()
    }

    @Test
    fun `KEnumEntry requires a non-blank name`() {
        assertThrows<IllegalArgumentException> {
            KEnumEntry(NES(""))
        }
    }

    // --- regression: existing KClassDecl construction is unaffected ---

    @Test
    fun `plain KClassDecl with no Phase 4 arguments has all-default Phase 4 fields`() {
        val decl = KClassDecl(packageName = NES("com.x"), simpleName = NES("Foo"), shape = KPlainClass())
        decl.isData.shouldBeFalse()
        decl.primaryConstructorParams.shouldBeEmpty()
        decl.enumEntries.shouldBeEmpty()
    }

    // --- sealed hierarchies ---

    @Test
    fun `a KClassDecl with isSealed false and no sealedSubclasses constructs exactly as before`() {
        val decl = KClassDecl(packageName = NES("com.x"), simpleName = NES("Foo"), shape = KPlainClass())
        decl.isSealed.shouldBeFalse()
        decl.sealedSubclasses.shouldBeEmpty()
    }

    @Test
    fun `a sealed CLASS with sealedSubclasses constructs and exposes both children in declaration order`() {
        val circle = KSealedSubclass(KTypeRef(NES("kettle.sample"), NES("Circle")))
        val square = KSealedSubclass(KTypeRef(NES("kettle.sample"), NES("Square")))
        val decl = KClassDecl(
            packageName = NES("kettle.sample"),
            simpleName = NES("Shape"),
            shape = KPlainClass(isSealed = true, sealedSubclasses = [circle, square]),
        )
        decl.isSealed.shouldBeTrue()
        assertEquals(listOf(circle, square), decl.sealedSubclasses)
    }

    @Test
    fun `a sealed INTERFACE constructs -- Kotlin allows sealed interface`() {
        val decl = KClassDecl(
            packageName = NES("kettle.sample"),
            simpleName = NES("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(
                        KTypeRef(NES("kettle.sample"), NES("Circle")),
                    ),
                ],
            ),
        )
        decl.isSealed.shouldBeTrue()
    }

    // A sealed OBJECT can no longer be constructed -- isSealed lives only on KPlainClass and
    // KInterface, so the exclusion is a compile error, not a runtime IllegalArgumentException.

    // A sealed ENUM_CLASS can no longer be constructed for the same reason -- isSealed does not
    // exist on KEnumClass.

    @Test
    fun `sealedSubclasses without isSealed is rejected -- children without sealedness is a contradiction`() {
        assertThrows<IllegalArgumentException> {
            KPlainClass(
                isSealed = false,
                sealedSubclasses = [
                    KSealedSubclass(
                        KTypeRef(NES("kettle.sample"), NES("Circle")),
                    ),
                ],
            )
        }
    }

    @Test
    fun `KSealedSubclass defaults to isObject false and isTopLevel true`() {
        val subclass = KSealedSubclass(KTypeRef(NES("kettle.sample"), NES("Circle")))
        subclass.isObject.shouldBeFalse()
        subclass.isTopLevel.shouldBeTrue()
    }

    @Test
    fun `KSealedSubclass rejects a type-parameter ref -- a subclass is always a named type`() {
        assertThrows<IllegalArgumentException> {
            KSealedSubclass(KTypeRef.typeParameter(NES("T")))
        }
    }

    // --- KFunctionDecl.extensionReceiver ---

    @Test
    fun `a KFunctionDecl with an extensionReceiver constructs and reports isExtension true`() {
        val fn = KFunctionDecl(
            name = NES("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(
                NES("self"),
                KTypeRef(NES("kettle.sample"), NES("Box")),
            ),
        )
        fn.isExtension.shouldBeTrue()
    }

    @Test
    fun `a KFunctionDecl with no extensionReceiver reports isExtension false`() {
        val fn = KFunctionDecl(name = NES("greet"), returnType = KTypeRef.UNIT)
        fn.isExtension.shouldBeFalse()
    }

    @Test
    fun `an extensionReceiver whose name collides with a value parameter is rejected`() {
        val exception = assertThrows<IllegalArgumentException> {
            KFunctionDecl(
                name = NES("double"),
                returnType = KTypeRef.INT,
                valueParameters = [KValueParam(NES("self"), KTypeRef.INT)],
                extensionReceiver = KValueParam(
                    NES("self"),
                    KTypeRef(NES("kettle.sample"), NES("Box")),
                ),
            )
        }
        exception.message!! shouldContain "double"
        exception.message!! shouldContain "self"
    }

    @Test
    fun `an extension function with a represented receiver and no skipped kinds is not out of scope`() {
        val fn = KFunctionDecl(
            name = NES("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(
                NES("self"),
                KTypeRef(NES("kettle.sample"), NES("Box")),
            ),
        )
        fn.isExtension.shouldBeTrue()
        fn.isOutOfScope.shouldBeFalse()
    }

    @Test
    fun `an extension function that also carries a Context parameter is both extension and out of scope`() {
        val fn = KFunctionDecl(
            name = NES("double"),
            returnType = KTypeRef.INT,
            extensionReceiver = KValueParam(
                NES("self"),
                KTypeRef(NES("kettle.sample"), NES("Box")),
            ),
            skippedParameterKinds = ["Context"],
        )
        fn.isExtension.shouldBeTrue()
        fn.isOutOfScope.shouldBeTrue()
    }

    // --- KFunctionDecl.contextParameters ---

    @Test
    fun `a context parameter whose name collides with a value parameter is rejected`() {
        val exception = assertThrows<IllegalArgumentException> {
            KFunctionDecl(
                name = NES("greet"),
                returnType = KTypeRef.STRING,
                valueParameters = [KValueParam(NES("logger"), KTypeRef.STRING)],
                contextParameters = [
                    KValueParam(
                        NES("logger"),
                        KTypeRef(NES("kettle.sample"), NES("logger")),
                    ),
                ],
            )
        }
        exception.message!! shouldContain "greet"
        exception.message!! shouldContain "logger"
    }

    @Test
    fun `a context parameter whose name collides with the extension receiver is rejected`() {
        val exception = assertThrows<IllegalArgumentException> {
            KFunctionDecl(
                name = NES("greet"),
                returnType = KTypeRef.STRING,
                extensionReceiver = KValueParam(
                    NES("logger"),
                    KTypeRef(NES("kettle.sample"), NES("Box")),
                ),
                contextParameters = [
                    KValueParam(
                        NES("logger"),
                        KTypeRef(NES("kettle.sample"), NES("logger")),
                    ),
                ],
            )
        }
        exception.message!! shouldContain "greet"
        exception.message!! shouldContain "logger"
    }

    @Test
    fun `two context parameters sharing the same name are rejected`() {
        val exception = assertThrows<IllegalArgumentException> {
            KFunctionDecl(
                name = NES("greet"),
                returnType = KTypeRef.STRING,
                contextParameters = [
                    KValueParam(
                        NES("logger"),
                        KTypeRef(NES("kettle.sample"), NES("logger")),
                    ),
                    KValueParam(
                        NES("logger"),
                        KTypeRef(NES("kettle.sample"), NES("logger")),
                    ),
                ],
            )
        }
        exception.message!! shouldContain "greet"
        exception.message!! shouldContain "logger"
    }

    // --- value-class ABI fields ---

    @Test
    fun `KFunctionDecl defaults hasDispatchableTwin to true`() {
        val fn = KFunctionDecl(name = NES("plus"), returnType = KTypeRef.UNIT)
        fn.hasDispatchableTwin.shouldBeTrue()
    }

    @Test
    fun `KFunctionDecl carries an explicit false hasDispatchableTwin`() {
        val fn = KFunctionDecl(name = NES("plus"), returnType = KTypeRef.UNIT, hasDispatchableTwin = false)
        fn.hasDispatchableTwin.shouldBeFalse()
    }

    @Test
    fun `KClassDecl defaults primaryConstructorVisibility to PUBLIC`() {
        val decl = KClassDecl(packageName = NES("com.x"), simpleName = NES("Foo"), shape = KPlainClass())
        assertEquals(KVisibility.PUBLIC, decl.primaryConstructorVisibility)
    }

    @Test
    fun `KClassDecl carries an explicit PRIVATE primaryConstructorVisibility`() {
        val decl = KClassDecl(
            packageName = NES("com.x"),
            simpleName = NES("Foo"),
            shape = KPlainClass(),
            primaryConstructorVisibility = KVisibility.PRIVATE,
        )
        assertEquals(KVisibility.PRIVATE, decl.primaryConstructorVisibility)
    }
}
