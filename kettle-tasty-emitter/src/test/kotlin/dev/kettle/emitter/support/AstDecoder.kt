package dev.kettle.emitter.support

import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyReader

/**
 * One decoded TASTY AST node. [nameRef] is set only for tags whose first operand is a name.
 *
 * Caveat: for `SHAREDtype`/`SHAREDterm` the nat is a byte **address**, not a name ref, so [name] on
 * those nodes is meaningless. Kettle never writes them, and no test in this codebase asserts on those
 * names — but do not trust [name] there if one shows up later.
 */
data class AstNode(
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

    /** Tags whose length-framed content starts with a name ref rather than a child tree. */
    private val NAME_FIRST: Set<Int> = setOf(
        TastyFormat.TYPEDEF(), TastyFormat.VALDEF(), TastyFormat.DEFDEF(),
        TastyFormat.TYPEPARAM(), TastyFormat.PARAM(), TastyFormat.SELECTin(),
    )

    /** Length-framed tags whose content is `resultType (nat name, tree)*`. */
    private val PARAM_PAIR_TAGS: Set<Int> = setOf(
        TastyFormat.POLYtype(), TastyFormat.METHODtype(), TastyFormat.TYPELAMBDAtype(),
    )

    fun decode(asts: ByteArray, names: List<String> = emptyList()): List<AstNode> {
        val reader = TastyReader(asts)
        val roots = mutableListOf<AstNode>()
        while (!reader.isAtEnd) roots += readNode(reader, names)
        return roots
    }

    /** Flat pre-order list of tag values — the cheapest structural assertion. */
    fun tags(asts: ByteArray): List<Int> = mutableListOf<Int>().also { collect(decode(asts), it) }

    private fun collect(nodes: List<AstNode>, into: MutableList<Int>) {
        nodes.forEach { into += it.tag; collect(it.children, into) }
    }

    /** Indented rendering, one line per node — paste into a summary or a failure message. */
    fun render(asts: ByteArray, names: List<String> = emptyList()): String =
        buildString { decode(asts, names).forEach { renderNode(it, 0, this) } }

    private fun renderNode(node: AstNode, indent: Int, sb: StringBuilder) {
        sb.append("  ".repeat(indent)).append(node.tagName).append('(').append(node.tag).append(')')
        node.declaredLength?.let { sb.append(" len=").append(it) }
        node.name?.let { sb.append(" name=\"").append(it).append('"') }
        sb.append('\n')
        node.children.forEach { renderNode(it, indent + 1, sb) }
    }

    private fun readNode(reader: TastyReader, names: List<String>): AstNode {
        val tag = reader.readByte()
        val tagName = runCatching { TastyFormat.astTagToString(tag) }.getOrElse { "tag$tag" }
        return when {
            tag >= TastyFormat.firstLengthTreeTag() -> {
                val length = reader.readNat()
                val end = reader.currentAddr() + length
                var nameRef: Int? = null
                if (tag in NAME_FIRST) nameRef = reader.readNat()
                val children = mutableListOf<AstNode>()
                if (tag in PARAM_PAIR_TAGS) {
                    children += readNode(reader, names)
                    while (reader.currentAddr() < end) {
                        reader.readNat()
                        children += readNode(reader, names)
                    }
                } else {
                    while (reader.currentAddr() < end) children += readNode(reader, names)
                }
                require(reader.currentAddr() == end) {
                    "$tagName declared length $length but its children ended at ${reader.currentAddr()}, expected $end"
                }
                AstNode(tag, tagName, length, nameRef, nameRef?.let { names.getOrNull(it) }, children)
            }
            tag >= TastyFormat.firstNatASTTreeTag() -> {
                val nameRef = reader.readNat()
                AstNode(tag, tagName, null, nameRef, names.getOrNull(nameRef), listOf(readNode(reader, names)))
            }
            tag >= TastyFormat.firstASTTreeTag() ->
                AstNode(tag, tagName, null, null, null, listOf(readNode(reader, names)))
            tag >= TastyFormat.firstNatTreeTag() -> {
                val nat = reader.readNat()
                AstNode(tag, tagName, null, nat, names.getOrNull(nat), emptyList())
            }
            else -> AstNode(tag, tagName, null, null, null, emptyList())
        }
    }
}
