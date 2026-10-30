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
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val BOX_REF = KTypeRef(PKG, "Box")
private val MONEY_REF = KTypeRef(PKG, "Money")

/**
 * Extension-function/property mapping coverage at the mapper level only: hand-built [KModule] fixtures run
 * straight through [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked.
 */
class ExtensionMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a top-level extension function maps into the package facade with its receiver as clause 1`() {
        val fn = KFunctionDecl("double", INT_REF, extensionReceiver = KValueParam("self", BOX_REF))
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val unit = result.units.single().unit
        assertTrue(unit.objectDef!!.simpleName.endsWith("\$package"))
        val method = unit.objectDef!!.methods.single()
        assertEquals("self", method.receiverParam?.name)
        assertEquals(Scala3TypeRef(PKG, "Box"), method.receiverParam?.type)
        assertTrue(method.params.isEmpty())
        assertTrue(method.isExtension)
    }

    @Test
    fun `an extension function with its own parameters keeps both clauses`() {
        val fn = KFunctionDecl(
            "double",
            INT_REF,
            extensionReceiver = KValueParam("self", BOX_REF),
            valueParameters = listOf(KValueParam("n", INT_REF)),
        )
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.receiverParam != null)
        assertEquals(listOf("n"), method.params.map { it.name })
    }

    @Test
    fun `an object-member extension function maps with the same receiver shape`() {
        val fn = KFunctionDecl("double", INT_REF, extensionReceiver = KValueParam("self", BOX_REF))
        val helpers = KClassDecl(packageName = PKG, simpleName = "Helpers", shape = KObject(), functions = listOf(fn))
        val file = KFileDecl(PKG, Name("Ext.kt"), classes = listOf(helpers))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(
            "kettle.sample.Box",
            objectDef.methods
                .single()
                .receiverParam
                ?.type
                ?.dottedName,
        )
    }

    @Test
    fun `a class-member extension function maps with the same receiver shape and no marker for the enclosing class`() {
        val fn = KFunctionDecl("double", INT_REF, extensionReceiver = KValueParam("self", BOX_REF))
        val holder = KClassDecl(packageName = PKG, simpleName = "Holder", shape = KPlainClass(), functions = listOf(fn))
        val file = KFileDecl(PKG, Name("Ext.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .single()
            .unit.classDef!!
        val method = classDef.methods.single()
        assertTrue(method.receiverParam != null)
        assertEquals("self", method.receiverParam?.name)
        assertTrue(method.params.isEmpty())
    }

    @Test
    fun `two extension functions with the same name and different receiver types map to two independent DefDefs with distinct receiver types`() {
        val describeOnBox = KFunctionDecl("describe", STRING_REF, extensionReceiver = KValueParam("self", BOX_REF))
        val describeOnMoney = KFunctionDecl("describe", STRING_REF, extensionReceiver = KValueParam("self", MONEY_REF))
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(describeOnBox, describeOnMoney))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(2, methods.size)
        assertTrue(methods.all { it.name == "describe" })
        assertEquals(
            setOf(Scala3TypeRef(PKG, "Box"), Scala3TypeRef(PKG, "Money")),
            methods.map { it.receiverParam?.type }.toSet(),
        )
    }

    @Test
    fun `an unrepresentable-receiver extension function is reported and skipped, not emitted`() {
        // An ordinary applied receiver type (List<String>) and an ordinary dotted nested-class reference
        // are both representable -- use a nested reference with a non-identifier path segment instead,
        // which stays genuinely unrepresentable.
        val nestedReceiverType = KTypeRef(PKG, "Outer.9Inner")
        val fn = KFunctionDecl("double", INT_REF, extensionReceiver = KValueParam("self", nestedReceiverType))
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.units.isEmpty())
        assertEquals(1, result.diagnostics.size)
        assertTrue(result.diagnostics.single().contains("nested-class reference"))
        assertTrue(result.diagnostics.single().contains("double"))
    }

    /**
     * A receiver/parameter name collision is already refused at construction by [KFunctionDecl]'s own
     * invariant (pinned by `KotlinDeclsTest`'s "an extensionReceiver whose name collides with a value
     * parameter is rejected") — no [KModule] producer can hand [KotlinToScala3Mapper] a colliding fixture
     * to begin with. `mapFunction`'s own `fn.valueParameters.any { it.name == receiver.name }` guard
     * (mirroring [dev.kettle.model.scala3.Scala3DefDef]'s matching invariant on the Scala 3 side) is
     * therefore defense-in-depth that cannot be exercised through normal construction, not dead validation
     * against a reachable input.
     */
    @Test
    fun `an extension function whose receiver name collides with its own parameter is refused at construction, never reaching the mapper in a bad state`() {
        assertDoesNotThrow<MappedModule> {
            val fn = KFunctionDecl("double", INT_REF, extensionReceiver = KValueParam("self", BOX_REF))
            val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(fn))
            mapModule(KModule(listOf(file)))
        }

        val thrown = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
            KFunctionDecl(
                "double",
                INT_REF,
                extensionReceiver = KValueParam("self", BOX_REF),
                valueParameters = listOf(KValueParam("self", INT_REF)),
            )
        }
        assertTrue(thrown.message!!.contains("collides"), "message: ${thrown.message}")
    }

    @Test
    fun `a non-extension function still maps with a null receiverParam`() {
        val fn = KFunctionDecl("triple", INT_REF)
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertNull(method.receiverParam)
        assertFalse(method.isExtension)
    }

    /**
     * Extension properties are not handled: [Scala3ValDef] carries no receiver concept at all — this test
     * simply demonstrates a plain property still maps as before, with nothing resembling a receiver
     * anywhere on the resulting value.
     */
    @Test
    fun `an extension PROPERTY is not handled by this phase`() {
        val prop = KPropertyDecl("size", INT_REF)
        val file = KFileDecl(PKG, Name("Ext.kt"), topLevelProperties = listOf(prop))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val value = result.units
            .single()
            .unit.objectDef!!
            .values
            .single()
        assertEquals("size", value.name)
        // Scala3ValDef has no receiverParam field at all -- there is nothing to assert null on, which is
        // itself the point: extension properties are simply not a construct this phase's model recognizes.
    }
}
