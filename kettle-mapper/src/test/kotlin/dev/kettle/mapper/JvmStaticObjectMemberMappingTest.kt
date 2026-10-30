package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.jvmstatic"
private val INT_REF = KTypeRef("kotlin", "Int")
private val ANY_REF = KTypeRef("kotlin", "Any")

/** Mapper level only: proves `KPropertyDecl.jvmGetterIsStatic` drives `mapObjectDef`'s own `jvmOwnerIsStatic`
 *  for a plain object's value, and that `KFunctionDecl.hasDispatchableTwin = false` drives the same
 *  `jvmOwnerIsStatic` outcome for a plain object's own static-only function, while a companion's value
 *  keeps the existing instance-dispatch shape. */
class JvmStaticObjectMemberMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a plain object's static getter maps to a static-dispatch value`() {
        val answer = KPropertyDecl(
            name = "answer",
            type = INT_REF,
            jvmOwnerInternalName = "kettle/jvmstatic/Registry",
            jvmGetterName = "getAnswer",
            jvmGetterIsStatic = true,
        )
        val registry =
            KClassDecl(packageName = PKG, simpleName = "Registry", shape = KObject(), properties = listOf(answer))
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = listOf(registry))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == "answer" }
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
        val registry =
            KClassDecl(packageName = PKG, simpleName = "Registry", shape = KObject(), properties = listOf(plain))
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = listOf(registry))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == "plain" }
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
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                properties = listOf(shared),
            )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = "Holder",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )
        val file = KFileDecl(PKG, Name("Holder.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == "shared" }
        assertFalse(value.jvmOwnerIsStatic, "a companion property must stay instance-dispatched")
    }

    @Test
    fun `a plain object's static-only function with a default-valued parameter maps to static-dispatch methods, not a value-class-member refusal`() {
        val get = KFunctionDecl(
            name = "get",
            returnType = ANY_REF,
            valueParameters = listOf(
                KValueParam("clazz", ANY_REF),
                KValueParam("qualifier", ANY_REF.copy(isNullable = true), hasDefault = true),
            ),
            jvmOwnerInternalName = "kettle/jvmstatic/Registry",
            hasDispatchableTwin = false,
        )
        val registry =
            KClassDecl(packageName = PKG, simpleName = "Registry", shape = KObject(), functions = listOf(get))
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = listOf(registry))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name == "get" }
        assertTrue(
            methods.size >= 2,
            "expected the full-arity method plus a synthesized reduced-arity default overload, got: $methods",
        )
        methods.forEach {
            assertTrue(it.jvmOwnerIsStatic, "a static-only object function must map jvmOwnerIsStatic = true")
        }
    }
}
