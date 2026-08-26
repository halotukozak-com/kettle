package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 enum TASTY shape Kettle's DATA-02 pickler (04-06) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo — never from recollection
 * or from `-Yprint-tasty` (broken for multi-field/enum-bearing sources on 3.8.4, see 04-RESEARCH.md
 * Pitfall 2). Mirrors `Scala3ShapeGroundTruthTest`'s structure (03-01) and `CaseClassGroundTruthTest`'s
 * (04-01 Task 1): if one of these fails after a Scala 3 bump, the pickler — not the test — is what has
 * to change.
 *
 * ### Measured `@Child` annotation node sequence (one per enum case, on the sealed root TYPEDEF)
 *
 * The first `@Child` annotation on `Color` (the other two cases reuse this exact node via a `SHAREDtype`
 * back-reference rather than re-emitting it — see Test 3):
 * ```
 * ANNOTATION(173) len=25
 *   TYPEREF(117) name="Child"
 *     <back-reference to scala.annotation.internal>
 *   APPLY(136) len=19
 *     TYPEAPPLY(137) len=17
 *       SELECTin(176) len=6 name="<init>[Signed(<ref127>):scala.annotation.internal.Child]"
 *         NEW(95)
 *           <back-reference to the Child tycon type>
 *         <back-reference>
 *       TERMREFsymbol(114)
 *         THIS(90)
 *           TYPEREFsymbol(116)
 *             <back-reference to the Red case symbol>
 * ```
 * i.e. `@Child[Red.type]` roughly, applied once per case, with the later two cases' annotations sharing
 * the tycon/constructor subtrees by address rather than re-picking them.
 *
 * ### Measured `Mirror.Sum` parent node sequence (on the companion module class TEMPLATE)
 *
 * ```
 * TYPEREF(117) name="Sum"
 *   THIS(90)
 *     TYPEREF(117) name="Mirror$"
 *       TERMREFpkg(64) name="scala.deriving"
 * ```
 * i.e. `scala.deriving.Mirror.Sum`, written as a nested `TYPEREF` whose prefix is `THIS(Mirror$)` rather
 * than a flat qualified reference — the same shape 04-04 must reproduce for `Mirror.Product`.
 */
class EnumGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Compiled) return false

            if (names != other.names) return false
            if (!asts.contentEquals(other.asts)) return false
            if (outDir != other.outDir) return false
            if (tree != other.tree) return false
            if (root != other.root) return false

            return true
        }

        override fun hashCode(): Int {
            var result = names.hashCode()
            result = 31 * result + asts.contentHashCode()
            result = 31 * result + outDir.hashCode()
            result = 31 * result + tree.hashCode()
            result = 31 * result + root.hashCode()
            return result
        }
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-enum-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    /** Direct-child flag tags: single-byte category-0 tags (`tag < firstNatTreeTag`, no operand, no children). */
    private fun AstNode.measuredFlagTags(): List<Int> =
        children
            .filter {
                it.children.isEmpty() && it.tag < TastyFormat.firstNatTreeTag()
            }.map { it.tag }

    /** All non-null `.name` values reachable from [node], including through nested children. */
    private fun collectNames(node: AstNode): List<String> {
        val into = mutableListOf<String>()

        fun visit(n: AstNode) {
            n.name?.let { into += it }
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    companion object {
        //language=Scala
        private val COLOR_SOURCE =
            """
            package kettle.ref

            enum Color:
              case Red, Green, Blue

            """.trimIndent()

        //language=Scala
        private val LEVEL_SOURCE =
            """
            package kettle.ref

            enum Level(val rank: Int):
              case Low extends Level(1)
              case High extends Level(2)

            """.trimIndent()

        /**
         * Measured flag tags on the `Color` sealed-root TYPEDEF, in declaration order. Every Kotlin enum
         * class's Scala 3 root class must carry this exact set for 04-06 to pickle against.
         */
        val ENUM_ROOT_FLAG_TAGS: List<Int> =
            listOf(
                TastyFormat.ENUM(),
                TastyFormat.SEALED(),
                TastyFormat.ABSTRACT(),
            )

        /**
         * Measured flag tags on the `Red` companion-module VALDEF, in declaration order. Every simple
         * Kotlin enum entry's Scala 3 companion `val` must carry this exact set for 04-06 to pickle
         * against.
         */
        val ENUM_CASE_VALDEF_FLAG_TAGS: List<Int> =
            listOf(
                TastyFormat.CASE(),
                TastyFormat.STATIC(),
                TastyFormat.ENUM(),
            )

        /**
         * The measured tag for the enum companion's `values` result type. Real scalac uses `APPLIEDtpt`
         * (a term-tycon application, `tycon_Term arg_Term*`) for `values`'s own return type annotation,
         * NOT `APPLIEDtype` — that tag is reserved for the *private* `$values` field's type instead. Both
         * exist in the same companion; only `values`'s own tag is recorded here since that is the public
         * signature 04-06 must reproduce.
         */
        const val ENUM_VALUES_APPLIED_TAG: Int = 162 // TastyFormat.APPLIEDtpt()

        /** Marks a `scala.annotation.internal.Child` annotation constructor selection, however it is referenced. */
        private const val CHILD_CTOR_MARKER: String = "scala.annotation.internal.Child"

        /** Marks a `scala.annotation.internal.SourceFile` annotation constructor selection. */
        private const val SOURCE_FILE_CTOR_MARKER: String = "scala.annotation.internal.SourceFile"
    }

    @Test
    fun `an enum root class is ENUM plus SEALED plus ABSTRACT and extends scala reflect Enum`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Color", typeDef.name)
        assertEquals(
            ENUM_ROOT_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "enum root flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        val enumParent = template.children.firstOrNull { it.tag == TastyFormat.TYPEREF() && it.name == "Enum" }
        assertNotNull(enumParent, "TEMPLATE must have an Enum parent TYPEREF:\n" + AstDecoder.render(c.asts, c.names))
        val enumParentPkg = enumParent!!.child(TastyFormat.TERMREFpkg())
        assertNotNull(enumParentPkg, "Enum parent must be package-qualified:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals(
            "scala.reflect",
            enumParentPkg!!.name,
            "must extend scala.reflect.Enum, not scala.Enum:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(enumParentPkg.name == "scala", "must NOT be plain scala.Enum")
    }

    @Test
    fun `each simple case is a VALDEF in the companion, not a nested TYPEDEF`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Color\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val caseNames = setOf("Red", "Green", "Blue")

        val valDefs = moduleTemplate.childrenWith(TastyFormat.VALDEF()).filter { it.name in caseNames }
        assertEquals(
            caseNames,
            valDefs.map { it.name }.toSet(),
            "expected Red/Green/Blue as companion VALDEFs:\n" + AstDecoder.render(c.asts, c.names),
        )

        val typeDefs = moduleTemplate.childrenWith(TastyFormat.TYPEDEF()).mapNotNull { it.name }
        assertTrue(
            caseNames.none { it in typeDefs },
            "cases must NOT be nested TYPEDEFs:\n" + AstDecoder.render(c.asts, c.names),
        )

        val redFlags = valDefs.single { it.name == "Red" }.measuredFlagTags()
        assertEquals(
            ENUM_CASE_VALDEF_FLAG_TAGS,
            redFlags,
            "case VALDEF flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `the sealed root carries one Child annotation per case`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        val childAnnotations =
            typeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
                collectNames(ann).any { it.contains(CHILD_CTOR_MARKER) }
            }
        assertEquals(
            3,
            childAnnotations.size,
            "expected one @Child annotation per case:\n" + AstDecoder.render(c.asts, c.names),
        )

        // The full node structure of the first @Child annotation is a fresh (non-back-referenced)
        // subtree — recorded verbatim in this class's KDoc.
        val first = childAnnotations.first()
        assertEquals(TastyFormat.TYPEREF(), first.child(TastyFormat.TYPEREF())?.tag)
        assertEquals("Child", first.child(TastyFormat.TYPEREF())?.name)
        assertTrue(
            collectNames(first).any { it.contains(CHILD_CTOR_MARKER) },
            "first @Child annotation must select the Child constructor:\n" + AstDecoder.render(c.asts, c.names),
        )

        // Exactly one other ANNOTATION exists on the root (SourceFile) and it is NOT a Child annotation.
        val nonChildAnnotations =
            typeDef.childrenWith(TastyFormat.ANNOTATION()).filter { ann ->
                collectNames(ann).any { it.contains(SOURCE_FILE_CTOR_MARKER) }
            }
        assertEquals(
            1,
            nonChildAnnotations.size,
            "expected exactly one SourceFile annotation:\n" + AstDecoder.render(c.asts, c.names),
        )
    }

    @Test
    fun `the companion declares values, valueOf, fromOrdinal and ordinal`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Color\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val defDefNames = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).mapNotNull { it.name }.toSet()
        listOf("values", "valueOf", "fromOrdinal", "ordinal").forEach {
            assertTrue(it in defDefNames, "missing companion member $it:\n" + AstDecoder.render(c.asts, c.names))
        }
        val valuesField = moduleTemplate.childrenWith(TastyFormat.VALDEF()).singleOrNull { it.name == "\$values" }
        assertNotNull(valuesField, "missing private \$values VALDEF:\n" + AstDecoder.render(c.asts, c.names))
        assertTrue(valuesField!!.hasFlag(TastyFormat.PRIVATE()), "\$values must be PRIVATE")
    }

    @Test
    fun `values returns an APPLIEDtpt Array of the enum type`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Color\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val values = moduleTemplate.childrenWith(TastyFormat.DEFDEF()).single { it.name == "values" }
        val resultType = values.children.firstOrNull()
        assertNotNull(resultType, "values must have a result type node:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals(
            ENUM_VALUES_APPLIED_TAG,
            resultType!!.tag,
            "values result type tag drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        val arrayTycon = resultType.children.firstOrNull()
        assertNotNull(arrayTycon, "APPLIEDtpt must have a tycon child:\n" + AstDecoder.render(c.asts, c.names))
        // Cross-version finding: on 3.8.4 the Array tycon is a fresh TYPEREF named "Array"; on the 3.3.8
        // LTS floor it is already a SHAREDtype back-reference to an earlier-written Array TYPEREF (dotc's
        // own interning order differs between these two compiler versions for this one node — not a
        // shape Kettle's pickler needs to replicate, since 04-06 always writes a fresh Array TYPEREF
        // regardless of what dotc happens to intern). Accept either; only assert the resolved name when
        // it is actually a TYPEREF, since SHAREDtype's nat is a byte address, not a name ref (AstNode's
        // own documented caveat) and its coincidentally-resolved `.name` is meaningless.
        assertTrue(
            arrayTycon!!.tag == TastyFormat.TYPEREF() || arrayTycon.tag == TastyFormat.SHAREDtype(),
            "values result type's tycon must be Array (TYPEREF) or a back-reference to it (SHAREDtype):\n" +
                AstDecoder.render(c.asts, c.names),
        )
        if (arrayTycon.tag == TastyFormat.TYPEREF()) {
            assertEquals(
                "Array",
                arrayTycon.name,
                "values must return Array[Color]:\n" + AstDecoder.render(c.asts, c.names),
            )
        }
    }

    @Test
    fun `the companion extends Mirror Sum via a nested type reference`() {
        val c = compile("Color.scala", COLOR_SOURCE, "kettle/ref/Color.tasty")
        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Color\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        // Measured tag sequence (also recorded in this class's KDoc): TYPEREF(Sum) -> THIS -> TYPEREF(Mirror$) -> TERMREFpkg(scala.deriving)
        val sumParent = moduleTemplate.children.firstOrNull { it.tag == TastyFormat.TYPEREF() && it.name == "Sum" }
        assertNotNull(sumParent, "companion must have a Sum parent TYPEREF:\n" + AstDecoder.render(c.asts, c.names))
        val thisNode = sumParent!!.child(TastyFormat.THIS())
        assertNotNull(thisNode, "Sum parent's prefix must be THIS:\n" + AstDecoder.render(c.asts, c.names))
        val mirrorTypeRef = thisNode!!.child(TastyFormat.TYPEREF())
        assertNotNull(
            mirrorTypeRef,
            "THIS must reference the Mirror$ module class:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertEquals("Mirror\$", mirrorTypeRef!!.name)
        val mirrorPkg = mirrorTypeRef.child(TastyFormat.TERMREFpkg())
        assertNotNull(mirrorPkg, "Mirror$ must be package-qualified:\n" + AstDecoder.render(c.asts, c.names))
        assertEquals("scala.deriving", mirrorPkg!!.name)
    }

    @Test
    fun `a parameterised enum still uses the same root shape`() {
        val c = compile("Level.scala", LEVEL_SOURCE, "kettle/ref/Level.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Level", typeDef.name)
        assertEquals(
            ENUM_ROOT_FLAG_TAGS,
            typeDef.measuredFlagTags(),
            "parameterised enum root flag set drifted:\n" + AstDecoder.render(c.asts, c.names),
        )

        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        val ctor = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "<init>" }
        val ctorParams = ctor.childrenWith(TastyFormat.PARAM())
        assertEquals(
            listOf("rank"),
            ctorParams.map { it.name },
            "primary constructor must have one PARAM named rank:\n" + AstDecoder.render(c.asts, c.names),
        )

        val moduleClass = c.root.childrenWith(TastyFormat.TYPEDEF()).single { it.name == "Level\$" }
        val moduleTemplate = moduleClass.child(TastyFormat.TEMPLATE())!!
        val caseNames = setOf("Low", "High")
        val valDefs = moduleTemplate.childrenWith(TastyFormat.VALDEF()).filter { it.name in caseNames }
        assertEquals(
            caseNames,
            valDefs.map { it.name }.toSet(),
            "expected Low/High as companion VALDEFs:\n" + AstDecoder.render(c.asts, c.names),
        )
    }
}
