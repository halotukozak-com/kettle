package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "arrow.core"

private val ANY_REF = KTypeRef("kotlin", "Any")
private val STRING_REF = KTypeRef("kotlin", "String")

/**
 * Pins the companion type-handle contract: a top-level class/interface/data class with a Kotlin companion
 * gets a member-less nested class named after the companion plus a field-backed `val` of that type, so
 * `Owner.Companion` resolves both as a type and as a value.
 */
class CompanionHandleMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a plain class with a companion gets a nested handle class and a field-backed val`() {
        val make = KFunctionDecl("make", STRING_REF)
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(make),
            )
        val widget =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, "Widget")

        val handleClass = objectDef.nestedClasses.single { it.simpleName == "Companion" }
        assertEquals(owner, handleClass.owner)
        assertTrue(handleClass.methods.isEmpty())
        assertTrue(handleClass.values.isEmpty())
        assertTrue(handleClass.ctorParams.isEmpty())

        val handleVal = objectDef.values.single { it.name == "Companion" }
        assertEquals(Scala3TypeRef("", "Companion", owner = owner), handleVal.type)
        assertEquals("Companion", handleVal.jvmFieldName)
        assertNull(handleVal.jvmGetterName)
        assertEquals("arrow/core/Widget\$Companion", handleVal.jvmOwnerInternalName)

        assertTrue(objectDef.methods.any { it.name == "make" })
    }

    @Test
    fun `an interface with a companion gets the same handle on its objectDef`() {
        val companion = KClassDecl(packageName = PKG, simpleName = "Companion", shape = KObject(isCompanion = true))
        val body = KClassDecl(packageName = PKG, simpleName = "Body", shape = KInterface(), nested = listOf(companion))

        val result = mapModule(fileWith(body))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == "Companion" })
        assertTrue(objectDef.values.any { it.name == "Companion" })
    }

    @Test
    fun `a data class with a companion keeps apply and unapply alongside the handle`() {
        val companion = KClassDecl(packageName = PKG, simpleName = "Companion", shape = KObject(isCompanion = true))
        val point =
            KClassDecl(
                packageName = PKG,
                simpleName = "Point",
                shape = KPlainClass(isData = true),
                primaryConstructorParams = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))),
                nested = listOf(companion),
            )

        val result = mapModule(fileWith(point))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == "Companion" })
        assertTrue(objectDef.values.any { it.name == "Companion" })
        assertTrue(objectDef.methods.any { it.name == "apply" })
        assertTrue(objectDef.methods.any { it.name == "unapply" })
    }

    @Test
    fun `a nested class plus a companion both land in nestedClasses without dropping either`() {
        val inner = KClassDecl(packageName = PKG, simpleName = "Inner", shape = KPlainClass(), superClass = ANY_REF)
        val companion = KClassDecl(packageName = PKG, simpleName = "Companion", shape = KObject(isCompanion = true))
        val widget =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(inner, companion),
            )

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(listOf("Inner", "Companion"), objectDef.nestedClasses.map { it.simpleName })
    }

    @Test
    fun `a custom-named companion gets a handle named after itself`() {
        val companion = KClassDecl(packageName = PKG, simpleName = "Factory", shape = KObject(isCompanion = true))
        val widget =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, "Widget")

        assertTrue(objectDef.nestedClasses.any { it.simpleName == "Factory" })
        val handleVal = objectDef.values.single { it.name == "Factory" }
        assertEquals(Scala3TypeRef("", "Factory", owner = owner), handleVal.type)
        assertEquals("Factory", handleVal.jvmFieldName)
        assertEquals("arrow/core/Widget\$Factory", handleVal.jvmOwnerInternalName)
    }

    @Test
    fun `a companion explicitly extending its outer class gets a handle that extends it too`() {
        // kotlinx-serialization's real shape: `companion object Default : Json(...)`, so
        // `Json.Default.configuration` resolves via ordinary inheritance from `Json` with no cast needed.
        val widgetRef = KTypeRef(PKG, "Widget")
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Default",
                shape = KObject(isCompanion = true),
                superClass = widgetRef,
            )
        val widget =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val handleClass = objectDef.nestedClasses.single { it.simpleName == "Default" }
        assertEquals(Scala3TypeRef(PKG, "Widget"), handleClass.classParent)
    }

    @Test
    fun `a class without a companion gets no handle`() {
        val widget = KClassDecl(packageName = PKG, simpleName = "Widget", shape = KPlainClass(), superClass = ANY_REF)

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef
        assertNull(objectDef)
    }

    @Test
    fun `a class with nested classes but no companion leaves nestedClasses unaffected`() {
        val inner = KClassDecl(packageName = PKG, simpleName = "Inner", shape = KPlainClass(), superClass = ANY_REF)
        val widget =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(inner),
            )

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(listOf("Inner"), objectDef.nestedClasses.map { it.simpleName })
        assertFalse(objectDef.values.any { it.name == "Companion" })
    }
}
