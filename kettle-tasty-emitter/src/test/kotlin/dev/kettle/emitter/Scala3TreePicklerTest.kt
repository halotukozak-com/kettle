package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden bytes plus structural assertions against the 03-01/03-03 measured shapes.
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
    private fun templateOf(asts: ByteArray): dev.kettle.emitter.support.AstNode {
        val root = AstDecoder.decode(asts).single()
        val typedef = root.children.first { it.tag == TastyFormat.TYPEDEF() }
        return typedef.children.first { it.tag == TastyFormat.TEMPLATE() }
    }

    private fun typedefOf(asts: ByteArray): dev.kettle.emitter.support.AstNode {
        val root = AstDecoder.decode(asts).single()
        return root.children.first { it.tag == TastyFormat.TYPEDEF() }
    }

    // ---- golden bytes -------------------------------------------------------------------------

    @Test
    fun `pickling the golden Box unit returns exactly the measured 86 ASTs bytes`() {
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
        val shape = Scala3ClassDef(PKG, "Shape", isTrait = true, traitParents = listOf(Scala3TypeRef.OBJECT))
        val unit = Scala3SourceUnit(PKG, "Shape", classDef = shape)
        val (asts, _) = pickle(unit)

        val tags = AstDecoder.tags(asts)
        assertFalse(tags.contains(TastyFormat.APPLY())) { AstDecoder.render(asts) }
        assertTrue(tags.contains(TastyFormat.TRAIT())) { AstDecoder.render(asts) }
        assertEquals(TastyFormat.TYPEREF(), templateOf(asts).children.first().tag) { AstDecoder.render(asts) }
    }

    @Test
    fun `a class with a class parent and two mixins pickles APPLY then two IDENTtpt in order`() {
        val base = Scala3TypeRef(PKG, "Base")
        val m1 = Scala3TypeRef(PKG, "M1")
        val m2 = Scala3TypeRef(PKG, "M2")
        val cls = Scala3ClassDef(PKG, "Multi", classParent = base, traitParents = listOf(m1, m2))
        val unit = Scala3SourceUnit(PKG, "Multi", classDef = cls)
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
            name,
            classDef = Scala3ClassDef(
                PKG,
                name,
                typeParams = listOf(Scala3TypeParam("A", variance)),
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
    private fun methodDefDef(asts: ByteArray): dev.kettle.emitter.support.AstNode =
        templateOf(asts).children.filter { it.tag == TastyFormat.DEFDEF() }[1]

    @Test
    fun `a method with no parameter clause emits neither EMPTYCLAUSE nor PARAM`() {
        val method = Scala3DefDef("name", Scala3TypeRef.UNIT, hasParamClause = false)
        val (asts, _) = pickle(unitWithMethod("NoClause", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertFalse(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.PARAM())) { AstDecoder.render(asts) }
    }

    @Test
    fun `a method with an empty parameter clause emits exactly one EMPTYCLAUSE and no PARAM`() {
        val method = Scala3DefDef("empty", Scala3TypeRef.UNIT, hasParamClause = true)
        val (asts, _) = pickle(unitWithMethod("EmptyClause", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertTrue(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.PARAM())) { AstDecoder.render(asts) }
    }

    @Test
    fun `a method with parameters emits one PARAM per parameter and no EMPTYCLAUSE`() {
        val method = Scala3DefDef(
            "withParams",
            Scala3TypeRef.UNIT,
            params = listOf(Scala3Param("x", Scala3TypeRef.UNIT), Scala3Param("y", Scala3TypeRef.UNIT)),
        )
        val (asts, _) = pickle(unitWithMethod("WithParams", method))
        val childTags = methodDefDef(asts).children.map { it.tag }
        assertEquals(2, childTags.count { it == TastyFormat.PARAM() }) { AstDecoder.render(asts) }
        assertFalse(childTags.contains(TastyFormat.EMPTYCLAUSE())) { AstDecoder.render(asts) }
    }

    private fun unitWithMethod(className: String, method: Scala3DefDef): Scala3SourceUnit =
        Scala3SourceUnit(
            PKG,
            className,
            classDef = Scala3ClassDef(PKG, className, classParent = Scala3TypeRef.OBJECT, methods = listOf(method)),
        )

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

    // ---- rejections --------------------------------------------------------------------------

    @Test
    fun `pickling a unit with an objectDef throws because objects land in plan 03-05`() {
        val objectDef = Scala3ObjectDef(PKG, "Obj")
        val unit = Scala3SourceUnit(PKG, "Obj", objectDef = objectDef)
        val error = assertThrows(IllegalArgumentException::class.java) {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        assertTrue(error.message!!.contains(unit.fullName)) { "unexpected message: ${error.message}" }
    }

    @Test
    fun `pickling a unit with an applied generic type argument throws naming the reference`() {
        val appliedRef = Scala3TypeRef(PKG, "Box", typeArguments = listOf(Scala3TypeRef.ANY))
        val cls = Scala3ClassDef(
            PKG,
            "Generic",
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(Scala3DefDef("get", appliedRef)),
        )
        val unit = Scala3SourceUnit(PKG, "Generic", classDef = cls)
        val error = assertThrows(IllegalArgumentException::class.java) {
            Scala3TreePickler(NameTableWriter()).pickle(unit)
        }
        assertTrue(error.message!!.contains(appliedRef.toString())) { "unexpected message: ${error.message}" }
    }

    companion object {
        private const val PKG = "kettle.emitted"

        private val BOX_UNIT = Scala3SourceUnit(
            PKG,
            "Box",
            classDef = Scala3ClassDef(
                PKG,
                "Box",
                typeParams = listOf(Scala3TypeParam("A", Scala3Variance.COVARIANT)),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(Scala3DefDef("get", Scala3TypeRef.typeParam("A"))),
                values = listOf(Scala3ValDef("stored", Scala3TypeRef.typeParam("A"))),
            ),
        )

        /** The measured 86-byte ASTs section for [BOX_UNIT] (03-03-PLAN.md `<ground_truth>`). */
        private val GOLDEN_BOX_ASTS: ByteArray = hexToBytes(
            "80 d4 40 83 83 d0 84 9c cd 85 8e 85 a3 88 75 86 40 87 75 88 40 87 06 16 1c 88 8c b0 8a 8f 5f 75 8d " +
                "40 8c 75 8d 40 8c 82 94 89 85 8b 85 a4 88 75 86 40 87 75 88 40 87 2d 75 90 40 87 20 82 8b 91 2d 6f " +
                "85 75 85 5a 75 84 40 83 81 8a 92 6f 85 75 85 5a 75 84 40 83",
        )

        private fun hexToBytes(hex: String): ByteArray =
            hex.trim().split(Regex("\\s+")).map { it.toInt(16).toByte() }.toByteArray()
    }
}
