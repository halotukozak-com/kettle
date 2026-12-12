package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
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

    private fun sibling(
        name: String,
        parent: String,
        visibility: KVisibility = KVisibility.PUBLIC
    ) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superClass = KTypeRef(PKG, NES(parent)),
        visibility = visibility,
    )

    private fun sealedSibling(
        name: String,
        owner: String,
        parent: String?,
        vararg children: KClassDecl
    ) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(
            isSealed = true,
            sealedSubclasses = children.map {
                KSealedSubclass(KTypeRef(PKG, NES("$owner.${it.simpleName}")), isTopLevel = false)
            },
        ),
        superClass = parent?.let { KTypeRef(PKG, NES(it)) },
        isAbstract = true,
    )

    private fun owner(vararg members: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Accumulate"),
        shape = KPlainClass(),
        superClass = KTypeRef.ANY,
        nested = members.toList(),
    )

    private fun Scala3ClassDef.childNames() = annotations.map {
        it.argument
            .shouldBeInstanceOf<TypeArg>()
            .type.simpleName
            .toString()
    }

    private fun nestedOf(result: MappedModule, name: String): Scala3ClassDef = result.units
        .single()
        .unit.objectDef
        .shouldNotBeNull()
        .nestedClasses
        .single { it.simpleName == NES(name) }

    @Test
    fun `a hosted sealed class with sibling children is sealed whatever the declaration order`() {
        val error = sibling("Error", "Value")
        val ok = sibling("Ok", "Value")
        val value = sealedSibling("Value", "Accumulate", null, error, ok)
        for (members in listOf(arrayOf(value, error, ok), arrayOf(error, ok, value), arrayOf(error, value, ok))) {
            val result = fileWith(PKG, owner(*members)).mapped()
            result.diagnostics.shouldBeEmpty()
            val valueDef = nestedOf(result, "Value")
            valueDef.isSealed.shouldBeTrue()
            valueDef.childNames() shouldContainExactly listOf("Error", "Ok")
            valueDef.annotations.forAll { annotation ->
                val ownerRef = annotation.argument
                    .shouldBeInstanceOf<TypeArg>()
                    .type.owner
                    .shouldNotBeNull()
                ownerRef.simpleName shouldEqual NES("Accumulate")
            }
        }
    }

    @Test
    fun `a hosted sealed node that is a child of a sealed parent is sealed and the parent lists the node`() {
        val iso = sibling("Iso", "WithFoci")
        val lens = sibling("Lens", "WithFoci")
        val copy = sibling("Copy", "Target")
        val withFoci = sealedSibling("WithFoci", "Target", "Target", iso, lens)
        val target = KClassDecl(
            packageName = PKG,
            simpleName = NES("Target"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = listOf("Copy", "WithFoci").map {
                    KSealedSubclass(KTypeRef(PKG, NES("Target.$it")), isTopLevel = false)
                },
            ),
            isAbstract = true,
            nested = [withFoci, iso, copy, lens],
        )
        val result = fileWith(PKG, target).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        val rootDef = unit.classDef.shouldNotBeNull()
        rootDef.isSealed.shouldBeTrue()
        rootDef.childNames() shouldContainExactly listOf("Copy", "WithFoci")
        val nodeDef = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("WithFoci") }
        nodeDef.isSealed.shouldBeTrue()
        nodeDef.childNames() shouldContainExactly listOf("Iso", "Lens")
    }

    @Test
    fun `a hosted sealed class with a private sibling child stays open with one refusal`() {
        val ok = sibling("Ok", "Value")
        val hidden = sibling("Hidden", "Value", KVisibility.PRIVATE)
        val value = sealedSibling("Value", "Accumulate", null, ok, hidden)
        val result = fileWith(PKG, owner(value, ok, hidden)).mapped()

        val valueDef = nestedOf(result, "Value")
        valueDef.isSealed.shouldBeFalse()
        valueDef.annotations.shouldBeEmpty()
        result.diagnostics.filter { it.contains("sealed") } shouldHaveSize 1
    }

    @Test
    fun `a hosted sealed class with a sibling child that does not map stays open with one refusal`() {
        val unmappableBound = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val bad = sibling("Error", "Value")
            .copy(typeParameters = [KTypeParam(NES("A"), upperBounds = [unmappableBound])])
        val ok = sibling("Ok", "Value")
        val value = sealedSibling("Value", "Accumulate", null, bad, ok)
        val result = fileWith(PKG, owner(bad, value, ok)).mapped()

        val valueDef = nestedOf(result, "Value")
        valueDef.isSealed.shouldBeFalse()
        valueDef.annotations.shouldBeEmpty()
        result.diagnostics.filter { it.contains("sealed") } shouldHaveSize 1
    }

    @Test
    fun `a hosted sealed class with a sibling object child is sealed whatever the declaration order`() {
        val ok = sibling("Ok", "Value")
        val empty = KClassDecl(
            packageName = PKG,
            simpleName = NES("Empty"),
            shape = KObject(),
            superClass = KTypeRef(PKG, NES("Value")),
        )
        val value = KClassDecl(
            packageName = PKG,
            simpleName = NES("Value"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Accumulate.Empty")), isObject = true, isTopLevel = false),
                    KSealedSubclass(KTypeRef(PKG, NES("Accumulate.Ok")), isTopLevel = false),
                ],
            ),
            isAbstract = true,
        )
        for (members in listOf(arrayOf(value, empty, ok), arrayOf(empty, ok, value))) {
            val result = fileWith(PKG, owner(*members)).mapped()
            result.diagnostics.shouldBeEmpty()
            val valueDef = nestedOf(result, "Value")
            valueDef.isSealed.shouldBeTrue()
            valueDef.annotations shouldHaveSize 2
        }
    }

    @Test
    fun `a top-level sealed class whose child is nested in an unrelated class is sealed whatever the class order`() {
        val circle = KClassDecl(
            packageName = PKG,
            simpleName = NES("Circle"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, NES("Shape")),
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [circle],
        )
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Holder.Circle")), isTopLevel = false)],
            ),
            isAbstract = true,
        )
        for (classes in listOf(arrayOf(shape, holder), arrayOf(holder, shape))) {
            val result = fileWith(PKG, *classes).mapped()
            result.diagnostics.shouldBeEmpty()
            val shapeDef = result.units
                .mapNotNull { it.unit.classDef }
                .single { it.simpleName == NES("Shape") }
            shapeDef.isSealed.shouldBeTrue()
            shapeDef.annotations shouldHaveSize 1
            val childRef = shapeDef.annotations
                .single()
                .argument
                .shouldBeInstanceOf<TypeArg>()
                .type
            childRef.simpleName shouldEqual NES("Circle")
            childRef.owner.shouldNotBeNull().simpleName shouldEqual NES("Holder")
        }
    }
}
