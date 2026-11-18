package halotukozak.kettle.emitter.support

import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyReader
import halotukozak.kettle.emitter.support.AstDecoder.PARAM_PAIR_TAGS
import halotukozak.kettle.util.DeepRecursiveFunction2
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.invoke
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual

/**
 * One decoded TASTY AST node. [nameRef] is set only for tags whose first operand is a name.
 *
 * Caveat: for `SHAREDtype`/`SHAREDterm` the nat is a byte **address**, not a name ref, so [name] on
 * those nodes is meaningless. Kettle never writes them, and no test in this codebase asserts on those
 * names — but do not trust [name] there if one shows up later.
 */
class AstNode(
    val tag: Int,
    val tagName: String,
    val declaredLength: Int?, // null for non-length-framed tags
    val nameRef: Int?,
    val name: String?,
    val children: List<AstNode>,
)

/**
 * Grammar-driven decoder for a TASTY `ASTs` section.
 *
 * The tag categories come from TastyFormat's own boundary constants rather than hardcoded ranges, so a
 * future TASTY minor version that moves a tag cannot silently mis-decode:
 *
 *   tag <  firstNatTreeTag(60)        flag, no operand
 *   tag <  firstASTTreeTag(90)        tag + nat
 *   tag <  firstNatASTTreeTag(110)    tag + one nested tree
 *   tag <  firstLengthTreeTag(128)    tag + nat + one nested tree
 *   otherwise                         tag + nat(length) + children filling exactly `length` bytes
 *
 * Deliberately a TEST instrument: the emitter never reads TASTY back in production.
 */
object AstDecoder {
    /**
     * Tags whose length-framed content starts with a name ref rather than a child tree. Grammar-sourced
     * (every `Length NameRef ...`/`Length possiblySigned_NameRef ...` production in TastyFormat.scala's
     * own tree grammar comment), not just the tags the case-class/enum fixtures happen to exercise —
     * `BIND` (`case class` synthesized pattern binder) is the one this set was originally missing,
     * confirmed by a real decode overrun; `TERMREFin`/`TYPEREFin`/`REFINEDtype` are the same shape and
     * added preemptively since a future fixture can hit them with no other warning.
     */
    private val NAME_FIRST: Set<Int> = [
        TastyFormat.TYPEDEF(),
        TastyFormat.VALDEF(),
        TastyFormat.DEFDEF(),
        TastyFormat.TYPEPARAM(),
        TastyFormat.PARAM(),
        TastyFormat.SELECTin(),
        TastyFormat.BIND(),
        TastyFormat.TERMREFin(),
        TastyFormat.TYPEREFin(),
        TastyFormat.REFINEDtype(),
    ]

    /**
     * Length-framed tags whose content is `resultType TypesNames`, where `TypesNames` is zero or more
     * `typeOrBounds_ASTRef paramName_NameRef` pairs (dotc's own `TastyFormat.scala` grammar comment).
     * `resultType` is decoded as a genuine nested tree (the only part any fixture's assertions ever
     * inspect); `TypesNames` itself is **skipped as raw bytes**, not parsed field-by-field. Confirmed by
     * direct byte-level reconstruction that neither pair field is what its name suggests in
     * isolation — `typeOrBounds_ASTRef` is not a single self-contained address and the pair boundaries do
     * not fall on tag-decodable positions the way every other addr-only operand in this file does — so
     * a faithful per-field decode is not attempted; only byte-exact skipping to the tag's own declared
     * `end` is guaranteed. Kettle's own pickler never writes these three tags (signatures are
     * never polymorphic-method-typed), and no fixture exercised this branch until Arrow-shaped
     * generic constructor calls (`case class Left[+A](value: A) extends Either[A, Nothing]`), where real
     * dotc wraps such a super-constructor's applied type in a synthesized `TYPELAMBDAtype` — always deep
     * inside a METHOD BODY, never a declaration signature, so no ground-truth assertion in this codebase
     * needs `TypesNames`' own content.
     */
    private val PARAM_PAIR_TAGS: Set<Int> = [
        TastyFormat.POLYtype(),
        TastyFormat.METHODtype(),
        TastyFormat.TYPELAMBDAtype(),
    ]

    /**
     * Length-framed tags whose ENTIRE content is exactly two plain `Nat`s — no nested tree at all
     * (`PARAMtype Length binder_ASTRef paramNum_Nat`, confirmed against `tasty-core_3`'s bundled
     * `TastyFormat.scala`). Distinct from [PARAM_PAIR_TAGS] (which has a genuine leading tree, then bare
     * nat pairs): here there is no tree anywhere in the content. Measured first, 08-03, inside a
     * `TYPELAMBDAtype`'s `APPLIEDtype` argument for a generic super-constructor call
     * (`case class Left[+A](value: A) extends Either[A, Nothing]`) — the reference to the enclosing
     * lambda's own bound parameter.
     */
    private val NAT_PAIR_TAGS: Set<Int> = [TastyFormat.PARAMtype()]

