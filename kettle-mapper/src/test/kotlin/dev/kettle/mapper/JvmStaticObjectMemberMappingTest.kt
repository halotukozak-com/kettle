package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.jvmstatic"
private val INT_REF = KTypeRef("kotlin", "Int")
private val ANY_REF = KTypeRef("kotlin", "Any")

/** Mapper level only: proves `KPropertyDecl.jvmGetterIsStatic` drives `mapObjectDef`'s own `jvmOwnerIsStatic`
 *  for a plain object's value, while a companion's value keeps the existing instance-dispatch shape. */
class JvmStaticObjectMemberMappingTest {
    private fun mapModule(module: KModule) = module.map()

    @Test
    fun `a plain object's static getter maps to a static-dispatch value`() {
        val answer = KPropertyDecl(
            name = "answer",
            type = INT_REF,
            jvmOwnerInternalName = "kettle/jvmstatic/Registry",
            jvmGetterName = "getAnswer",
            jvmGetterIsStatic = true,
        )
        val registry = KClassDecl(PKG, "Registry", KDeclKind.OBJECT, properties = listOf(answer))
        val file = KFileDecl(PKG, "Registry.kt", classes = listOf(registry))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units.single().unit.objectDef!!.values.single { it.name == "answer" }
        assertTrue(value.jvmOwnerIsStatic, "expected a static-getter object property to map jvmOwnerIsStatic = true")
    }

    @Test
    fun `a plain object's non-static getter keeps the instance-dispatch control`() {
        val plain = KPropertyDecl(
            name = "plain",
            type = INT_REF,
            jvmOwnerInternalName = "kettle/jvmstatic/Registry",
            jvmGetterName = "getPlain",
        )
        val registry = KClassDecl(PKG, "Registry", KDeclKind.OBJECT, properties = listOf(plain))
        val file = KFileDecl(PKG, "Registry.kt", classes = listOf(registry))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units.single().unit.objectDef!!.values.single { it.name == "plain" }
        assertFalse(value.jvmOwnerIsStatic, "an ordinary object property must stay instance-dispatched")
    }

    @Test
    fun `a companion's property keeps the instance-dispatch control regardless of jvmGetterIsStatic default`() {
        val shared = KPropertyDecl(
            name = "shared",
            type = INT_REF,
            jvmOwnerInternalName = "kettle/jvmstatic/Holder\$Companion",
            jvmGetterName = "getShared",
        )
        val companion = KClassDecl(PKG, "Companion", KDeclKind.OBJECT, isCompanion = true, properties = listOf(shared))
        val holder = KClassDecl(PKG, "Holder", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(companion))
        val file = KFileDecl(PKG, "Holder.kt", classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units.single().unit.objectDef!!.values.single { it.name == "shared" }
        assertFalse(value.jvmOwnerIsStatic, "a companion property must stay instance-dispatched")
    }
}
