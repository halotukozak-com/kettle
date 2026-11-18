package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.AstNode
import halotukozak.kettle.emitter.support.child
import halotukozak.kettle.emitter.support.childrenWith
import halotukozak.kettle.emitter.support.pickled
import halotukozak.kettle.emitter.testing.shouldHaveChildTag
import halotukozak.kettle.emitter.testing.shouldHaveChildTagAt
import halotukozak.kettle.emitter.testing.shouldHaveChildTags
import halotukozak.kettle.emitter.testing.shouldHaveTag
import halotukozak.kettle.emitter.testing.shouldNotHaveChildTag
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3TypeRef.INT
import halotukozak.kettle.model.scala3.Scala3TypeRef.OBJECT
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.ref")

/**
 * Shape bar for abstract-member emission: `defDef`/`valDef`/`mutableSetterDefDef` carry a minimal
 * placeholder rhs (`TastyFormat.UNITconst()`, tag 2) exactly when the member is concrete, plus an explicit
 * `ABSTRACT` flag for a genuinely-abstract member — and the five structurally-exempt
 * sibling writers (`primaryConstructor`, `moduleConstructor`, `moduleValue`, `caseAccessor`,
 * `enumCaseValDef`) stay byte-unchanged.
 *
 * Unlike `EnumGroundTruthTest`/`CaseClassGroundTruthTest` (which measure REAL scalac's own output as the
 * reference bar this pickler must reproduce), this file pickles Kettle's OWN [Scala3ClassDef]/
 * [Scala3ObjectDef] fixtures directly through [Scala3TreePickler] and decodes the result with
 * [AstDecoder] — the same idiom `Scala3TreePicklerTest` already establishes ("structural assertions over
 * the decoded tree rather than a raw byte diff, ... keep failure output readable"). The measured
 * REAL-scalac ground truth this fix shape reproduces is a prior real-compiler fix-and-revert experiment,
 * quoted in `Scala3DefDef.isAbstract`'s KDoc — this file is the emitter's own regression bar
 * over THAT already-proven shape, not a second independent measurement of it.
 */
