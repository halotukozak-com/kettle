package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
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

private val PKG = Name("arrow.core")

/**
 * Pins the companion type-handle contract: a top-level class/interface/data class with a Kotlin companion
 * gets a member-less nested class named after the companion plus a field-backed `val` of that type, so
 * `Owner.Companion` resolves both as a type and as a value.
 */
class CompanionHandleMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())])

    @Test
    fun `a plain class with a companion gets a nested handle class and a field-backed val`() {
        val make = KFunctionDecl(Name("make"), KTypeRef.STRING)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = Name("Companion"),
            shape = KObject(isCompanion = true),
            functions = [make],
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, Name("Widget"))

        val handleClass = objectDef.nestedClasses.single { it.simpleName == Name("Companion") }
        assertEquals(owner, handleClass.owner)
        assertTrue(handleClass.methods.isEmpty())
        assertTrue(handleClass.values.isEmpty())
        assertTrue(handleClass.ctorParams.isEmpty())

        val handleVal = objectDef.values.single { it.name == Name("Companion") }
        assertEquals(Scala3TypeRef(null, Name("Companion"), owner = owner), handleVal.type)
        assertEquals(Name("Companion"), handleVal.jvmFieldName)
        assertNull(handleVal.jvmGetterName)
        assertEquals(Name("arrow/core/Widget\$Companion"), handleVal.jvmOwnerInternalName)

        assertTrue(objectDef.methods.any { it.name == Name("make") })
    }

    @Test
    fun `an interface with a companion gets the same handle on its objectDef`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = Name("Companion"), shape = KObject(isCompanion = true))
        val body = KClassDecl(packageName = PKG, simpleName = Name("Body"), shape = KInterface(), nested = [companion])

        val result = fileWith(body).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == Name("Companion") })
        assertTrue(objectDef.values.any { it.name == Name("Companion") })
    }

    @Test
    fun `a data class with a companion keeps apply and unapply alongside the handle`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = Name("Companion"), shape = KObject(isCompanion = true))
        val point = KClassDecl(
            packageName = PKG,
            simpleName = Name("Point"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("x"), KTypeRef.INT)],
            nested = [companion],
        )

        val result = fileWith(point).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == Name("Companion") })
        assertTrue(objectDef.values.any { it.name == Name("Companion") })
        assertTrue(objectDef.methods.any { it.name == Name("apply") })
        assertTrue(objectDef.methods.any { it.name == Name("unapply") })
    }

    @Test
    fun `a nested class plus a companion both land in nestedClasses without dropping either`() {
        val inner =
            KClassDecl(packageName = PKG, simpleName = Name("Inner"), shape = KPlainClass(), superClass = KTypeRef.ANY)
        val companion =
            KClassDecl(packageName = PKG, simpleName = Name("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner, companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(listOf(Name("Inner"), Name("Companion")), objectDef.nestedClasses.map { it.simpleName })
    }

    @Test
    fun `a custom-named companion gets a handle named after itself`() {
        val companion = KClassDecl(packageName = PKG, simpleName = Name("Factory"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, Name("Widget"))

        assertTrue(objectDef.nestedClasses.any { it.simpleName == Name("Factory") })
        val handleVal = objectDef.values.single { it.name == Name("Factory") }
        assertEquals(Scala3TypeRef(null, Name("Factory"), owner = owner), handleVal.type)
        assertEquals(Name("Factory"), handleVal.jvmFieldName)
        assertEquals(Name("arrow/core/Widget\$Factory"), handleVal.jvmOwnerInternalName)
    }

    @Test
    fun `a companion explicitly extending its outer class gets a handle that extends it too`() {
        // kotlinx-serialization's real shape: `companion object Default : Json(...)`, so
        // `Json.Default.configuration` resolves via ordinary inheritance from `Json` with no cast needed.
        val widgetRef = KTypeRef(PKG, Name("Widget"))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = Name("Default"),
            shape = KObject(isCompanion = true),
            superClass = widgetRef,
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val handleClass = objectDef.nestedClasses.single { it.simpleName == Name("Default") }
        assertEquals(Scala3TypeRef(PKG, Name("Widget")), handleClass.classParent)
    }

    @Test
    fun `a class without a companion gets no handle`() {
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef
        assertNull(objectDef)
    }

    @Test
    fun `a class with nested classes but no companion leaves nestedClasses unaffected`() {
        val inner =
            KClassDecl(packageName = PKG, simpleName = Name("Inner"), shape = KPlainClass(), superClass = KTypeRef.ANY)
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(listOf(Name("Inner")), objectDef.nestedClasses.map { it.simpleName })
        assertFalse(objectDef.values.any { it.name == Name("Companion") })
    }
}
