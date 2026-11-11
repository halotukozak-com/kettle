package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.mapper.Scala3TypeMapping.unrepresentableReason
import dev.kettle.mapper.support.mapAlias
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAbbreviation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * The bridge connecting 71-04's front-end fact (`KTypeRef.abbreviation`, `KTypeAliasDecl.expandsToPlatformClass`)
 * to 71-03's emitter capability (`Scala3TypeAlias.typeParams`, `Scala3TypeRef.aliasExpansion`/`aliasModule`):
 * a use site written through a jar-local platform-class alias maps to the ALIAS name, carrying its expansion
 * alongside, and a generic alias declaration is emitted iff its target expands to a platform class.
 */
class PlatformTypeAliasMappingTest {
    private val loc = KSourceLocation(NES("Tops.kt"), 7)
    private val typeParamT = KTypeRef.typeParameter(NES("T"))

    @Test
    fun `a use site written through a platform-class alias maps to the alias name, carrying its expansion`() {
        val ref = KTypeRef(
            NES("java.util.concurrent.atomic"),
            NES("AtomicReference"),
            typeArguments = [typeParamT],
            abbreviation = KTypeAbbreviation(
                NES("kettle.aliasfix"),
                NES("AtomicRef"),
                [typeParamT],
                NES("AtomicsJvm"),
            ),
        )
        val mapped = ref.toScala3()
        val expected = Scala3TypeRef(
            NES("kettle.aliasfix"),
            NES("AtomicRef"),
            typeArguments = [Scala3TypeRef.typeParam(NES("T"))],
            aliasExpansion = Scala3TypeRef(
                NES("java.util.concurrent.atomic"),
                NES("AtomicReference"),
                typeArguments = [Scala3TypeRef.typeParam(NES("T"))],
            ),
            aliasModule = $$"AtomicsJvm$package",
        )
        mapped shouldBe expected
    }

    @Test
    fun `the same reference without an abbreviation maps to exactly the expansion, with no alias fields`() {
        val ref = KTypeRef(
            NES("java.util.concurrent.atomic"),
            NES("AtomicReference"),
            typeArguments = [typeParamT],
        )
        val mapped = ref.toScala3()
        val expected = Scala3TypeRef(
            NES("java.util.concurrent.atomic"),
            NES("AtomicReference"),
            typeArguments = [Scala3TypeRef.typeParam(NES("T"))],
        )
        mapped shouldBe expected
        mapped.aliasExpansion.shouldBeNull()
        mapped.aliasModule.shouldBeNull()
    }

    @Test
    fun `a generic alias whose target expands to a platform class is emitted with its type params`() {
        val target = KTypeRef(
            NES("java.util.concurrent.atomic"),
            NES("AtomicReference"),
            typeArguments = [typeParamT],
        )
        val result = mapAlias(
            KTypeAliasDecl(
                NES("AtomicRef"),
                target,
                typeParameterNames = ["T"],
                location = loc,
                expandsToPlatformClass = true,
            ),
        )
        result.unsupported.shouldBeEmpty()
        val objectDef = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
        objectDef.simpleName shouldBe NES($$"Tops$package")
        val alias = objectDef.typeAliases.single()
        alias.name shouldBe NES("AtomicRef")
        alias.typeParams shouldBe listOf("T")
        alias.target.dottedName shouldBe NES("java.util.concurrent.atomic.AtomicReference")
    }

    @Test
    fun `a generic alias whose target does not expand to a platform class is still refused`() {
        val result = mapAlias(
            KTypeAliasDecl(
                NES("Pair2"),
                KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [typeParamT]),
                typeParameterNames = ["T"],
                location = loc,
                expandsToPlatformClass = false,
            ),
        )
        result.units.shouldBeEmpty()
        val refusal = result.unsupported.single()
        refusal.construct shouldBe UnsupportedConstruct.TYPE_ALIAS
        refusal.reason.toString() shouldContain "type lambda"
    }

    @Test
    fun `an abbreviation whose own type argument is unrepresentable is refused, never a crash`() {
        val unrepresentableValueClassArg = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [typeParamT],
            valueClassUnderlying = typeParamT,
        )
        val ref = KTypeRef(
            NES("java.util.concurrent.atomic"),
            NES("AtomicReference"),
            typeArguments = [typeParamT],
            abbreviation = KTypeAbbreviation(
                NES("kettle.aliasfix"),
                NES("AtomicRef"),
                [unrepresentableValueClassArg],
                NES("AtomicsJvm"),
            ),
        )
        unrepresentableReason(ref).shouldNotBeNull()
    }
}
