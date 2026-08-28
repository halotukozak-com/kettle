package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * ASM primitives: augment an existing class file with new interfaces/methods without disturbing
 * anything else, and build a module class (`Foo$`) from scratch with a working `MODULE$`.
 *
 * Through 04-10 this was the ONLY file in Kettle allowed to import `org.objectweb.asm`; [JvmDescriptors]
 * and [RuntimeBackingSpec] still describe shapes in Kettle's own vocabulary with no ASM import. 04-11 added
 * one more ASM-importing file, [CaseClassRuntimeBacking]: its method BODIES for a branching runtime
 * protocol need `Type`/`Label`/`Opcodes` directly, not just the declaration-level [Emitter] surface this
 * object exposes — but [CaseClassRuntimeBacking] still only ever calls into [augment]/[moduleClass] to
 * actually build a class, never constructs its own `ClassWriter`. [CompanionClassWriter]'s hand-rolled constant-pool patcher
 * stays exactly as it is (02-02) — this is a different order of problem, because real method bodies with
 * branches need verifier-satisfying `StackMapTable` frames. 04-12 added [EnumRuntimeBacking] as a third
 * ASM-importing file, for the identical reason.
 *
 * [Emitter.appendToClinit] is a 04-12 addition: [moduleClass] defers writing `<clinit>`'s `RETURN` until
 * every registered append has run, letting a caller assign extra static fields (e.g. `Color$`'s
 * case-aliasing `RED`/`GREEN`/`BLUE`) right after `MODULE$` is constructed. It is only meaningful inside
 * [moduleClass]'s own `build` block — [augment] never reads the registered appends, so calling it inside
 * [augment]'s `build` is a silent no-op by design (augmenting an existing class's `<clinit>` is out of
 * scope for both 04-10 and 04-12).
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
    class Emitter internal constructor(
        private val cv: ClassVisitor,
        private val declared: MutableSet<String>,
    ) {
        private val clinitAppends = mutableListOf<MethodVisitor.() -> Unit>()

        /** True when a member named [name] with [descriptor] is already declared on the class being built. */
        fun alreadyDeclares(
            name: String,
            descriptor: String,
        ): Boolean = memberKey(name, descriptor) in declared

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
        ): Boolean {
            if (alreadyDeclares(name, descriptor)) return false
            val mv = cv.visitMethod(access, name, descriptor, null, null)
            mv.visitCode()
            mv.body()
            mv.visitMaxs(0, 0)
            mv.visitEnd()
            declared += memberKey(name, descriptor)
            return true
        }

        /** Emits a field unless [name]+[descriptor] is already declared. */
        fun field(
            name: String,
            descriptor: String,
            access: Int,
        ) {
            if (alreadyDeclares(name, descriptor)) return
            cv.visitField(access, name, descriptor, null, null)
            declared += memberKey(name, descriptor)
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

        private fun memberKey(
            name: String,
            descriptor: String,
        ): String = "$name$descriptor"
    }

    /**
     * A [ClassWriter] whose frame computation never triggers classloading. See the object KDoc for why
     * `super.getCommonSuperClass` must never run inside the compiler plugin.
     */
    private class NonLoadingClassWriter : ClassWriter {
        constructor(reader: ClassReader, flags: Int) : super(reader, flags)
        constructor(flags: Int) : super(flags)

        override fun getCommonSuperClass(
            type1: String,
            type2: String,
        ): String = if (type1 == type2) type1 else OBJECT_INTERNAL_NAME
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
        val visitor =
            object : ClassVisitor(Opcodes.ASM9, writer) {
                override fun visit(
                    version: Int,
                    access: Int,
                    name: String,
                    signature: String?,
                    superName: String?,
                    interfaces: Array<out String>?,
                ) {
                    val merged = ((interfaces?.toList() ?: emptyList()) + addInterfaces).distinct().toTypedArray()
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

    /** The exact synthetic-constructor-overload descriptor Kotlin generates for an externally-callable no-value-arg constructor on an otherwise-private-constructor sealed/abstract class ([moduleClass]'s [superInitDescriptor]). */
    const val DEFAULT_CONSTRUCTOR_MARKER_DESC: String = "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"

    /**
     * Builds a `public final` module class extending [superInternalName] (`java.lang.Object` by default)
     * from scratch: a public static final `MODULE$` field, a private `<init>` that delegates to
     * [superInternalName]'s own constructor (chosen by [superInitDescriptor]; only `()V` and
     * [DEFAULT_CONSTRUCTOR_MARKER_DESC] — the two real shapes 08-08 measured on real Kotlin sealed-class
     * hierarchies — are supported, since those are the only two shapes any caller ever selects), a
     * `<clinit>` assigning `MODULE$`, then [build] for the caller's own members.
     *
     * 08-08: [superInternalName] is not always `java.lang.Object`. A Kotlin `object` that is itself a
     * subtype of a real class (e.g. `arrow.core.None : arrow.core.Option()`) needs its Kettle-synthesized
     * module class to be JVM-assignable to that real parent too — any consumer bytecode that stores or
     * passes `None$.MODULE$` where `Option` is expected fails JVM bytecode verification unless `None$`
     * genuinely extends `Option`. See `ModuleFacadeRuntimeBacking`'s own KDoc for how the caller determines
     * a safe [superInternalName]/
     * [superInitDescriptor] pair from the real parent `.class` file, degrading to plain `Object` (this
     * function's pre-08-08 behaviour) whenever no accessible constructor shape can be confirmed.
     */
    fun moduleClass(
        internalName: String,
        interfaces: List<String>,
        superInternalName: String = OBJECT_INTERNAL_NAME,
        superInitDescriptor: String = "()V",
        build: Emitter.() -> Unit,
    ): ByteArray {
        require(superInitDescriptor == "()V" || superInitDescriptor == DEFAULT_CONSTRUCTOR_MARKER_DESC) {
            "moduleClass only supports a superclass constructor shaped ()V or $DEFAULT_CONSTRUCTOR_MARKER_DESC, got $superInitDescriptor"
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
        if (superInitDescriptor == DEFAULT_CONSTRUCTOR_MARKER_DESC) {
            init.visitInsn(Opcodes.ACONST_NULL)
        }
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, "<init>", superInitDescriptor, false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        // build() runs BEFORE <clinit> is written (not after, as a first read of the old code might
        // suggest) so any Emitter.appendToClinit registrations are known before <clinit>'s RETURN is
        // emitted — see the object KDoc.
        val declared = mutableSetOf("<init>()V", "<clinit>()V", "MODULE\$" + selfDescriptor)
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
        data class Patched(
            val classBytes: ByteArray,
        ) : PermittedSubclassPatch

        /** The parent carries no `PermittedSubclasses` attribute at all (compiled below JVM 17, or not
         *  `sealed`) -- nothing for [addPermittedSubclass] to do. */
        data object NoAttribute : PermittedSubclassPatch

        /** The requested name is already listed; [classBytes] is left byte-for-byte alone. */
        data object AlreadyListed : PermittedSubclassPatch
    }

    /**
     * Adds [permittedSubclass] to [classBytes]' own real `PermittedSubclasses` attribute (JEP 409), IF that
     * attribute is already present -- i.e. only when kotlinc itself compiled this `sealed` parent at
     * `-jvm-target 17` or higher. Never adds the attribute where none existed: a parent with no
     * `PermittedSubclasses` at all is not JVM-enforced, so there is nothing to patch (and adding one where
     * kotlinc chose not to would be a NEW restriction Kettle invented, not a fix).
     *
     * FIDELITY-12 (`.planning/REQUIREMENTS.md`): [ModuleFacadeRuntimeBacking] synthesizes an ADDITIONAL
     * class (e.g. `None$`) that also `extends` a real sealed parent (e.g. `arrow/core/Option`), to give a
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
    fun addPermittedSubclass(
        classBytes: ByteArray,
        permittedSubclass: String,
    ): PermittedSubclassPatch {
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
        if (!sawAttribute) return PermittedSubclassPatch.NoAttribute
        if (alreadyPresent) return PermittedSubclassPatch.AlreadyListed

        val reader = ClassReader(classBytes)
        val writer = ClassWriter(reader, 0)
        val visitor =
            object : ClassVisitor(Opcodes.ASM9, writer) {
                override fun visitEnd() {
                    super.visitPermittedSubclass(permittedSubclass)
                    super.visitEnd()
                }
            }
        reader.accept(visitor, 0)
        return PermittedSubclassPatch.Patched(writer.toByteArray())
    }
}
