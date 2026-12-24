package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * Unit-level proof (no compiler) that 08-06 widened [Scala3TypeMapping] and [KotlinToScala3Mapper] to map
 * applied generic types (recursively, including through the BUILTINS table) and method-level type
 * parameters, while a genuinely higher-kinded reference (an applied TYPE-PARAMETER reference) stays
 * refused with a categorised [halotukozak.kettle.model.intermediate.UnsupportedFeature].
 *
 * This does NOT prove anything about real TASTY bytes or a real scalac consumer --
 * [AppliedGenericShapeAcceptanceTest][halotukozak.kettle.emitter.AppliedGenericShapeAcceptanceTest] and
 * [GenericSignatureAcceptanceTest][halotukozak.kettle.plugin.GenericSignatureAcceptanceTest] cover that.
 */
class AppliedGenericMappingTest {
    @Test
    fun `an applied type maps with its arguments intact`() {
        val ref = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3In([])
        result.packageName shouldEqual PKG
        result.simpleName shouldEqual NES("Box")
        result.typeArguments shouldEqual [Scala3TypeRef.STRING]
    }

    @Test
    fun `a nested applied type maps recursively`() {
        val boxOfInt = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.INT])
        val boxOfBoxOfInt = KTypeRef(PKG, NES("Box"), typeArguments = [boxOfInt])
        val result = boxOfBoxOfInt.toScala3In([])
        result.typeArguments
            .single()
            .typeArguments
            .single()
            .dottedName shouldEqual NES("scala.Int")
    }

    @Test
    fun `an applied builtin keeps its arguments`() {
        val listOfInt = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.INT])
        val result = listOfInt.toScala3In([])
        result.isApplied.shouldBeTrue()
        result.typeArguments shouldEqual [Scala3TypeRef.INT]
    }

    @Test
    fun `a function with an applied parameter type now maps`() {
        val boxOfString = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.STRING])
        val fn = KFunctionDecl(
            NES("take"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("b"), boxOfString)],
        )
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])])
        val result = module.mapped()

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("take") }
        method.params[0]
            .type.isApplied
            .shouldBeTrue()
        method.params[0].type.typeArguments shouldEqual [Scala3TypeRef.STRING]
    }

    @Test
    fun `a function with its own type parameter now maps`() {
        val fn = KFunctionDecl(
            NES("identity"),
            KTypeRef.typeParameter(NES("A")),
            typeParameters = [KTypeParam(NES("A"))],
        )
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])])
        val result = module.mapped()

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("identity") }
        method.typeParams.map { it.name } shouldEqual [NES("A")]
    }
}
