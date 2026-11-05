package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3CopyOverload
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class DataClassMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = fileWith(*classes).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    private fun pointDecl(superClass: KTypeRef? = null): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = NES("Point"),
        shape = KPlainClass(isData = true),
        superClass = superClass,
        primaryConstructorParams = [
            KValueParam(
                NES("x"),
                KTypeRef.INT,
            ), KValueParam(NES("y"), KTypeRef.INT),
        ],
    )

    @Test
    fun `data class maps to a Scala3ClassDef with isCase and Product Serializable traitParents`() {
        val unit = mapOne(pointDecl())
        val classDef = unit.classDef!!
        assertTrue(classDef.isCase)
        assertEquals(
            listOf(
                Scala3Param(NES("x"), Scala3TypeRef.INT),
                Scala3Param(NES("y"), Scala3TypeRef.INT),
            ),
            classDef.ctorParams,
        )
        assertEquals(
            listOf(NES("x") to Scala3TypeRef.INT, NES("y") to Scala3TypeRef.INT),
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
            unit.classDef!!.methods.map { it.name.toString() },
        )
    }

    @Test
    fun `synthesized member signatures match spec`() {
        val unit = mapOne(pointDecl())
        val methods = unit.classDef!!.methods
        // `associateBy { it.name }` would silently keep only the LAST `copy`; assert every `copy` overload
        // explicitly instead.
        val copies = methods.filter { it.name == NES("copy") }
        assertEquals(
            listOf(
                ["x", "y"],
                ["x"],
                [],
            ),
            copies.map { c -> c.params.map { it.name.toString() } },
        )
        assertEquals(
            listOf(null, [0], emptyList<Int>()),
            copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices },
        )
        val byName = methods.associateBy { it.name }
        assertEquals(Scala3TypeRef.INT, byName.getValue(NES("_1")).returnType)
        assertFalse(byName.getValue(NES("_1")).hasParamClause)
        assertEquals(Scala3TypeRef.ANY, byName.getValue(NES("productElement")).returnType)
        assertEquals(
            Scala3TypeRef.ANY,
            byName
                .getValue(NES("equals"))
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
        val personDecl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Person"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [
                KValueParam(NES("name"), KTypeRef.STRING),
                KValueParam(NES("age"), KTypeRef.INT),
            ],
        )
        val unit = mapOne(personDecl)
        val copies = unit.classDef!!.methods.filter { it.name == NES("copy") }
        assertEquals(
            listOf(null, [0], emptyList<Int>(), [1]),
            copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices },
        )
        assertEquals(
            listOf(
                ["name", "age"],
                ["name"],
                [],
                ["age"],
            ),
            copies.map { c -> c.params.map { it.name.toString() } },
        )
    }

    @Test
    fun `companion carries apply and unapply with identity shape unapply`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef
        assertNotNull(objectDef)
        val names = objectDef!!.methods.map { it.name }
        assertTrue(names.contains(NES("apply")))
        assertTrue(names.contains(NES("unapply")))
        val unapply = objectDef.methods.single { it.name == NES("unapply") }
        assertEquals(1, unapply.params.size)
        assertEquals(Scala3TypeRef(PKG, NES("Point")), unapply.params.single().type)
        assertEquals(Scala3TypeRef(PKG, NES("Point")), unapply.returnType)
    }

    @Test
    fun `data class with a kotlin superclass maps classParent and still appends Product Serializable`() {
        val superRef = KTypeRef(PKG, NES("Base"))
        val unit = mapOne(pointDecl(superClass = superRef))
        val classDef = unit.classDef!!
        assertEquals(Scala3TypeRef(PKG, NES("Base")), classDef.classParent)
        assertTrue(classDef.traitParents.contains(Scala3TypeRef.PRODUCT))
        assertTrue(classDef.traitParents.contains(Scala3TypeRef.SERIALIZABLE))
    }

    @Test
    fun `data class with unrepresentable field type produces no unit and one diagnostic`() {
        // 08-06 made an ordinary applied type (List<String>) representable, and 08-07 made an ORDINARY
        // dotted nested-class reference (Outer.Inner) representable too -- this fixture now uses a nested
        // reference with a non-identifier path segment, still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Bad"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("things"), nestedType)],
        )
        val result = fileWith(decl).mapped()
        assertTrue(result.units.isEmpty())
        assertEquals(1, result.diagnostics.size)
        assertTrue(result.diagnostics.single().contains("nested-class reference"))
        assertTrue(result.diagnostics.single().contains("kettle.sample.Bad"))
    }

    @Test
    fun `data class with an existing companion merges apply and unapply alongside user members`() {
        val create = KFunctionDecl(NES("create"), KTypeRef.INT)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [create],
        )
        val decl = pointDecl().copy(nested = [companion])
        val unit = mapOne(decl)
        val names = unit.objectDef!!.methods.map { it.name }
        assertTrue(names.contains(NES("create")))
        assertTrue(names.contains(NES("apply")))
        assertTrue(names.contains(NES("unapply")))
    }

    @Test
    fun `data class companion already declaring apply keeps the user's apply and reports a diagnostic`() {
        val userApply = KFunctionDecl(NES("apply"), KTypeRef(PKG, NES("Point")))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = listOf(userApply),
        )
        val decl = pointDecl().copy(nested = listOf(companion))
        val result = fileWith(decl).mapped()
        val unit = result.units.single().unit
        assertEquals(1, unit.objectDef!!.methods.count { it.name == NES("apply") })
        assertTrue(
            result.diagnostics.any { it.contains("apply") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `a data class companion apply collision is reported with the case-class wording`() {
        val userApply = KFunctionDecl(NES("apply"), KTypeRef(PKG, NES("Point")))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [userApply],
        )
        val result = fileWith(pointDecl().copy(nested = [companion])).mapped()
        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("data class"), collision.declarationKind)
        assertEquals(NES("kettle.sample.Point"), collision.declarationName)
        assertEquals(
            NES("its companion already declares 'apply'; Kettle's synthesized case-class apply was not emitted"),
            collision.reason,
        )
    }

    @Test
    fun `plain non-data class has isCase false and empty caseAccessors, methods unaffected`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Widget"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
            )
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
        val pointRef = Scala3TypeRef(PKG, NES("Point"))
        assertTrue(objectDef.typeAliases.contains(Scala3TypeAlias(NES("MirroredMonoType"), pointRef)))
    }

    @Test
    fun `data class companion carries fromProduct`() {
        val unit = mapOne(pointDecl())
        val objectDef = unit.objectDef!!
        val pointRef = Scala3TypeRef(PKG, NES("Point"))
        val fromProduct = objectDef.methods.single { it.name == NES("fromProduct") }
        assertEquals(pointRef, fromProduct.returnType)
        assertEquals(listOf(Scala3Param(NES($$"x$0"), Scala3TypeRef.PRODUCT)), fromProduct.params)
    }

    @Test
    fun `data class with an existing companion still gains the Mirror Product parent, MirroredMonoType alias and fromProduct`() {
        val create = KFunctionDecl(NES("create"), KTypeRef.INT)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [create],
        )
        val unit = mapOne(pointDecl().copy(nested = [companion]))
        val objectDef = unit.objectDef!!
        assertTrue(objectDef.traitParents.contains(Scala3TypeRef.MIRROR_PRODUCT))
        assertTrue(
            objectDef.typeAliases.contains(
                Scala3TypeAlias(NES("MirroredMonoType"), Scala3TypeRef(PKG, NES("Point"))),
            ),
        )
        val names = objectDef.methods.map { it.name }
        assertTrue(names.contains(NES("create")))
        assertTrue(names.contains(NES("apply")))
        assertTrue(names.contains(NES("unapply")))
        assertTrue(names.contains(NES("fromProduct")))
    }

    @Test
    fun `plain non-data class companion gains none of the Mirror Product surface`() {
        val create = KFunctionDecl(NES("create"), KTypeRef.INT)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = listOf(create),
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = listOf(companion),
        )
        val unit = mapOne(decl)
        val objectDef = unit.objectDef!!
        assertFalse(objectDef.traitParents.contains(Scala3TypeRef.MIRROR_PRODUCT))
        assertTrue(objectDef.typeAliases.none { it.name == NES("MirroredMonoType") })
        assertTrue(objectDef.methods.none { it.name == NES("fromProduct") })
    }
}
