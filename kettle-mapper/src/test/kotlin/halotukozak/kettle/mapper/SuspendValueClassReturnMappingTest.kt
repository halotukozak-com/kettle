package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendBoxedReturn
import halotukozak.kettle.model.testing.shouldHaveConstruct
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val METERS_REF =
    KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
private val USER_ID_REF =
    KTypeRef(PKG, NES("UserId"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
private val ACCOUNT_ID_REF =
    KTypeRef(PKG, NES("AccountId"), isValueClass = true, valueClassUnderlying = USER_ID_REF)
private val MAYBE_RAW_REF =
    KTypeRef(PKG, NES("MaybeRaw"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING.copy(isNullable = true))
private val BOXED_METERS = Scala3TypeRef(PKG, NES("Meters"))
private val BOXED_USER_ID = Scala3TypeRef(PKG, NES("UserId"))

class SuspendValueClassReturnMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a suspend function returning a value class is typed as the boxed class the continuation delivers`() {
        val fn = KFunctionDecl(NES("load"), METERS_REF, isSuspend = true)
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_METERS
        method.suspendClause
            .shouldNotBeNull()
            .param.type shouldEqual Scala3TypeRef.continuation(BOXED_METERS)
        method.valueClassMangledHost shouldEqual false
    }

    @Test
    fun `a suspend class member returning a value class resolves the mangled host`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [KFunctionDecl(NES("scaled"), METERS_REF, isSuspend = true)],
        )
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), classes = [holder])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_METERS
        method.valueClassMangledHost shouldEqual true
    }

    @Test
    fun `a suspend function taking and returning a value class erases the parameter and boxes the result`() {
        val fn = KFunctionDecl(
            NES("addMeter"),
            METERS_REF,
            valueParameters = [KValueParam(NES("m"), METERS_REF)],
            isSuspend = true,
        )
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.params.single().type shouldEqual Scala3TypeRef.DOUBLE
        method.returnType shouldEqual BOXED_METERS
        method.valueClassMangledHost shouldEqual true
    }

    @Test
    fun `a suspend function returning a nullable primitive-underlying value class is boxed`() {
        val maybe = KFunctionDecl(NES("maybe"), METERS_REF.copy(isNullable = true), isSuspend = true)
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [maybe])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_METERS
    }

    @Test
    fun `a suspend function returning a reference-underlying value class is typed as the boxed class`() {
        val user = KFunctionDecl(NES("userOf"), USER_ID_REF, isSuspend = true)
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [user])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_USER_ID
        val clause = method.suspendClause.shouldNotBeNull()
        clause.param.type shouldEqual Scala3TypeRef.continuation(BOXED_USER_ID)
        clause.boxedReturn shouldEqual SuspendBoxedReturn(Scala3TypeRef.STRING, nullableReturn = false)
    }

    @Test
    fun `the box marker carries the nullable return and the root of a nested chain, and is absent over a primitive`() {
        fun boxedReturnOf(type: KTypeRef): SuspendBoxedReturn? {
            val fn = KFunctionDecl(NES("load"), type, isSuspend = true)
            val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])]))
            return result.units
                .single()
                .unit.objectDef
                .shouldNotBeNull()
                .methods
                .single()
                .suspendClause
                .shouldNotBeNull()
                .boxedReturn
        }

        boxedReturnOf(USER_ID_REF.copy(isNullable = true)) shouldEqual
            SuspendBoxedReturn(Scala3TypeRef.STRING, nullableReturn = true)
        boxedReturnOf(ACCOUNT_ID_REF) shouldEqual SuspendBoxedReturn(Scala3TypeRef.STRING, nullableReturn = false)
        boxedReturnOf(METERS_REF).shouldBeNull()
    }

    @Test
    fun `a suspend function returning a nullable or nested or nullable-underlying reference value class is mapped`() {
        val shapes = [
            USER_ID_REF.copy(isNullable = true),
            ACCOUNT_ID_REF,
            MAYBE_RAW_REF,
            MAYBE_RAW_REF.copy(isNullable = true),
        ]
        for (shape in shapes) {
            val fn = KFunctionDecl(NES("load"), shape, isSuspend = true)
            val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])]))

            result.unsupported.shouldBeEmpty()
            result.units
                .single()
                .unit.objectDef
                .shouldNotBeNull()
                .methods
                .single()
                .returnType.simpleName shouldEqual shape.simpleName
        }
    }

    @Test
    fun `a suspend class member returning a reference-underlying value class resolves the mangled host`() {
        val registry = KClassDecl(
            packageName = PKG,
            simpleName = NES("Registry"),
            shape = KPlainClass(),
            functions = [KFunctionDecl(NES("userOf"), USER_ID_REF, isSuspend = true)],
        )
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), classes = [registry])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_USER_ID
        method.valueClassMangledHost shouldEqual true
    }

    @Test
    fun `a suspend interface member returning a value class is boxed like a top-level one`() {
        val lengthSuspend = KFunctionDecl(NES("lengthSuspend"), METERS_REF, isSuspend = true)
        val track = KClassDecl(
            packageName = PKG,
            simpleName = NES("Track"),
            shape = KInterface(),
            functions = [lengthSuspend],
        )
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), classes = [track])]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single { it.unit.classDef?.simpleName == NES("Track") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single()
        method.returnType shouldEqual BOXED_METERS
    }

    @Test
    fun `a suspend function returning a value class with a default-valued parameter is boxed and gets a reduced-arity overload`() {
        val fn = KFunctionDecl(
            NES("scaled"),
            METERS_REF,
            valueParameters = [KValueParam(NES("by"), KTypeRef.INT, hasDefault = true)],
            isSuspend = true,
        )
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])]))

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods shouldHaveSize 2
        methods.forAll { it.returnType shouldEqual BOXED_METERS }
    }

    @Test
    fun `a non-suspend function returning a value class still erases to the underlying type`() {
        val fn = KFunctionDecl(NES("mint"), METERS_REF)
        val result = mapModule(KModule([KFileDecl(PKG, NES("Mint.kt"), topLevelFunctions = [fn])]))

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
            .returnType shouldEqual Scala3TypeRef.DOUBLE
    }
}
