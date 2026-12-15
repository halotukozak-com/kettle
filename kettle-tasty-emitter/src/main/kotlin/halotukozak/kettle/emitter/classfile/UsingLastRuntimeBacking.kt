package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.catchToNull

/**
 * The name a [Scala3DefDef.usingLast] def links to, pickled as `@targetName` and declared by its adapter. It differs
 * from [name] because the adapter's descriptor can equal the Kotlin-order one when the types coincide.
 */
internal fun usingLastJvmName(name: String): String = "$name$$" + "usingLast"

/**
 * One adapter per [Scala3DefDef.usingLast] def of [methods]. [facadeName] is the name the def's Kotlin-order method
 * has on the class, [linkedName] the one its TASTY links to before the suffix.
 */
internal fun usingLastAdapters(
    methods: List<Scala3DefDef>,
    linkedName: (Scala3DefDef) -> String,
    facadeName: (Scala3DefDef) -> String,
): List<RuntimeBackingSpec.UsingLastAdapter> = methods.filter { it.usingLast }.mapNotNull { def ->
    val aliased = def.aliasedMethodName?.takeIf { def.receiverParam == null && !def.isBackedLikePrimary }
    val target = if (aliased == null) {
        def
    } else {
        methods.firstOrNull {
            it.synthesis == null && it.name == aliased && it.contextParams == def.contextParams &&
                it.params == def.params
        }
    }
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }
    if (target == null || descriptors == null) {
        null
    } else {
        RuntimeBackingSpec.UsingLastAdapter(
            name = scalaJvmName(NES(usingLastJvmName(linkedName(def)))),
            targetName = scalaJvmName(NES(facadeName(target))),
            targetDescriptor = descriptors.facade,
            contextCount = def.contextParams.size,
            valueCount = def.params.size + if (def.receiverParam != null) 1 else 0,
        )
    }
}

/** [descriptor] of a method taking [contextCount] context arguments first, with them moved behind its [valueCount] value arguments. */
internal fun usingLastDescriptor(
    descriptor: Descriptor,
    contextCount: Int,
    valueCount: Int
): Descriptor {
    val type = Type.getMethodType(descriptor)
    val arguments = type.argumentTypes.toList()
    val context = arguments.take(contextCount)
    val values = arguments.drop(contextCount).take(valueCount)
    val rest = arguments.drop(contextCount + valueCount)
    return Type.getMethodDescriptor(type.returnType, values + context + rest)
}

/** Adds the [RuntimeBackingSpec.UsingLastAdapter]s of a module class or a Kotlin class, once every method they call is on it. */
internal object UsingLastRuntimeBacking {
    fun apply(
        module: JvmInternalName,
        adapters: List<RuntimeBackingSpec.UsingLastAdapter>,
        moduleBytes: ByteArray,
    ): BackingResult<RootBytesWithSkips> {
        val declared = ClassMemberTable.read(moduleBytes).methods
        val skipped = mutableListOf<String>()
        val ok = adapters.filterVerified(skipped) { adapter ->
            val target = NES("${adapter.targetName}${adapter.targetDescriptor}")
            val own = NES("${adapter.name}${adapter.descriptor}")
            when {
                declared[target] != false ->
                    "kettle: $module declares no instance method $target; ${adapter.name} is skipped"

                own in declared -> "kettle: $module already declares $own; the adapter is skipped"

                else -> null
            }
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(skipped.firstOrNull() ?: "kettle: $module has no adapters; skipped")
        }
        val augmented = ClassFileEditor.augment(moduleBytes, addInterfaces = []) {
            for (adapter in ok) {
                method(adapter.name, adapter.descriptor) { emitBody(module, adapter) }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmented, skipped))
    }

    private val RuntimeBackingSpec.UsingLastAdapter.descriptor: Descriptor
        get() = usingLastDescriptor(targetDescriptor, contextCount, valueCount)

    private fun MethodVisitor.emitBody(module: JvmInternalName, adapter: RuntimeBackingSpec.UsingLastAdapter) {
        val arguments = Type.getArgumentTypes(adapter.descriptor)
        val slots = arguments.runningFold(1) { slot, type -> slot + type.size }
        val valueEnd = adapter.valueCount
        val contextEnd = valueEnd + adapter.contextCount
        visitVarInsn(Opcode.ALOAD, 0)
        for (index in (valueEnd until contextEnd) + (0 until valueEnd) + (contextEnd until arguments.size)) {
            visitVarInsn(arguments[index].getOpcode(Opcode.ILOAD), slots[index])
        }
        visitMethodInsn(Opcode.INVOKEVIRTUAL, module, adapter.targetName, adapter.targetDescriptor, false)
        visitInsn(Type.getReturnType(adapter.targetDescriptor).getOpcode(Opcode.IRETURN))
    }
}
