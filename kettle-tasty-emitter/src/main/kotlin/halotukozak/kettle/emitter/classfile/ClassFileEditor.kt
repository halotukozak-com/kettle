@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.plus

/**
 * ASM primitives: augment an existing class file with new interfaces/methods, and build a module class
 * (`Foo$`) from scratch with a working `MODULE$`. Only this file plus [CaseClassRuntimeBacking] and
 * [EnumRuntimeBacking] import `org.objectweb.asm` directly -- their method bodies need `Type`/`Opcode`,
 * not just the declaration-level [Emitter] surface this object exposes.
 *
 * [Emitter.appendToClinit] defers `<clinit>`'s `RETURN` until every append has run; meaningful only inside
 * [moduleClass]'s own `build` block -- [augment] never reads registered appends, so calling it there is a
 * silent no-op by design.
 *
 * `getCommonSuperClass` NEVER calls `super`: the default
 * `COMPUTE_FRAMES` merge uses `Class.forName`, which throws `TypeNotPresentException` for a class that
 * lives only on the TARGET compilation's classpath. Returning `java.lang.Object` is conservative but always
 * verifier-safe.
 */
internal object ClassFileEditor {
    private val CLASS_VERSION = ClassFileVersion.V1_8

    /** Builder handed to callers so no other file needs ASM types in its signature. */
    internal class Emitter internal constructor(private val cv: ClassVisitor, declared: Collection<NonEmptyString>) {
        /** Always a fresh copy: [declared] can be the frozen set `buildSet` returns, which only
         *  type-checks as [MutableSet] but throws [UnsupportedOperationException] on a real mutation. */
        private val declared = declared.toMutableSet()

        internal val clinitAppends: List<MethodVisitor.() -> Unit>
            field = mutableListOf<MethodVisitor.() -> Unit>()

        /** True when a member named [name] with [descriptor] is already declared on the class being built. */
        private fun alreadyDeclares(name: NonEmptyString, descriptor: Descriptor): Boolean =
            memberKey(name, descriptor) in declared

        /**
         * Emits a public method unless [name]+[descriptor] is already declared. Returns true when emitted.
         * [body] runs between `visitCode()` and `visitMaxs(0, 0)`/`visitEnd()` — with `COMPUTE_FRAMES` the
         * `visitMaxs` arguments are ignored but the call is still required by the ASM contract.
         */
        @IgnorableReturnValue
        internal fun method(
            name: NonEmptyString,
            descriptor: Descriptor,
            access: AccessFlag = AccessFlag.PUBLIC,
            body: MethodVisitor.() -> Unit,
        ): Boolean {
            val canEmit = !alreadyDeclares(name, descriptor)
            if (canEmit) {
                cv.visitMethod(access, name, descriptor)?.run {
                    visitCode()
                    body()
                    visitMaxs(0, 0)
                    visitEnd()
                }
                declared += memberKey(name, descriptor)
            }
            return canEmit
        }

        /** Emits a field unless [name]+[descriptor] is already declared. */
        internal fun field(
            name: NonEmptyString,
            descriptor: Descriptor,
            access: AccessFlag,
        ) {
            if (!alreadyDeclares(name, descriptor)) {
                cv.visitField(access, name, descriptor)
                declared += memberKey(name, descriptor)
            }
        }

        /**
         * Registers [body] to run inside `<clinit>`, after `MODULE$` is constructed and assigned, in
         * registration order. See the object KDoc: only [moduleClass] consumes these appends.
         */
        internal fun appendToClinit(body: MethodVisitor.() -> Unit) {
            clinitAppends += body
        }

        private fun memberKey(name: NonEmptyString, descriptor: Descriptor): NonEmptyString = NES("$name$descriptor")
    }

