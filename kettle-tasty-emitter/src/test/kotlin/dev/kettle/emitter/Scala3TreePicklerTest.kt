package dev.kettle.emitter

import dev.kettle.emitter.Scala3TreePicklerTest.BOX_UNIT
import dev.kettle.emitter.Scala3TreePicklerTest.GBOX_UNIT
import dev.kettle.emitter.Scala3TreePicklerTest.GOLDEN_BOX_ASTS
import dev.kettle.emitter.Scala3TreePicklerTest.GOLDEN_GENERIC_CTOR_ASTS
import dev.kettle.emitter.Scala3TreePicklerTest.SOLO
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3EnumRoot
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3PlainClass
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.model.scala3.TermPackageArg
import dev.kettle.model.scala3.TypeArg
import dev.kettle.util.Name
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden bytes plus structural assertions against the measured shapes.
 *
 * Every assertion is a structural one over [AstDecoder]'s decoded tree rather than a raw byte diff, per
 * the plan's own instruction to keep failure output readable.
 */
class Scala3TreePicklerTest {
    private fun pickle(unit: Scala3SourceUnit): Pair<ByteArray, NameTableWriter> {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        return asts to names
    }

    /** The TYPEDEF -> TEMPLATE node of [asts]'s single class. */
    private fun templateOf(asts: ByteArray): AstNode {
        val root = AstDecoder.decode(asts).single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return typedef.children.first { it.tag == TastyFormat.TEMPLATE() }
    }

    private fun typedefOf(asts: ByteArray): AstNode {
        val root = AstDecoder.decode(asts).single()
        return root.children.first { it.tag == TastyFormat.TYPEDEF() }
    }

    // ---- golden bytes -------------------------------------------------------------------------

