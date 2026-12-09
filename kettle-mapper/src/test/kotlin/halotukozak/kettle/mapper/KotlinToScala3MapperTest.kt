package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.mapOne
import halotukozak.kettle.mapper.testing.shouldDeclareMethodNamed
import halotukozak.kettle.mapper.testing.shouldHaveDiagnosticContaining
import halotukozak.kettle.mapper.testing.shouldHaveNoMethodNamed
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("com.x")

class KotlinToScala3MapperTest {
    // -- empty module ---------------------------------------------------------------------------

    @Test
    fun `empty module maps to no units and no diagnostics`() {
        val result = KModule([]).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldBeEmpty()
    }

    // -- classes / interfaces / inheritance ------------------------------------------------------

    @Test
    fun `class with explicit kotlin Any superclass gets java lang Object parent`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val unit = mapOne(PKG, decl)
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isTrait.shouldBeFalse()
        classDef.classParent.shouldNotBeNull().dottedName shouldEqual NES("java.lang.Object")
        classDef.traitParents.shouldBeEmpty()
    }

    @Test
    fun `null superClass means implicit kotlin Any`() {
        val bar = KTypeRef(PKG, NES("Bar"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Baz"),
            shape = KPlainClass(),
            superClass = null,
            superInterfaces = [bar],
        )
        val unit = mapOne(PKG, decl)
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.classParent.shouldNotBeNull().dottedName shouldEqual NES("java.lang.Object")
        classDef.traitParents shouldEqual listOf(Scala3TypeRef(PKG, NES("Bar")))
    }

    @Test
    fun `interface with no super-interfaces gets synthetic java lang Object trait parent`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            shape = KInterface(),
            superInterfaces = [],
        )
        val unit = mapOne(PKG, decl)
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isTrait.shouldBeTrue()
        classDef.classParent.shouldBeNull()
        classDef.traitParents shouldEqual listOf(Scala3TypeRef.OBJECT)
    }

    @Test
    fun `interface with super-interfaces still gets synthetic Object first, then those interfaces`() {
        // A trait extending another trait needs java.lang.Object explicit in its own parents too, or
        // dotc's Erasure phase rejects it with "bad parents".
        val shape = KTypeRef(PKG, NES("Shape"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Named"),
            shape = KInterface(),
            superInterfaces = [shape],
        )
        val unit = mapOne(PKG, decl)
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.traitParents shouldEqual listOf(Scala3TypeRef.OBJECT, Scala3TypeRef(PKG, NES("Shape")))
    }

    // -- variance ---------------------------------------------------------------------------------

    @Test
    fun `variance maps OUT to COVARIANT, IN to CONTRAVARIANT, INVARIANT stays INVARIANT`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [
                KTypeParam(NES("A"), KVariance.OUT),
                KTypeParam(NES("B"), KVariance.IN),
                KTypeParam(NES("C"), KVariance.INVARIANT),
            ],
        )
        val unit = mapOne(PKG, decl)
        val params = unit.classDef.shouldNotBeNull().typeParams
        params.single { it.name == NES("A") }.variance shouldEqual Scala3Variance.COVARIANT
        params.single { it.name == NES("B") }.variance shouldEqual Scala3Variance.CONTRAVARIANT
        params.single { it.name == NES("C") }.variance shouldEqual Scala3Variance.INVARIANT
    }

    @Test
    fun `type parameter with only kotlin Any upper bound maps to scala Any`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(NES("A"), KVariance.INVARIANT, upperBounds = [KTypeRef.ANY])],
        )
        val unit = mapOne(PKG, decl)
        unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single()
            .upperBound shouldEqual Scala3TypeRef.ANY
    }

    @Test
    fun `type parameter with one real upper bound carries it mapped`() {
        val bound = KTypeRef(PKG, NES("Bar"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(NES("A"), KVariance.INVARIANT, upperBounds = [bound])],
        )
        val unit = mapOne(PKG, decl)
        unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single()
            .upperBound shouldEqual Scala3TypeRef(PKG, NES("Bar"))
    }

    // A Kotlin `where A : Bar, A : Baz` clause becomes a Scala 3 intersection upper bound (`A <: Bar & Baz`)
    // carried by `Scala3TypeParam.additionalUpperBounds`. The first bound stays in `upperBound`; the rest
    // go in `additionalUpperBounds` in declaration order.
    @Test
    fun `type parameter with two non-Any upper bounds becomes an intersection Scala3TypeParam`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [
                KTypeParam(
                    NES("A"),
                    KVariance.INVARIANT,
                    upperBounds = [KTypeRef(PKG, NES("Bar")), KTypeRef(PKG, NES("Baz"))],
                ),
            ],
        )
        val unit = mapOne(PKG, decl)
        val tp = unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single()
        tp.upperBound shouldEqual Scala3TypeRef(PKG, NES("Bar"))
        tp.additionalUpperBounds shouldEqual listOf(Scala3TypeRef(PKG, NES("Baz")))
    }

    // kotlinc always reorders a multi-bound type parameter's erased bound list so a CLASS bound comes first,
    // regardless of `where`-clause declaration order; interface bounds keep their relative declaration order
    // after it. Here the interface bound is declared FIRST and the class bound SECOND -- the class bound must
    // still end up as `upperBound` (the erasure-driving primary bound), matching real kotlinc, not our
    // mapper's naive source order.
    @Test
    fun `a class bound sorts first regardless of where-clause declaration order, matching kotlinc`() {
        val classBound = KTypeRef(PKG, NES("Baz"), isInterface = false)
        val interfaceBound = KTypeRef(PKG, NES("Bar"), isInterface = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [
                KTypeParam(
                    NES("A"),
                    KVariance.INVARIANT,
                    upperBounds = [interfaceBound, classBound],
                ),
            ],
        )
        val unit = mapOne(PKG, decl)
        val tp = unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single()
        tp.upperBound shouldEqual Scala3TypeRef(PKG, NES("Baz"))
        tp.additionalUpperBounds shouldEqual listOf(Scala3TypeRef(PKG, NES("Bar")))
    }

    // A multi-bound where one bound is individually unrepresentable is still refused with the propagated
    // per-bound diagnostic (the per-bound `unrepresentableReason` filter above the intersection build is
    // unchanged).
    @Test
    fun `a multi-bound where one bound is unrepresentable is still refused with a located diagnostic`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [
                KTypeParam(
                    NES("A"),
                    KVariance.INVARIANT,
                    upperBounds = [KTypeRef(PKG, NES("Bar")), KTypeRef(PKG, NES("Outer.9Inner"))],
                ),
            ],
        )
        val result = fileWith(PKG, decl).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldHaveDiagnosticContaining("A", "nested-class reference")
    }

    // -- objects / companions -----------------------------------------------------------------

    @Test
    fun `standalone object maps to a class of its own, with no module`() {
        val decl = KClassDecl(packageName = PKG, simpleName = NES("Solo"), shape = KObject())
        val unit = fileWith(PKG, decl)
            .mapped()
            .units
            .first()
            .unit
        unit.objectDef.shouldBeNull()
        val cls = unit.classDef.shouldNotBeNull()
        cls.simpleName shouldEqual NES("Solo")
        cls.isKotlinObject.shouldBeTrue()
    }

    @Test
    fun `companion is renamed to its owner and merged into one unit`() {
        val make = KFunctionDecl(NES("make"), KTypeRef.INT)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [make],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Pair"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = [companion],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single().unit
        unit.rootName shouldEqual NES("Pair")
        unit.classDef.shouldNotBeNull()
        val objectDef = unit.objectDef.shouldNotBeNull()
        objectDef.simpleName shouldEqual NES("Pair")
        objectDef.simpleName shouldNotEqual NES("Companion")
        objectDef.methods shouldDeclareMethodNamed NES("make")
    }

    // A nested public non-companion CLASS is not refused -- it becomes a nestedClasses entry of the
    // outer's companion. NestedClassMappingTest covers this in depth; this is the regression guard
    // for the old refusal-based behaviour this class's own tests otherwise pin.
    @Test
    fun `nested public class becomes a companion nestedClasses entry, no diagnostic, no unit of its own`() {
        val nested = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [nested],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        result.units shouldHaveSize 1
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .shouldExist { it.simpleName == NES("Inner") }
        result.units.filter { it.unit.rootName == NES("Inner") }.shouldBeEmpty()
    }

    // nestedCaseCompanion mirrors mapDataClassCompanion's own isGeneric gating exactly -- the Mirror.Product
    // surface (mirrorParent/mirrorTypeAlias/mirrorMembers) is skipped entirely for a nested generic data
    // class (Either.Left<A>'s own shape: one type parameter), since MirroredMonoType's real TASTY shape for
    // a generic type is unverified. apply/unapply are still synthesized -- only the Mirror surface is
    // gated.
    @Test
    fun `a nested generic data class companion skips the Mirror surface entirely`() {
        val boxed = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(isData = true),
            typeParameters = [KTypeParam(NES("T"))],
            primaryConstructorParams = [
                KValueParam(
                    NES("value"),
                    KTypeRef.typeParameter(NES("T")),
                ),
            ],
        )
        val container = KClassDecl(
            packageName = PKG,
            simpleName = NES("Container"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [boxed],
        )
        val result = fileWith(PKG, container).mapped()
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single().unit

        val nestedClass = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Box") }
        nestedClass.typeParams shouldHaveSize 1

        val nestedCompanion = unit.objectDef
            .shouldNotBeNull()
            .nestedObjects
            .single { it.simpleName == NES("Box") }
        nestedCompanion.traitParents.shouldBeEmpty()
        nestedCompanion.typeAliases.shouldBeEmpty()
        nestedCompanion.methods shouldHaveNoMethodNamed NES("fromProduct")
        nestedCompanion.methods shouldDeclareMethodNamed NES("apply")
        nestedCompanion.methods shouldDeclareMethodNamed NES("unapply")
    }

    // -- top-level facade -----------------------------------------------------------------------

    @Test
    fun `top-level functions and properties become one synthetic package facade`() {
        val topFun = KFunctionDecl(NES("topFun"), KTypeRef.INT)
        val topVal = KPropertyDecl(NES("topVal"), KTypeRef.INT)
        val module = KModule(
            [
                KFileDecl(
                    PKG,
                    NES("Tops.kt"),
                    topLevelFunctions = [topFun],
                    topLevelProperties = [topVal],
                ),
            ],
        )
        val result = module.mapped()
        result.diagnostics.shouldBeEmpty()
        val mapped = result.units.single()
        val unit = mapped.unit
        unit.rootName shouldEqual NES($$"Tops$package")
        unit.classDef.shouldBeNull()
        unit.objectDef
            .shouldNotBeNull()
            .isSynthetic
            .shouldBeTrue()
        unit.objectDef.shouldNotBeNull().methods shouldDeclareMethodNamed NES("topFun")
        unit.objectDef
            .shouldNotBeNull()
            .values
            .shouldExist { it.name == NES("topVal") }
    }

    @Test
    fun `only the package facade unit reports kettleMustCreateRootClassFile true`() {
        val topFun = KFunctionDecl(NES("topFun"), KTypeRef.INT)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val module = KModule(
            [KFileDecl(PKG, NES("Tops.kt"), classes = [decl], topLevelFunctions = [topFun])],
        )
        val result = module.mapped()
        result.diagnostics.shouldBeEmpty()
        val facadeUnits = result.units.filter {
            it.unit.rootName
                .toString()
                .endsWith($$"$package")
        }
        val nonFacadeUnits = result.units.filter {
            !it.unit.rootName
                .toString()
                .endsWith($$"$package")
        }
        facadeUnits.shouldNotBeEmpty()
        facadeUnits.forAll { it.kettleMustCreateRootClassFile.shouldBeTrue() }
        nonFacadeUnits.forAll { it.kettleMustCreateRootClassFile.shouldBeFalse() }
    }

    @Test
    fun `file whose top-level declarations are all skipped produces no facade unit`() {
        val privateFun = KFunctionDecl(NES("hidden"), KTypeRef.INT, visibility = KVisibility.PRIVATE)
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [privateFun])])
        val result = module.mapped()
        result.units.shouldBeEmpty()
    }

    // -- skip rules --------------------------------------------------------------------------

    @Test
    fun `non-public class function and property are omitted with no diagnostic`() {
        val privateClass = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            visibility = KVisibility.INTERNAL,
        )
        val module = fileWith(PKG, privateClass)
        val result = module.mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldBeEmpty()
    }

    // A function's own type parameters are representable -- mapFunction reuses mapTypeParam, matching the
    // DEFDEF-level TYPEPARAM shape. See AppliedGenericMappingTest for the dedicated unit-level proof.
    @Test
    fun `function with its own type parameters now maps, with the type parameter carried through`() {
        val fn = KFunctionDecl(
            NES("render"),
            KTypeRef.typeParameter(NES("T")),
            typeParameters = [KTypeParam(NES("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("render") }
        method.typeParams.map { it.name } shouldEqual listOf(NES("T"))
    }

    // An ordinary applied return type (List<Int>) is representable, mapped with its argument intact --
    // see AppliedGenericMappingTest for the dedicated unit-level proof.
    @Test
    fun `function with an applied generic return type now maps, with its argument intact`() {
        val listOfInt = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.INT])
        val fn = KFunctionDecl(NES("things"), listOfInt)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("things") }
        method.returnType.typeArguments shouldEqual listOf(Scala3TypeRef.INT)
    }

    // An ordinary dotted nested-class reference (Outer.Inner) is representable -- a nested reference stays
    // refused only when a dot-chain segment is not a plain identifier.
    @Test
    fun `function with a non-identifier nested-class dotted return type is skipped with a diagnostic`() {
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val fn = KFunctionDecl(NES("things"), nestedType)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldHaveDiagnosticContaining("things", "nested-class reference")
    }

    @Test
    fun `property with a non-identifier nested-class dotted type is skipped with a diagnostic`() {
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val prop = KPropertyDecl(NES("thing"), nestedType)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            properties = [prop],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldHaveDiagnosticContaining("thing", "nested-class reference")
    }

    @Test
    fun `function whose name is not a plain identifier maps under its own name`() {
        val fn = KFunctionDecl(NES("not a valid name"), KTypeRef.INT)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual listOf("not a valid name")
    }

    // An applied superClass/superInterface (Base<Int>) and an ordinary dotted nested-class reference are
    // both representable -- these fixtures use a nested reference with a non-identifier path segment
    // instead, which stays genuinely unrepresentable.
    @Test
    fun `class with unrepresentable superClass is skipped entirely, no unit with a dropped parent`() {
        val nestedSuper = KTypeRef(PKG, NES("Outer.9Inner"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = nestedSuper,
        )
        val result = fileWith(PKG, decl).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldHaveDiagnosticContaining("Widget")
    }

    @Test
    fun `class with unrepresentable superInterface is skipped entirely`() {
        val nestedInterface = KTypeRef(PKG, NES("Outer.9Inner"))
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            superInterfaces = [nestedInterface],
        )
        val result = fileWith(PKG, decl).mapped()
        result.units.shouldBeEmpty()
        result.diagnostics.shouldNotBeEmpty()
    }

    // -- properties -------------------------------------------------------------------------

    @Test
    fun `mutable property maps to a plain Scala3ValDef, no setter, isMutable not represented`() {
        val prop = KPropertyDecl(NES("count"), KTypeRef.INT, isMutable = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            properties = [prop],
        )
        val unit = mapOne(PKG, decl)
        val valDef = unit.classDef
            .shouldNotBeNull()
            .values
            .single()
        valDef.name.toString() shouldEqual "count"
        valDef.type shouldEqual Scala3TypeRef.INT
    }

    // -- isAbstract threading ---------------------------------

    @Test
    fun `mapFunction over an abstract KFunctionDecl produces a Scala3DefDef with isAbstract true`() {
        val fn = KFunctionDecl(NES("render"), KTypeRef.INT, isAbstract = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            isAbstract = true,
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val unit = mapOne(PKG, decl)
        val method = unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("render") }
        method.isAbstract.shouldBeTrue()
    }

    @Test
    fun `mapFunction over a concrete KFunctionDecl produces a Scala3DefDef with isAbstract false`() {
        val fn = KFunctionDecl(NES("render"), KTypeRef.INT, isAbstract = false)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )
        val unit = mapOne(PKG, decl)
        val method = unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("render") }
        method.isAbstract.shouldBeFalse()
    }

    @Test
    fun `mapProperty over an abstract KPropertyDecl produces a Scala3ValDef with isAbstract true`() {
        val prop = KPropertyDecl(NES("tag"), KTypeRef.INT, isAbstract = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            isAbstract = true,
            superClass = KTypeRef.ANY,
            properties = [prop],
        )
        val unit = mapOne(PKG, decl)
        val valDef = unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("tag") }
        valDef.isAbstract.shouldBeTrue()
    }

    @Test
    fun `mapProperty over a concrete KPropertyDecl produces a Scala3ValDef with isAbstract false`() {
        val prop = KPropertyDecl(NES("tag"), KTypeRef.INT, isAbstract = false)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            properties = [prop],
        )
        val unit = mapOne(PKG, decl)
        val valDef = unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("tag") }
        valDef.isAbstract.shouldBeFalse()
    }

    @Test
    fun `an abstract function gets a concrete default-argument-overload forwarder but still no operator alias`() {
        // An abstract function with a trailing-defaulted parameter now DOES get an extra, concrete
        // forwarder: kotlinc's own shared `$default` static bridge backs it, so no real Kotlin
        // body is needed. An abstract `operator` function still gets no extra symbolic alias, because
        // `OperatorAliasRuntimeBacking` always emits an unconditional `INVOKEVIRTUAL` -- invalid against an
        // interface's own abstract member (needs `INVOKEINTERFACE`), so that stays out of scope.
        val abstractDefaulted = KFunctionDecl(
            NES("withDefault"),
            KTypeRef.INT,
            isAbstract = true,
            valueParameters = [
                KValueParam(
                    NES("a"),
                    KTypeRef.INT,
                ),
                KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val abstractOperator = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            isAbstract = true,
            isOperator = true,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT)],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            isAbstract = true,
            superClass = KTypeRef.ANY,
            functions = [abstractDefaulted, abstractOperator],
        )
        val unit = mapOne(PKG, decl)
        val withDefaultOverloads = unit.classDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("withDefault") }
        withDefaultOverloads shouldHaveSize 2
        val fullArity = withDefaultOverloads.single { it.params.size == 2 }
        fullArity.isAbstract.shouldBeTrue()
        val reduced = withDefaultOverloads.single { it.params.size == 1 }
        reduced.isAbstract.shouldBeFalse()
        val plusMethods = unit.classDef.shouldNotBeNull().methods.filter {
            it.name == NES("plus") ||
                (it.synthesis as? Scala3OperatorAlias)?.realMethodName == NES("plus")
        }
        plusMethods shouldHaveSize 1
        plusMethods.single().isAbstract.shouldBeTrue()
    }

    @Test
    fun `synthesized members - a constructor overload and a default-argument forwarder - keep isAbstract false`() {
        val fn = KFunctionDecl(
            NES("withDefault"),
            KTypeRef.INT,
            isAbstract = false,
            valueParameters = [
                KValueParam(
                    NES("a"),
                    KTypeRef.INT,
                ),
                KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
            primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
        )
        val unit = mapOne(PKG, decl)
        // the default-argument forwarder (the reduced-arity overload of withDefault)
        val forwarders = unit.classDef.shouldNotBeNull().methods.filter {
            it.name == NES("withDefault") &&
                it.synthesis is Scala3DefaultForward
        }
        forwarders.shouldNotBeEmpty()
        forwarders.filter { it.isAbstract }.shouldBeEmpty()
        // the synthesized constructor overload (dropping the trailing defaulted ctor param)
        val ctorOverloads = unit.classDef.shouldNotBeNull().methods.filter {
            it.name == NES("<init>") && it.synthesis is Scala3DefaultForward
        }
        ctorOverloads.shouldNotBeEmpty()
        ctorOverloads.filter { it.isAbstract }.shouldBeEmpty()
    }

    // -- invariants -------------------------------------------------------------------------

    @Test
    fun `every returned unit satisfies model invariants by construction`() {
        val make = KFunctionDecl(NES("make"), KTypeRef.INT)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [make],
        )
        val pair = KClassDecl(
            packageName = PKG,
            simpleName = NES("Pair"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )
        val shape = KClassDecl(packageName = PKG, simpleName = NES("Shape"), shape = KInterface())
        val solo = KClassDecl(packageName = PKG, simpleName = NES("Solo"), shape = KObject())
        val topFun = KFunctionDecl(NES("topFun"), KTypeRef.INT)
        val module = KModule(
            [
                KFileDecl(
                    PKG,
                    NES("Fixture.kt"),
                    classes = [pair, shape, solo],
                    topLevelFunctions = [topFun],
                ),
            ],
        )
        // No exception means every Scala3ClassDef/Scala3ObjectDef/Scala3SourceUnit require() passed.
        val result = module.mapped()
        result.units.shouldNotBeEmpty()
    }
}
