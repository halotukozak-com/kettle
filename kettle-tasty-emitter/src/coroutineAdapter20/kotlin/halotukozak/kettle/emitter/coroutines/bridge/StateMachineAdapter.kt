package halotukozak.kettle.emitter.coroutines.bridge

import org.jetbrains.kotlin.codegen.ClassBuilder
import org.jetbrains.kotlin.codegen.coroutines.CoroutineTransformerMethodVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/**
 * The adapter for the compiler lines 1.9 and 2.0, whose transformer takes no compiler configuration. It replaces the
 * one in the bridge when one of those compilers is the one that runs.
 */
internal object StateMachineAdapter {
    private const val SOURCE_LINE = 1

    fun visitor(
        target: MethodNode,
        method: MethodNode,
        owner: String,
        builder: ClassBuilder,
        hasReceiver: Boolean,
        onMonitor: (String) -> Unit,
    ): MethodVisitor = CoroutineTransformerMethodVisitor(
        target,
        method.access,
        method.name,
        method.desc,
        null,
        null,
        owner,
        { builder },
        true,
        false,
        onMonitor,
        SOURCE_LINE,
        owner,
        needDispatchReceiver = hasReceiver,
    )
}
