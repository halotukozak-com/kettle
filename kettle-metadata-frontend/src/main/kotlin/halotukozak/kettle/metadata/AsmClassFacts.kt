package halotukozak.kettle.metadata

import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.toNonEmptyOrNull
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.signature.SignatureReader
import org.objectweb.asm.signature.SignatureVisitor
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode
import kotlin.metadata.jvm.KotlinClassMetadata

/**
 * The one place this module reads a JVM-level fact that `@Metadata` genuinely does not carry: `SourceFile`,
 * `InnerClasses` nesting/static-ness, `PermittedSubclasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE` screening. Erased
 * descriptors / `@JvmName` / mangled names are not here — they are free off the metadata signature objects;
 * see `JvmSignatureFacts.kt`. [permittedSubclassesOf] feeds `KClassDecl.permittedSubclasses`, cross-checked
 * against `@Metadata`'s own sealed-subclass list by the mapper.
 */
internal object AsmClassFacts {
    /** [outerInternalName] the enclosing class's own JVM internal name; [innerSimpleName] the nested
     * class's simple name (`null` for a local/anonymous entry); [isStatic] whether the nesting is static. */
    internal data class Nesting(
        val outerInternalName: JvmInternalName,
        val innerSimpleName: String?,
        val isStatic: Boolean,
    )

    /** The `InnerClasses` entry whose `.name` is this class's own internal name — `null` for a top-level
     * class (no matching entry) or a local/anonymous class (a matching entry with a `null` `.outerName`,
     * which this front-end does not model as nesting). */
    internal fun nestingOf(node: ClassNode): Nesting? = nullable {
        val entry = node.innerClasses?.firstOrNull { it.name == node.name }.nn()
        val outerName = entry.outerName.nn()
        Nesting(JvmInternalName(outerName), entry.innerName, entry.isStatic)
    }

    /**
     * The `name + descriptor` of every method carrying `@Deprecated(level = HIDDEN)`. `@Metadata` still lists such a
     * function among the declared ones. `ACC_SYNTHETIC` alone is not the signal: kotlinc marks the compiled form of
     * a public inline reified function that way too.
     */
    internal fun hiddenMethodsOf(node: ClassNode): Set<String> = node.methods
        .filter { method -> method.visibleAnnotations.orEmpty().any { it.isHiddenDeprecation() } }
        .mapTo(mutableSetOf()) { it.name + it.desc }

    private fun AnnotationNode.isHiddenDeprecation(): Boolean {
        val levelIndex = values.orEmpty().indexOf(DEPRECATED_LEVEL_ELEMENT)
        val level = values.orEmpty().getOrNull(levelIndex + 1) as? Array<*>
        return desc == Type.getDescriptor(Deprecated::class.java) && levelIndex >= 0 &&
            level?.lastOrNull() == DeprecationLevel.HIDDEN.name
    }

    /** Every nested/inner class's own internal name found in this class's `InnerClasses` table — the fallback
     * `KEnumEntry.hasBodyOverride` reads when `@Metadata` cannot distinguish a bodied enum entry. */
    internal fun innerClassNamesOf(node: ClassNode): List<String> = node.innerClasses.orEmpty().map { it.name }

    /** The `PermittedSubclasses` attribute (JEP 409, Java 17+), or an empty list when absent — never throws.
     * Feeds `KClassDecl.permittedSubclasses`, cross-checked against `@Metadata`'s own sealed-subclass list
     * by the mapper. */
    internal fun permittedSubclassesOf(node: ClassNode): List<String> = node.permittedSubclasses.orEmpty()

