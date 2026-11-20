package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.AstNode
import halotukozak.kettle.emitter.support.child
import halotukozak.kettle.emitter.support.flatTags
import halotukozak.kettle.emitter.support.pickled
import halotukozak.kettle.emitter.testing.shouldBeAstBytes
import halotukozak.kettle.emitter.testing.shouldContainTag
import halotukozak.kettle.emitter.testing.shouldHaveChildTag
import halotukozak.kettle.emitter.testing.shouldHaveChildTags
import halotukozak.kettle.emitter.testing.shouldHaveClauseTags
import halotukozak.kettle.emitter.testing.shouldHaveDefinitionOrder
import halotukozak.kettle.emitter.testing.shouldHaveFirstChildTag
import halotukozak.kettle.emitter.testing.shouldHaveFlagTags
import halotukozak.kettle.emitter.testing.shouldHaveLastChildTag
import halotukozak.kettle.emitter.testing.shouldHaveName
import halotukozak.kettle.emitter.testing.shouldHaveNames
import halotukozak.kettle.emitter.testing.shouldHaveNodeCount
import halotukozak.kettle.emitter.testing.shouldHaveParamFlagTags
import halotukozak.kettle.emitter.testing.shouldHaveTag
import halotukozak.kettle.emitter.testing.shouldNotContainTag
import halotukozak.kettle.emitter.testing.shouldNotHaveChildTag
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3EnumRoot
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3PlainClass
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.model.scala3.TermPackageArg
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * Golden bytes plus structural assertions against the measured shapes.
 *
 * Every assertion is a structural one over [AstDecoder]'s decoded tree rather than a raw byte diff, per
 * the plan's own instruction to keep failure output readable.
 */
class Scala3TreePicklerTest {
    internal data class Pickle(val asts: ByteArray, val names: NameTableWriter)

    private fun pickle(unit: Scala3SourceUnit): Pickle {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        return Pickle(asts, names)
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

    @Test
    fun `a package-less class pickles its package as the simple name empty`() {
        val unit = Scala3ClassUnit(
            null,
            NES("Plain"),
            classDef = Scala3ClassDef(null, NES("Plain"), classParent = Scala3TypeRef.OBJECT),
        )
        val [asts, names] = pickle(unit)

        val root = AstDecoder.decode(asts).single()
        root.children.first().tag shouldEqual TastyFormat.TERMREFpkg()
        val sizeBefore = names.size
        names.utf8("<empty>")
        names.size shouldEqual sizeBefore
    }

    @Test
    fun `a reference to an empty-package class pickles TYPEREF over TERMREFpkg named empty`() {
        val base = Scala3TypeRef(null, NES("Base"), inEmptyPackage = true)
        val cls = Scala3ClassDef(PKG, NES("Derived"), kind = Scala3Trait, traitParents = [base])
        val [asts, names] = pickled(Scala3ClassUnit(PKG, NES("Derived"), classDef = cls))

        val parent = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.TYPEREF() }
        parent shouldHaveName "Base"
        parent.children.single { it.tag == TastyFormat.TERMREFpkg() } shouldHaveName "<empty>"
    }

