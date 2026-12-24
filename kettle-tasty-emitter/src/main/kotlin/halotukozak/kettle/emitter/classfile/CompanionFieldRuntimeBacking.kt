package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Runtime backing for [RuntimeBackingSpec.FieldForwarder]: a module-class accessor whose real backing is
 * `GETSTATIC <outer>.<field> <descriptor>`, never `INVOKEVIRTUAL Companion.get<Name>()` -- the shape a
 * `@JvmField`-hoisted Kotlin companion constant (e.g. http4k's `Status.OK`) actually compiles to. Mirrors
 * [OperatorAliasRuntimeBacking]'s own verify/emitBody pair and restates the same standing discipline: NEVER
 * trust a computed descriptor over the real class file -- a forwarder is emitted ONLY after the real host
 * field is confirmed with the exact expected name, descriptor, and `ACC_STATIC`-ness.
 */
internal object CompanionFieldRuntimeBacking {
    data class Field(
        val descriptor: Descriptor,
        val isStatic: Boolean,
        val isFinal: Boolean,
    )

    /** field-name -> (descriptor, isStatic), built via the shared `readDeclaredMembers` walker. */
    private fun readFields(classBytes: ByteArray): Map<NonEmptyString, Field> = buildMap {
        ClassReader(classBytes).visit(
            onField = { access, name, descriptor ->
                this[name] = Field(descriptor, access.isStatic, access.isFinal)
            },
        )
    }

    /**
     * Verifies [forwarder]'s real static field genuinely exists on [fieldOwnerClassBytes] with its exact
     * name and descriptor -- the DESCRIPTOR SAFETY RULE (see the object KDoc). Returns a human-readable
     * skip reason, or null when it is safe to emit.
     */
    fun verify(forwarder: RuntimeBackingSpec.FieldForwarder, fieldOwnerClassBytes: ByteArray?): String? = reason {
        assume(fieldOwnerClassBytes != null) {
            "kettle: ${forwarder.name} field-backed accessor for '${forwarder.fieldName}' targets " +
                "${forwarder.fieldOwnerInternalName}, which has no compiled class file; skipped"
        }
        val declared = readFields(fieldOwnerClassBytes)
        when (val field = declared[forwarder.fieldName]) {
            null -> abort {
                "kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} " +
                    "${forwarder.fieldDescriptor}, but that host declares no field named '${forwarder.fieldName}' " +
                    "(it declares: ${declared.keys}); skipped"
            }

            else if field.descriptor != forwarder.fieldDescriptor -> abort {
                "kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} to have " +
                    "descriptor ${forwarder.fieldDescriptor}, but it is declared as ${field.descriptor}; skipped"
            }

            else if !field.isStatic -> abort {
                "{kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} to be " +
                    "ACC_STATIC (a real @JvmField-hoisted companion constant is always static), but it is an " +
                    "instance field; skipped"
            }

            else if forwarder.isSetter && field.isFinal -> abort {
                "kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} to be assignable, " +
                    "but it is final; skipped"
            }
        }
    }

    private val UNSIGNED_UNDERLYING: Map<Descriptor, Descriptor> = mapOf(
        Descriptor("Lkotlin/UByte;") to Descriptor("B"),
        Descriptor("Lkotlin/UShort;") to Descriptor("S"),
        Descriptor("Lkotlin/UInt;") to Descriptor("I"),
        Descriptor("Lkotlin/ULong;") to Descriptor("J"),
    )

    /** The primitive kotlinc stores an unsigned `const val` / `@JvmField` in, or null for any other descriptor. */
    fun unsignedUnderlying(descriptor: Descriptor): Descriptor? = UNSIGNED_UNDERLYING[descriptor]

    /**
     * `GETSTATIC owner.field fieldDescriptor; <typed return>` -- the whole method body. For a setter, the argument is
     * loaded and written with `PUTSTATIC`, and the method returns void. An unsigned accessor type is boxed after the
     * read and unboxed before the write, since the field itself holds the bare primitive.
     */
    fun MethodVisitor.emitBody(forwarder: RuntimeBackingSpec.FieldForwarder) {
        val accessorType = forwarder.accessorValueDescriptor
        val isUnsigned = unsignedUnderlying(accessorType) != null
        val box = Type.getType(accessorType).internalName
        val raw = forwarder.fieldDescriptor
        if (forwarder.isSetter) {
            visitVarInsn(Type.getType(accessorType).getOpcode(Opcode.ILOAD), 1)
            if (isUnsigned) {
                visitMethodInsn(Opcode.INVOKEVIRTUAL, box, JvmNames.UNBOX_IMPL, Descriptor("()$raw"), false)
            }
            visitFieldInsn(Opcode.PUTSTATIC, forwarder.fieldOwnerInternalName, forwarder.fieldName, raw)
            visitInsn(Opcode.RETURN)
            return
        }
        visitFieldInsn(Opcode.GETSTATIC, forwarder.fieldOwnerInternalName, forwarder.fieldName, raw)
        if (isUnsigned) {
            visitMethodInsn(Opcode.INVOKESTATIC, box, JvmNames.BOX_IMPL, Descriptor("($raw)L$box;"), false)
        }
        visitInsn(Type.getType(accessorType).getOpcode(Opcode.IRETURN))
    }
}
