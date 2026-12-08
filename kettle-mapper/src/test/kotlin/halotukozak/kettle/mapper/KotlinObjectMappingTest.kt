package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.objectClass
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class KotlinObjectMappingTest {
    private fun obj(name: String, vararg nested: KClassDecl) =
        KClassDecl(packageName = PKG, simpleName = NES(name), shape = KObject(), nested = nested.toList())

    private fun plain(name: String, vararg nested: KClassDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superClass = KTypeRef.ANY,
        nested = nested.toList(),
    )

    @Test
    fun `an object maps to its own abstract class and a holder of the one instance`() {
        val [classUnit, holderUnit] = fileWith(PKG, obj("Solo")).mapped().units

        val cls = classUnit.unit.shouldBeInstanceOf<Scala3ClassUnit>().classDef
        cls.isKotlinObject.shouldBeTrue()
        cls.isAbstract.shouldBeTrue()
        classUnit.kettleMustCreateRootClassFile.shouldBeFalse()

        val holder = holderUnit.unit.shouldBeInstanceOf<Scala3ObjectUnit>().objectDef
        holder.simpleName shouldEqual NES("Solo\$object\$package")
        holder.isSynthetic.shouldBeTrue()
        holderUnit.kettleMustCreateRootClassFile.shouldBeTrue()
        val instance = holder.values.single()
        instance.name shouldEqual NES("Solo")
        instance.role shouldEqual Scala3ValRole.OBJECT_INSTANCE
        instance.type shouldEqual Scala3TypeRef.inPackage(PKG, NES("Solo"))
        instance.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/Solo")
        instance.jvmFieldName shouldEqual NES("INSTANCE")
    }

    @Test
    fun `declarations nested in an object stay in a module class without a module value`() {
        val result = fileWith(PKG, obj("Registry", plain("Entry"))).mapped()
        val [classUnit, holderUnit] = result.units

        val unit = classUnit.unit.shouldBeInstanceOf<Scala3ClassAndObjectUnit>()
        unit.objectDef.isNamespace.shouldBeTrue()
        unit.objectDef.nestedClasses.map { it.simpleName } shouldContainExactly [NES("Entry")]
        unit.classDef.typeAliases.map { it.name } shouldContainExactly [NES("Entry")]
        holderUnit.unit.objectDef
            .shouldNotBeNull()
            .values
            .map { it.name to it.role } shouldContainExactly [
            NES("Registry") to Scala3ValRole.OBJECT_INSTANCE,
            NES("Registry\$ns") to Scala3ValRole.NAMESPACE_HANDLE,
        ]
    }

    @Test
    fun `an object nested in a class is a class in the companion with its instance value there`() {
        val companion = fileWith(PKG, plain("Outer", obj("Inner")))
            .mapped()
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()

        companion.nestedClasses
            .single()
            .isKotlinObject
            .shouldBeTrue()
        val instance = companion.values.single()
        instance.role shouldEqual Scala3ValRole.OBJECT_INSTANCE
        instance.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/Outer\$Inner")
    }

    @Test
    fun `a top-level function named like an object stays on its file facade`() {
        val factory = KFunctionDecl(NES("Registry"), KTypeRef.INT)
        val module = KModule(
            [
                KFileDecl(PKG, NES("Registry.kt"), classes = [obj("Registry", plain("Entry"))]),
                KFileDecl(PKG, NES("Factories.kt"), topLevelFunctions = [factory]),
                KFileDecl(PKG, NES("Other.kt"), topLevelFunctions = [KFunctionDecl(NES("other"), KTypeRef.INT)]),
            ],
        )

        val result = module.mapped()

        val holder = result.units
            .single { it.unit.rootName == NES("Registry\$object\$package") }
            .unit.objectDef
            .shouldNotBeNull()
        holder.methods shouldContainExactly []
        result.units
            .single { it.unit.rootName == NES("Factories\$package") }
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name } shouldContainExactly [NES("Registry")]
        result.objectClass().typeAliases.map { it.name } shouldContainExactly [NES("Entry")]
    }
}
