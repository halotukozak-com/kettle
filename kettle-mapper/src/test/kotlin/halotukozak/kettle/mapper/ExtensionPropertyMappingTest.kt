package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.extensionPropertyAccessors
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val T_REF = KTypeRef.typeParameter(NES("T"))
private val BOX_OF_T = KTypeRef(PKG, NES("Box"), [T_REF])

/** Mapper-level coverage of the accessor functions an extension property lowers to; no scalac involved. */
class ExtensionPropertyMappingTest {
    private fun accessors(isVar: Boolean) = extensionPropertyAccessors(
        name = NES("value"),
        receiver = KValueParam(NES("self"), BOX_OF_T),
        typeParameters = [KTypeParam(NES("T"))],
        type = T_REF,
        getterJvmName = NES("getValue"),
        setterJvmName = if (isVar) NES("setValue") else null,
        isAbstract = false,
        isFinal = true,
        visibility = KVisibility.PUBLIC,
        location = KSourceLocation(NES("Ext.kt"), 1),
        jvmOwnerInternalName = JvmInternalName("kettle/sample/ExtKt"),
    )

    private fun mapMethods(isVar: Boolean): List<Scala3DefDef> {
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = accessors(isVar))
        val result = KModule([file]).mapped()
        result.diagnostics.shouldBeEmpty()
        return result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
    }

    @Test
    fun `a var extension property maps to a getter and a value_= setter, both carrying the method-owned type parameter`() {
        val methods = mapMethods(isVar = true)

        methods shouldHaveSize 2
        val getter = methods.single { it.name == NES("value") }
        val setter = methods.single { it.name == NES("value_=") }
        for (method in methods) {
            method.isExtension shouldEqual true
            method.receiverParam?.name shouldEqual NES("self")
            method.typeParams.map { it.name } shouldEqual listOf(NES("T"))
        }
        getter.params.shouldBeEmpty()
        getter.hasParamClause shouldEqual false
        setter.params.map { it.name } shouldEqual listOf(NES("value"))
        setter.returnType.dottedName shouldEqual NES("scala.Unit")
    }

    @Test
    fun `a val extension property maps to the getter only`() {
        val methods = mapMethods(isVar = false)

        methods.map { it.name } shouldEqual listOf(NES("value"))
    }

    @Test
    fun `each accessor forwards to the real Kotlin accessor name under the facade owner`() {
        val methods = mapMethods(isVar = true)

        methods.associate { it.name.toString() to it.jvmOwnerInternalName.toString() } shouldEqual
            mapOf("value" to "kettle/sample/ExtKt", "value_=" to "kettle/sample/ExtKt")
    }

    @Test
    fun `a class-member accessor is pickled under its real JVM name while a facade accessor is not`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = accessors(isVar = true),
        )
        val result = KModule([KFileDecl(PKG, NES("Holder.kt"), classes = [holder])]).mapped()
        result.diagnostics.shouldBeEmpty()
        val classMethods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods

        classMethods.associate { it.name.toString() to it.targetName?.toString() } shouldEqual
            mapOf("value" to "getValue", "value_=" to "setValue")
        mapMethods(isVar = true).map { it.targetName }.distinct() shouldEqual listOf(null)
    }
}
