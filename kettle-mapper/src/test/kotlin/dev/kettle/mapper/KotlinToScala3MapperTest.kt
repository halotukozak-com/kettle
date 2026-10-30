package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "com.x"

private val ANY_REF = KTypeRef("kotlin", "Any")
private val INT_REF = KTypeRef("kotlin", "Int")

class KotlinToScala3MapperTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = mapModule(fileWith(*classes))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    // -- empty module ---------------------------------------------------------------------------

    @Test
    fun `empty module maps to no units and no diagnostics`() {
        val result = KModule(emptyList()).mapped()
        assertTrue(result.units.isEmpty())
        assertTrue(result.diagnostics.isEmpty())
    }

    // -- classes / interfaces / inheritance ------------------------------------------------------

    @Test
    fun `class with explicit kotlin Any superclass gets java lang Object parent`() {
        val decl = KClassDecl(packageName = PKG, simpleName = "Widget", shape = KPlainClass(), superClass = ANY_REF)
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertFalse(classDef.isTrait)
        assertEquals("java.lang.Object", classDef.classParent!!.dottedName)
        assertTrue(classDef.traitParents.isEmpty())
    }

    @Test
    fun `null superClass means implicit kotlin Any`() {
        val bar = KTypeRef(PKG, "Bar")
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Baz",
                shape = KPlainClass(),
                superClass = null,
                superInterfaces = listOf(bar),
            )
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertEquals("java.lang.Object", classDef.classParent!!.dottedName)
        assertEquals(listOf(Scala3TypeRef(PKG, "Bar")), classDef.traitParents)
    }

    @Test
    fun `interface with no super-interfaces gets synthetic java lang Object trait parent`() {
        val decl =
            KClassDecl(packageName = PKG, simpleName = "Shape", shape = KInterface(), superInterfaces = emptyList())
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertTrue(classDef.isTrait)
        assertNull(classDef.classParent)
        assertEquals(listOf(Scala3TypeRef.OBJECT), classDef.traitParents)
    }

    @Test
    fun `interface with super-interfaces still gets synthetic Object first, then those interfaces`() {
        // A trait extending another trait needs java.lang.Object explicit in its own parents too, or
        // dotc's Erasure phase rejects it with "bad parents".
        val shape = KTypeRef(PKG, "Shape")
        val decl =
            KClassDecl(packageName = PKG, simpleName = "Named", shape = KInterface(), superInterfaces = listOf(shape))
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertEquals(listOf(Scala3TypeRef.OBJECT, Scala3TypeRef(PKG, "Shape")), classDef.traitParents)
    }

    // -- variance ---------------------------------------------------------------------------------

    @Test
    fun `variance maps OUT to COVARIANT, IN to CONTRAVARIANT, INVARIANT stays INVARIANT`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(
                    KTypeParam("A", KVariance.OUT),
                    KTypeParam("B", KVariance.IN),
                    KTypeParam("C", KVariance.INVARIANT),
                ),
            )
        val unit = mapOne(decl)
        val params = unit.classDef!!.typeParams
        assertEquals(Scala3Variance.COVARIANT, params.single { it.name == "A" }.variance)
        assertEquals(Scala3Variance.CONTRAVARIANT, params.single { it.name == "B" }.variance)
        assertEquals(Scala3Variance.INVARIANT, params.single { it.name == "C" }.variance)
    }

    @Test
    fun `type parameter with only kotlin Any upper bound maps to scala Any`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(KTypeParam("A", KVariance.INVARIANT, upperBounds = listOf(ANY_REF))),
            )
        val unit = mapOne(decl)
        assertEquals(
            Scala3TypeRef.ANY,
            unit.classDef!!
                .typeParams
                .single()
                .upperBound,
        )
    }

    @Test
    fun `type parameter with one real upper bound carries it mapped`() {
        val bound = KTypeRef(PKG, "Bar")
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(KTypeParam("A", KVariance.INVARIANT, upperBounds = listOf(bound))),
            )
        val unit = mapOne(decl)
        assertEquals(
            Scala3TypeRef(PKG, "Bar"),
            unit.classDef!!
                .typeParams
                .single()
                .upperBound,
        )
    }

    // A Kotlin `where A : Bar, A : Baz` clause becomes a Scala 3 intersection upper bound (`A <: Bar & Baz`)
    // carried by `Scala3TypeParam.additionalUpperBounds`. The first bound stays in `upperBound`; the rest
    // go in `additionalUpperBounds` in declaration order.
    @Test
    fun `type parameter with two non-Any upper bounds becomes an intersection Scala3TypeParam`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(
                    KTypeParam(
                        "A",
                        KVariance.INVARIANT,
                        upperBounds = listOf(KTypeRef(PKG, "Bar"), KTypeRef(PKG, "Baz")),
                    ),
                ),
            )
        val unit = mapOne(decl)
        val tp = unit.classDef!!.typeParams.single()
        assertEquals(Scala3TypeRef(PKG, "Bar"), tp.upperBound)
        assertEquals(listOf(Scala3TypeRef(PKG, "Baz")), tp.additionalUpperBounds)
    }

    // kotlinc always reorders a multi-bound type parameter's erased bound list so a CLASS bound comes first,
    // regardless of `where`-clause declaration order; interface bounds keep their relative declaration order
    // after it. Here the interface bound is declared FIRST and the class bound SECOND -- the class bound must
    // still end up as `upperBound` (the erasure-driving primary bound), matching real kotlinc, not our
    // mapper's naive source order.
    @Test
    fun `a class bound sorts first regardless of where-clause declaration order, matching kotlinc`() {
        val classBound = KTypeRef(PKG, "Baz", isInterface = false)
        val interfaceBound = KTypeRef(PKG, "Bar", isInterface = true)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(
                    KTypeParam(
                        "A",
                        KVariance.INVARIANT,
                        upperBounds = listOf(interfaceBound, classBound),
                    ),
                ),
            )
        val unit = mapOne(decl)
        val tp = unit.classDef!!.typeParams.single()
        assertEquals(Scala3TypeRef(PKG, "Baz"), tp.upperBound)
        assertEquals(listOf(Scala3TypeRef(PKG, "Bar")), tp.additionalUpperBounds)
    }

    // A multi-bound where one bound is individually unrepresentable is still refused with the propagated
    // per-bound diagnostic (the per-bound `unrepresentableReason` filter above the intersection build is
    // unchanged).
    @Test
    fun `a multi-bound where one bound is unrepresentable is still refused with a located diagnostic`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(
                    KTypeParam(
                        "A",
                        KVariance.INVARIANT,
                        upperBounds = listOf(KTypeRef(PKG, "Bar"), KTypeRef(PKG, "Outer.9Inner")),
                    ),
                ),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("A") && it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // -- objects / companions -----------------------------------------------------------------

    @Test
    fun `standalone object maps to a non-synthetic Scala3ObjectDef`() {
        val decl = KClassDecl(packageName = PKG, simpleName = "Solo", shape = KObject())
        val unit = mapOne(decl)
        assertNull(unit.classDef)
        assertEquals("Solo", unit.objectDef!!.simpleName)
        assertFalse(unit.objectDef!!.isSynthetic)
    }

    @Test
    fun `companion object is renamed to its owner and merged into one unit`() {
        val make = KFunctionDecl("make", INT_REF)
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(make),
            )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Pair",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val unit = result.units.single().unit
        assertEquals("Pair", unit.rootName)
        assertTrue(unit.classDef != null)
        val objectDef = unit.objectDef!!
        assertEquals("Pair", objectDef.simpleName)
        assertNotEquals(
            "Companion",
            objectDef.simpleName,
            "the emitted object must carry the owner's name, not Kotlin's Companion",
        )
        assertTrue(objectDef.methods.any { it.name == "make" })
    }

    // A nested public non-companion CLASS is not refused -- it becomes a nestedClasses entry of the
    // outer's companion object. NestedClassMappingTest covers this in depth; this is the regression guard
    // for the old refusal-based behaviour this class's own tests otherwise pin.
    @Test
    fun `nested public class becomes a companion nestedClasses entry, no diagnostic, no unit of its own`() {
        val nested = KClassDecl(packageName = PKG, simpleName = "Inner", shape = KPlainClass(), superClass = ANY_REF)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(nested),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(1, result.units.size)
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .nestedClasses
                .any { it.simpleName == "Inner" },
        )
        assertTrue(result.units.none { it.unit.rootName == "Inner" })
    }

    // nestedCaseCompanion mirrors mapDataClassCompanion's own isGeneric gating exactly -- the Mirror.Product
    // surface (mirrorParent/mirrorTypeAlias/mirrorMembers) is skipped entirely for a nested generic data
    // class (Either.Left<A>'s own shape: one type parameter), since MirroredMonoType's real TASTY shape for
    // a generic type is unverified. apply/unapply are still synthesized -- only the Mirror surface is
    // gated.
    @Test
    fun `a nested generic data class companion skips the Mirror surface entirely`() {
        val boxed =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(isData = true),
                typeParameters = listOf(KTypeParam("T")),
                primaryConstructorParams = listOf(KValueParam("value", KTypeRef.typeParameter("T"))),
            )
        val container =
            KClassDecl(
                packageName = PKG,
                simpleName = "Container",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(boxed),
            )
        val result = mapModule(fileWith(container))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val unit = result.units.single().unit

        val nestedClass = unit.objectDef!!.nestedClasses.single { it.simpleName == "Box" }
        assertEquals(1, nestedClass.typeParams.size)

        val nestedCompanion = unit.objectDef!!.nestedObjects.single { it.simpleName == "Box" }
        assertTrue(nestedCompanion.traitParents.isEmpty(), "a generic nested companion must not extend Mirror.Product")
        assertTrue(
            nestedCompanion.typeAliases.isEmpty(),
            "a generic nested companion must not declare MirroredMonoType",
        )
        assertTrue(
            nestedCompanion.methods.none { it.name == "fromProduct" },
            "a generic nested companion must not synthesize fromProduct",
        )
        assertTrue(nestedCompanion.methods.any { it.name == "apply" })
        assertTrue(nestedCompanion.methods.any { it.name == "unapply" })
    }

    // -- top-level facade -----------------------------------------------------------------------

    @Test
    fun `top-level functions and properties become one synthetic package facade`() {
        val topFun = KFunctionDecl("topFun", INT_REF)
        val topVal = KPropertyDecl("topVal", INT_REF)
        val module = KModule(
            listOf(
                KFileDecl(
                    PKG,
                    Name("Tops.kt"),
                    topLevelFunctions = listOf(topFun),
                    topLevelProperties = listOf(topVal),
                ),
            ),
        )
        val result = mapModule(module)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val mapped = result.units.single()
        val unit = mapped.unit
        assertEquals($$"Tops$package", unit.rootName)
        assertNull(unit.classDef)
        assertTrue(unit.objectDef!!.isSynthetic)
        assertTrue(unit.objectDef!!.methods.any { it.name == "topFun" })
        assertTrue(unit.objectDef!!.values.any { it.name == "topVal" })
    }

    @Test
    fun `only the package facade unit reports kettleMustCreateRootClassFile true`() {
        val topFun = KFunctionDecl("topFun", INT_REF)
        val decl = KClassDecl(packageName = PKG, simpleName = "Widget", shape = KPlainClass(), superClass = ANY_REF)
        val module = KModule(
            listOf(KFileDecl(PKG, Name("Tops.kt"), classes = listOf(decl), topLevelFunctions = listOf(topFun))),
        )
        val result = mapModule(module)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val facadeUnits = result.units.filter { it.unit.rootName.endsWith($$"$package") }
        val nonFacadeUnits = result.units.filter { !it.unit.rootName.endsWith($$"$package") }
        assertTrue(facadeUnits.isNotEmpty())
        facadeUnits.forEach { assertTrue(it.kettleMustCreateRootClassFile) }
        nonFacadeUnits.forEach { assertFalse(it.kettleMustCreateRootClassFile) }
    }

    @Test
    fun `file whose top-level declarations are all skipped produces no facade unit`() {
        val privateFun = KFunctionDecl("hidden", INT_REF, visibility = KVisibility.PRIVATE)
        val module = KModule(listOf(KFileDecl(PKG, Name("Tops.kt"), topLevelFunctions = listOf(privateFun))))
        val result = mapModule(module)
        assertTrue(result.units.isEmpty())
    }

    // -- skip rules --------------------------------------------------------------------------

    @Test
    fun `non-public class function and property are omitted with no diagnostic`() {
        val privateClass =
            KClassDecl(
                packageName = PKG,
                simpleName = "Hidden",
                shape = KPlainClass(),
                superClass = ANY_REF,
                visibility = KVisibility.INTERNAL,
            )
        val module = fileWith(privateClass)
        val result = mapModule(module)
        assertTrue(result.units.isEmpty())
        assertTrue(result.diagnostics.isEmpty())
    }

    // A function's own type parameters are representable -- mapFunction reuses mapTypeParam, matching the
    // DEFDEF-level TYPEPARAM shape. See AppliedGenericMappingTest for the dedicated unit-level proof.
    @Test
    fun `function with its own type parameters now maps, with the type parameter carried through`() {
        val fn = KFunctionDecl("render", KTypeRef.typeParameter("T"), typeParameters = listOf(KTypeParam("T")))
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == "render" }
        assertEquals(listOf("T"), method.typeParams.map { it.name })
    }

    @Test
    fun `function with an out-of-scope parameter kind is skipped with a diagnostic`() {
        val fn = KFunctionDecl("ext", INT_REF, skippedParameterKinds = listOf("ExtensionReceiver"))
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("ext") && it.contains("ExtensionReceiver") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // An ordinary applied return type (List<Int>) is representable, mapped with its argument intact --
    // see AppliedGenericMappingTest for the dedicated unit-level proof.
    @Test
    fun `function with an applied generic return type now maps, with its argument intact`() {
        val listOfInt = KTypeRef("kotlin.collections", "List", typeArguments = listOf(INT_REF))
        val fn = KFunctionDecl("things", listOfInt)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == "things" }
        assertEquals(listOf(Scala3TypeRef("scala", "Int")), method.returnType.typeArguments)
    }

    // An ordinary dotted nested-class reference (Outer.Inner) is representable -- a nested reference stays
    // refused only when a dot-chain segment is not a plain identifier.
    @Test
    fun `function with a non-identifier nested-class dotted return type is skipped with a diagnostic`() {
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val fn = KFunctionDecl("things", nestedType)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("things") && it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `property with a non-identifier nested-class dotted type is skipped with a diagnostic`() {
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val prop = KPropertyDecl("thing", nestedType)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                properties = listOf(prop),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("thing") && it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `function whose name is not a plain identifier is skipped with a diagnostic`() {
        val fn = KFunctionDecl("not a valid name", INT_REF)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("not a plain identifier") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // An applied superClass/superInterface (Base<Int>) and an ordinary dotted nested-class reference are
    // both representable -- these fixtures use a nested reference with a non-identifier path segment
    // instead, which stays genuinely unrepresentable.
    @Test
    fun `class with unrepresentable superClass is skipped entirely, no unit with a dropped parent`() {
        val nestedSuper = KTypeRef(PKG, "Outer.9Inner")
        val decl = KClassDecl(packageName = PKG, simpleName = "Widget", shape = KPlainClass(), superClass = nestedSuper)
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("Widget") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `class with unrepresentable superInterface is skipped entirely`() {
        val nestedInterface = KTypeRef(PKG, "Outer.9Inner")
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                superInterfaces = listOf(nestedInterface),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.units.isEmpty())
        assertTrue(result.diagnostics.isNotEmpty())
    }

    // -- properties -------------------------------------------------------------------------

    @Test
    fun `mutable property maps to a plain Scala3ValDef, no setter, isMutable not represented`() {
        val prop = KPropertyDecl("count", INT_REF, isMutable = true)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                properties = listOf(prop),
            )
        val unit = mapOne(decl)
        val valDef = unit.classDef!!.values.single()
        assertEquals("count", valDef.name)
        assertEquals(Scala3TypeRef("scala", "Int"), valDef.type)
    }

    // -- isAbstract threading ---------------------------------

    @Test
    fun `mapFunction over an abstract KFunctionDecl produces a Scala3DefDef with isAbstract true`() {
        val fn = KFunctionDecl("render", INT_REF, isAbstract = true)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                isAbstract = true,
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val unit = mapOne(decl)
        val method = unit.classDef!!.methods.single { it.name == "render" }
        assertTrue(method.isAbstract)
    }

    @Test
    fun `mapFunction over a concrete KFunctionDecl produces a Scala3DefDef with isAbstract false`() {
        val fn = KFunctionDecl("render", INT_REF, isAbstract = false)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
            )
        val unit = mapOne(decl)
        val method = unit.classDef!!.methods.single { it.name == "render" }
        assertFalse(method.isAbstract)
    }

    @Test
    fun `mapProperty over an abstract KPropertyDecl produces a Scala3ValDef with isAbstract true`() {
        val prop = KPropertyDecl("tag", INT_REF, isAbstract = true)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                isAbstract = true,
                superClass = ANY_REF,
                properties = listOf(prop),
            )
        val unit = mapOne(decl)
        val valDef = unit.classDef!!.values.single { it.name == "tag" }
        assertTrue(valDef.isAbstract)
    }

    @Test
    fun `mapProperty over a concrete KPropertyDecl produces a Scala3ValDef with isAbstract false`() {
        val prop = KPropertyDecl("tag", INT_REF, isAbstract = false)
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                properties = listOf(prop),
            )
        val unit = mapOne(decl)
        val valDef = unit.classDef!!.values.single { it.name == "tag" }
        assertFalse(valDef.isAbstract)
    }

    @Test
    fun `an abstract function gets a concrete default-argument-overload forwarder but still no operator alias`() {
        // An abstract function with a trailing-defaulted parameter now DOES get an extra, concrete
        // forwarder (DEFARG-04): kotlinc's own shared `$default` static bridge backs it, so no real Kotlin
        // body is needed. An abstract `operator` function still gets no extra symbolic alias, because
        // `OperatorAliasRuntimeBacking` always emits an unconditional `INVOKEVIRTUAL` -- invalid against an
        // interface's own abstract member (needs `INVOKEINTERFACE`), so that stays out of scope.
        val abstractDefaulted = KFunctionDecl(
            "withDefault",
            INT_REF,
            isAbstract = true,
            valueParameters = listOf(KValueParam("a", INT_REF), KValueParam("b", INT_REF, hasDefault = true)),
        )
        val abstractOperator = KFunctionDecl(
            "plus",
            INT_REF,
            isAbstract = true,
            isOperator = true,
            valueParameters = listOf(KValueParam("other", INT_REF)),
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                isAbstract = true,
                superClass = ANY_REF,
                functions = listOf(abstractDefaulted, abstractOperator),
            )
        val unit = mapOne(decl)
        val withDefaultOverloads = unit.classDef!!.methods.filter { it.name == "withDefault" }
        assertEquals(2, withDefaultOverloads.size)
        val fullArity = withDefaultOverloads.single { it.params.size == 2 }
        assertTrue(fullArity.isAbstract, "the full-arity def must stay deferred")
        val reduced = withDefaultOverloads.single { it.params.size == 1 }
        assertFalse(reduced.isAbstract, "the reduced-arity forwarder must be concrete")
        val plusMethods = unit.classDef!!.methods.filter {
            it.name == "plus" || (it.synthesis as? Scala3OperatorAlias)?.realMethodName == Name("plus")
        }
        assertEquals(1, plusMethods.size, "an abstract operator function must get no extra symbolic alias")
        assertTrue(plusMethods.single().isAbstract)
    }

    @Test
    fun `synthesized members - a constructor overload and a default-argument forwarder - keep isAbstract false`() {
        val fn = KFunctionDecl(
            "withDefault",
            INT_REF,
            isAbstract = false,
            valueParameters = listOf(KValueParam("a", INT_REF), KValueParam("b", INT_REF, hasDefault = true)),
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Widget",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(fn),
                primaryConstructorParams = listOf(KValueParam("x", INT_REF, hasDefault = true)),
            )
        val unit = mapOne(decl)
        // the default-argument forwarder (the reduced-arity overload of withDefault)
        val forwarders = unit.classDef!!.methods.filter {
            it.name == "withDefault" &&
                it.synthesis is Scala3DefaultForward
        }
        assertTrue(forwarders.isNotEmpty(), "expected at least one synthesized default-argument forwarder")
        assertTrue(forwarders.all { !it.isAbstract })
        // the synthesized constructor overload (dropping the trailing defaulted ctor param)
        val ctorOverloads = unit.classDef!!.methods.filter {
            it.name == "<init>" && it.synthesis is Scala3DefaultForward
        }
        assertTrue(ctorOverloads.isNotEmpty(), "expected at least one synthesized constructor overload")
        assertTrue(ctorOverloads.all { !it.isAbstract })
    }

    // -- invariants -------------------------------------------------------------------------

    @Test
    fun `every returned unit satisfies model invariants by construction`() {
        val make = KFunctionDecl("make", INT_REF)
        val companion =
            KClassDecl(
                packageName = PKG,
                simpleName = "Companion",
                shape = KObject(isCompanion = true),
                functions = listOf(make),
            )
        val pair =
            KClassDecl(
                packageName = PKG,
                simpleName = "Pair",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(companion),
            )
        val shape = KClassDecl(packageName = PKG, simpleName = "Shape", shape = KInterface())
        val solo = KClassDecl(packageName = PKG, simpleName = "Solo", shape = KObject())
        val topFun = KFunctionDecl("topFun", INT_REF)
        val module = KModule(
            listOf(
                KFileDecl(
                    PKG,
                    Name("Fixture.kt"),
                    classes = listOf(pair, shape, solo),
                    topLevelFunctions = listOf(topFun),
                ),
            ),
        )
        // No exception means every Scala3ClassDef/Scala3ObjectDef/Scala3SourceUnit require() passed.
        val result = mapModule(module)
        assertTrue(result.units.isNotEmpty())
    }
}
