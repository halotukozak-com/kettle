package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class NestedInNestedMappingTest {
    private fun plain(name: String, vararg nested: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superClass = KTypeRef.ANY,
        nested = nested.toList(),
    )

    private fun obj(
        name: String,
        vararg nested: KClassDecl,
        isData: Boolean = false
    ) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KObject(isData = isData),
        nested = nested.toList(),
    )

    private fun enum(name: String) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KEnumClass(entries = [KEnumEntry(NES("X"))]),
    )

    private fun KClassDecl.companionOf(): Scala3ObjectDef = fileWith(PKG, this)
        .mapped()
        .also { it.unsupported.shouldBeEmpty() }
        .units
        .single()
        .unit.objectDef
        .shouldNotBeNull()

    @IgnorableReturnValue
    private fun Scala3ObjectDef.hostedObject(name: String): Scala3ObjectDef =
        nestedObjects.single { it.simpleName == NES(name) }

    @IgnorableReturnValue
    private fun Scala3ObjectDef.shouldHostObject(name: String) = nestedClasses
        .single { it.simpleName == NES(name) }
        .isKotlinObject
        .shouldBeTrue()

    @Test
    fun `an enum inside a static nested class is hosted as a class and companion pair`() {
        val outer = plain("Outer", plain("Mid", enum("Kind")))

        val mid = outer.companionOf().hostedObject("Mid")

        mid.nestedClasses
            .single { it.simpleName == NES("Kind") }
            .isEnum
            .shouldBeTrue()
        mid.hostedObject("Kind")
    }

    @Test
    fun `a static nested class inside a static nested class is hosted one level deeper`() {
        val outer = plain("Outer", plain("Mid", plain("Leaf")))

        val mid = outer.companionOf().hostedObject("Mid")

        mid.nestedClasses.map { it.simpleName } shouldContainExactly [NES("Leaf")]
    }

    @Test
    fun `a three-level chain mixing classes and an enum is hosted at every depth`() {
        val outer = plain("A", plain("B", plain("C", enum("E"))))

        val c = outer.companionOf().hostedObject("B").hostedObject("C")

        c.nestedClasses.map { it.simpleName } shouldContainExactly [NES("E")]
        c.hostedObject("E")
    }

    @Test
    fun `a nested class with no object, enum or nested class keeps no companion`() {
        val outer = plain("Outer", plain("Mid"))

        outer.companionOf().nestedObjects.shouldBeEmpty()
    }

    @Test
    fun `an object inside a static nested class is hosted in the nested class companion`() {
        val outer = plain("Outer", plain("Mid", obj("Deep")))

        val mid = outer.companionOf().hostedObject("Mid")

        mid.shouldHostObject("Deep")
    }

    @Test
    fun `a data object inside a static nested class is hosted in the nested class companion`() {
        val outer = plain("Outer", plain("Mid", obj("Tok", isData = true)))

        outer.companionOf().hostedObject("Mid").shouldHostObject("Tok")
    }

    @Test
    fun `an object inside a three-level chain is hosted at the deepest companion`() {
        val outer = plain("A", plain("B", plain("C", obj("D"))))

        outer
            .companionOf()
            .hostedObject("B")
            .hostedObject("C")
            .shouldHostObject("D")
    }

    @Test
    fun `an object nested in an object inside a static nested class is hosted below it`() {
        val outer = plain("Outer", plain("Mid", obj("A", obj("B"))))

        outer
            .companionOf()
            .hostedObject("Mid")
            .hostedObject("A")
            .shouldHostObject("B")
    }
}
