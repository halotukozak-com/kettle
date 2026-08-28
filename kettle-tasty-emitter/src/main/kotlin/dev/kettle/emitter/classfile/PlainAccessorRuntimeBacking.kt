package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for a PLAIN (non-case, non-enum) Kotlin class's own constructor
 * `val`/`var` property accessors — FIDELITY-09/10's sibling gap, but for a class's OWN root, not a
 * companion/module: `Scala3TreePickler` already pickles [Scala3ClassDef.values][
 * dev.kettle.model.scala3.Scala3ClassDef.values] as real class-body `VALDEF` members regardless of
 * case-ness (`cls.values.map { plain(valDef(it, cls)) }`), so e.g. `class Box<out T>(val value: T)`'s
 * `.value` genuinely TYPECHECKS from Scala 3 today — [RuntimeBackingSpec] simply never gave it any runtime
 * implementation, a real, reproduced `NoSuchMethodError` (FIDELITY-11 in `.planning/REQUIREMENTS.md`).
 *
 * The fix reuses [CaseClassRuntimeBacking]'s own proven shape for its case-accessor methods verbatim
 * (`ALOAD 0; GETFIELD root.name descriptor; <return>`) — a Kotlin constructor property's backing field is
 * always named exactly the property name, the same fact that makes case-class accessors work, so no
 * getter-method-name translation (unlike [ModuleFacadeRuntimeBacking]'s `hostName`) is needed here at all.
 *
 * Deliberately does NOT attempt a plain class's own companion (its OWN extra methods, if any) — that stays
 * the explicitly out-of-scope shape `RuntimeBackingSpecTest` documents ("of returns null only for a plain
 * class with a companion").
 */
internal object PlainAccessorRuntimeBacking {
    /** What [apply] produced. */
    sealed interface BackingResult {
        /** [rootBytes] is the augmented root class. */
        data class Backed(
            val rootBytes: ByteArray,
        ) : BackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        data class Skipped(
            val reason: String,
        ) : BackingResult
    }

    /** name -> descriptor for declared fields, gathered without visiting any code. */
    private fun readFieldDescriptors(rootClassBytes: ByteArray): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        ClassReader(rootClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    fields[name] = descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return fields
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real root `.class`) with one accessor method per
     * [RuntimeBackingSpec.accessors] entry, reading the real declared field directly (`GETFIELD`) — the
     * DESCRIPTOR SAFETY RULE, matching [CaseClassRuntimeBacking.apply]: a field missing from the real class
     * file is SKIPPED (not emitted as bytecode that lies), and only the accessors that resolve cleanly are
     * backed — a single unrepresentable property does not sacrifice every other property on the same class.
     */
    fun apply(
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
    ): BackingResult {
        require(spec.kind == RuntimeBackingKind.PLAIN_ACCESSORS) {
            "PlainAccessorRuntimeBacking.apply called with kind=${spec.kind} -- not a PLAIN_ACCESSORS spec"
        }
        val root = spec.rootInternalName
        val fieldDescriptors = readFieldDescriptors(rootClassBytes)

        val realAccessors =
            spec.accessors.mapNotNull { accessor ->
                val real = fieldDescriptors[accessor.name] ?: return@mapNotNull null
                RuntimeBackingSpec.Accessor(accessor.name, real)
            }
        if (realAccessors.isEmpty()) {
            return BackingResult.Skipped(
                "kettle: $root has none of its expected fields " +
                    "(${spec.accessors.map { it.name }}); runtime backing skipped",
            )
        }

        val augmentedRoot =
            ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
                realAccessors.forEach { accessor ->
                    method(accessor.name, "()${accessor.descriptor}") {
                        visitVarInsn(Opcodes.ALOAD, 0)
                        visitFieldInsn(Opcodes.GETFIELD, root, accessor.name, accessor.descriptor)
                        visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcodes.IRETURN))
                    }
                }
            }
        return BackingResult.Backed(augmentedRoot)
    }
}
