package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3CopyOverload
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"

private val INT_REF = KTypeRef("kotlin", "Int")
private val ANY_REF = KTypeRef("kotlin", "Any")

class DataClassMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = mapModule(fileWith(*classes))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    private fun pointDecl(superClass: KTypeRef? = null): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = "Point",
        shape = KPlainClass(isData = true),
        superClass = superClass,
        primaryConstructorParams = listOf(KValueParam("x", INT_REF), KValueParam("y", INT_REF)),
    )

    @Test
    fun `data class maps to a Scala3ClassDef with isCase and Product Serializable traitParents`() {
        val unit = mapOne(pointDecl())
        val classDef = unit.classDef!!
        assertTrue(classDef.isCase)
        assertEquals(
            listOf(Scala3Param("x", Scala3TypeRef.INT), Scala3Param("y", Scala3TypeRef.INT)),
            classDef.ctorParams,
        )
        assertEquals(
            listOf("x" to Scala3TypeRef.INT, "y" to Scala3TypeRef.INT),
            classDef.caseAccessors.map { it.name to it.type },
        )
        assertEquals(Scala3TypeRef.PRODUCT, classDef.traitParents[0])
        assertEquals(Scala3TypeRef.SERIALIZABLE, classDef.traitParents[1])
    }

    @Test
    fun `data class method list is the ten synthesized case-class members plus the DEFARG-01 copy overloads`() {
        val unit = mapOne(pointDecl())
        // Point(x: Int, y: Int): the DEFARG-01 candidates are the trailing drops [0] and [], then the
        // single non-final drop [1] -- whose erased key copy(I) duplicates [0]'s and is SILENTLY DROPPED
        // (both fields are Int; the first-seen-wins rule keeps only the trailing-suffix drop). So `copy`
        // appears three times: full-arity, drop-y ([0]), and zero-arg ([]).
        assertEquals(
            listOf(
                "copy",
                "copy",
                "copy",
                "equals",
                "hashCode",
                "toString",
                "canEqual",
                "productArity",
                "productPrefix",
                "productElement",
                "productElementName",
                "_1",
                "_2",
            ),
            unit.classDef!!.methods.map { it.name },
        )
    }

    @Test
    fun `synthesized member signatures match spec`() {
        val unit = mapOne(pointDecl())
        val methods = unit.classDef!!.methods
        // `associateBy { it.name }` would silently keep only the LAST `copy`; assert every `copy` overload
        // explicitly instead.
        val copies = methods.filter { it.name == "copy" }
        assertEquals(
            listOf(
                listOf("x", "y"),
                listOf("x"),
                emptyList(),
            ),
            copies.map { c -> c.params.map { it.name } },
        )
        assertEquals(
            listOf(null, listOf(0), emptyList<Int>()),
            copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices },
        )
        val byName = methods.associateBy { it.name }
        assertEquals(Scala3TypeRef.INT, byName.getValue("_1").returnType)
        assertFalse(byName.getValue("_1").hasParamClause)
        assertEquals(Scala3TypeRef.ANY, byName.getValue("productElement").returnType)
        assertEquals(
            Scala3TypeRef.ANY,
            byName
                .getValue("equals")
                .params
                .single()
                .type,
        )
    }

    @Test
    fun `copy overloads with distinct field types keep BOTH single-parameter drops`() {
        // data class Person(name: String, age: Int): the single non-final drop [1] erases to copy(I),
        // which does NOT collide with [0]'s copy(String) -- so the leading-field drop survives here, the
        // positive control proving the collision rule drops only GENUINE erasure collisions.
        val personDecl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Person",
                shape = KPlainClass(isData = true),
                primaryConstructorParams = listOf(
                    KValueParam("name", KTypeRef("kotlin", "String")),
                    KValueParam("age", INT_REF),
                ),
            )
        val unit = mapOne(personDecl)
        val copies = unit.classDef!!.methods.filter { it.name == "copy" }
        assertEquals(
            listOf(null, listOf(0), emptyList<Int>(), listOf(1)),
            copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices },
        )
        assertEquals(
            listOf(
                listOf("name", "age"),
                listOf("name"),
                emptyList(),
                listOf("age"),
            ),
            copies.map { c -> c.params.map { it.name } },
        )
    }

    @Test
    fun `companion carries apply and unapply with identity shape unapply`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef
        assertNotNull(objectDef)
        val names = objectDef!!.methods.map { it.name }
        assertTrue(names.contains("apply"))
        assertTrue(names.contains("unapply"))
        val unapply = objectDef.methods.single { it.name == "unapply" }
        assertEquals(1, unapply.params.size)
        assertEquals(Scala3TypeRef(PKG, "Point"), unapply.params.single().type)
        assertEquals(Scala3TypeRef(PKG, "Point"), unapply.returnType)
    }

    @Test
    fun `data class with a kotlin superclass maps classParent and still appends Product Serializable`() {
        val superRef = KTypeRef(PKG, "Base")
        val unit = mapOne(pointDecl(superClass = superRef))
        val classDef = unit.classDef!!
        assertEquals(Scala3TypeRef(PKG, "Base"), classDef.classParent)
        assertTrue(classDef.traitParents.contains(Scala3TypeRef.PRODUCT))
        assertTrue(classDef.traitParents.contains(Scala3TypeRef.SERIALIZABLE))
    }

    @Test
    fun `data class with unrepresentable field type produces no unit and one diagnostic`() {
        // 08-06 made an ordinary applied type (List<String>) representable, and 08-07 made an ORDINARY
        // dotted nested-class reference (Outer.Inner) representable too -- this fixture now uses a nested
        // reference with a non-identifier path segment, still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Bad",
                shape = KPlainClass(isData = true),
                primaryConstructorParams = listOf(KValueParam("things", nestedType)),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertEquals(1, result.diagnostics.size)
        assertTrue(result.diagnostics.single().contains("nested-class reference"))
        assertTrue(result.diagnostics.single().contains("kettle.sample.Bad"))
    }

    @Test
    fun `data class with an existing companion merges apply and unapply alongside user members`() {
        val create = KFunctionDecl("create", INT_REF)
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(create),
            )
        val decl = pointDecl().copy(nested = listOf(companion))
        val unit = mapOne(decl)
        val names = unit.objectDef!!.methods.map { it.name }
        assertTrue(names.contains("create"))
        assertTrue(names.contains("apply"))
        assertTrue(names.contains("unapply"))
    }

    @Test
    fun `data class companion already declaring apply keeps the user's apply and reports a diagnostic`() {
        val userApply = KFunctionDecl("apply", KTypeRef(PKG, "Point"))
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(userApply),
            )
        val decl = pointDecl().copy(nested = listOf(companion))
        val result = mapModule(fileWith(decl))
        val unit = result.units.single().unit
        assertEquals(1, unit.objectDef!!.methods.count { it.name == "apply" })
        assertTrue(
            result.diagnostics.any { it.contains("apply") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `plain non-data class has isCase false and empty caseAccessors, methods unaffected`() {
        val decl = KClassDecl(packageName = PKG, simpleName = "Widget", shape = KPlainClass(), superClass = ANY_REF)
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertFalse(classDef.isCase)
        assertTrue(classDef.caseAccessors.isEmpty())
        assertTrue(classDef.methods.isEmpty())
        assertNull(unit.objectDef)
    }

    @Test
    fun `data class companion carries the Mirror Product trait parent`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef!!
        assertTrue(objectDef.traitParents.contains(Scala3TypeRef.MIRROR_PRODUCT))
    }

    @Test
    fun `data class companion carries a MirroredMonoType alias to the class`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef!!
        val pointRef = Scala3TypeRef(PKG, "Point")
        assertTrue(objectDef.typeAliases.contains(Scala3TypeAlias(Name("MirroredMonoType"), pointRef)))
    }

    @Test
    fun `data class companion carries fromProduct`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef!!
        val pointRef = Scala3TypeRef(PKG, "Point")
        val fromProduct = objectDef.methods.single { it.name == "fromProduct" }
        assertEquals(pointRef, fromProduct.returnType)
        assertEquals(listOf(Scala3Param($$"x$0", Scala3TypeRef.PRODUCT)), fromProduct.params)
    }

    @Test
    fun `plain non-data class companion gains none of the Mirror Product surface`() {
        val create = KFunctionDecl("create", INT_REF)
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(create),
            )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )
        val unit = mapOne(decl)
        val objectDef = unit.objectDef!!
        assertFalse(objectDef.traitParents.contains(Scala3TypeRef.MIRROR_PRODUCT))
        assertTrue(objectDef.typeAliases.none { it.name == Name("MirroredMonoType") })
        assertTrue(objectDef.methods.none { it.name == "fromProduct" })
    }
}
