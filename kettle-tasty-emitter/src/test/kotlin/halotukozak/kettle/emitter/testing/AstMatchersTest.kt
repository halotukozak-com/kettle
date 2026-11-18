package halotukozak.kettle.emitter.testing

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.AstNode
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class AstMatchersTest {
    private val abstractFlag = TastyFormat.ABSTRACT()
    private val finalFlag = TastyFormat.FINAL()

    private fun node(
        tag: Int,
        name: String? = null,
        children: List<AstNode> = []
    ) = AstNode(tag, TastyFormat.astTagToString(tag), null, null, name, children)

    private fun bytes(vararg tags: Int) = ByteArray(tags.size) { tags[it].toByte() }

    private fun failureOf(block: () -> Unit): String = shouldThrow<AssertionError> { block() }.message.orEmpty()

    private val defDef = node(
        TastyFormat.DEFDEF(),
        "f",
        [
            node(TastyFormat.PARAM(), "x", [node(TastyFormat.GIVEN())]),
            node(TastyFormat.EMPTYCLAUSE()),
            node(TastyFormat.SPLITCLAUSE()),
            node(abstractFlag),
            node(finalFlag),
        ],
    )

    @Test
    fun `shouldBeAstBytes passes on equal bytes and returns the receiver`() {
        val actual = bytes(abstractFlag, finalFlag)

        (actual shouldBeAstBytes bytes(abstractFlag, finalFlag)).toList() shouldEqual actual.toList()
    }

    @Test
    fun `shouldBeAstBytes fails with both sizes, the first differing index and the rendered bytes`() {
        val actual = bytes(abstractFlag, finalFlag)
        val message = failureOf { actual shouldBeAstBytes bytes(abstractFlag) }

        message shouldContain "expected 1 AST byte(s) but got 2, first difference at index 1"
        message shouldContain AstDecoder.render(actual)
    }

    @Test
    fun `shouldBeAstBytes names the differing index inside equal-length bytes`() {
        val message = failureOf { bytes(abstractFlag, finalFlag) shouldBeAstBytes bytes(abstractFlag, abstractFlag) }

        message shouldContain "first difference at index 1"
    }

    @Test
    fun `shouldBeAstBytes with names renders name attributes and the overload without names does not`() {
        val actual = bytes(TastyFormat.STRINGconst(), 0x80)
        val expected = bytes(abstractFlag)
        val names = listOf("foo")

        val withNames = failureOf { actual.shouldBeAstBytes(expected, names) }
        val withoutNames = failureOf { actual shouldBeAstBytes expected }

        withNames shouldContain "name=\"foo\""
        withNames shouldContain AstDecoder.render(actual, names)
        withoutNames shouldNotContain "name=\""
    }

    @Test
    fun `shouldBeAstBytes with names passes on equal bytes`() {
        bytes(abstractFlag).shouldBeAstBytes(bytes(abstractFlag), ["x"])
    }

    @Test
    fun `shouldContainTag on bytes passes when the tag is present`() {
        bytes(abstractFlag, finalFlag) shouldContainTag finalFlag
    }

    @Test
    fun `shouldContainTag on bytes fails with the tag name, the flat tags and the rendered bytes`() {
        val actual = bytes(abstractFlag)
        val message = failureOf { actual shouldContainTag finalFlag }

        message shouldContain "expected FINAL among the tags"
        message shouldContain "flat tags were [ABSTRACT]"
        message shouldContain AstDecoder.render(actual)
    }

    @Test
    fun `shouldContainTag on bytes with names renders the name attributes`() {
        val actual = bytes(TastyFormat.STRINGconst(), 0x80)
        val message = failureOf { actual.shouldContainTag(finalFlag, ["foo"]) }

        message shouldContain "name=\"foo\""
    }

    @Test
    fun `shouldNotContainTag on bytes passes when the tag is absent`() {
        bytes(abstractFlag) shouldNotContainTag finalFlag
    }

    @Test
    fun `shouldNotContainTag on bytes fails with the tag name and the rendered bytes`() {
        val actual = bytes(abstractFlag, finalFlag)
        val message = failureOf { actual shouldNotContainTag finalFlag }

        message shouldContain "expected no FINAL among the tags"
        message shouldContain "flat tags were [ABSTRACT, FINAL]"
        message shouldContain AstDecoder.render(actual)
    }

    @Test
    fun `shouldNotContainTag on bytes with names renders the name attributes`() {
        val actual = bytes(TastyFormat.STRINGconst(), 0x80)
        val message = failureOf { actual.shouldNotContainTag(TastyFormat.STRINGconst(), ["foo"]) }

        message shouldContain "name=\"foo\""
    }

    @Test
    fun `shouldContainTag on a node looks through descendants`() {
        defDef shouldContainTag TastyFormat.GIVEN()
    }

    @Test
    fun `shouldContainTag on a node fails with the node subtree`() {
        val message = failureOf { defDef shouldContainTag TastyFormat.TYPEDEF() }

        message shouldContain "expected TYPEDEF among the tags"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldNotContainTag on a node passes when no descendant has the tag`() {
        defDef shouldNotContainTag TastyFormat.TYPEDEF()
    }

    @Test
    fun `shouldNotContainTag on a node fails with the node subtree`() {
        val message = failureOf { defDef shouldNotContainTag TastyFormat.GIVEN() }

        message shouldContain "expected no GIVEN among the tags"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveChildTag passes for a direct child and fails for a grandchild`() {
        defDef shouldHaveChildTag finalFlag
        val message = failureOf { defDef shouldHaveChildTag TastyFormat.GIVEN() }

        message shouldContain
            "expected a GIVEN child but children were [PARAM, EMPTYCLAUSE, SPLITCLAUSE, ABSTRACT, FINAL]"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldNotHaveChildTag passes when no direct child has the tag`() {
        defDef shouldNotHaveChildTag TastyFormat.GIVEN()
    }

    @Test
    fun `shouldNotHaveChildTag fails with the children and the node subtree`() {
        val message = failureOf { defDef shouldNotHaveChildTag abstractFlag }

        message shouldContain
            "expected no ABSTRACT child but children were [PARAM, EMPTYCLAUSE, SPLITCLAUSE, ABSTRACT, FINAL]"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveChildTags passes on the exact child tag list`() {
        defDef shouldHaveChildTags
            listOf(
                TastyFormat.PARAM(),
                TastyFormat.EMPTYCLAUSE(),
                TastyFormat.SPLITCLAUSE(),
                abstractFlag,
                finalFlag,
            )
    }

    @Test
    fun `shouldHaveChildTags fails with both lists and the node subtree`() {
        val message = failureOf { defDef shouldHaveChildTags listOf(TastyFormat.PARAM()) }

        message shouldContain "expected child tags [PARAM] but was [PARAM, EMPTYCLAUSE, SPLITCLAUSE, ABSTRACT, FINAL]"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveClauseTags passes on the clause markers in order`() {
        defDef shouldHaveClauseTags listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE(), TastyFormat.SPLITCLAUSE())
    }

    @Test
    fun `shouldHaveClauseTags fails with both lists and the node subtree`() {
        val message = failureOf { defDef shouldHaveClauseTags listOf(TastyFormat.EMPTYCLAUSE()) }

        message shouldContain "expected clause tags [EMPTYCLAUSE] but was [PARAM, EMPTYCLAUSE, SPLITCLAUSE]"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveParamFlagTags passes on GIVEN children and on an empty expectation`() {
        val param = defDef.children.first()

        param shouldHaveParamFlagTags listOf(TastyFormat.GIVEN())
        defDef shouldHaveParamFlagTags []
    }

    @Test
    fun `shouldHaveParamFlagTags fails with both lists and the node subtree`() {
        val param = defDef.children.first()
        val message = failureOf { param shouldHaveParamFlagTags [] }

        message shouldContain "expected param flag tags [] but was [GIVEN]"
        message shouldContain AstDecoder.render(param)
    }

    @Test
    fun `shouldHaveFlagTags passes on the childless flag children`() {
        defDef shouldHaveFlagTags listOf(TastyFormat.EMPTYCLAUSE(), TastyFormat.SPLITCLAUSE(), abstractFlag, finalFlag)
    }

    @Test
    fun `shouldHaveFlagTags fails with both lists and the node subtree`() {
        val message = failureOf { defDef shouldHaveFlagTags listOf(finalFlag) }

        message shouldContain "expected flag tags [FINAL] but was [EMPTYCLAUSE, SPLITCLAUSE, ABSTRACT, FINAL]"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveFirstChildTag passes and fails with the first child`() {
        defDef shouldHaveFirstChildTag TastyFormat.PARAM()
        val message = failureOf { defDef shouldHaveFirstChildTag finalFlag }

        message shouldContain "expected first child FINAL but was PARAM"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveFirstChildTag fails with a message on a node without children`() {
        val leaf = node(abstractFlag)

        failureOf { leaf shouldHaveFirstChildTag finalFlag } shouldContain
            "expected first child FINAL but there were no children"
    }

    @Test
    fun `shouldHaveLastChildTag passes and fails with the last child`() {
        defDef shouldHaveLastChildTag finalFlag
        val message = failureOf { defDef shouldHaveLastChildTag TastyFormat.PARAM() }

        message shouldContain "expected last child PARAM but was FINAL"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveLastChildTag fails with a message on a node without children`() {
        val leaf = node(abstractFlag)

        failureOf { leaf shouldHaveLastChildTag finalFlag } shouldContain
            "expected last child FINAL but there were no children"
    }

    @Test
    fun `shouldHaveChildTagAt passes on a matching index`() {
        defDef.shouldHaveChildTagAt(1, TastyFormat.EMPTYCLAUSE())
    }

    @Test
    fun `shouldHaveChildTagAt fails with the actual child and the node subtree`() {
        val message = failureOf { defDef.shouldHaveChildTagAt(1, finalFlag) }

        message shouldContain "expected child 1 to be FINAL but was EMPTYCLAUSE"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveChildTagAt fails with a message, not an exception, on an out-of-range index`() {
        val message = failureOf { defDef.shouldHaveChildTagAt(9, finalFlag) }

        message shouldContain "expected child 9 to be FINAL but there were only 5 children"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveTag passes and fails with the node subtree`() {
        defDef shouldHaveTag TastyFormat.DEFDEF()
        val message = failureOf { defDef shouldHaveTag TastyFormat.VALDEF() }

        message shouldContain "expected tag VALDEF but was DEFDEF"
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveName passes on an equal name and on a nullable receiver holding it`() {
        defDef shouldHaveName "f"
        val nullable: AstNode? = defDef
        nullable shouldHaveName "f"
    }

    @Test
    fun `shouldHaveName fails with both names and the node subtree`() {
        val message = failureOf { defDef shouldHaveName "g" }

        message shouldContain "expected name \"g\" but was \"f\""
        message shouldContain AstDecoder.render(defDef)
    }

    @Test
    fun `shouldHaveName fails with a message mentioning null on a null receiver`() {
        val missing: AstNode? = null

        failureOf { missing shouldHaveName "f" } shouldContain "expected name \"f\" but the node was null"
    }

    @Test
    fun `shouldHaveNames passes on the names in order`() {
        val nodes = listOf(node(TastyFormat.PARAM(), "a"), node(TastyFormat.PARAM(), "b"))

        nodes shouldHaveNames listOf("a", "b")
    }

    @Test
    fun `shouldHaveNames fails with both lists and every node rendered`() {
        val nodes = listOf(node(TastyFormat.PARAM(), "a"), node(TastyFormat.PARAM(), "b"))
        val message = failureOf { nodes shouldHaveNames listOf("a") }

        message shouldContain "expected names [a] but was [a, b]"
        message shouldContain AstDecoder.render(nodes)
    }

    @Test
    fun `shouldHaveDefinitionOrder passes on TYPEDEF and VALDEF children in order`() {
        val template = node(
            TastyFormat.TEMPLATE(),
            null,
            [
                node(TastyFormat.VALDEF(), "v"),
                node(TastyFormat.DEFDEF(), "ignored"),
                node(TastyFormat.TYPEDEF(), "T"),
            ],
        )

        template shouldHaveDefinitionOrder listOf(TastyFormat.VALDEF() to "v", TastyFormat.TYPEDEF() to "T")
    }

    @Test
    fun `shouldHaveDefinitionOrder fails with both orders and the node subtree`() {
        val template = node(
            TastyFormat.TEMPLATE(),
            null,
            [node(TastyFormat.VALDEF(), "v"), node(TastyFormat.TYPEDEF(), "T")],
        )
        val message = failureOf {
            template shouldHaveDefinitionOrder listOf(TastyFormat.TYPEDEF() to "T", TastyFormat.VALDEF() to "v")
        }

        message shouldContain "expected definition order [TYPEDEF T, VALDEF v] but was [VALDEF v, TYPEDEF T]"
        message shouldContain AstDecoder.render(template)
    }

    @Test
    fun `shouldHaveNodeCount passes on a matching size`() {
        listOf(node(abstractFlag), node(finalFlag)) shouldHaveNodeCount 2
    }

    @Test
    fun `shouldHaveNodeCount fails with both counts and every node rendered`() {
        val nodes = listOf(node(abstractFlag), node(finalFlag))
        val message = failureOf { nodes shouldHaveNodeCount 3 }

        message shouldContain "expected 3 node(s) but there were 2"
        message shouldContain AstDecoder.render(nodes)
    }
}
