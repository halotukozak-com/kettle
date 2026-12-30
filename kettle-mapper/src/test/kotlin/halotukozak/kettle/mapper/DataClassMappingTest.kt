package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.mapOne
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3CopyOverload
import halotukozak.kettle.model.scala3.Scala3DefaultGetter
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class DataClassMappingTest {
    private fun pointDecl(superClass: KTypeRef? = null): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = NES("Point"),
        shape = KPlainClass(isData = true),
        superClass = superClass,
        primaryConstructorParams = [
            KValueParam(
                NES("x"),
                KTypeRef.INT,
            ),
            KValueParam(NES("y"), KTypeRef.INT),
        ],
    )

    @Test
    fun `data class maps to a Scala3ClassDef with isCase and Product Serializable traitParents`() {
        val unit = mapOne(PKG, pointDecl())
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isCase.shouldBeTrue()
        classDef.ctorParams shouldEqual
            listOf(
                Scala3Param(NES("x"), Scala3TypeRef.INT),
                Scala3Param(NES("y"), Scala3TypeRef.INT),
            )
        classDef.caseAccessors.map { it.name to it.type } shouldEqual
            listOf(NES("x") to Scala3TypeRef.INT, NES("y") to Scala3TypeRef.INT)
        classDef.traitParents[0] shouldEqual Scala3TypeRef.PRODUCT
        classDef.traitParents[1] shouldEqual Scala3TypeRef.SERIALIZABLE
    }

    @Test
    fun `data class method list is the ten synthesized case-class members plus the reduced-arity copy overloads`() {
        val unit = mapOne(PKG, pointDecl())
        // Point(x: Int, y: Int): the copy-overload candidates are the trailing drops [0] and [], then the
        // single non-final drop [1] -- whose erased key copy(I) duplicates [0]'s and is SILENTLY DROPPED
        // (both fields are Int; the first-seen-wins rule keeps only the trailing-suffix drop). So `copy`
        // appears three times: full-arity, drop-y ([0]), and zero-arg ([]).
        unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual
            listOf(
                "copy",
                $$"copy$default$1",
                $$"copy$default$2",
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
            )
    }

    @Test
    fun `the full-arity copy marks every parameter as defaulted and has one getter per parameter`() {
        val methods = mapOne(PKG, pointDecl()).classDef.shouldNotBeNull().methods
        val fullCopy = methods.first { it.name == NES("copy") }
        fullCopy.params.map { it.hasDefault } shouldEqual listOf(true, true)
        val getters = methods.filter { it.synthesis is Scala3DefaultGetter }
        getters.map { it.name.toString() } shouldEqual listOf($$"copy$default$1", $$"copy$default$2")
        getters.map { it.returnType } shouldEqual listOf(Scala3TypeRef.INT, Scala3TypeRef.INT)
        getters.map { it.hasParamClause } shouldEqual listOf(false, false)
    }

    @Test
    fun `synthesized member signatures match spec`() {
        val unit = mapOne(PKG, pointDecl())
        val methods = unit.classDef.shouldNotBeNull().methods
        // `associateBy { it.name }` would silently keep only the LAST `copy`; assert every `copy` overload
        // explicitly instead.
        val copies = methods.filter { it.name == NES("copy") }
        copies.map { c -> c.params.map { it.name.toString() } } shouldEqual
            listOf(
                ["x", "y"],
                ["x"],
                [],
            )
        copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices } shouldEqual
            listOf(null, [0], emptyList<Int>())
        val byName = methods.associateBy { it.name }
        byName.getValue(NES("_1")).returnType shouldEqual Scala3TypeRef.INT
        byName.getValue(NES("_1")).hasParamClause.shouldBeFalse()
        byName.getValue(NES("productElement")).returnType shouldEqual Scala3TypeRef.ANY
        byName
            .getValue(NES("equals"))
            .params
            .single()
            .type shouldEqual Scala3TypeRef.ANY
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
        val unit = mapOne(PKG, personDecl)
        val copies = unit.classDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("copy") }
        copies.map { (it.synthesis as? Scala3CopyOverload)?.suppliedIndices } shouldEqual
            listOf(null, [0], emptyList<Int>(), [1])
        copies.map { c -> c.params.map { it.name.toString() } } shouldEqual
            listOf(
                ["name", "age"],
                ["name"],
                [],
                ["age"],
            )
    }

    @Test
    fun `companion carries apply and unapply with identity shape unapply`() {
        val unit = mapOne(PKG, pointDecl())
        val objectDef = unit.objectDef.shouldNotBeNull()
        val names = objectDef.methods.map { it.name }
        names shouldContain NES("apply")
        names shouldContain NES("unapply")
        val unapply = objectDef.methods.single { it.name == NES("unapply") }
        unapply.params shouldHaveSize 1
        unapply.params.single().type shouldEqual Scala3TypeRef(PKG, NES("Point"))
        unapply.returnType shouldEqual Scala3TypeRef(PKG, NES("Point"))
    }

    @Test
    fun `data class with a kotlin superclass maps classParent and still appends Product Serializable`() {
        val superRef = KTypeRef(PKG, NES("Base"))
        val unit = mapOne(PKG, pointDecl(superClass = superRef))
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.classParent shouldEqual Scala3TypeRef(PKG, NES("Base"))
        classDef.traitParents shouldContain Scala3TypeRef.PRODUCT
        classDef.traitParents shouldContain Scala3TypeRef.SERIALIZABLE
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
        val result = fileWith(PKG, decl).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics shouldHaveSize 1
        result.diagnostics.single() shouldContain "nested-class reference"
        result.diagnostics.single() shouldContain "kettle.sample.Bad"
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
        val unit = mapOne(PKG, decl)
        val names = unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name }
        names shouldContain NES("create")
        names shouldContain NES("apply")
        names shouldContain NES("unapply")
    }

    @Test
    fun `data class companion declaring apply with a different signature keeps both applies`() {
        val userApply = KFunctionDecl(NES("apply"), KTypeRef(PKG, NES("Point")))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [userApply],
        )
        val result = fileWith(PKG, pointDecl().copy(nested = [companion])).mapped()
        result.unsupported.shouldBeEmpty()
        val applies = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("apply") }
        applies shouldHaveSize 2
        applies.map { it.params.size }.toSet() shouldEqual setOf(0, 2)
    }

    @Test
    fun `a data class companion apply with the synthesized signature is reported with the case-class wording`() {
        val userApply = KFunctionDecl(
            NES("apply"),
            KTypeRef(PKG, NES("Point")),
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT), KValueParam(NES("y"), KTypeRef.INT)],
        )
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [userApply],
        )
        val result = fileWith(PKG, pointDecl().copy(nested = [companion])).mapped()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .count { it.name == NES("apply") } shouldEqual 1
        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        collision.declarationKind shouldEqual NES("data class")
        collision.declarationName shouldEqual NES("kettle.sample.Point")
        collision.reason shouldEqual
            NES(
                "its companion already declares 'apply' with the same erased signature; " +
                    "Kettle's synthesized case-class apply was not emitted",
            )
    }

    @Test
    fun `plain non-data class has isCase false and empty caseAccessors, methods unaffected`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val unit = mapOne(PKG, decl)
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isCase.shouldBeFalse()
        classDef.caseAccessors.shouldBeEmpty()
        classDef.methods.shouldBeEmpty()
        unit.objectDef.shouldBeNull()
    }

    @Test
    fun `data class companion carries the Mirror Product trait parent`() {
        val unit = mapOne(PKG, pointDecl())
        val objectDef = unit.objectDef.shouldNotBeNull()
        objectDef.traitParents shouldContain Scala3TypeRef.MIRROR_PRODUCT
    }

    @Test
    fun `data class companion carries a MirroredMonoType alias to the class`() {
        val unit = mapOne(PKG, pointDecl())
        val objectDef = unit.objectDef.shouldNotBeNull()
        val pointRef = Scala3TypeRef(PKG, NES("Point"))
        objectDef.typeAliases shouldContain Scala3TypeAlias(NES("MirroredMonoType"), pointRef)
    }

    @Test
    fun `data class companion carries fromProduct`() {
        val unit = mapOne(PKG, pointDecl())
        val objectDef = unit.objectDef.shouldNotBeNull()
        val pointRef = Scala3TypeRef(PKG, NES("Point"))
        val fromProduct = objectDef.methods.single { it.name == NES("fromProduct") }
        fromProduct.returnType shouldEqual pointRef
        fromProduct.params shouldEqual listOf(Scala3Param(NES($$"x$0"), Scala3TypeRef.PRODUCT))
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
        val unit = mapOne(PKG, pointDecl().copy(nested = [companion]))
        val objectDef = unit.objectDef.shouldNotBeNull()
        objectDef.traitParents shouldContain Scala3TypeRef.MIRROR_PRODUCT
        objectDef.typeAliases shouldContain Scala3TypeAlias(NES("MirroredMonoType"), Scala3TypeRef(PKG, NES("Point")))
        val names = objectDef.methods.map { it.name }
        names shouldContain NES("create")
        names shouldContain NES("apply")
        names shouldContain NES("unapply")
        names shouldContain NES("fromProduct")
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
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = listOf(companion),
        )
        val unit = mapOne(PKG, decl)
        val objectDef = unit.objectDef.shouldNotBeNull()
        objectDef.traitParents shouldNotContain Scala3TypeRef.MIRROR_PRODUCT
        objectDef.typeAliases.filter { it.name == NES("MirroredMonoType") }.shouldBeEmpty()
        objectDef.methods.filter { it.name == NES("fromProduct") }.shouldBeEmpty()
    }
}