    /**
     * Category-2 (`tag Nat`) tags whose operand is a signed 2's-complement literal value, read via
     * `TastyReader.readLongInt()`, never a plain unsigned `readNat()`. Confirmed from `TastyReader`'s
     * own doc comments: `readNat()` explicitly rejects any value needing more than 31 unsigned bits,
     * while `readInt()`/`readLongInt()` use a different sign-extended encoding for the same byte stream.
     * A real case class's synthesized `hashCode` body embeds a negative MurmurHash seed as an `INTconst`
     * literal — invisible on the trait/class/generic fixtures measured before this plan, since none of
     * them had a case-class-only synthetic member reaching this code path.
     */
    private val LITERAL_CONST_TAGS: Set<Int> = [
        TastyFormat.BYTEconst(),
        TastyFormat.SHORTconst(),
        TastyFormat.CHARconst(),
        TastyFormat.INTconst(),
        TastyFormat.LONGconst(),
        TastyFormat.FLOATconst(),
        TastyFormat.DOUBLEconst(),
    ]

    fun decode(asts: ByteArray, names: List<String> = []): List<AstNode> {
        val reader = TastyReader(asts)
        val roots = mutableListOf<AstNode>()
        while (!reader.isAtEnd) roots += readNode(reader, names)
        return roots
    }

    /** Flat pre-order list of tag values — the cheapest structural assertion. */
    fun tags(asts: ByteArray): List<Int> = collect(decode(asts), [])

    /** Flat pre-order tags of [node]: its own tag, then every descendant. */
    fun tags(node: AstNode): List<Int> = collect([node], [])

    private fun collect(nodes: List<AstNode>, into: MutableList<Int>): MutableList<Int> = collectFunction(nodes, into)

    private val collectFunction: DeepRecursiveFunction2<List<AstNode>, MutableList<Int>, MutableList<Int>> =
        DeepRecursiveFunction { (nodes, into) ->
            for ((val tag, val children) in nodes) {
                into += tag
                val _ = callRecursive(children, into)
            }
            into
        }

    /** Indented rendering, one line per node — paste into a summary or a failure message. */
    fun render(asts: ByteArray, names: List<String> = []): String = render(decode(asts, names))

    fun render(node: AstNode): String = render([node])

    fun render(nodes: List<AstNode>): String = buildString { nodes.forEach { renderNode(it, 0, this) } }

    private fun renderNode(
        node: AstNode,
        indent: Int,
        sb: StringBuilder,
    ) = renderNodeFunction(node, indent, sb)

    private val renderNodeFunction: DeepRecursiveFunction3<AstNode, Int, StringBuilder, Unit> =
        DeepRecursiveFunction { (node, indent, sb) ->
            sb
                .append("  ".repeat(indent))
                .append(node.tagName)
                .append('(')
                .append(node.tag)
                .append(')')
            node.declaredLength?.let { sb.append(" len=").append(it) }
            node.name?.let { sb.append(" name=\"").append(it).append('"') }
            sb.append('\n')
            node.children.forEach { callRecursive(it, indent + 1, sb) }
        }

    private fun readNode(reader: TastyReader, names: List<String>): AstNode = readNodeFunction(reader, names)

    private val readNodeFunction: DeepRecursiveFunction2<TastyReader, List<String>, AstNode> =
        DeepRecursiveFunction { (reader, names) ->
            val tag = reader.readByte()
            val tagName = runCatching { TastyFormat.astTagToString(tag) }.getOrElse { "tag$tag" }
            when {
                tag >= TastyFormat.firstLengthTreeTag() -> {
                    val length = reader.readNat()
                    val end = reader.currentAddr() + length
                    var nameRef: Int? = null
                    if (tag in NAME_FIRST) nameRef = reader.readNat()
                    val children = mutableListOf<AstNode>()
                    if (tag in NAT_PAIR_TAGS) {
                        reader.readNat() // binder_ASTRef — an address, discarded (see NAT_PAIR_TAGS's own KDoc)
                        reader.readNat() // paramNum — no name to resolve, discarded
                    } else if (tag in PARAM_PAIR_TAGS) {
                        children += callRecursive(reader, names) // resultType — the only real tree here
                        // TypesNames: skipped as raw bytes up to this tag's own declared `end` — see
                        // PARAM_PAIR_TAGS's own KDoc for why a per-field decode is not attempted.
                        while (reader.currentAddr() < end) reader.readByte()
                    } else {
                        while (reader.currentAddr() < end) children += callRecursive(reader, names)
                    }
                    withClue({ "$tagName declared length $length" }) { reader.currentAddr() shouldEqual end }
                    AstNode(tag, tagName, length, nameRef, nameRef?.let { names.getOrNull(it) }, children)
                }

                tag >= TastyFormat.firstNatASTTreeTag() -> {
                    val nameRef = reader.readNat()
                    AstNode(tag, tagName, null, nameRef, names.getOrNull(nameRef), [callRecursive(reader, names)])
                }

                tag >= TastyFormat.firstASTTreeTag() -> AstNode(
                    tag,
                    tagName,
                    null,
                    null,
                    null,
                    [callRecursive(reader, names)],
                )

                tag in LITERAL_CONST_TAGS -> {
                    // Consumes the correct number of bytes for a signed 2's-complement literal; not a
                    // name-table ref, so nameRef/name stay null (see LITERAL_CONST_TAGS doc).
                    reader.readLongInt()
                    AstNode(tag, tagName, null, null, null, [])
                }

                tag >= TastyFormat.firstNatTreeTag() -> {
                    val nat = reader.readNat()
                    AstNode(tag, tagName, null, nat, names.getOrNull(nat), [])
                }

                else -> AstNode(tag, tagName, null, null, null, [])
            }
        }
}
