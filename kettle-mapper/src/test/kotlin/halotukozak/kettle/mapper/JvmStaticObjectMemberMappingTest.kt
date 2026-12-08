package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.objectClass
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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
            jvmOwnerInternalName = JvmInternalName("kettle/jvmstatic/Registry"),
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
        val value = result
            .objectClass()
            .values
            .single { it.name == NES("answer") }
        value.jvmOwnerIsStatic.shouldBeTrue()
    }

    @Test
    fun `a plain object's non-static getter keeps the instance-dispatch control`() {
        val plain = KPropertyDecl(
            name = NES("plain"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = JvmInternalName("kettle/jvmstatic/Registry"),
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
        val value = result
            .objectClass()
            .values
            .single { it.name == NES("plain") }
        value.jvmOwnerIsStatic.shouldBeFalse()
    }

    @Test
    fun `a companion's property keeps the instance-dispatch control regardless of jvmGetterIsStatic default`() {
        val shared = KPropertyDecl(
            name = NES("shared"),
            type = KTypeRef.INT,
            jvmOwnerInternalName = JvmInternalName($$"kettle/jvmstatic/Holder$Companion"),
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
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = listOf(companion),
        )
        val file = KFileDecl(PKG, NES("Holder.kt"), classes = listOf(holder))
        val result = KModule(listOf(file)).mapped()

        result.diagnostics.shouldBeEmpty()
        val value = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("shared") }
        value.jvmOwnerIsStatic.shouldBeFalse()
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
            jvmOwnerInternalName = JvmInternalName("kettle/jvmstatic/Registry"),
            hasDispatchableTwin = false,
        )
        val registry = KClassDecl(packageName = PKG, simpleName = NES("Registry"), shape = KObject(), functions = [get])
        val file = KFileDecl(PKG, NES("Registry.kt"), classes = [registry])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result
            .objectClass()
            .methods
            .filter { it.name == NES("get") }
        methods.size shouldBeGreaterThanOrEqual 2
        methods.forAll { it.jvmOwnerIsStatic.shouldBeTrue() }
    }

    @Test
    fun `every static method of an object, reduced-arity overloads included, gets a name that cannot meet Kotlin's static one`() {
        val get = KFunctionDecl(
            name = NES("get"),
            returnType = KTypeRef.ANY,
            valueParameters = [
                KValueParam(NES("clazz"), KTypeRef.ANY),
                KValueParam(NES("qualifier"), KTypeRef.ANY.copy(isNullable = true), hasDefault = true),
            ],
            jvmOwnerInternalName = JvmInternalName("kettle/jvmstatic/Registry"),
            hasDispatchableTwin = false,
        )
        val registry = KClassDecl(packageName = PKG, simpleName = NES("Registry"), shape = KObject(), functions = [get])
        val result = KModule([KFileDecl(PKG, NES("Registry.kt"), classes = [registry])]).mapped()

        val methods = result.objectClass().methods.filter { it.name == NES("get") }
        methods.size shouldBeGreaterThanOrEqual 2
        methods.forAll { it.targetName shouldEqual NES("get\$static") }
    }
}
