package halotukozak.kettle.emitter.testing

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.AstNode
import halotukozak.kettle.emitter.support.clauseTags
import halotukozak.kettle.emitter.support.hasFlag
import halotukozak.kettle.emitter.support.paramFlagTags
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private fun tagName(tag: Int): String = runCatching { TastyFormat.astTagToString(tag) }.getOrElse { "tag$tag" }

private fun tagNames(tags: List<Int>): String = tags.joinToString(prefix = "[", postfix = "]") { tagName(it) }

private fun withTree(text: String, tree: String): String = "$text, tree:\n$tree"

private fun <T> astMatcher(
    passed: (T) -> Boolean,
    failure: (T) -> String,
    negatedFailure: (T) -> String,
): Matcher<T> = Matcher { value -> MatcherResult(passed(value), { failure(value) }, { negatedFailure(value) }) }

private fun firstDifference(actual: ByteArray, expected: ByteArray): Int {
    val common = minOf(actual.size, expected.size)
    for (index in 0 until common) {
        if (actual[index] != expected[index]) return index
    }
    return common
}

private fun astBytes(expected: ByteArray, names: List<String>): Matcher<ByteArray> = astMatcher(
    passed = { it.contentEquals(expected) },
    failure = {
        withTree(
            "expected ${expected.size} AST byte(s) but got ${it.size}, first difference at index " +
                firstDifference(it, expected),
            AstDecoder.render(it, names),
        )
    },
    negatedFailure = {
        withTree(
            "expected the AST bytes to differ from the golden bytes",
            AstDecoder.render(it, names),
        )
    },
)

private fun bytesContainTag(tag: Int, names: List<String>): Matcher<ByteArray> = astMatcher(
    passed = { tag in AstDecoder.tags(it) },
    failure = {
        withTree(
            "expected ${tagName(tag)} among the tags but flat tags were ${tagNames(AstDecoder.tags(it))}",
            AstDecoder.render(it, names),
        )
    },
    negatedFailure = {
        withTree(
            "expected no ${tagName(tag)} among the tags but flat tags were ${tagNames(AstDecoder.tags(it))}",
            AstDecoder.render(it, names),
        )
    },
)

private fun nodeContainsTag(tag: Int): Matcher<AstNode> = astMatcher(
    passed = { tag in AstDecoder.tags(it) },
    failure = {
        withTree(
            "expected ${tagName(tag)} among the tags but flat tags were ${tagNames(AstDecoder.tags(it))}",
            AstDecoder.render(it),
        )
    },
    negatedFailure = {
        withTree(
            "expected no ${tagName(tag)} among the tags but flat tags were ${tagNames(AstDecoder.tags(it))}",
            AstDecoder.render(it),
        )
    },
)

private fun childTags(node: AstNode): List<Int> = node.children.map { it.tag }

private fun haveChildTag(tag: Int): Matcher<AstNode> = astMatcher(
    passed = { it.hasFlag(tag) },
    failure = {
        withTree("expected a ${tagName(tag)} child but children were ${tagNames(childTags(it))}", AstDecoder.render(it))
    },
    negatedFailure = {
        withTree(
            "expected no ${tagName(tag)} child but children were ${tagNames(childTags(it))}",
            AstDecoder.render(it),
        )
    },
)

private fun derivedTags(
    what: String,
    expected: List<Int>,
    derive: (AstNode) -> List<Int>,
): Matcher<AstNode> = astMatcher(
    passed = { derive(it) == expected },
    failure = {
        withTree("expected $what ${tagNames(expected)} but was ${tagNames(derive(it))}", AstDecoder.render(it))
    },
    negatedFailure = {
        withTree("expected $what to differ from ${tagNames(expected)}", AstDecoder.render(it))
    },
)

private fun flagChildTags(node: AstNode): List<Int> =
    node.children.filter { it.children.isEmpty() && it.tag < TastyFormat.firstNatTreeTag() }.map { it.tag }