    @Test
    fun `pickling the golden Box unit returns exactly the measured 88 ASTs bytes`() {
        val (asts, names) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) {
            "expected golden Box bytes, got:\n" + AstDecoder.render(asts)
        }
        assertEquals(19, names.size) { "expected 19 name-table entries, got ${names.size}" }
    }

    @Test
    fun `every produced section decodes structurally sound and starts with PACKAGE`() {
        val (asts, _) = pickle(BOX_UNIT)
        val decoded = AstDecoder.decode(asts) // AstDecoder itself throws on a declared-length mismatch
        assertEquals(1, decoded.size)
        assertEquals(TastyFormat.PACKAGE(), decoded.single().tag)
    }

    // ---- trait / mixin shapes ------------------------------------------------------------------

    @Test
    fun `a trait pickles a bare parent, no APPLY, and a TRAIT flag`() {
        val shape = Scala3ClassDef(PKG, Name("Shape"), kind = Scala3Trait, traitParents = [Scala3TypeRef.OBJECT])
        val unit = Scala3SourceUnit(PKG, Name("Shape"), classDef = shape)
        val (asts, _) = pickle(unit)

        val tags = AstDecoder.tags(asts)
        assertFalse(tags.contains(TastyFormat.APPLY())) { AstDecoder.render(asts) }
        assertTrue(tags.contains(TastyFormat.TRAIT())) { AstDecoder.render(asts) }
        assertEquals(TastyFormat.TYPEREF(), templateOf(asts).children.first().tag) { AstDecoder.render(asts) }
    }

    @Test
    fun `a class with a class parent and two mixins pickles APPLY then two IDENTtpt in order`() {
        val base = Scala3TypeRef(PKG, Name("Base"))
        val m1 = Scala3TypeRef(PKG, Name("M1"))
        val m2 = Scala3TypeRef(PKG, Name("M2"))
        val cls = Scala3ClassDef(PKG, Name("Multi"), classParent = base, traitParents = [m1, m2])
        val unit = Scala3SourceUnit(PKG, Name("Multi"), classDef = cls)
        val (asts, _) = pickle(unit)

        val childTags = templateOf(asts).children.map { it.tag }
        assertEquals(
            listOf(TastyFormat.APPLY(), TastyFormat.IDENTtpt(), TastyFormat.IDENTtpt(), TastyFormat.DEFDEF()),
            childTags,
        ) { AstDecoder.render(asts) }
    }

    // ---- variance --------------------------------------------------------------------------

    @Test
    fun `COVARIANT CONTRAVARIANT and INVARIANT differ by exactly one tag and only the named two are emitted`() {
        fun varianceUnit(name: String, variance: Scala3Variance) = Scala3SourceUnit(
            PKG,
            Name(name),
            classDef = Scala3ClassDef(
                PKG,
                Name(name),
                typeParams = [Scala3TypeParam(Name("A"), variance)],
                classParent = Scala3TypeRef.OBJECT,
            ),
        )

        val (cov, _) = pickle(varianceUnit("Cov", Scala3Variance.COVARIANT))
        val (contra, _) = pickle(varianceUnit("Contra", Scala3Variance.CONTRAVARIANT))
        val (inv, _) = pickle(varianceUnit("Inv", Scala3Variance.INVARIANT))

        val invSize = AstDecoder.tags(inv).size
        assertEquals(invSize + 1, AstDecoder.tags(cov).size)
        assertEquals(invSize + 1, AstDecoder.tags(contra).size)

        assertTrue(AstDecoder.tags(cov).contains(TastyFormat.COVARIANT()))
        assertTrue(AstDecoder.tags(contra).contains(TastyFormat.CONTRAVARIANT()))
        assertFalse(AstDecoder.tags(inv).contains(TastyFormat.COVARIANT()))
        assertFalse(AstDecoder.tags(inv).contains(TastyFormat.CONTRAVARIANT()))
    }

    // ---- parameter clauses ------------------------------------------------------------------

    /** The second DEFDEF under the class's TEMPLATE — index 0 is always the primary constructor. */
    private fun methodDefDef(asts: ByteArray): AstNode = templateOf(asts).children.filter {
        it.tag == TastyFormat.DEFDEF()
    }[1]

    @Test
    fun `a method with no parameter clause emits neither EMPTYCLAUSE nor PARAM`() {
        val method = Scala3DefDef(Name("name"), Scala3TypeRef.UNIT, hasParamClause = false)
        val (asts, _) = pickle(unitWithMethod("NoClause", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertFalse(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.PARAM())) { AstDecoder.render(asts) }
    }

    @Test
    fun `a method with an empty parameter clause emits exactly one EMPTYCLAUSE and no PARAM`() {
        val method = Scala3DefDef(Name("empty"), Scala3TypeRef.UNIT, hasParamClause = true)
        val (asts, _) = pickle(unitWithMethod("EmptyClause", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertTrue(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.PARAM())) { AstDecoder.render(asts) }
    }

    @Test
    fun `a method with parameters emits one PARAM per parameter and no EMPTYCLAUSE`() {
        val method = Scala3DefDef(
            Name("withParams"),
            Scala3TypeRef.UNIT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.UNIT), Scala3Param(Name("y"), Scala3TypeRef.UNIT)],
        )
        val (asts, _) = pickle(unitWithMethod("WithParams", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertEquals(2, childTags.count { it == TastyFormat.PARAM() }) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
    }

    /**
     * The byte-level link between `ArrowShapeGroundTruthTest`'s real-scalac measurement and
     * `defDef()`'s own production code. A method-level TYPEPARAM must be the FIRST DEFDEF child (before any
     * PARAM clause) and its own flag shape must match `constructorLevelTypeParam`'s exactly -- if this
     * test ever fails after a `defDef()` edit, the pickler drifted from the measured shape, not this test.
     */
    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()

        fun visit(n: AstNode) {
            into += n.tag
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    @Test
    fun `a method-level TYPEPARAM matches ArrowShapeGroundTruthTest's measured shape and is the first DEFDEF child`() {
        val method = Scala3DefDef(
            Name("identity"),
            Scala3TypeRef.typeParam(Name("A")),
            typeParams = listOf(Scala3TypeParam(Name("A"))),
            params = listOf(Scala3Param(Name("a"), Scala3TypeRef.typeParam(Name("A")))),
        )
        val (asts, _) = pickle(unitWithMethod("Poly", method))
        val defDef = methodDefDef(asts)
        val typeParam = defDef.child(TastyFormat.TYPEPARAM())!!
        // ArrowShapeGroundTruthTest.METHOD_TYPEPARAM_TAGS was measured from real scalac output, where the
        // "scala" package qualifier for Nothing/Any is ALREADY interned by an earlier sibling node, so real
        // dotc writes a SHAREDtype back-reference there. This TYPEPARAM node's own bounds never need
        // address bookkeeping (unlike a REFERENCE to the type parameter itself -- see defDef()'s own KDoc
        // for the one narrow exception) -- Scala3TreePickler always writes the referenced node out
        // again BY NAME here instead, i.e. a fresh TERMREFpkg. The two forms are the SAME semantic shape
        // under this project's own established substitution rule, so the expected tags here are the
        // measured ones with that one substitution applied.
        val expectedKettleShape = ArrowShapeGroundTruthTest.METHOD_TYPEPARAM_TAGS.map {
            if (it == TastyFormat.SHAREDtype()) TastyFormat.TERMREFpkg() else it
        }
        assertEquals(
            expectedKettleShape,
            flatTags(typeParam),
            "identity's TYPEPARAM shape drifted from the real-scalac measurement:\n" + AstDecoder.render(asts),
        )
        assertEquals(
            0,
            defDef.children.indexOf(typeParam),
            "TYPEPARAM must be the first DEFDEF child, before the PARAM clause:\n" + AstDecoder.render(asts),
        )
    }

    /**
     * The address-bookkeeping mechanism itself (`Picked`/`Patch`/`resolvePatches`, private to
     * `defDef()`) is proven correct by `AppliedGenericShapeAcceptanceTest` against REAL scalac -- a wrong
     * address there doesn't just decode oddly, it hard-fails the compile (`[E046] Cyclic Error`), which is
     * exactly the failure this mechanism's first draft hit and was fixed against. This structural test adds
     * a narrower, pickler-only regression: TWO independent generic methods, each declaring its OWN "A",
     * must both pickle without exception (labels are per-`defDef()`-call, so a naive shared/global label
     * map would either collide or leak an address from one method into the other) and each decode a
     * well-formed self-referencing PARAM/return-type shape (`AstDecoder.decode` itself throws on any
     * declared-length/content mismatch, which a wrong TEMPLATE/TYPEDEF/PACKAGE-level patch offset would
     * likely produce).
     */
    @Test
    fun `two independent generic methods each keep their own type-parameter self-reference, no cross-contamination`() {
        val identity = Scala3DefDef(
            Name("identity"),
            Scala3TypeRef.typeParam(Name("A")),
            typeParams = [Scala3TypeParam(Name("A"))],
            params = [Scala3Param(Name("a"), Scala3TypeRef.typeParam(Name("A")))],
        )
        val wrap = Scala3DefDef(
            Name("wrap"),
            Scala3TypeRef(Name("kettle.sample"), Name("Box"), typeArguments = [Scala3TypeRef.typeParam(Name("A"))]),
            typeParams = [Scala3TypeParam(Name("A"))],
            params = [Scala3Param(Name("a"), Scala3TypeRef.typeParam(Name("A")))],
        )
        val unit = Scala3SourceUnit(
            PKG,
            Name("Poly"),
            classDef = Scala3ClassDef(
                PKG,
                Name("Poly"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [identity, wrap],
            ),
        )
        val (asts, names) = pickled(unit)
        val decoded = AstDecoder.decode(asts, names) // throws on any declared-length/content mismatch

        val root = decoded.single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        val template = typedef.children.first { it.tag == TastyFormat.TEMPLATE() }
        val defDefs = template.children.filter { it.tag == TastyFormat.DEFDEF() }
        val identityDefDef = defDefs.single { it.name == "identity" }
        val wrapDefDef = defDefs.single { it.name == "wrap" }

        // Each own TYPEPARAM is the first child, each own PARAM/return type carries a TYPEREFdirect.
        for (defDef in [identityDefDef, wrapDefDef]) {
            assertEquals(TastyFormat.TYPEPARAM(), defDef.children.first().tag) { AstDecoder.render(asts, names) }
            val param = defDef.child(TastyFormat.PARAM())!!
            assertTrue(flatTags(param).contains(TastyFormat.TYPEREFdirect())) { AstDecoder.render(asts, names) }
        }
        assertTrue(decoded.isNotEmpty())
    }

    private fun unitWithMethod(className: String, method: Scala3DefDef): Scala3SourceUnit = Scala3SourceUnit(
        PKG,
        Name(className),
        classDef = Scala3ClassDef(PKG, Name(className), classParent = Scala3TypeRef.OBJECT, methods = [method]),
    )

    // ---- extension methods --------------------------------------------------------------------

    private fun unitWithObjectMethods(objectName: String, methods: List<Scala3DefDef>): Scala3SourceUnit =
        Scala3SourceUnit(
            PKG,
            Name(objectName),
            objectDef = Scala3ObjectDef(PKG, Name(objectName), methods = methods),
        )

    /** The single module-class TEMPLATE of [asts]'s only object. */
    private fun soleModuleClassTemplateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return moduleClass.child(TastyFormat.TEMPLATE())!!
    }

    /** The parameter-clause marker tags of a DEFDEF, in written order: PARAM, EMPTYCLAUSE, SPLITCLAUSE only. */
    private fun AstNode.clauseTags(): List<Int> = children
        .map { it.tag }
        .filter {
            it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() || it == TastyFormat.SPLITCLAUSE()
        }

    @Test
    fun `an extension with a receiver and no own params pickles the zero-own-params clause shape with EXTENSION last`() {
        val boxRef = Scala3TypeRef(PKG, Name("Box"))
        val method = Scala3DefDef(Name("double"), INT, receiverParam = Scala3Param(Name("self"), boxRef))
        val (asts, names) = pickled(unitWithObjectMethods("DoubleExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "double" }

        assertEquals(
            ExtensionGroundTruthTest.EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS,
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        assertEquals(ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG, defDefNode.children.last().tag) {
            AstDecoder.render(asts, names)
        }
        val receiverParam = defDefNode.children.first { it.tag == TastyFormat.PARAM() }
        assertEquals("self", receiverParam.name)
        assertEquals("Box", receiverParam.child(TastyFormat.TYPEREF())?.name) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an extension with a receiver and one own param pickles PARAM SPLITCLAUSE PARAM with receiver first`() {
        val boxRef = Scala3TypeRef(PKG, Name("Box"))
        val method = Scala3DefDef(
            Name("plus"),
            INT,
            receiverParam = Scala3Param(Name("self"), boxRef),
            params = [Scala3Param(Name("n"), INT)],
        )
        val (asts, names) = pickled(unitWithObjectMethods("PlusExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "plus" }

        assertEquals(
            ExtensionGroundTruthTest.EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS,
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(listOf("self", "n"), params.map { it.name }) { AstDecoder.render(asts, names) }
        assertEquals(ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG, defDefNode.children.last().tag) {
            AstDecoder.render(asts, names)
        }
    }

    @Test
    fun `the EXTENSION byte is written after the return-type tree, not before it`() {
        val boxRef = Scala3TypeRef(PKG, Name("Box"))
        val method = Scala3DefDef(Name("double"), INT, receiverParam = Scala3Param(Name("self"), boxRef))
        val (asts, names) = pickled(unitWithObjectMethods("DoubleExt2", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "double" }

        assertEquals(ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG, defDefNode.children.last().tag)
        val secondToLast = defDefNode.children[defDefNode.children.size - 2]
        assertTrue(
            secondToLast.tag != TastyFormat.PARAM() &&
                secondToLast.tag != TastyFormat.EMPTYCLAUSE() &&
                secondToLast.tag != TastyFormat.SPLITCLAUSE(),
            "expected the return-type tree between the last clause marker and EXTENSION, found tag ${secondToLast.tag}",
        )
    }

    @Test
    fun `a method with no receiverParam emits zero EXTENSION and zero SPLITCLAUSE bytes`() {
        val method = Scala3DefDef(Name("plain"), INT, params = [Scala3Param(Name("n"), INT)])
        val (asts, _) = pickled(unitWithObjectMethods("PlainExt", [method]))
        val tags = AstDecoder.tags(asts)
        assertFalse(tags.contains(TastyFormat.EXTENSION())) { AstDecoder.render(asts) }
        assertFalse(tags.contains(TastyFormat.SPLITCLAUSE())) { AstDecoder.render(asts) }
    }

    @Test
    fun `two same-named extension methods on different receiver types pickle as independent DEFDEFs each with its own receiver and EXTENSION`() {
        val boxRef = Scala3TypeRef(PKG, Name("Box"))
        val moneyRef = Scala3TypeRef(PKG, Name("Money"))
        val onBox = Scala3DefDef(Name("describe"), STRING, receiverParam = Scala3Param(Name("self"), boxRef))
        val onMoney = Scala3DefDef(Name("describe"), STRING, receiverParam = Scala3Param(Name("self"), moneyRef))
        val (asts, names) = pickled(unitWithObjectMethods("DescribeExt", [onBox, onMoney]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefs = template.children.filter { it.tag == TastyFormat.DEFDEF() && it.name == "describe" }

        assertEquals(2, defDefs.size) { AstDecoder.render(asts, names) }
        defDefs.forEach { d ->
            assertEquals(ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG, d.children.last().tag) {
                AstDecoder.render(asts, names)
            }
            assertEquals(1, d.children.count { it.tag == TastyFormat.PARAM() }) { AstDecoder.render(asts, names) }
        }
        val receiverTypeNames = defDefs.map { d ->
            d.children
                .first { it.tag == TastyFormat.PARAM() }
                .child(TastyFormat.TYPEREF())
                ?.name
        }
        assertEquals(listOf("Box", "Money"), receiverTypeNames) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after extension support was added`() {
        val (asts, names) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) { "expected golden Box bytes, got:\n" + AstDecoder.render(asts) }
        assertEquals(19, names.size)
    }

    @Test
    fun `SOLO_PRE_ENUM_ASTS is still byte-identical after extension support was added`() {
        val (asts, _) = pickle(SOLO)
        assertArrayEquals(SOLO_PRE_ENUM_ASTS, asts) { AstDecoder.render(asts) }
    }

    // ---- contextual (using) clauses -----------------------------------------------------------

    /** The flag tag bytes a PARAM node carries as trailing children (GIVEN, etc.), in written order. */
    private fun AstNode.paramFlagTags(): List<Int> = children.map { it.tag }.filter { it == TastyFormat.GIVEN() }

    @Test
    fun `a using-only method pickles PARAM EMPTYCLAUSE with GIVEN on the sole PARAM`() {
        val method = Scala3DefDef(
            Name("greetUsing"),
            STRING,
            contextParams = [Scala3Param(Name("logger"), COLOR_REF)],
            params = [],
            hasParamClause = true,
        )
        val (asts, names) = pickled(unitWithObjectMethods("GreetUsing", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetUsing" }

        assertEquals(
            USING_PLUS_EMPTY_CLAUSE_TAGS,
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        val param = defDefNode.children.first { it.tag == TastyFormat.PARAM() }
        assertEquals("logger", param.name)
        assertEquals(
            listOf(GIVEN_FLAG_TAG),
            param.paramFlagTags(),
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `a using clause plus a regular own param pickles PARAM SPLITCLAUSE PARAM with GIVEN only on the first`() {
        val method = Scala3DefDef(
            Name("greetMixed"),
            STRING,
            contextParams = [Scala3Param(Name("logger"), COLOR_REF)],
            params = [Scala3Param(Name("name"), STRING)],
        )
        val (asts, names) = pickled(unitWithObjectMethods("GreetMixed", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetMixed" }

        assertEquals(
            USING_PLUS_REGULAR_CLAUSE_TAGS,
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(listOf("logger", "name"), params.map { it.name }) { AstDecoder.render(asts, names) }
        assertEquals(
            listOf(GIVEN_FLAG_TAG),
            params[0].paramFlagTags(),
        ) { AstDecoder.render(asts, names) }
        assertTrue(params[1].paramFlagTags().isEmpty()) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `two context parameters pickle as two consecutive GIVEN-flagged PARAMs with no SPLITCLAUSE between them`() {
        val method = Scala3DefDef(
            Name("greetTwo"),
            STRING,
            contextParams = [Scala3Param(Name("logger"), COLOR_REF), Scala3Param(Name("extra"), STRING)],
            params = [],
        )
        val (asts, names) = pickled(unitWithObjectMethods("GreetTwo", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetTwo" }

        assertEquals(
            listOf(TastyFormat.PARAM(), TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE()),
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(listOf("logger", "extra"), params.map { it.name }) { AstDecoder.render(asts, names) }
        params.forEach {
            assertEquals(listOf(GIVEN_FLAG_TAG), it.paramFlagTags()) {
                AstDecoder.render(asts, names)
            }
        }
    }

    @Test
    fun `a context parameter plus an extension receiver plus own params pickles the measured combined shape`() {
        val boxRef = Scala3TypeRef(PKG, Name("Box"))
        val method = Scala3DefDef(
            Name("described"),
            INT,
            contextParams = [Scala3Param(Name("logger"), COLOR_REF)],
            receiverParam = Scala3Param(Name("b"), boxRef),
            params = [Scala3Param(Name("n"), INT)],
        )
        val (asts, names) = pickled(unitWithObjectMethods("DescribedExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "described" }

        assertEquals(
            listOf(
                TastyFormat.PARAM(),
                TastyFormat.SPLITCLAUSE(),
                TastyFormat.PARAM(),
                TastyFormat.SPLITCLAUSE(),
                TastyFormat.PARAM(),
            ),
            defDefNode.clauseTags(),
        ) { AstDecoder.render(asts, names) }
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(listOf("logger", "b", "n"), params.map { it.name }) { AstDecoder.render(asts, names) }
        assertEquals(listOf(GIVEN_FLAG_TAG), params[0].paramFlagTags()) {
            AstDecoder.render(asts, names)
        }
        assertTrue(params[1].paramFlagTags().isEmpty()) { AstDecoder.render(asts, names) }
        assertTrue(params[2].paramFlagTags().isEmpty()) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.EXTENSION(), defDefNode.children.last().tag) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an empty contextParams list emits zero GIVEN bytes`() {
        val method = Scala3DefDef(Name("plainGreet"), STRING, params = [Scala3Param(Name("name"), STRING)])
        val (asts, _) = pickled(unitWithObjectMethods("PlainGreet", [method]))
        val tags = AstDecoder.tags(asts)
        assertFalse(tags.contains(TastyFormat.GIVEN())) { AstDecoder.render(asts) }
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after contextual-clause support was added`() {
        val (asts, names) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) { "expected golden Box bytes, got:\n" + AstDecoder.render(asts) }
        assertEquals(19, names.size)
    }

    @Test
    fun `SOLO_PRE_ENUM_ASTS is still byte-identical after contextual-clause support was added`() {
        val (asts, _) = pickle(SOLO)
        assertArrayEquals(SOLO_PRE_ENUM_ASTS, asts) { AstDecoder.render(asts) }
    }

    // ---- type-parameter-typed members --------------------------------------------------------

    @Test
    fun `a member typed as an enclosing type parameter pickles IDENTtpt-TYPEREF-THIS and never an address form`() {
        val (asts, _) = pickle(BOX_UNIT)
        val tags = AstDecoder.tags(asts)
        assertTrue(tags.contains(TastyFormat.THIS())) { AstDecoder.render(asts) }
        assertFalse(tags.contains(TastyFormat.SHAREDtype())) { AstDecoder.render(asts) }
        assertFalse(tags.contains(TastyFormat.SHAREDterm())) { AstDecoder.render(asts) }
        assertFalse(tags.contains(TastyFormat.TYPEREFdirect())) { AstDecoder.render(asts) }
        assertFalse(tags.contains(TastyFormat.TYPEREFsymbol())) { AstDecoder.render(asts) }
    }

    // ---- case classes ---------------------------------------------------------------------------

    /**
     * Measured (CaseClassGroundTruthTest): case accessors are `PARAM` nodes written directly as
     * `TEMPLATE` children (not body `VALDEF`s), and `Product`/`Serializable` pickle via this pickler's own
     * `identTpt` encoding (see [Scala3TreePickler]'s class KDoc for why that diverges from dotc's own
     * `SELECTtpt` — a deliberate, real-scalac-accepted simplification proved by `CaseClassShapeAcceptanceTest`).
     */
    private fun pointCaseClass(
        isCase: Boolean = true,
        ctorParams: List<Scala3Param> = [Scala3Param(Name("x"), INT), Scala3Param(Name("y"), INT)],
        caseAccessors: List<Scala3ValDef> = [Scala3ValDef(Name("x"), INT), Scala3ValDef(Name("y"), INT)],
    ): Scala3SourceUnit {
        val cls = Scala3ClassDef(
            PKG,
            Name("Point"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE],
            kind = if (isCase) Scala3CaseClass(caseAccessors) else Scala3PlainClass,
            ctorParams = ctorParams,
        )
        return Scala3SourceUnit(PKG, Name("Point"), classDef = cls)
    }

    /** [templateOf]/[typedefOf] equivalents that resolve name refs, needed by every test below that reads `.name`. */
    private fun namedTypedefOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        return root.children.first { it.tag == TastyFormat.TYPEDEF() }
    }

    private fun namedTemplateOf(asts: ByteArray, names: List<String>): AstNode =
        namedTypedefOf(asts, names).children.first {
            it.tag == TastyFormat.TEMPLATE()
        }

    @Test
    fun `a case class TYPEDEF carries the CASE flag`() {
        val (asts, names) = pickled(pointCaseClass())
        assertTrue(namedTypedefOf(asts, names).hasFlag(TastyFormat.CASE())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `the primary constructor DEFDEF has exactly two PARAM children x y in order and no EMPTYCLAUSE`() {
        val (asts, names) = pickled(pointCaseClass())
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        val params = ctor.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(listOf("x", "y"), params.map { it.name }) { AstDecoder.render(asts, names) }
        assertFalse(ctor.children.any { it.tag == TastyFormat.EMPTYCLAUSE() }) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `the TEMPLATE carries two case-accessor PARAM children named x y flagged CASEaccessor`() {
        val (asts, names) = pickled(pointCaseClass())
        val template = namedTemplateOf(asts, names)
        val accessors = template.children.filter { it.tag == TastyFormat.PARAM() && it.name in ["x", "y"] }
        assertEquals(2, accessors.size) { AstDecoder.render(asts, names) }
        accessors.forEach { p -> assertTrue(p.hasFlag(TastyFormat.CASEaccessor())) { AstDecoder.render(asts, names) } }
    }

    @Test
    fun `the parent sequence is APPLY then two IDENTtpt naming Product and Serializable`() {
        val (asts, names) = pickled(pointCaseClass())
        val parentNodes = namedTemplateOf(
            asts,
            names,
        ).children.filter { it.tag == TastyFormat.APPLY() || it.tag == TastyFormat.IDENTtpt() }
        assertEquals(TastyFormat.APPLY(), parentNodes.first().tag) { AstDecoder.render(asts, names) }
        val identNames = parentNodes.filter { it.tag == TastyFormat.IDENTtpt() }.map { it.name }
        assertEquals(listOf("Product", "Serializable"), identNames) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an isCase false class with empty ctorParams still pickles the golden Box bytes byte-for-byte`() {
        // BOX_UNIT is isCase=false with empty ctorParams already — proves the change is additive.
        val (asts, names) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) { "expected golden Box bytes, got:\n" + AstDecoder.render(asts) }
        assertEquals(19, names.size)
    }

    @Test
    fun `a class with ctorParams but isCase false produces PARAM nodes and no CASE flag`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("PlainCtor"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(Name("a"), INT)],
        )
        val unit = Scala3SourceUnit(PKG, Name("PlainCtor"), classDef = cls)
        val (asts, names) = pickled(unit)
        assertFalse(namedTypedefOf(asts, names).hasFlag(TastyFormat.CASE())) { AstDecoder.render(asts, names) }
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        assertEquals(listOf("a"), ctor.children.filter { it.tag == TastyFormat.PARAM() }.map { it.name }) {
            AstDecoder.render(asts, names)
        }
    }

    // ---- enum roots -----------------------------------------------------------------------------

    @Test
    fun `an enum root pickles exactly the measured ENUM SEALED ABSTRACT flag set`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3SourceUnit(PKG, Name("Color"), classDef = cls)
        val (asts, names) = pickled(unit)
        assertEquals(
            EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS,
            namedTypedefOf(asts, names).measuredFlagTags(),
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an enum root's TEMPLATE parents include an IDENTtpt naming Enum resolved under scala reflect`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3SourceUnit(PKG, Name("Color"), classDef = cls)
        val (asts, names) = pickled(unit)
        val template = namedTemplateOf(asts, names)
        val enumParent = template.children.firstOrNull { it.tag == TastyFormat.IDENTtpt() && it.name == "Enum" }
        assertNotNull(enumParent) { AstDecoder.render(asts, names) }
        val typeRefNode = enumParent!!.children.first { it.tag == TastyFormat.TYPEREF() }
        val pkgRef = typeRefNode.children.first { it.tag == TastyFormat.TERMREFpkg() }
        assertEquals("scala.reflect", pkgRef.name) { AstDecoder.render(asts, names) }
        assertFalse(pkgRef.name == "scala")
    }

    @Test
    fun `three Child annotations pickle in order each naming Child and carrying a by-name term reference`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            annotations = listOf("RED", "GREEN", "BLUE").map {
                Scala3Annotation(argument = TermOwnerArg(COLOR_REF, Name(it)))
            },
        )
        val unit = Scala3SourceUnit(PKG, Name("Color"), classDef = cls)
        val (asts, names) = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val annotations = typeDef.children.filter { it.tag == TastyFormat.ANNOTATION() }
        assertEquals(3, annotations.size) { AstDecoder.render(asts, names) }
        annotations.forEachIndexed { i, ann ->
            val childRef = ann.children.first { it.tag == TastyFormat.TYPEREF() }
            assertEquals("Child", childRef.name) { AstDecoder.render(asts, names) }
            // The case reference lives inside APPLY(TYPEAPPLY(SELECTin(NEW(...), <init>), TERMREF <case>))
            // — a type-ARGUMENT position (Child[Red.type]), not a bare term child of ANNOTATION. See
            // this pickler's own `annotation` KDoc for why: a flatter shape typechecks but crashes real
            // dotc's exhaustivity extractor.
            val apply = ann.children.first { it.tag == TastyFormat.APPLY() }
            val typeApply = apply.children.first { it.tag == TastyFormat.TYPEAPPLY() }
            val termRef = typeApply.children.first { it.tag == TastyFormat.TERMREF() }
            assertEquals(listOf("RED", "GREEN", "BLUE")[i], termRef.name) { AstDecoder.render(asts, names) }
        }
    }

    @Test
    fun `a class with isEnum false writes no ENUM SEALED ABSTRACT flag and no annotation node`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Plain"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3SourceUnit(PKG, Name("Plain"), classDef = cls)
        val (asts, names) = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        assertFalse(typeDef.hasFlag(TastyFormat.ENUM())) { AstDecoder.render(asts, names) }
        assertFalse(typeDef.hasFlag(TastyFormat.SEALED())) { AstDecoder.render(asts, names) }
        assertFalse(typeDef.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
        assertTrue(typeDef.children.none { it.tag == TastyFormat.ANNOTATION() }) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after enum-root support was added`() {
        val (asts, names) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) { "expected golden Box bytes, got:\n" + AstDecoder.render(asts) }
        assertEquals(19, names.size)
    }

    // ---- sealed roots and class-shaped @Child --------------------------------

    @Test
    fun `a sealed trait root's flag order matches SealedGroundTruthTest's measured order`() {
        val cls = Scala3ClassDef(PKG, Name("Shape"), kind = Scala3Trait, isSealed = true)
        val unit = Scala3SourceUnit(PKG, Name("Shape"), classDef = cls)
        val (asts, names) = pickled(unit)
        assertEquals(
            SealedGroundTruthTest.SEALED_TRAIT_ROOT_FLAG_TAGS,
            namedTypedefOf(asts, names).measuredFlagTags(),
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `a sealed abstract class root's flag order matches SealedGroundTruthTest's measured order`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Expr"),
            classParent = Scala3TypeRef.OBJECT,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3SourceUnit(PKG, Name("Expr"), classDef = cls)
        val (asts, names) = pickled(unit)
        assertEquals(
            SealedGroundTruthTest.SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS,
            namedTypedefOf(asts, names).measuredFlagTags(),
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an enum root's flag order still matches EnumGroundTruthTest's measured order after the reorder`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3SourceUnit(PKG, Name("Color"), classDef = cls)
        val (asts, names) = pickled(unit)
        assertEquals(
            EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS,
            namedTypedefOf(asts, names).measuredFlagTags(),
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `a class-shaped Child argument pickles TYPEREF then TERMREFpkg, never TERMREF`() {
        val circleRef = Scala3TypeRef(PKG, Name("Circle"))
        val cls = Scala3ClassDef(
            PKG,
            Name("Shape"),
            kind = Scala3Trait,
            isSealed = true,
            annotations = [Scala3Annotation(argument = TypeArg(circleRef))],
        )
        val unit = Scala3SourceUnit(PKG, Name("Shape"), classDef = cls)
        val (asts, names) = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val ann = typeDef.children.first { it.tag == TastyFormat.ANNOTATION() }
        val typeApply = ann.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
        val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }
        assertEquals(
            SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS,
            [argNode.tag, argNode.children.single().tag],
        ) { AstDecoder.render(asts, names) }
        assertEquals("Circle", argNode.name) { AstDecoder.render(asts, names) }
        assertNotEquals(TastyFormat.TERMREF(), argNode.tag) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `a top-level term-shaped Child argument pickles TERMREF then TERMREFpkg`() {
        val cls = Scala3ClassDef(
            PKG,
            Name("Result"),
            kind = Scala3Trait,
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TermPackageArg(PKG, Name("Loading"))),
            ],
        )
        val unit = Scala3SourceUnit(PKG, Name("Result"), classDef = cls)
        val (asts, names) = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val ann = typeDef.children.first { it.tag == TastyFormat.ANNOTATION() }
        val typeApply = ann.child(TastyFormat.APPLY())!!.child(TastyFormat.TYPEAPPLY())!!
        val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }
        assertEquals(TastyFormat.TERMREF(), argNode.tag) { AstDecoder.render(asts, names) }
        assertEquals("Loading", argNode.name) { AstDecoder.render(asts, names) }
        val qualifier = argNode.children.single()
        assertEquals(TastyFormat.TERMREFpkg(), qualifier.tag) { AstDecoder.render(asts, names) }
        assertEquals(PKG.toString(), qualifier.name) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `the Phase 4 companion-owned Child argument pickles byte-identically to before`() {
        val colorRef = Scala3TypeRef(PKG, Name("Color"))
        val cls = Scala3ClassDef(
            PKG,
            Name("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            annotations = [
                Scala3Annotation(argument = TermOwnerArg(colorRef, Name("RED"))),
            ],
        )
        val unit = Scala3SourceUnit(PKG, Name("Color"), classDef = cls)
        val (asts, _) = pickle(unit)
        assertArrayEquals(ENUM_CHILD_PRE_05_03_ASTS, asts) {
            "expected byte-identical enum-case @Child bytes, got:\n" +
                AstDecoder.render(asts)
        }
    }

    // ---- enum companions ------------------------------------------------------------------------

    private fun colorEnumObject(
        enumCases: List<Scala3EnumCase> = ["RED", "GREEN", "BLUE"].mapIndexed {
            i,
            n
            ->
            Scala3EnumCase(Name(n), i, COLOR_REF)
        },
        typeAliases: List<Scala3TypeAlias> = [],
        methods: List<Scala3DefDef> = [],
    ): Scala3SourceUnit {
        val obj = Scala3ObjectDef(
            PKG,
            Name("Color"),
            traitParents = [Scala3TypeRef.MIRROR_SUM],
            methods = methods,
            enumCases = enumCases,
            typeAliases = typeAliases,
        )
        return Scala3SourceUnit(PKG, Name("Color"), objectDef = obj)
    }

    private fun moduleClassTemplateOf(
        asts: ByteArray,
        names: List<String>,
        moduleClassName: String,
    ): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == moduleClassName }
        return moduleClass.child(TastyFormat.TEMPLATE())!!
    }

    @Test
    fun `enum cases pickle three VALDEFs in ordinal order typed as the enum and flagged CASE STATIC ENUM`() {
        val (asts, names) = pickled(colorEnumObject())
        val template = moduleClassTemplateOf(asts, names, $$"Color$")
        val caseNames = ["RED", "GREEN", "BLUE"]
        val valDefs = template.children.filter { it.tag == TastyFormat.VALDEF() && it.name in caseNames }
        assertEquals(caseNames, valDefs.map { it.name }) { AstDecoder.render(asts, names) }
        valDefs.forEach { v ->
            assertEquals(
                EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS,
                v.measuredFlagTags(),
            ) { AstDecoder.render(asts, names) }
            val typeRefNode = v.children.first { it.tag == TastyFormat.TYPEREF() }
            assertEquals("Color", typeRefNode.name) { AstDecoder.render(asts, names) }
        }
    }

    @Test
    fun `a MirroredMonoType type alias pickles a TYPEDEF whose body is a bare type reference, not a TEMPLATE`() {
        val (asts, names) = pickled(
            colorEnumObject(
                typeAliases = [
                    Scala3TypeAlias(
                        Name("MirroredMonoType"),
                        COLOR_REF,
                    ),
                ],
            ),
        )
        val template = moduleClassTemplateOf(asts, names, $$"Color$")
        val alias = template.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "MirroredMonoType" }
        assertNull(alias.child(TastyFormat.TEMPLATE())) { AstDecoder.render(asts, names) }
        val typeRefNode = alias.children.first { it.tag == TastyFormat.TYPEREF() }
        assertEquals("Color", typeRefNode.name) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an enum companion's values method pickles the applied-type result node`() {
        val values = Scala3DefDef(Name("values"), Scala3TypeRef.array(COLOR_REF), hasParamClause = false)
        val (asts, names) = pickled(colorEnumObject(methods = listOf(values)))
        val template = moduleClassTemplateOf(asts, names, $$"Color$")
        val valuesDefDef = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "values" }
        val resultType = valuesDefDef.children.first()
        assertEquals(EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG, resultType.tag) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an enum companion's Mirror Sum trait parent decodes as naming Sum under Mirror`() {
        val (asts, names) = pickled(colorEnumObject())
        val template = moduleClassTemplateOf(asts, names, $$"Color$")
        val sumParent = template.children.first { it.tag == TastyFormat.IDENTtpt() && it.name == "Sum" }
        val typeRefNode = sumParent.children.first { it.tag == TastyFormat.TYPEREF() }
        val thisNode = typeRefNode.children.first { it.tag == TastyFormat.THIS() }
        val mirrorRef = thisNode.children.first { it.tag == TastyFormat.TYPEREF() }
        assertEquals($$"Mirror$", mirrorRef.name) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an object with empty enumCases and empty typeAliases pickles byte-identically to before this task`() {
        val (asts, _) = pickle(SOLO)
        assertArrayEquals(SOLO_PRE_ENUM_ASTS, asts) { AstDecoder.render(asts) }
    }

    // ---- owner-qualified and applied type references --------------------------------------------

    /** The decoded result-type node of a synthetic zero-arg `get` method on a throwaway object. */
    private fun pickleObjectMethodResultType(returnType: Scala3TypeRef): AstNode {
        val obj = Scala3ObjectDef(PKG, Name("TypeRefs"), methods = [Scala3DefDef(Name("get"), returnType, hasParamClause = false)])
        val unit = Scala3SourceUnit(PKG, Name("TypeRefs"), objectDef = obj)
        val (asts, names) = pickled(unit)
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == $$"TypeRefs$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE())!!
        val get = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "get" }
        return get.children.first()
    }

    @Test
    fun `an owner-qualified type reference pickles TYPEREF-THIS-TYPEREF-TERMREFpkg naming Mirror Product`() {
        // Measured (EnumGroundTruthTest): TYPEREF(Sum) THIS TYPEREF(Mirror$) TERMREFpkg(scala.deriving);
        // reproduced here with Product instead of Sum.
        val resultType = pickleObjectMethodResultType(Scala3TypeRef.MIRROR_PRODUCT)
        assertEquals(TastyFormat.TYPEREF(), resultType.tag)
        assertEquals("Product", resultType.name)
        val thisNode = resultType.children.first()
        assertEquals(TastyFormat.THIS(), thisNode.tag)
        val moduleRef = thisNode.children.first()
        assertEquals(TastyFormat.TYPEREF(), moduleRef.tag)
        assertEquals($$"Mirror$", moduleRef.name)
        val pkgRef = moduleRef.children.first()
        assertEquals(TastyFormat.TERMREFpkg(), pkgRef.tag)
        assertEquals("scala.deriving", pkgRef.name)
    }

    @Test
    fun `an applied type reference pickles APPLIEDtpt with an Array head and one type argument`() {
        val resultType = pickleObjectMethodResultType(Scala3TypeRef.array(Scala3TypeRef(PKG, Name("Color"))))
        assertEquals(TastyFormat.APPLIEDtpt(), resultType.tag)
        val head = resultType.children[0]
        assertEquals(TastyFormat.TYPEREF(), head.tag)
        assertEquals("Array", head.name)
        val arg = resultType.children[1]
        assertEquals(TastyFormat.TYPEREF(), arg.tag)
        assertEquals("Color", arg.name)
    }

    @Test
    fun `a two-level owner chain recurses through both owners, not just depth 1`() {
        val root = Scala3TypeRef(Name("a.b"), Name("Root"))
        val mid = Scala3TypeRef(null, Name("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, Name("Leaf"), owner = mid)
        val resultType = pickleObjectMethodResultType(leaf)
        assertEquals("Leaf", resultType.name)

        val thisNode1 = resultType.children.first()
        assertEquals(TastyFormat.THIS(), thisNode1.tag)
        val midModuleRef = thisNode1.children.first()
        assertEquals($$"Mid$", midModuleRef.name)

        val thisNode2 = midModuleRef.children.first()
        assertEquals(TastyFormat.THIS(), thisNode2.tag)
        val rootModuleRef = thisNode2.children.first()
        assertEquals($$"Root$", rootModuleRef.name)
        assertEquals(TastyFormat.TERMREFpkg(), rootModuleRef.children.first().tag)
        assertEquals("a.b", rootModuleRef.children.first().name)
    }

    @Test
    fun `an applied type-parameter reference still throws naming the reference`() {
        val ref = Scala3TypeRef.typeParam(Name("T")).copy(typeArguments = [Scala3TypeRef.ANY])
        val obj = Scala3ObjectDef(PKG, Name("BadTypeParam"), methods = [Scala3DefDef(Name("get"), ref)])
        val unit = Scala3SourceUnit(PKG, Name("BadTypeParam"), objectDef = obj)
        val error = assertThrows(IllegalArgumentException::class.java) {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        assertTrue(error.message!!.contains("T")) { "unexpected message: ${error.message}" }
    }

    // ---- rejections --------------------------------------------------------------------------

    // ---- objects, companions and the $package facade ----------------------------------------

    private fun pickled(unit: Scala3SourceUnit): Pair<ByteArray, List<String>> {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))
        return asts to layout.names
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    /** Direct-child flag tags: single-byte category-0 tags, same definition `EnumGroundTruthTest` uses. */
    private fun AstNode.measuredFlagTags(): List<Int> = children
        .filter {
            it.children.isEmpty() && it.tag < TastyFormat.firstNatTreeTag()
        }.map { it.tag }

    @Test
    fun `a standalone object pickles a VALDEF then an OBJECTCLASS TYPEDEF, both flagged OBJECT, with a SELFDEF`() {
        val (asts, names) = pickled(SOLO)
        val decoded = AstDecoder.decode(asts, names) // decoding to completion validates every declared length
        val root = decoded.single()
        assertEquals(
            listOf(TastyFormat.TERMREFpkg(), TastyFormat.VALDEF(), TastyFormat.TYPEDEF()),
            root.children.map { it.tag },
        ) { AstDecoder.render(asts, names) }

        val valDef = root.child(TastyFormat.VALDEF())!!
        assertEquals("Solo", valDef.name)
        assertTrue(valDef.hasFlag(TastyFormat.OBJECT())) { AstDecoder.render(asts, names) }
        assertFalse(valDef.hasFlag(TastyFormat.SYNTHETIC())) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.IDENTtpt(), valDef.children[0].tag)
        assertEquals(TastyFormat.APPLY(), valDef.children[1].tag)

        val typeDef = root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Solo$", typeDef.name) { AstDecoder.render(asts, names) }
        assertTrue(typeDef.hasFlag(TastyFormat.OBJECT())) { AstDecoder.render(asts, names) }
        assertFalse(typeDef.hasFlag(TastyFormat.SYNTHETIC())) { AstDecoder.render(asts, names) }

        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        val selfDefs = template.children.filter { it.tag == TastyFormat.SELFDEF() }
        assertEquals(1, selfDefs.size) { AstDecoder.render(asts, names) }
        val selfDef = selfDefs.single()
        val singletonTpt = selfDef.child(TastyFormat.SINGLETONtpt())!!
        val termRef = singletonTpt.children.first()
        assertEquals(TastyFormat.TERMREF(), termRef.tag)
        assertEquals("Solo", termRef.name)
        assertEquals(TastyFormat.TERMREFpkg(), termRef.children.first().tag)

        assertEquals(
            listOf(TastyFormat.APPLY(), TastyFormat.SELFDEF(), TastyFormat.DEFDEF(), TastyFormat.DEFDEF()),
            template.children.map { it.tag },
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `isSynthetic adds SYNTHETIC after OBJECT on both the VALDEF and the TYPEDEF`() {
        val (asts, names) = pickled(TOPS)
        val root = AstDecoder.decode(asts, names).single()
        val valDef = root.child(TastyFormat.VALDEF())!!
        val typeDef = root.child(TastyFormat.TYPEDEF())!!
        assertTrue(valDef.hasFlag(TastyFormat.OBJECT()) && valDef.hasFlag(TastyFormat.SYNTHETIC())) {
            AstDecoder.render(asts, names)
        }
        assertTrue(typeDef.hasFlag(TastyFormat.OBJECT()) && typeDef.hasFlag(TastyFormat.SYNTHETIC())) {
            AstDecoder.render(asts, names)
        }
    }

    @Test
    fun `a companion pair pickles TYPEDEF then VALDEF then TYPEDEF, resolving to Pair and Pair-dollar`() {
        val (asts, names) = pickled(PAIR)
        val root = AstDecoder.decode(asts, names).single()
        val order = root.children
            .filter {
                it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF()
            }.map { it.tag to it.name }
        assertEquals(
            listOf(
                TastyFormat.TYPEDEF() to "Pair",
                TastyFormat.VALDEF() to "Pair",
                TastyFormat.TYPEDEF() to "Pair$",
            ),
            order,
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `object members pickle through the same DEFDEF and VALDEF encoders the class half uses`() {
        val (asts, names) = pickled(TOPS)
        val root = AstDecoder.decode(asts, names).single()
        val template = root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val topFun = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "topFun" }
        assertEquals(TastyFormat.PARAM(), topFun.children.first().tag) { AstDecoder.render(asts, names) }
        assertFalse(topFun.children.any { it.tag == TastyFormat.EMPTYCLAUSE() })
        assertTrue(template.children.any { it.tag == TastyFormat.VALDEF() && it.name == "topVal" }) {
            AstDecoder.render(asts, names)
        }
    }

    @Test
    fun `no address back-reference tag is ever written for any object shape`() {
        for (unit in [SOLO, PAIR, TOPS]) {
            val (asts, names) = pickled(unit)
            val tags = AstDecoder.tags(asts)
            assertFalse(tags.contains(TastyFormat.SHAREDtype())) { AstDecoder.render(asts, names) }
            assertFalse(tags.contains(TastyFormat.SHAREDterm())) { AstDecoder.render(asts, names) }
            assertFalse(tags.contains(TastyFormat.TYPEREFsymbol())) { AstDecoder.render(asts, names) }
            assertFalse(tags.contains(TastyFormat.TYPEREFdirect())) { AstDecoder.render(asts, names) }
        }
    }

    @Test
    fun `pickling an object with an applied generic member type no longer throws — it pickles APPLIEDtpt`() {
        // requireNoTypeArguments was replaced with requireSupportedReference, which only
        // rejects an applied TYPE-PARAMETER reference (see the throwing test below).
        val appliedRef = Scala3TypeRef(PKG, Name("Box"), typeArguments = [Scala3TypeRef.ANY])
        val obj = Scala3ObjectDef(PKG, Name("Generic"), methods = [Scala3DefDef(Name("get"), appliedRef)])
        val unit = Scala3SourceUnit(PKG, Name("Generic"), objectDef = obj)
        val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
        assertTrue(AstDecoder.tags(asts).contains(TastyFormat.APPLIEDtpt())) { AstDecoder.render(asts) }
    }

    @Test
    fun `pickling an object with a member typed as a type parameter throws naming the parameter`() {
        val obj = Scala3ObjectDef(
            PKG,
            Name("NoTypeParam"),
            methods = [Scala3DefDef(Name("get"), Scala3TypeRef.typeParam(Name("T")))],
        )
        val unit = Scala3SourceUnit(PKG, Name("NoTypeParam"), objectDef = obj)
        val error = assertThrows(IllegalArgumentException::class.java) {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        assertTrue(error.message!!.contains("T")) { "unexpected message: ${error.message}" }
    }

    // ---- rejections --------------------------------------------------------------------------

    @Test
    fun `pickling a unit with an applied generic type argument no longer throws — it pickles APPLIEDtpt`() {
        val appliedRef = Scala3TypeRef(PKG, Name("Box"), typeArguments = [Scala3TypeRef.ANY])
        val cls = Scala3ClassDef(
            PKG,
            Name("Generic"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [Scala3DefDef(Name("get"), appliedRef)],
        )
        val unit = Scala3SourceUnit(PKG, Name("Generic"), classDef = cls)
        val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
        assertTrue(AstDecoder.tags(asts).contains(TastyFormat.APPLIEDtpt())) { AstDecoder.render(asts) }
    }

    // ---- nested classes as companion-object members ---------------------------------------------

    /**
     * A miniature `Either.Left` shape: `Left`, a generic case class, lives in `Either`'s companion's
     * [Scala3ObjectDef.nestedClasses], with its own companion in [Scala3ObjectDef.nestedObjects] — the
     * companion-object-member model, never a class-body-nested `Scala3ClassDef`.
     */
    private fun nestedEitherUnit(): Scala3SourceUnit {
        val eitherOwner = Scala3TypeRef(PKG, Name("Either"))
        val leftClass = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("Left"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(Name("A"), Scala3Variance.COVARIANT)],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("value"), Scala3TypeRef.typeParam(Name("A")))]),
            ctorParams = [Scala3Param(Name("value"), Scala3TypeRef.typeParam(Name("A")))],
            owner = eitherOwner,
        )
        val leftCompanion = Scala3ObjectDef(packageName = PKG, simpleName = Name("Left"))
        val eitherObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("Either"),
            nestedClasses = [leftClass],
            nestedObjects = [leftCompanion],
        )
        return Scala3SourceUnit(PKG, Name("Either"), objectDef = eitherObject)
    }

    @Test
    fun `a nested case class pickles TYPEDEF VALDEF TYPEDEF into the companion's own module-class TEMPLATE`() {
        val (asts, names) = pickled(nestedEitherUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == $$"Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE())!!
        val order = template.children
            .filter { it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF() }
            .map { it.tag to it.name }
        // The trailing triple matches ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS's own Inner
        // triple order (TYPEDEF, VALDEF, TYPEDEF) -- this relocates it from Outer's class TEMPLATE into
        // the companion's module-class TEMPLATE, but the triple's own internal order is unchanged.
        assertEquals(
            listOf(TastyFormat.TYPEDEF(), TastyFormat.VALDEF(), TastyFormat.TYPEDEF()),
            ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS.subList(4, 7),
        )
        assertEquals(
            listOf(TastyFormat.TYPEDEF() to "Left", TastyFormat.VALDEF() to "Left", TastyFormat.TYPEDEF() to $$"Left$"),
            order,
        ) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an owner-qualified nested-class reference pickles the same shape Mirror Product already proved`() {
        // Side by side with `an owner-qualified type reference pickles TYPEREF-THIS-TYPEREF-TERMREFpkg
        // naming Mirror Product` above: exactly the same TYPEREF/THIS/TYPEREF(OBJECTCLASS)/TERMREFpkg
        // shape, just naming Either$Left instead of Mirror$Product -- the reuse the measured verdict promised.
        val leftRef = Scala3TypeRef(null, Name("Left"), owner = Scala3TypeRef(PKG, Name("Either")))
        val resultType = pickleObjectMethodResultType(leftRef)
        assertEquals(TastyFormat.TYPEREF(), resultType.tag)
        assertEquals("Left", resultType.name)
        val thisNode = resultType.children.first()
        assertEquals(TastyFormat.THIS(), thisNode.tag)
        val moduleRef = thisNode.children.first()
        assertEquals(TastyFormat.TYPEREF(), moduleRef.tag)
        assertEquals($$"Either$", moduleRef.name)
        val pkgRef = moduleRef.children.first()
        assertEquals(TastyFormat.TERMREFpkg(), pkgRef.tag)
        assertEquals(PKG.toString(), pkgRef.name)
    }

    @Test
    fun `a nested generic class's own type-parameter self-reference qualifies through its owner chain`() {
        // Getting this wrong produces TASTY that decodes but resolves A against a non-existent top-level
        // arrow.core.Left -- this test proves the owner-chain qualification this needs.
        val (asts, names) = pickled(nestedEitherUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == $$"Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE())!!
        val leftTypeDef = template.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Left" }
        val leftTemplate = leftTypeDef.child(TastyFormat.TEMPLATE())!!
        val valueAccessor = leftTemplate.children.first { it.tag == TastyFormat.PARAM() && it.name == "value" }
        val typeRefNode = valueAccessor.children.first { it.tag == TastyFormat.TYPEREF() }
        assertEquals("A", typeRefNode.name) { AstDecoder.render(asts, names) }

        val this1 = typeRefNode.children.first()
        assertEquals(TastyFormat.THIS(), this1.tag)
        val leftSelfRef = this1.children.first()
        assertEquals(TastyFormat.TYPEREF(), leftSelfRef.tag)
        assertEquals("Left", leftSelfRef.name)

        val this2 = leftSelfRef.children.first()
        assertEquals(TastyFormat.THIS(), this2.tag)
        val eitherModuleRef = this2.children.first()
        assertEquals(TastyFormat.TYPEREF(), eitherModuleRef.tag)
        assertEquals($$"Either$", eitherModuleRef.name)

        val pkgRef = eitherModuleRef.children.first()
        assertEquals(TastyFormat.TERMREFpkg(), pkgRef.tag)
        assertEquals(PKG.toString(), pkgRef.name)
    }

    @Test
    fun `a top-level class's own type-parameter self-reference is byte-identical to before this task`() {
        // Regression guard for the typeRef() type-parameter branch rewrite: a top-level enclosing class
        // (enclosing.owner == null) must still route through TERMREFpkg, never THIS-TYPEREF-THIS.
        val (asts, _) = pickle(BOX_UNIT)
        assertArrayEquals(GOLDEN_BOX_ASTS, asts) { "expected golden Box bytes, got:\n" + AstDecoder.render(asts) }
    }

    /**
     * A `sealed class BodyMode { data object Memory }` shape: `Memory` has no matching entry in
     * [Scala3ObjectDef.nestedClasses], so it pickles through the standalone-singleton branch, owner-qualified
     * against `BodyMode` itself rather than against a sibling nested class's own `owner`.
     */
    private fun standaloneNestedUnit(): Scala3SourceUnit {
        val memory = Scala3ObjectDef(packageName = PKG, simpleName = Name("Memory"))
        val bodyModeObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("BodyMode"),
            nestedObjects = [memory],
        )
        return Scala3SourceUnit(PKG, Name("BodyMode"), objectDef = bodyModeObject)
    }

    /**
     * An `Either` shape carrying BOTH a paired nested case class (`Left`, with its own companion) and a
     * standalone nested singleton (`Memory`, no matching [Scala3ObjectDef.nestedClasses] entry), with the
     * standalone entry listed FIRST in [Scala3ObjectDef.nestedObjects] to probe the member append order.
     */
    private fun mixedNestedUnit(): Scala3SourceUnit {
        val leftClass = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("Left"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(Name("A"), Scala3Variance.COVARIANT)],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(Name("value"), Scala3TypeRef.typeParam(Name("A")))]),
            ctorParams = [Scala3Param(Name("value"), Scala3TypeRef.typeParam(Name("A")))],
            owner = Scala3TypeRef(PKG, Name("Either")),
        )
        val leftCompanion = Scala3ObjectDef(packageName = PKG, simpleName = Name("Left"))
        val memory = Scala3ObjectDef(packageName = PKG, simpleName = Name("Memory"))
        val eitherObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("Either"),
            nestedClasses = [leftClass],
            nestedObjects = [memory, leftCompanion],
        )
        return Scala3SourceUnit(PKG, Name("Either"), objectDef = eitherObject)
    }

    @Test
    fun `a standalone nested object pickles VALDEF and TYPEDEF into the enclosing module-class TEMPLATE`() {
        val (asts, names) = pickled(standaloneNestedUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == $$"BodyMode$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE())!!
        val order = template.children
            .filter { it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF() }
            .map { it.tag to it.name }
        assertEquals(
            listOf(TastyFormat.VALDEF() to "Memory", TastyFormat.TYPEDEF() to $$"Memory$"),
            order,
        ) { AstDecoder.render(asts, names) }

        val (rawAsts, nameTable) = pickle(standaloneNestedUnit())
        assertArrayEquals(GOLDEN_STANDALONE_NESTED_ASTS, rawAsts) { AstDecoder.render(rawAsts) }
        assertEquals(24, nameTable.size)
    }

    @Test
    fun `paired nested members precede standalone nested objects in the module-class TEMPLATE`() {
        val (asts, names) = pickled(mixedNestedUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == $$"Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE())!!
        val order = template.children
            .filter { it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF() }
            .map { it.tag to it.name }
        assertEquals(
            listOf(
                TastyFormat.TYPEDEF() to "Left",
                TastyFormat.VALDEF() to "Left",
                TastyFormat.TYPEDEF() to $$"Left$",
                TastyFormat.VALDEF() to "Memory",
                TastyFormat.TYPEDEF() to $$"Memory$",
            ),
            order,
        ) { AstDecoder.render(asts, names) }

        val (rawAsts, nameTable) = pickle(mixedNestedUnit())
        assertArrayEquals(GOLDEN_MIXED_NESTED_ASTS, rawAsts) { AstDecoder.render(rawAsts) }
        assertEquals(33, nameTable.size)
    }

    // ---- generic primary-constructor value-parameter self-reference -----

    /**
     * `GOLDEN_GENERIC_CTOR_ASTS` guards the ONE shape no existing golden covers: a generic class with a
     * `T`-typed CONSTRUCTOR VALUE PARAMETER (`BOX_UNIT` is generic but has EMPTY `ctorParams` — see "an
     * isCase false class with empty ctorParams still pickles the golden Box bytes byte-for-byte" above).
     * A NEW golden constant, added alongside the existing frozen `Box` golden byte array — not edited into it.
     */
    @Test
    fun `a generic class with a T-typed constructor value parameter pickles a fresh ctor TYPEPARAM plus a TYPEREFdirect self-reference`() {
        val (asts, names) = pickled(GBOX_UNIT)
        assertArrayEquals(GOLDEN_GENERIC_CTOR_ASTS, asts) {
            "expected golden generic-ctor bytes, got:\n" + AstDecoder.render(asts, names)
        }
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }

        // The type-param-clause's FIRST child is a fresh TYPEPARAM (133), NOT a SHAREDtype (61) back-reference
        // to the class-level TYPEPARAM.
        val firstChild = ctor.children.first()
        assertEquals(TastyFormat.TYPEPARAM(), firstChild.tag) { AstDecoder.render(asts, names) }
        assertNotEquals(TastyFormat.SHAREDtype(), firstChild.tag) { AstDecoder.render(asts, names) }

        // The item PARAM subtree contains a TYPEREFdirect (63) local-symbol address, not the owner-qualified
        // by-name Box#T chain.
        val itemParam = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == "item" }
        assertTrue(flatTags(itemParam).contains(TastyFormat.TYPEREFdirect())) { AstDecoder.render(asts, names) }
    }

    /**
     * A NON-generic class's primary constructor is unaffected by the generic-ctor self-reference shape:
     * no `TYPEPARAM` clause (there
     * are no class type parameters to re-emit), no `TYPEREFdirect` (nothing self-references), and the `n`
     * PARAM keeps the plain `IDENTtpt -> TYPEREF` by-name form every ordinary (non-type-param) constructor
     * value parameter always used.
     */
    @Test
    fun `a non-generic class's primary constructor is byte-identical to the pre-GENINFER-02 shape`() {
        val (asts, names) = pickled(PLAIN_CTOR_UNIT)
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        assertFalse(flatTags(ctor).contains(TastyFormat.TYPEPARAM())) { AstDecoder.render(asts, names) }
        assertFalse(flatTags(ctor).contains(TastyFormat.TYPEREFdirect())) { AstDecoder.render(asts, names) }

        val nParam = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == "n" }
        assertEquals(TastyFormat.IDENTtpt(), nParam.children.first().tag) { AstDecoder.render(asts, names) }
        val typeRefNode = nParam.children
            .first()
            .children
            .first()
        assertEquals(TastyFormat.TYPEREF(), typeRefNode.tag) { AstDecoder.render(asts, names) }
        assertEquals("Int", typeRefNode.name) { AstDecoder.render(asts, names) }
    }

    companion {
        private val PKG = Name("kettle.emitted")

        /** `TastyFormat.GIVEN()` -- the ONE new flag byte the `using`-clause encoding needs (tag 37). */
        val GIVEN_FLAG_TAG: Int = TastyFormat.GIVEN()

        /** `def f(using x: T)(y: U): R` -- SPLITCLAUSE separates the using clause from a NON-EMPTY own clause. */
        val USING_PLUS_REGULAR_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /** `def f(using x: T)(): R` -- EMPTYCLAUSE is self-delimiting; NO SPLITCLAUSE precedes it. */
        val USING_PLUS_EMPTY_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())

        private val BOX_UNIT = Scala3SourceUnit(
            PKG,
            Name("Box"),
            classDef = Scala3ClassDef(
                PKG,
                Name("Box"),
                typeParams = listOf(Scala3TypeParam(Name("A"), Scala3Variance.COVARIANT)),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(Scala3DefDef(Name("get"), Scala3TypeRef.typeParam(Name("A")))),
                values = listOf(Scala3ValDef(Name("stored"), Scala3TypeRef.typeParam(Name("A")))),
            ),
        )

        /**
         * The measured 88-byte ASTs section for [BOX_UNIT].
         *
         * Abstract-member support made `defDef()`/`valDef()` emit a one-byte
         * `UNITconst` placeholder immediately after the return/value type node for every NON-abstract
         * member. `BOX_UNIT`'s `get(): A` (DEFDEF) and `stored: A` (VALDEF) are both concrete
         * (`isAbstract` defaults to `false`), so each gained exactly one such byte — 86 -> 88 bytes total.
         * This constant is a Kettle-self-measured regression golden (frozen pickler output captured once),
         * NOT a real-scalac ground-truth measurement, so there is no "closer/further to real scalac"
         * relationship to (re)state here (contrast `AuxConstructorGroundTruthTest`'s constants, which ARE
         * scalac-measured). Re-measured via a real `Scala3TreePickler(NameTableWriter()).pickle(BOX_UNIT)`
         * call and decoded with `AstDecoder` to confirm the ONLY diff vs the prior 86-byte array is the two
         * inserted `UNITconst(2)` bytes, one on `get()`'s DEFDEF and one on `stored`'s VALDEF, each
         * immediately following that member's own type node.
         */
        private val GOLDEN_BOX_ASTS: ByteArray = hexToBytes(
            "80 d6 40 83 83 d2 84 9c cf 85 8e 85 a3 88 75 86 40 87 75 88 40 87 06 16 1c 88 8c b0 8a 8f 5f 75 8d " +
                "40 8c 75 8d 40 8c 82 94 89 85 8b 85 a4 88 75 86 40 87 75 88 40 87 2d 75 90 40 87 20 82 8c 91 2d 6f " +
                "85 75 85 5a 75 84 40 83 02 81 8b 92 6f 85 75 85 5a 75 84 40 83 02",
        )

        // ---- generic primary-constructor value-parameter self-reference -----

        /** `class GBox<T>(val item: T)` — generic, ONE type parameter, ONE T-typed constructor value
         *  parameter (a shape [BOX_UNIT] does NOT cover — its `ctorParams` is empty). */
        private val GBOX_UNIT = Scala3SourceUnit(
            PKG,
            Name("GBox"),
            classDef = Scala3ClassDef(
                PKG,
                Name("GBox"),
                typeParams = [Scala3TypeParam(Name("T"))],
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = [Scala3Param(Name("item"), Scala3TypeRef.typeParam(Name("T")))],
            ),
        )

        /** `class Plain(val n: Int)` — a non-generic control for the same [GOLDEN_GENERIC_CTOR_ASTS] guard. */
        private val PLAIN_CTOR_UNIT = Scala3SourceUnit(
            PKG,
            Name("Plain"),
            classDef = Scala3ClassDef(
                PKG,
                Name("Plain"),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = [Scala3Param(Name("n"), Scala3TypeRef.INT)],
            ),
        )

        /**
         * The measured ASTs section for [GBOX_UNIT], captured the same way the frozen `Box` golden byte
         * array (above) was (pickle once, decode, paste the actual bytes) — a golden guard for
         * the one shape no existing golden covers (a generic class with a `T`-typed constructor value
         * parameter). ADDED, not edited into the existing `Box` golden.
         */
        private val GOLDEN_GENERIC_CTOR_ASTS: ByteArray = hexToBytes(
            "80 c3 40 83 83 bf 84 9c bc 85 8d 85 a3 88 75 86 40 87 75 88 40 87 06 16 88 8c b0 8a 8f 5f 75 8d " +
                "40 8c 75 8d 40 8c 82 9d 89 85 8b 85 a4 88 75 86 40 87 75 88 40 87 86 88 90 6f 85 3f 00 00 00 a9 " +
                "75 91 40 87 20",
        )

        // ---- object / companion / $package fixtures --------------------------------------------

        private val STRING = Scala3TypeRef.STRING
        private val INT = Scala3TypeRef.INT
        private val COLOR_REF = Scala3TypeRef(PKG, Name("Color"))

        private val SOLO = Scala3SourceUnit(
            packageName = PKG,
            rootName = Name("Solo"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = Name("Solo"),
                methods = [Scala3DefDef(Name("greet"), STRING)],
            ),
        )
        private val PAIR = Scala3SourceUnit(
            packageName = PKG,
            rootName = Name("Pair"),
            classDef = Scala3ClassDef(PKG, Name("Pair"), classParent = Scala3TypeRef.OBJECT),
            objectDef = Scala3ObjectDef(PKG, Name("Pair")),
        )
        private val TOPS = Scala3SourceUnit(
            packageName = PKG,
            rootName = Name($$"Tops$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = Name($$"Tops$package"),
                isSynthetic = true,
                methods = [
                    Scala3DefDef(
                        Name("topFun"),
                        INT,
                        params = [Scala3Param(Name("x"), INT)],
                    ),
                ],
                values = [Scala3ValDef(Name("topVal"), INT)],
            ),
        )

        /**
         * The [SOLO] ASTs section as pickled immediately before enum companion support
         * was added — captured the same way [GOLDEN_BOX_ASTS] freezes the class half, proving
         * `obj.enumCases`/`obj.typeAliases` being empty is a true no-op for a plain object.
         *
         * 72 -> 73 bytes: `SOLO`'s `greet(): String` method (DEFDEF) is
         * concrete (`isAbstract` defaults to `false`), so it gained the identical one-byte `UNITconst`
         * placeholder [GOLDEN_BOX_ASTS] gained, immediately after its own return-type node. `SOLO`'s module
         * VALDEF (the companion value itself) and the module class's own primary-constructor DEFDEF
         * (`STABLE`-flagged) are BOTH unchanged — the structurally-exempt writers
         * `AbstractFlagGroundTruthTest` pins. Re-measured and decoded with `AstDecoder`; the only diff vs
         * the prior 72-byte array is one inserted `UNITconst(2)` byte on `greet()`'s own DEFDEF.
         * Kettle-self-measured golden, not a real-scalac ground-truth constant.
         */
        private val SOLO_PRE_ENUM_ASTS: ByteArray = hexToBytes(
            "80 c7 40 83 81 96 84 6f 85 75 85 40 83 88 8c b0 8a 89 5f 75 85 40 83 75 85 40 83 13 83 ab 85 9c " +
                "a7 88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 76 90 65 73 84 40 83 82 87 86 2d 75 91 40 92 20 82 " +
                "87 93 2d 75 94 40 8c 02 13",
        )

        /** The measured ASTs section for [standaloneNestedUnit] — a `VALDEF`+`TYPEDEF` pair, owner-qualified
         *  to `BodyMode` itself, inside `BodyMode`'s own module-class TEMPLATE. */
        private val GOLDEN_STANDALONE_NESTED_ASTS: ByteArray = hexToBytes(
            "80 01 86 40 83 81 96 84 6f 85 75 85 40 83 88 8c b0 8a 89 5f 75 85 40 83 75 85 40 83 13 83 ea 85 9c " +
                "e6 88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 76 90 65 73 84 40 83 82 87 86 2d 75 91 40 92 20 81 " +
                "9f 93 6f 94 75 94 5a 75 85 40 83 88 92 b0 90 97 5f 75 94 5a 75 85 40 83 75 94 5a 75 85 40 83 13 " +
                "83 a5 94 9c a1 88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 76 90 65 73 93 5a 75 85 40 83 82 87 86 " +
                "2d 75 91 40 92 20 13 13",
        )

        /** The measured ASTs section for [mixedNestedUnit] — the paired `Left` triple followed by the
         *  standalone `Memory` pair, in that fixed order regardless of their listed order in
         *  [Scala3ObjectDef.nestedObjects]. */
        private val GOLDEN_MIXED_NESTED_ASTS: ByteArray = hexToBytes(
            "80 02 a1 40 83 81 96 84 6f 85 75 85 40 83 88 8c b0 8a 89 5f 75 85 40 83 75 85 40 83 13 83 02 84 85 " +
                "9c 01 ff 88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 76 90 65 73 84 40 83 82 87 86 2d 75 91 40 92 " +
                "20 83 cf 93 9c cb 85 8e 94 a3 88 75 95 40 92 75 96 40 92 06 16 1c 86 8c 97 75 94 5a 75 93 5a 75 " +
                "85 40 83 1b 88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 82 9d 86 85 8b 94 a4 88 75 95 40 92 75 96 " +
                "40 92 86 88 97 6f 94 3f 00 00 00 f6 75 91 40 92 20 0c 81 9f 93 6f 98 75 98 5a 75 85 40 83 88 92 " +
                "b0 90 9b 5f 75 98 5a 75 85 40 83 75 98 5a 75 85 40 83 13 83 a5 98 9c a1 88 8c b0 8a 8f 5f 75 8d " +
                "40 8c 75 8d 40 8c 76 90 65 73 93 5a 75 85 40 83 82 87 86 2d 75 91 40 92 20 13 81 9f 9c 6f 9d 75 " +
                "9d 5a 75 85 40 83 88 92 b0 90 a0 5f 75 9d 5a 75 85 40 83 75 9d 5a 75 85 40 83 13 83 a5 9d 9c a1 " +
                "88 8c b0 8a 8f 5f 75 8d 40 8c 75 8d 40 8c 76 90 65 73 9c 5a 75 85 40 83 82 87 86 2d 75 91 40 92 " +
                "20 13 13",
        )

        /**
         * The ASTs bytes for a `Color` enum root carrying exactly one companion-owned `@Child` annotation
         * (`termArgumentOwner`/`termArgumentName`), captured immediately BEFORE the sealed-hierarchy
         * `childArgument()` refactor touched `annotation()` -- proves the enum term-argument path is
         * untouched byte-for-byte.
         */
        private val ENUM_CHILD_PRE_05_03_ASTS: ByteArray = hexToBytes(
            "80 c4 40 83 83 c0 84 9c 9d 88 8c b0 8a 8b 5f 75 89 40 88 75 89 40 88 6f 8c 75 8c 40 8f 82 87 85 " +
                "2d 75 90 40 8d 20 15 0b 09 ad 9b 75 91 40 95 88 95 89 93 b0 8a 97 5f 75 91 40 95 75 91 40 95 73 " +
                "98 5a 75 99 40 83",
        )

        private fun hexToBytes(hex: String): ByteArray = hex
            .trim()
            .split(Regex("\\s+"))
            .map { it.toInt(16).toByte() }
            .toByteArray()
    }
}