    @Test
    fun `a same-package alias reference in the empty package qualifies through its package module value`() {
        val alias = Scala3TypeRef(
            null,
            NES("Names"),
            aliasExpansion = Scala3TypeRef(NES("java.util"), NES("List")),
            aliasModule = $$"Plain$package",
            inEmptyPackage = true,
        )
        val cls = Scala3ClassDef(PKG, NES("Derived"), kind = Scala3Trait, traitParents = [alias])
        val [asts, names] = pickled(Scala3ClassUnit(PKG, NES("Derived"), classDef = cls))

        val ref = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.TYPEREF() }
        ref shouldHaveName "Names"
        val module = ref.children.single { it.tag == TastyFormat.TERMREF() }
        module.children.single { it.tag == TastyFormat.TERMREFpkg() } shouldHaveName "<empty>"
    }

    // ---- golden bytes -------------------------------------------------------------------------

    @Test
    fun `pickling the golden Box unit returns exactly the measured 88 ASTs bytes`() {
        val [asts, names] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
        names.size shouldEqual 19
    }

    @Test
    fun `every produced section decodes structurally sound and starts with PACKAGE`() {
        val [asts] = pickle(BOX_UNIT)
        val decoded = AstDecoder.decode(asts) // AstDecoder itself throws on a declared-length mismatch
        decoded shouldHaveSize 1
        decoded.single().tag shouldEqual TastyFormat.PACKAGE()
    }

    // ---- trait / mixin shapes ------------------------------------------------------------------

    @Test
    fun `a trait pickles a bare parent, no APPLY, and a TRAIT flag`() {
        val shape = Scala3ClassDef(PKG, NES("Shape"), kind = Scala3Trait, traitParents = [Scala3TypeRef.OBJECT])
        val unit = Scala3ClassUnit(PKG, NES("Shape"), classDef = shape)
        val [asts] = pickle(unit)

        asts shouldNotContainTag TastyFormat.APPLY()
        asts shouldContainTag TastyFormat.TRAIT()
        templateOf(asts) shouldHaveFirstChildTag TastyFormat.TYPEREF()
    }

    @Test
    fun `a class with a class parent and two mixins pickles APPLY then two IDENTtpt in order`() {
        val base = Scala3TypeRef(PKG, NES("Base"))
        val m1 = Scala3TypeRef(PKG, NES("M1"))
        val m2 = Scala3TypeRef(PKG, NES("M2"))
        val cls = Scala3ClassDef(PKG, NES("Multi"), classParent = base, traitParents = [m1, m2])
        val unit = Scala3ClassUnit(PKG, NES("Multi"), classDef = cls)
        val [asts] = pickle(unit)

        templateOf(asts) shouldHaveChildTags
            listOf(TastyFormat.APPLY(), TastyFormat.IDENTtpt(), TastyFormat.IDENTtpt(), TastyFormat.DEFDEF())
    }

    // ---- variance --------------------------------------------------------------------------

    @Test
    fun `COVARIANT CONTRAVARIANT and INVARIANT differ by exactly one tag and only the named two are emitted`() {
        fun varianceUnit(name: String, variance: Scala3Variance) = Scala3ClassUnit(
            PKG,
            NES(name),
            classDef = Scala3ClassDef(
                PKG,
                NES(name),
                typeParams = [Scala3TypeParam(NES("A"), variance)],
                classParent = Scala3TypeRef.OBJECT,
            ),
        )

        val [cov] = pickle(varianceUnit("Cov", Scala3Variance.COVARIANT))
        val [contra] = pickle(varianceUnit("Contra", Scala3Variance.CONTRAVARIANT))
        val [inv] = pickle(varianceUnit("Inv", Scala3Variance.INVARIANT))

        val invSize = AstDecoder.tags(inv).size
        AstDecoder.tags(cov) shouldHaveSize invSize + 1
        AstDecoder.tags(contra) shouldHaveSize invSize + 1

        AstDecoder.tags(cov) shouldContain TastyFormat.COVARIANT()
        AstDecoder.tags(contra) shouldContain TastyFormat.CONTRAVARIANT()
        AstDecoder.tags(inv) shouldNotContain TastyFormat.COVARIANT()
        AstDecoder.tags(inv) shouldNotContain TastyFormat.CONTRAVARIANT()
    }

    // ---- parameter clauses ------------------------------------------------------------------

    /** The second DEFDEF under the class's TEMPLATE — index 0 is always the primary constructor. */
    private fun methodDefDef(asts: ByteArray): AstNode =
        templateOf(asts).children.filter { it.tag == TastyFormat.DEFDEF() }[1]

    @Test
    fun `a method with no parameter clause emits neither EMPTYCLAUSE nor PARAM`() {
        val method = Scala3DefDef(NES("name"), Scala3TypeRef.UNIT, hasParamClause = false)
        val [asts] = pickle(unitWithMethod("NoClause", method))
        methodDefDef(asts) shouldNotHaveChildTag TastyFormat.EMPTYCLAUSE()
        methodDefDef(asts) shouldNotHaveChildTag TastyFormat.PARAM()
    }

    @Test
    fun `a method with an empty parameter clause emits exactly one EMPTYCLAUSE and no PARAM`() {
        val method = Scala3DefDef(NES("empty"), Scala3TypeRef.UNIT, hasParamClause = true)
        val [asts] = pickle(unitWithMethod("EmptyClause", method))
        methodDefDef(asts) shouldHaveChildTag TastyFormat.EMPTYCLAUSE()
        methodDefDef(asts) shouldNotHaveChildTag TastyFormat.PARAM()
    }

    @Test
    fun `a method with parameters emits one PARAM per parameter and no EMPTYCLAUSE`() {
        val method = Scala3DefDef(
            NES("withParams"),
            Scala3TypeRef.UNIT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.UNIT), Scala3Param(NES("y"), Scala3TypeRef.UNIT)],
        )
        val [asts] = pickle(unitWithMethod("WithParams", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        withClue({ AstDecoder.render(asts) }) { childTags.count { it == TastyFormat.PARAM() } shouldEqual 2 }
        methodDefDef(asts) shouldNotHaveChildTag TastyFormat.EMPTYCLAUSE()
    }

    /**
     * The byte-level link between `ArrowShapeGroundTruthTest`'s real-scalac measurement and
     * `defDef()`'s own production code. A method-level TYPEPARAM must be the FIRST DEFDEF child (before any
     * PARAM clause) and its own flag shape must match `constructorLevelTypeParam`'s exactly -- if this
     * test ever fails after a `defDef()` edit, the pickler drifted from the measured shape, not this test.
     */
    @Test
    fun `a method-level TYPEPARAM matches ArrowShapeGroundTruthTest's measured shape and is the first DEFDEF child`() {
        val method = Scala3DefDef(
            NES("identity"),
            Scala3TypeRef.typeParam(NES("A")),
            typeParams = listOf(Scala3TypeParam(NES("A"))),
            params = listOf(Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A")))),
        )
        val [asts] = pickle(unitWithMethod("Poly", method))
        val defDef = methodDefDef(asts)
        val typeParam = defDef.child(TastyFormat.TYPEPARAM()).shouldNotBeNull()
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
        withClue("identity's TYPEPARAM shape drifted from the real-scalac measurement:\n" + AstDecoder.render(asts)) {
            flatTags(typeParam) shouldEqual expectedKettleShape
        }
        withClue("TYPEPARAM must be the first DEFDEF child, before the PARAM clause:\n" + AstDecoder.render(asts)) {
            defDef.children.indexOf(typeParam) shouldEqual 0
        }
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
            NES("identity"),
            Scala3TypeRef.typeParam(NES("A")),
            typeParams = [Scala3TypeParam(NES("A"))],
            params = [Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A")))],
        )
        val wrap = Scala3DefDef(
            NES("wrap"),
            Scala3TypeRef(NES("kettle.sample"), NES("Box"), typeArguments = [Scala3TypeRef.typeParam(NES("A"))]),
            typeParams = [Scala3TypeParam(NES("A"))],
            params = [Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A")))],
        )
        val unit = Scala3ClassUnit(
            PKG,
            NES("Poly"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Poly"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [identity, wrap],
            ),
        )
        val [asts, names] = pickled(unit)
        val decoded = AstDecoder.decode(asts, names) // throws on any declared-length/content mismatch

        val root = decoded.single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        val template = typedef.children.first { it.tag == TastyFormat.TEMPLATE() }
        val defDefs = template.children.filter { it.tag == TastyFormat.DEFDEF() }
        val identityDefDef = defDefs.single { it.name == "identity" }
        val wrapDefDef = defDefs.single { it.name == "wrap" }

        // Each own TYPEPARAM is the first child, each own PARAM/return type carries a TYPEREFdirect.
        [identityDefDef, wrapDefDef].forAll { defDef ->
            defDef shouldHaveFirstChildTag TastyFormat.TYPEPARAM()
            val param = defDef.child(TastyFormat.PARAM()).shouldNotBeNull()
            param shouldContainTag TastyFormat.TYPEREFdirect()
        }
        decoded.isNotEmpty().shouldBeTrue()
    }

    private fun unitWithMethod(className: String, method: Scala3DefDef): Scala3SourceUnit = Scala3ClassUnit(
        PKG,
        NES(className),
        classDef = Scala3ClassDef(PKG, NES(className), classParent = Scala3TypeRef.OBJECT, methods = [method]),
    )

    // ---- extension methods --------------------------------------------------------------------

    private fun unitWithObjectMethods(objectName: String, methods: List<Scala3DefDef>): Scala3SourceUnit =
        Scala3ObjectUnit(
            PKG,
            NES(objectName),
            objectDef = Scala3ObjectDef(PKG, NES(objectName), methods = methods),
        )

    /** The single module-class TEMPLATE of [asts]'s only object. */
    private fun soleModuleClassTemplateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
    }

    @Test
    fun `an extension with a receiver and no own params pickles the zero-own-params clause shape with EXTENSION last`() {
        val boxRef = Scala3TypeRef(PKG, NES("Box"))
        val method = Scala3DefDef(NES("double"), INT, receiverParam = Scala3Param(NES("self"), boxRef))
        val [asts, names] = pickled(unitWithObjectMethods("DoubleExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "double" }

        defDefNode shouldHaveClauseTags ExtensionGroundTruthTest.EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS
        defDefNode shouldHaveLastChildTag ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG
        val receiverParam = defDefNode.children.first { it.tag == TastyFormat.PARAM() }
        receiverParam.name shouldEqual "self"
        receiverParam.child(TastyFormat.TYPEREF()) shouldHaveName "Box"
    }

    @Test
    fun `an extension with a receiver and one own param pickles PARAM SPLITCLAUSE PARAM with receiver first`() {
        val boxRef = Scala3TypeRef(PKG, NES("Box"))
        val method = Scala3DefDef(
            NES("plus"),
            INT,
            receiverParam = Scala3Param(NES("self"), boxRef),
            params = [Scala3Param(NES("n"), INT)],
        )
        val [asts, names] = pickled(unitWithObjectMethods("PlusExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "plus" }

        defDefNode shouldHaveClauseTags ExtensionGroundTruthTest.EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        params shouldHaveNames listOf("self", "n")
        defDefNode shouldHaveLastChildTag ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG
    }

    @Test
    fun `the EXTENSION byte is written after the return-type tree, not before it`() {
        val boxRef = Scala3TypeRef(PKG, NES("Box"))
        val method = Scala3DefDef(NES("double"), INT, receiverParam = Scala3Param(NES("self"), boxRef))
        val [asts, names] = pickled(unitWithObjectMethods("DoubleExt2", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "double" }

        defDefNode.children.last().tag shouldEqual ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG
        val secondToLast = defDefNode.children[defDefNode.children.size - 2]
        secondToLast.tag shouldNotEqual TastyFormat.PARAM()
        secondToLast.tag shouldNotEqual TastyFormat.EMPTYCLAUSE()
        secondToLast.tag shouldNotEqual TastyFormat.SPLITCLAUSE()
    }

    @Test
    fun `a method with no receiverParam emits zero EXTENSION and zero SPLITCLAUSE bytes`() {
        val method = Scala3DefDef(NES("plain"), INT, params = [Scala3Param(NES("n"), INT)])
        val [asts] = pickled(unitWithObjectMethods("PlainExt", [method]))
        asts shouldNotContainTag TastyFormat.EXTENSION()
        asts shouldNotContainTag TastyFormat.SPLITCLAUSE()
    }

    @Test
    fun `two same-named extension methods on different receiver types pickle as independent DEFDEFs each with its own receiver and EXTENSION`() {
        val boxRef = Scala3TypeRef(PKG, NES("Box"))
        val moneyRef = Scala3TypeRef(PKG, NES("Money"))
        val onBox = Scala3DefDef(NES("describe"), STRING, receiverParam = Scala3Param(NES("self"), boxRef))
        val onMoney = Scala3DefDef(NES("describe"), STRING, receiverParam = Scala3Param(NES("self"), moneyRef))
        val [asts, names] = pickled(unitWithObjectMethods("DescribeExt", [onBox, onMoney]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefs = template.children.filter { it.tag == TastyFormat.DEFDEF() && it.name == "describe" }

        defDefs shouldHaveNodeCount 2
        defDefs.forAll { d ->
            d shouldHaveLastChildTag ExtensionGroundTruthTest.EXTENSION_MODIFIER_TAG
            withClue({ AstDecoder.render(asts, names) }) {
                d.children.count { it.tag == TastyFormat.PARAM() } shouldEqual 1
            }
        }
        val receiverTypeNames = defDefs.map { d ->
            d.children
                .first { it.tag == TastyFormat.PARAM() }
                .child(TastyFormat.TYPEREF())
                ?.name
        }
        withClue({ AstDecoder.render(asts, names) }) { receiverTypeNames shouldEqual listOf("Box", "Money") }
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after extension support was added`() {
        val [asts, names] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
        names.size shouldEqual 19
    }

    @Test
    fun `SOLO_PRE_ENUM_ASTS is still byte-identical after extension support was added`() {
        val [asts] = pickle(SOLO)
        asts shouldBeAstBytes SOLO_PRE_ENUM_ASTS
    }

    // ---- contextual (using) clauses -----------------------------------------------------------

    @Test
    fun `a using-only method pickles PARAM EMPTYCLAUSE with GIVEN on the sole PARAM`() {
        val method = Scala3DefDef(
            NES("greetUsing"),
            STRING,
            contextParams = [Scala3Param(NES("logger"), COLOR_REF)],
            params = [],
            hasParamClause = true,
        )
        val [asts, names] = pickled(unitWithObjectMethods("GreetUsing", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetUsing" }

        defDefNode shouldHaveClauseTags USING_PLUS_EMPTY_CLAUSE_TAGS
        val param = defDefNode.children.first { it.tag == TastyFormat.PARAM() }
        param.name shouldEqual "logger"
        param shouldHaveParamFlagTags listOf(GIVEN_FLAG_TAG)
    }

    @Test
    fun `a using clause plus a regular own param pickles PARAM SPLITCLAUSE PARAM with GIVEN only on the first`() {
        val method = Scala3DefDef(
            NES("greetMixed"),
            STRING,
            contextParams = [Scala3Param(NES("logger"), COLOR_REF)],
            params = [Scala3Param(NES("name"), STRING)],
        )
        val [asts, names] = pickled(unitWithObjectMethods("GreetMixed", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetMixed" }

        defDefNode shouldHaveClauseTags USING_PLUS_REGULAR_CLAUSE_TAGS
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        params shouldHaveNames listOf("logger", "name")
        params[0] shouldHaveParamFlagTags listOf(GIVEN_FLAG_TAG)
        params[1] shouldHaveParamFlagTags []
    }

    @Test
    fun `two context parameters pickle as two consecutive GIVEN-flagged PARAMs with no SPLITCLAUSE between them`() {
        val method = Scala3DefDef(
            NES("greetTwo"),
            STRING,
            contextParams = [Scala3Param(NES("logger"), COLOR_REF), Scala3Param(NES("extra"), STRING)],
            params = [],
        )
        val [asts, names] = pickled(unitWithObjectMethods("GreetTwo", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "greetTwo" }

        defDefNode shouldHaveClauseTags listOf(TastyFormat.PARAM(), TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        params shouldHaveNames listOf("logger", "extra")
        params.forAll {
            it shouldHaveParamFlagTags listOf(GIVEN_FLAG_TAG)
        }
    }

    @Test
    fun `a context parameter plus an extension receiver plus own params pickles the measured combined shape`() {
        val boxRef = Scala3TypeRef(PKG, NES("Box"))
        val method = Scala3DefDef(
            NES("described"),
            INT,
            contextParams = [Scala3Param(NES("logger"), COLOR_REF)],
            receiverParam = Scala3Param(NES("b"), boxRef),
            params = [Scala3Param(NES("n"), INT)],
        )
        val [asts, names] = pickled(unitWithObjectMethods("DescribedExt", [method]))
        val template = soleModuleClassTemplateOf(asts, names)
        val defDefNode = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "described" }

        defDefNode shouldHaveClauseTags
            listOf(
                TastyFormat.PARAM(),
                TastyFormat.SPLITCLAUSE(),
                TastyFormat.PARAM(),
                TastyFormat.SPLITCLAUSE(),
                TastyFormat.PARAM(),
            )
        val params = defDefNode.children.filter { it.tag == TastyFormat.PARAM() }
        params shouldHaveNames listOf("logger", "b", "n")
        params[0] shouldHaveParamFlagTags listOf(GIVEN_FLAG_TAG)
        params[1] shouldHaveParamFlagTags []
        params[2] shouldHaveParamFlagTags []
        defDefNode shouldHaveLastChildTag TastyFormat.EXTENSION()
    }

    @Test
    fun `an empty contextParams list emits zero GIVEN bytes`() {
        val method = Scala3DefDef(NES("plainGreet"), STRING, params = [Scala3Param(NES("name"), STRING)])
        val [asts] = pickled(unitWithObjectMethods("PlainGreet", [method]))
        asts shouldNotContainTag TastyFormat.GIVEN()
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after contextual-clause support was added`() {
        val [asts, names] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
        names.size shouldEqual 19
    }

    @Test
    fun `SOLO_PRE_ENUM_ASTS is still byte-identical after contextual-clause support was added`() {
        val [asts] = pickle(SOLO)
        asts shouldBeAstBytes SOLO_PRE_ENUM_ASTS
    }

    // ---- type-parameter-typed members --------------------------------------------------------

    @Test
    fun `a member typed as an enclosing type parameter pickles IDENTtpt-TYPEREF-THIS and never an address form`() {
        val [asts] = pickle(BOX_UNIT)
        asts shouldContainTag TastyFormat.THIS()
        asts shouldNotContainTag TastyFormat.SHAREDtype()
        asts shouldNotContainTag TastyFormat.SHAREDterm()
        asts shouldNotContainTag TastyFormat.TYPEREFdirect()
        asts shouldNotContainTag TastyFormat.TYPEREFsymbol()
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
        ctorParams: List<Scala3Param> = [Scala3Param(NES("x"), INT), Scala3Param(NES("y"), INT)],
        caseAccessors: List<Scala3ValDef> = [Scala3ValDef(NES("x"), INT), Scala3ValDef(NES("y"), INT)],
    ): Scala3SourceUnit {
        val cls = Scala3ClassDef(
            PKG,
            NES("Point"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE],
            kind = if (isCase) Scala3CaseClass(caseAccessors) else Scala3PlainClass,
            ctorParams = ctorParams,
        )
        return Scala3ClassUnit(PKG, NES("Point"), classDef = cls)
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
        val [asts, names] = pickled(pointCaseClass())
        namedTypedefOf(asts, names) shouldHaveChildTag TastyFormat.CASE()
    }

    @Test
    fun `the primary constructor DEFDEF has exactly two PARAM children x y in order and no EMPTYCLAUSE`() {
        val [asts, names] = pickled(pointCaseClass())
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        val params = ctor.children.filter { it.tag == TastyFormat.PARAM() }
        params shouldHaveNames listOf("x", "y")
        ctor shouldNotHaveChildTag TastyFormat.EMPTYCLAUSE()
    }

    @Test
    fun `the TEMPLATE carries two case-accessor PARAM children named x y flagged CASEaccessor`() {
        val [asts, names] = pickled(pointCaseClass())
        val template = namedTemplateOf(asts, names)
        val accessors = template.children.filter { it.tag == TastyFormat.PARAM() && it.name in ["x", "y"] }
        accessors shouldHaveNodeCount 2
        accessors.forAll { p ->
            p shouldHaveChildTag TastyFormat.CASEaccessor()
        }
    }

    @Test
    fun `the parent sequence is APPLY then two IDENTtpt naming Product and Serializable`() {
        val [asts, names] = pickled(pointCaseClass())
        val parentNodes = namedTemplateOf(
            asts,
            names,
        ).children.filter { it.tag == TastyFormat.APPLY() || it.tag == TastyFormat.IDENTtpt() }
        withClue({ AstDecoder.render(asts, names) }) { parentNodes.first().tag shouldEqual TastyFormat.APPLY() }
        val identNames = parentNodes.filter { it.tag == TastyFormat.IDENTtpt() }.map { it.name }
        withClue({ AstDecoder.render(asts, names) }) { identNames shouldEqual listOf("Product", "Serializable") }
    }

    @Test
    fun `an isCase false class with empty ctorParams still pickles the golden Box bytes byte-for-byte`() {
        // BOX_UNIT is isCase=false with empty ctorParams already — proves the change is additive.
        val [asts, names] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
        names.size shouldEqual 19
    }

    @Test
    fun `a class with ctorParams but isCase false produces PARAM nodes and no CASE flag`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("PlainCtor"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(NES("a"), INT)],
        )
        val unit = Scala3ClassUnit(PKG, NES("PlainCtor"), classDef = cls)
        val [asts, names] = pickled(unit)
        namedTypedefOf(asts, names) shouldNotHaveChildTag TastyFormat.CASE()
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        ctor.children.filter { it.tag == TastyFormat.PARAM() } shouldHaveNames listOf("a")
    }

    // ---- enum roots -----------------------------------------------------------------------------

    @Test
    fun `an enum root pickles exactly the measured ENUM SEALED ABSTRACT flag set`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3ClassUnit(PKG, NES("Color"), classDef = cls)
        val [asts, names] = pickled(unit)
        namedTypedefOf(asts, names) shouldHaveFlagTags EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS
    }

    @Test
    fun `an enum root's TEMPLATE parents include an IDENTtpt naming Enum resolved under scala reflect`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3ClassUnit(PKG, NES("Color"), classDef = cls)
        val [asts, names] = pickled(unit)
        val template = namedTemplateOf(asts, names)
        val enumParent = template.children.firstOrNull { it.tag == TastyFormat.IDENTtpt() && it.name == "Enum" }
        val enumParentNode = withClue({ AstDecoder.render(asts, names) }) { enumParent.shouldNotBeNull() }
        val typeRefNode = enumParentNode.children.first { it.tag == TastyFormat.TYPEREF() }
        val pkgRef = typeRefNode.children.first { it.tag == TastyFormat.TERMREFpkg() }
        pkgRef shouldHaveName "scala.reflect"
        pkgRef.name shouldNotEqual "scala"
    }

    @Test
    fun `three Child annotations pickle in order each naming Child and carrying a by-name term reference`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            annotations = listOf("RED", "GREEN", "BLUE").map {
                Scala3Annotation(argument = TermOwnerArg(COLOR_REF, NES(it)))
            },
        )
        val unit = Scala3ClassUnit(PKG, NES("Color"), classDef = cls)
        val [asts, names] = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val annotations = typeDef.children.filter { it.tag == TastyFormat.ANNOTATION() }
        annotations shouldHaveNodeCount 3
        annotations.map { ann -> ann.children.first { it.tag == TastyFormat.TYPEREF() } } shouldHaveNames
            listOf("Child", "Child", "Child")
        // The case reference lives inside APPLY(TYPEAPPLY(SELECTin(NEW(...), <init>), TERMREF <case>))
        // — a type-ARGUMENT position (Child[Red.type]), not a bare term child of ANNOTATION. See
        // this pickler's own `annotation` KDoc for why: a flatter shape typechecks but crashes real
        // dotc's exhaustivity extractor.
        val caseRefs = annotations.map { ann ->
            val apply = ann.children.first { it.tag == TastyFormat.APPLY() }
            val typeApply = apply.children.first { it.tag == TastyFormat.TYPEAPPLY() }
            typeApply.children.first { it.tag == TastyFormat.TERMREF() }
        }
        caseRefs shouldHaveNames listOf("RED", "GREEN", "BLUE")
    }

    @Test
    fun `a class with isEnum false writes no ENUM SEALED ABSTRACT flag and no annotation node`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Plain"),
            classParent = Scala3TypeRef.OBJECT,
        )
        val unit = Scala3ClassUnit(PKG, NES("Plain"), classDef = cls)
        val [asts, names] = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        typeDef shouldNotHaveChildTag TastyFormat.ENUM()
        typeDef shouldNotHaveChildTag TastyFormat.SEALED()
        typeDef shouldNotHaveChildTag TastyFormat.ABSTRACT()
        typeDef shouldNotHaveChildTag TastyFormat.ANNOTATION()
    }

    @Test
    fun `GOLDEN_BOX_ASTS is still byte-identical after enum-root support was added`() {
        val [asts, names] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
        names.size shouldEqual 19
    }

    // ---- sealed roots and class-shaped @Child --------------------------------

    @Test
    fun `a sealed trait root's flag order matches SealedGroundTruthTest's measured order`() {
        val cls = Scala3ClassDef(PKG, NES("Shape"), kind = Scala3Trait, isSealed = true)
        val unit = Scala3ClassUnit(PKG, NES("Shape"), classDef = cls)
        val [asts, names] = pickled(unit)
        namedTypedefOf(asts, names) shouldHaveFlagTags SealedGroundTruthTest.SEALED_TRAIT_ROOT_FLAG_TAGS
    }

    @Test
    fun `a sealed abstract class root's flag order matches SealedGroundTruthTest's measured order`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Expr"),
            classParent = Scala3TypeRef.OBJECT,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3ClassUnit(PKG, NES("Expr"), classDef = cls)
        val [asts, names] = pickled(unit)
        namedTypedefOf(asts, names) shouldHaveFlagTags SealedGroundTruthTest.SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS
    }

    @Test
    fun `an enum root's flag order still matches EnumGroundTruthTest's measured order after the reorder`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        val unit = Scala3ClassUnit(PKG, NES("Color"), classDef = cls)
        val [asts, names] = pickled(unit)
        namedTypedefOf(asts, names) shouldHaveFlagTags EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS
    }

    @Test
    fun `a class-shaped Child argument pickles TYPEREF then TERMREFpkg, never TERMREF`() {
        val circleRef = Scala3TypeRef(PKG, NES("Circle"))
        val cls = Scala3ClassDef(
            PKG,
            NES("Shape"),
            kind = Scala3Trait,
            isSealed = true,
            annotations = [Scala3Annotation(argument = TypeArg(circleRef))],
        )
        val unit = Scala3ClassUnit(PKG, NES("Shape"), classDef = cls)
        val [asts, names] = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val ann = typeDef.children.first { it.tag == TastyFormat.ANNOTATION() }
        val typeApply = ann
            .child(TastyFormat.APPLY())
            .shouldNotBeNull()
            .child(TastyFormat.TYPEAPPLY())
            .shouldNotBeNull()
        val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }
        withClue({ AstDecoder.render(asts, names) }) {
            [argNode.tag, argNode.children.single().tag] shouldEqual SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS
        }
        argNode shouldHaveName "Circle"
        withClue({ AstDecoder.render(asts, names) }) { argNode.tag shouldNotEqual TastyFormat.TERMREF() }
    }

    @Test
    fun `a top-level term-shaped Child argument pickles TERMREF then TERMREFpkg`() {
        val cls = Scala3ClassDef(
            PKG,
            NES("Result"),
            kind = Scala3Trait,
            isSealed = true,
            annotations = [
                Scala3Annotation(argument = TermPackageArg(PKG, NES("Loading"))),
            ],
        )
        val unit = Scala3ClassUnit(PKG, NES("Result"), classDef = cls)
        val [asts, names] = pickled(unit)
        val typeDef = namedTypedefOf(asts, names)
        val ann = typeDef.children.first { it.tag == TastyFormat.ANNOTATION() }
        val typeApply = ann
            .child(TastyFormat.APPLY())
            .shouldNotBeNull()
            .child(TastyFormat.TYPEAPPLY())
            .shouldNotBeNull()
        val argNode = typeApply.children.first { it.tag != TastyFormat.SELECTin() }
        argNode shouldHaveTag TastyFormat.TERMREF()
        argNode shouldHaveName "Loading"
        val qualifier = argNode.children.single()
        qualifier shouldHaveTag TastyFormat.TERMREFpkg()
        qualifier shouldHaveName PKG.toString()
    }

    @Test
    fun `the companion-owned Child argument pickles byte-identically to before`() {
        val colorRef = Scala3TypeRef(PKG, NES("Color"))
        val cls = Scala3ClassDef(
            PKG,
            NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            annotations = [
                Scala3Annotation(argument = TermOwnerArg(colorRef, NES("RED"))),
            ],
        )
        val unit = Scala3ClassUnit(PKG, NES("Color"), classDef = cls)
        val [asts] = pickle(unit)
        asts shouldBeAstBytes ENUM_CHILD_PRE_05_03_ASTS
    }

    // ---- enum companions ------------------------------------------------------------------------

    private fun colorEnumObject(
        enumCases: List<Scala3EnumCase> = ["RED", "GREEN", "BLUE"].mapIndexed {
            i,
            n,
            ->
            Scala3EnumCase(NES(n), i, COLOR_REF)
        },
        typeAliases: List<Scala3TypeAlias> = [],
        methods: List<Scala3DefDef> = [],
    ): Scala3SourceUnit {
        val obj = Scala3ObjectDef(
            PKG,
            NES("Color"),
            traitParents = [Scala3TypeRef.MIRROR_SUM],
            methods = methods,
            enumCases = enumCases,
            typeAliases = typeAliases,
        )
        return Scala3ObjectUnit(PKG, NES("Color"), objectDef = obj)
    }

    private fun moduleClassTemplateOf(
        asts: ByteArray,
        names: List<String>,
        moduleClassName: String,
    ): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == moduleClassName }
        return moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
    }

    @Test
    fun `enum cases pickle three VALDEFs in ordinal order typed as the enum and flagged CASE STATIC ENUM`() {
        val [asts, names] = pickled(colorEnumObject())
        val template = moduleClassTemplateOf(asts, names, "Color$")
        val caseNames = ["RED", "GREEN", "BLUE"]
        val valDefs = template.children.filter { it.tag == TastyFormat.VALDEF() && it.name in caseNames }
        valDefs shouldHaveNames caseNames
        valDefs.forAll { v ->
            v shouldHaveFlagTags EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS
            val typeRefNode = v.children.first { it.tag == TastyFormat.TYPEREF() }
            typeRefNode shouldHaveName "Color"
        }
    }

    @Test
    fun `a MirroredMonoType type alias pickles a TYPEDEF whose body is a bare type reference, not a TEMPLATE`() {
        val [asts, names] = pickled(
            colorEnumObject(
                typeAliases = [
                    Scala3TypeAlias(
                        NES("MirroredMonoType"),
                        COLOR_REF,
                    ),
                ],
            ),
        )
        val template = moduleClassTemplateOf(asts, names, "Color$")
        val alias = template.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "MirroredMonoType" }
        withClue({ AstDecoder.render(asts, names) }) { alias.child(TastyFormat.TEMPLATE()).shouldBeNull() }
        val typeRefNode = alias.children.first { it.tag == TastyFormat.TYPEREF() }
        typeRefNode shouldHaveName "Color"
    }

    @Test
    fun `an enum companion's values method pickles the applied-type result node`() {
        val values = Scala3DefDef(NES("values"), Scala3TypeRef.array(COLOR_REF), hasParamClause = false)
        val [asts, names] = pickled(colorEnumObject(methods = listOf(values)))
        val template = moduleClassTemplateOf(asts, names, "Color$")
        val valuesDefDef = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "values" }
        val resultType = valuesDefDef.children.first()
        resultType shouldHaveTag EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG
    }

    @Test
    fun `an enum companion's Mirror Sum trait parent decodes as naming Sum under Mirror`() {
        val [asts, names] = pickled(colorEnumObject())
        val template = moduleClassTemplateOf(asts, names, "Color$")
        val sumParent = template.children.first { it.tag == TastyFormat.IDENTtpt() && it.name == "Sum" }
        val typeRefNode = sumParent.children.first { it.tag == TastyFormat.TYPEREF() }
        val thisNode = typeRefNode.children.first { it.tag == TastyFormat.THIS() }
        val mirrorRef = thisNode.children.first { it.tag == TastyFormat.TYPEREF() }
        mirrorRef shouldHaveName "Mirror$"
    }

    @Test
    fun `an object with empty enumCases and empty typeAliases pickles byte-identically to before this task`() {
        val [asts] = pickle(SOLO)
        asts shouldBeAstBytes SOLO_PRE_ENUM_ASTS
    }

    // ---- owner-qualified and applied type references --------------------------------------------

    /** The decoded result-type node of a synthetic zero-arg `get` method on a throwaway object. */
    private fun pickleObjectMethodResultType(returnType: Scala3TypeRef): AstNode {
        val obj = Scala3ObjectDef(
            PKG,
            NES("TypeRefs"),
            methods = [Scala3DefDef(NES("get"), returnType, hasParamClause = false)],
        )
        val unit = Scala3ObjectUnit(PKG, NES("TypeRefs"), objectDef = obj)
        val [asts, names] = pickled(unit)
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "TypeRefs$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val get = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "get" }
        return get.children.first()
    }

    @Test
    fun `an owner-qualified type reference pickles TYPEREF-THIS-TYPEREF-TERMREFpkg naming Mirror Product`() {
        // Measured (EnumGroundTruthTest): TYPEREF(Sum) THIS TYPEREF(Mirror$) TERMREFpkg(scala.deriving);
        // reproduced here with Product instead of Sum.
        val resultType = pickleObjectMethodResultType(Scala3TypeRef.MIRROR_PRODUCT)
        resultType.tag shouldEqual TastyFormat.TYPEREF()
        resultType.name shouldEqual "Product"
        val thisNode = resultType.children.first()
        thisNode.tag shouldEqual TastyFormat.THIS()
        val moduleRef = thisNode.children.first()
        moduleRef.tag shouldEqual TastyFormat.TYPEREF()
        moduleRef.name shouldEqual "Mirror$"
        val pkgRef = moduleRef.children.first()
        pkgRef.tag shouldEqual TastyFormat.TERMREFpkg()
        pkgRef.name shouldEqual "scala.deriving"
    }

    @Test
    fun `an applied type reference pickles APPLIEDtpt with an Array head and one type argument`() {
        val resultType = pickleObjectMethodResultType(Scala3TypeRef.array(Scala3TypeRef(PKG, NES("Color"))))
        resultType.tag shouldEqual TastyFormat.APPLIEDtpt()
        val head = resultType.children[0]
        head.tag shouldEqual TastyFormat.TYPEREF()
        head.name shouldEqual "Array"
        val arg = resultType.children[1]
        arg.tag shouldEqual TastyFormat.TYPEREF()
        arg.name shouldEqual "Color"
    }

    @Test
    fun `an Array of a wildcard pickles a TYPEBOUNDStpt argument bounded by AnyRef`() {
        val resultType = pickleObjectMethodResultType(Scala3TypeRef.array(Scala3TypeRef.ANY_REF_WILDCARD))
        resultType.tag shouldEqual TastyFormat.APPLIEDtpt()
        val bounds = resultType.children[1]
        bounds.tag shouldEqual TastyFormat.TYPEBOUNDStpt()
        bounds.children.map { it.name } shouldEqual listOf("Nothing", "AnyRef")
    }

    @Test
    fun `a two-level owner chain recurses through both owners, not just depth 1`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        val resultType = pickleObjectMethodResultType(leaf)
        resultType.name shouldEqual "Leaf"

        val thisNode1 = resultType.children.first()
        thisNode1.tag shouldEqual TastyFormat.THIS()
        val midModuleRef = thisNode1.children.first()
        midModuleRef.name shouldEqual "Mid$"

        val thisNode2 = midModuleRef.children.first()
        thisNode2.tag shouldEqual TastyFormat.THIS()
        val rootModuleRef = thisNode2.children.first()
        rootModuleRef.name shouldEqual "Root$"
        rootModuleRef.children.first().tag shouldEqual TastyFormat.TERMREFpkg()
        rootModuleRef.children.first().name shouldEqual "a.b"
    }

    @Test
    fun `an applied type-parameter reference still throws naming the reference`() {
        val ref = Scala3TypeRef.typeParam(NES("T")).withTypeArguments([Scala3TypeRef.ANY])
        val obj = Scala3ObjectDef(PKG, NES("BadTypeParam"), methods = [Scala3DefDef(NES("get"), ref)])
        val unit = Scala3ObjectUnit(PKG, NES("BadTypeParam"), objectDef = obj)
        val error = shouldThrow<IllegalArgumentException> {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        error.message.shouldNotBeNull() shouldContain "T"
    }

    // ---- rejections --------------------------------------------------------------------------

    // ---- objects, companions and the $package facade ----------------------------------------

    /** Direct-child flag tags: single-byte category-0 tags, same definition `EnumGroundTruthTest` uses. */
    private fun AstNode.measuredFlagTags(): List<Int> = children
        .filter {
            it.children.isEmpty() && it.tag < TastyFormat.firstNatTreeTag()
        }.map { it.tag }

    @Test
    fun `a standalone object pickles a VALDEF then an OBJECTCLASS TYPEDEF, both flagged OBJECT, with a SELFDEF`() {
        val [asts, names] = pickled(SOLO)
        val decoded = AstDecoder.decode(asts, names) // decoding to completion validates every declared length
        val root = decoded.single()
        root shouldHaveChildTags listOf(TastyFormat.TERMREFpkg(), TastyFormat.VALDEF(), TastyFormat.TYPEDEF())

        val valDef = root.child(TastyFormat.VALDEF()).shouldNotBeNull()
        valDef.name shouldEqual "Solo"
        valDef shouldHaveChildTag TastyFormat.OBJECT()
        valDef shouldNotHaveChildTag TastyFormat.SYNTHETIC()
        valDef.children[0].tag shouldEqual TastyFormat.IDENTtpt()
        valDef.children[1].tag shouldEqual TastyFormat.APPLY()

        val typeDef = root.child(TastyFormat.TYPEDEF()).shouldNotBeNull()
        typeDef shouldHaveName "Solo$"
        typeDef shouldHaveChildTag TastyFormat.OBJECT()
        typeDef shouldNotHaveChildTag TastyFormat.SYNTHETIC()

        val template = typeDef.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val selfDefs = template.children.filter { it.tag == TastyFormat.SELFDEF() }
        selfDefs shouldHaveNodeCount 1
        val selfDef = selfDefs.single()
        val singletonTpt = selfDef.child(TastyFormat.SINGLETONtpt()).shouldNotBeNull()
        val termRef = singletonTpt.children.first()
        termRef.tag shouldEqual TastyFormat.TERMREF()
        termRef.name shouldEqual "Solo"
        termRef.children.first().tag shouldEqual TastyFormat.TERMREFpkg()

        template shouldHaveChildTags
            listOf(TastyFormat.APPLY(), TastyFormat.SELFDEF(), TastyFormat.DEFDEF(), TastyFormat.DEFDEF())
    }

    /** [methodDefDef] over a decode that resolves name refs. */
    private fun namedMethodDefDef(asts: ByteArray, names: List<String>): AstNode =
        namedTemplateOf(asts, names).children.filter { it.tag == TastyFormat.DEFDEF() }[1]

    @Test
    fun `a module singleton parameter pickles SINGLETONtpt over a package-qualified TERMREF`() {
        val registry = Scala3TypeRef.ModuleSingleton(Scala3TypeRef(PKG, NES("Registry")))
        val method = Scala3DefDef(
            NES("use"),
            Scala3TypeRef.UNIT,
            params = [Scala3Param(NES("r"), registry)],
        )
        val [asts, names] = pickled(unitWithMethod("UsesObject", method))

        val param = namedMethodDefDef(asts, names).child(TastyFormat.PARAM()).shouldNotBeNull()
        val singleton = param.child(TastyFormat.SINGLETONtpt()).shouldNotBeNull()
        val termRef = singleton.children.single()
        termRef.tag shouldEqual TastyFormat.TERMREF()
        termRef shouldHaveName "Registry"
        termRef.children.single().tag shouldEqual TastyFormat.TERMREFpkg()
        withClue({ AstDecoder.render(asts) }) { param shouldNotHaveChildTag TastyFormat.TYPEREF() }
    }

    @Test
    fun `a nested module singleton return type pickles SINGLETONtpt over an owner-qualified TERMREF`() {
        val inner = Scala3TypeRef.ModuleSingleton(
            Scala3TypeRef(null, NES("Inner"), owner = Scala3TypeRef(PKG, NES("Outer"))),
        )
        val method = Scala3DefDef(NES("give"), inner, hasParamClause = true)
        val [asts, names] = pickled(unitWithMethod("GivesObject", method))

        val singleton = namedMethodDefDef(asts, names).child(TastyFormat.SINGLETONtpt()).shouldNotBeNull()
        val termRef = singleton.children.single()
        termRef.tag shouldEqual TastyFormat.TERMREF()
        termRef shouldHaveName "Inner"
        termRef.children.first().tag shouldEqual TastyFormat.THIS()
    }

    @Test
    fun `a module singleton inside an applied type pickles as SINGLETONtpt in the argument`() {
        val registry = Scala3TypeRef.ModuleSingleton(Scala3TypeRef(PKG, NES("Registry")))
        val method = Scala3DefDef(
            NES("all"),
            Scala3TypeRef(NES("scala.collection.immutable"), NES("List"), typeArguments = [registry]),
            hasParamClause = true,
        )
        val [asts] = pickle(unitWithMethod("ListsObjects", method))

        val applied = methodDefDef(asts).child(TastyFormat.APPLIEDtpt()).shouldNotBeNull()
        applied.child(TastyFormat.SINGLETONtpt()).shouldNotBeNull()
    }

    @Test
    fun `isSynthetic adds SYNTHETIC after OBJECT on both the VALDEF and the TYPEDEF`() {
        val [asts, names] = pickled(TOPS)
        val root = AstDecoder.decode(asts, names).single()
        val valDef = root.child(TastyFormat.VALDEF()).shouldNotBeNull()
        val typeDef = root.child(TastyFormat.TYPEDEF()).shouldNotBeNull()
        valDef shouldHaveChildTag TastyFormat.OBJECT()
        valDef shouldHaveChildTag TastyFormat.SYNTHETIC()
        typeDef shouldHaveChildTag TastyFormat.OBJECT()
        typeDef shouldHaveChildTag TastyFormat.SYNTHETIC()
    }

    @Test
    fun `a companion pair pickles TYPEDEF then VALDEF then TYPEDEF, resolving to Pair and Pair-dollar`() {
        val [asts, names] = pickled(PAIR)
        val root = AstDecoder.decode(asts, names).single()
        root shouldHaveDefinitionOrder
            listOf(TastyFormat.TYPEDEF() to "Pair", TastyFormat.VALDEF() to "Pair", TastyFormat.TYPEDEF() to "Pair$")
    }

    @Test
    fun `object members pickle through the same DEFDEF and VALDEF encoders the class half uses`() {
        val [asts, names] = pickled(TOPS)
        val root = AstDecoder.decode(asts, names).single()
        val template = root
            .child(TastyFormat.TYPEDEF())
            .shouldNotBeNull()
            .child(TastyFormat.TEMPLATE())
            .shouldNotBeNull()
        val topFun = template.children.first { it.tag == TastyFormat.DEFDEF() && it.name == "topFun" }
        topFun shouldHaveFirstChildTag TastyFormat.PARAM()
        topFun.children.filter { it.tag == TastyFormat.EMPTYCLAUSE() }.shouldBeEmpty()
        withClue(
            AstDecoder.render(asts, names),
        ) {
            template.children.shouldExist { it.tag == TastyFormat.VALDEF() && it.name == "topVal" }
        }
    }

    @Test
    fun `no address back-reference tag is ever written for any object shape`() {
        [SOLO, PAIR, TOPS].forAll { unit ->
            val [asts, names] = pickled(unit)
            asts.shouldNotContainTag(TastyFormat.SHAREDtype(), names)
            asts.shouldNotContainTag(TastyFormat.SHAREDterm(), names)
            asts.shouldNotContainTag(TastyFormat.TYPEREFsymbol(), names)
            asts.shouldNotContainTag(TastyFormat.TYPEREFdirect(), names)
        }
    }

    @Test
    fun `pickling an object with an applied generic member type no longer throws — it pickles APPLIEDtpt`() {
        // requireNoTypeArguments was replaced with requireSupportedReference, which only
        // rejects an applied TYPE-PARAMETER reference (see the throwing test below).
        val appliedRef = Scala3TypeRef(PKG, NES("Box"), typeArguments = [Scala3TypeRef.ANY])
        val obj = Scala3ObjectDef(PKG, NES("Generic"), methods = [Scala3DefDef(NES("get"), appliedRef)])
        val unit = Scala3ObjectUnit(PKG, NES("Generic"), objectDef = obj)
        val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
        asts shouldContainTag TastyFormat.APPLIEDtpt()
    }

    @Test
    fun `pickling an object with a member typed as a type parameter throws naming the parameter`() {
        val obj = Scala3ObjectDef(
            PKG,
            NES("NoTypeParam"),
            methods = [Scala3DefDef(NES("get"), Scala3TypeRef.typeParam(NES("T")))],
        )
        val unit = Scala3ObjectUnit(PKG, NES("NoTypeParam"), objectDef = obj)
        val error = shouldThrow<IllegalArgumentException> {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        error.message.shouldNotBeNull() shouldContain "T"
    }

    // ---- rejections --------------------------------------------------------------------------

    @Test
    fun `pickling a unit with an applied generic type argument no longer throws — it pickles APPLIEDtpt`() {
        val appliedRef = Scala3TypeRef(PKG, NES("Box"), typeArguments = [Scala3TypeRef.ANY])
        val cls = Scala3ClassDef(
            PKG,
            NES("Generic"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [Scala3DefDef(NES("get"), appliedRef)],
        )
        val unit = Scala3ClassUnit(PKG, NES("Generic"), classDef = cls)
        val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
        asts shouldContainTag TastyFormat.APPLIEDtpt()
    }

    // ---- nested classes as companion-object members ---------------------------------------------

    /**
     * A miniature `Either.Left` shape: `Left`, a generic case class, lives in `Either`'s companion's
     * [Scala3ObjectDef.nestedClasses], with its own companion in [Scala3ObjectDef.nestedObjects] — the
     * companion-object-member model, never a class-body-nested `Scala3ClassDef`.
     */
    private fun nestedEitherUnit(): Scala3SourceUnit {
        val eitherOwner = Scala3TypeRef(PKG, NES("Either"))
        val leftClass = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Left"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(NES("A"), Scala3Variance.COVARIANT)],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.typeParam(NES("A")))]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.typeParam(NES("A")))],
            owner = eitherOwner,
        )
        val leftCompanion = Scala3ObjectDef(packageName = PKG, simpleName = NES("Left"))
        val eitherObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Either"),
            nestedClasses = [leftClass],
            nestedObjects = [leftCompanion],
        )
        return Scala3ObjectUnit(PKG, NES("Either"), objectDef = eitherObject)
    }

    @Test
    fun `a nested case class pickles TYPEDEF VALDEF TYPEDEF into the companion's own module-class TEMPLATE`() {
        val [asts, names] = pickled(nestedEitherUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val order = template.children
            .filter { it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF() }
            .map { it.tag to it.name }
        // The trailing triple matches ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS's own Inner
        // triple order (TYPEDEF, VALDEF, TYPEDEF) -- this relocates it from Outer's class TEMPLATE into
        // the companion's module-class TEMPLATE, but the triple's own internal order is unchanged.
        ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS.subList(4, 7) shouldEqual
            listOf(TastyFormat.TYPEDEF(), TastyFormat.VALDEF(), TastyFormat.TYPEDEF())
        template shouldHaveDefinitionOrder
            listOf(TastyFormat.TYPEDEF() to "Left", TastyFormat.VALDEF() to "Left", TastyFormat.TYPEDEF() to "Left$")
    }

    @Test
    fun `a private nested class pickles the PRIVATE LOCAL flags scalac writes for a private companion member`() {
        val shape = Scala3TypeRef(PKG, NES("Shape"))
        val hidden = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Hidden"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [shape],
            owner = shape,
            isPrivate = true,
        )
        val shapeObject = Scala3ObjectDef(packageName = PKG, simpleName = NES("Shape"), nestedClasses = [hidden])
        val [asts, names] = pickled(Scala3ObjectUnit(PKG, NES("Shape"), objectDef = shapeObject))
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Shape$" }
        val hiddenTypedef = moduleClass
            .child(TastyFormat.TEMPLATE())
            .shouldNotBeNull()
            .children
            .first { it.tag == TastyFormat.TYPEDEF() && it.name == "Hidden" }
        hiddenTypedef shouldHaveFlagTags listOf(TastyFormat.PRIVATE(), TastyFormat.LOCAL())
    }

    @Test
    fun `a private nested object pickles PRIVATE OBJECT LOCAL on its value and its module class`() {
        val shape = Scala3TypeRef(PKG, NES("Shape"))
        val hidden = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Hidden"),
            traitParents = [shape],
            isPrivate = true,
        )
        val shapeObject = Scala3ObjectDef(packageName = PKG, simpleName = NES("Shape"), nestedObjects = [hidden])
        val [asts, names] = pickled(Scala3ObjectUnit(PKG, NES("Shape"), objectDef = shapeObject))
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Shape$" }
        val members = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull().children
        val flags = listOf(TastyFormat.PRIVATE(), TastyFormat.OBJECT(), TastyFormat.LOCAL())
        members.first { it.tag == TastyFormat.VALDEF() && it.name == "Hidden" } shouldHaveFlagTags flags
        members.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Hidden$" } shouldHaveFlagTags flags
    }

    @Test
    fun `a def with a package qualifier pickles PRIVATEqualified naming the package`() {
        val apply = Scala3DefDef(
            name = NES("apply"),
            returnType = Scala3TypeRef(PKG, NES("Box")),
            params = [Scala3Param(NES("v"), Scala3TypeRef.OBJECT)],
            privateWithin = PKG,
        )
        val plain = apply.copy(name = NES("plain"), privateWithin = null)
        val box = Scala3ObjectDef(packageName = PKG, simpleName = NES("Box"), methods = [apply, plain])
        val [asts, names] = pickled(Scala3ObjectUnit(PKG, NES("Box"), objectDef = box))
        val root = AstDecoder.decode(asts, names).single()
        val members = root.children
            .first { it.tag == TastyFormat.TYPEDEF() && it.name == "Box$" }
            .child(TastyFormat.TEMPLATE())
            .shouldNotBeNull()
            .children
        val qualified = members.first { it.tag == TastyFormat.DEFDEF() && it.name == "apply" }
        qualified.child(TastyFormat.PRIVATEqualified()).shouldNotBeNull()
        members
            .first { it.tag == TastyFormat.DEFDEF() && it.name == "plain" }
            .child(TastyFormat.PRIVATEqualified())
            .shouldBeNull()
    }

    @Test
    fun `a private object that is not a member of an owner is rejected`() {
        val hidden = Scala3ObjectDef(packageName = PKG, simpleName = NES("Hidden"), isPrivate = true)
        shouldThrow<IllegalArgumentException> {
            pickled(Scala3ObjectUnit(PKG, NES("Hidden"), objectDef = hidden))
        }
    }

    @Test
    fun `an owner-qualified nested-class reference pickles the same shape Mirror Product already proved`() {
        // Side by side with `an owner-qualified type reference pickles TYPEREF-THIS-TYPEREF-TERMREFpkg
        // naming Mirror Product` above: exactly the same TYPEREF/THIS/TYPEREF(OBJECTCLASS)/TERMREFpkg
        // shape, just naming Either$Left instead of Mirror$Product -- the reuse the measured verdict promised.
        val leftRef = Scala3TypeRef(null, NES("Left"), owner = Scala3TypeRef(PKG, NES("Either")))
        val resultType = pickleObjectMethodResultType(leftRef)
        resultType.tag shouldEqual TastyFormat.TYPEREF()
        resultType.name shouldEqual "Left"
        val thisNode = resultType.children.first()
        thisNode.tag shouldEqual TastyFormat.THIS()
        val moduleRef = thisNode.children.first()
        moduleRef.tag shouldEqual TastyFormat.TYPEREF()
        moduleRef.name shouldEqual "Either$"
        val pkgRef = moduleRef.children.first()
        pkgRef.tag shouldEqual TastyFormat.TERMREFpkg()
        pkgRef.name shouldEqual PKG.toString()
    }

    @Test
    fun `a nested generic class's own type-parameter self-reference qualifies through its owner chain`() {
        // Getting this wrong produces TASTY that decodes but resolves A against a non-existent top-level
        // arrow.core.Left -- this test proves the owner-chain qualification this needs.
        val [asts, names] = pickled(nestedEitherUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val leftTypeDef = template.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Left" }
        val leftTemplate = leftTypeDef.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val valueAccessor = leftTemplate.children.first { it.tag == TastyFormat.PARAM() && it.name == "value" }
        val typeRefNode = valueAccessor.children.first { it.tag == TastyFormat.TYPEREF() }
        typeRefNode shouldHaveName "A"

        val this1 = typeRefNode.children.first()
        this1.tag shouldEqual TastyFormat.THIS()
        val leftSelfRef = this1.children.first()
        leftSelfRef.tag shouldEqual TastyFormat.TYPEREF()
        leftSelfRef.name shouldEqual "Left"

        val this2 = leftSelfRef.children.first()
        this2.tag shouldEqual TastyFormat.THIS()
        val eitherModuleRef = this2.children.first()
        eitherModuleRef.tag shouldEqual TastyFormat.TYPEREF()
        eitherModuleRef.name shouldEqual "Either$"

        val pkgRef = eitherModuleRef.children.first()
        pkgRef.tag shouldEqual TastyFormat.TERMREFpkg()
        pkgRef.name shouldEqual PKG.toString()
    }

    @Test
    fun `a top-level class's own type-parameter self-reference is byte-identical to before this task`() {
        // Regression guard for the typeRef() type-parameter branch rewrite: a top-level enclosing class
        // (enclosing.owner == null) must still route through TERMREFpkg, never THIS-TYPEREF-THIS.
        val [asts] = pickle(BOX_UNIT)
        asts shouldBeAstBytes GOLDEN_BOX_ASTS
    }

    /**
     * A `sealed class BodyMode { data object Memory }` shape: `Memory` has no matching entry in
     * [Scala3ObjectDef.nestedClasses], so it pickles through the standalone-singleton branch, owner-qualified
     * against `BodyMode` itself rather than against a sibling nested class's own `owner`.
     */
    private fun standaloneNestedUnit(): Scala3SourceUnit {
        val memory = Scala3ObjectDef(packageName = PKG, simpleName = NES("Memory"))
        val bodyModeObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("BodyMode"),
            nestedObjects = [memory],
        )
        return Scala3ObjectUnit(PKG, NES("BodyMode"), objectDef = bodyModeObject)
    }

    /**
     * An `Either` shape carrying BOTH a paired nested case class (`Left`, with its own companion) and a
     * standalone nested singleton (`Memory`, no matching [Scala3ObjectDef.nestedClasses] entry), with the
     * standalone entry listed FIRST in [Scala3ObjectDef.nestedObjects] to probe the member append order.
     */
    private fun mixedNestedUnit(): Scala3SourceUnit {
        val leftClass = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Left"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(NES("A"), Scala3Variance.COVARIANT)],
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("value"), Scala3TypeRef.typeParam(NES("A")))]),
            ctorParams = [Scala3Param(NES("value"), Scala3TypeRef.typeParam(NES("A")))],
            owner = Scala3TypeRef(PKG, NES("Either")),
        )
        val leftCompanion = Scala3ObjectDef(packageName = PKG, simpleName = NES("Left"))
        val memory = Scala3ObjectDef(packageName = PKG, simpleName = NES("Memory"))
        val eitherObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Either"),
            nestedClasses = [leftClass],
            nestedObjects = [memory, leftCompanion],
        )
        return Scala3ObjectUnit(PKG, NES("Either"), objectDef = eitherObject)
    }

    @Test
    fun `a standalone nested object pickles VALDEF and TYPEDEF into the enclosing module-class TEMPLATE`() {
        val [asts, names] = pickled(standaloneNestedUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "BodyMode$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        template shouldHaveDefinitionOrder listOf(TastyFormat.VALDEF() to "Memory", TastyFormat.TYPEDEF() to "Memory$")

        val [rawAsts, nameTable] = pickle(standaloneNestedUnit())
        rawAsts shouldBeAstBytes GOLDEN_STANDALONE_NESTED_ASTS
        nameTable.size shouldEqual 24
    }

    /** `Outer.Mid` is a nested class; `Deep` is an object in `Mid`'s companion: `Outer.Mid.Deep`. */
    private fun objectInNestedUnit(): Scala3SourceUnit {
        val outerRef = Scala3TypeRef(PKG, NES("Outer"))
        val mid = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Mid"),
            classParent = Scala3TypeRef.OBJECT,
            owner = outerRef,
        )
        val deep = Scala3ObjectDef(packageName = PKG, simpleName = NES("Deep"))
        val midCompanion = Scala3ObjectDef(packageName = PKG, simpleName = NES("Mid"), nestedObjects = [deep])
        val outerObject = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Outer"),
            nestedClasses = [mid],
            nestedObjects = [midCompanion],
        )
        return Scala3ObjectUnit(PKG, NES("Outer"), objectDef = outerObject)
    }

    @Test
    fun `an object nested in a nested class companion pickles under that companion and qualifies through the full owner chain`() {
        val [asts, names] = pickled(objectInNestedUnit())
        val root = AstDecoder.decode(asts, names).single()
        val outerModule = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Outer$" }
        val outerTemplate = outerModule.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val midModule = outerTemplate.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Mid$" }
        val midTemplate = midModule.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        midTemplate shouldHaveDefinitionOrder
            listOf(TastyFormat.VALDEF() to "Deep", TastyFormat.TYPEDEF() to "Deep$")
        val deepModule = midTemplate.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Deep$" }
        val template = deepModule.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        val selfDef = template.child(TastyFormat.SELFDEF()).shouldNotBeNull()
        val ownerPattern = Regex("""TYPEREF\(\d+\) name="(\w+\$)"""")
        val owners = AstDecoder.render(selfDef).lines().mapNotNull { ownerPattern.find(it)?.groupValues?.get(1) }
        owners shouldContainExactly ["Mid$", "Outer$"]
    }

    @Test
    fun `paired nested members precede standalone nested objects in the module-class TEMPLATE`() {
        val [asts, names] = pickled(mixedNestedUnit())
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() && it.name == "Either$" }
        val template = moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
        template shouldHaveDefinitionOrder
            listOf(
                TastyFormat.TYPEDEF() to "Left",
                TastyFormat.VALDEF() to "Left",
                TastyFormat.TYPEDEF() to "Left$",
                TastyFormat.VALDEF() to "Memory",
                TastyFormat.TYPEDEF() to "Memory$",
            )

        val [rawAsts, nameTable] = pickle(mixedNestedUnit())
        rawAsts shouldBeAstBytes GOLDEN_MIXED_NESTED_ASTS
        nameTable.size shouldEqual 33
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
        val [asts, names] = pickled(GBOX_UNIT)
        asts.shouldBeAstBytes(GOLDEN_GENERIC_CTOR_ASTS, names)
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }

        // The type-param-clause's FIRST child is a fresh TYPEPARAM (133), NOT a SHAREDtype (61) back-reference
        // to the class-level TYPEPARAM.
        val firstChild = ctor.children.first()
        firstChild shouldHaveTag TastyFormat.TYPEPARAM()
        withClue({ AstDecoder.render(asts, names) }) { firstChild.tag shouldNotEqual TastyFormat.SHAREDtype() }

        // The item PARAM subtree contains a TYPEREFdirect (63) local-symbol address, not the owner-qualified
        // by-name Box#T chain.
        val itemParam = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == "item" }
        itemParam shouldContainTag TastyFormat.TYPEREFdirect()
    }

    /**
     * A NON-generic class's primary constructor is unaffected by the generic-ctor self-reference shape:
     * no `TYPEPARAM` clause (there
     * are no class type parameters to re-emit), no `TYPEREFdirect` (nothing self-references), and the `n`
     * PARAM keeps the plain `IDENTtpt -> TYPEREF` by-name form every ordinary (non-type-param) constructor
     * value parameter always used.
     */
    @Test
    fun `a non-generic class's primary constructor is byte-identical to the earlier shape`() {
        val [asts, names] = pickled(PLAIN_CTOR_UNIT)
        val ctor = namedTemplateOf(asts, names).children.first { it.tag == TastyFormat.DEFDEF() && it.name == "<init>" }
        ctor shouldNotContainTag TastyFormat.TYPEPARAM()
        ctor shouldNotContainTag TastyFormat.TYPEREFdirect()

        val nParam = ctor.children.first { it.tag == TastyFormat.PARAM() && it.name == "n" }
        nParam shouldHaveFirstChildTag TastyFormat.IDENTtpt()
        val typeRefNode = nParam.children
            .first()
            .children
            .first()
        typeRefNode shouldHaveTag TastyFormat.TYPEREF()
        typeRefNode shouldHaveName "Int"
    }

    companion {
        private val PKG = NES("kettle.emitted")

        /** `TastyFormat.GIVEN()` -- the ONE new flag byte the `using`-clause encoding needs (tag 37). */
        val GIVEN_FLAG_TAG: Int = TastyFormat.GIVEN()

        /** `def f(using x: T)(y: U): R` -- SPLITCLAUSE separates the using clause from a NON-EMPTY own clause. */
        val USING_PLUS_REGULAR_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /** `def f(using x: T)(): R` -- EMPTYCLAUSE is self-delimiting; NO SPLITCLAUSE precedes it. */
        val USING_PLUS_EMPTY_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())

        private val BOX_UNIT = Scala3ClassUnit(
            PKG,
            NES("Box"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Box"),
                typeParams = listOf(Scala3TypeParam(NES("A"), Scala3Variance.COVARIANT)),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(Scala3DefDef(NES("get"), Scala3TypeRef.typeParam(NES("A")))),
                values = listOf(Scala3ValDef(NES("stored"), Scala3TypeRef.typeParam(NES("A")))),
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
        private val GBOX_UNIT = Scala3ClassUnit(
            PKG,
            NES("GBox"),
            classDef = Scala3ClassDef(
                PKG,
                NES("GBox"),
                typeParams = [Scala3TypeParam(NES("T"))],
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = [Scala3Param(NES("item"), Scala3TypeRef.typeParam(NES("T")))],
            ),
        )

        /** `class Plain(val n: Int)` — a non-generic control for the same [GOLDEN_GENERIC_CTOR_ASTS] guard. */
        private val PLAIN_CTOR_UNIT = Scala3ClassUnit(
            PKG,
            NES("Plain"),
            classDef = Scala3ClassDef(
                PKG,
                NES("Plain"),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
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
        private val COLOR_REF = Scala3TypeRef(PKG, NES("Color"))

        private val SOLO = Scala3ObjectUnit(
            packageName = PKG,
            rootName = NES("Solo"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Solo"),
                methods = [Scala3DefDef(NES("greet"), STRING)],
            ),
        )
        private val PAIR = Scala3ClassAndObjectUnit(
            packageName = PKG,
            rootName = NES("Pair"),
            classDef = Scala3ClassDef(PKG, NES("Pair"), classParent = Scala3TypeRef.OBJECT),
            objectDef = Scala3ObjectDef(PKG, NES("Pair")),
        )
        private val TOPS = Scala3ObjectUnit(
            packageName = PKG,
            rootName = NES($$"Tops$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES($$"Tops$package"),
                isSynthetic = true,
                methods = [
                    Scala3DefDef(
                        NES("topFun"),
                        INT,
                        params = [Scala3Param(NES("x"), INT)],
                    ),
                ],
                values = [Scala3ValDef(NES("topVal"), INT)],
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