private fun firstOrLastChildTag(tag: Int, last: Boolean): Matcher<AstNode> {
    val position = if (last) "last" else "first"
    return astMatcher(
        passed = { (if (last) it.children.lastOrNull() else it.children.firstOrNull())?.tag == tag },
        failure = {
            val child = if (last) it.children.lastOrNull() else it.children.firstOrNull()
            val actual = if (child == null) "there were no children" else "was ${tagName(child.tag)}"
            withTree("expected $position child ${tagName(tag)} but $actual", AstDecoder.render(it))
        },
        negatedFailure = { withTree("expected the $position child not to be ${tagName(tag)}", AstDecoder.render(it)) },
    )
}

private fun haveChildTagAt(index: Int, tag: Int): Matcher<AstNode> = astMatcher(
    passed = { index in it.children.indices && it.children[index].tag == tag },
    failure = {
        val actual =
            if (index in it.children.indices) {
                "was ${tagName(it.children[index].tag)}"
            } else {
                "there were only ${it.children.size} children"
            }
        withTree("expected child $index to be ${tagName(tag)} but $actual", AstDecoder.render(it))
    },
    negatedFailure = { withTree("expected child $index not to be ${tagName(tag)}", AstDecoder.render(it)) },
)

private fun haveTag(tag: Int): Matcher<AstNode> = astMatcher(
    passed = { it.tag == tag },
    failure = { withTree("expected tag ${tagName(tag)} but was ${tagName(it.tag)}", AstDecoder.render(it)) },
    negatedFailure = { withTree("expected tag other than ${tagName(tag)}", AstDecoder.render(it)) },
)

private fun haveName(name: String): Matcher<AstNode?> = astMatcher(
    passed = { it != null && it.name == name },
    failure = {
        if (it == null) {
            "expected name \"$name\" but the node was null"
        } else {
            withTree(
                "expected name \"$name\" but was ${it.name?.let { actual ->
                    "\"$actual\""
                }}",
                AstDecoder.render(it),
            )
        }
    },
    negatedFailure = { "expected the node's name not to be \"$name\"" },
)

private fun haveNames(expected: List<String>): Matcher<Iterable<AstNode>> = astMatcher(
    passed = { nodes -> nodes.map { it.name } == expected },
    failure = { nodes ->
        withTree(
            "expected names $expected but was ${nodes.map { it.name }}",
            AstDecoder.render(nodes.toList()),
        )
    },
    negatedFailure = { nodes ->
        withTree("expected names to differ from $expected", AstDecoder.render(nodes.toList()))
    },
)

private fun definitionPairs(node: AstNode): List<Pair<Int, String?>> = node.children
    .filter { it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF() }
    .map { it.tag to it.name }

private fun renderPairs(pairs: List<Pair<Int, String?>>): String =
    pairs.joinToString(prefix = "[", postfix = "]") { (tag, name) -> "${tagName(tag)} $name" }

private fun haveDefinitionOrder(expected: List<Pair<Int, String>>): Matcher<AstNode> = astMatcher(
    passed = { definitionPairs(it) == expected },
    failure = {
        withTree(
            "expected definition order ${renderPairs(expected)} but was ${renderPairs(definitionPairs(it))}",
            AstDecoder.render(it),
        )
    },
    negatedFailure = {
        withTree("expected definition order to differ from ${renderPairs(expected)}", AstDecoder.render(it))
    },
)

private fun haveNodeCount(count: Int): Matcher<Collection<AstNode>> = astMatcher(
    passed = { it.size == count },
    failure = { withTree("expected $count node(s) but there were ${it.size}", AstDecoder.render(it.toList())) },
    negatedFailure = { withTree("expected the node count to differ from $count", AstDecoder.render(it.toList())) },
)

/** Asserts the pickled ASTs equal [expected]; the failure names both sizes, the first differing index and the tree. */
@IgnorableReturnValue
infix fun ByteArray.shouldBeAstBytes(expected: ByteArray): ByteArray = apply { this should astBytes(expected, []) }

