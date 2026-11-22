package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val PKG = NES("arrow.resilience")

/**
 * A sealed class declared inside another class, whose children are declared inside the sealed class itself
 * (`CircuitBreaker.State.Closed`), is emitted sealed with one owner-qualified child per child.
 */
class HostedSealedMappingTest {
    private fun child(name: String, params: List<KValueParam> = []) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superClass = KTypeRef(PKG, NES("State")),
        primaryConstructorParams = params,
    )

    private fun state(vararg children: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("State"),
        shape = KPlainClass(
            isSealed = true,
            sealedSubclasses = children.map {
                KSealedSubclass(KTypeRef(PKG, NES("CircuitBreaker.State.${it.simpleName}")), isTopLevel = false)
            },
        ),
        isAbstract = true,
        nested = children.toList(),
    )

    private fun breaker(state: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("CircuitBreaker"),
        shape = KPlainClass(),
        superClass = KTypeRef.ANY,
        nested = [state],
    )

    @Test
    fun `a hosted sealed class with self-nested children is emitted sealed with owner-qualified children`() {
        val result = fileWith(PKG, breaker(state(child("Closed"), child("HalfOpen"), child("Open")))).mapped()
        result.diagnostics.shouldBeEmpty()

        val stateDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("State") }
        stateDef.isSealed.shouldBeTrue()
        stateDef.annotations shouldHaveSize 3
        stateDef.annotations.forAll { annotation ->
            val type = annotation.argument.shouldBeInstanceOf<TypeArg>().type
            val stateRef = type.owner.shouldNotBeNull()
            stateRef.simpleName shouldEqual NES("State")
            stateRef.owner.shouldNotBeNull().simpleName shouldEqual NES("CircuitBreaker")
        }
    }

    @Test
    fun `a hosted sealed class with a child that does not map stays open with one refusal`() {
        // A type parameter whose upper bound is a value class declaring its own type parameter is unrepresentable.
        val unmappableBound = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val bad = child("Closed").copy(typeParameters = [KTypeParam(NES("A"), upperBounds = [unmappableBound])])
        val result = fileWith(PKG, breaker(state(bad, child("Open")))).mapped()

        val stateDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("State") }
        stateDef.isSealed.shouldBeFalse()
        stateDef.annotations.shouldBeEmpty()
        result.diagnostics.filter { it.contains("sealed") } shouldHaveSize 1
        result.diagnostics.shouldExist { it.contains("State") }
    }
}
