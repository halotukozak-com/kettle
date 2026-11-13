package halotukozak.kettle.emitter.support

import dotty.tools.tasty.TastyFormat

fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

/** The parameter-clause marker tags of a DEFDEF, in written order: PARAM, EMPTYCLAUSE, SPLITCLAUSE only. */
fun AstNode.clauseTags(): List<Int> = children
    .map { it.tag }
    .filter {
        it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() || it == TastyFormat.SPLITCLAUSE()
    }

/** The flag tag bytes a PARAM node carries as trailing children (GIVEN, etc.), in written order. */
fun AstNode.paramFlagTags(): List<Int> = children.map { it.tag }.filter { it == TastyFormat.GIVEN() }

fun flatTags(node: AstNode): List<Int> {
    val into = mutableListOf<Int>()

    val visit = DeepRecursiveFunction<AstNode, Unit> { n ->
        into += n.tag
        n.children.forEach { callRecursive(it) }
    }
    visit(node)
    return into
}
