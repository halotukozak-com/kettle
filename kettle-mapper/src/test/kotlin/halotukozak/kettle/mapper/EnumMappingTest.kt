package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.mapOne
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val colorRef = Scala3TypeRef(PKG, NES("Color"))

class EnumMappingTest {
    private fun colorDecl(
        entries: List<KEnumEntry> = [
            KEnumEntry(
                NES("RED"),
            ),
            KEnumEntry(NES("GREEN")), KEnumEntry(NES("BLUE")),
        ],
        primaryConstructorParams: List<KValueParam> = [],
        properties: List<KPropertyDecl> = [],
    ): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = NES("Color"),
        shape = KEnumClass(entries = entries),
        primaryConstructorParams = primaryConstructorParams,
        properties = properties,
    )

    @Test
    fun `enum class maps to an enum root with ENUM SEALED ABSTRACT and scala reflect Enum parent`() {
        val unit = mapOne(PKG, colorDecl())
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isEnum.shouldBeTrue()
        classDef.isSealed.shouldBeTrue()
        classDef.isAbstract.shouldBeTrue()
        classDef.isCase.shouldBeFalse()
        classDef.traitParents shouldEqual listOf(Scala3TypeRef.REFLECT_ENUM)
    }

    @Test
    fun `enum root carries one Child annotation per entry in ordinal order`() {
        val unit = mapOne(PKG, colorDecl())
        val annotations = unit.classDef.shouldNotBeNull().annotations
        annotations shouldHaveSize 3
        annotations.forAll { it.type shouldEqual Scala3TypeRef.CHILD_ANNOTATION }
        annotations.map { (it.argument as TermOwnerArg).name } shouldEqual listOf(NES("RED"), NES("GREEN"), NES("BLUE"))
    }

    @Test
    fun `enum companion enumCases match entries with 0-based ordinals`() {
        val unit = mapOne(PKG, colorDecl())
        unit.objectDef.shouldNotBeNull().enumCases shouldEqual
            listOf(
                Scala3EnumCase(NES("RED"), 0, colorRef),
                Scala3EnumCase(NES("GREEN"), 1, colorRef),
                Scala3EnumCase(NES("BLUE"), 2, colorRef),
            )
    }

    @Test
    fun `enum companion carries values valueOf fromOrdinal ordinal scaffolding`() {
        val unit = mapOne(PKG, colorDecl())
        val methods = unit.objectDef
            .shouldNotBeNull()
            .methods
            .associateBy { it.name }
        methods.keys.shouldContainAll(NES("values"), NES("valueOf"), NES("fromOrdinal"), NES("ordinal"))
        val values = methods.getValue(NES("values"))
        values.hasParamClause.shouldBeFalse()
        values.returnType shouldEqual Scala3TypeRef.array(colorRef)
        val fromOrdinal = methods.getValue(NES("fromOrdinal"))
        fromOrdinal.params shouldHaveSize 1
        fromOrdinal.params.single().type shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `enum companion has Mirror Sum traitParent and MirroredMonoType alias`() {
        val unit = mapOne(PKG, colorDecl())
        val objectDef = unit.objectDef.shouldNotBeNull()
        objectDef.traitParents shouldContain Scala3TypeRef.MIRROR_SUM
        objectDef.typeAliases shouldContain Scala3TypeAlias(NES("MirroredMonoType"), colorRef)
    }

    @Test
    fun `enum with a constructor parameter maps ctorParams and properties, caseAccessors stay empty`() {
        val unit = mapOne(
            PKG,
            colorDecl(
                primaryConstructorParams = [KValueParam(NES("rgb"), KTypeRef.INT)],
                properties = [KPropertyDecl(NES("rgb"), KTypeRef.INT)],
            ),
        )
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.ctorParams.map { it.name.toString() } shouldEqual listOf("rgb")
        classDef.values.shouldExist { it.name == NES("rgb") }
        classDef.caseAccessors.shouldBeEmpty()
    }

    @Test
    fun `enum values carry only the public properties and keep the mutable flag`() {
        val unit = mapOne(
            PKG,
            colorDecl(
                primaryConstructorParams = [
                    KValueParam(
                        NES("rgb"),
                        KTypeRef.INT,
                    ), KValueParam(NES("tag"), KTypeRef.INT),
                ],
                properties = [
                    KPropertyDecl(NES("rgb"), KTypeRef.INT),
                    KPropertyDecl(NES("tag"), KTypeRef.INT, isMutable = true),
                    KPropertyDecl(NES("hidden"), KTypeRef.INT, visibility = KVisibility.PRIVATE),
                    KPropertyDecl(NES("inner"), KTypeRef.INT, visibility = KVisibility.INTERNAL),
                ],
            ),
        )
        val values = unit.classDef.shouldNotBeNull().values
        values.map { it.name.toString() } shouldEqual listOf("rgb", "tag")
        values.single { it.name == NES("tag") }.isMutable.shouldBeTrue()
    }

    @Test
    fun `enum entry with a body override becomes one enum case and reports no diagnostic`() {
        val decl = colorDecl(
            entries = [
                KEnumEntry(
                    NES("RED"),
                ),
                KEnumEntry(NES("GREEN"), hasBodyOverride = true),
            ],
        )
        val result = fileWith(PKG, decl).mapped()
        val unit = result.units.single().unit
        unit.objectDef.shouldNotBeNull().enumCases shouldHaveSize 2
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `enum with zero entries maps to one unit with no cases and no diagnostic`() {
        val decl = colorDecl(entries = [])
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single().unit
        unit.objectDef
            .shouldNotBeNull()
            .enumCases
            .shouldBeEmpty()
    }

    @Test
    fun `enum with an unrepresentable constructor parameter type produces no unit and one diagnostic`() {
        // 08-06 made an ordinary applied type (List<Int>) representable, and 08-07 made an ORDINARY dotted
        // nested-class reference representable too -- use a nested reference with a non-identifier path
        // segment instead, still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val decl = colorDecl(primaryConstructorParams = [KValueParam(NES("things"), nestedType)])
        val result = fileWith(PKG, decl).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics shouldHaveSize 1
    }
}
