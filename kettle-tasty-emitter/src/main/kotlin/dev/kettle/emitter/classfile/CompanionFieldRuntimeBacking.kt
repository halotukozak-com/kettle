package dev.kettle.emitter.classfile

import dev.kettle.util.Name
import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.reason
import org.objectweb.asm.ClassReader
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Runtime backing for [RuntimeBackingSpec.FieldForwarder]: a module-class accessor whose real backing is
 * `GETSTATIC <outer>.<field> <descriptor>`, never `INVOKEVIRTUAL Companion.get<Name>()` -- the shape a
 * `@JvmField`-hoisted Kotlin companion constant (e.g. http4k's `Status.OK`) actually compiles to. Mirrors
 * [OperatorAliasRuntimeBacking]'s own verify/emitBody pair and restates the same standing discipline: NEVER
 * trust a computed descriptor over the real class file -- a forwarder is emitted ONLY after the real host
 * field is confirmed with the exact expected name, descriptor, and `ACC_STATIC`-ness.
 */
internal object CompanionFieldRuntimeBacking {
    data class Field(val descriptor: Name, val isStatic: Boolean)

    /** field-name -> (descriptor, isStatic), built via the shared [readDeclaredMembers] walker. */
    private fun readFields(classBytes: ByteArray): Map<Name, Field> = buildMap {
        readDeclaredMembers(
            ClassReader(classBytes),
            onField = { access, name, descriptor ->
                this[Name(name)] = Field(Name(descriptor), access and Opcodes.ACC_STATIC != 0)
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
        val field = declared[forwarder.fieldName]
        when {
            field == null -> {
                abort {
                    "kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} " +
                        "${forwarder.fieldDescriptor}, but that host declares no field named '${forwarder.fieldName}' " +
                        "(it declares: ${declared.keys}); skipped"
                }
            }

            field.descriptor != forwarder.fieldDescriptor -> {
                abort {
                    "kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} to have " +
                        "descriptor ${forwarder.fieldDescriptor}, but it is declared as ${field.descriptor}; skipped"
                }
            }

            !field.isStatic -> {
                abort {
                    "{kettle: expected ${forwarder.fieldOwnerInternalName}.${forwarder.fieldName} to be " +
                        "ACC_STATIC (a real @JvmField-hoisted companion constant is always static), but it is an " +
                        "instance field; skipped"
                }
            }
        }
    }

    /** `GETSTATIC owner.field fieldDescriptor; <typed return>` -- the whole method body. */
    fun MethodVisitor.emitBody(forwarder: RuntimeBackingSpec.FieldForwarder) {
        visitFieldInsn(
            Opcodes.GETSTATIC,
            forwarder.fieldOwnerInternalName.toString(),
            forwarder.fieldName.toString(),
            forwarder.fieldDescriptor.toString(),
        )
        visitInsn(Type.getType(forwarder.fieldDescriptor.toString()).getOpcode(Opcodes.IRETURN))
    }
}
