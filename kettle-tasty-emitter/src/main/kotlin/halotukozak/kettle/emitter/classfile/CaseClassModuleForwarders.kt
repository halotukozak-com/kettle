package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.plus

/** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
internal fun MethodVisitor.loadArgs(descriptors: List<Descriptor>, firstSlot: Int) {
    var slot = firstSlot
    for (descriptor in descriptors) {
        val type = Type.getType(descriptor)
        visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
        slot += type.size
    }
}

/** [loadArgs] from slot 1, with a trailing `Seq` copied into the host array when [varargElementInternalName] is set. */
private fun MethodVisitor.loadForwarderArgs(
    descriptors: List<Descriptor>,
    varargElementInternalName: JvmInternalName?,
) {
    if (varargElementInternalName == null) {
        loadArgs(descriptors, firstSlot = 1)
    } else {
        loadArgsBridgingTrailingSeq(descriptors.map { Type.getType(it) }, varargElementInternalName, firstSlot = 1)
    }
}

internal fun ClassFileEditor.Emitter.facadeForwarders(
    facade: RuntimeBackingSpec.FacadeForwarders?,
    module: JvmInternalName,
    shapeOf: (JvmInternalName) -> ClassMemberTable?,
    skippedForwarders: MutableList<String>,
) {
    for (forwarder in facade?.forwarders.orEmpty()) {
        facadeForwarder(module, forwarder, shapeOf, skippedForwarders)
    }
}

private fun ClassFileEditor.Emitter.facadeForwarder(
    module: JvmInternalName,
    forwarder: RuntimeBackingSpec.Forwarder,
    shapeOf: (JvmInternalName) -> ClassMemberTable?,
    skippedForwarders: MutableList<String>,
) {
    val [
        name,
        descriptor,
        hostInternalName,
        _,
        _,
        _,
        _,
        _,
        hostDescriptor,
        varargElementInternalName,
    ] = forwarder
    // A repeated parameter is a Seq on the Scala side and the host's array on the Kotlin side, so
    // the host lookup and the call use the host descriptor and the trailing Seq is copied into an array.
    val callDescriptor = if (varargElementInternalName != null) hostDescriptor else descriptor
    when (val shape = shapeOf(hostInternalName)) {
        null -> {
            skippedForwarders += "kettle: $module.$name forwards to $hostInternalName, " +
                "which has no compiled class file; skipped"
        }

        else -> emitVerifiedForwarder(module, forwarder, shape, callDescriptor, skippedForwarders)
    }
}

private fun ClassFileEditor.Emitter.emitVerifiedForwarder(
    module: JvmInternalName,
    forwarder: RuntimeBackingSpec.Forwarder,
    shape: ClassMemberTable,
    callDescriptor: Descriptor,
    skippedForwarders: MutableList<String>,
) {
    val [name, _, hostInternalName, hostIsStatic, hostName] = forwarder
    val key = NES("$hostName$callDescriptor")
    val actualIsStatic = shape.methods[key]
    when {
        actualIsStatic == null -> {
            skippedForwarders += "kettle: $module.$name expected " +
                "$hostInternalName.$hostName$callDescriptor, but that host " +
                "declares under '$hostName': " +
                shape.methods.keys.filter { it.startsWith(hostName) }
        }

        actualIsStatic != hostIsStatic -> {
            skippedForwarders += "kettle: $module.$name expected " +
                "$hostInternalName.$hostName$callDescriptor to be " +
                "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
                "${if (actualIsStatic) "static" else "an instance method"}; skipped"
        }

        else -> forwarderMethod(forwarder, callDescriptor)
    }
}

private fun ClassFileEditor.Emitter.forwarderMethod(
    forwarder: RuntimeBackingSpec.Forwarder,
    callDescriptor: Descriptor,
) {
    val [
        name,
        descriptor,
        hostInternalName,
        hostIsStatic,
        hostName,
        companionOuterInternalName,
        companionFieldName,
        _,
        _,
        varargElementInternalName,
    ] = forwarder
    val type = Type.getType(descriptor)
    val paramDescriptors = type.argumentTypes.map { it.descriptor }
    method(name, descriptor) {
        if (hostIsStatic) {
            loadForwarderArgs(
                paramDescriptors,
                varargElementInternalName,
            )
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                hostInternalName,
                hostName,
                callDescriptor,
                false,
            )
        } else {
            loadHostInstance(hostInternalName, companionOuterInternalName, companionFieldName)
            loadForwarderArgs(
                paramDescriptors,
                varargElementInternalName,
            )
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                hostInternalName,
                hostName,
                callDescriptor,
                false,
            )
        }
        emitReturn(type.returnType)
    }
}

