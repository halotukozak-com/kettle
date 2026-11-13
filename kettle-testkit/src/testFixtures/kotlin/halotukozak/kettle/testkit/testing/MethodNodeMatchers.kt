package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodNode

private fun MethodNode.signature(): String = "$name$desc"

private fun MethodNode.accessHex(): String = "0x%04x".format(access)

/** The method has `ACC_ABSTRACT` set. */
fun beAbstractMethod(): Matcher<MethodNode> = Matcher { method ->
    MatcherResult(
        method.access and Opcodes.ACC_ABSTRACT != 0,
        { "${method.signature()} should carry ACC_ABSTRACT but its access was ${method.accessHex()}" },
        { "${method.signature()} should not carry ACC_ABSTRACT but its access was ${method.accessHex()}" },
    )
}

/** The method has `ACC_FINAL` set. */
fun beFinalMethod(): Matcher<MethodNode> = Matcher { method ->
    MatcherResult(
        method.access and Opcodes.ACC_FINAL != 0,
        { "${method.signature()} should carry ACC_FINAL but its access was ${method.accessHex()}" },
        { "${method.signature()} should not carry ACC_FINAL but its access was ${method.accessHex()}" },
    )
}

/** Asserts the method carries `ACC_ABSTRACT`. */
@IgnorableReturnValue
fun MethodNode.shouldBeAbstract(): MethodNode = apply { this should beAbstractMethod() }

/** Asserts the method does not carry `ACC_ABSTRACT`. */
@IgnorableReturnValue
fun MethodNode.shouldNotBeAbstract(): MethodNode = apply { this shouldNot beAbstractMethod() }

/** Asserts the method carries `ACC_FINAL`. */
@IgnorableReturnValue
fun MethodNode.shouldBeFinal(): MethodNode = apply { this should beFinalMethod() }

/** Asserts the method does not carry `ACC_FINAL`. */
@IgnorableReturnValue
fun MethodNode.shouldNotBeFinal(): MethodNode = apply { this shouldNot beFinalMethod() }
