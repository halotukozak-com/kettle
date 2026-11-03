@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.emitter.visit
import dev.kettle.emitter.visitField
import dev.kettle.emitter.visitFieldInsn
import dev.kettle.emitter.visitMethod
import dev.kettle.emitter.visitMethodInsn
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.util.Name
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * ASM primitives: augment an existing class file with new interfaces/methods, and build a module class
 * (`Foo$`) from scratch with a working `MODULE$`. Only this file plus [CaseClassRuntimeBacking] and
 * [EnumRuntimeBacking] import `org.objectweb.asm` directly -- their method bodies need `Type`/`Opcodes`,
 * not just the declaration-level [Emitter] surface this object exposes.
 *
 * [Emitter.appendToClinit] defers `<clinit>`'s `RETURN` until every append has run; meaningful only inside
 * [moduleClass]'s own `build` block -- [augment] never reads registered appends, so calling it there is a
 * silent no-op by design.
 *
 * [getCommonSuperClass][NonLoadingClassWriter.getCommonSuperClass] NEVER calls `super`: the default
 * `COMPUTE_FRAMES` merge uses `Class.forName`, which throws `TypeNotPresentException` for a class that
 * lives only on the TARGET compilation's classpath. Returning `java.lang.Object` is conservative but always
 * verifier-safe.
 */
object ClassFileEditor {
    private const val CLASS_VERSION = Opcodes.V1_8
    private val OBJECT_INTERNAL_NAME = Name("java/lang/Object")

    /** Builder handed to callers so no other file needs ASM types in its signature. */
    class Emitter internal constructor(private val cv: ClassVisitor, private val declared: MutableSet<String>) {
        val clinitAppends: List<MethodVisitor.() -> Unit>
            field = mutableListOf<MethodVisitor.() -> Unit>()

        /** True when a member named [name] with [descriptor] is already declared on the class being built. */
        fun alreadyDeclares(name: Name, descriptor: Name): Boolean = memberKey(name, descriptor) in declared

