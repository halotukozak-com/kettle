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
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val BOX_REF = KTypeRef(PKG, NES("Box"))
private val MONEY_REF = KTypeRef(PKG, NES("Money"))

/**
 * Extension-function/property mapping coverage at the mapper level only: hand-built [KModule] fixtures run
 * straight through [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked.
 */
class ExtensionMappingTest {
    @Test
    fun `a top-level extension function maps into the package facade with its receiver as clause 1`() {
        val fn = KFunctionDecl(
            NES("double"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single().unit
        unit.objectDef.shouldNotBeNull().simpleName.toString() shouldEndWith $$"$package"
        val method = unit.objectDef.shouldNotBeNull().methods.single()
        method.receiverParam?.name?.toString() shouldBe "self"
        method.receiverParam?.type shouldBe Scala3TypeRef(PKG, NES("Box"))
        method.params.shouldBeEmpty()
        method.isExtension.shouldBeTrue()
    }

    @Test
    fun `an extension function with its own parameters keeps both clauses`() {
        val fn = KFunctionDecl(
            NES("double"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
            valueParameters = [KValueParam(NES("n"), KTypeRef.INT)],
        )
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.receiverParam.shouldNotBeNull()
        method.params.map { it.name.toString() } shouldBe listOf("n")
    }

    @Test
    fun `an object-member extension function maps with the same receiver shape`() {
        val fn = KFunctionDecl(
            NES("double"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val helpers = KClassDecl(packageName = PKG, simpleName = NES("Helpers"), shape = KObject(), functions = [fn])
        val file = KFileDecl(PKG, NES("Ext.kt"), classes = [helpers])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val objectDef = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
        objectDef.methods
            .single()
            .receiverParam
            ?.type
            ?.dottedName shouldBe NES("kettle.sample.Box")
    }

    @Test
    fun `a class-member extension function maps with the same receiver shape and no marker for the enclosing class`() {
        val fn = KFunctionDecl(
            NES("double"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [fn],
        )
        val file = KFileDecl(PKG, NES("Ext.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef.shouldNotBeNull()
        val method = classDef.methods.single()
        method.receiverParam.shouldNotBeNull()
        method.receiverParam?.name?.toString() shouldBe "self"
        method.params.shouldBeEmpty()
    }

    @Test
    fun `two extension functions with the same name and different receiver types map to two independent DefDefs with distinct receiver types`() {
        val describeOnBox = KFunctionDecl(
            NES("describe"),
            KTypeRef.STRING,
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val describeOnMoney = KFunctionDecl(
            NES("describe"),
            KTypeRef.STRING,
            extensionReceiver = KValueParam(NES("self"), MONEY_REF),
        )
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [describeOnBox, describeOnMoney])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
        methods shouldHaveSize 2
        methods.filterNot { it.name == NES("describe") }.shouldBeEmpty()
        methods.map { it.receiverParam?.type }.toSet() shouldBe
            setOf(Scala3TypeRef(PKG, NES("Box")), Scala3TypeRef(PKG, NES("Money")))
    }

    @Test
    fun `an unrepresentable-receiver extension function is reported and skipped, not emitted`() {
        // An ordinary applied receiver type (List<String>) and an ordinary dotted nested-class reference
        // are both representable -- use a nested reference with a non-identifier path segment instead,
        // which stays genuinely unrepresentable.
        val nestedReceiverType = KTypeRef(PKG, NES("Outer.9Inner"))
        val fn = KFunctionDecl(
            NES("double"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), nestedReceiverType),
        )
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.units.shouldBeEmpty()
        result.diagnostics shouldHaveSize 1
        result.diagnostics.single() shouldContain "nested-class reference"
        result.diagnostics.single() shouldContain "double"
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
        shouldNotThrowAny {
            val fn = KFunctionDecl(
                NES("double"),
                KTypeRef.INT,
                extensionReceiver = KValueParam(NES("self"), BOX_REF),
            )
            val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
            KModule([file]).mapped()
        }

        val thrown = shouldThrow<IllegalArgumentException> {
            KFunctionDecl(
                NES("double"),
                KTypeRef.INT,
                extensionReceiver = KValueParam(NES("self"), BOX_REF),
                valueParameters = [KValueParam(NES("self"), KTypeRef.INT)],
            )
        }
        thrown.message.shouldNotBeNull() shouldContain "collides"
    }

    @Test
    fun `a non-extension function still maps with a null receiverParam`() {
        val fn = KFunctionDecl(NES("triple"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.receiverParam.shouldBeNull()
        method.isExtension.shouldBeFalse()
    }

    /**
     * Extension properties are not handled: [Scala3ValDef] carries no receiver concept at all — this test
     * simply demonstrates a plain property still maps as before, with nothing resembling a receiver
     * anywhere on the resulting value.
     */
    @Test
    fun `an extension PROPERTY is not handled by this phase`() {
        val prop = KPropertyDecl(NES("size"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelProperties = [prop])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val value = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .values
            .single()
        value.name.toString() shouldBe "size"
        // Scala3ValDef has no receiverParam field at all -- there is nothing to assert null on, which is
        // itself the point: extension properties are simply not a construct this phase's model recognizes.
    }
}
