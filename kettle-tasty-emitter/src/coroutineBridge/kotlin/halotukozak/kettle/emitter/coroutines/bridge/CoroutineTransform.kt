package halotukozak.kettle.emitter.coroutines.bridge

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/** Runs kotlinc's coroutine transformer over a host prepared by [ReifiedMarkers]. */
internal class CoroutineTransform(private val owner: String, private val continuation: ContinuationClass) {
    fun apply(prepared: MethodNode, layout: HostLayout): MethodNode {
        val monitors = mutableListOf<String>()
        val result = MethodNode(prepared.access, prepared.name, layout.transformerDescriptor, null, null)
        val visitor = TransformerAdapter.visitor(
            result,
            prepared,
            owner,
            continuation.builder,
            !layout.isStatic,
            monitors::add,
        )
        prepared.accept(visitor)
        if (monitors.isNotEmpty()) refuse("a suspension point lies inside a monitor")
        layout.fromTransformer(result)
        result.desc = layout.descriptor
        result.access = (prepared.access and Opcodes.ACC_STATIC) or Opcodes.ACC_PUBLIC or Opcodes.ACC_SYNTHETIC
        return result
    }
}
