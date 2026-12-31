package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.AnnotationVisitor
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.FieldVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.AS_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.CLASS_LITERAL_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.ENUM_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.IS_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.MARKER
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.NEED_CLASS_REIFICATION
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.NEW_ARRAY_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.SAFE_AS_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.TYPE_OF_KIND
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.arrayClass
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.cast
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.enumConstants
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.isCheck
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.newArray
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.safeCast
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.typeOfValue
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toDescriptor
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.Opcodes
import org.objectweb.asm.signature.SignatureReader
import org.objectweb.asm.signature.SignatureVisitor
import org.objectweb.asm.Type as AsmType

/**
 * Clones the classes a Kotlin `inline fun <reified T>` instantiates and that kotlinc left marker-bearing
 * (an `object : Matcher<T>`, a crossinline lambda): the original carries `reifiedOperationMarker` calls that
 * throw, because a real call site would regenerate the class with the concrete type.
 *
 * For `Owner$f$1` the clone is `Owner$f$1$ct`. Every constructor takes `2 * reified.size` extra `Class`
 * parameters, first the raw classes of the type parameters and then their boxed counterparts (see
 * [ReifiedClassVariantRewriter]), and stores them in private fields. A class that holds a `typeOf` marker, or
 * instantiates a class that reaches one, takes one more extra `kotlin.reflect.KType` per parameter in
 * `kTypeParameters`, after the `Class` pairs, so a closure holding only is-checks, as-casts and class literals
 * keeps the constructors it had. The markers inside the clone read those fields exactly like the host variant
 * reads its locals, and the `needClassReification` calls kotlinc emits before instantiating such a class are
 * dropped. A class the clone instantiates that is marker-bearing in turn is cloned along with it and receives
 * the extras from the fields of the clone that instantiates it.
 *
 * A suspend lambda (`SuspendLambda`) is cloned like any other class: its fields (`label`, `L$n`, the captured
 * values) are copied, the extras follow the trailing `Continuation`, its `create` instantiates the clone and hands
 * the extras on from the fields of `this`, and `invokeSuspend` and `invokeSuspend$$forInline` read them from
 * those fields. It must have one constructor and, when it has a `create` (kotlinc omits it where `invoke`
 * instantiates the lambda), a `create` that instantiates only the class itself among the classes of its own
 * family. The continuation of a suspend method of a nested class (`ContinuationImpl`) is cloned the same way, with
 * one constructor and no `create`. Any other coroutine state machine and a class whose superclass
 * is generic in a type variable (the generic argument is read back reflectively) are refused. A singleton lambda (kotlinc's default lambda `{}` of a reified parameter) is cloned only when the
 * host reads its `INSTANCE` field: the clone drops the field and the class initializer, opens its constructor and
 * is instantiated per read with the tag classes, because one shared instance cannot carry a tag.
 */
