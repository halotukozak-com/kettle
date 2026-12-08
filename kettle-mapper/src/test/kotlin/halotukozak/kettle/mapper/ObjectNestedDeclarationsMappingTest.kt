package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class ObjectNestedDeclarationsMappingTest {
    private fun plain(name: String) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superClass = KTypeRef.ANY,
    )

    private fun enum(name: String) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KEnumClass(entries = [KEnumEntry(NES("X"))]),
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

    private fun KClassDecl.mappedObject(): Scala3ObjectDef = fileWith(PKG, this)
        .mapped()
        .also { it.unsupported.shouldBeEmpty() }
        .units
        .first()
        .unit.objectDef
        .shouldNotBeNull()

    @Test
    fun `an enum inside an object is hosted as a class and companion pair`() {
        val holder = obj("Holder", enum("Kind")).mappedObject()

        holder.nestedClasses
            .single { it.simpleName == NES("Kind") }
            .isEnum
            .shouldBeTrue()
        holder.nestedObjects.map { it.simpleName } shouldContainExactly [NES("Kind")]
    }

    @Test
    fun `an enum inside a data object is hosted`() {
        val holder = obj("Holder", enum("Kind"), isData = true).mappedObject()

        holder.nestedClasses.map { it.simpleName } shouldContainExactly [NES("Kind")]
    }

    @Test
    fun `a static class inside an object is hosted under the object owner`() {
        val holder = obj("Holder", plain("Row")).mappedObject()

        holder.nestedClasses.single().owner shouldEqual Scala3TypeRef.inPackage(PKG, NES("Holder"))
    }

    @Test
    fun `an object with no nested declarations keeps no hosted members`() {
        val units = fileWith(PKG, obj("Holder")).mapped().units

        units
            .first()
            .unit.objectDef
            .shouldBeNull()
    }

    @Test
    fun `an object inside an object keeps its hosting`() {
        val holder = obj("Holder", obj("Inner")).mappedObject()

        holder.nestedClasses
            .single { it.simpleName == NES("Inner") }
            .isKotlinObject
            .shouldBeTrue()
        holder.nestedObjects.shouldBeEmpty()
        holder.values.map { it.name } shouldContainExactly [NES("Inner")]
    }

    @Test
    fun `an enum inside a class companion is hosted under its real companion-qualified name`() {
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            nested = [enum("Kind")],
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val hosted = widget.mappedObject()

        hosted.nestedClasses.map { it.simpleName } shouldContainExactly [NES("Companion\$Kind"), NES("Companion")]
    }
}