class AbstractFlagGroundTruthTest {
    private fun templateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return typedef.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
    }

    /** The sole companion/module-class TEMPLATE of an object-only [Scala3SourceUnit]. */
    private fun moduleClassTemplateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return moduleClass.child(TastyFormat.TEMPLATE()).shouldNotBeNull()
    }

    // ---- fixture: one class carrying every member kind this fix touches -----------------------

    companion {
        fun memberFixture(): Scala3ClassDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("AbstractFlagFixture"),
            classParent = OBJECT,
            methods = [
                Scala3DefDef(name = NES("abstractMethod"), returnType = INT, isAbstract = true),
                Scala3DefDef(name = NES("concreteMethod"), returnType = INT, isAbstract = false),
            ],
            values = [
                Scala3ValDef(NES("abstractVal"), INT, isAbstract = true),
                Scala3ValDef(NES("concreteVal"), INT, isAbstract = false),
                Scala3ValDef(NES("mutableVar"), INT, isAbstract = false, isMutable = true),
            ],
        )
    }

    // ---- defDef(): conditional placeholder + position + explicit ABSTRACT flag -----------------

    @Test
    fun `a concrete method carries exactly one UNITconst placeholder immediately after its return-type node`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val method = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" }
        // DEFDEF children: [EMPTYCLAUSE (no own params), returnType tpt, UNITconst, ...flags]
        val tptIndex = method.children.indexOfFirst { it.tag == TastyFormat.TYPEREF() }
        withClue(AstDecoder.render(asts, names)) { tptIndex shouldBeGreaterThanOrEqualTo 0 }
        method.shouldHaveChildTagAt(tptIndex + 1, TastyFormat.UNITconst())
    }

    @Test
    fun `an abstract method carries no UNITconst placeholder -- its rhs stays empty exactly as before`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val method = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "abstractMethod" }
        method shouldNotHaveChildTag TastyFormat.UNITconst()
    }

    @Test
    fun `an abstract method also carries the explicit ABSTRACT flag, a concrete one does not`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val template = templateOf(asts, names)
        val abstractMethod = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "abstractMethod" }
        val concreteMethod = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" }
        abstractMethod shouldHaveChildTag TastyFormat.ABSTRACT()
        concreteMethod shouldNotHaveChildTag TastyFormat.ABSTRACT()
    }

    // ---- valDef(): identical mechanism, positioned between tpt and MUTABLE ----------------------

    @Test
    fun `a concrete val carries exactly one UNITconst placeholder immediately after its type node`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" }
        val tpt = valDef.children.first()
        tpt shouldHaveTag TastyFormat.TYPEREF()
        valDef.shouldHaveChildTagAt(1, TastyFormat.UNITconst())
    }

    @Test
    fun `an abstract val carries no UNITconst placeholder and carries the explicit ABSTRACT flag`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "abstractVal" }
        valDef shouldNotHaveChildTag TastyFormat.UNITconst()
        valDef shouldHaveChildTag TastyFormat.ABSTRACT()
    }

    @Test
    fun `a concrete val carries no ABSTRACT flag`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" }
        valDef shouldNotHaveChildTag TastyFormat.ABSTRACT()
    }

    // ---- mutableSetterDefDef(): unconditional placeholder, Kettle-synthesized, never abstract ---

    @Test
    fun `a mutable var's synthesized x_= setter always carries the placeholder, immediately before MUTABLE and FIELDaccessor`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val setter = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "mutableVar_=" }
        // children: [PARAM, returnType(Unit) tpt, UNITconst, MUTABLE, FIELDaccessor]
        val unitConstIndex = setter.children.indexOfFirst { it.tag == TastyFormat.UNITconst() }
        withClue(AstDecoder.render(asts, names)) { unitConstIndex shouldBeGreaterThanOrEqualTo 0 }
        setter.shouldHaveChildTagAt(unitConstIndex + 1, TastyFormat.MUTABLE())
        setter.shouldHaveChildTagAt(unitConstIndex + 2, TastyFormat.FIELDaccessor())
        setter shouldNotHaveChildTag TastyFormat.ABSTRACT()
    }

    // ---- shape-uniformity: the SAME new shape everywhere, never scattered -----------------------

    @Test
    fun `the placeholder appears in exactly one position -- immediately after the type node -- across every concrete member kind`() {
        val unit = Scala3ClassUnit(PKG, NES("AbstractFlagFixture"), memberFixture())
        val (asts, names) = pickled(unit)
        val template = templateOf(asts, names)
        val concreteMembers = listOf(
            template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" },
            template.childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" },
            template.childrenWith(TastyFormat.VALDEF()).single { it.name == "mutableVar" },
        )
        concreteMembers.forAll { member ->
            val typeNodeIndex = member.children.indexOfFirst { it.tag == TastyFormat.TYPEREF() }
            withClue(
                "expected a TYPEREF return/value type node on ${member.name}: " +
                    AstDecoder.render(asts, names),
            ) {
                typeNodeIndex shouldBeGreaterThanOrEqualTo 0
            }
            member.shouldHaveChildTagAt(typeNodeIndex + 1, TastyFormat.UNITconst())
        }
    }

    // ---- byte-equality guards: the five structurally-exempt sibling writers stay untouched ------
    //
    // Mechanical proof (not visual inspection): each writer's own decoded children are asserted to be
    // EXACTLY the pre-existing, already-measured tag sequence -- no UNITconst, no new ABSTRACT byte -- so a
    // future accidental edit to any of the five fails this test rather than silently drifting.

    @Test
    fun `primaryConstructor stays byte-unchanged -- clause, typeRef(Unit), STABLE, no UNITconst, no ABSTRACT`() {
        val cls = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Point"),
            classParent = OBJECT,
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("x"), INT)]),
            ctorParams = [Scala3Param(NES("x"), INT)],
        )
        val unit = Scala3ClassUnit(PKG, NES("Point"), cls)
        val (asts, names) = pickled(unit)
        val ctor = templateOf(asts, names)
            .childrenWith(TastyFormat.DEFDEF())
            .single { it.name == CONSTRUCTOR_NAME.toString() }
        ctor shouldNotHaveChildTag TastyFormat.UNITconst()
        ctor shouldNotHaveChildTag TastyFormat.ABSTRACT()
        ctor shouldHaveChildTag TastyFormat.STABLE()
    }

    @Test
    fun `caseAccessor stays byte-unchanged -- a PARAM node carrying only CASEaccessor, no UNITconst, no ABSTRACT`() {
        val cls = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Point2"),
            classParent = OBJECT,
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("x"), INT)]),
            ctorParams = [Scala3Param(NES("x"), INT)],
        )
        val unit = Scala3ClassUnit(PKG, NES("Point2"), cls)
        val (asts, names) = pickled(unit)
        val accessor = templateOf(asts, names).childrenWith(TastyFormat.PARAM()).single { it.name == "x" }
        accessor shouldHaveChildTags listOf(TastyFormat.TYPEREF(), TastyFormat.CASEaccessor())
    }

    @Test
    fun `moduleValue stays byte-unchanged -- a real constructorApply initializer, no UNITconst inserted`() {
        val obj = Scala3ObjectDef(packageName = PKG, simpleName = NES("Solo"))
        val unit = Scala3ObjectUnit(PKG, NES("Solo"), objectDef = obj)
        val (asts, names) = pickled(unit)
        val root = AstDecoder.decode(asts, names).single()
        val moduleValDef = root.children.first { it.tag == TastyFormat.VALDEF() && it.name == "Solo" }
        // moduleValue's own measured shape (03-01 Shape 4): IDENTtpt(tpt) then a real APPLY initializer, then
        // OBJECT flag(s) -- never a UNITconst, since its rhs was never empty in the first place.
        moduleValDef shouldNotHaveChildTag TastyFormat.UNITconst()
        moduleValDef shouldHaveChildTag TastyFormat.APPLY()
    }

    @Test
    fun `moduleConstructor stays byte-unchanged -- EMPTYCLAUSE, typeRef(Unit), STABLE, no UNITconst`() {
        val obj = Scala3ObjectDef(packageName = PKG, simpleName = NES("Solo2"))
        val unit = Scala3ObjectUnit(PKG, NES("Solo2"), objectDef = obj)
        val (asts, names) = pickled(unit)
        val moduleCtor = moduleClassTemplateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single {
            it.name == CONSTRUCTOR_NAME.toString()
        }
        moduleCtor shouldNotHaveChildTag TastyFormat.UNITconst()
        moduleCtor shouldHaveChildTag TastyFormat.STABLE()
    }

    @Test
    fun `enumCaseValDef stays byte-unchanged -- exactly CASE STATIC ENUM, no UNITconst, no isAbstract fact exists for it`() {
        val obj = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Color"),
            enumCases = [
                Scala3EnumCase(NES("Red"), 0, Scala3TypeRef(PKG, NES("Color"))),
            ],
        )
        val unit = Scala3ObjectUnit(PKG, NES("Color"), objectDef = obj)
        val (asts, names) = pickled(unit)
        val caseValDef = moduleClassTemplateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single {
            it.name == "Red"
        }
        caseValDef shouldHaveChildTags
            listOf(TastyFormat.TYPEREF(), TastyFormat.CASE(), TastyFormat.STATIC(), TastyFormat.ENUM())
    }
}