/** Same as the infix form, rendering the tree with the resolved [names]. */
@IgnorableReturnValue
fun ByteArray.shouldBeAstBytes(expected: ByteArray, names: List<String>): ByteArray =
    apply { this should astBytes(expected, names) }

@IgnorableReturnValue
infix fun ByteArray.shouldContainTag(tag: Int): ByteArray = apply { this should bytesContainTag(tag, []) }

@IgnorableReturnValue
fun ByteArray.shouldContainTag(tag: Int, names: List<String>): ByteArray =
    apply { this should bytesContainTag(tag, names) }

@IgnorableReturnValue
infix fun AstNode.shouldContainTag(tag: Int): AstNode = apply { this should nodeContainsTag(tag) }

@IgnorableReturnValue
infix fun ByteArray.shouldNotContainTag(tag: Int): ByteArray = apply { this shouldNot (bytesContainTag(tag, [])) }

@IgnorableReturnValue
fun ByteArray.shouldNotContainTag(tag: Int, names: List<String>): ByteArray =
    apply { this shouldNot (bytesContainTag(tag, names)) }

@IgnorableReturnValue
infix fun AstNode.shouldNotContainTag(tag: Int): AstNode = apply { this shouldNot (nodeContainsTag(tag)) }

/** Some direct child of the node has [tag]. */
@IgnorableReturnValue
infix fun AstNode.shouldHaveChildTag(tag: Int): AstNode = apply { this should haveChildTag(tag) }

/** No direct child of the node has [tag]. */
@IgnorableReturnValue
infix fun AstNode.shouldNotHaveChildTag(tag: Int): AstNode = apply { this shouldNot (haveChildTag(tag)) }

@IgnorableReturnValue
infix fun AstNode.shouldHaveChildTags(expected: List<Int>): AstNode =
    apply { this should derivedTags("child tags", expected, ::childTags) }

@IgnorableReturnValue
infix fun AstNode.shouldHaveClauseTags(expected: List<Int>): AstNode =
    apply { this should derivedTags("clause tags", expected) { it.clauseTags() } }

@IgnorableReturnValue
infix fun AstNode.shouldHaveParamFlagTags(expected: List<Int>): AstNode =
    apply { this should derivedTags("param flag tags", expected) { it.paramFlagTags() } }

/** The direct, childless flag-range children of the node, as tags, equal [expected]. */
@IgnorableReturnValue
infix fun AstNode.shouldHaveFlagTags(expected: List<Int>): AstNode =
    apply { this should derivedTags("flag tags", expected, ::flagChildTags) }

@IgnorableReturnValue
infix fun AstNode.shouldHaveFirstChildTag(tag: Int): AstNode = apply {
    this should
        firstOrLastChildTag(tag, last = false)
}

@IgnorableReturnValue
infix fun AstNode.shouldHaveLastChildTag(tag: Int): AstNode =
    apply { this should firstOrLastChildTag(tag, last = true) }

@IgnorableReturnValue
fun AstNode.shouldHaveChildTagAt(index: Int, tag: Int): AstNode = apply { this should haveChildTagAt(index, tag) }

@IgnorableReturnValue
infix fun AstNode.shouldHaveTag(tag: Int): AstNode = apply { this should haveTag(tag) }

/** The node exists and carries [name]; a null receiver fails with a message. */
@IgnorableReturnValue
infix fun AstNode?.shouldHaveName(name: String): AstNode? = apply { this should haveName(name) }

@IgnorableReturnValue
infix fun Iterable<AstNode>.shouldHaveNames(expected: List<String>): Iterable<AstNode> =
    apply { this should haveNames(expected) }

/** The TYPEDEF and VALDEF children, in order, as `tag to name` pairs equal [expected]. */
@IgnorableReturnValue
infix fun AstNode.shouldHaveDefinitionOrder(expected: List<Pair<Int, String>>): AstNode =
    apply { this should haveDefinitionOrder(expected) }

@IgnorableReturnValue
infix fun Collection<AstNode>.shouldHaveNodeCount(count: Int): Collection<AstNode> =
    apply { this should haveNodeCount(count) }
