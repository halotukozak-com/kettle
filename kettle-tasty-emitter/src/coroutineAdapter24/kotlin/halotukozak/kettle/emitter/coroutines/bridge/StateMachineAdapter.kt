package halotukozak.kettle.emitter.coroutines.bridge

import org.jetbrains.kotlin.codegen.ClassBuilder
import org.jetbrains.kotlin.codegen.coroutines.CoroutineTransformerMethodVisitor
import org.jetbrains.kotlin.codegen.state.JvmBackendConfig
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/**
 * The adapter for the compiler lines 2.4 and 2.5, whose transformer has no tail-call switch and reports each state
 * machine it generates. It replaces the one in the bridge when one of those compilers is the one that runs.
 */
internal object StateMachineAdapter {
    private const val SOURCE_LINE = 1

    @OptIn(CompilerConfiguration.Internals::class)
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
        onMonitor,
        {},
        SOURCE_LINE,
        owner,
        JvmBackendConfig(CompilerConfiguration()),
        hasReceiver,
    )
}