    /**
     * Whether the host method [jvmName]`[descriptor]` (or any of its `$default` variants) in the class [bytes]
     * calls `Intrinsics.reifiedOperationMarker`, `null` when the method is not in the class. A method that
     * instantiates one of the class's own nested classes counts too: kotlinc regenerates such a class at each
     * inlining and its original may carry markers of its own. Reads the code that [MetadataReader] skips.
     */
    internal fun hostHoldsReifiedMarker(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        descriptor: Descriptor,
    ): Boolean? {
        val node = ClassNode().also {
            ClassReader(bytes).accept(it, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        }
        val host =
            node.methods.firstOrNull { it.name == jvmName.toString() && it.desc == descriptor.toString() }
                ?: return null
        val variants = node.methods.filter { it.name == "$jvmName\$default" }
        return (listOf(host) + variants).any { it.callsReifiedMarker(JvmInternalName(node.name)) }
    }

    /**
     * Whether every `reifiedOperationMarker` in the host method [jvmName]`[descriptor]` is an is-check, as-cast
     * or class-literal marker (kinds 3, 1, 4), an array creation or an enum lookup (kinds 0, 5) and uses no `invokedynamic` other than string concatenation and a `typeSwitch` over classes, in the
     * host and in every `$default` sibling; `false` when the method is not in the class.
     *
     * A class of the host's own that the host instantiates (a regenerated object or crossinline lambda) must be
     * readable through [classBytes] and clonable with a type argument held in a field: a class whose superclass is
     * generic in a type variable, a singleton lambda and a coroutine state machine that is not a plain suspend
     * lambda are not, and the same checks apply to every class such a class instantiates in turn. A suspend lambda
     * (`SuspendLambda`) is clonable when it has exactly one constructor and, if it has a `create`, that `create`
     * instantiates no class of the host's family but the lambda itself.
     */
    internal fun reifiedMarkersAreSimple(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        descriptor: Descriptor,
        capturableTypeVariables: Set<String> = emptySet(),
        classBytes: (JvmInternalName) -> ByteArray? = { null },
    ): Boolean {
        val node = readNode(bytes)
        val host =
            node.methods.firstOrNull { it.name == jvmName.toString() && it.desc == descriptor.toString() }
                ?: return false
        val methods = listOf(host) + defaultSiblings(node, jvmName, host)
        return methods.all { method ->
            method.instructions.all { insn ->
                insn.isCapturedNew(JvmInternalName(node.name), classBytes, capturableTypeVariables) ||
                    insn.isSimpleForClassVariant(JvmInternalName(node.name), classBytes)
            }
        } && (
            !host.desc.endsWith(SUSPEND_DESCRIPTOR_TAIL) ||
                methods.all { it.suspendCallsOnlyInTailPosition() || it.everySuspensionResultIsUsed() }
        )
    }

    /**
     * What the compiled body of the inline function [jvmName] with [jvmParameterCount] JVM parameters in the class
     * [bytes] says about its reified type parameters: the marker kinds each one is used with, and whether every
     * marker is one a variant can replay. Overloads of that name and arity that hold a marker must agree (those that
     * hold none are other functions), `null` when they do not or when none exists. The body is read without the classes of its own, so one that instantiates a class of the
     * host is not simple.
     */
    internal fun inlineCalleeFacts(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        jvmParameterCount: Int,
    ): InlineCalleeFacts? {
        val node = readNode(bytes)
        val candidates = node.methods.filter {
            it.name == jvmName.toString() && Type.getArgumentTypes(it.desc).size == jvmParameterCount
        }
        val facts = candidates.map { host ->
            val methods = listOf(host) + defaultSiblings(node, jvmName, host)
            val kinds = methods
                .flatMap { it.instructions.filterIsInstance<MethodInsnNode>() }
                .filter { it.isReifiedMarker() }
                .mapNotNull { marker -> marker.markerName()?.removeSuffix("?")?.let { it to marker.markerKind() } }
            InlineCalleeFacts(
                markerKinds = kinds.groupBy({ it.first }, { it.second }).mapValues { (_, k) ->
                    k.filterNotNull().toSet()
                },
                markersAreSimple = reifiedMarkersAreSimple(bytes, jvmName, Descriptor(host.desc)),
            )
        }
        val reified = facts.filter { it.markerKinds.isNotEmpty() }
        return (reified.ifEmpty { facts }).distinct().singleOrNull()
    }

    /**
     * The reified type parameters named by a `typeOf` marker (kind 6) of the host method [jvmName]`[descriptor]`, of
     * its `$default` siblings or of a class of the host's own that they instantiate, transitively and readable through
     * [classBytes], in first-appearance order; the nullable spelling `T?` names `T`. Empty when the method is not in
     * the class.
     */
    internal fun reifiedTypeOfParameters(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        descriptor: Descriptor,
        classBytes: (JvmInternalName) -> ByteArray? = { null },
    ): List<NonEmptyString> {
        val node = readNode(bytes)
        val host =
            node.methods.firstOrNull { it.name == jvmName.toString() && it.desc == descriptor.toString() }
                ?: return emptyList()
        val variants = node.methods.filter { it.name == "$jvmName\$default" }
        val owner = JvmInternalName(node.name)
        val hostMethods = listOf(host) + variants
        val visited = mutableSetOf<JvmInternalName>()
        val nestedNames = hostMethods
            .flatMap { it.instantiatedFamily(owner) }
            .flatMap { nestedTypeOfNames(JvmInternalName(it), owner, classBytes, visited) }
        return (typeOfNames(hostMethods) + nestedNames).distinct()
    }

    /**
     * The superclass of the object expression that captures each reified type parameter of the host method
     * [jvmName]`[descriptor]` (or its `$default` sibling): the host reads the type back from the generic superclass
     * (`object : TypeReference<T>() {}`) of a plain class of its own that it instantiates. Empty unless every
     * parameter in [reified] is captured by such a class, and by classes of one superclass only.
     */
    internal fun reifiedCaptureParameters(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        descriptor: Descriptor,
        reified: List<NonEmptyString>,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): Map<NonEmptyString, NonEmptyString> {
        val node = readNode(bytes)
        val host =
            node.methods.firstOrNull { it.name == jvmName.toString() && it.desc == descriptor.toString() }
                ?: return emptyMap()
        val owner = JvmInternalName(node.name)
        val capturable = reified.mapTo(mutableSetOf()) { it.toString() }
        val superclasses = (listOf(host) + defaultSiblings(node, jvmName, host))
            .flatMap { method -> method.instructions.toList() }
            .filter { it.isCapturedNew(owner, classBytes, capturable) }
            .mapNotNull { classBytes(JvmInternalName((it as TypeInsnNode).desc))?.let(::readNode) }
            .groupBy({ capturedTypeVariable(it) }, { it.superName })
            .mapValues { (_, names) -> names.distinct() }
        val unambiguous = superclasses
            .mapNotNull { (variable, names) ->
                names.singleOrNull()?.let { NES(checkNotNull(variable)) to NES(it) }
            }.toMap()
        return if (unambiguous.keys.map { it.toString() }.toSet() == capturable) unambiguous else emptyMap()
    }

    /**
     * The `$default` methods of [host]: those named `<jvmName>$default` whose parameters are the host's followed by
     * the mask and the marker, with the receiver of an instance host in front. Every overload of a name shares the
     * name, so another arity's bridge, with reified parameters of its own, is not a sibling. When none matches that
     * way (a mask of several ints) every method of the name counts.
     */
    private fun defaultSiblings(
        node: ClassNode,
        jvmName: NonEmptyString,
        host: MethodNode
    ): List<MethodNode> {
        val named = node.methods.filter { it.name == "$jvmName\$default" }
        val hostArguments = Type.getArgumentTypes(host.desc).toList()
        val matching = named.filter { method ->
            val arguments = Type.getArgumentTypes(method.desc).toList().dropLast(2)
            arguments == hostArguments || arguments.drop(1) == hostArguments
        }
        return matching.ifEmpty { named }
    }

    /** A `new` of a class of the host's own that [isCapturedClass] accepts for one of [capturableTypeVariables]. */
    private fun AbstractInsnNode.isCapturedNew(
        owner: JvmInternalName,
        classBytes: (JvmInternalName) -> ByteArray?,
        capturableTypeVariables: Set<String>,
    ): Boolean = this is TypeInsnNode && opcode == Opcodes.NEW && desc.startsWith("$owner\$") &&
        classBytes(JvmInternalName(desc))?.let(::readNode)?.let { node ->
            isCapturedClass(node) && capturedTypeVariable(node) in capturableTypeVariables
        } == true

    /**
     * A class with no fields, no interfaces and one no-argument constructor, whose generic superclass is the
     * superclass with a type variable as its only argument: what kotlinc writes for `object : Super<T>() {}`.
     */
    private fun isCapturedClass(node: ClassNode): Boolean = node.interfaces.isEmpty() && node.fields.isEmpty() &&
        node.methods.all {
            it.name == CONSTRUCTOR_NAME.toString() && it.desc == JvmNames.NO_ARG_VOID_DESCRIPTOR.toString()
        } &&
        node.signature?.let { CAPTURED_SIGNATURE.matchEntire(it)?.groupValues?.get(1) } == node.superName

    /** The type variable the generic superclass of [node] is applied to, or null for a class that is not captured. */
    private fun capturedTypeVariable(node: ClassNode): String? =
        node.signature?.let { CAPTURED_SIGNATURE.matchEntire(it)?.groupValues?.get(2) }

    private fun typeOfNames(methods: List<MethodNode>): List<NonEmptyString> = methods
        .flatMap { method -> method.instructions.filterIsInstance<MethodInsnNode>() }
        .filter { it.isReifiedMarker() && it.markerKind() == TYPE_OF_MARKER_KIND }
        .mapNotNull { it.markerName()?.removeSuffix("?")?.toNonEmptyOrNull() }

    private fun nestedTypeOfNames(
        name: JvmInternalName,
        owner: JvmInternalName,
        classBytes: (JvmInternalName) -> ByteArray?,
        visited: MutableSet<JvmInternalName>,
    ): List<NonEmptyString> {
        if (!visited.add(name)) return emptyList()
        val node = classBytes(name)?.let(::readNode) ?: return emptyList()
        val deeper = node.methods
            .flatMap { it.instantiatedFamily(owner) }
            .flatMap { nestedTypeOfNames(JvmInternalName(it), owner, classBytes, visited) }
        return typeOfNames(node.methods) + deeper
    }

    /**
     * A suspend host is rewritable by replaying it only when it has no state machine: an `inline` suspend function compiles to a
     * plain body that the variant replays with its own `Continuation`. That is sound when every suspension point (a
     * call taking the trailing `Continuation`, or a call kotlinc brackets with the before-suspend inline marker)
     * passes the host's own, never reassigned `Continuation`, returns its result straight away, so a
     * `COROUTINE_SUSPENDED` goes up unchanged and the callee later resumes the caller with the host's own result,
     * and lies outside every `try` range, whose handler a failure delivered on resumption would bypass.
     */
    private fun MethodNode.suspendCallsOnlyInTailPosition(): Boolean {
        val continuationSlot = continuationSlot()
        val suspensionPoints = instructions.filterIsInstance<MethodInsnNode>().filter { it.isSuspensionPoint() }
        if (suspensionPoints.isEmpty()) return true
        val guarded = tryCatchBlocks.map { instructions.indexOf(it.start) until instructions.indexOf(it.end) }
        val continuationReassigned = instructions.any {
            it is VarInsnNode && it.opcode == Opcodes.ASTORE && it.`var` == continuationSlot
        }
        return !continuationReassigned && suspensionPoints.all { call ->
            val index = instructions.indexOf(call)
            (call.returnsResultOrUnit() || call.returnsHeldLocal(continuationSlot)) &&
                call.previousRealInsnSkippingInlineMarkers().let {
                    it is VarInsnNode && it.opcode == Opcodes.ALOAD && it.`var` == continuationSlot
                } &&
                guarded.none { index in it }
        }
    }

    /**
     * A suspend host whose suspension points all have their result used (cast, then stored) or returned straight away,
     * with at least one used: kotlinc
     * compiles it into one linear body that never checks for `COROUTINE_SUSPENDED`, which Kettle turns into a state
     * machine of its own. Each call must be static and take the host's own, never reassigned `Continuation`; how the
     * operand stack looks at a call is left to the rewrite, which refuses what it cannot spill.
     */
    private fun MethodNode.everySuspensionResultIsUsed(): Boolean {
        val continuationSlot = continuationSlot()
        val calls = instructions.filterIsInstance<MethodInsnNode>().filter { it.isSuspensionPoint() }
        val continuationReassigned = instructions.any {
            it is VarInsnNode && it.opcode == Opcodes.ASTORE && it.`var` == continuationSlot
        }
        val beforeMarkers = instructions.count { it.isInlineMarkerCall(BEFORE_SUSPEND_MARKER) }
        val placeholders = calls.any { !it.previousRealInsnSkippingInlineMarkers().isLoadOf(continuationSlot) }
        if (placeholders && beforeMarkers > calls.size) return false
        return calls.any { it.needsStateMachine(continuationSlot) } && !continuationReassigned && calls.all { call ->
            (call.isStaticSuspendCall() || call.isFunctionValueCall()) &&
                call.previousRealInsnSkippingInlineMarkers().loadsContinuation(continuationSlot) &&
                call.resultIsUsedOrReturnedOrDropped(continuationSlot)
        }
    }

    private fun MethodInsnNode.isStaticSuspendCall(): Boolean =
        (opcode == Opcodes.INVOKESTATIC || opcode == Opcodes.INVOKEVIRTUAL) && desc.endsWith(SUSPEND_DESCRIPTOR_TAIL)

    private fun MethodInsnNode.isFunctionValueCall(): Boolean = opcode == Opcodes.INVOKEINTERFACE &&
        !desc.endsWith(SUSPEND_DESCRIPTOR_TAIL) && (followsBeforeSuspendMarker() || followsFakeContinuation())

    /** The call of an inlined suspend lambda is handed `aconst_null` as its continuation, behind the inline-suspend marker. */
    private fun MethodInsnNode.followsFakeContinuation(): Boolean {
        val load = previousRealInsn()
        return load?.opcode == Opcodes.ACONST_NULL && load.previousRealInsn().isInlineMarkerCall(INLINE_SUSPEND_MARKER)
    }

    private fun MethodInsnNode.needsStateMachine(continuationSlot: Int): Boolean {
        val dropped = nextRealInsnSkippingInlineMarkers()?.opcode == Opcodes.POP
        return resultIsUsed() || (dropped && !returnsResultOrUnit() && !returnsHeldLocal(continuationSlot))
    }

    private fun MethodInsnNode.resultIsUsed(): Boolean {
        val result = nextRealInsnSkippingInlineMarkers()
        return result?.opcode == Opcodes.CHECKCAST || result?.opcode == Opcodes.ASTORE || result.isReifiedAsCast()
    }

    private fun MethodInsnNode.resultIsUsedOrReturnedOrDropped(continuationSlot: Int): Boolean {
        val next = nextRealInsnSkippingInlineMarkers()?.opcode
        val placeholder = !previousRealInsnSkippingInlineMarkers().isLoadOf(continuationSlot)
        return resultIsUsed() || returnsResultOrUnit() || next == Opcodes.POP || (placeholder && next == Opcodes.GOTO)
    }

    private fun AbstractInsnNode?.isLoadOf(slot: Int): Boolean =
        this is VarInsnNode && opcode == Opcodes.ALOAD && `var` == slot

    /**
     * Whether the call's result is returned straight away, or popped and replaced by `Unit` right before the return;
     * the variant turns the second shape into the first, so a `COROUTINE_SUSPENDED` from a `Unit` callee goes up too.
     */
    private fun MethodInsnNode.returnsResultOrUnit(): Boolean {
        val next = nextRealInsnSkippingInlineMarkers()
        if (next?.opcode == Opcodes.ARETURN || next.isReifiedAsCastThenReturn()) return true
        if (next?.opcode != Opcodes.POP || !desc.endsWith(SUSPEND_DESCRIPTOR_TAIL)) return false
        val unit = next.nextRealInsn()
        return unit is FieldInsnNode && unit.isUnitInstance() && unit.nextRealInsn()?.opcode == Opcodes.ARETURN
    }

    /**
     * Whether the call's result is dropped and a local that is not the continuation is returned right after:
     * `pop; aload local; areturn`. The local holds a value the host computed before the call, so the variant has the
     * callee resume its caller with that value, and returns it after a direct return.
     */
    private fun MethodInsnNode.returnsHeldLocal(continuationSlot: Int): Boolean {
        val pop = nextRealInsnSkippingInlineMarkers()
        if (pop?.opcode != Opcodes.POP) return false
        val load = pop.nextRealInsn() as? VarInsnNode
        return load != null && load.opcode == Opcodes.ALOAD && load.`var` != continuationSlot &&
            load.nextRealInsnSkippingNops()?.opcode == Opcodes.ARETURN
    }

    /**
     * The `as T` of a reified type parameter, returned straight away: `iconst kind; ldc "T"; reifiedOperationMarker;
     * checkcast; areturn`. The variant casts the value of a direct return itself and has the callee resume its caller
     * through a continuation that casts too.
     */
    private fun AbstractInsnNode?.isReifiedAsCastThenReturn(): Boolean {
        if (this?.isMarkerArgument() != true) return false
        val marker = nextRealInsn()?.nextRealInsn() as? MethodInsnNode ?: return false
        val cast = marker.nextRealInsn()
        return marker.isReifiedMarker() && marker.markerKind() == AS_MARKER_KIND &&
            cast?.opcode == Opcodes.CHECKCAST && cast.nextRealInsnSkippingNops()?.opcode == Opcodes.ARETURN
    }

    /** The `as T` of a reified type parameter applied to the value on the stack: `iconst kind; ldc "T"; reifiedOperationMarker; checkcast`. */
    private fun AbstractInsnNode?.isReifiedAsCast(): Boolean {
        if (this?.isMarkerArgument() != true) return false
        val marker = nextRealInsn()?.nextRealInsn() as? MethodInsnNode ?: return false
        return marker.isReifiedMarker() && marker.markerKind() == AS_MARKER_KIND &&
            marker.nextRealInsn()?.opcode == Opcodes.CHECKCAST
    }

    private fun AbstractInsnNode.nextRealInsnSkippingNops(): AbstractInsnNode? {
        var next = nextRealInsn()
        while (next != null && (next.opcode == Opcodes.NOP || next.isJumpToNextInsn())) next = next.nextRealInsn()
        return next
    }

    private fun FieldInsnNode.isUnitInstance(): Boolean =
        opcode == Opcodes.GETSTATIC && owner == UNIT_OWNER && name == INSTANCE_FIELD &&
            desc == JvmTypes.KOTLIN_UNIT_DESCRIPTOR.toString()

    /** The local slot of the last `Continuation` parameter, which a `$default` sibling follows with its mask. */
    private fun MethodNode.continuationSlot(): Int {
        val arguments = Type.getArgumentTypes(desc)
        val leading = if (access and Opcodes.ACC_STATIC == 0) 1 else 0
        val continuation = arguments.indexOfLast { it.descriptor == CONTINUATION_DESCRIPTOR }
        return leading + arguments.take(continuation).sumOf { it.size }
    }

    private fun MethodInsnNode.isSuspensionPoint(): Boolean =
        desc.endsWith(SUSPEND_DESCRIPTOR_TAIL) || followsBeforeSuspendMarker() ||
            (opcode == Opcodes.INVOKEINTERFACE && followsFakeContinuation())

    /** The call comes right after `InlineMarker.mark(0)`, possibly with other markers, such as the `Unit` result one, between. */
    private fun MethodInsnNode.followsBeforeSuspendMarker(): Boolean {
        var previous = previousRealInsn()
        while (previous.isInlineMarkerCall()) {
            val argument = previous?.previousRealInsn()
            if (argument is InsnNode && argument.opcode == Opcodes.ICONST_0 + BEFORE_SUSPEND_MARKER) return true
            previous = argument?.previousRealInsn()
        }
        return false
    }

    private fun MethodInsnNode.nextRealInsnSkippingInlineMarkers(): AbstractInsnNode? {
        var next = this.next
        while (next != null) {
            when {
                next.opcode < 0 -> next = next.next

                next is MethodInsnNode && next.owner == INLINE_MARKER -> next = next.next

                next.opcode == Opcodes.NOP || next.isJumpToNextInsn() -> next = next.next

                next.isMarkerArgument() ->
                    if (next.next.isInlineMarkerCall()) next = next.next else return next

                else -> return next
            }
        }
        return null
    }

    /**
     * The host's own `Continuation`, or the null placeholder kotlinc passes in the compiled copy of an inline suspend
     * function: `aconst_null`, or a load of a local that was last stored a null constant.
     */
    private fun AbstractInsnNode?.loadsContinuation(continuationSlot: Int): Boolean = when {
        this is VarInsnNode && opcode == Opcodes.ALOAD && `var` == continuationSlot -> true
        this?.opcode == Opcodes.ACONST_NULL -> true
        this is VarInsnNode && opcode == Opcodes.ALOAD -> holdsNullConstant()
        else -> false
    }

    private fun VarInsnNode.holdsNullConstant(): Boolean {
        var previous = this.previous
        while (previous != null) {
            if (previous is VarInsnNode && previous.opcode == Opcodes.ASTORE && previous.`var` == `var`) {
                return previous.previousRealInsn()?.opcode == Opcodes.ACONST_NULL
            }
            previous = previous.previous
        }
        return false
    }

    private fun MethodInsnNode.previousRealInsnSkippingInlineMarkers(): AbstractInsnNode? {
        var previous = previousRealInsn()
        while (previous is MethodInsnNode && previous.owner == INLINE_MARKER) {
            val argument = previous.previousRealInsn()
            previous = if (argument?.isMarkerArgument() == true) argument.previousRealInsn() else return argument
        }
        return previous
    }

    /** The `goto` that older kotlinc lines leave after an inlined call, to the instruction that follows it anyway. */
    private fun AbstractInsnNode.isJumpToNextInsn(): Boolean =
        this is JumpInsnNode && opcode == Opcodes.GOTO && label.nextRealInsn() == nextRealInsn()

    private fun AbstractInsnNode.isMarkerArgument(): Boolean =
        (this is InsnNode && opcode in Opcodes.ICONST_0..Opcodes.ICONST_5) ||
            (this is IntInsnNode && opcode == Opcodes.BIPUSH)

    private fun AbstractInsnNode?.isInlineMarkerCall(kind: Int): Boolean =
        isInlineMarkerCall() && this?.previousRealInsn().let { it is InsnNode && it.opcode == Opcodes.ICONST_0 + kind }

    private fun AbstractInsnNode?.isInlineMarkerCall(): Boolean = this is MethodInsnNode && owner == INLINE_MARKER

    private fun readNode(bytes: ByteArray): ClassNode = ClassNode().also {
        ClassReader(bytes).accept(it, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    /**
     * Whether this instruction can be replayed into a variant, in the host, its `$default` sibling or a class the
     * host instantiates.
     */
    private fun AbstractInsnNode.isSimpleForClassVariant(
        ownerInternalName: JvmInternalName,
        classBytes: (JvmInternalName) -> ByteArray?,
        visiting: MutableSet<JvmInternalName> = mutableSetOf(),
    ): Boolean = when (this) {
        is InvokeDynamicInsnNode -> {
            isReplayable()
        }

        is TypeInsnNode -> {
            opcode != Opcodes.NEW || !desc.startsWith("$ownerInternalName\$") ||
                isCloneableClass(JvmInternalName(desc), ownerInternalName, classBytes, visiting)
        }

        is MethodInsnNode -> {
            !isReifiedMarker() || markerKind() in SIMPLE_MARKER_KINDS
        }

        is FieldInsnNode -> {
            opcode != Opcodes.GETSTATIC || name != INSTANCE_FIELD ||
                !owner.startsWith("$ownerInternalName\$") ||
                isCloneableClass(
                    JvmInternalName(owner),
                    ownerInternalName,
                    classBytes,
                    visiting,
                    singleton = true,
                )
        }

        else -> {
            true
        }
    }

    private fun isCloneableClass(
        name: JvmInternalName,
        ownerInternalName: JvmInternalName,
        classBytes: (JvmInternalName) -> ByteArray?,
        visiting: MutableSet<JvmInternalName>,
        singleton: Boolean = false,
    ): Boolean {
        if (!visiting.add(name)) return true
        val node = classBytes(name)?.let(::readNode) ?: return false
        val initializerNeedsReification = node.methods.any {
            it.name == JvmNames.CLINIT.toString() && it.callsNeedClassReification()
        }
        return isPlainOrSuspendLambda(node, ownerInternalName) &&
            !(node.signature?.let(::hasGenericSuperclass) ?: false) &&
            (singleton || !initializerNeedsReification) &&
            node.methods.all { method ->
                method.instructions.all { insn ->
                    when {
                        insn is TypeInsnNode && insn.opcode == Opcodes.NEW &&
                            insn.desc.startsWith("$ownerInternalName\$") -> {
                            isCloneableClass(JvmInternalName(insn.desc), ownerInternalName, classBytes, visiting)
                        }

                        else -> {
                            insn.isSimpleForClassVariant(ownerInternalName, classBytes, visiting)
                        }
                    }
                }
            }
    }

    private fun isPlainOrSuspendLambda(node: ClassNode, ownerInternalName: JvmInternalName): Boolean = when {
        !node.superName.startsWith(JvmTypes.COROUTINES_INTERNAL_PREFIX) -> {
            true
        }

        node.superName != SUSPEND_LAMBDA && node.superName != CONTINUATION_IMPL -> {
            false
        }

        else -> {
            val creates = node.methods.filter { it.name == "create" }
            val created = creates.flatMap { it.instantiatedFamily(ownerInternalName) }.toSet()
            node.methods.count { it.name == CONSTRUCTOR_NAME.toString() } == 1 &&
                (node.superName == CONTINUATION_IMPL || creates.isEmpty() || created == setOf(node.name))
        }
    }

    private fun MethodNode.instantiatedFamily(ownerInternalName: JvmInternalName): List<String> = instructions
        .filterIsInstance<TypeInsnNode>()
        .filter { it.opcode == Opcodes.NEW && it.desc.startsWith("$ownerInternalName\$") }
        .map { it.desc }

    private fun MethodNode.callsNeedClassReification(): Boolean = instructions.any {
        it is MethodInsnNode && it.owner == INTRINSICS && it.name == NEED_CLASS_REIFICATION
    }

    /** Whether the class signature's superclass mentions a type variable (`TypeReference<T>`), which a clone cannot repair. */
    private fun hasGenericSuperclass(signature: String): Boolean {
        val visitor = object : SignatureVisitor(Opcodes.ASM9) {
            var found = false
            var inSuperclass = false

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
        SignatureReader(signature).accept(visitor)
        return visitor.found
    }

    /**
     * A string concatenation, or the `typeSwitch` over class labels kotlinc emits for a `when` with several `is`
     * branches on a Java 21+ target.
     */
    private fun InvokeDynamicInsnNode.isReplayable(): Boolean = when (bsm.owner) {
        STRING_CONCAT_FACTORY -> bsmArgs.all { it is String || it is Int }
        SWITCH_BOOTSTRAPS -> bsm.name == TYPE_SWITCH && bsmArgs.all { it is Type && it.sort == Type.OBJECT }
        else -> false
    }

    private fun MethodInsnNode.isReifiedMarker(): Boolean = owner == INTRINSICS && name == REIFIED_MARKER

    /** The type parameter name the `ldc` before this marker call carries, `null` if computed. */
    private fun MethodInsnNode.markerName(): String? = (previousRealInsn() as? LdcInsnNode)?.cst as? String

    /** The constant kind pushed by the `iconst`/`bipush` before the `ldc` name of this marker call, `null` if computed. */
    private fun MethodInsnNode.markerKind(): Int? {
        val name = previousRealInsn() as? LdcInsnNode ?: return null
        if (name.cst !is String) return null
        return when (val kind = name.previousRealInsn()) {
            is InsnNode -> (kind.opcode - Opcodes.ICONST_0).takeIf { it in 0..5 }
            is IntInsnNode -> kind.operand.takeIf { kind.opcode == Opcodes.BIPUSH }
            else -> null
        }
    }

    private fun AbstractInsnNode.nextRealInsn(): AbstractInsnNode? {
        var next = this.next
        while (next != null && next.opcode < 0) next = next.next
        return next
    }

    private fun AbstractInsnNode.previousRealInsn(): AbstractInsnNode? {
        var previous = this.previous
        while (previous != null && previous.opcode < 0) previous = previous.previous
        return previous
    }

    private fun MethodNode.callsReifiedMarker(ownerInternalName: JvmInternalName): Boolean = instructions.any { insn ->
        when (insn) {
            is MethodInsnNode -> insn.owner == INTRINSICS && insn.name == REIFIED_MARKER
            is TypeInsnNode -> insn.opcode == Opcodes.NEW && insn.desc.startsWith("$ownerInternalName\$")
            else -> false
        }
    }

    private val INTRINSICS = JvmTypes.INTRINSICS.toString()
    private val STRING_CONCAT_FACTORY = JvmTypes.STRING_CONCAT_FACTORY.toString()
    private val SWITCH_BOOTSTRAPS = JvmTypes.SWITCH_BOOTSTRAPS.toString()
    private const val DEPRECATED_LEVEL_ELEMENT = "level"
    private const val TYPE_SWITCH = "typeSwitch"
    private const val REIFIED_MARKER = "reifiedOperationMarker"
    private val INLINE_MARKER = JvmTypes.INLINE_MARKER.toString()
    private const val BEFORE_SUSPEND_MARKER = 0
    private const val INLINE_SUSPEND_MARKER = 3
    private val CONTINUATION_DESCRIPTOR = JvmTypes.CONTINUATION_DESCRIPTOR.toString()
    private val SUSPEND_DESCRIPTOR_TAIL = JvmTypes.SUSPEND_DESCRIPTOR_TAIL
    private val INSTANCE_FIELD = JvmNames.INSTANCE.toString()
    private const val NEED_CLASS_REIFICATION = "needClassReification"

    private val SUSPEND_LAMBDA = JvmTypes.SUSPEND_LAMBDA.toString()
    private val CONTINUATION_IMPL = JvmTypes.CONTINUATION_IMPL.toString()
    private val UNIT_OWNER = JvmTypes.KOTLIN_UNIT.toString()

    private val CAPTURED_SIGNATURE = Regex("""L([^<;>]+)<T([^;<>]+);>;""")

    /** The `reifiedOperationMarker` kind of `typeOf<T>()`. */
    private const val AS_MARKER_KIND = 1
    private const val TYPE_OF_MARKER_KIND = 6

    /**
     * `reifiedOperationMarker` kinds: 0 array creation, 1 as-cast, 2 safe cast, 3 is-check, 4 class literal,
     * 5 `enumValues`/`enumValueOf`, 6 typeOf.
     */
    private val SIMPLE_MARKER_KINDS = setOf(0, 1, 2, 3, 4, 5, TYPE_OF_MARKER_KIND)
}

/**
 * What the compiled body of an inline function says about its reified type parameters, see
 * [AsmClassFacts.inlineCalleeFacts].
 */
public data class InlineCalleeFacts(
    /** The `reifiedOperationMarker` kinds each type parameter name is used with. */
    public val markerKinds: Map<String, Set<Int>>,
    /** Whether every marker of the body is one a variant can replay. */
    public val markersAreSimple: Boolean,
)

/** Reads [InlineCalleeFacts] of inline functions of other modules off the compile classpath. */
public class InlineCalleeReader(roots: List<java.nio.file.Path>) {
    private val index by lazy { ClasspathIndex.of(roots) }

    /** The facts of the inline function [jvmName] of the class [owner], `null` when they cannot be told. */
    public fun factsOf(
        owner: JvmInternalName,
        jvmName: NonEmptyString,
        jvmParameterCount: Int,
    ): InlineCalleeFacts? {
        val bytes = index.bytesOf(owner) ?: return null
        return AsmClassFacts.inlineCalleeFacts(bytes, jvmName, jvmParameterCount)
            ?: multifilePartsOf(bytes).firstNotNullOfOrNull { part ->
                index.bytesOf(part)?.let { AsmClassFacts.inlineCalleeFacts(it, jvmName, jvmParameterCount) }
            }
    }

    /** The part classes a multi-file facade delegates to; older compilers name the facade as a function's owner. */
    private fun multifilePartsOf(facade: ByteArray): List<JvmInternalName> =
        (MetadataReader.read(facade).metadata as? KotlinClassMetadata.MultiFileClassFacade)
            ?.partClassNames
            .orEmpty()
            .map(::JvmInternalName)
}