        /**
         * Emits a public method unless [name]+[descriptor] is already declared. Returns true when emitted.
         * [body] runs between `visitCode()` and `visitMaxs(0, 0)`/`visitEnd()` — with `COMPUTE_FRAMES` the
         * `visitMaxs` arguments are ignored but the call is still required by the ASM contract.
         */
        @IgnorableReturnValue
        fun method(
            name: Name,
            descriptor: Name,
            access: Int = Opcodes.ACC_PUBLIC,
            body: MethodVisitor.() -> Unit,
        ): Boolean {
            val canEmit = !alreadyDeclares(name, descriptor)
            if (canEmit) {
                with(cv.visitMethod(access, name, descriptor)) {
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
            name: Name,
            descriptor: Name,
            access: Int,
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

        private fun memberKey(name: Name, descriptor: Name): String = "$name$descriptor"
    }

    /**
     * A [ClassWriter] whose frame computation never triggers classloading. See the object KDoc for why
     * `super.getCommonSuperClass` must never run inside the compiler plugin.
     */
    private class NonLoadingClassWriter : ClassWriter {
        constructor(reader: ClassReader, flags: Int) : super(reader, flags)
        constructor(flags: Int) : super(flags)

        override fun getCommonSuperClass(type1: String, type2: String): String =
            if (type1 == type2) type1 else OBJECT_INTERNAL_NAME.toString()
    }

    /** name+descriptor pairs already declared on [reader]'s class, via the shared [readDeclaredMembers] walker. */
    private fun declaredMembersOf(reader: ClassReader): MutableSet<String> {
        val declared = mutableSetOf<String>()
        readDeclaredMembers(
            reader,
            onField = { _, name, descriptor -> declared += "$name$descriptor" },
            onMethod = { _, name, descriptor -> declared += "$name$descriptor" },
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
        addInterfaces: List<Name> = [],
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
                    .map { it.toString() }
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
            ): MethodVisitor? = ifOrNull("$name$descriptor" !in removeKeys) {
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
        val descriptor: Name

        /** `ACONST_NULL` — the [DEFAULT_CONSTRUCTOR_MARKER_DESC] shape. */
        data class ConstNull(override val descriptor: Name) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKEVIRTUAL host.getterName ()descriptor` — a real,
         *  accessible zero-arg getter on the real singleton, possibly inherited. */
        data class HostGetter(
            val hostInternalName: Name,
            val getterName: Name,
            override val descriptor: Name,
        ) : SuperCtorArg

        /** `GETSTATIC host.INSTANCE Lhost;; INVOKESTATIC owner.accessorName (LparamInternalName;)descriptor`
         *  — Kotlin's own `access$get<X>$p` private-field bridge, declared on an ancestor and taking that
         *  ancestor's type. */
        data class HostStaticAccessor(
            val hostInternalName: Name,
            val ownerInternalName: Name,
            val accessorName: Name,
            val paramInternalName: Name,
            override val descriptor: Name,
        ) : SuperCtorArg

        /** `LDC owner; LDC fieldName; Class.getDeclaredField; setAccessible(true); GETSTATIC host.INSTANCE;
         *  Field.get; CHECKCAST` — a real private instance field declared on an ancestor that has no
         *  accessible getter or bridge. */
        data class HostPrivateField(
            val hostInternalName: Name,
            val ownerInternalName: Name,
            val fieldName: Name,
            override val descriptor: Name,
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
        internalName: Name,
        interfaces: List<Name>,
        superInternalName: Name = OBJECT_INTERNAL_NAME,
        superInitDescriptor: Name = Name("()V"),
        superInitArgs: List<SuperCtorArg> = [],
        build: Emitter.() -> Unit,
    ): ByteArray {
        val superInitParams = Type.getMethodType(superInitDescriptor).argumentTypes.map { Name(it.descriptor) }
        require(superInitParams == superInitArgs.map { it.descriptor }) {
            "moduleClass's super-init argument plan must match $superInternalName.<init>$superInitDescriptor " +
                "exactly: expected $superInitParams, got ${superInitArgs.map { it.descriptor }}"
        }
        val selfDescriptor = "L$internalName;"
        return with(NonLoadingClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                CLASS_VERSION,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                internalName,
                null,
                superInternalName,
                interfaces,
            )

            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "MODULE$",
                selfDescriptor,
                null,
                null,
            )

            with(visitMethod(Opcodes.ACC_PRIVATE, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                for (arg in superInitArgs) {
                    when (arg) {
                        is SuperCtorArg.ConstNull -> {
                            visitInsn(Opcodes.ACONST_NULL)
                        }

                        is SuperCtorArg.HostGetter -> {
                            visitFieldInsn(
                                Opcodes.GETSTATIC,
                                arg.hostInternalName,
                                Name("INSTANCE"),
                                Name("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                arg.hostInternalName,
                                arg.getterName,
                                Name("()${arg.descriptor}"),
                                false,
                            )
                        }

                        is SuperCtorArg.HostStaticAccessor -> {
                            visitFieldInsn(
                                Opcodes.GETSTATIC,
                                arg.hostInternalName,
                                Name("INSTANCE"),
                                Name("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcodes.INVOKESTATIC,
                                arg.ownerInternalName,
                                arg.accessorName,
                                Name("(L${arg.paramInternalName};)${arg.descriptor}"),
                                false,
                            )
                        }

                        is SuperCtorArg.HostPrivateField -> {
                            visitLdcInsn(Type.getObjectType(arg.ownerInternalName.toString()))
                            visitLdcInsn(arg.fieldName.toString())
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                Name("java/lang/Class"),
                                Name("getDeclaredField"),
                                Name("(Ljava/lang/String;)Ljava/lang/reflect/Field;"),
                                false,
                            )
                            visitInsn(Opcodes.DUP)
                            visitInsn(Opcodes.ICONST_1)
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                Name("java/lang/reflect/Field"),
                                Name("setAccessible"),
                                Name("(Z)V"),
                                false,
                            )
                            visitFieldInsn(
                                Opcodes.GETSTATIC,
                                arg.hostInternalName,
                                Name("INSTANCE"),
                                Name("L${arg.hostInternalName};"),
                            )
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                Name("java/lang/reflect/Field"),
                                Name("get"),
                                Name("(Ljava/lang/Object;)Ljava/lang/Object;"),
                                false,
                            )
                            visitTypeInsn(Opcodes.CHECKCAST, Type.getType(arg.descriptor.toString()).internalName)
                        }
                    }
                }
                visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, CONSTRUCTOR_NAME, superInitDescriptor, false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            // build() runs BEFORE <clinit> is written (not after, as a first read of the old code might
            // suggest) so any Emitter.appendToClinit registrations are known before <clinit>'s RETURN is
            // emitted — see the object KDoc.
            val declared = mutableSetOf("<init>()V", "<clinit>()V", $$"MODULE$$$selfDescriptor")
            val emitter = Emitter(this, declared)
            emitter.build()

            with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, internalName.toString())
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, internalName.toString(), "<init>", "()V", false)
                visitFieldInsn(Opcodes.PUTSTATIC, internalName.toString(), "MODULE$", selfDescriptor)
                for (append in emitter.clinitAppends) {
                    append()
                }
                visitInsn(Opcodes.RETURN)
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
        var sawAttribute = false
        var alreadyPresent = false
        readDeclaredMembers(
            ClassReader(classBytes),
            onPermittedSubclass = { permittedSubclassName ->
                sawAttribute = true
                if (permittedSubclassName.toString() == permittedSubclass) alreadyPresent = true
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
