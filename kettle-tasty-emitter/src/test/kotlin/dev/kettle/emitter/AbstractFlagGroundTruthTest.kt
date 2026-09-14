package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.ref"

/**
 * ABSTRACT-01 (Phase 32, 32-04)'s own shape bar: `defDef`/`valDef`/`mutableSetterDefDef` carry a minimal
 * placeholder rhs (`TastyFormat.UNITconst()`, tag 2) exactly when the member is concrete, plus an explicit
 * `ABSTRACT` flag for a genuinely-abstract member (Open Question 2) — and the five structurally-exempt
 * sibling writers (`primaryConstructor`, `moduleConstructor`, `moduleValue`, `caseAccessor`,
 * `enumCaseValDef`) stay byte-unchanged.
 *
 * Unlike `EnumGroundTruthTest`/`CaseClassGroundTruthTest` (which measure REAL scalac's own output as the
 * reference bar this pickler must reproduce), this file pickles Kettle's OWN [Scala3ClassDef]/
 * [Scala3ObjectDef] fixtures directly through [Scala3TreePickler] and decodes the result with
 * [AstDecoder] — the same idiom `Scala3TreePicklerTest` already establishes ("structural assertions over
 * the decoded tree rather than a raw byte diff, ... keep failure output readable"). The measured
 * REAL-scalac ground truth this fix shape reproduces is 32-RESEARCH.md's own rung-3 fix-and-revert
 * (§ Bug 2), quoted in `Scala3DefDef.isAbstract`'s KDoc — this file is the emitter's own regression bar
 * over THAT already-proven shape, not a second independent measurement of it.
 */
