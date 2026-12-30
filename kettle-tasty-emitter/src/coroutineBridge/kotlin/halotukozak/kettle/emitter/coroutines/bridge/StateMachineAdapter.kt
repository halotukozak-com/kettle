package halotukozak.kettle.emitter.coroutines.bridge

import org.jetbrains.kotlin.codegen.ClassBuilder
import org.jetbrains.kotlin.codegen.coroutines.CoroutineTransformerMethodVisitor
import org.jetbrains.kotlin.codegen.state.JvmBackendConfig
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/**
 * The one place that constructs kotlinc's transformer, for the compiler lines 2.1 to 2.3. Another line, whose
 * constructor differs, gets an adapter of its own.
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
        JvmBackendConfig(CompilerConfiguration()),
        hasReceiver,
    )
}
