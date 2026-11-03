package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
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

private val PKG = Name("kettle.jvmstatic")

/** Mapper level only: proves `KPropertyDecl.jvmGetterIsStatic` drives `mapObjectDef`'s own `jvmOwnerIsStatic`
 *  for a plain object's value, and that `KFunctionDecl.hasDispatchableTwin = false` drives the same
 *  `jvmOwnerIsStatic` outcome for a plain object's own static-only function, while a companion's value
 *  keeps the existing instance-dispatch shape. */
class JvmStaticObjectMemberMappingTest {
    @Test
    fun `a plain object's static getter maps to a static-dispatch value`() {
        val answer = KPropertyDecl(
            name = Name("answer"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = Name("kettle/jvmstatic/Registry"),
            jvmGetterName = Name("getAnswer"),
            jvmGetterIsStatic = true,
        )
        val registry =
            KClassDecl(packageName = PKG, simpleName = Name("Registry"), shape = KObject(), properties = listOf(answer))
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = listOf(registry))
        val result = KModule(listOf(file)).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == Name("answer") }
        assertTrue(value.jvmOwnerIsStatic, "expected a static-getter object property to map jvmOwnerIsStatic = true")
    }

    @Test
    fun `a plain object's non-static getter keeps the instance-dispatch control`() {
        val plain = KPropertyDecl(
            name = Name("plain"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = Name("kettle/jvmstatic/Registry"),
            jvmGetterName = Name("getPlain"),
        )
        val registry =
            KClassDecl(packageName = PKG, simpleName = Name("Registry"), shape = KObject(), properties = [plain])
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = [registry])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == Name("plain") }
        assertFalse(value.jvmOwnerIsStatic, "an ordinary object property must stay instance-dispatched")
    }

    @Test
    fun `a companion's property keeps the instance-dispatch control regardless of jvmGetterIsStatic default`() {
        val shared = KPropertyDecl(
            name = Name("shared"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = Name("kettle/jvmstatic/Holder\$Companion"),
            jvmGetterName = Name("getShared"),
        )
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = Name("Companion"),
            shape = KObject(isCompanion = true),
            properties = listOf(shared),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = Name("Holder"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = listOf(companion),
        )
        val file = KFileDecl(PKG, Name("Holder.kt"), classes = listOf(holder))
        val result = KModule(listOf(file)).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == Name("shared") }
        assertFalse(value.jvmOwnerIsStatic, "a companion property must stay instance-dispatched")
    }

    @Test
    fun `a plain object's static-only function with a default-valued parameter maps to static-dispatch methods, not a value-class-member refusal`() {
        val get = KFunctionDecl(
            name = Name("get"),
            returnType = KTypeRef.ANY,
            valueParameters = [
                KValueParam(Name("clazz"), KTypeRef.ANY),
                KValueParam(Name("qualifier"), KTypeRef.ANY.copy(isNullable = true), hasDefault = true),
            ],
            jvmOwnerInternalName = Name("kettle/jvmstatic/Registry"),
            hasDispatchableTwin = false,
        )
        val registry =
            KClassDecl(packageName = PKG, simpleName = Name("Registry"), shape = KObject(), functions = [get])
        val file = KFileDecl(PKG, Name("Registry.kt"), classes = [registry])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name == Name("get") }
        assertTrue(
            methods.size >= 2,
            "expected the full-arity method plus a synthesized reduced-arity default overload, got: $methods",
        )
        methods.forEach {
            assertTrue(it.jvmOwnerIsStatic, "a static-only object function must map jvmOwnerIsStatic = true")
        }
    }
}