internal class AnonymousClassCloner(
    private val reified: List<NonEmptyString>,
    kTypeParameters: Set<NonEmptyString>,
    private val inputBytes: (JvmInternalName) -> ByteArray?,
    private val access: ClassAccess,
) {
    private val built = linkedMapOf<JvmInternalName, ByteArray>()
    private val singletons = mutableSetOf<JvmInternalName>()
    private val factsByName = mutableMapOf<JvmInternalName, ClassFacts?>()

    /** The indices of the reified parameters whose evidence is a `KType`, in declaration order. */
    private val kTypeIndices: List<Int> = reified.indices.filter { reified[it] in kTypeParameters }

    private val typeOfReached = mutableSetOf<Int>()

    /** The indices of the reified parameters named by a `typeOf` marker of a class cloned so far. */
    val typeOfParameterIndices: Set<Int> get() = typeOfReached

    /** The first reason a class could not be cloned, or null. */
    var rejected: String? = null
        private set

    /** The cloned classes by clone name, in the order they were built. */
    val clones: Map<JvmInternalName, ByteArray> get() = built

    /** The class each clone was made of, by clone name. */
    val originals: Map<JvmInternalName, JvmInternalName>
        get() = built.keys.associateWith { JvmInternalName(it.toString().removeSuffix(CLONE_SUFFIX)) }

    /** Whether the clone of [name] takes `KType` extras: it holds a `typeOf` marker or instantiates a class that does. */
    fun carriesKTypes(name: JvmInternalName): Boolean = kTypeIndices.isNotEmpty() && reachesTypeOf(name, mutableSetOf())

    private fun reachesTypeOf(name: JvmInternalName, visiting: MutableSet<JvmInternalName>): Boolean {
        val facts = factsOf(name) ?: return false
        if (facts.typeOfMarkers > 0) return true
        if (!visiting.add(name)) return false
        return facts.instantiated.any { reachesTypeOf(it, visiting) }
    }

    /** The constructor parameters the clone of [name] adds: the raw classes, the boxed ones, then the `KType`s. */
    fun extraParameters(name: JvmInternalName): NonEmptyString = NES(
        JvmTypes.CLASS_DESCRIPTOR.toString().repeat(2 * reified.size) +
            if (carriesKTypes(name)) JvmTypes.KTYPE_DESCRIPTOR.toString().repeat(kTypeIndices.size) else "",
    )

    private fun extraSlots(name: JvmInternalName): Int =
        2 * reified.size + if (carriesKTypes(name)) kTypeIndices.size else 0

    fun cloneName(name: JvmInternalName): JvmInternalName = JvmInternalName("$name$CLONE_SUFFIX")

    fun isCloned(name: JvmInternalName): Boolean = cloneName(name) in built

    /** [descriptor] of the constructor of the clone of [owner]: its parameters renamed to the clones, then the extras. */
    fun withExtraParameters(descriptor: Descriptor, owner: JvmInternalName): Descriptor {
        val renamed = retarget(descriptor).toString()
        return Descriptor(
            renamed.substringBeforeLast(')') + extraParameters(owner) + ")" + renamed.substringAfterLast(')'),
        )
    }

    /** [name], or its clone when one was built, so a reference from the host follows its `new` to the clone. */
    fun retarget(name: JvmInternalName): JvmInternalName = if (isCloned(name)) cloneName(name) else name

    /** [descriptor] with every class built so far replaced by its clone. */
    fun retarget(descriptor: Descriptor): Descriptor {
        val renamed = built.keys.fold(descriptor.toString()) { acc, clone ->
            val original = clone.toString().removeSuffix(CLONE_SUFFIX)
            acc.replace("L$original;", "L$clone;")
        }
        return renamed.toDescriptor()
    }

    /** Whether [name], a class of the input, holds or instantiates something only a real call site can resolve. */
    fun needsClone(name: JvmInternalName): Boolean = needsClone(name, mutableSetOf())

    private fun needsClone(name: JvmInternalName, visiting: MutableSet<JvmInternalName>): Boolean {
        val facts = factsOf(name) ?: return false
        if (facts.markers > 0 || facts.reificationCalls > 0) return true
        if (!visiting.add(name)) return false
        return facts.instantiated.any { needsClone(it, visiting) }
    }

    /**
     * Builds the clone of [name] and of every class it instantiates that needs one; false when one cannot be built.
     * [singleton] says [name] is a singleton lambda the host reads through its `INSTANCE` field.
     */
    fun clone(name: JvmInternalName, singleton: Boolean = false): Boolean {
        if (isCloned(name)) return true
        val closure = linkedSetOf<JvmInternalName>().also { collectClosure(name, it) }
        val renaming = Renaming(closure)
        for (member in closure) {
            val reason = refusalFor(member, singleton && member == name)
            if (reason != null) {
                reject(reason)
                return false
            }
        }
        if (singleton) singletons += name
        for (member in closure) {
            if (isCloned(member)) continue
            val bytes = transform(member, renaming) ?: return false
            built[cloneName(member)] = bytes
        }
        return true
    }

    private fun reject(reason: String) {
        if (rejected == null) rejected = reason
    }

    private fun collectClosure(name: JvmInternalName, into: MutableSet<JvmInternalName>) {
        if (!into.add(name)) return
        for (nested in factsOf(name)?.instantiated.orEmpty()) {
            if (needsClone(nested)) collectClosure(nested, into)
        }
    }

    private fun refusalFor(name: JvmInternalName, singleton: Boolean): String? {
        val facts = factsOf(name) ?: return "the class $name is not part of the input"
        return coroutineRefusal(name, facts) ?: when {
            facts.signature != null && hasGenericSuperclass(
                facts.signature,
            ) -> {
                "$name has a generic superclass in a type variable, which is read back reflectively"
            }

            facts.initializerReifies && !singleton -> {
                "$name is a singleton lambda, whose one shared instance cannot carry a tag"
            }

            else -> {
                null
            }
        }
    }

    private fun coroutineRefusal(name: JvmInternalName, facts: ClassFacts): String? = when {
        !facts.superName.startsWith(JvmTypes.COROUTINES_INTERNAL_PREFIX) -> {
            null
        }

        facts.superName != JvmTypes.SUSPEND_LAMBDA && facts.superName != JvmTypes.CONTINUATION_IMPL -> {
            "$name extends ${facts.superName}, a coroutine state machine the clone does not rebuild"
        }

        facts.constructors != 1 -> {
            "$name is a ${coroutineKind(facts)} with ${facts.constructors} constructors, and the clone extends exactly one"
        }

        facts.superName == JvmTypes.SUSPEND_LAMBDA && facts.createInstantiated?.let { it != setOf(name) } == true -> {
            "$name is a suspend lambda whose create does not instantiate only the class itself"
        }

        else -> {
            null
        }
    }

    private fun coroutineKind(facts: ClassFacts): String =
        if (facts.superName == JvmTypes.SUSPEND_LAMBDA) "suspend lambda" else "suspend continuation"

    private fun hasGenericSuperclass(signature: String): Boolean {
        val visitor = SuperclassTypeVariables()
        SignatureReader(signature).accept(visitor)
        return visitor.found
    }

    private class SuperclassTypeVariables : SignatureVisitor(Opcodes.ASM9) {
        var found = false
        private var inSuperclass = false

        override fun visitSuperclass(): SignatureVisitor {
            inSuperclass = true
            return this
        }

        override fun visitInterface(): SignatureVisitor {
            inSuperclass = false
            return this
        }

        override fun visitTypeVariable(name: String) {
            if (inSuperclass) found = true
        }
    }

    private class ClassFacts(
        val superName: JvmInternalName,
        val signature: String?,
        val markers: Int,
        val typeOfMarkers: Int,
        val reificationCalls: Int,
        val instantiated: Set<JvmInternalName>,
        val initializerReifies: Boolean,
        val constructors: Int,
        val createInstantiated: Set<JvmInternalName>?,
    )

    private fun factsOf(name: JvmInternalName): ClassFacts? = factsByName.getOrPut(name) {
        inputBytes(name)?.let(::scan)
    }

    private fun scan(bytes: ByteArray): ClassFacts {
        var foundSuperName = JvmTypes.OBJECT
        var foundSignature: String? = null
        var markers = 0
        var typeOfMarkers = 0
        var reificationCalls = 0
        var initializerReifies = false
        var constructors = 0
        var createInstantiated: MutableSet<JvmInternalName>? = null
        val instantiated = linkedSetOf<JvmInternalName>()
        var siblingPrefix = ""

        fun siblings(descriptor: Descriptor) = CLASS_IN_DESCRIPTOR
            .findAll(descriptor)
            .map { it.groupValues[1] }
            .filter { it.startsWith(siblingPrefix) }
            .map { JvmInternalName(it) }
        ClassReader(bytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visit(
                    version: ClassFileVersion,
                    access: AccessFlag,
                    name: JvmInternalName,
                    signature: String?,
                    superName: JvmInternalName?,
                    interfaces: List<JvmInternalName>,
                ) {
                    foundSuperName = superName ?: JvmTypes.OBJECT
                    foundSignature = signature
                    siblingPrefix = name.toString().substringBefore('$') + "$"
                }

                override fun visitField(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    instantiated += siblings(descriptor)
                    return null
                }

                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor {
                    val inInitializer = name == JvmNames.CLINIT
                    if (name == CONSTRUCTOR_NAME) constructors++
                    val createdHere = if (name == CREATE) {
                        createInstantiated ?: linkedSetOf<JvmInternalName>().also { createInstantiated = it }
                    } else {
                        null
                    }
                    instantiated += siblings(descriptor)
                    return object : MethodVisitor(APIVersion.ASM9) {
                        private var lastInt: Int? = null
                        private var markerKind: Int? = null

                        override fun visitInsn(opcode: Opcode) {
                            lastInt = (opcode.underlying - Opcode.ICONST_0.underlying).takeIf { it in 0..5 }
                        }

                        override fun visitIntInsn(opcode: Opcode, operand: Int) {
                            lastInt = operand.takeIf { opcode == Opcode.BIPUSH }
                        }

                        override fun visitLdcInsn(value: Any?) {
                            markerKind = lastInt.takeIf { value is String }
                            lastInt = null
                        }

                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            if (owner != JvmTypes.INTRINSICS) return
                            if (name == MARKER) {
                                markers++
                                if (markerKind == TYPE_OF_KIND) typeOfMarkers++
                            }
                            if (name == NEED_CLASS_REIFICATION) {
                                reificationCalls++
                                if (inInitializer) initializerReifies = true
                            }
                        }

                        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
                            if (opcode == Opcode.NEW) {
                                instantiated += typeName
                                if (typeName.startsWith(siblingPrefix)) createdHere?.add(typeName)
                            }
                        }
                    }
                }
            },
            ParsingOptions.SKIP_DEBUG or ParsingOptions.SKIP_FRAMES,
        )
        return ClassFacts(
            foundSuperName,
            foundSignature,
            markers,
            typeOfMarkers,
            reificationCalls,
            instantiated,
            initializerReifies,
            constructors,
            createInstantiated,
        )
    }

    private fun transform(name: JvmInternalName, renaming: Renaming): ByteArray? {
        val bytes = inputBytes(name) ?: return null
        val writer = ClassWriter(
            ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS,
            commonSuperClass = { _, _ -> JvmTypes.OBJECT },
        )
        ClassReader(bytes).accept(
            CloneVisitor(writer, name, renaming),
            ParsingOptions.SKIP_DEBUG or ParsingOptions.SKIP_FRAMES,
        )
        return if (rejected == null) writer.toByteArray() else null
    }

    /** Renames every class of the clone set, in internal names and descriptors alike. */
    private inner class Renaming(private val members: Set<JvmInternalName>) {
        operator fun contains(name: JvmInternalName): Boolean = name in members

        fun internal(name: JvmInternalName): JvmInternalName = when {
            name.startsWith("[") -> JvmInternalName(descriptor(name.toString().toDescriptor()).toString())
            name in members -> cloneName(name)
            else -> name
        }

        fun descriptor(descriptor: Descriptor): Descriptor = members
            .fold(descriptor.toString()) { acc, member ->
                acc.replace("L$member;", "L${cloneName(member)};")
            }.toDescriptor()

        fun signature(signature: String): String = members.fold(signature) { acc, member ->
            acc.replace("L$member;", "L${cloneName(member)};").replace("L$member<", "L${cloneName(member)}<")
        }
    }

    private inner class CloneVisitor(
        writer: ClassWriter,
        private val self: JvmInternalName,
        private val renaming: Renaming,
    ) : ClassVisitor(APIVersion.ASM9, writer) {
        private var superName: JvmInternalName = JvmTypes.OBJECT
        private var interfaces: List<JvmInternalName> = emptyList()
        private val cloneSelf = cloneName(self)
        private val isSingleton = self in singletons

        override fun visit(
            version: ClassFileVersion,
            access: AccessFlag,
            name: JvmInternalName,
            signature: String?,
            superName: JvmInternalName?,
            interfaces: List<JvmInternalName>,
        ) {
            this.superName = superName ?: JvmTypes.OBJECT
            this.interfaces = interfaces
            super.visit(
                version,
                (access or AccessFlag.PUBLIC) and (AccessFlag.PRIVATE or AccessFlag.PROTECTED).inv(),
                cloneSelf,
                signature?.let(renaming::signature),
                superName,
                interfaces,
            )
        }

        override fun visitOuterClass(
            owner: NonEmptyString,
            name: NonEmptyString?,
            descriptor: Descriptor?
        ) {}

        override fun visitInnerClass(
            name: NonEmptyString,
            outerName: NonEmptyString?,
            innerName: NonEmptyString?,
            access: Int,
        ) {}

        override fun visitNestHost(nestHost: NonEmptyString) {}

        override fun visitNestMember(nestMember: NonEmptyString) {}

        override fun visitAnnotation(descriptor: Descriptor, visible: Boolean): AnnotationVisitor? =
            if (descriptor == JvmTypes.KOTLIN_METADATA_DESCRIPTOR) null else super.visitAnnotation(descriptor, visible)

        override fun visitField(
            access: AccessFlag,
            name: NonEmptyString,
            descriptor: Descriptor,
            signature: String?,
            value: Any?,
        ): FieldVisitor? = if (isSingleton && access.isStatic && name == JvmNames.INSTANCE) {
            null
        } else {
            super.visitField(access, name, renaming.descriptor(descriptor), signature, value)
        }

        override fun visitMethod(
            access: AccessFlag,
            name: NonEmptyString,
            descriptor: Descriptor,
            signature: String?,
            exceptions: List<NonEmptyString>,
        ): MethodVisitor? {
            if (isSingleton && name == JvmNames.CLINIT) return null
            val isConstructor = name == CONSTRUCTOR_NAME
            val target = renaming.descriptor(descriptor).let {
                if (isConstructor) withExtraParameters(it, self) else it
            }
            val methodAccess = if (isConstructor && isSingleton) {
                (access and AccessFlag.PRIVATE.inv()) or AccessFlag.PUBLIC
            } else {
                access
            }
            val out = super.visitMethod(methodAccess, name, target, signature, exceptions) ?: return null
            return CloneMethodVisitor(
                out,
                CloneMethod(
                    self = self,
                    cloneSelf = cloneSelf,
                    superName = superName,
                    interfaces = interfaces,
                    isStatic = access.isStatic,
                    isConstructor = isConstructor,
                    parameterSlots = Type.getArgumentTypes(descriptor).sumOf { it.size } + 1,
                    renaming = renaming,
                ),
            )
        }

        override fun visitEnd() {
            if (carriesKTypes(self)) {
                for (i in kTypeIndices) {
                    super
                        .visitField(
                            AccessFlag.PRIVATE or AccessFlag.FINAL,
                            kTypeField(i),
                            JvmTypes.KTYPE_DESCRIPTOR,
                            null,
                            null,
                        )?.visitEnd()
                }
            }
            for (i in reified.indices) {
                super
                    .visitField(
                        AccessFlag.PRIVATE or AccessFlag.FINAL,
                        rawField(i),
                        JvmTypes.CLASS_DESCRIPTOR,
                        null,
                        null,
                    )?.visitEnd()
                super
                    .visitField(
                        AccessFlag.PRIVATE or AccessFlag.FINAL,
                        boxedField(i),
                        JvmTypes.CLASS_DESCRIPTOR,
                        null,
                        null,
                    )?.visitEnd()
            }
            super.visitEnd()
        }
    }

    private class CloneMethod(
        val self: JvmInternalName,
        val cloneSelf: JvmInternalName,
        val superName: JvmInternalName,
        val interfaces: List<JvmInternalName>,
        val isStatic: Boolean,
        val isConstructor: Boolean,
        val parameterSlots: Int,
        val renaming: Renaming,
    )

    private fun rawField(parameter: Int): NonEmptyString = NES("kettle\$raw\$$parameter")

    private fun boxedField(parameter: Int): NonEmptyString = NES("kettle\$boxed\$$parameter")

    private fun kTypeField(parameter: Int): NonEmptyString = NES("kettle\$ktype\$$parameter")

    /**
     * Copies one method of a clone: renames the cloned classes, swaps the reified markers for reads of the
     * tag fields, drops `needClassReification`, passes the tag classes on to the constructors of nested
     * clones, and makes a constructor take and store them. Every instruction goes through [beforeInstruction]
     * first, so the `iconst kind; ldc name` pair that opens a marker is held back until it is known to be one.
     */
    private inner class CloneMethodVisitor(private val out: MethodVisitor, private val method: CloneMethod,) :
        MethodVisitor(APIVersion.ASM9, out) {
        private var heldKind: Pair<Int, () -> Unit>? = null
        private var heldName: Pair<String, () -> Unit>? = null
        private var pendingKind: Int? = null
        private var enumArrayOpen = false
        private var pendingParameter = 0
        private var pendingNullable = false
        private var pendingArrayRank = 0
        private var openNews = 0
        private val renaming = method.renaming
        private val extraCount = extraSlots(method.self)
        private val carriesKTypes = carriesKTypes(method.self)

        private fun reject(reason: String) = this@AnonymousClassCloner.reject("in ${method.self}: $reason")

        private fun flushHeld() {
            heldKind?.second?.invoke()
            heldName?.second?.invoke()
            heldKind = null
            heldName = null
        }

        private fun beforeInstruction() {
            flushHeld()
            if (pendingKind != null) {
                reject("a reified marker is not directly followed by its operation")
                pendingKind = null
            }
        }

        private fun slot(index: Int): Int =
            if (method.isConstructor && index >= method.parameterSlots) index + extraCount else index

        private fun rawSlot(parameter: Int) = method.parameterSlots + parameter

        private fun boxedSlot(parameter: Int) = method.parameterSlots + reified.size + parameter

        private fun kTypeSlot(parameter: Int) =
            method.parameterSlots + 2 * reified.size + kTypeIndices.indexOf(parameter)

        private fun loadField(field: NonEmptyString) {
            out.visitVarInsn(Opcode.ALOAD, 0)
            out.visitFieldInsn(Opcode.GETFIELD, method.cloneSelf, field, JvmTypes.CLASS_DESCRIPTOR)
        }

        private fun loadRaw(parameter: Int) = if (method.isConstructor) {
            out.visitVarInsn(
                Opcode.ALOAD,
                rawSlot(parameter),
            )
        } else {
            loadField(rawField(parameter))
        }

        private fun loadBoxed(parameter: Int) = if (method.isConstructor) {
            out.visitVarInsn(Opcode.ALOAD, boxedSlot(parameter))
        } else {
            loadField(boxedField(parameter))
        }

        private fun loadKType(parameter: Int) = if (method.isConstructor) {
            out.visitVarInsn(Opcode.ALOAD, kTypeSlot(parameter))
        } else {
            out.visitVarInsn(Opcode.ALOAD, 0)
            out.visitFieldInsn(Opcode.GETFIELD, method.cloneSelf, kTypeField(parameter), JvmTypes.KTYPE_DESCRIPTOR)
        }

        /** The extras of the clone of [target], read from this method's own extras. */
        private fun pushTagClasses(target: JvmInternalName) {
            for (i in reified.indices) loadRaw(i)
            for (i in reified.indices) loadBoxed(i)
            if (carriesKTypes(target)) for (i in kTypeIndices) loadKType(i)
        }

        private fun pushConstructorTagClasses(target: JvmInternalName) {
            for (i in reified.indices) out.visitVarInsn(Opcode.ALOAD, rawSlot(i))
            for (i in reified.indices) out.visitVarInsn(Opcode.ALOAD, boxedSlot(i))
            if (carriesKTypes(target)) for (i in kTypeIndices) out.visitVarInsn(Opcode.ALOAD, kTypeSlot(i))
        }

        private fun storeTagClasses() {
            for (i in reified.indices) {
                out.visitVarInsn(Opcode.ALOAD, 0)
                out.visitVarInsn(Opcode.ALOAD, rawSlot(i))
                out.visitFieldInsn(Opcode.PUTFIELD, method.cloneSelf, rawField(i), JvmTypes.CLASS_DESCRIPTOR)
                out.visitVarInsn(Opcode.ALOAD, 0)
                out.visitVarInsn(Opcode.ALOAD, boxedSlot(i))
                out.visitFieldInsn(Opcode.PUTFIELD, method.cloneSelf, boxedField(i), JvmTypes.CLASS_DESCRIPTOR)
            }
            if (!carriesKTypes) return
            for (i in kTypeIndices) {
                out.visitVarInsn(Opcode.ALOAD, 0)
                out.visitVarInsn(Opcode.ALOAD, kTypeSlot(i))
                out.visitFieldInsn(Opcode.PUTFIELD, method.cloneSelf, kTypeField(i), JvmTypes.KTYPE_DESCRIPTOR)
            }
        }

        private fun mayReach(owner: JvmInternalName): Boolean =
            owner in renaming || access.isTrusted(owner) || access.isPublicClass(owner)

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            beforeInstruction()
            out.visitVarInsn(opcode, slot(varIndex))
        }

        override fun visitIincInsn(varIndex: Int, increment: Int) {
            beforeInstruction()
            out.visitIincInsn(slot(varIndex), increment)
        }

        override fun visitInsn(opcode: Opcode) {
            if (pendingKind == TYPE_OF_KIND && opcode == Opcode.ACONST_NULL) {
                pendingKind = null
                val parameter = pendingParameter
                out.typeOfValue(pendingNullable) { loadKType(parameter) }
                return
            }
            if (pendingKind == ENUM_KIND && opcode == Opcode.ACONST_NULL) {
                pendingKind = null
                loadBoxed(pendingParameter)
                return
            }
            if (pendingKind == ENUM_KIND && opcode == Opcode.ICONST_0 && !enumArrayOpen) {
                enumArrayOpen = true
                return
            }
            val value = opcode.underlying - Opcode.ICONST_0.underlying
            if (value in 0..5) {
                beforeInstruction()
                heldKind = value to { out.visitInsn(opcode) }
            } else {
                beforeInstruction()
                out.visitInsn(opcode)
            }
        }

        override fun visitIntInsn(opcode: Opcode, operand: Int) {
            beforeInstruction()
            if (opcode == Opcode.BIPUSH) {
                heldKind = operand to { out.visitIntInsn(opcode, operand) }
            } else {
                out.visitIntInsn(opcode, operand)
            }
        }

        override fun visitLdcInsn(value: Any?) {
            val kind = pendingKind
            if (kind == CLASS_LITERAL_KIND && value is AsmType && value.sort == AsmType.OBJECT) {
                pendingKind = null
                if (pendingArrayRank > 0) {
                    out.arrayClass(pendingArrayRank) { loadBoxed(pendingParameter) }
                } else {
                    loadBoxed(pendingParameter)
                }
                return
            }
            if (value is String && heldKind != null && heldName == null) {
                heldName = value to { out.visitLdcInsn(value) }
                return
            }
            beforeInstruction()
            val renamed = (value as? AsmType)
                ?.takeIf { it.sort == AsmType.OBJECT }
                ?.let { AsmType.getObjectType(renaming.internal(JvmInternalName(it.internalName)).toString()) }
            out.visitLdcInsn(renamed ?: value)
        }

        private fun rejectUnreachableElement(bound: JvmInternalName) {
            if (bound != JvmTypes.OBJECT && !mayReach(bound)) {
                reject("a bound $bound, which is neither a platform or stdlib class nor a public class")
            }
        }

        private fun pendingArrayMarker(): Boolean =
            pendingKind == NEW_ARRAY_KIND || (pendingKind == ENUM_KIND && enumArrayOpen)

        private fun replaceArrayPlaceholder(typeName: JvmInternalName) {
            val enumConstants = pendingKind == ENUM_KIND
            pendingKind = null
            enumArrayOpen = false
            rejectUnreachableElement(typeName)
            if (enumConstants) {
                out.enumConstants(typeName) { loadBoxed(pendingParameter) }
            } else {
                out.newArray(typeName) { loadBoxed(pendingParameter) }
            }
        }

        private fun replaceCast(kind: Int?, bound: JvmInternalName) {
            pendingKind = null
            rejectUnreachableElement(bound)
            val boxed: MethodVisitor.() -> Unit = { loadBoxed(pendingParameter) }
            if (kind == SAFE_AS_KIND) out.safeCast(bound, boxed) else out.cast(bound, boxed)
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
            val kind = pendingKind
            when {
                kind == IS_KIND && opcode == Opcode.INSTANCEOF -> {
                    pendingKind = null
                    out.isCheck(pendingNullable) { loadBoxed(pendingParameter) }
                }

                (kind == AS_KIND || kind == SAFE_AS_KIND) && opcode == Opcode.CHECKCAST -> {
                    replaceCast(kind, typeName)
                }

                opcode == Opcode.ANEWARRAY && pendingArrayMarker() ->
                    replaceArrayPlaceholder(typeName)

                else -> {
                    beforeInstruction()
                    if (!mayReach(typeName)) {
                        reject(
                            "a type instruction on $typeName, which is neither a platform or stdlib class nor a public class",
                        )
                    }
                    if (opcode == Opcode.NEW) openNews++
                    if (opcode == Opcode.NEW && typeName in renaming && method.isStatic) {
                        reject("an instantiation of the cloned class $typeName from a static method")
                    }
                    out.visitTypeInsn(opcode, renaming.internal(typeName))
                }
            }
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            beforeInstruction()
            if (owner !in renaming && !access.isTrusted(owner) &&
                !access.isPublicMember(owner, name, descriptor, isField = true)
            ) {
                reject("reads or writes non-public field $owner.$name:$descriptor")
            }
            out.visitFieldInsn(opcode, renaming.internal(owner), name, renaming.descriptor(descriptor))
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            if (owner == JvmTypes.INTRINSICS && name == MARKER) {
                openMarker()
                return
            }
            beforeInstruction()
            if (owner == JvmTypes.INTRINSICS && name == NEED_CLASS_REIFICATION &&
                descriptor == JvmNames.NO_ARG_VOID_DESCRIPTOR
            ) {
                return
            }
            when {
                opcode == Opcode.INVOKESPECIAL && name == CONSTRUCTOR_NAME -> {
                    constructorCall(owner, descriptor, isInterface)
                }

                else -> {
                    checkMemberAccess(opcode, owner, name, descriptor)
                    out.visitMethodInsn(
                        opcode,
                        renaming.internal(owner),
                        name,
                        renaming.descriptor(descriptor),
                        isInterface,
                    )
                }
            }
        }

        private fun checkMemberAccess(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor
        ) {
            val inherited = owner == method.superName || owner in method.interfaces
            val reachable = owner in renaming || access.isTrusted(owner) ||
                (opcode == Opcode.INVOKESPECIAL && inherited && access.isPublicClass(owner)) ||
                access.isPublicMember(owner, name, descriptor, isField = false)
            if (!reachable) reject("calls non-public target $owner.$name$descriptor")
        }

        private fun constructorCall(
            owner: JvmInternalName,
            descriptor: Descriptor,
            isInterface: Boolean
        ) {
            val renamedDescriptor = renaming.descriptor(descriptor)
            if (openNews > 0) {
                openNews--
                if (owner in renaming) {
                    pushTagClasses(owner)
                    out.visitMethodInsn(
                        Opcode.INVOKESPECIAL,
                        cloneName(owner),
                        CONSTRUCTOR_NAME,
                        withExtraParameters(renamedDescriptor, owner),
                        isInterface,
                    )
                } else {
                    checkConstructorTarget(owner)
                    out.visitMethodInsn(Opcode.INVOKESPECIAL, owner, CONSTRUCTOR_NAME, renamedDescriptor, isInterface)
                }
                return
            }
            if (!method.isConstructor) {
                reject("invokespecial $owner.<init>$descriptor outside a constructor")
                return
            }
            if (owner == method.self) {
                pushConstructorTagClasses(owner)
                out.visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    method.cloneSelf,
                    CONSTRUCTOR_NAME,
                    withExtraParameters(renamedDescriptor, owner),
                    isInterface,
                )
            } else {
                checkConstructorTarget(owner)
                out.visitMethodInsn(Opcode.INVOKESPECIAL, owner, CONSTRUCTOR_NAME, renamedDescriptor, isInterface)
                storeTagClasses()
            }
        }

        private fun checkConstructorTarget(owner: JvmInternalName) {
            if (!access.isTrusted(owner) && !access.isPublicClass(owner)) {
                reject("invokespecial $owner.<init>")
            }
        }

        /** Consumes the held `iconst kind; ldc "T"` and arms the operation that must follow. */
        private fun openMarker() {
            val kind = heldKind?.first
            val name = heldName?.first
            if (kind == null || name == null || pendingKind != null) {
                beforeInstruction()
                reject("a reified marker call is not preceded by its constant operands")
                return
            }
            heldKind = null
            heldName = null
            val parameter = ReifiedMarkerOps.indexOfMarkerParameter(reified, name, kind)
            when {
                method.isStatic -> {
                    reject("a reified marker in a static method")
                }

                kind !in ReifiedMarkerOps.CLASS_VARIANT_KINDS -> {
                    reject("marker kind $kind for '$name' is not one a ClassTag or KType can stand in for")
                }

                parameter < 0 -> {
                    reject("the marker names '$name', which has no ClassTag or KType parameter ($reified)")
                }

                kind == TYPE_OF_KIND && parameter !in kTypeIndices -> {
                    reject("the typeOf marker for '$name' needs a KType parameter, but its evidence is a ClassTag")
                }

                else -> {
                    pendingKind = kind
                    pendingParameter = parameter
                    pendingNullable = (kind == TYPE_OF_KIND || kind == IS_KIND) && name.endsWith("?")
                    pendingArrayRank = ReifiedMarkerOps.arrayRank(name, kind)
                    if (kind == TYPE_OF_KIND) typeOfReached += parameter
                }
            }
        }

        override fun visitJumpInsn(opcode: Opcode, label: Label) {
            beforeInstruction()
            out.visitJumpInsn(opcode, label)
        }

        override fun visitLabel(label: Label) {
            beforeInstruction()
            out.visitLabel(label)
        }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: Type
        ) {
            if (!mayReach(type.internalName)) {
                reject(
                    "a try/catch handler type ${type.internalName}, which is neither a platform or stdlib class nor a public class",
                )
            }
            out.visitTryCatchBlock(start, end, handler, type)
        }

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) {
            beforeInstruction()
            val concat = bootstrapMethodHandle?.owner == JvmTypes.STRING_CONCAT_FACTORY.toString() &&
                bootstrapMethodArguments.all { it is String || it is Int }
            if (concat) {
                out.visitInvokeDynamicInsn(
                    name,
                    renaming.descriptor(descriptor),
                    bootstrapMethodHandle,
                    *bootstrapMethodArguments,
                )
            } else {
                reject("invokedynamic $name$descriptor")
            }
        }

        override fun visitMultiANewArrayInsn(descriptor: Descriptor, numDimensions: Int) {
            beforeInstruction()
            out.visitMultiANewArrayInsn(renaming.descriptor(descriptor), numDimensions)
        }

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label
        ) {
            beforeInstruction()
            out.visitTableSwitchInsn(min, max, dflt, *labels)
        }

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray?,
            labels: Array<Label>?
        ) {
            beforeInstruction()
            out.visitLookupSwitchInsn(dflt, keys, labels)
        }

        override fun visitMaxs(maxStack: Int, maxLocals: Int) {
            beforeInstruction()
            out.visitMaxs(maxStack, maxLocals)
        }

        override fun visitEnd() {
            beforeInstruction()
            out.visitEnd()
        }
    }

    private companion object {
        const val CLONE_SUFFIX = "\$ct"
        val CREATE = NES("create")
        val CLASS_IN_DESCRIPTOR = Regex("L([^;]+);")
    }
}
