package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3CapturedSuperclassInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

class CapturedSuperclassMappingTest {
    private val pkg = NES("kettle.sample")

    private fun captured() = KFunctionDecl(
        NES("bind"),
        KTypeRef.UNIT,
        typeParameters = [KTypeParam(NES("T"), isReified = true)],
        valueParameters = [KValueParam(NES("value"), KTypeRef.STRING)],
        hostHoldsReifiedMarker = true,
        reifiedMarkersAreSimple = true,
        reifiedKTypeParameterNames = [NES("T")],
        reifiedCapturedSuperclasses = mapOf(NES("T") to NES("kettle/sample/Reference")),
    )

    private fun methods(vararg functions: KFunctionDecl): List<Scala3DefDef> =
        KModule([KFileDecl(pkg, NES("Dsl.kt"), topLevelFunctions = functions.toList())])
            .mapped()
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods

    @Test
    fun `a captured function is a flat method taking the object and an inline twin under the Kotlin name`() {
        val mapped = methods(captured())
        val flat = mapped.single { it.synthesis == null }
        val twin = mapped.single { it.synthesis != null }

        twin.name.toString() shouldEqual "bind"
        flat.name.toString().startsWith("bind\$captured\$") shouldEqual true
        flat.jvmMethodName.shouldNotBeNull().toString() shouldEqual "bind"
        flat.reifiedCapturedSuperclasses
            .getValue(NES("T"))
            .simpleName
            .toString() shouldEqual "Reference"
        flat.reifiedTagParams
            .single()
            .type.simpleName
            .toString() shouldEqual "Reference"

        val synthesis = twin.synthesis as Scala3CapturedSuperclassInline
        synthesis.flatName shouldEqual flat.name
        twin.reifiedCapturedSuperclasses shouldEqual emptyMap()
        twin.reifiedTagParams.shouldBeEmpty()
        twin.isInlineTwin shouldEqual true
    }

    @Test
    fun `a suspend captured function keeps its continuation clause on both methods`() {
        val mapped = methods(captured().copy(isSuspend = true))
        val flat = mapped.single { it.synthesis == null }
        val twin = mapped.single { it.synthesis != null }

        flat.suspendClause.shouldNotBeNull()
        twin.suspendClause shouldEqual flat.suspendClause
        flat.reifiedTagParams.size shouldEqual 1
        twin.reifiedTagParams.shouldBeEmpty()
    }

    @Test
    fun `a function capturing two reified types takes one object for each, in declaration order`() {
        val pair = captured().copy(
            name = NES("pair"),
            typeParameters = [KTypeParam(NES("A"), isReified = true), KTypeParam(NES("B"), isReified = true)],
            reifiedKTypeParameterNames = [NES("A"), NES("B")],
            reifiedCapturedSuperclasses = mapOf(
                NES("A") to NES("kettle/sample/Reference"),
                NES("B") to NES("kettle/sample/Other"),
            ),
        )
        val mapped = methods(pair)
        val flat = mapped.single { it.synthesis == null }
        val twin = mapped.single { it.synthesis != null }

        flat.reifiedTagParams.map { it.type.simpleName.toString() } shouldEqual listOf("Reference", "Other")
        (twin.synthesis as Scala3CapturedSuperclassInline).evidence.map {
            it.simpleName.toString() + it.typeArguments.single().simpleName
        } shouldEqual listOf("ReferenceA", "OtherB")
        twin.reifiedTagParams.shouldBeEmpty()
    }

    @Test
    fun `overloads that differ in their parameters get different flat names`() {
        val byInt = captured().copy(valueParameters = [KValueParam(NES("n"), KTypeRef.INT)])
        val flats = methods(captured(), byInt)
            .filter { it.synthesis == null }
            .map { it.name }

        flats.distinct().size shouldEqual 2
    }

    private fun classMethods(function: KFunctionDecl, shape: KClassShape = KPlainClass()): List<Scala3DefDef> = KModule(
        [KFileDecl(pkg, NES("Dsl.kt"), classes = [KClassDecl(pkg, NES("Host"), shape, functions = [function])])],
    ).mapped()
        .units
        .single()
        .unit.classDef
        .shouldNotBeNull()
        .methods

    @Test
    fun `a captured member of a class is a flat method taking the object and an inline twin`() {
        val mapped = classMethods(captured())
        val flat = mapped.single { it.synthesis == null }
        val twin = mapped.single { it.synthesis != null }

        flat.name.toString().startsWith("bind\$captured\$") shouldEqual true
        flat.reifiedCapturedSuperclasses.keys shouldEqual setOf(NES("T"))
        flat.reifiedClassParams shouldEqual [NES("T")]
        (twin.synthesis as Scala3CapturedSuperclassInline).flatName shouldEqual flat.name
        twin.name.toString() shouldEqual "bind"
        twin.reifiedClassParams.shouldBeEmpty()
    }

    @Test
    fun `a captured member of a class keeps a context parameter on both methods`() {
        val withContext = captured().copy(contextParameters = [KValueParam(NES("ctx"), KTypeRef.STRING)])
        val mapped = classMethods(withContext)

        mapped.size shouldEqual 2
        mapped.forEach {
            it.contextParams.map { param -> param.name.toString() } shouldEqual listOf("ctx")
            it.usingLast shouldEqual false
        }
    }

    @Test
    fun `a context parameter is kept by both methods with its clause first`() {
        val contextual = captured().copy(contextParameters = [KValueParam(NES("logger"), KTypeRef.STRING)])
        val mapped = methods(contextual)

        mapped.size shouldEqual 2
        mapped.forEach {
            it.contextParams.map { param -> param.name.toString() } shouldEqual listOf("logger")
            it.usingLast shouldEqual false
        }
    }
}
