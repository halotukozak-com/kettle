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
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("arrow.core")

/**
 * Pins the companion type-handle contract: a top-level class/interface/data class with a Kotlin companion
 * gets a member-less nested class named after the companion plus a field-backed `val` of that type, so
 * `Owner.Companion` resolves both as a type and as a value.
 */
class CompanionHandleMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    @Test
    fun `a plain class with a companion gets a nested handle class and a field-backed val`() {
        val make = KFunctionDecl(NES("make"), KTypeRef.STRING)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [make],
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, NES("Widget"))

        val handleClass = objectDef.nestedClasses.single { it.simpleName == NES("Companion") }
        assertEquals(owner, handleClass.owner)
        assertTrue(handleClass.methods.isEmpty())
        assertTrue(handleClass.values.isEmpty())
        assertTrue(handleClass.ctorParams.isEmpty())

        val handleVal = objectDef.values.single { it.name == NES("Companion") }
        assertEquals(Scala3TypeRef(null, NES("Companion"), owner = owner), handleVal.type)
        assertEquals(NES("Companion"), handleVal.jvmFieldName)
        assertNull(handleVal.jvmGetterName)
        assertEquals(NES("arrow/core/Widget\$Companion"), handleVal.jvmOwnerInternalName)

        assertTrue(objectDef.methods.any { it.name == NES("make") })
    }

    @Test
    fun `an interface with a companion gets the same handle on its objectDef`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val body =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Body"),
                shape = KInterface(),
                nested = [companion],
            )

        val result = fileWith(body).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == NES("Companion") })
        assertTrue(objectDef.values.any { it.name == NES("Companion") })
    }

    @Test
    fun `a data class with a companion keeps apply and unapply alongside the handle`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val point = KClassDecl(
            packageName = PKG,
            simpleName = NES("Point"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT)],
            nested = [companion],
        )

        val result = fileWith(point).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == NES("Companion") })
        assertTrue(objectDef.values.any { it.name == NES("Companion") })
        assertTrue(objectDef.methods.any { it.name == NES("apply") })
        assertTrue(objectDef.methods.any { it.name == NES("unapply") })
    }

    @Test
    fun `a nested class plus a companion both land in nestedClasses without dropping either`() {
        val inner =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Inner"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
            )
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner, companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(
            [NES("Inner"), NES("Companion")],
            objectDef.nestedClasses.map { it.simpleName },
        )
    }

    @Test
    fun `a custom-named companion gets a handle named after itself`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Factory"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val owner = Scala3TypeRef(PKG, NES("Widget"))

        assertTrue(objectDef.nestedClasses.any { it.simpleName == NES("Factory") })
        val handleVal = objectDef.values.single { it.name == NES("Factory") }
        assertEquals(Scala3TypeRef(null, NES("Factory"), owner = owner), handleVal.type)
        assertEquals(NES("Factory"), handleVal.jvmFieldName)
        assertEquals(NES("arrow/core/Widget\$Factory"), handleVal.jvmOwnerInternalName)
    }

    @Test
    fun `a companion explicitly extending its outer class gets a handle that extends it too`() {
        // kotlinx-serialization's real shape: `companion object Default : Json(...)`, so
        // `Json.Default.configuration` resolves via ordinary inheritance from `Json` with no cast needed.
        val widgetRef = KTypeRef(PKG, NES("Widget"))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Default"),
            shape = KObject(isCompanion = true),
            superClass = widgetRef,
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        val handleClass = objectDef.nestedClasses.single { it.simpleName == NES("Default") }
        assertEquals(Scala3TypeRef(PKG, NES("Widget")), handleClass.classParent)
    }

    @Test
    fun `a class without a companion gets no handle`() {
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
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
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Inner"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
            )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals([NES("Inner")], objectDef.nestedClasses.map { it.simpleName })
        assertFalse(objectDef.values.any { it.name == NES("Companion") })
    }
}
