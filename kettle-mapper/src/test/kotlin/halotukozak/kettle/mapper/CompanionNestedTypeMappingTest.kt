package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * A class or enum declared in a Kotlin companion is the real class `Widget$Companion$Row`. It is hosted on the
 * Scala companion object under the flat-encoding name `Companion$Row`, and the bare `Row` is a type alias onto it.
 */
class CompanionNestedTypeMappingTest {
    private fun companionOf(vararg nested: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Companion"),
        shape = KObject(isCompanion = true),
        nested = nested.toList(),
    )

    private fun widgetWith(companion: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Widget"),
        shape = KPlainClass(),
        nested = [companion],
    )

    @Test
    fun `a class nested in a companion keeps its real JVM name and gains a bare type alias`() {
        val row = KClassDecl(packageName = PKG, simpleName = NES("Row"), shape = KPlainClass())

        val result = fileWith(PKG, widgetWith(companionOf(row))).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val hosted = objectDef.nestedClasses.single { it.simpleName == NES("Companion\$Row") }
        JvmErasure.internalNameOf(Scala3TypeRef(null, hosted.simpleName, owner = hosted.owner)) shouldEqual
            JvmInternalName("kettle/sample/Widget\$Companion\$Row")
        val alias = objectDef.typeAliases.single { it.name == NES("Row") }
        alias.target shouldBe Scala3TypeRef(null, NES("Companion\$Row"), owner = hosted.owner)
    }

    @Test
    fun `an enum nested in a companion gets an alias and a bare-named facade over the real enum class`() {
        val kind = KClassDecl(
            packageName = PKG,
            simpleName = NES("Kind"),
            shape = KEnumClass(entries = [KEnumEntry(NES("A")), KEnumEntry(NES("B"))]),
        )

        val result = fileWith(PKG, widgetWith(companionOf(kind))).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.typeAliases.map { it.name } shouldContain NES("Kind")
        val facade = objectDef.nestedObjects.single { it.simpleName == NES("Kind") }
        facade.jvmFacadeInternalName shouldEqual JvmInternalName("kettle/sample/Widget\$Companion\$Kind")
        facade.values.map { it.name } shouldBe listOf(NES("A"), NES("B"))
        facade.methods.map { it.name } shouldBe listOf(NES("values"), NES("valueOf"))
    }

    @Test
    fun `control - a class nested in a plain object keeps its bare name and gets no alias`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KObject(),
            nested = [KClassDecl(packageName = PKG, simpleName = NES("Row"), shape = KPlainClass())],
        )

        val result = fileWith(PKG, holder).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses.map { it.simpleName } shouldBe listOf(NES("Row"))
        objectDef.typeAliases.shouldBeEmpty()
    }

    @Test
    fun `a nested class with a non-identifier name is refused and not hosted`() {
        val weird = KClassDecl(packageName = PKG, simpleName = NES("Weird name"), shape = KPlainClass())
        val outer = KClassDecl(packageName = PKG, simpleName = NES("Outer"), shape = KPlainClass(), nested = [weird])

        val result = fileWith(PKG, outer).mapped()

        result.units
            .single()
            .unit.objectDef
            ?.nestedClasses
            .orEmpty()
            .shouldBeEmpty()
        val refusal = result.unsupported.single()
        refusal.construct shouldBe UnsupportedConstruct.NESTED_TYPE_REFERENCE
        refusal.declarationName shouldBe NES("kettle.sample.Outer.Weird name")
        refusal.reason.toString() shouldContain "not a plain identifier"
    }

    @Test
    fun `control - a nested class with an identifier name is still hosted`() {
        val inner = KClassDecl(packageName = PKG, simpleName = NES("Inner"), shape = KPlainClass())
        val outer = KClassDecl(packageName = PKG, simpleName = NES("Outer"), shape = KPlainClass(), nested = [inner])

        val result = fileWith(PKG, outer).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .map { it.simpleName } shouldBe
            listOf(NES("Inner"))
    }
}
