package dev.kettle.emitter.support

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.model.scala3.Scala3SourceUnit
import dotty.tools.tasty.TastyFormat

/** Pickle [unit], then recover the name table through a real TASTY round trip. */
fun pickled(unit: Scala3SourceUnit): Pair<ByteArray, List<String>> {
    val names = NameTableWriter()
    val asts = Scala3TreePickler(names).pickle(unit)
    val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))
    return asts to layout.names
}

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
