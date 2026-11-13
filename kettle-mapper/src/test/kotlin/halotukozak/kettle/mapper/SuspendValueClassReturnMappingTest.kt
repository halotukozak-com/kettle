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
import halotukozak.kettle.model.testing.shouldHaveConstruct
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val METERS_REF =
    KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
private val USER_ID_REF =
    KTypeRef(PKG, NES("UserId"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
private val BOXED_METERS = Scala3TypeRef(PKG, NES("Meters"))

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
        method.returnType shouldBe BOXED_METERS
        method.suspendClause
            .shouldNotBeNull()
            .param.type shouldBe Scala3TypeRef.continuation(BOXED_METERS)
        method.valueClassMangledHost shouldBe false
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
        method.returnType shouldBe BOXED_METERS
        method.valueClassMangledHost shouldBe true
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
        method.params.single().type shouldBe Scala3TypeRef.DOUBLE
        method.returnType shouldBe BOXED_METERS
        method.valueClassMangledHost shouldBe true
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
        method.returnType shouldBe BOXED_METERS
    }

    // KNOWN-GAP: Suspend returning reference-underlying value class refused; flips when Kettle represents a suspend return of a reference-underlying value class
    @Test
    fun `a suspend function returning a reference-underlying value class stays refused`() {
        val user = KFunctionDecl(NES("userOf"), USER_ID_REF, isSuspend = true)
        val result = mapModule(KModule([KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [user])]))

        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING
        result.units
            .flatMap {
                it.unit.objectDef
                    ?.methods
                    .orEmpty()
            }.shouldBeEmpty()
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
        method.returnType shouldBe BOXED_METERS
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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
        methods.forAll { it.returnType shouldBe BOXED_METERS }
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
            .returnType shouldBe Scala3TypeRef.DOUBLE
    }
}
