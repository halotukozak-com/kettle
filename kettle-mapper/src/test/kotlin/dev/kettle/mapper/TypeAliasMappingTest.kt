package dev.kettle.mapper

import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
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

    private fun mapAlias(vararg aliases: KTypeAliasDecl) = KModule(
        files = [
            KFileDecl(
                packageName = NES("kettle.sample"),
                fileName = NES("Tops.kt"),
                topLevelTypeAliases = aliases.toList(),
            ),
        ],
    ).mapped()

    @Test
    fun `a monomorphic alias becomes a Scala3TypeAlias in the package module`() {
        val result =
            mapAlias(
                KTypeAliasDecl(
                    NES("Name"),
                    KTypeRef(NES("kettle.sample"), NES("Box")),
                    location = loc,
                ),
            )
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertEquals(NES($$"Tops$package"), objectDef.simpleName)
        assertTrue(objectDef.isSynthetic)
        val alias = objectDef.typeAliases.single()
        assertEquals(NES("Name"), alias.name)
        assertEquals(NES("kettle.sample.Box"), alias.target.dottedName)
    }

    @Test
    fun `a file with only a typealias still produces its package unit`() {
        val result =
            mapAlias(
                KTypeAliasDecl(
                    NES("Only"),
                    KTypeRef(NES("kettle.sample"), NES("Box")),
                    location = loc,
                ),
            )
        assertEquals(1, result.units.size)
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.methods.isEmpty())
        assertTrue(objectDef.values.isEmpty())
        assertEquals(listOf(NES("Only")), objectDef.typeAliases.map { it.name })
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
        assertTrue(result.units.isEmpty())
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.TYPE_ALIAS, refusal.construct)
        assertEquals(NES("type alias"), refusal.declarationKind)
        assertEquals(NES("kettle.sample.Pair2"), refusal.declarationName)
        assertEquals(loc, refusal.location)
        assertTrue(refusal.reason.contains("type lambda"), "reason: ${refusal.reason}")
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
        assertTrue(result.units.isEmpty())
        val refusal = result.unsupported.single()
        assertEquals(Scala3TypeMapping.unrepresentableConstruct(target), refusal.construct)
        assertEquals(UnsupportedConstruct.VALUE_CLASS, refusal.construct)
        assertEquals(Scala3TypeMapping.unrepresentableReason(target), refusal.reason.toString())
        assertEquals(loc, refusal.location)
    }

    @Test
    fun `an alias to a nested reference with a non-identifier segment is refused through the same propagation path`() {
        val target = KTypeRef(NES("kettle.sample"), NES("Outer.1Inner"))
        val result = mapAlias(KTypeAliasDecl(NES("Bad"), target, location = loc))
        assertTrue(result.units.isEmpty())
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.NESTED_TYPE_REFERENCE, refusal.construct)
        assertEquals(Scala3TypeMapping.unrepresentableReason(target), refusal.reason.toString())
    }

    @Test
    fun `a function-type alias target maps successfully with no refusal`() {
        val target = KTypeRef(
            NES("kotlin"),
            NES("Function1"),
            typeArguments = [KTypeRef.INT, KTypeRef.STRING],
        )
        val result = mapAlias(KTypeAliasDecl(NES("Handler"), target, location = loc))
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")
        val alias = result.units
            .single()
            .unit.objectDef!!
            .typeAliases
            .single()
        assertEquals(NES("Handler"), alias.name)
        assertEquals(NES("kotlin.jvm.functions"), alias.target.packageName)
        assertEquals(NES("Function1"), alias.target.simpleName)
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
        assertTrue(result.units.isEmpty(), "nothing empty should be emitted")
        assertEquals(1, result.unsupported.size)
    }
}
