package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3Variance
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
        KModule(listOf(KFileDecl(PKG, "Fixture.kt", classes = classes.toList())))

    private fun mapModule(module: KModule) = KotlinToScala3Mapper().map(module)

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = mapModule(fileWith(*classes))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    // -- empty module ---------------------------------------------------------------------------

    @Test
    fun `empty module maps to no units and no diagnostics`() {
        val result = KotlinToScala3Mapper().map(KModule(emptyList()))
        assertTrue(result.units.isEmpty())
        assertTrue(result.diagnostics.isEmpty())
    }

    // -- classes / interfaces / inheritance ------------------------------------------------------

    @Test
    fun `class with explicit kotlin Any superclass gets java lang Object parent`() {
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF)
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertFalse(classDef.isTrait)
        assertEquals("java.lang.Object", classDef.classParent!!.dottedName)
        assertTrue(classDef.traitParents.isEmpty())
    }

    @Test
    fun `null superClass means implicit kotlin Any`() {
        val bar = KTypeRef(PKG, "Bar")
        val decl = KClassDecl(PKG, "Baz", KDeclKind.CLASS, superClass = null, superInterfaces = listOf(bar))
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertEquals("java.lang.Object", classDef.classParent!!.dottedName)
        assertEquals(listOf(Scala3TypeRef(PKG, "Bar")), classDef.traitParents)
    }

    @Test
    fun `interface with no super-interfaces gets synthetic java lang Object trait parent`() {
        val decl = KClassDecl(PKG, "Shape", KDeclKind.INTERFACE, superInterfaces = emptyList())
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertTrue(classDef.isTrait)
        assertNull(classDef.classParent)
        assertEquals(listOf(Scala3TypeRef.OBJECT), classDef.traitParents)
    }

    @Test
    fun `interface with super-interfaces still gets synthetic Object first, then those interfaces`() {
        // Corrected during 03-08 against a real scalac: a trait extending another trait needs
        // java.lang.Object explicit in its OWN parents too, or dotc's Erasure phase rejects it with
        // "bad parents" -- the "no synthetic Object" assumption this test previously encoded was wrong.
        val shape = KTypeRef(PKG, "Shape")
        val decl = KClassDecl(PKG, "Named", KDeclKind.INTERFACE, superInterfaces = listOf(shape))
        val unit = mapOne(decl)
        val classDef = unit.classDef!!
        assertEquals(listOf(Scala3TypeRef.OBJECT, Scala3TypeRef(PKG, "Shape")), classDef.traitParents)
    }

    // -- variance ---------------------------------------------------------------------------------

    @Test
    fun `variance maps OUT to COVARIANT, IN to CONTRAVARIANT, INVARIANT stays INVARIANT`() {
        val decl =
            KClassDecl(
                PKG,
                "Box",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                typeParameters =
                    listOf(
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
                PKG,
                "Box",
                KDeclKind.CLASS,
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
                PKG,
                "Box",
                KDeclKind.CLASS,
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

    // BOUNDS-01 (Phase 15): a Kotlin `where A : Bar, A : Baz` clause now becomes a Scala 3 intersection
    // upper bound (`A <: Bar & Baz`) carried by `Scala3TypeParam.additionalUpperBounds`, replacing the old
    // `MULTIPLE_UPPER_BOUNDS` refusal. The first bound stays in `upperBound`; the rest go in
    // `additionalUpperBounds` in declaration order.
    @Test
    fun `type parameter with two non-Any upper bounds becomes an intersection Scala3TypeParam`() {
        val decl =
            KClassDecl(
                PKG,
                "Box",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                typeParameters =
                    listOf(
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

    // A multi-bound where ONE bound is individually unrepresentable is still refused with the propagated
    // per-bound diagnostic (the per-bound `unrepresentableReason` filter above the intersection build is
    // unchanged) -- the Phase-12 typealias-bad-target precedent.
    @Test
    fun `a multi-bound where one bound is unrepresentable is still refused with a located diagnostic`() {
        val decl =
            KClassDecl(
                PKG,
                "Box",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                typeParameters =
                    listOf(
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
        val decl = KClassDecl(PKG, "Solo", KDeclKind.OBJECT)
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
                PKG,
                "Companion",
                KDeclKind.OBJECT,
                isCompanion = true,
                functions = listOf(make),
            )
        val decl =
            KClassDecl(
                PKG,
                "Pair",
                KDeclKind.CLASS,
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

    // 08-07: a nested public non-companion CLASS is no longer refused -- it becomes a nestedClasses entry
    // of the outer's companion object. NestedClassMappingTest covers this in depth; this is the regression
    // guard for the OLD refusal-based behaviour this class's own tests otherwise pin.
    @Test
    fun `nested public class becomes a companion nestedClasses entry, no diagnostic, no unit of its own`() {
        val nested = KClassDecl(PKG, "Inner", KDeclKind.CLASS, superClass = ANY_REF)
        val decl =
            KClassDecl(
                PKG,
                "Outer",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                nested = listOf(nested),
            )
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(1, result.units.size)
        assertTrue(result.units.single().unit.objectDef!!.nestedClasses.any { it.simpleName == "Inner" })
        assertTrue(result.units.none { it.unit.rootName == "Inner" })
    }

    // 08-07: nestedCaseCompanion mirrors mapDataClassCompanion's OWN isGeneric gating exactly -- the
    // Mirror.Product surface (mirrorParent/mirrorTypeAlias/mirrorMembers) is skipped ENTIRELY for a nested
    // GENERIC data class (Either.Left<A>'s own shape: one type parameter), since MirroredMonoType's real
    // TASTY shape for a generic type has never been measured against real scalac. apply/unapply are still
    // synthesized -- only the Mirror surface is gated.
    @Test
    fun `a nested generic data class companion skips the Mirror surface entirely`() {
        val boxed =
            KClassDecl(
                PKG,
                "Box",
                KDeclKind.CLASS,
                typeParameters = listOf(KTypeParam("T")),
                isData = true,
                primaryConstructorParams = listOf(KValueParam("value", KTypeRef.typeParameter("T"))),
            )
        val container = KClassDecl(PKG, "Container", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(boxed))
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
        val module =
            KModule(
                listOf(
                    KFileDecl(
                        PKG,
                        "Tops.kt",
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
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF)
        val module =
            KModule(
                listOf(KFileDecl(PKG, "Tops.kt", classes = listOf(decl), topLevelFunctions = listOf(topFun))),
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
        val module = KModule(listOf(KFileDecl(PKG, "Tops.kt", topLevelFunctions = listOf(privateFun))))
        val result = mapModule(module)
        assertTrue(result.units.isEmpty())
    }

    // -- skip rules --------------------------------------------------------------------------

    @Test
    fun `non-public class function and property are omitted with no diagnostic`() {
        val privateClass =
            KClassDecl(
                PKG,
                "Hidden",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                visibility = KVisibility.INTERNAL,
            )
        val module = fileWith(privateClass)
        val result = mapModule(module)
        assertTrue(result.units.isEmpty())
        assertTrue(result.diagnostics.isEmpty())
    }

    // 08-06: a function's own type parameters are now representable -- mapFunction reuses mapTypeParam,
    // matching 08-03's measured DEFDEF-level TYPEPARAM shape. See AppliedGenericMappingTest for the
    // dedicated unit-level proof; this test now pins the widened (no-longer-refused) behavior here too.
    @Test
    fun `function with its own type parameters now maps, with the type parameter carried through`() {
        val fn = KFunctionDecl("render", KTypeRef.typeParameter("T"), typeParameters = listOf(KTypeParam("T")))
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "diagnostics: ${result.diagnostics}")
        val method =
            result.units
                .single()
                .unit.classDef!!
                .methods
                .single { it.name == "render" }
        assertEquals(listOf("T"), method.typeParams.map { it.name })
    }

    @Test
    fun `function with an out-of-scope parameter kind is skipped with a diagnostic`() {
        val fn = KFunctionDecl("ext", INT_REF, skippedParameterKinds = listOf("ExtensionReceiver"))
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("ext") && it.contains("ExtensionReceiver") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // 08-06: an ordinary applied return type (List<Int>) is now representable, mapped with its argument
    // intact -- see AppliedGenericMappingTest for the dedicated unit-level proof.
    @Test
    fun `function with an applied generic return type now maps, with its argument intact`() {
        val listOfInt = KTypeRef("kotlin.collections", "List", typeArguments = listOf(INT_REF))
        val fn = KFunctionDecl("things", listOfInt)
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "diagnostics: ${result.diagnostics}")
        val method =
            result.units
                .single()
                .unit.classDef!!
                .methods
                .single { it.name == "things" }
        assertEquals(listOf(Scala3TypeRef("scala", "Int")), method.returnType.typeArguments)
    }

    // 08-07: an ORDINARY dotted nested-class reference (Outer.Inner) is now representable -- a nested
    // reference stays refused only when a dot-chain segment is not a plain identifier.
    @Test
    fun `function with a non-identifier nested-class dotted return type is skipped with a diagnostic`() {
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val fn = KFunctionDecl("things", nestedType)
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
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
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, properties = listOf(prop))
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("thing") && it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `function whose name is not a plain identifier is skipped with a diagnostic`() {
        val fn = KFunctionDecl("not a valid name", INT_REF)
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
        val result = mapModule(fileWith(decl))
        assertTrue(
            result.diagnostics.any { it.contains("not a plain identifier") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // 08-06 made an applied superClass/superInterface (Base<Int>) representable, and 08-07 made an ORDINARY
    // dotted nested-class reference representable too -- these fixtures use a nested reference with a
    // non-identifier path segment instead, still genuinely unrepresentable in v1.
    @Test
    fun `class with unrepresentable superClass is skipped entirely, no unit with a dropped parent`() {
        val nestedSuper = KTypeRef(PKG, "Outer.9Inner")
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = nestedSuper)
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
                PKG,
                "Widget",
                KDeclKind.CLASS,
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
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, properties = listOf(prop))
        val unit = mapOne(decl)
        val valDef = unit.classDef!!.values.single()
        assertEquals("count", valDef.name)
        assertEquals(Scala3TypeRef("scala", "Int"), valDef.type)
    }

    // -- ABSTRACT-01 (Phase 32, 32-04): isAbstract threading ---------------------------------

    @Test
    fun `mapFunction over an abstract KFunctionDecl produces a Scala3DefDef with isAbstract true`() {
        val fn = KFunctionDecl("render", INT_REF, isAbstract = true)
        val decl =
            KClassDecl(PKG, "Widget", KDeclKind.CLASS, isAbstract = true, superClass = ANY_REF, functions = listOf(fn))
        val unit = mapOne(decl)
        val method = unit.classDef!!.methods.single { it.name == "render" }
        assertTrue(method.isAbstract)
    }

    @Test
    fun `mapFunction over a concrete KFunctionDecl produces a Scala3DefDef with isAbstract false`() {
        val fn = KFunctionDecl("render", INT_REF, isAbstract = false)
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))
        val unit = mapOne(decl)
        val method = unit.classDef!!.methods.single { it.name == "render" }
        assertFalse(method.isAbstract)
    }

    @Test
    fun `mapProperty over an abstract KPropertyDecl produces a Scala3ValDef with isAbstract true`() {
        val prop = KPropertyDecl("tag", INT_REF, isAbstract = true)
        val decl =
            KClassDecl(
                PKG,
                "Widget",
                KDeclKind.CLASS,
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
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, properties = listOf(prop))
        val unit = mapOne(decl)
        val valDef = unit.classDef!!.values.single { it.name == "tag" }
        assertFalse(valDef.isAbstract)
    }

    @Test
    fun `an abstract function still gets no default-argument-overload forwarders and no operator alias`() {
        // Pins the pre-existing `fn.isAbstract` gate (unchanged by ABSTRACT-01's threading): an abstract
        // function with a trailing-defaulted parameter gets NO extra forwarder, and an abstract `operator`
        // function gets NO extra symbolic alias -- both because there is no real body to own one.
        val abstractDefaulted =
            KFunctionDecl(
                "withDefault",
                INT_REF,
                isAbstract = true,
                valueParameters = listOf(KValueParam("a", INT_REF), KValueParam("b", INT_REF, hasDefault = true)),
            )
        val abstractOperator =
            KFunctionDecl(
                "plus",
                INT_REF,
                isAbstract = true,
                isOperator = true,
                valueParameters = listOf(KValueParam("other", INT_REF)),
            )
        val decl =
            KClassDecl(
                PKG,
                "Widget",
                KDeclKind.CLASS,
                isAbstract = true,
                superClass = ANY_REF,
                functions = listOf(abstractDefaulted, abstractOperator),
            )
        val unit = mapOne(decl)
        val withDefaultOverloads = unit.classDef!!.methods.filter { it.name == "withDefault" }
        assertEquals(1, withDefaultOverloads.size)
        assertTrue(withDefaultOverloads.single().isAbstract)
        val plusMethods = unit.classDef!!.methods.filter { it.name == "plus" || it.operatorAlias == "plus" }
        assertEquals(1, plusMethods.size, "an abstract operator function must get no extra symbolic alias")
        assertTrue(plusMethods.single().isAbstract)
    }

    @Test
    fun `synthesized members - a constructor overload and a default-argument forwarder - keep isAbstract false`() {
        val fn =
            KFunctionDecl(
                "withDefault",
                INT_REF,
                isAbstract = false,
                valueParameters = listOf(KValueParam("a", INT_REF), KValueParam("b", INT_REF, hasDefault = true)),
            )
        val decl =
            KClassDecl(
                PKG,
                "Widget",
                KDeclKind.CLASS,
                superClass = ANY_REF,
                functions = listOf(fn),
                primaryConstructorParams = listOf(KValueParam("x", INT_REF, hasDefault = true)),
            )
        val unit = mapOne(decl)
        // the default-argument forwarder (the reduced-arity overload of withDefault)
        val forwarders = unit.classDef!!.methods.filter { it.name == "withDefault" && it.defaultForward != null }
        assertTrue(forwarders.isNotEmpty(), "expected at least one synthesized default-argument forwarder")
        assertTrue(forwarders.all { !it.isAbstract })
        // the synthesized constructor overload (dropping the trailing defaulted ctor param)
        val ctorOverloads = unit.classDef!!.methods.filter { it.name == "<init>" && it.defaultForward != null }
        assertTrue(ctorOverloads.isNotEmpty(), "expected at least one synthesized constructor overload")
        assertTrue(ctorOverloads.all { !it.isAbstract })
    }

    // -- invariants -------------------------------------------------------------------------

    @Test
    fun `every returned unit satisfies model invariants by construction`() {
        val make = KFunctionDecl("make", INT_REF)
        val companion = KClassDecl(PKG, "Companion", KDeclKind.OBJECT, isCompanion = true, functions = listOf(make))
        val pair = KClassDecl(PKG, "Pair", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(companion))
        val shape = KClassDecl(PKG, "Shape", KDeclKind.INTERFACE)
        val solo = KClassDecl(PKG, "Solo", KDeclKind.OBJECT)
        val topFun = KFunctionDecl("topFun", INT_REF)
        val module =
            KModule(
                listOf(
                    KFileDecl(
                        PKG,
                        "Fixture.kt",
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
