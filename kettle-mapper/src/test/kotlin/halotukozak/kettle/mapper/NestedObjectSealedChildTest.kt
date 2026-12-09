package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.dataobj")

/**
 * Mapper-level proof that nested `object`s (sealed-hierarchy children and plain ones alike) and nested
 * `enum class`es are hosted in the outer class's companion object, with no refusal.
 *
 * This proves the mapper's own behavior only; the plugin-derive fixtures prove the resulting TASTY shape
 * and real-JVM execution.
 */
class NestedObjectSealedChildTest {
    private fun sealedBody2(memIsData: Boolean = false): KClassDecl {
        val mem = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mem"),
            shape = KObject(isData = memIsData),
            superClass = KTypeRef(PKG, NES("Body2")),
        )
        val str = KClassDecl(
            packageName = PKG,
            simpleName = NES("Str"),
            shape = KObject(isData = memIsData),
            superClass = KTypeRef(PKG, NES("Body2")),
        )
        return KClassDecl(
            packageName = PKG,
            simpleName = NES("Body2"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Mem")), isObject = true, isTopLevel = false),
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Str")), isObject = true, isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [mem, str],
        )
    }

    @Test
    fun `a nested object sealed child is routed into the parent's companion with a bare name and owner-qualified JVM facade`() {
        val result = fileWith(PKG, sealedBody2(memIsData = false)).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val mem = objectDef.nestedClasses.single { it.simpleName == NES("Mem") }
        mem.simpleName.toString() shouldNotContain "."
        mem.classParent?.simpleName shouldEqual NES("Body2")
        objectDef.instanceOwner("Mem") shouldEqual JvmInternalName("kettle/dataobj/Body2\$Mem")
        objectDef.instanceOwner("Str") shouldEqual JvmInternalName("kettle/dataobj/Body2\$Str")
    }

    @Test
    fun `a nested data object sealed child is routed identically to a plain nested object sealed child`() {
        val result = fileWith(PKG, sealedBody2(memIsData = true)).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val mem = objectDef.nestedClasses.single { it.simpleName == NES("Mem") }
        objectDef.instanceOwner("Mem") shouldEqual JvmInternalName("kettle/dataobj/Body2\$Mem")
        mem.classParent?.simpleName shouldEqual NES("Body2")
    }

    @Test
    fun `the sealed parent's Child annotations are owner-qualified TERM arguments with bare names`() {
        val result = fileWith(PKG, sealedBody2()).mapped()
        result.diagnostics.shouldBeEmpty()

        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isSealed.shouldBeTrue()
        classDef.annotations shouldHaveSize 2
        classDef.annotations.forAll { annotation ->
            val argument = annotation.argument.shouldBeInstanceOf<TermOwnerArg>()
            (argument.name == NES("Mem") || argument.name == NES("Str")).shouldBeTrue()
            argument.name.toString() shouldNotContain "."
        }
    }

    @Test
    fun `no SEALED_HIERARCHY_NOT_EMITTABLE diagnostic is produced for the sealed-child module`() {
        val result = fileWith(PKG, sealedBody2()).mapped()
        result.unsupported
            .filter { it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE }
            .shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isSealed.shouldBeTrue()
    }

    @Test
    fun `a nested object inside a NON-sealed class is hosted in the outer's companion`() {
        val inner = KClassDecl(packageName = PKG, simpleName = NES("Inner"), shape = KObject())
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(PKG, outer).mapped()

        result.diagnostics.shouldBeEmpty()
        val companion = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        companion.instanceOwner("Inner") shouldEqual JvmInternalName("kettle/dataobj/Outer\$Inner")
    }

    @Test
    fun `a nested object inside a sealed class that is NOT in sealedSubclasses is hosted next to the declared child`() {
        val mem = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mem"),
            shape = KObject(),
            superClass = KTypeRef(PKG, NES("Body2")),
        )
        val extra = KClassDecl(packageName = PKG, simpleName = NES("Extra"), shape = KObject())
        val body2 = KClassDecl(
            packageName = PKG,
            simpleName = NES("Body2"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Mem")), isObject = true, isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [mem, extra],
        )

        val result = fileWith(PKG, body2).mapped()

        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.annotations shouldHaveSize 1
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .map { it.simpleName } shouldContainExactlyInAnyOrder [NES("Mem"), NES("Extra")]
    }

    @Test
    fun `a nested enum class is hosted as an enum root and its companion inside the outer's companion`() {
        val suit = KClassDecl(
            packageName = PKG,
            simpleName = NES("Suit"),
            shape = KEnumClass(entries = [KEnumEntry(NES("HEARTS")), KEnumEntry(NES("SPADES"))]),
        )
        val card = KClassDecl(
            packageName = PKG,
            simpleName = NES("Card"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [suit],
        )

        val result = fileWith(PKG, card).mapped()

        result.diagnostics.shouldBeEmpty()
        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val root = objectDef.nestedClasses.single { it.simpleName == NES("Suit") }
        root.isEnum.shouldBeTrue()
        root.owner shouldEqual Scala3TypeRef(PKG, NES("Card"))
        root.annotations shouldHaveSize 2
        val companion = objectDef.nestedObjects.single { it.simpleName == NES("Suit") }
        companion.enumCases.map { it.name } shouldEqual [NES("HEARTS"), NES("SPADES")]
        companion.enumCases.forAll { it.enumType.dottedName shouldEqual NES("kettle.dataobj.Card.Suit") }
    }

    @Test
    fun `a nested enum class with constructor parameters keeps them on the hosted enum root`() {
        val level = KClassDecl(
            packageName = PKG,
            simpleName = NES("Level"),
            shape = KEnumClass(entries = [KEnumEntry(NES("LOW"))]),
            primaryConstructorParams = [KValueParam(NES("weight"), KTypeRef.INT)],
        )
        val card = KClassDecl(
            packageName = PKG,
            simpleName = NES("Card"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [level],
        )

        val result = fileWith(PKG, card).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Level") }
            .ctorParams
            .map { it.name } shouldEqual [NES("weight")]
    }

    @Test
    fun `an internal nested object is skipped silently, not hosted and not refused`() {
        val hidden = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KObject(),
            visibility = KVisibility.INTERNAL,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [hidden],
        )

        val result = fileWith(PKG, outer).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            ?.nestedObjects
            .orEmpty()
            .shouldBeEmpty()
    }

    @Test
    fun `a nested sealed-child object never carries apply, unapply, copy, or componentN`() {
        val result = fileWith(PKG, sealedBody2(memIsData = true)).mapped()
        result.diagnostics.shouldBeEmpty()

        val mem = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Mem") }
        val names = mem.methods.map { it.name }
        names
            .filter {
                it == NES("apply") || it == NES("unapply") || it == NES("copy") || it.startsWith("_")
            }.shouldBeEmpty()
    }
}

private fun Scala3ObjectDef.instanceOwner(name: String): JvmInternalName? =
    values.single { it.name == NES(name) }.jvmOwnerInternalName
