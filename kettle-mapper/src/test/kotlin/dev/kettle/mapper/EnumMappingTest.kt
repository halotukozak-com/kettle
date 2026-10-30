package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")
private val colorRef = Scala3TypeRef(PKG, "Color")

class EnumMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = mapModule(fileWith(*classes))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    private fun colorDecl(
        entries: List<KEnumEntry> = listOf(KEnumEntry(Name("RED")), KEnumEntry(Name("GREEN")), KEnumEntry(Name("BLUE"))),
        primaryConstructorParams: List<KValueParam> = emptyList(),
        properties: List<KPropertyDecl> = emptyList(),
    ): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = "Color",
        shape = KEnumClass(entries = entries),
        primaryConstructorParams = primaryConstructorParams,
        properties = properties,
    )

    @Test
    fun `enum class maps to an enum root with ENUM SEALED ABSTRACT and scala reflect Enum parent`() {
        val unit = mapOne(colorDecl())
        val classDef = unit.classDef!!
        assertTrue(classDef.isEnum)
        assertTrue(classDef.isSealed)
        assertTrue(classDef.isAbstract)
        assertFalse(classDef.isCase)
        assertEquals(listOf(Scala3TypeRef.REFLECT_ENUM), classDef.traitParents)
    }

    @Test
    fun `enum root carries one Child annotation per entry in ordinal order`() {
        val unit = mapOne(colorDecl())
        val annotations = unit.classDef!!.annotations
        assertEquals(3, annotations.size)
        annotations.forEach { assertEquals(Scala3TypeRef.CHILD_ANNOTATION, it.type) }
        assertEquals(listOf("RED", "GREEN", "BLUE"), annotations.map { (it.argument as TermOwnerArg).name })
    }

    @Test
    fun `enum companion enumCases match entries with 0-based ordinals`() {
        val unit = mapOne(colorDecl())
        assertEquals(
            listOf(
                Scala3EnumCase(Name("RED"), 0, colorRef),
                Scala3EnumCase(Name("GREEN"), 1, colorRef),
                Scala3EnumCase(Name("BLUE"), 2, colorRef),
            ),
            unit.objectDef!!.enumCases,
        )
    }

    @Test
    fun `enum companion carries values valueOf fromOrdinal ordinal scaffolding`() {
        val unit = mapOne(colorDecl())
        val methods = unit.objectDef!!.methods.associateBy { it.name }
        assertTrue(methods.keys.containsAll(listOf("values", "valueOf", "fromOrdinal", "ordinal")))
        val values = methods.getValue("values")
        assertFalse(values.hasParamClause)
        assertEquals(Scala3TypeRef.array(colorRef), values.returnType)
        val fromOrdinal = methods.getValue("fromOrdinal")
        assertEquals(1, fromOrdinal.params.size)
        assertEquals(Scala3TypeRef.INT, fromOrdinal.params.single().type)
    }

    @Test
    fun `enum companion has Mirror Sum traitParent and MirroredMonoType alias`() {
        val unit = mapOne(colorDecl())
        val objectDef = unit.objectDef!!
        assertTrue(objectDef.traitParents.contains(Scala3TypeRef.MIRROR_SUM))
        assertTrue(objectDef.typeAliases.contains(Scala3TypeAlias(Name("MirroredMonoType"), colorRef)))
    }

    @Test
    fun `enum with a constructor parameter maps ctorParams and properties, caseAccessors stay empty`() {
        val unit = mapOne(
            colorDecl(
                primaryConstructorParams = listOf(KValueParam("rgb", INT_REF)),
                properties = listOf(KPropertyDecl("rgb", INT_REF)),
            ),
        )
        val classDef = unit.classDef!!
        assertEquals(listOf("rgb"), classDef.ctorParams.map { it.name })
        assertTrue(classDef.values.any { it.name == "rgb" })
        assertTrue(classDef.caseAccessors.isEmpty())
    }

    @Test
    fun `enum entry with a body override still becomes one enum case and reports a diagnostic`() {
        val decl =
            colorDecl(entries = listOf(KEnumEntry(Name("RED")), KEnumEntry(Name("GREEN"), hasBodyOverride = true)))
        val result = mapModule(fileWith(decl))
        val unit = result.units.single().unit
        assertEquals(2, unit.objectDef!!.enumCases.size)
        assertTrue(
            result.diagnostics.any { it.contains("anonymous-class body is dropped") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `enum with zero entries produces no unit and a has-no-entries diagnostic`() {
        val decl = colorDecl(entries = emptyList())
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("has no entries") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `enum with an unrepresentable constructor parameter type produces no unit and one diagnostic`() {
        // 08-06 made an ordinary applied type (List<Int>) representable, and 08-07 made an ORDINARY dotted
        // nested-class reference representable too -- use a nested reference with a non-identifier path
        // segment instead, still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val decl = colorDecl(primaryConstructorParams = listOf(KValueParam("things", nestedType)))
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertEquals(1, result.diagnostics.size)
    }
}