private fun MethodVisitor.loadHostInstance(
    hostInternalName: JvmInternalName,
    companionOuterInternalName: JvmInternalName?,
    companionFieldName: NonEmptyString?,
) {
    // A COMPANION's singleton is a named static field on its OUTER class
    // (`GETSTATIC outer.<CompanionName>`), never an INSTANCE field on the companion
    // class itself -- the plain-object INSTANCE shape below is for every other instance
    // forwarder (a plain top-level `object`), which really does carry that field.
    if (companionOuterInternalName != null && companionFieldName != null) {
        visitFieldInsn(
            Opcode.GETSTATIC,
            companionOuterInternalName,
            companionFieldName,
            hostInternalName.asDescriptor(),
        )
    } else {
        visitFieldInsn(
            Opcode.GETSTATIC,
            hostInternalName,
            JvmNames.INSTANCE,
            hostInternalName.asDescriptor(),
        )
    }
}

internal fun ClassFileEditor.Emitter.defaultForwarders(
    facade: RuntimeBackingSpec.FacadeForwarders?,
    hostClassBytes: (JvmInternalName) -> ByteArray?,
    skippedForwarders: MutableList<String>,
) {
    // One new reduced-arity INSTANCE method per trailing-default-suffix overload among the
    // companion's own methods -- identical shape to ModuleFacadeRuntimeBacking's own use of
    // DefaultForwarderRuntimeBacking, just landing on THIS (case-class companion) module class.
    for (declared in facade?.defaultForwarders.orEmpty()) {
        val hostBytes = hostClassBytes(declared.hostInternalName)
        val forwarder = DefaultForwarderRuntimeBacking.resolve(declared, hostBytes)
        val reason = DefaultForwarderRuntimeBacking.verify(forwarder, hostBytes)
        if (reason != null) {
            skippedForwarders += reason
        } else {
            method(forwarder.name, forwarder.descriptor) {
                emitBody(forwarder)
            }
        }
    }
}

internal fun ClassFileEditor.Emitter.operatorAliasForwarders(
    facade: RuntimeBackingSpec.FacadeForwarders?,
    hostClassBytes: (JvmInternalName) -> ByteArray?,
    skippedForwarders: MutableList<String>,
) {
    // One new INSTANCE method per operator-alias forwarder among the companion's own methods --
    // identical shape to ModuleFacadeRuntimeBacking's own use of OperatorAliasRuntimeBacking, just
    // landing on THIS (case-class companion) module class.
    for (alias in facade?.operatorAliases.orEmpty()) {
        val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
        if (reason != null) {
            skippedForwarders += reason
        } else {
            method(alias.name, alias.descriptor) {
                OperatorAliasRuntimeBacking.emitBody(this, alias)
            }
        }
    }
}

internal fun ClassFileEditor.Emitter.fieldForwarders(
    facade: RuntimeBackingSpec.FacadeForwarders?,
    hostClassBytes: (JvmInternalName) -> ByteArray?,
    skippedForwarders: MutableList<String>,
) {
    // One new method per getter-less, field-backed companion val (the companion type-handle val
    // among them) -- identical shape to ModuleFacadeRuntimeBacking's own use of
    // CompanionFieldRuntimeBacking, just landing on THIS (case-class companion) module class.
    for (forwarder in facade?.fieldForwarders.orEmpty()) {
        val reason = CompanionFieldRuntimeBacking.verify(
            forwarder,
            hostClassBytes(forwarder.fieldOwnerInternalName),
        )
        if (reason != null) {
            skippedForwarders += reason
        } else {
            method(forwarder.name, forwarder.descriptor) {
                emitBody(forwarder)
            }
        }
    }
}
