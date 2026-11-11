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
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.jvmstatic")

/** Mapper level only: proves `KPropertyDecl.jvmGetterIsStatic` drives `mapObjectDef`'s own `jvmOwnerIsStatic`
 *  for a plain object's value, and that `KFunctionDecl.hasDispatchableTwin = false` drives the same
 *  `jvmOwnerIsStatic` outcome for a plain object's own static-only function, while a companion's value
 *  keeps the existing instance-dispatch shape. */
class JvmStaticObjectMemberMappingTest {
    @Test
    fun `a plain object's static getter maps to a static-dispatch value`() {
        val answer = KPropertyDecl(
            name = NES("answer"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = NES("kettle/jvmstatic/Registry"),
            jvmGetterName = NES("getAnswer"),
            jvmGetterIsStatic = true,
        )
        val registry = KClassDecl(
            packageName = PKG,
            simpleName = NES("Registry"),
            shape = KObject(),
            properties = listOf(answer),
        )
        val file = KFileDecl(PKG, NES("Registry.kt"), classes = listOf(registry))
        val result = KModule(listOf(file)).mapped()

        result.diagnostics.shouldBeEmpty()
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == NES("answer") }
        withClue("expected a static-getter object property to map jvmOwnerIsStatic = true") {
            value.jvmOwnerIsStatic.shouldBeTrue()
        }
    }

    @Test
    fun `a plain object's non-static getter keeps the instance-dispatch control`() {
        val plain = KPropertyDecl(
            name = NES("plain"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = NES("kettle/jvmstatic/Registry"),
            jvmGetterName = NES("getPlain"),
        )
        val registry = KClassDecl(
            packageName = PKG,
            simpleName = NES("Registry"),
            shape = KObject(),
            properties = [plain],
        )
        val file = KFileDecl(PKG, NES("Registry.kt"), classes = [registry])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == NES("plain") }
        withClue("an ordinary object property must stay instance-dispatched") {
            value.jvmOwnerIsStatic.shouldBeFalse()
        }
    }

    @Test
    fun `a companion's property keeps the instance-dispatch control regardless of jvmGetterIsStatic default`() {
        val shared = KPropertyDecl(
            name = NES("shared"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = NES($$"kettle/jvmstatic/Holder$Companion"),
            jvmGetterName = NES("getShared"),
        )
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            properties = listOf(shared),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = listOf(companion),
        )
        val file = KFileDecl(PKG, NES("Holder.kt"), classes = listOf(holder))
        val result = KModule(listOf(file)).mapped()

        result.diagnostics.shouldBeEmpty()
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single { it.name == NES("shared") }
        withClue("a companion property must stay instance-dispatched") {
            value.jvmOwnerIsStatic.shouldBeFalse()
        }
    }

    @Test
    fun `a plain object's static-only function with a default-valued parameter maps to static-dispatch methods, not a value-class-member refusal`() {
        val get = KFunctionDecl(
            name = NES("get"),
            returnType = KTypeRef.ANY,
            valueParameters = [
                KValueParam(NES("clazz"), KTypeRef.ANY),
                KValueParam(NES("qualifier"), KTypeRef.ANY.copy(isNullable = true), hasDefault = true),
            ],
            jvmOwnerInternalName = NES("kettle/jvmstatic/Registry"),
            hasDispatchableTwin = false,
        )
        val registry = KClassDecl(packageName = PKG, simpleName = NES("Registry"), shape = KObject(), functions = [get])
        val file = KFileDecl(PKG, NES("Registry.kt"), classes = [registry])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name == NES("get") }
        withClue("expected the full-arity method plus a synthesized reduced-arity default overload") {
            methods.size shouldBeGreaterThanOrEqual 2
        }
        methods.forEach {
            withClue("a static-only object function must map jvmOwnerIsStatic = true") {
                it.jvmOwnerIsStatic.shouldBeTrue()
            }
        }
    }
}
