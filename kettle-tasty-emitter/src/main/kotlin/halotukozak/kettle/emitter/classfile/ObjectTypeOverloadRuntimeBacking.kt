@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Runtime backing for a Kotlin `object` used as a type (`X.type`). The TASTY names the object's module class
 * (`X$`), so scalac links a call against a descriptor that names `X$`, while the host kotlinc compiled names the
 * object's own class (`X`). This file holds the two halves that close the gap:
 *
 * - the shared position helpers ([isModuleOf], [loadHostInstance], [loadModuleInstance], [objectProblem]) a facade
 *   forwarder over the module class uses, and
 * - [apply], which adds to a real class or interface, next to each host member whose signature names an object, an
 *   overload with the module-class descriptor: the overload passes `X.INSTANCE` where the host expects `X` and
 *   returns `X$.MODULE$` where the host returns `X`. A type parameter with several interface bounds is erased by
 *   scalac and kotlinc to different bounds, so the same kind of overload names the Scala erasure and casts to the
 *   host's one at each such position. On an interface the overload is a `default` method, so an
 *   implementing class needs no method of its own.
 *
 * DESCRIPTOR SAFETY RULE (the standing discipline of this file set): the host method is read from the real class
 * file and the object's class from the class path before anything is emitted; a member that does not verify is
 * skipped with a reason, never emitted as a call that cannot link.
 */
internal object ObjectTypeOverloadRuntimeBacking {
    private const val SCALA_MODULE_SUFFIX = '$'

    /** True when [facade] is the module class of the object whose own class [host] names (`LX$;` against `LX;`). */
    fun isModuleOf(facade: Type, host: Type): Boolean = facade.sort == Type.Sort.OBJECT &&
        host.sort == Type.Sort.OBJECT &&
        facade.internalName.toString() == "${host.internalName}$SCALA_MODULE_SUFFIX"

    /** True when [facade] and [host] are different reference types, a position where Scala and kotlinc erased a multi-bound type parameter to different bounds. */
    fun isErasureDifference(facade: Type, host: Type): Boolean = facade != host &&
        facade.sort == Type.Sort.OBJECT && host.sort == Type.Sort.OBJECT && !isModuleOf(facade, host)

    /** The positions (parameters, then the return) at which [descriptor] names a module class where [hostDescriptor] names the object's own class. */
    fun objectPositions(descriptor: Descriptor, hostDescriptor: Descriptor): List<Type> {
        val facade = Type.getMethodType(descriptor)
        val host = Type.getMethodType(hostDescriptor)
        if (facade.argumentCount != host.argumentCount) return []
        return (facade.argumentTypes.zip(host.argumentTypes) + (facade.returnType to host.returnType))
            .filter { [f, h] -> isModuleOf(f, h) }
            .map { [_, h] -> h }
    }

    /** `GETSTATIC <host>.INSTANCE`, the Kotlin singleton an object-typed argument stands for. */
    fun MethodVisitor.loadHostInstance(host: Type) {
        visitFieldInsn(Opcode.GETSTATIC, host.internalName, JvmNames.INSTANCE, host.descriptor)
    }

    /** `GETSTATIC <module>.MODULE$`, the Scala module singleton an object-typed result is handed back as. */
    fun MethodVisitor.loadModuleInstance(module: Type) {
        visitFieldInsn(Opcode.GETSTATIC, module.internalName, JvmNames.MODULE_FIELD, module.descriptor)
    }

    /** True when [classBytes] declares a `public static final INSTANCE` field of its own type. */
    fun declaresInstanceField(classBytes: ByteArray, internalName: JvmInternalName): Boolean {
        var found = false
        ClassReader(classBytes).visit(
            onField = { access, name, descriptor ->
                if (name == JvmNames.INSTANCE && access.isStatic && descriptor == Descriptor("L$internalName;")) {
                    found = true
                    abort()
                }
            },
        )
        return found
    }

    /**
     * A skip reason when an object position of [descriptor] against [hostDescriptor] cannot be bridged, else null:
     * a position whose object class cannot be read, or whose class declares no `INSTANCE` field, so no
     * `GETSTATIC` can link. [objectClassBytes] reads a class from the compiler output or the class path.
     */
    fun objectProblem(
        descriptor: Descriptor,
        hostDescriptor: Descriptor,
        objectClassBytes: (JvmInternalName) -> ByteArray?,
    ): String? = reason {
        for (host in objectPositions(descriptor, hostDescriptor).distinct()) {
            val bytes = objectClassBytes(host.internalName)
            assume(bytes != null) {
                "the object class ${host.internalName} has no readable class file, so its INSTANCE cannot be reached"
            }
            assume(declaresInstanceField(bytes, host.internalName)) {
                "the object class ${host.internalName} declares no INSTANCE field"
            }
        }
    }

