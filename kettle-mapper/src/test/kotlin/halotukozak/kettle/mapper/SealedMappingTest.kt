package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.mapOne
import halotukozak.kettle.mapper.support.objectClass
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.TermPackageArg
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class SealedMappingTest {
    // --- sealed root/intermediate mapping ---

    @Test
    fun `sealed interface with class children maps to a sealed trait with one type-shaped Child per child`() {
        val circle = KClassDecl(
            packageName = PKG,
            simpleName = NES("Circle"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, NES("Shape"))],
        )
        val square = KClassDecl(
            packageName = PKG,
            simpleName = NES("Square"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, NES("Shape"))],
        )
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Circle"))),
                    KSealedSubclass(KTypeRef(PKG, NES("Square"))),
                ],
            ),
        )
        val result = fileWith(PKG, shape, circle, square).mapped()
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .first { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
        classDef.isTrait.shouldBeTrue()
        classDef.isSealed.shouldBeTrue()
        classDef.traitParents shouldEqual listOf(Scala3TypeRef.OBJECT)
        classDef.annotations shouldEqual
            listOf(
                Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Circle")))),
                Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Square")))),
            )
    }

    @Test
    fun `sealed class with a class child maps to a sealed abstract class`() {
        val num = KClassDecl(
            packageName = PKG,
            simpleName = NES("Num"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, NES("Expr")),
        )
        val expr = KClassDecl(
            packageName = PKG,
            simpleName = NES("Expr"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Num")))],
            ),
            isAbstract = true,
        )
        val result = fileWith(PKG, expr, num).mapped()
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .first { it.unit.rootName == NES("Expr") }
            .unit.classDef
            .shouldNotBeNull()
        classDef.isTrait.shouldBeFalse()
        classDef.classParent shouldEqual Scala3TypeRef.OBJECT
        classDef.isSealed.shouldBeTrue()
        classDef.isAbstract.shouldBeTrue()
        classDef.annotations shouldEqual listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Num")))))
    }

    @Test
    fun `an object child produces a term-shaped Child, never a typeArgument`() {
        val loading = KClassDecl(
            packageName = PKG,
            simpleName = NES("Loading"),
            shape = KObject(),
            superInterfaces = [KTypeRef(PKG, NES("Result"))],
        )

        val resultDecl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Result"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Loading")), isObject = true)],
            ),
        )
        val result = fileWith(PKG, resultDecl, loading).mapped()
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .first { it.unit.rootName == NES("Result") }
            .unit.classDef
            .shouldNotBeNull()
        val annotation = classDef.annotations.single()
        annotation.argument shouldEqual TermPackageArg(PKG, NES("Loading"))
    }

    @Test
    fun `an intermediate sealed node gets its own Child list from the same code path`() {
        val leaf = KClassDecl(
            packageName = PKG,
            simpleName = NES("Leaf"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, NES("Nested"))],
        )
        val nested = KClassDecl(
            packageName = PKG,
            simpleName = NES("Nested"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Leaf")))],
            ),
            superInterfaces = [KTypeRef(PKG, NES("Root"))],
        )
        val root = KClassDecl(
            packageName = PKG,
            simpleName = NES("Root"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Nested")))],
            ),
        )
        val result = fileWith(PKG, root, nested, leaf).mapped()
        result.diagnostics.shouldBeEmpty()
        val rootDef = result.units
            .first { it.unit.rootName == NES("Root") }
            .unit.classDef
            .shouldNotBeNull()
        val nestedDef = result.units
            .first { it.unit.rootName == NES("Nested") }
            .unit.classDef
            .shouldNotBeNull()
        rootDef.isSealed.shouldBeTrue()
        rootDef.annotations shouldEqual listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Nested")))))
        nestedDef.isSealed.shouldBeTrue()
        nestedDef.annotations shouldEqual listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Leaf")))))
    }

    @Test
    fun `a sealed decl with no subclasses is unsealed with a no-subclasses diagnostic`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(isSealed = true, sealedSubclasses = []),
        )
        val result = fileWith(PKG, shape).mapped()
        val unit = result.units.single().unit
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
        unit.classDef
            .shouldNotBeNull()
            .annotations
            .shouldBeEmpty()
        result.diagnostics.shouldExist { "no subclasses" in it }
    }

    @Test
    fun `a sealed decl with a non-top-level child is unsealed with an exhaustiveness diagnostic`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Circle")), isTopLevel = false)],
            ),
        )
        val result = fileWith(PKG, shape).mapped()
        val unit = result.units.single().unit
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
        unit.classDef
            .shouldNotBeNull()
            .annotations
            .shouldBeEmpty()
        result.diagnostics.shouldExist { "exhaustiveness" in it }
    }

    @Test
    fun `a non-sealed class maps as a plain class`() {
        val plain = KClassDecl(packageName = PKG, simpleName = NES("Plain"), shape = KPlainClass())
        val unit = mapOne(PKG, plain)
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
        unit.classDef
            .shouldNotBeNull()
            .annotations
            .shouldBeEmpty()
    }

    @Test
    fun `abstract class is not sealed maps with isAbstract true, interface stays isAbstract false`() {
        val abstractThing = KClassDecl(
            packageName = PKG,
            simpleName = NES("AbstractThing"),
            shape = KPlainClass(),
            isAbstract = true,
        )
        val abstractUnit = mapOne(PKG, abstractThing)
        abstractUnit.classDef
            .shouldNotBeNull()
            .isTrait
            .shouldBeFalse()
        abstractUnit.classDef
            .shouldNotBeNull()
            .isAbstract
            .shouldBeTrue()

        val plainInterface = KClassDecl(packageName = PKG, simpleName = NES("PlainInterface"), shape = KInterface())
        val interfaceUnit = mapOne(PKG, plainInterface)
        interfaceUnit.classDef
            .shouldNotBeNull()
            .isTrait
            .shouldBeTrue()
        interfaceUnit.classDef
            .shouldNotBeNull()
            .isAbstract
            .shouldBeFalse()
    }

    @Test
    fun `a sealed hierarchy is unsealed when a top-level child itself fails to map`() {
        // An ordinary applied type (List<Int>) and an ordinary dotted nested-class reference (Outer.Inner)
        // are both representable -- this fixture is top-level Circle failing to map for an unrelated
        // reason (a still-unrepresentable ctor param type), not a nested-position refusal; see the
        // "non-top-level child" test above for that.
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val badChild = KClassDecl(
            packageName = PKG,
            simpleName = NES("Circle"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("things"), nestedType)],
        )
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Circle")))],
            ),
        )
        val result = fileWith(PKG, shape, badChild).mapped()
        val shapeUnit = result.units.first { it.unit.rootName == NES("Shape") }.unit
        shapeUnit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
        shapeUnit.classDef
            .shouldNotBeNull()
            .annotations
            .shouldBeEmpty()
        result.diagnostics.shouldExist { "cannot itself be mapped" in it }
    }

    @Test
    fun `a sealed hierarchy is unsealed when a child is not found anywhere in this module`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Ghost")))],
            ),
        )
        val result = fileWith(PKG, shape).mapped()
        val unit = result.units.single().unit
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
        result.diagnostics.shouldExist { "cannot itself be mapped" in it }
    }

    // --- object subtypes ---

    @Test
    fun `object extending a sealed interface keeps java lang Object as classParent`() {
        val resultIface = KClassDecl(packageName = PKG, simpleName = NES("Result"), shape = KInterface())
        val loading = KClassDecl(
            packageName = PKG,
            simpleName = NES("Loading"),
            shape = KObject(),
            superInterfaces = [KTypeRef(PKG, NES("Result"))],
        )
        val mapped = fileWith(PKG, resultIface, loading).mapped()
        mapped.diagnostics.shouldBeEmpty()
        val loadingClass = mapped.objectClass("Loading")
        loadingClass.classParent shouldEqual Scala3TypeRef.OBJECT
        loadingClass.traitParents shouldEqual listOf(Scala3TypeRef(PKG, NES("Result")))
    }

    @Test
    fun `object extending a sealed class keeps that class as its classParent`() {
        val expr = KClassDecl(packageName = PKG, simpleName = NES("Expr"), shape = KPlainClass())
        val zero = KClassDecl(
            packageName = PKG,
            simpleName = NES("Zero"),
            shape = KObject(),
            superClass = KTypeRef(PKG, NES("Expr")),
        )
        val mapped = fileWith(PKG, expr, zero).mapped()
        mapped.diagnostics.shouldBeEmpty()
        val zeroClass = mapped.objectClass("Zero")
        zeroClass.classParent shouldEqual Scala3TypeRef(PKG, NES("Expr"))
        zeroClass.traitParents
            .shouldBeEmpty()
    }

    @Test
    fun `a plain object with no supertypes still maps classParent to java lang Object`() {
        val solo = KClassDecl(packageName = PKG, simpleName = NES("Solo"), shape = KObject())
        val cls = fileWith(PKG, solo).mapped().objectClass()
        cls.classParent shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `a companion reads its own superClass, not its owner's`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val foo = KClassDecl(
            packageName = PKG,
            simpleName = NES("Foo"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, NES("SomeBase")),
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = listOf(companion),
        )
        val mapped = fileWith(PKG, foo).mapped()
        mapped.diagnostics.shouldBeEmpty()
        val fooUnit = mapped.units.single().unit
        fooUnit.classDef.shouldNotBeNull().classParent shouldEqual Scala3TypeRef(PKG, NES("SomeBase"))
        fooUnit.objectDef.shouldNotBeNull().classParent shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `an object with an unrepresentable superClass produces a diagnostic and maps to null`() {
        // An ordinary applied type (List<Int>) and an ordinary dotted nested-class reference are both
        // representable -- use a nested reference with a non-identifier path segment instead, which stays
        // genuinely unrepresentable.
        val badSuper = KTypeRef(PKG, NES("Outer.9Inner"))
        val badObj = KClassDecl(
            packageName = PKG,
            simpleName = NES("BadObj"),
            shape = KObject(),
            superClass = badSuper,
        )
        val result = fileWith(PKG, badObj).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldExist { "nested-class reference" in it }
    }
}