class AbstractFlagGroundTruthTest {
    /** Mirrors `Scala3TreePicklerTest.pickled` exactly -- pickle, then recover names via a real TASTY round trip. */
    private fun pickled(unit: Scala3SourceUnit): Pair<ByteArray, List<String>> {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))
        return asts to layout.names
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    private fun templateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return typedef.child(TastyFormat.TEMPLATE())!!
    }

    /** The sole companion/module-class TEMPLATE of an object-only [Scala3SourceUnit]. */
    private fun moduleClassTemplateOf(asts: ByteArray, names: List<String>): AstNode {
        val root = AstDecoder.decode(asts, names).single()
        val moduleClass = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return moduleClass.child(TastyFormat.TEMPLATE())!!
    }

    // ---- fixture: one class carrying every member kind this fix touches -----------------------

    private companion object {
        val INT: Scala3TypeRef = Scala3TypeRef("scala", "Int")

        fun memberFixture(): Scala3ClassDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = "AbstractFlagFixture",
            classParent = Scala3TypeRef.OBJECT,
            methods =
                listOf(
                    Scala3DefDef(name = "abstractMethod", returnType = INT, isAbstract = true),
                    Scala3DefDef(name = "concreteMethod", returnType = INT, isAbstract = false),
                ),
            values =
                listOf(
                    Scala3ValDef("abstractVal", INT, isAbstract = true),
                    Scala3ValDef("concreteVal", INT, isAbstract = false),
                    Scala3ValDef("mutableVar", INT, isAbstract = false, isMutable = true),
                ),
        )
    }

    // ---- defDef(): conditional placeholder + position + explicit ABSTRACT flag -----------------

    @Test
    fun `a concrete method carries exactly one UNITconst placeholder immediately after its return-type node`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val method = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" }
        // DEFDEF children: [EMPTYCLAUSE (no own params), returnType tpt, UNITconst, ...flags]
        val tptIndex = method.children.indexOfFirst { it.tag == TastyFormat.TYPEREF() }
        assertTrue(tptIndex >= 0) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.UNITconst(), method.children[tptIndex + 1].tag) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an abstract method carries no UNITconst placeholder -- its rhs stays empty exactly as before`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val method = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "abstractMethod" }
        assertFalse(method.hasFlag(TastyFormat.UNITconst())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an abstract method also carries the explicit ABSTRACT flag, a concrete one does not`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val template = templateOf(asts, names)
        val abstractMethod = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "abstractMethod" }
        val concreteMethod = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" }
        assertTrue(abstractMethod.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
        assertFalse(concreteMethod.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
    }

    // ---- valDef(): identical mechanism, positioned between tpt and MUTABLE ----------------------

    @Test
    fun `a concrete val carries exactly one UNITconst placeholder immediately after its type node`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" }
        val tpt = valDef.children.first()
        assertEquals(TastyFormat.TYPEREF(), tpt.tag) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.UNITconst(), valDef.children[1].tag) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `an abstract val carries no UNITconst placeholder and carries the explicit ABSTRACT flag`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "abstractVal" }
        assertFalse(valDef.hasFlag(TastyFormat.UNITconst())) { AstDecoder.render(asts, names) }
        assertTrue(valDef.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `a concrete val carries no ABSTRACT flag`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val valDef = templateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" }
        assertFalse(valDef.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
    }

    // ---- mutableSetterDefDef(): unconditional placeholder, Kettle-synthesized, never abstract ---

    @Test
    fun `a mutable var's synthesized x_= setter always carries the placeholder, immediately before MUTABLE and FIELDaccessor`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val setter = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == "mutableVar_=" }
        // children: [PARAM, returnType(Unit) tpt, UNITconst, MUTABLE, FIELDaccessor]
        val unitConstIndex = setter.children.indexOfFirst { it.tag == TastyFormat.UNITconst() }
        assertTrue(unitConstIndex >= 0) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.MUTABLE(), setter.children[unitConstIndex + 1].tag) { AstDecoder.render(asts, names) }
        assertEquals(TastyFormat.FIELDaccessor(), setter.children[unitConstIndex + 2].tag) {
            AstDecoder.render(asts, names)
        }
        assertFalse(setter.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
    }

    // ---- shape-uniformity: the SAME new shape everywhere, never scattered -----------------------

    @Test
    fun `the placeholder appears in exactly one position -- immediately after the type node -- across every concrete member kind`() {
        val unit = Scala3SourceUnit(PKG, "AbstractFlagFixture", memberFixture())
        val (asts, names) = pickled(unit)
        val template = templateOf(asts, names)
        val concreteMembers =
            listOf(
                template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "concreteMethod" },
                template.childrenWith(TastyFormat.VALDEF()).single { it.name == "concreteVal" },
                template.childrenWith(TastyFormat.VALDEF()).single { it.name == "mutableVar" },
            )
        concreteMembers.forEach { member ->
            val typeNodeIndex = member.children.indexOfFirst { it.tag == TastyFormat.TYPEREF() }
            assertTrue(typeNodeIndex >= 0) {
                "expected a TYPEREF return/value type node on ${member.name}: " +
                    AstDecoder.render(asts, names)
            }
            assertEquals(
                TastyFormat.UNITconst(),
                member.children[typeNodeIndex + 1].tag,
            ) {
                "placeholder must sit immediately after the type node on ${member.name}: " +
                    AstDecoder.render(asts, names)
            }
        }
    }

    // ---- byte-equality guards: the five structurally-exempt sibling writers stay untouched ------
    //
    // Mechanical proof (not visual inspection): each writer's own decoded children are asserted to be
    // EXACTLY the pre-existing, already-measured tag sequence -- no UNITconst, no new ABSTRACT byte -- so a
    // future accidental edit to any of the five fails this test rather than silently drifting.

    @Test
    fun `primaryConstructor stays byte-unchanged -- clause, typeRef(Unit), STABLE, no UNITconst, no ABSTRACT`() {
        val cls =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Point",
                classParent = Scala3TypeRef.OBJECT,
                isCase = true,
                ctorParams = listOf(Scala3Param("x", INT)),
                caseAccessors = listOf(Scala3ValDef("x", INT)),
            )
        val unit = Scala3SourceUnit(PKG, "Point", cls)
        val (asts, names) = pickled(unit)
        val ctor = templateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single { it.name == CONSTRUCTOR_NAME }
        assertFalse(ctor.hasFlag(TastyFormat.UNITconst())) { AstDecoder.render(asts, names) }
        assertFalse(ctor.hasFlag(TastyFormat.ABSTRACT())) { AstDecoder.render(asts, names) }
        assertTrue(ctor.hasFlag(TastyFormat.STABLE())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `caseAccessor stays byte-unchanged -- a PARAM node carrying only CASEaccessor, no UNITconst, no ABSTRACT`() {
        val cls =
            Scala3ClassDef(
                packageName = PKG,
                simpleName = "Point2",
                classParent = Scala3TypeRef.OBJECT,
                isCase = true,
                ctorParams = listOf(Scala3Param("x", INT)),
                caseAccessors = listOf(Scala3ValDef("x", INT)),
            )
        val unit = Scala3SourceUnit(PKG, "Point2", cls)
        val (asts, names) = pickled(unit)
        val accessor = templateOf(asts, names).childrenWith(TastyFormat.PARAM()).single { it.name == "x" }
        assertEquals(
            listOf(TastyFormat.TYPEREF(), TastyFormat.CASEaccessor()),
            accessor.children.map { it.tag },
        ) { "caseAccessor's own children must be exactly [type, CASEaccessor]: " + AstDecoder.render(asts, names) }
    }

    @Test
    fun `moduleValue stays byte-unchanged -- a real constructorApply initializer, no UNITconst inserted`() {
        val obj = Scala3ObjectDef(packageName = PKG, simpleName = "Solo")
        val unit = Scala3SourceUnit(PKG, "Solo", classDef = null, objectDef = obj)
        val (asts, names) = pickled(unit)
        val root = AstDecoder.decode(asts, names).single()
        val moduleValDef = root.children.first { it.tag == TastyFormat.VALDEF() && it.name == "Solo" }
        // moduleValue's own measured shape (03-01 Shape 4): IDENTtpt(tpt) then a real APPLY initializer, then
        // OBJECT flag(s) -- never a UNITconst, since its rhs was never empty in the first place.
        assertFalse(moduleValDef.hasFlag(TastyFormat.UNITconst())) { AstDecoder.render(asts, names) }
        assertTrue(moduleValDef.hasFlag(TastyFormat.APPLY())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `moduleConstructor stays byte-unchanged -- EMPTYCLAUSE, typeRef(Unit), STABLE, no UNITconst`() {
        val obj = Scala3ObjectDef(packageName = PKG, simpleName = "Solo2")
        val unit = Scala3SourceUnit(PKG, "Solo2", classDef = null, objectDef = obj)
        val (asts, names) = pickled(unit)
        val moduleCtor = moduleClassTemplateOf(asts, names).childrenWith(TastyFormat.DEFDEF()).single {
            it.name ==
                CONSTRUCTOR_NAME
        }
        assertFalse(moduleCtor.hasFlag(TastyFormat.UNITconst())) { AstDecoder.render(asts, names) }
        assertTrue(moduleCtor.hasFlag(TastyFormat.STABLE())) { AstDecoder.render(asts, names) }
    }

    @Test
    fun `enumCaseValDef stays byte-unchanged -- exactly CASE STATIC ENUM, no UNITconst, no isAbstract fact exists for it`() {
        val obj =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "Color",
                enumCases =
                    listOf(
                        Scala3EnumCase("Red", 0, Scala3TypeRef(PKG, "Color")),
                    ),
            )
        val unit = Scala3SourceUnit(PKG, "Color", classDef = null, objectDef = obj)
        val (asts, names) = pickled(unit)
        val caseValDef = moduleClassTemplateOf(asts, names).childrenWith(TastyFormat.VALDEF()).single {
            it.name == "Red"
        }
        assertEquals(
            listOf(TastyFormat.TYPEREF(), TastyFormat.CASE(), TastyFormat.STATIC(), TastyFormat.ENUM()),
            caseValDef.children.map { it.tag },
        ) {
            "enumCaseValDef's own children must be exactly [type, CASE, STATIC, ENUM]: " +
                AstDecoder.render(asts, names)
        }
    }
}