    /**
     * A [ClassWriter] whose frame computation never triggers classloading. See the object KDoc for why
     * `super.getCommonSuperClass` must never run inside the compiler plugin.
     */
    private class NonLoadingClassWriter(flags: Int, reader: ClassReader? = null) :
        ClassWriter(
            flags,
            reader,
            { type1, type2 -> if (type1 == type2) type1 else JvmTypes.OBJECT },
        )

    /** name+descriptor pairs already declared on [reader]'s class, via the shared `readDeclaredMembers` walker. */
    private fun declaredMembersOf(reader: ClassReader): Set<NonEmptyString> = buildSet {
        reader.visit(
            onField = { _, name, descriptor ->
                this += NES("$name$descriptor")
            },
            onMethod = { _, name, descriptor ->
                this += NES("$name$descriptor")
            },
        )
    }

    /**
     * Returns [classBytes] with [addInterfaces] added and [build] run against the result. All original
     * methods/fields/annotations are copied faithfully (the reader is visited with no `SKIP_*` flags); a
     * member [build] tries to emit whose name+descriptor is already declared is silently skipped, so
     * augmenting the same class twice with the same builder is a no-op the second time.
     */
    internal fun augment(
        classBytes: ByteArray,
        addInterfaces: List<JvmInternalName> = [],
        build: Emitter.() -> Unit,
    ): ByteArray {
        val reader = ClassReader(classBytes)
        val declared = declaredMembersOf(reader)

        val writer = NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visit(
                    version: ClassFileVersion,
                    access: AccessFlag,
                    name: JvmInternalName,
                    signature: String?,
                    superName: JvmInternalName?,
                    interfaces: List<JvmInternalName>,
                ) {
                    val merged = (interfaces + addInterfaces).distinct()
                    super.visit(version, access, name, signature, superName, merged)
                }

                override fun visitEnd() {
                    Emitter(this, declared).build()
                    super.visitEnd()
                }
            },
        )
        return writer.toByteArray()
    }

    /**
     * Returns [classBytes] with each method whose `name+descriptor` key is in [removeKeys] entirely
     * removed — the rest of the class (every other method, every field, the `INTERFACE`/supertype
     * shape) copied verbatim. [augment]'s own `method()` silently refuses to re-declare a key the ORIGINAL
     * class already carries, so an abstract method's declaration must be gone before a DEFAULT replacement
     * can be added under the identical `name+descriptor` — the exact key every already-compiled
     * `invokeinterface`/`invokevirtual` call site in the wild resolves against, so the replacement must
     * land under that SAME key, never a new one. See [DirectBoxBridgeRuntimeBacking]'s own reverse-bridge
     * mechanism, the first caller.
     */
    internal fun stripMethods(classBytes: ByteArray, removeKeys: Set<String>): ByteArray {
        if (removeKeys.isEmpty()) return classBytes
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(0, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = ifOrNull("$name$descriptor" !in removeKeys) {
                    super.visitMethod(access, name, descriptor, signature, exceptions)
                }
            },
        )
        return writer.toByteArray()
    }

    /**
     * Returns [classBytes] with each method whose `name+descriptor` key is in [newNames] renamed to the mapped
     * name and made private and synthetic, its body unchanged. The original key is then free for [augment].
     */
    internal fun relocateMethods(classBytes: ByteArray, newNames: Map<String, NonEmptyString>): ByteArray {
        if (newNames.isEmpty()) return classBytes
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(0, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    val newName = newNames["$name$descriptor"]
                        ?: return super.visitMethod(access, name, descriptor, signature, exceptions)
                    val hidden = (access and AccessFlag.PUBLIC.inv()) or AccessFlag.PRIVATE or AccessFlag.SYNTHETIC
                    return super.visitMethod(hidden, newName, descriptor, signature, exceptions)
                }
            },
        )
        return writer.toByteArray()
    }

    /** Rewrites one existing method's access from PRIVATE to PUBLIC, identified by [key] (`name+descriptor`)
     *  -- every other access bit and the method's own body are unchanged. See
     *  [ValueClassErasureBridgeRuntimeBacking]'s own caller: kotlinc's hidden, value-class-erased primary
     *  constructor. */
    internal fun widenToPublic(classBytes: ByteArray, key: String): ByteArray {
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(0, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    val newAccess = if ("$name$descriptor" == key) {
                        (access and AccessFlag.PRIVATE.inv()) or AccessFlag.PUBLIC
                    } else {
                        access
                    }
                    return super.visitMethod(newAccess, name, descriptor, signature, exceptions)
                }
            },
        )
        return writer.toByteArray()
    }

    /**
     * Builds a `public final` module class extending `java.lang.Object` from scratch: a public static final
     * `MODULE$` field, a private no-arg `<init>`, a `<clinit>` assigning `MODULE$`, then [build] for the caller's
     * own members.
     */
    internal fun moduleClass(
        internalName: JvmInternalName,
        interfaces: List<JvmInternalName>,
        build: Emitter.() -> Unit,
    ): ByteArray {
        val selfDescriptor = internalName.asDescriptor()
        return with(NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            declareModuleShell(internalName, interfaces, selfDescriptor)

            emitPrivateConstructor()

            // build() runs before <clinit> is written so every Emitter.appendToClinit registration is known
            // before <clinit>'s RETURN is emitted — see the object KDoc.
            val declared = ["<init>()V", "<clinit>()V", $$"MODULE$$$selfDescriptor"].map { NES(it) }
            val emitter = Emitter(this, declared)
            emitter.build()

            emitClinit(internalName, selfDescriptor, emitter.clinitAppends)

            visitEnd()
            toByteArray()
        }
    }

    /** A `public final` class whose public static [methods] each call the same method of [target]. */
    internal fun staticBridges(
        internalName: JvmInternalName,
        target: JvmInternalName,
        methods: Collection<Pair<NonEmptyString, Descriptor>>,
    ): ByteArray = with(NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            CLASS_VERSION,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.SYNTHETIC,
            internalName,
            null,
            JvmTypes.OBJECT,
            [],
        )
        for ([name, descriptor] in methods) {
            visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, name, descriptor)?.run {
                visitCode()
                var slot = 0
                for (type in Type.getArgumentTypes(descriptor)) {
                    visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                    slot += type.size
                }
                visitMethodInsn(Opcode.INVOKESTATIC, target, name, descriptor, false)
                visitInsn(Type.getReturnType(descriptor).getOpcode(Opcode.IRETURN))
                visitMaxs(0, 0)
                visitEnd()
            }
        }
        visitEnd()
        toByteArray()
    }

    private fun ClassWriter.declareModuleShell(
        internalName: JvmInternalName,
        interfaces: List<JvmInternalName>,
        selfDescriptor: Descriptor,
    ) {
        visit(
            CLASS_VERSION,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            null,
            JvmTypes.OBJECT,
            interfaces,
        )

        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            JvmNames.MODULE_FIELD,
            selfDescriptor,
            null,
            null,
        )
    }

    private fun ClassWriter.emitPrivateConstructor() {
        visitMethod(AccessFlag.PRIVATE, CONSTRUCTOR_NAME, JvmNames.NO_ARG_VOID_DESCRIPTOR)?.run {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmTypes.OBJECT,
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    private fun ClassWriter.emitClinit(
        internalName: JvmInternalName,
        selfDescriptor: Descriptor,
        clinitAppends: List<MethodVisitor.() -> Unit>,
    ) {
        visitMethod(AccessFlag.STATIC, JvmNames.CLINIT, JvmNames.NO_ARG_VOID_DESCRIPTOR)?.run {
            visitCode()
            visitTypeInsn(Opcode.NEW, internalName)
            visitInsn(Opcode.DUP)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                internalName,
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitFieldInsn(Opcode.PUTSTATIC, internalName, JvmNames.MODULE_FIELD, selfDescriptor)
            for (append in clinitAppends) {
                append()
            }
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }
}
