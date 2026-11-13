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
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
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
object ClassFileEditor {
    private val CLASS_VERSION = ClassFileVersion.V1_8
    private val OBJECT_INTERNAL_NAME = NES("java/lang/Object")

    /** Builder handed to callers so no other file needs ASM types in its signature. */
    class Emitter internal constructor(private val cv: ClassVisitor, declared: Collection<NonEmptyString>) {
        /** Always a fresh copy: [declared] can be the frozen set `buildSet` returns, which only
         *  type-checks as [MutableSet] but throws [UnsupportedOperationException] on a real mutation. */
        private val declared = declared.toMutableSet()

        val clinitAppends: List<MethodVisitor.() -> Unit>
            field = mutableListOf<MethodVisitor.() -> Unit>()

        /** True when a member named [name] with [descriptor] is already declared on the class being built. */
        private fun alreadyDeclares(name: NonEmptyString, descriptor: NonEmptyString): Boolean =
            memberKey(name, descriptor) in declared

        /**
         * Emits a public method unless [name]+[descriptor] is already declared. Returns true when emitted.
         * [body] runs between `visitCode()` and `visitMaxs(0, 0)`/`visitEnd()` — with `COMPUTE_FRAMES` the
         * `visitMaxs` arguments are ignored but the call is still required by the ASM contract.
         */
        @IgnorableReturnValue
        fun method(
            name: NonEmptyString,
            descriptor: NonEmptyString,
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
        fun field(
            name: NonEmptyString,
            descriptor: NonEmptyString,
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
        fun appendToClinit(body: MethodVisitor.() -> Unit) {
            clinitAppends += body
        }

        private fun memberKey(name: NonEmptyString, descriptor: NonEmptyString): NonEmptyString = name + descriptor
    }

    /**
     * A [ClassWriter] whose frame computation never triggers classloading. See the object KDoc for why
     * `super.getCommonSuperClass` must never run inside the compiler plugin.
     */
    private class NonLoadingClassWriter(flags: Int, reader: ClassReader? = null) :
        ClassWriter(
            flags,
            reader,
            { type1, type2 -> if (type1 == type2) type1 else OBJECT_INTERNAL_NAME },
        )

    /** name+descriptor pairs already declared on [reader]'s class, via the shared `readDeclaredMembers` walker. */
    private fun declaredMembersOf(reader: ClassReader): Set<NonEmptyString> = buildSet {
        reader.visit(
            onField = { _, name, descriptor ->
                this += name + descriptor
            },
            onMethod = { _, name, descriptor ->
                this += name + descriptor
            },
        )
    }

    /**
     * Returns [classBytes] with [addInterfaces] added and [build] run against the result. All original
     * methods/fields/annotations are copied faithfully (the reader is visited with no `SKIP_*` flags); a
     * member [build] tries to emit whose name+descriptor is already declared is silently skipped, so
     * augmenting the same class twice with the same builder is a no-op the second time.
     */
    fun augment(
        classBytes: ByteArray,
        addInterfaces: List<NonEmptyString> = [],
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
                    name: NonEmptyString,
                    signature: String?,
                    superName: NonEmptyString?,
                    interfaces: List<NonEmptyString>,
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
    fun stripMethods(classBytes: ByteArray, removeKeys: Set<String>): ByteArray {
        if (removeKeys.isEmpty()) return classBytes
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(0, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = ifOrNull("$name$descriptor" !in removeKeys) {
                    super.visitMethod(access, name, descriptor, signature, exceptions)
                }
            },
        )
        return writer.toByteArray()
    }

    /** Rewrites one existing method's access from PRIVATE to PUBLIC, identified by [key] (`name+descriptor`)
     *  -- every other access bit and the method's own body are unchanged. See
     *  [ValueClassErasureBridgeRuntimeBacking]'s own caller: kotlinc's hidden, value-class-erased primary
     *  constructor. */
    fun widenToPublic(classBytes: ByteArray, key: String): ByteArray {
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(0, reader)
        reader.accept(
            object : ClassVisitor(APIVersion.ASM9, writer) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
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

    /** The exact synthetic-constructor-overload descriptor Kotlin generates for an externally-callable no-value-arg constructor on an otherwise-private-constructor sealed/abstract class ([moduleClass]'s `superInitDescriptor`). */
    val DEFAULT_CONSTRUCTOR_MARKER_DESC: NonEmptyString =
        NES("(Lkotlin/jvm/internal/DefaultConstructorMarker;)V")

    /** How [moduleClass] loads ONE real argument value for its `super(...)` call. [descriptor] is the JVM
     *  type the loaded value has, and must equal the matching super-constructor parameter descriptor. */
    sealed interface SuperCtorArg {
        val descriptor: NonEmptyString

        /** `ACONST_NULL` — the [DEFAULT_CONSTRUCTOR_MARKER_DESC] shape. */
        data class ConstNull(override val descriptor: NonEmptyString) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKEVIRTUAL host.getterName ()descriptor` — a real,
         *  accessible zero-arg getter on the real singleton, possibly inherited. */
        data class HostGetter(
            val hostInternalName: NonEmptyString,
            val getterName: NonEmptyString,
            override val descriptor: NonEmptyString,
        ) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKESTATIC owner.accessorName (LparamInternalName;)descriptor`
         *  — Kotlin's own `access$get<X>$p` private-field bridge, declared on an ancestor and taking that
         *  ancestor's type. */
        data class HostStaticAccessor(
            val hostInternalName: NonEmptyString,
            val ownerInternalName: NonEmptyString,
            val accessorName: NonEmptyString,
            val paramInternalName: NonEmptyString,
            override val descriptor: NonEmptyString,
        ) : SuperCtorArg

        /** `LDC owner; LDC fieldName; Class.getDeclaredField; setAccessible(true); GETSTATIC host.INSTANCE;
         *  Field.get; CHECKCAST` — a real private instance field declared on an ancestor that has no
         *  accessible getter or bridge. */
        data class HostPrivateField(
            val hostInternalName: NonEmptyString,
            val ownerInternalName: NonEmptyString,
            val fieldName: NonEmptyString,
            override val descriptor: NonEmptyString,
        ) : SuperCtorArg {
            init {
                require(descriptor.isReferenceDescriptor) {
                    "HostPrivateField reads through Field.get, which boxes primitives; got $descriptor"
                }
            }
        }
    }

    /**
     * Builds a `public final` module class extending [superInternalName] (`java.lang.Object` by default)
     * from scratch: a public static final `MODULE$` field, a private `<init>` that delegates to
     * [superInternalName]'s own constructor with [superInitArgs] loaded as its real argument values, a
     * `<clinit>` assigning `MODULE$`, then [build] for the caller's own members.
     *
     * [superInitArgs] must produce exactly the descriptors [superInitDescriptor]'s parameter types name,
     * element for element — this is checked eagerly, refusing to emit a `super()` call that cannot link.
     *
     * [superInternalName] is not always `java.lang.Object`: a Kotlin `object` that is itself a subtype of a
     * real class (e.g. `arrow.core.None : arrow.core.Option()`) needs its Kettle-synthesized module class
     * to be JVM-assignable to that real parent too — any consumer bytecode that stores or passes
     * `None$.MODULE$` where `Option` is expected fails JVM bytecode verification unless `None$` genuinely
     * extends `Option`. See `ModuleFacadeRuntimeBacking`'s own KDoc for how the caller determines a safe
     * [superInternalName]/[superInitDescriptor]/[superInitArgs] triple from the real parent `.class` file,
     * degrading to plain `Object` whenever no accessible constructor shape can be confirmed.
     */
    fun moduleClass(
        internalName: NonEmptyString,
        interfaces: List<NonEmptyString>,
        superInternalName: NonEmptyString = OBJECT_INTERNAL_NAME,
        superInitDescriptor: NonEmptyString = JvmNames.NO_ARG_VOID_DESCRIPTOR,
        superInitArgs: List<SuperCtorArg> = [],
        build: Emitter.() -> Unit,
    ): ByteArray {
        val superInitParams = Type.getMethodType(superInitDescriptor).argumentTypes.map { it.descriptor }
        require(superInitParams == superInitArgs.map { it.descriptor }) {
            "moduleClass's super-init argument plan must match $superInternalName.<init>$superInitDescriptor " +
                "exactly: expected $superInitParams, got ${superInitArgs.map { it.descriptor }}"
        }
        val selfDescriptor = NES("L$internalName;")
        return with(NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                CLASS_VERSION,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                internalName,
                null,
                superInternalName,
                interfaces,
            )

            visitField(
                AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                JvmNames.MODULE_FIELD,
                selfDescriptor,
                null,
                null,
            )

            visitMethod(AccessFlag.PRIVATE, CONSTRUCTOR_NAME, JvmNames.NO_ARG_VOID_DESCRIPTOR)?.run {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                for (arg in superInitArgs) {
                    when (arg) {
                        is SuperCtorArg.ConstNull -> {
                            visitInsn(Opcode.ACONST_NULL)
                        }

                        is SuperCtorArg.HostGetter -> {
                            visitFieldInsn(
                                Opcode.GETSTATIC,
                                arg.hostInternalName,
                                JvmNames.INSTANCE,
                                NES("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                arg.hostInternalName,
                                arg.getterName,
                                arg.descriptor.asNoArgMethodDescriptor(),
                                false,
                            )
                        }

                        is SuperCtorArg.HostStaticAccessor -> {
                            visitFieldInsn(
                                Opcode.GETSTATIC,
                                arg.hostInternalName,
                                JvmNames.INSTANCE,
                                NES("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcode.INVOKESTATIC,
                                arg.ownerInternalName,
                                arg.accessorName,
                                NES("(L${arg.paramInternalName};)${arg.descriptor}"),
                                false,
                            )
                        }

                        is SuperCtorArg.HostPrivateField -> {
                            visitLdcInsn(Type.getObjectType(arg.ownerInternalName))
                            visitLdcInsn(arg.fieldName)
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                NES("java/lang/Class"),
                                NES("getDeclaredField"),
                                NES("(Ljava/lang/String;)Ljava/lang/reflect/Field;"),
                                false,
                            )
                            visitInsn(Opcode.DUP)
                            visitInsn(Opcode.ICONST_1)
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                NES("java/lang/reflect/Field"),
                                NES("setAccessible"),
                                NES("(Z)V"),
                                false,
                            )
                            visitFieldInsn(
                                Opcode.GETSTATIC,
                                arg.hostInternalName,
                                JvmNames.INSTANCE,
                                NES("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                NES("java/lang/reflect/Field"),
                                NES("get"),
                                NES("(Ljava/lang/Object;)Ljava/lang/Object;"),
                                false,
                            )
                            visitTypeInsn(Opcode.CHECKCAST, Type.getType(arg.descriptor).internalName)
                        }
                    }
                }
                visitMethodInsn(Opcode.INVOKESPECIAL, superInternalName, CONSTRUCTOR_NAME, superInitDescriptor, false)
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            // build() runs BEFORE <clinit> is written (not after, as a first read of the old code might
            // suggest) so any Emitter.appendToClinit registrations are known before <clinit>'s RETURN is
            // emitted — see the object KDoc.
            val declared = ["<init>()V", "<clinit>()V", $$"MODULE$$$selfDescriptor"].map { NES(it) }
            val emitter = Emitter(this, declared)
            emitter.build()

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
                for (append in emitter.clinitAppends) {
                    append()
                }
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    /** What [addPermittedSubclass] did. */
    sealed interface PermittedSubclassPatch {
        /** [classBytes] is the parent class with the requested name appended to its own `PermittedSubclasses`. */
        class Patched(val classBytes: ByteArray) : PermittedSubclassPatch

        /** The parent carries no `PermittedSubclasses` attribute at all (compiled below JVM 17, or not
         *  `sealed`) -- nothing for [addPermittedSubclass] to do. */
        object NoAttribute : PermittedSubclassPatch

        /** The requested name is already listed; `classBytes` is left byte-for-byte alone. */
        object AlreadyListed : PermittedSubclassPatch
    }

    /**
     * Adds [permittedSubclass] to [classBytes]' own real `PermittedSubclasses` attribute (JEP 409), IF that
     * attribute is already present -- i.e. only when kotlinc itself compiled this `sealed` parent at
     * `-jvm-target 17` or higher. Never adds the attribute where none existed: a parent with no
     * `PermittedSubclasses` at all is not JVM-enforced, so there is nothing to patch (and adding one where
     * kotlinc chose not to would be a NEW restriction Kettle invented, not a fix).
     *
     * [ModuleFacadeRuntimeBacking] synthesizes an ADDITIONAL class (e.g. `None$`) that also `extends` or
     * `implements` a real sealed parent (e.g. `arrow/core/Option`, or a `sealed interface`), to give a
     * Kotlin `object` the `MODULE$`-bearing shape Scala 3's object convention needs. At JVM 17+, kotlinc's
     * own `PermittedSubclasses` on that parent lists only the REAL Kotlin subclass names it compiled itself
     * -- never Kettle's synthesized facade -- so the JVM's own class-loading verifier rejects the facade
     * outright (`IncompatibleClassChangeError`) the moment it is loaded, unconditionally. This function is
     * how [RuntimeBackingPass] closes that gap: treating `PermittedSubclasses`, like `MODULE$`, as
     * something runtime backing must patch onto the real parent `.class` file.
     *
     * Uses a plain (no-`COMPUTE_*`) [ClassWriter] deliberately -- unlike [augment]/[moduleClass], nothing
     * here touches a method body or adds a member, so there are no frames or maxs to recompute; a straight
     * reader-to-writer copy plus one extra `visitPermittedSubclass` call is the whole change.
     */
    fun addPermittedSubclass(classBytes: ByteArray, permittedSubclass: NonEmptyString): PermittedSubclassPatch {
        var sawAttribute = false
        var alreadyPresent = false
        ClassReader(classBytes).visit(
            onPermittedSubclass = { permittedSubclassName ->
                sawAttribute = true
                if (permittedSubclassName == permittedSubclass) {
                    alreadyPresent = true
                    abort()
                }
            },
        )
        return when {
            !sawAttribute -> {
                PermittedSubclassPatch.NoAttribute
            }

            alreadyPresent -> {
                PermittedSubclassPatch.AlreadyListed
            }

            else -> {
                val reader = ClassReader(classBytes)
                val writer = ClassWriter(0, reader)
                reader.accept(
                    object : ClassVisitor(APIVersion.ASM9, writer) {
                        override fun visitEnd() {
                            super.visitPermittedSubclass(permittedSubclass)
                            super.visitEnd()
                        }
                    },
                )
                PermittedSubclassPatch.Patched(writer.toByteArray())
            }
        }
    }
}