    /**
     * A skip reason when [overload] cannot be emitted onto [rootBytes], else null: the host member must exist
     * with the host descriptor, the new descriptor must not be declared yet, differ from the host descriptor only
     * at object positions, and every object must be reachable ([objectProblem]).
     */
    private fun verify(
        overload: RuntimeBackingSpec.ObjectTypeOverload,
        root: JvmInternalName,
        table: ClassMemberTable,
        objectClassBytes: (JvmInternalName) -> ByteArray?,
    ): String? = reason {
        val hostKey = NES("${overload.hostName}${overload.hostDescriptor}")
        val key = NES("${overload.name}${overload.descriptor}")
        assume(table.methods.containsKey(hostKey)) {
            "kettle: expected $root.$hostKey for the object-typed overload ${overload.name}, but that class declares no such member; skipped"
        }
        assume(table.methods[hostKey] == false) {
            "kettle: expected $root.$hostKey to be an instance method; skipped"
        }
        assume(!table.methods.containsKey(key)) {
            "kettle: $root already declares $key; the object-typed overload is skipped"
        }
        val facade = Type.getMethodType(overload.descriptor)
        val host = Type.getMethodType(overload.hostDescriptor)
        val sameShape = facade.argumentCount == host.argumentCount &&
            (facade.argumentTypes.zip(host.argumentTypes) + (facade.returnType to host.returnType))
                .all { [f, h] -> f == h || isModuleOf(f, h) || isErasureDifference(f, h) }
        assume(sameShape) {
            "kettle: $root.${overload.name}${overload.descriptor} differs from $root.$hostKey outside an object or erased reference type; skipped"
        }
        objectProblem(overload.descriptor, overload.hostDescriptor, objectClassBytes)?.let {
            abort { "kettle: $root.$key: $it; skipped" }
        }
    }

    private fun MethodVisitor.emitBody(
        overload: RuntimeBackingSpec.ObjectTypeOverload,
        root: JvmInternalName,
        hostIsInterface: Boolean,
    ) {
        val facade = Type.getMethodType(overload.descriptor)
        val host = Type.getMethodType(overload.hostDescriptor)
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for ([index, type] in facade.argumentTypes.withIndex()) {
            if (isModuleOf(type, host.argumentTypes[index])) {
                loadHostInstance(host.argumentTypes[index])
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                if (isErasureDifference(type, host.argumentTypes[index])) {
                    visitTypeInsn(Opcode.CHECKCAST, host.argumentTypes[index].internalName)
                }
            }
            slot += type.size
        }
        visitMethodInsn(
            if (hostIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
            root,
            overload.hostName,
            overload.hostDescriptor,
            hostIsInterface,
        )
        if (isModuleOf(facade.returnType, host.returnType)) {
            visitInsn(Opcode.POP)
            loadModuleInstance(facade.returnType)
        } else if (isErasureDifference(facade.returnType, host.returnType)) {
            visitTypeInsn(Opcode.CHECKCAST, facade.returnType.internalName)
        }
        visitInsn(facade.returnType.getOpcode(Opcode.IRETURN))
    }

    /**
     * Augments [rootClassBytes] with one overload per entry of [spec] that verifies, each skipped entry giving a
     * reason. [objectClassBytes] reads the class of an object the overloads mention (compiler output or class
     * path). Returns [BackingResult.Skipped] when no entry verified, leaving the class untouched.
     */
    fun apply(
        spec: RuntimeBackingSpec.ObjectTypeOverloadRoot,
        rootClassBytes: ByteArray,
        objectClassBytes: (JvmInternalName) -> ByteArray?,
    ): BackingResult<RootBytesWithSkips> {
        val table = ClassMemberTable.read(rootClassBytes)
        val skipped = mutableListOf<String>()
        val ok = spec.objectTypeOverloads.filterVerified(skipped) {
            verify(it, spec.rootInternalName, table, objectClassBytes)
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no object-typed overloads; skipped",
            )
        }
        val hostIsInterface = ClassReader(rootClassBytes).access.isInterface
        val augmented = ClassFileEditor.augment(rootClassBytes) {
            for (overload in ok) {
                method(overload.name, overload.descriptor) {
                    emitBody(overload, spec.rootInternalName, hostIsInterface)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmented, skipped))
    }
}
