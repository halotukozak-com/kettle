package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * ASM primitives: augment an existing class file with new interfaces/methods without disturbing
 * anything else, and build a module class (`Foo$`) from scratch with a working `MODULE$`.
 *
 * [JvmDescriptors] and [RuntimeBackingSpec] still describe shapes in Kettle's own vocabulary with no ASM
 * import — only this file plus [CaseClassRuntimeBacking] and [EnumRuntimeBacking] import
 * `org.objectweb.asm` directly, because their method BODIES for a branching runtime protocol need
 * `Type`/`Label`/`Opcodes`, not just the declaration-level [Emitter] surface this object exposes. Both
 * still only ever call into [augment]/[moduleClass] to actually build a class, never construct their own
 * `ClassWriter`. [CompanionClassWriter]'s hand-rolled constant-pool patcher stays a separate, simpler
 * mechanism — it never needs verifier-satisfying `StackMapTable` frames the way a real branching method
 * body does.
 *
 * [Emitter.appendToClinit]: [moduleClass] defers writing `<clinit>`'s `RETURN` until every registered
 * append has run, letting a caller assign extra static fields (e.g. `Color$`'s case-aliasing
 * `RED`/`GREEN`/`BLUE`) right after `MODULE$` is constructed. It is only meaningful inside [moduleClass]'s
 * own `build` block — [augment] never reads the registered appends, so calling it inside [augment]'s
 * `build` is a silent no-op by design (augmenting an existing class's `<clinit>` is out of scope).
 *
 * `COMPUTE_FRAMES` is used throughout because case-class/enum companion bodies
 * (`productElement`/`productElementName`/`fromOrdinal`/...) are branching by nature, and class-file major
 * version 52+ requires those frames for any branching method. Hand-rolling frame inference is not a
 * defensible trade against one ASM flag.
 *
 * [getCommonSuperClass][NonLoadingClassWriter.getCommonSuperClass] is overridden and NEVER calls `super`:
 * `COMPUTE_FRAMES` asks the writer to merge reference types when computing frames, and the default
 * implementation does so via `Class.forName` — which throws `TypeNotPresentException` for classes like
 * `kettle/sample/Point` or `scala/Product` that live only on the TARGET compilation's classpath, never on
 * Kettle's own. Returning `java.lang.Object` for any non-identical pair is conservative but always
 * verifiable: the JVM verifier only needs an actual common supertype, and `Object` always is one.
 */
object ClassFileEditor {
    private const val CLASS_VERSION = Opcodes.V1_8
    private const val OBJECT_INTERNAL_NAME = "java/lang/Object"

    /** Builder handed to callers so no other file needs ASM types in its signature. */
    class Emitter internal constructor(private val cv: ClassVisitor, private val declared: MutableSet<String>) {
        private val clinitAppends = mutableListOf<MethodVisitor.() -> Unit>()

        /** True when a member named [name] with [descriptor] is already declared on the class being built. */
        fun alreadyDeclares(name: String, descriptor: String): Boolean = memberKey(name, descriptor) in declared

        /**
         * Emits a public method unless [name]+[descriptor] is already declared. Returns true when emitted.
         * [body] runs between `visitCode()` and `visitMaxs(0, 0)`/`visitEnd()` — with `COMPUTE_FRAMES` the
         * `visitMaxs` arguments are ignored but the call is still required by the ASM contract.
         */
        fun method(
            name: String,
            descriptor: String,
            access: Int = Opcodes.ACC_PUBLIC,
            body: MethodVisitor.() -> Unit,
        ): Boolean = if (alreadyDeclares(name, descriptor)) {
            false
        } else {
            val mv = cv.visitMethod(access, name, descriptor, null, null)
            mv.visitCode()
            mv.body()
            mv.visitMaxs(0, 0)
            mv.visitEnd()
            declared += memberKey(name, descriptor)
            true
        }

        /** Emits a field unless [name]+[descriptor] is already declared. */
        fun field(
            name: String,
            descriptor: String,
            access: Int,
        ) {
            if (!alreadyDeclares(name, descriptor)) {
                cv.visitField(access, name, descriptor, null, null)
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

        /** [moduleClass]'s own read of what [appendToClinit] registered. */
        internal fun clinitAppends(): List<MethodVisitor.() -> Unit> = clinitAppends

        private fun memberKey(name: String, descriptor: String): String = "$name$descriptor"
    }

    /**
     * A [ClassWriter] whose frame computation never triggers classloading. See the object KDoc for why
     * `super.getCommonSuperClass` must never run inside the compiler plugin.
     */
    private class NonLoadingClassWriter : ClassWriter {
        constructor(reader: ClassReader, flags: Int) : super(reader, flags)
        constructor(flags: Int) : super(flags)

        override fun getCommonSuperClass(type1: String, type2: String): String =
            if (type1 == type2) type1 else OBJECT_INTERNAL_NAME
    }

    /** name+descriptor pairs already declared on [reader]'s class, gathered without visiting any code. */
    private fun declaredMembersOf(reader: ClassReader): MutableSet<String> {
        val declared = mutableSetOf<String>()
        reader.accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    declared += "$name$descriptor"
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    declared += "$name$descriptor"
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return declared
    }

    /**
     * Returns [classBytes] with [addInterfaces] added and [build] run against the result. All original
     * methods/fields/annotations are copied faithfully (the reader is visited with no `SKIP_*` flags); a
     * member [build] tries to emit whose name+descriptor is already declared is silently skipped, so
     * augmenting the same class twice with the same builder is a no-op the second time.
     */
    fun augment(
        classBytes: ByteArray,
        addInterfaces: List<String> = emptyList(),
        build: Emitter.() -> Unit,
    ): ByteArray {
        val reader = ClassReader(classBytes)
        val declared = declaredMembersOf(reader)

        val writer = NonLoadingClassWriter(reader, ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        val visitor = object : ClassVisitor(Opcodes.ASM9, writer) {
            override fun visit(
                version: Int,
                access: Int,
                name: String,
                signature: String?,
                superName: String?,
                interfaces: Array<out String>?,
            ) {
                val merged = interfaces
                    ?.toList()
                    .orEmpty()
                    .plus(addInterfaces)
                    .distinct()
                    .toTypedArray()
                super.visit(version, access, name, signature, superName, merged)
            }

            override fun visitEnd() {
                Emitter(this, declared).build()
                super.visitEnd()
            }
        }
        reader.accept(visitor, 0)
        return writer.toByteArray()
    }

    /**
     * Returns [classBytes] with each method whose `name+descriptor` key is in [removeKeys] entirely
     * removed — the rest of the class (every other method, every field, the `ACC_INTERFACE`/supertype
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
        val writer = NonLoadingClassWriter(reader, 0)
        val visitor = object : ClassVisitor(Opcodes.ASM9, writer) {
            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor? = if ("$name$descriptor" in removeKeys) {
                null
            } else {
                super.visitMethod(access, name, descriptor, signature, exceptions)
            }
        }
        reader.accept(visitor, 0)
        return writer.toByteArray()
    }

    /** Rewrites one existing method's access from PRIVATE to PUBLIC, identified by [key] (`name+descriptor`)
     *  -- every other access bit and the method's own body are unchanged. See
     *  [ValueClassErasureBridgeRuntimeBacking]'s own caller: kotlinc's hidden, value-class-erased primary
     *  constructor. */
    fun widenToPublic(classBytes: ByteArray, key: String): ByteArray {
        val reader = ClassReader(classBytes)
        val writer = NonLoadingClassWriter(reader, 0)
        val visitor = object : ClassVisitor(Opcodes.ASM9, writer) {
            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor? {
                val newAccess = if ("$name$descriptor" == key) {
                    (access and Opcodes.ACC_PRIVATE.inv()) or Opcodes.ACC_PUBLIC
                } else {
                    access
                }
                return super.visitMethod(newAccess, name, descriptor, signature, exceptions)
            }
        }
        reader.accept(visitor, 0)
        return writer.toByteArray()
    }

    /** The exact synthetic-constructor-overload descriptor Kotlin generates for an externally-callable no-value-arg constructor on an otherwise-private-constructor sealed/abstract class ([moduleClass]'s [superInitDescriptor]). */
    const val DEFAULT_CONSTRUCTOR_MARKER_DESC: String = "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"

    /** How [moduleClass] loads ONE real argument value for its `super(...)` call. [descriptor] is the JVM
     *  type the loaded value has, and must equal the matching super-constructor parameter descriptor. */
    sealed interface SuperCtorArg {
        val descriptor: String

        /** `ACONST_NULL` — the [DEFAULT_CONSTRUCTOR_MARKER_DESC] shape. */
        data class ConstNull(override val descriptor: String) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKEVIRTUAL host.getterName ()descriptor` — a real,
         *  accessible zero-arg getter on the real singleton, possibly inherited. */
        data class HostGetter(
            val hostInternalName: String,
            val getterName: String,
            override val descriptor: String,
        ) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKESTATIC owner.accessorName (LparamInternalName;)descriptor`
         *  — Kotlin's own `access$get<X>$p` private-field bridge, declared on an ancestor and taking that
         *  ancestor's type. */
        data class HostStaticAccessor(
            val hostInternalName: String,
            val ownerInternalName: String,
            val accessorName: String,
            val paramInternalName: String,
            override val descriptor: String,
        ) : SuperCtorArg

        /** `LDC owner; LDC fieldName; Class.getDeclaredField; setAccessible(true); GETSTATIC host.INSTANCE;
         *  Field.get; CHECKCAST` — a real private instance field declared on an ancestor that has no
         *  accessible getter or bridge. */
        data class HostPrivateField(
            val hostInternalName: String,
            val ownerInternalName: String,
            val fieldName: String,
            override val descriptor: String,
        ) : SuperCtorArg {
            init {
                require(descriptor.startsWith("L") || descriptor.startsWith("[")) {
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
        internalName: String,
        interfaces: List<String>,
        superInternalName: String = OBJECT_INTERNAL_NAME,
        superInitDescriptor: String = "()V",
        superInitArgs: List<SuperCtorArg> = emptyList(),
        build: Emitter.() -> Unit,
    ): ByteArray {
        val superInitParams = Type.getMethodType(superInitDescriptor).argumentTypes.map { it.descriptor }
        require(superInitParams == superInitArgs.map { it.descriptor }) {
            "moduleClass's super-init argument plan must match $superInternalName.<init>$superInitDescriptor " +
                "exactly: expected $superInitParams, got ${superInitArgs.map { it.descriptor }}"
        }
        val selfDescriptor = "L$internalName;"
        val writer = NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        writer.visit(
            CLASS_VERSION,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            internalName,
            null,
            superInternalName,
            interfaces.toTypedArray(),
        )

        writer.visitField(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "MODULE$",
            selfDescriptor,
            null,
            null,
        )

        val init = writer.visitMethod(Opcodes.ACC_PRIVATE, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        for (arg in superInitArgs) {
            when (arg) {
                is SuperCtorArg.ConstNull -> init.visitInsn(Opcodes.ACONST_NULL)
                is SuperCtorArg.HostGetter -> {
                    init.visitFieldInsn(
                        Opcodes.GETSTATIC, arg.hostInternalName, "INSTANCE", "L${arg.hostInternalName};",
                    )
                    init.visitMethodInsn(
                        Opcodes.INVOKEVIRTUAL, arg.hostInternalName, arg.getterName, "()${arg.descriptor}", false,
                    )
                }
                is SuperCtorArg.HostStaticAccessor -> {
                    init.visitFieldInsn(
                        Opcodes.GETSTATIC, arg.hostInternalName, "INSTANCE", "L${arg.hostInternalName};",
                    )
                    init.visitMethodInsn(
                        Opcodes.INVOKESTATIC, arg.ownerInternalName, arg.accessorName,
                        "(L${arg.paramInternalName};)${arg.descriptor}", false,
                    )
                }
                is SuperCtorArg.HostPrivateField -> {
                    init.visitLdcInsn(Type.getObjectType(arg.ownerInternalName))
                    init.visitLdcInsn(arg.fieldName)
                    init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "getDeclaredField",
                        "(Ljava/lang/String;)Ljava/lang/reflect/Field;", false)
                    init.visitInsn(Opcodes.DUP)
                    init.visitInsn(Opcodes.ICONST_1)
                    init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/reflect/Field", "setAccessible", "(Z)V", false)
                    init.visitFieldInsn(Opcodes.GETSTATIC, arg.hostInternalName, "INSTANCE", "L${arg.hostInternalName};")
                    init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/reflect/Field", "get",
                        "(Ljava/lang/Object;)Ljava/lang/Object;", false)
                    init.visitTypeInsn(Opcodes.CHECKCAST, Type.getType(arg.descriptor).internalName)
                }
            }
        }
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, "<init>", superInitDescriptor, false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        // build() runs BEFORE <clinit> is written (not after, as a first read of the old code might
        // suggest) so any Emitter.appendToClinit registrations are known before <clinit>'s RETURN is
        // emitted — see the object KDoc.
        val declared = mutableSetOf("<init>()V", "<clinit>()V", $$"MODULE$$$selfDescriptor")
        val emitter = Emitter(writer, declared)
        emitter.build()

        val clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        clinit.visitTypeInsn(Opcodes.NEW, internalName)
        clinit.visitInsn(Opcodes.DUP)
        clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, internalName, "<init>", "()V", false)
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, internalName, "MODULE$", selfDescriptor)
        emitter.clinitAppends().forEach { append -> clinit.append() }
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    /** What [addPermittedSubclass] did. */
    sealed interface PermittedSubclassPatch {
        /** [classBytes] is the parent class with the requested name appended to its own `PermittedSubclasses`. */
        class Patched(val classBytes: ByteArray) : PermittedSubclassPatch

        /** The parent carries no `PermittedSubclasses` attribute at all (compiled below JVM 17, or not
         *  `sealed`) -- nothing for [addPermittedSubclass] to do. */
        object NoAttribute : PermittedSubclassPatch

        /** The requested name is already listed; [classBytes] is left byte-for-byte alone. */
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
    fun addPermittedSubclass(classBytes: ByteArray, permittedSubclass: String): PermittedSubclassPatch {
        val probe = ClassReader(classBytes)
        var sawAttribute = false
        var alreadyPresent = false
        probe.accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitPermittedSubclass(permittedSubclassName: String) {
                    sawAttribute = true
                    if (permittedSubclassName == permittedSubclass) alreadyPresent = true
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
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
                val writer = ClassWriter(reader, 0)
                val visitor = object : ClassVisitor(Opcodes.ASM9, writer) {
                    override fun visitEnd() {
                        super.visitPermittedSubclass(permittedSubclass)
                        super.visitEnd()
                    }
                }
                reader.accept(visitor, 0)
                PermittedSubclassPatch.Patched(writer.toByteArray())
            }
        }
    }
}
