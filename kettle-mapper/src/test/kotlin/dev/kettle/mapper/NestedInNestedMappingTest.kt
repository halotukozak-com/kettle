package dev.kettle.mapper

import dev.kettle.mapper.support.fileWith
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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
        .unit.objectDef.shouldNotBeNull()

    private fun Scala3ObjectDef.hostedObject(name: String): Scala3ObjectDef =
        nestedObjects.single { it.simpleName == NES(name) }

    @Test
    fun `an enum inside a static nested class is hosted as a class and companion pair`() {
        val outer = plain("Outer", plain("Mid", enum("Kind")))

        val mid = outer.companionOf().hostedObject("Mid")

        mid.nestedClasses.single { it.simpleName == NES("Kind") }.isEnum.shouldBeTrue()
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
}
