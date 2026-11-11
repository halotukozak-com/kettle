package dev.kettle.mapper

import dev.kettle.mapper.support.mapAlias
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.testing.shouldBeLocatedAt
import dev.kettle.model.testing.shouldHaveConstruct
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * `KotlinToScala3Mapper.mapTypeAlias` — a public top-level `typealias` becomes a
 * `Scala3TypeAlias` member of the file's `<Base>$package` module; a generic alias and an alias with an
 * unrepresentable target are refused with a located, categorized diagnostic that PROPAGATES the underlying
 * `Scala3TypeMapping` reason rather than re-wording it.
 *
 * All fixtures are hand-built `KModule` values (the [KotlinToScala3MapperTest] idiom).
 *
 * ### Deviation note — the "nested type reference" case
 *
 * An ORDINARY dotted nested reference (`Outer.Inner`) is representable via `ownerQualified`, so the
 * propagation path only refuses a nested reference with a NON-identifier path segment
 * (`UnsupportedConstruct.NESTED_TYPE_REFERENCE`). That is what this test asserts — the propagation
 * mechanism is exercised on a target that path still rejects.
 */
class TypeAliasMappingTest {
    private val loc = KSourceLocation(NES("Tops.kt"), 7)

    @Test
    fun `a monomorphic alias becomes a Scala3TypeAlias in the package module`() {
        val result = mapAlias(
            KTypeAliasDecl(
                NES("Name"),
                KTypeRef(NES("kettle.sample"), NES("Box")),
                location = loc,
            ),
        )
        result.unsupported.shouldBeEmpty()
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        objectDef.simpleName shouldBe NES($$"Tops$package")
        objectDef.isSynthetic.shouldBeTrue()
        val alias = objectDef.typeAliases.single()
        alias.name shouldBe NES("Name")
        alias.target.dottedName shouldBe NES("kettle.sample.Box")
    }

    @Test
    fun `a file with only a typealias still produces its package unit`() {
        val result = mapAlias(
            KTypeAliasDecl(
                NES("Only"),
                KTypeRef(NES("kettle.sample"), NES("Box")),
                location = loc,
            ),
        )
        result.units shouldHaveSize 1
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        objectDef.methods.shouldBeEmpty()
        objectDef.values.shouldBeEmpty()
        objectDef.typeAliases.map { it.name } shouldBe listOf(NES("Only"))
    }

    @Test
    fun `a generic alias is refused with a located TYPE_ALIAS diagnostic and produces no alias`() {
        val result = mapAlias(
            KTypeAliasDecl(
                NES("Pair2"),
                KTypeRef(
                    NES("kotlin.collections"),
                    NES("List"),
                    typeArguments = [KTypeRef.typeParameter(NES("T"))],
                ),
                typeParameterNames = ["T"],
                location = loc,
            ),
        )
        result.units.shouldBeEmpty()
        val refusal = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.TYPE_ALIAS
        refusal.declarationKind shouldBe NES("type alias")
        refusal.declarationName shouldBe NES("kettle.sample.Pair2")
        refusal shouldBeLocatedAt loc
        refusal.reason.toString() shouldContain "type lambda"
    }

    @Test
    fun `an alias to a value-class target propagates the value-class reason, not a generic one`() {
        // A single-level value class (like UserId) is representable now -- see ValueClassMappingTest's own
        // class-derivation fixtures -- so this exercises the propagation mechanism against a value-class
        // shape that stays refused: one declaring its own type parameter.
        val target = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val result = mapAlias(KTypeAliasDecl(NES("Id"), target, location = loc))
        result.units.shouldBeEmpty()
        val refusal = result.unsupported.single()
        refusal.construct shouldBe Scala3TypeMapping.unrepresentableConstruct(target)
        refusal shouldHaveConstruct UnsupportedConstruct.VALUE_CLASS
        refusal.reason.toString() shouldBe Scala3TypeMapping.unrepresentableReason(target)
        refusal shouldBeLocatedAt loc
    }

    @Test
    fun `an alias to a nested reference with a non-identifier segment is refused through the same propagation path`() {
        val target = KTypeRef(NES("kettle.sample"), NES("Outer.1Inner"))
        val result = mapAlias(KTypeAliasDecl(NES("Bad"), target, location = loc))
        result.units.shouldBeEmpty()
        val refusal = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.NESTED_TYPE_REFERENCE
        refusal.reason.toString() shouldBe Scala3TypeMapping.unrepresentableReason(target)
    }

    @Test
    fun `a function-type alias target maps successfully with no refusal`() {
        val target = KTypeRef(
            NES("kotlin"),
            NES("Function1"),
            typeArguments = [KTypeRef.INT, KTypeRef.STRING],
        )
        val result = mapAlias(KTypeAliasDecl(NES("Handler"), target, location = loc))
        result.unsupported.shouldBeEmpty()
        val alias = result.units
            .single()
            .unit.objectDef!!
            .typeAliases
            .single()
        alias.name shouldBe NES("Handler")
        alias.target.packageName shouldBe NES("kotlin.jvm.functions")
        alias.target.simpleName shouldBe NES("Function1")
    }

    @Test
    fun `a file whose only alias is refused produces no unit at all`() {
        val result = mapAlias(
            KTypeAliasDecl(
                NES("G"),
                KTypeRef(NES("kotlin.collections"), NES("List")),
                typeParameterNames = ["T"],
                location = loc,
            ),
        )
        withClue("nothing empty should be emitted") {
            result.units.shouldBeEmpty()
        }
        result.unsupported shouldHaveSize 1
    }
}
