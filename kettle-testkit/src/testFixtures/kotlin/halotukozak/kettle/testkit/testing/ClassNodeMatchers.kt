package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

private fun ClassNode.accessHex(): String = "0x%04x".format(access)

/** The class has `ACC_ABSTRACT` set. */
fun beAbstractClass(): Matcher<ClassNode> = Matcher { node ->
    MatcherResult(
        node.access and Opcodes.ACC_ABSTRACT != 0,
        { "${node.name} should carry ACC_ABSTRACT but its access was ${node.accessHex()}" },
        { "${node.name} should not carry ACC_ABSTRACT but its access was ${node.accessHex()}" },
    )
}

/** Asserts the class carries `ACC_ABSTRACT`. */
@IgnorableReturnValue
fun ClassNode.shouldBeAbstract(): ClassNode = apply { this should beAbstractClass() }

/** Asserts the class does not carry `ACC_ABSTRACT`. */
@IgnorableReturnValue
fun ClassNode.shouldNotBeAbstract(): ClassNode = apply { this shouldNot beAbstractClass() }

/** The class reports [expected] as its `SourceFile` attribute. */
fun haveSourceFile(expected: String): Matcher<ClassNode> = Matcher { node ->
    MatcherResult(
        node.sourceFile == expected,
        { "${node.name} should report SourceFile=$expected but reported ${node.sourceFile}" },
        { "${node.name} should not report SourceFile=$expected" },
    )
}

/** Asserts the class reports [expected] as its `SourceFile`. */
@IgnorableReturnValue
infix fun ClassNode.shouldHaveSourceFile(expected: String): ClassNode = apply { this should haveSourceFile(expected) }
