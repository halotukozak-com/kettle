package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FrameType
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.Spill
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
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
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.castSuspendResult
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.classOfType
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.enumConstants
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.holdResult
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.isCheck
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.newArray
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.returnReplaced
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.safeCast
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.typeOfValue
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.wrapContinuation
import halotukozak.kettle.emitter.reified.ReifiedMarkerOps.wrapReplacing
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.Type as AsmType

/**
 * Rewrites the compiled fallback body of a Kotlin `inline fun <reified T>` into the body of a method that
 * takes one extra trailing `scala.reflect.ClassTag` (or `kotlin.reflect.KType`) parameter per reified type parameter,
 * which is what a Scala `def f[T: ClassTag](...)` compiles to.
 *
 * kotlinc leaves `Intrinsics.reifiedOperationMarker(kind, "T")` in the fallback body, followed by a
 * placeholder operation on `java.lang.Object`; at a real call site the inliner swaps the placeholder for the
 * concrete type. For a bounded parameter (`<reified T : Comparable<T>>`) the placeholder is the bound
 * class instead of `Object`. A Scala caller cannot inline, so the placeholder is swapped here for the tag's
 * class. The prologue turns each tag into two `Class` locals: the raw `runtimeClass`, which is the primitive class for
 * `ClassTag.Int` (so `T::class.java` stays `int.class`, as in Kotlin), and a boxed one for `isInstance` and
 * `cast`, which fail on a primitive class for every boxed value:
 *
 * ```
 * kind 3 (is)         instanceof Object   ->  aload boxed; swap; invokevirtual Class.isInstance
 * kind 1 (as)         checkcast Object    ->  aload boxed; swap; invokevirtual Class.cast
 * kind 4 (class lit)  ldc Object.class    ->  aload raw
 * ```
 *
 * A bounded placeholder is swapped the same way. After the replaced `Class.cast` a `checkcast` to the bound
 * is re-emitted, so later bytecode keeps its static type.
 *
 * A reified parameter in `kTypeParameters` takes a `kotlin.reflect.KType` in the place of its `ClassTag`. The
 * prologue keeps the `KType` in a local of its own and derives the raw class from it the way `T::class.java` is
 * derived from a `KClass` (`((KClass) type.getClassifier())` and `getJavaClass`), so is-checks, casts and class
 * literals of that parameter work as with a tag. A `typeOf` marker (kind 6) is followed by an `aconst_null`
 * placeholder, which becomes a load of that `KType`; the nullable spelling `"T?"` marks it nullable.
 * ```
 * kind 6 (typeOf)     aconst_null         ->  aload kType   (nullable: Reflection.nullableTypeOf(class, arguments))
 * ```
 * A `typeOf` marker for a parameter whose evidence is a `ClassTag` is refused.
 *
 * Delegation to another reified function needs nothing extra: kotlinc has already inlined the callee into
 * the host and relabelled its markers with the host's own parameter names.
 *
 * The result is an instruction list to be replayed into an INSTANCE method of a facade whose descriptor is
 * the host's descriptor followed by one `ClassTag` per entry of `reifiedParameterNames`: a static host
 * has every local slot shifted by one for the facade's `this`, while a final instance host (a companion member)
 * keeps its `this` in slot 0, which the prologue overwrites with the real host instance. The host's own locals (everything above its
 * parameters) shift again past the tag parameters and the boxed-class locals the prologue adds. The raw
 * class overwrites its tag's slot. The trailing return is stripped, like
 * [InlineBodyTransplantRuntimeBacking.capture], so the caller emits its own correctly-typed one.
 *
 * The `<name>$default` bridge kotlinc emits for a function with default parameters holds the inlined body behind
 * the default-value code and ends in `(int mask, Object marker)`. For it the tags go between the real parameters
 * and the mask, so the variant is `(args..., ClassTag..., int, Object)`.
 *
 * A host that holds no marker is never rewritten, because replaying it would call a method that still
 * throws. The one exception is a `@JvmMultifileClass` facade stub (loads, one static call into a
 * `<host>__*` part class of the input, return): it is resolved one hop to the part method that holds the
 * markers, which is then rewritten.
 *
 * Calls to classes outside the input are accepted when [externalClassBytes] shows a public class declaring
 * the public member; it never makes a host or a multifile part resolvable. A string-concat `invokedynamic`
 * and a `typeSwitch` over trusted or public classes (kotlinc's `when` with several `is` branches on a Java 21+
 * target) are replayed as is, with the table and lookup switches that follow them.
 *
 * A try/catch block is replayed with its labels, so the exception table stays valid; a handler type must be a
 * platform, stdlib or public class. A reified marker inside a handler is an ordinary is-check on the caught value.
 *
 * A class of the input that the host instantiates and that kotlinc left marker-bearing (an `object : Matcher<T>`,
 * a crossinline lambda) is cloned by [AnonymousClassCloner] and instantiated through its clone with the tag
 * classes as extra constructor arguments; the clones are returned in [Result.Ok.extraClasses].
 * The `needClassReification` calls kotlinc emits before such an instantiation are dropped.
 *
 * A suspend host with a suspending call that has no tail to hand the continuation over at (its result is used,
 * or dropped before more code runs) gets, when [SuspendVariant] says where the variant lives, a state machine of its
 * own, built by [ReifiedSuspendContinuation]: the arguments, the locals set on every path so far and the operand
 * stack under the call are spilled into a generated continuation before each call, a `COROUTINE_SUSPENDED` goes up,
 * and the resumption re-enters the variant, restores the state and carries on after the call. The resume label sits
 * where the call was, so inside a try range when the call is, and a failure delivered on resumption reaches the
 * handler. Static suspend calls and calls of suspending function values qualify, in branches, loops, after a `try`
 * and in a handler, mixed with tail calls; every stack entry must have a known, nameable type. The host may be a
 * member of an instance: a variant that is a method of that instance keeps it in the continuation, and a variant of a
 * facade fetches it again on a resumption.
 *
 * Anything outside the proven shapes (other marker kinds, unknown parameter names,
 * any other `invokedynamic`, calls into non-public members) is refused with a reason instead of rewritten.
 */
internal object ReifiedClassVariantRewriter {
    sealed interface Result {
        data class Ok(
            val ops: List<(MethodVisitor) -> Unit>,
            val extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
            val kTypeParameters: List<NonEmptyString> = emptyList(),
        ) : Result

        data class Skip(val reason: String) : Result
    }

    /** The facade method a variant is written into, which a generated continuation calls back on a resumption. */
    data class SuspendVariant(
        val facade: JvmInternalName,
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val storesReceiver: Boolean = false,
    )

    private val CLASS_TAG = JvmInternalName("scala/reflect/ClassTag")
    private val CAPTURED_TYPES = JvmInternalName("halotukozak/kettle/runtime/reflect/CapturedTypes")
    private val IS_MARKED_NULLABLE = NES("isMarkedNullable")
    private const val DEFAULT_SUFFIX = "\$default"
    private const val DEFAULT_TAIL_SLOTS = 2
    private const val BEFORE_SUSPEND_MARKER = 0
    private const val INLINE_SUSPEND_MARKER = 3
    private const val HEX_RADIX = 16
    private const val UNSUPPORTED_CONSUMED_CALL =
        "the result of a suspend call is used, but the call is not a plain call"
    private const val CONTINUATION_CLASS_INFIX = "\$kettleResume\$"

    fun rewrite(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: Descriptor,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        kTypeParameters: Set<NonEmptyString> = emptySet(),
        hostInstance: ((MethodVisitor) -> Unit)? = null,
        prologueOnly: Boolean = false,
        suspendVariant: SuspendVariant? = null,
    ): Result = rewrite(
        hostBytes,
        hostName,
        hostDescriptor,
        reifiedParameterNames,
        hostClassBytes,
        externalClassBytes,
        kTypeParameters,
        hostInstance,
        followStub = !prologueOnly,
        prologueOnly = prologueOnly,
        suspendVariant = suspendVariant,
    )

    private fun rewrite(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: Descriptor,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        kTypeParameters: Set<NonEmptyString>,
        hostInstance: ((MethodVisitor) -> Unit)?,
        followStub: Boolean,
        prologueOnly: Boolean = false,
        suspendVariant: SuspendVariant? = null,
    ): Result {
        var captured: Capture? = null
        val hostParameterTypes = Type.getArgumentTypes(hostDescriptor)
        val hostParameterSlots = hostParameterTypes.sumOf { it.size }
        val isDefaultBridge = hostName.endsWith(DEFAULT_SUFFIX) && hostParameterTypes.size >= 2 &&
            hostParameterTypes[hostParameterTypes.size - 2] == Type.INT &&
            hostParameterTypes.last().descriptor == JvmTypes.OBJECT_DESCRIPTOR
        val continuationIndex = hostParameterTypes.indexOfLast { it.descriptor == JvmTypes.CONTINUATION_DESCRIPTOR }
        val continuationLocal =
            if (continuationIndex < 0) null else hostParameterTypes.take(continuationIndex).sumOf { it.size }
        val tagSlot = if (isDefaultBridge) hostParameterSlots - DEFAULT_TAIL_SLOTS else hostParameterSlots
        ClassReader(hostBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name != hostName || descriptor != hostDescriptor) return null
                    val capture = Capture(
                        reifiedParameterNames,
                        kTypeParameters,
                        hostParameterSlots,
                        tagSlot,
                        continuationLocal,
                        hostClassBytes,
                        externalClassBytes,
                        isStatic = access.isStatic,
                        hostInstance = hostInstance,
                        hostOwner = ClassReader(hostBytes).className,
                        prologueOnly = prologueOnly,
                        suspendVariant = suspendVariant,
                    )
                    captured = capture
                    return capture
                }
            },
        )
        val capture = captured ?: return Result.Skip(
            "kettle: the host declares no method $hostName$hostDescriptor to rewrite into a ClassTag-taking variant; skipped",
        )
        if (capture.reifiedConstructCount == 0) {
            val part = if (followStub) capture.partTarget(ClassReader(hostBytes).className, hostClassBytes) else null
            return part?.let { (bytes, target) ->
                rewrite(
                    bytes,
                    target.name,
                    target.descriptor,
                    reifiedParameterNames,
                    hostClassBytes,
                    externalClassBytes,
                    kTypeParameters,
                    hostInstance,
                    followStub = false,
                    suspendVariant = suspendVariant,
                )
            } ?: markerFreeReplay(capture, hostClassBytes, externalClassBytes) ?: Result.Skip(
                "kettle: cannot rewrite reified $hostName$hostDescriptor -- ${capture.rejected ?: "the host holds no reified marker, so replaying it would call an unrewritten method"}; skipped",
            )
        }
        capture.unreplayable?.let {
            return Result.Skip("kettle: cannot rewrite reified $hostName$hostDescriptor -- $it; skipped")
        }
        return Result.Ok(
            capture.dispatchOps + capture.prologue() + capture.finishedOps(),
            capture.clones + capture.generatedClasses,
            capture.kTypeParametersReached,
        )
    }

    /**
     * A host that holds no marker and instantiates nothing to clone never uses its type parameter reifiedly, as in an
     * overload that takes the value itself (`spyk(objToCopy: T)`) while only its `$default` sibling asks for `T::class`.
     * Replaying the body unchanged is then correct, unless it calls a static method that holds a marker of its own,
     * which would be left unrewritten. A target whose class cannot be read belongs to another module, where a reified function
     * is inlined and never called.
     */
    private fun markerFreeReplay(
        capture: Capture,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
    ): Result.Ok? {
        val callsMarkerHolder = capture.staticCallTargets.any { target ->
            (hostClassBytes(target.owner) ?: externalClassBytes(target.owner))?.let { methodHoldsMarker(it, target) } ==
                true
        }
        return if (capture.rejected == null && !callsMarkerHolder) {
            Result.Ok(
                capture.dispatchOps + capture.prologue() + capture.finishedOps(),
                capture.clones + capture.generatedClasses,
                capture.kTypeParametersReached,
            )
        } else {
            null
        }
    }

    private fun methodHoldsMarker(classBytes: ByteArray, target: MethodRef): Boolean {
        var holds = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name != target.name || descriptor != target.descriptor) return null
                    return object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            if (owner == JvmTypes.INTRINSICS && name == MARKER) holds = true
                        }
                    }
                }
            },
        )
        return holds
    }

    /**
     * A suspending call of the host. When the host drops its result and returns a local it held before the call, [local]
     * is that local's slot, and the call hands the continuation the value to resume with.
     */
    private class SuspendingCall {
        var local: Int? = null
    }

    private enum class HeldValue { NONE, POPPED, LOADED }

    /**
     * The suspending call of a host that may be a state machine: the ops index of the load of the host's own
     * `Continuation` that is its last argument and of the call, how many slots the callee's arguments take, and the
     * operand stack depth the instructions before it left.
     */
    private class StatefulCall(
        val continuationLoadIndex: Int,
        val callIndex: Int,
        val argumentSlots: Int,
        val stack: List<StackValue>,
        val continuationDirectlyBefore: Boolean,
        val locals: Map<Int, PrefixLocal>,
        val refusal: String?,
    ) {
        private val heldCount: Int? = run {
            var remaining = argumentSlots
            var index = stack.size
            while (remaining > 0 && index > 0) remaining -= stack[--index].slots
            index.takeIf { remaining == 0 }
        }

        /** Whether the call's arguments are whole stack entries. */
        val aligned: Boolean get() = heldCount != null

        /** The entries under the call's arguments and its continuation, which a resumption has to rebuild. */
        val held: List<StackValue> get() = stack.take(heldCount ?: 0)

        /** The call's arguments, without the continuation that follows them. */
        val arguments: List<StackValue> get() = stack.drop(heldCount ?: 0).dropLast(1)
    }

    /** A stack entry parked in the local [slot] while the entries above it are spilled. */
    private class ParkedValue(val kind: SpillKind, val slot: Int)

    /** What a suspension point keeps: its locals and the held stack entries, and where the stack is parked meanwhile. */
    private class PointSites(
        val locals: List<SpillSite>,
        val held: List<SpillSite>,
        val parked: List<ParkedValue>,
    )

    /** The op at [index] casts to a reified type what a suspend call returned, through the boxed class in the slot [cls]. */
    private class SuspendCast(
        val index: Int,
        val bound: JvmInternalName,
        val cls: Int
    )

    /** A local the generated continuation keeps across the suspension, with its slot in the variant. */
    private class SpillSite(
        val spill: Spill?,
        val variantSlot: Int,
        val narrowTo: JvmInternalName?
    )

    /**
     * Reads the first instruction that follows a suspending call, past its after-suspend marker: [consumed] is
     * whether the callee's result is used (cast, stored, passed on) rather than returned or dropped, which are the
     * tail shapes a state machine must not be built for. The `as T` of a reified type is one op, told by [cast].
     */
    private class ResultUseProbe : MethodVisitor(APIVersion.ASM9) {
        var decided = false
            private set
        var consumed = false
            private set
        private var afterMarkerConstant = false
        private var castSeen = false

        private fun decide(isConsumed: Boolean) {
            if (!decided) {
                decided = true
                consumed = isConsumed
            }
        }

        fun cast() {
            if (decided) return
            if (afterMarkerConstant) decide(true) else castSeen = true
        }

        override fun visitInsn(opcode: Opcode) {
            if (decided) return
            when {
                opcode == Opcode.NOP -> Unit
                castSeen -> decide(opcode != Opcode.ARETURN)
                afterMarkerConstant -> decide(true)
                opcode == Opcode.ICONST_1 -> afterMarkerConstant = true
                else -> decide(opcode != Opcode.ARETURN)
            }
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            if (decided) return
            if (afterMarkerConstant && owner == JvmTypes.INLINE_MARKER) afterMarkerConstant = false else decide(true)
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) = decide(true)

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) = decide(true)

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor
        ) = decide(true)

        override fun visitLdcInsn(value: Any?) = decide(true)

        override fun visitIntInsn(opcode: Opcode, operand: Int) = decide(true)

        override fun visitJumpInsn(opcode: Opcode, label: Label) = decide(opcode != Opcode.GOTO)
    }

    /** Where the replay of `new X; dup; invokespecial X.<init>()V` of a captured class has got to. */
    private enum class CapturedNew { NONE, AWAIT_DUP, AWAIT_INIT }

    private data class MethodRef(
        val owner: JvmInternalName,
        val name: NonEmptyString,
        val descriptor: Descriptor
    )

    private class Capture(
        private val reified: List<NonEmptyString>,
        kTypeParameters: Set<NonEmptyString>,
        private val hostParameterSlots: Int,
        private val tagSlot: Int,
        private val continuationLocal: Int?,
        private val hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        private val isStatic: Boolean,
        private val hostInstance: ((MethodVisitor) -> Unit)?,
        private val hostOwner: JvmInternalName,
        private val prologueOnly: Boolean = false,
        private val suspendVariant: SuspendVariant? = null,
    ) : MethodVisitor(APIVersion.ASM9) {
        private val access = ClassAccess { hostClassBytes(it) ?: externalClassBytes(it) }
        private val cloner = AnonymousClassCloner(reified, kTypeParameters, hostClassBytes, access)
        private val ops = mutableListOf<(MethodVisitor) -> Unit>()

        var rejected: String? = if (isStatic || hostInstance != null) null else "the host method is not static"
            private set

        private var lastConst: Pair<Int, Int>? = null

        /** The ops index of the last `aconst_null`, which an is-check of the `null` literal tests. */
        private var nullConstantIndex = -1
        private val nullHoldingLocals = mutableSetOf<Int>()
        private val placeholderLoads = mutableSetOf<Int>()
        private var lastLdc: Triple<String, Int, Int>? = null
        private var pendingKind: Int? = null
        private var enumArrayOpen = false
        private var pendingParameter = 0
        private var pendingNullable = false
        private var pendingArrayRank = 0
        private var lastReturnIndex = -1

        /** Set once a prologue-only replay has seen the constructor call that ends it; later instructions are dropped. */
        private var prologueEnd = -1

        private val sealed: Boolean get() = prologueEnd >= 0

        /** Why the replay cannot be used: a rejected instruction, or a prologue that never built its object. */
        val unreplayable: String?
            get() = rejected ?: "it builds no object from its reified markers".takeIf { prologueOnly && !sealed }
                ?: conflictingContinuationWrap

        /** Why the host's continuation cannot be replaced by the wrapper that hands back the value the host holds. */
        private val conflictingContinuationWrap: String?
            get() = when {
                !replacesResult -> null

                castingParameter != null -> "a suspend call result is cast in a host that returns another value"

                suspendingCalls.any { it.local == null } ->
                    "a suspending call whose result is returned shares the host with one that is not"

                else -> null
            }

        /** The ops index of the last suspend call, of a `pop` of its result, and of a `Unit` pushed after that pop. */
        private var suspendCallIndex = -1
        private var poppedSuspendResultIndex = -1
        private var unitAfterPopIndex = -1

        /** The `pop` and `Unit` of an inlined body that drops the `Unit` of the one before and builds its own. */
        private var trailingPopIndex = -1
        private var trailingUnitIndex = -1

        /** The `nop` and `goto` ops that kotlinc leaves between inlined bodies. */
        private val transparentIndices = mutableSetOf<Int>()

        /** The reified parameter the result of a suspend call is cast to, once the host does so. */
        private var castingParameter: Int? = null

        /** The ops index of the last `InlineMarker.mark(0)`, which the call of a suspending function value follows. */
        private var beforeSuspendMarkerIndex = -1
        private val suspendingCalls = mutableListOf<SuspendingCall>()
        private val suspendCasts = mutableListOf<SuspendCast>()
        private var lastSuspendCallIsFunctionValue = false

        /** Where a `pop` of a suspend call result has got to on the way to `aload local; areturn`, and the slot loaded. */
        private var heldValue = HeldValue.NONE
        private var replacementSlot = 0
        private var replacesResult = false

        /** The state machine call whose result the host replaces with a value it held. */
        private var replacedCall: StatefulCall? = null

        private val leading = if (isStatic) 0 else 1
        private val tailSlots = hostParameterSlots - tagSlot
        private val prefix = SuspensionPrefix(parameterLocals())
        private val statefulCalls = mutableListOf<StatefulCall>()

        /** The ops indices of suspension points that are not state machine calls. */
        private val otherSuspensions = mutableListOf<Int>()

        /** The ops of `InlineMarker.mark(n)` calls: the constant pushed for each and the call. */
        private val markerOps = mutableSetOf<Int>()
        private val markerKinds = mutableMapOf<Int, Int>()
        private var fakeContinuationBeforeCall = false
        private var suspensionCount = 0
        private var continuationLoads = 0
        private var continuationReassigned = false
        private var lastContinuationLoadIndex = -1
        private var maxLocals = 0

        /** The operations that dispatch on the generated continuation before the body, when the host is a state machine. */
        var dispatchOps: List<(MethodVisitor) -> Unit> = emptyList()
            private set

        var generatedClasses: Map<JvmInternalName, ByteArray> = emptyMap()
            private set

        private var instructionCount = 0
        private var loadCount = 0
        private val staticCalls = mutableListOf<MethodRef>()

        val staticCallTargets: List<MethodRef> get() = staticCalls

        private var markerCount = 0
        private var clonedCount = 0

        /** Whether each reified parameter's evidence is a `KType` (otherwise a `ClassTag`). */
        private val hasKType: List<Boolean> = reified.map { it in kTypeParameters }

        /** The own local of each `KType` parameter, in the order of the `KType` parameters. */
        private val kTypeRank: List<Int> = hasKType.runningFold(0) { rank, kType -> if (kType) rank + 1 else rank }

        /** The classes whose `new` was replaced by an instantiation of a copy with the captured type, by superclass. */
        private val capturedSuperclasses = mutableMapOf<JvmInternalName, JvmInternalName>()

        /** The superclass of the object that stands for each reified parameter, by parameter index. */
        private val capturedParameterSuperclasses = mutableMapOf<Int, JvmInternalName>()
        private var capturedState = CapturedNew.NONE
        private var capturedClass: JvmInternalName? = null

        private val typeOfReached = mutableSetOf<Int>()

        /** The reified parameters named by a `typeOf` marker of the host, in declaration order. */
        val typeOfParameters: List<NonEmptyString>
            get() = reified.filterIndexed { i, _ -> i in typeOfReached || i in cloner.typeOfParameterIndices }

        /** [typeOfParameters] and the parameter whose `KType` a `new` of a captured class reads. */
        val kTypeParametersReached: List<NonEmptyString>
            get() = reified.filterIndexed { i, name ->
                name in typeOfParameters || i in capturedParameterSuperclasses
            }

        val reifiedConstructCount: Int get() = markerCount + clonedCount

        val clones: Map<JvmInternalName, ByteArray> get() = cloner.clones
        private val labelIndices = mutableSetOf<Int>()
        private val tryCatchOps = mutableListOf<(MethodVisitor) -> Unit>()

        /**
         * Exception-table entries followed by the instructions to replay, without the trailing return. The
         * end-of-scope labels after the return are dropped unless an exception-table entry refers to one.
         */
        fun finishedOps(): List<(MethodVisitor) -> Unit> {
            if (prologueOnly) return ops.subList(0, prologueEnd)
            val onlyLabelsAfterReturn = (lastReturnIndex + 1 until ops.size).all { it in labelIndices }
            val body = when {
                lastReturnIndex < 0 || !onlyLabelsAfterReturn -> ops
                tryCatchOps.isNotEmpty() -> ops.filterIndexed { index, _ -> index != lastReturnIndex }
                else -> ops.subList(0, lastReturnIndex)
            }
            return tryCatchOps + body
        }

        /**
         * The part method a `@JvmMultifileClass` facade stub forwards to, with its class bytes, or null when
         * the body is anything but parameter loads, one static call into a `<hostOwner>__*` class of the
         * input, and a return.
         */
        fun partTarget(
            hostOwner: JvmInternalName,
            hostClassBytes: (JvmInternalName) -> ByteArray?,
        ): Pair<ByteArray, MethodRef>? {
            val target = staticCalls.singleOrNull() ?: return null
            val forwardsOnly = lastReturnIndex >= 0 && instructionCount == loadCount + 2
            if (!forwardsOnly || !target.owner.startsWith("${hostOwner}__")) return null
            return hostClassBytes(target.owner)?.let { it to target }
        }

        /**
         * Only a class nested in the host's own class is regenerated at each inlining, so only such a class is cloned.
         * Any other class the host instantiates is used as it is, even when it holds a marker of its own somewhere.
         */
        private fun needsClone(name: JvmInternalName): Boolean =
            name.startsWith("$hostOwner\$") && cloner.needsClone(name)

        private fun reject(reason: String) {
            if (rejected == null) rejected = reason
        }

        /**
         * The variant's slot for the host's local [index]. A static host has no `this`, so every local moves up by
         * one for the facade's own. An instance host has one: its local 0 stays slot 0 (the prologue overwrites it
         * with the real host instance), and every other local is numbered as if the host were static.
         */
        private fun slot(index: Int): Int = when {
            !isStatic && index == 0 -> 0
            else -> staticSlot(if (isStatic) index else index - 1)
        }

        /** The first variant slot above every local of the host. */
        private val freeSlot: Int get() = staticSlot(maxLocals - leading)

        private fun staticSlot(index: Int): Int = when {
            index < tagSlot -> index + 1
            index < hostParameterSlots -> index + 1 + reified.size
            else -> index + 1 + 2 * reified.size + kTypeRank.last()
        }

        private fun rawClassSlot(parameterIndex: Int): Int = tagSlot + 1 + parameterIndex

        private fun boxedClassSlot(parameterIndex: Int): Int = hostParameterSlots + 1 + reified.size + parameterIndex

        private fun kTypeSlot(parameterIndex: Int): Int =
            hostParameterSlots + 1 + 2 * reified.size + kTypeRank[parameterIndex]

        /**
         * Per evidence parameter, `raw = tag.runtimeClass()` or, for a `KType`, `kType = <parameter>; raw =
         * ((KClass) kType.getClassifier()).getJavaClass()` (which is what `KClassOf` is); then
         * `boxed = MethodType.methodType(raw).wrap().returnType()`.
         */
        fun prologue(): List<(MethodVisitor) -> Unit> =
            listOfNotNull(hostInstanceOp()) + evidenceOps() + listOfNotNull(continuationWrapOp())

        /** The host's `Continuation` becomes one that casts the value a suspension resumes with. */
        private fun continuationWrapOp(): ((MethodVisitor) -> Unit)? {
            val local = continuationLocal ?: return null
            val continuation = slot(local + if (isStatic) 0 else 1)
            val parameter = castingParameter
            return when {
                parameter != null -> { visitor ->
                    visitor.visitVarInsn(Opcode.ALOAD, continuation)
                    visitor.wrapContinuation { visitVarInsn(Opcode.ALOAD, boxedClassSlot(parameter)) }
                    visitor.visitVarInsn(Opcode.ASTORE, continuation)
                }

                replacesResult -> { visitor ->
                    visitor.visitVarInsn(Opcode.ALOAD, continuation)
                    visitor.wrapReplacing()
                    visitor.visitVarInsn(Opcode.ASTORE, continuation)
                }

                else -> null
            }
        }

        private fun evidenceOps(): List<(MethodVisitor) -> Unit> = reified.indices.map { i ->
            val raw = rawClassSlot(i)
            val boxed = boxedClassSlot(i)
            val op: (MethodVisitor) -> Unit = { visitor ->
                visitor.visitVarInsn(Opcode.ALOAD, raw)
                // A captured parameter's evidence is the object itself, which also carries `T`'s class.
                if (i in capturedParameterSuperclasses) {
                    visitor.visitInsn(Opcode.DUP)
                    visitor.visitVarInsn(Opcode.ASTORE, kTypeSlot(i))
                    visitor.visitMethodInsn(
                        Opcode.INVOKESTATIC,
                        CAPTURED_TYPES,
                        NES("rawClass"),
                        Descriptor("(Ljava/lang/Object;)Ljava/lang/Class;"),
                        false,
                    )
                } else if (hasKType[i]) {
                    visitor.visitInsn(Opcode.DUP)
                    visitor.visitVarInsn(Opcode.ASTORE, kTypeSlot(i))
                    visitor.classOfType()
                } else {
                    visitor.visitMethodInsn(
                        Opcode.INVOKEINTERFACE,
                        CLASS_TAG,
                        NES("runtimeClass"),
                        JvmNames.NO_ARG_CLASS_DESCRIPTOR,
                        true,
                    )
                }
                visitor.visitInsn(Opcode.DUP)
                visitor.visitVarInsn(Opcode.ASTORE, raw)
                visitor.visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmTypes.METHOD_TYPE,
                    NES("methodType"),
                    Descriptor("(Ljava/lang/Class;)Ljava/lang/invoke/MethodType;"),
                    false,
                )
                visitor.visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmTypes.METHOD_TYPE,
                    NES("wrap"),
                    Descriptor("()Ljava/lang/invoke/MethodType;"),
                    false,
                )
                visitor.visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmTypes.METHOD_TYPE,
                    NES("returnType"),
                    JvmNames.NO_ARG_CLASS_DESCRIPTOR,
                    false,
                )
                visitor.visitVarInsn(Opcode.ASTORE, boxed)
            }
            op
        }

        /** For an instance host: `this` of the variant becomes the real host instance, which the body then uses. */
        private fun hostInstanceOp(): ((MethodVisitor) -> Unit)? = if (isStatic) {
            null
        } else {
            { visitor ->
                hostInstance?.invoke(visitor)
                visitor.visitVarInsn(Opcode.ASTORE, 0)
            }
        }

        private fun add(op: (MethodVisitor) -> Unit) {
            if (pendingKind != null) {
                reject(
                    if (pendingKind == TYPE_OF_KIND) {
                        "a typeOf marker is not directly followed by its placeholder"
                    } else {
                        "a reified marker is not directly followed by its operation"
                    },
                )
                pendingKind = null
            }
            if (sealed) return
            ops += op
            heldValue = HeldValue.NONE
            instructionCount++
            lastConst = null
            lastLdc = null
        }

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            val shifted = slot(varIndex)
            prefix.localInstruction(opcode, varIndex)
            if (continuationLocal != null && varIndex == continuationLocal + leading) trackContinuationUse(opcode)
            if (opcode.underlying in Opcode.ILOAD.underlying..Opcode.ALOAD.underlying) loadCount++
            val followsPoppedResult = heldValue == HeldValue.POPPED && opcode == Opcode.ALOAD
            val storesNull = opcode == Opcode.ASTORE && nullConstantIndex == ops.lastIndex
            val loadsNull = opcode == Opcode.ALOAD && varIndex in nullHoldingLocals
            add { it.visitVarInsn(opcode, shifted) }
            if (opcode == Opcode.ASTORE) {
                if (storesNull) nullHoldingLocals += varIndex else nullHoldingLocals -= varIndex
            }
            if (loadsNull) placeholderLoads += ops.lastIndex
            if (followsPoppedResult) {
                heldValue = HeldValue.LOADED
                replacementSlot = shifted
            }
        }

        private fun trackContinuationUse(opcode: Opcode) {
            if (opcode == Opcode.ALOAD) {
                continuationLoads++
                lastContinuationLoadIndex = ops.size
            } else {
                continuationReassigned = true
            }
        }

        override fun visitIincInsn(varIndex: Int, increment: Int) {
            val shifted = slot(varIndex)
            add { it.visitIincInsn(shifted, increment) }
        }

        override fun visitInsn(opcode: Opcode) {
            prefix.instruction(opcode)
            when {
                capturedState == CapturedNew.AWAIT_DUP -> expectDupAfterCapturedNew(opcode)
                pendingKind == TYPE_OF_KIND && opcode == Opcode.ACONST_NULL -> replaceTypeOfPlaceholder()
                pendingKind == ENUM_KIND && opcode == Opcode.ACONST_NULL -> replaceEnumClassPlaceholder()
                pendingKind == ENUM_KIND && opcode == Opcode.ICONST_0 && !enumArrayOpen -> enumArrayOpen = true
                isPopOfDroppedResult(opcode) -> keepDroppedResultPop(opcode)
                isReturnOfReplacedResult(opcode) -> returnReplacedResult(opcode)
                isReturnOfDroppedUnit(opcode) -> returnCalleeResult(opcode)
                opcode.underlying in Opcode.IRETURN.underlying..Opcode.RETURN.underlying -> addReturn(opcode)
                else -> keepingHeldValue(opcode == Opcode.NOP) { addPlainInsn(opcode) }
            }
        }

        private fun expectDupAfterCapturedNew(opcode: Opcode) {
            if (opcode == Opcode.DUP) {
                capturedState = CapturedNew.AWAIT_INIT
            } else {
                reject("the new of the captured class $capturedClass is not followed by dup and its constructor")
                capturedState = CapturedNew.NONE
            }
        }

        private fun replaceEnumClassPlaceholder() {
            pendingKind = null
            val cls = boxedClassSlot(pendingParameter)
            ops += { it.visitVarInsn(Opcode.ALOAD, cls) }
        }

        private fun replaceTypeOfPlaceholder() {
            pendingKind = null
            val i = pendingParameter
            val nullable = pendingNullable
            prefix.retypeTop(JvmTypes.KTYPE)
            ops += { it.typeOfValue(nullable) { visitVarInsn(Opcode.ALOAD, kTypeSlot(i)) } }
        }

        private fun isPopOfSuspendCall(opcode: Opcode): Boolean =
            opcode == Opcode.POP && suspendCallIndex == ops.lastIndex && suspendCallIndex >= 0

        private fun isPopOfDroppedResult(opcode: Opcode): Boolean =
            isPopOfSuspendCall(opcode) || isTrailingPopOfUnit(opcode)

        private fun keepDroppedResultPop(opcode: Opcode) {
            val ofSuspendCall = isPopOfSuspendCall(opcode)
            add { it.visitInsn(opcode) }
            if (ofSuspendCall) {
                poppedSuspendResultIndex = ops.lastIndex
                heldValue = HeldValue.POPPED
            } else {
                trailingPopIndex = ops.lastIndex
            }
        }

        private fun isReturnOfReplacedResult(opcode: Opcode): Boolean =
            opcode == Opcode.ARETURN && heldValue == HeldValue.LOADED && lastSuspendCallIsFunctionValue &&
                suspendingCalls.isNotEmpty()

        /** Runs [block], which adds a `nop` or `goto` that kotlinc leaves between inlined bodies and that changes nothing. */
        private fun keepingHeldValue(keep: Boolean = true, block: () -> Unit) {
            val held = heldValue
            block()
            if (keep) heldValue = held
        }

        /**
         * The host drops the callee's result and returns a local it held before the call, which is right only when the
         * callee does not suspend. The variant asks the callee to resume its caller with that local, and returns it
         * after a direct return.
         */
        private fun returnReplacedResult(opcode: Opcode) {
            val shifted = labelIndices.filter { it > poppedSuspendResultIndex }
            labelIndices.removeAll(shifted.toSet())
            labelIndices += shifted.map { it - 1 }
            ops.removeAt(poppedSuspendResultIndex)
            suspendingCalls.last().local = replacementSlot
            replacedCall = statefulCalls.lastOrNull()
            replacesResult = true
            poppedSuspendResultIndex = -1
            add { it.returnReplaced() }
            addReturn(opcode)
        }

        private fun isReturnOfDroppedUnit(opcode: Opcode): Boolean {
            val lastUnit = if (trailingUnitIndex >= 0) trailingUnitIndex else unitAfterPopIndex
            return opcode == Opcode.ARETURN && lastUnit >= 0 && (lastUnit + 1..ops.lastIndex).all { it in labelIndices }
        }

        private fun noteUnitAfterDroppedResult() {
            val pop = ops.lastIndex - 1
            if (pop >= 0 && pop == poppedSuspendResultIndex) unitAfterPopIndex = ops.lastIndex
            if (pop >= 0 && pop == trailingPopIndex) trailingUnitIndex = ops.lastIndex
        }

        private fun isTrailingPopOfUnit(opcode: Opcode): Boolean = opcode == Opcode.POP && unitAfterPopIndex >= 0 &&
            trailingPopIndex < 0 &&
            (unitAfterPopIndex + 1..ops.lastIndex).all { it in labelIndices || it in transparentIndices }

        private fun removeOp(index: Int) {
            val shiftedLabels = labelIndices.filter { it > index }
            labelIndices.removeAll(shiftedLabels.toSet())
            labelIndices += shiftedLabels.map { it - 1 }
            val shiftedTransparent = transparentIndices.filter { it > index }
            transparentIndices.removeAll(shiftedTransparent.toSet())
            transparentIndices += shiftedTransparent.map { it - 1 }
            ops.removeAt(index)
        }

        /**
         * kotlinc drops a `Unit` callee's result, COROUTINE_SUSPENDED included, and returns `Unit`; the variant
         * returns the callee's result instead, which is `Unit` whenever the callee did not suspend.
         */
        private fun returnCalleeResult(opcode: Opcode) {
            val dropped = listOf(trailingUnitIndex, trailingPopIndex, unitAfterPopIndex, poppedSuspendResultIndex)
            for (index in dropped.filter { it >= 0 }) removeOp(index)
            unitAfterPopIndex = -1
            poppedSuspendResultIndex = -1
            trailingPopIndex = -1
            trailingUnitIndex = -1
            addReturn(opcode)
        }

        private fun addReturn(opcode: Opcode) {
            add { it.visitInsn(opcode) }
            lastReturnIndex = ops.lastIndex
        }

        private fun addPlainInsn(opcode: Opcode) {
            add { it.visitInsn(opcode) }
            if (opcode == Opcode.NOP) transparentIndices += ops.lastIndex
            val value = opcode.underlying - Opcode.ICONST_0.underlying
            when {
                value in 0..5 -> lastConst = value to ops.lastIndex

                opcode == Opcode.ACONST_NULL -> {
                    nullConstantIndex = ops.lastIndex
                    placeholderLoads += ops.lastIndex
                }
            }
        }

        override fun visitIntInsn(opcode: Opcode, operand: Int) {
            prefix.intOperand(opcode)
            add { it.visitIntInsn(opcode, operand) }
            if (opcode == Opcode.BIPUSH) lastConst = operand to ops.lastIndex
        }

        override fun visitLdcInsn(value: Any?) {
            prefix.constant(value)
            val pendingKind = pendingKind
            if (pendingKind == CLASS_LITERAL_KIND && value is AsmType && value.sort == AsmType.OBJECT) {
                this.pendingKind = null
                val rank = pendingArrayRank
                if (rank > 0) {
                    val boxed = boxedClassSlot(pendingParameter)
                    ops += { it.arrayClass(rank) { visitVarInsn(Opcode.ALOAD, boxed) } }
                } else {
                    val cls = rawClassSlot(pendingParameter)
                    ops += { it.visitVarInsn(Opcode.ALOAD, cls) }
                }
                return
            }
            val const = lastConst
            add { it.visitLdcInsn(value) }
            if (value is String && const != null && const.second == ops.lastIndex - 1) {
                lastLdc = Triple(value, const.first, const.second)
            }
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
            prefix.typeInstruction(opcode, typeName)
            val pendingKind = pendingKind
            val cls = boxedClassSlot(pendingParameter)
            when {
                pendingKind == IS_KIND && opcode == Opcode.INSTANCEOF && isNullLiteralCheck() -> {
                    // `null is T` asks whether T admits null, which the type evidence answers and a class cannot
                    this.pendingKind = null
                    ops.removeLast()
                    val kType = kTypeSlot(pendingParameter)
                    ops += {
                        it.visitVarInsn(Opcode.ALOAD, kType)
                        it
                            .visitMethodInsn(
                                Opcode.INVOKEINTERFACE,
                                JvmTypes.KTYPE,
                                IS_MARKED_NULLABLE,
                                JvmNames.NO_ARG_BOOLEAN_DESCRIPTOR,
                                true,
                            )
                    }
                }

                pendingKind == IS_KIND && opcode == Opcode.INSTANCEOF -> {
                    this.pendingKind = null
                    val nullable = pendingNullable
                    ops += { it.isCheck(nullable) { visitVarInsn(Opcode.ALOAD, cls) } }
                }

                pendingKind == AS_KIND && opcode == Opcode.CHECKCAST && suspendCallIndex >= 0 -> {
                    this.pendingKind = null
                    replaceSuspendResultCast(typeName, cls)
                }

                pendingKind == AS_KIND && opcode == Opcode.CHECKCAST -> {
                    this.pendingKind = null
                    rejectUnreachableBound(typeName)
                    ops += { it.cast(typeName) { visitVarInsn(Opcode.ALOAD, cls) } }
                }

                pendingKind == SAFE_AS_KIND && opcode == Opcode.CHECKCAST -> {
                    this.pendingKind = null
                    rejectUnreachableBound(typeName)
                    ops += { it.safeCast(typeName) { visitVarInsn(Opcode.ALOAD, cls) } }
                }

                opcode == Opcode.ANEWARRAY && pendingArrayMarker() -> replaceArrayPlaceholder(typeName, cls)

                opcode == Opcode.NEW && capturedClassOf(typeName) != null -> replayCapturedNew(typeName)

                opcode == Opcode.NEW && needsClone(typeName) -> {
                    if (cloner.clone(typeName)) {
                        clonedCount++
                        add { it.visitTypeInsn(opcode, cloner.cloneName(typeName)) }
                    } else {
                        reject(cloner.rejected ?: "the class $typeName cannot be cloned")
                    }
                }

                !access.isTrusted(typeName) && !access.isPublicClass(typeName) -> {
                    reject(
                        "a type instruction on $typeName, which is neither a platform or stdlib class nor a public class",
                    )
                    add { it.visitTypeInsn(opcode, typeName) }
                }

                else -> {
                    val target = capturedSuperclasses[typeName] ?: cloner.retarget(typeName)
                    add { it.visitTypeInsn(opcode, target) }
                }
            }
        }

        /**
         * `suspendCall(...) as T`: a suspension resumes the host's caller directly, so the callee gets a continuation
         * that casts what it resumes with, and the cast of a direct return leaves `COROUTINE_SUSPENDED` alone.
         */
        private fun replaceSuspendResultCast(bound: JvmInternalName, cls: Int) {
            val parameter = pendingParameter
            val local = continuationLocal
            when {
                bound != JvmTypes.OBJECT -> reject("a suspend call result is cast to the bound $bound, not to Object")

                local == null -> reject("a suspend call result is cast, but the host takes no Continuation")

                (castingParameter ?: parameter) != parameter ->
                    reject("the suspend call results are cast to different type parameters")

                else -> castingParameter = parameter
            }
            ops += { it.castSuspendResult { visitVarInsn(Opcode.ALOAD, cls) } }
            suspendCasts += SuspendCast(ops.lastIndex, bound, cls)
        }

        private fun pendingArrayMarker(): Boolean =
            pendingKind == NEW_ARRAY_KIND || (pendingKind == ENUM_KIND && enumArrayOpen)

        private fun replaceArrayPlaceholder(typeName: JvmInternalName, cls: Int) {
            val enumConstants = pendingKind == ENUM_KIND
            pendingKind = null
            enumArrayOpen = false
            rejectUnreachableBound(typeName)
            ops += { visitor: MethodVisitor ->
                if (enumConstants) {
                    visitor.enumConstants(typeName) { visitVarInsn(Opcode.ALOAD, cls) }
                } else {
                    visitor.newArray(typeName) { visitVarInsn(Opcode.ALOAD, cls) }
                }
            }
        }

        private fun rejectUnreachableBound(typeName: JvmInternalName) {
            if (typeName != JvmTypes.OBJECT && !access.isTrusted(typeName) && !access.isPublicClass(typeName)) {
                reject("a bound $typeName, which is neither a platform or stdlib class nor a public class")
            }
        }

        /** The captured class [name] of the host, with the index of the reified parameter it captures. */
        private fun capturedClassOf(name: JvmInternalName): Pair<CapturedSuperclass.Captured, Int>? {
            if (!name.startsWith("$hostOwner\$")) return null
            val captured = hostClassBytes(name)?.let(CapturedSuperclass::of) ?: return null
            val index = reified.indexOf(captured.typeVariable)
            return if (index >= 0 && hasKType[index]) captured to index else null
        }

        /**
         * `new X; dup; invokespecial X.<init>()V` becomes the object the call site passed in, cast to the superclass of
         * `X`: it is not an `X`, so later uses of `X` read the superclass.
         */
        private fun replayCapturedNew(name: JvmInternalName) {
            val (captured, index) = checkNotNull(capturedClassOf(name))
            val superName = captured.superclass
            if (capturedParameterSuperclasses.getOrPut(index) { superName } != superName) {
                reject("the type ${reified[index]} is captured by classes of different superclasses")
            }
            if (!access.isTrusted(superName) && !access.isPublicClass(superName)) {
                reject(
                    "the captured class $name extends $superName, which is neither a platform or stdlib class nor a public class",
                )
            }
            if (!access.isPublicClass(name)) reject("the captured class $name is not public")
            capturedSuperclasses[name] = superName
            capturedClass = name
            capturedState = CapturedNew.AWAIT_DUP
            clonedCount++
            add {
                it.visitVarInsn(Opcode.ALOAD, kTypeSlot(index))
                it.visitTypeInsn(Opcode.CHECKCAST, superName)
            }
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            prefix.fieldInstruction(opcode, descriptor)
            if (opcode == Opcode.GETSTATIC && name == JvmNames.INSTANCE && descriptor == owner.asDescriptor() &&
                needsClone(owner)
            ) {
                if (cloner.clone(owner, singleton = true)) {
                    clonedCount++
                    replayClonedSingleton(owner)
                } else {
                    reject(cloner.rejected ?: "the singleton $owner cannot be cloned")
                }
                return
            }
            if (!access.isTrusted(owner) && !access.isPublicMember(owner, name, descriptor, isField = true)) {
                reject("reads or writes non-public field $owner.$name:$descriptor")
            }
            val target = cloner.retarget(owner)
            val targetDescriptor = cloner.retarget(descriptor)
            val isUnit = opcode == Opcode.GETSTATIC && owner == JvmTypes.KOTLIN_UNIT && name == JvmNames.INSTANCE
            add { it.visitFieldInsn(opcode, target, name, targetDescriptor) }
            if (isUnit) noteUnitAfterDroppedResult()
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            if (owner == JvmTypes.INTRINSICS && name == MARKER) {
                prefix.reifiedMarker()
                openMarker()
                return
            }
            if (owner == JvmTypes.INTRINSICS && name == NEED_CLASS_REIFICATION &&
                descriptor == JvmNames.NO_ARG_VOID_DESCRIPTOR
            ) {
                return
            }
            if (capturedState == CapturedNew.AWAIT_INIT) {
                prefix.call(opcode, owner, name, descriptor)
                skipCapturedConstructor(opcode, owner, name, descriptor)
                return
            }
            if (opcode == Opcode.INVOKESPECIAL && name == CONSTRUCTOR_NAME && cloner.isCloned(owner)) {
                replayClonedConstructorCall(owner, descriptor)
                return
            }
            noteFakeContinuation(owner)
            rejectUnreachableTarget(opcode, owner, name, descriptor)
            if (opcode == Opcode.INVOKESTATIC) staticCalls += MethodRef(owner, name, descriptor)
            val target = capturedSuperclasses[owner] ?: cloner.retarget(owner)
            val targetDescriptor = cloner.retarget(descriptor)
            val extendsSuspendCall = isSuspendCallOrItsMarker(owner, descriptor)
            val stateMachineCandidate = noteCall(opcode, owner, name, descriptor)
            val emit: (
                MethodVisitor
            ) -> Unit = { it.visitMethodInsn(opcode, target, name, targetDescriptor, isInterface) }
            val markerKind = lastConst?.first.takeIf { owner == JvmTypes.INLINE_MARKER }
            addCall(owner, descriptor, emit)
            if (markerKind != null) noteInlineMarker(markerKind)
            if (stateMachineCandidate) recordStatefulCall(opcode, descriptor)
            if (extendsSuspendCall) suspendCallIndex = ops.lastIndex
            endPrologueAfter(opcode, name)
        }

        private fun noteFakeContinuation(owner: JvmInternalName) {
            fakeContinuationBeforeCall = owner != JvmTypes.INLINE_MARKER && followsFakeContinuation()
            if (fakeContinuationBeforeCall) notePlaceholderContinuation(ops.lastIndex)
        }

        /** The `InlineMarker.mark(kind)` call just added. */
        private fun noteInlineMarker(kind: Int) {
            markerKinds[ops.lastIndex] = kind
            if (kind != BEFORE_SUSPEND_MARKER) return
            beforeSuspendMarkerIndex = ops.lastIndex
            notePlaceholderContinuation((ops.lastIndex - 2 downTo 0).firstOrNull { it !in labelIndices })
        }

        /**
         * Kotlinc leaves the continuation of a suspend call a null placeholder, loaded as `aconst_null` or from a local that
         * holds it, in the compiled copy of an inline suspend function, which the state machine fills in.
         */
        private fun notePlaceholderContinuation(loadIndex: Int?) {
            if (loadIndex == null || loadIndex !in placeholderLoads) return
            continuationLoads++
            lastContinuationLoadIndex = loadIndex
        }

        private fun rejectUnreachableTarget(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            val declaring = capturedSuperclasses[owner] ?: owner
            when {
                opcode == Opcode.INVOKESPECIAL &&
                    !(name == CONSTRUCTOR_NAME && (access.isTrusted(owner) || access.isPublicClass(owner))) ->
                    reject("invokespecial $owner.$name$descriptor")

                !access.isTrusted(declaring) && !access.isPublicMember(declaring, name, descriptor, isField = false) ->
                    reject("calls non-public target $declaring.$name$descriptor")
            }
        }

        /**
         * Adds a call. The call of a suspending function value may later be told the value its caller resumes with,
         * so its op reads the slot [SuspendingCall.local] fills in when the host turns out to return a held value.
         */
        private fun addCall(
            owner: JvmInternalName,
            descriptor: Descriptor,
            emit: (MethodVisitor) -> Unit
        ) {
            val functionValueCall = isFunctionValueCall(owner, descriptor)
            val suspendingCall = functionValueCall || isSuspendingCall(owner, descriptor)
            if (functionValueCall) {
                val call = SuspendingCall().also { suspendingCalls += it }
                add { visitor ->
                    call.local?.let { local -> visitor.holdResult { visitVarInsn(Opcode.ALOAD, local) } }
                    emit(visitor)
                }
            } else {
                add(emit)
            }
            if (suspendingCall) lastSuspendCallIsFunctionValue = functionValueCall
        }

        /** A prologue-only replay ends with the first constructor call and returns what it built. */
        private fun endPrologueAfter(opcode: Opcode, name: NonEmptyString) {
            if (!prologueOnly || sealed || opcode != Opcode.INVOKESPECIAL || name != CONSTRUCTOR_NAME) return
            add { it.visitInsn(Opcode.ARETURN) }
            prologueEnd = ops.lastIndex
        }

        /** Drops the `invokespecial X.<init>()V` that follows the instantiation call of a captured class. */
        private fun skipCapturedConstructor(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            capturedState = CapturedNew.NONE
            val isConstructor = opcode == Opcode.INVOKESPECIAL && name == CONSTRUCTOR_NAME && owner == capturedClass
            if (!isConstructor || descriptor.toString() != "()V") {
                reject(
                    "the captured class $capturedClass is constructed with $owner.$name$descriptor, " +
                        "not its no-argument constructor",
                )
            }
        }

        /**
         * Whether a call is a suspend call, or the after-suspend inline marker (`iconst_1; InlineMarker.mark`) that
         * kotlinc puts between a suspend call and the `pop` of its result. Read before the call's op is added.
         */
        private fun isSuspendCallOrItsMarker(owner: JvmInternalName, descriptor: Descriptor): Boolean =
            isSuspendingCall(owner, descriptor) ||
                (owner == JvmTypes.INLINE_MARKER && suspendCallIndex >= 0 && suspendCallIndex == ops.lastIndex - 1)

        /** A call that takes the trailing `Continuation`, or the call of a function value kotlinc brackets by a marker. */
        private fun isSuspendingCall(owner: JvmInternalName, descriptor: Descriptor): Boolean =
            descriptor.toString().endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL) || isFunctionValueCall(owner, descriptor)

        /**
         * Only markers and labels lie between the before-suspend marker and the call. A sealed prologue records no
         * instruction past its end, so it counts only a call right behind the marker.
         */
        private fun followsBeforeSuspendMarker(): Boolean = if (sealed) {
            beforeSuspendMarkerIndex == ops.lastIndex
        } else {
            (beforeSuspendMarkerIndex + 1..ops.lastIndex).all { it in markerOps || it in labelIndices }
        }

        /**
         * The call of a suspending function value, which carries no trailing `Continuation` in its descriptor: kotlinc
         * brackets it with the before-suspend marker, or leaves it the null continuation right behind the marker of an
         * inlined suspend lambda.
         */
        private fun isFunctionValueCall(owner: JvmInternalName, descriptor: Descriptor): Boolean =
            !descriptor.toString().endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL) && owner != JvmTypes.INLINE_MARKER &&
                (fakeContinuationBeforeCall || (beforeSuspendMarkerIndex >= 0 && followsBeforeSuspendMarker()))

        private fun followsFakeContinuation(): Boolean = nullConstantIndex >= 0 && nullConstantIndex == ops.lastIndex &&
            markerKinds[ops.lastIndex - 1] == INLINE_SUSPEND_MARKER

        /** A read of a cloned singleton's `INSTANCE` becomes a new clone built from the tag classes. */
        private fun replayClonedSingleton(owner: JvmInternalName) {
            val target = cloner.cloneName(owner)
            val constructor = cloner.withExtraParameters(JvmNames.NO_ARG_VOID_DESCRIPTOR, owner)
            add { it.visitTypeInsn(Opcode.NEW, target) }
            add { it.visitInsn(Opcode.DUP) }
            add {
                pushExtras(it, owner)
                it.visitMethodInsn(Opcode.INVOKESPECIAL, target, CONSTRUCTOR_NAME, constructor, false)
            }
        }

        /**
         * The constructor of a cloned class takes the raw classes, the boxed ones, then (for a class reaching a
         * `typeOf` marker) the `KType`s, after its own arguments.
         */
        private fun replayClonedConstructorCall(owner: JvmInternalName, descriptor: Descriptor) {
            val target = cloner.cloneName(owner)
            val extended = cloner.withExtraParameters(descriptor, owner)
            prefix.call(Opcode.INVOKESPECIAL, owner, CONSTRUCTOR_NAME, descriptor)
            add {
                pushExtras(it, owner)
                it.visitMethodInsn(Opcode.INVOKESPECIAL, target, CONSTRUCTOR_NAME, extended, false)
            }
        }

        private fun pushExtras(visitor: MethodVisitor, owner: JvmInternalName) {
            for (i in reified.indices) visitor.visitVarInsn(Opcode.ALOAD, rawClassSlot(i))
            for (i in reified.indices) visitor.visitVarInsn(Opcode.ALOAD, boxedClassSlot(i))
            if (cloner.carriesKTypes(owner)) {
                for (i in reified.indices.filter { hasKType[it] }) visitor.visitVarInsn(Opcode.ALOAD, kTypeSlot(i))
            }
        }

        /** Whether the is-check just opened tests the `null` literal against a parameter whose evidence is a `KType`. */
        private fun isNullLiteralCheck(): Boolean =
            hasKType[pendingParameter] && !pendingNullable && nullConstantIndex >= 0 &&
                nullConstantIndex == ops.lastIndex

        /** Consumes the `iconst kind; ldc "T"` just captured and arms the operation that must follow. */
        private fun openMarker() {
            val ldc = lastLdc
            if (ldc == null || pendingKind != null) {
                reject("a reified marker call is not preceded by its constant operands")
                return
            }
            val [name, kind, constIndex] = ldc
            markerCount++
            while (ops.size > constIndex) ops.removeLast()
            lastConst = null
            lastLdc = null
            val parameterIndex = ReifiedMarkerOps.indexOfMarkerParameter(reified, name, kind)
            when {
                kind !in ReifiedMarkerOps.CLASS_VARIANT_KINDS ->
                    reject("marker kind $kind for '$name' is not one a ClassTag or KType can stand in for")

                parameterIndex < 0 ->
                    reject("the marker names '$name', which has no ClassTag or KType parameter ($reified)")

                kind == TYPE_OF_KIND && !hasKType[parameterIndex] ->
                    reject("the typeOf marker for '$name' needs a KType parameter, but its evidence is a ClassTag")

                else -> {
                    pendingKind = kind
                    pendingParameter = parameterIndex
                    pendingNullable = (kind == TYPE_OF_KIND || kind == IS_KIND) && name.endsWith("?")
                    pendingArrayRank = ReifiedMarkerOps.arrayRank(name, kind)
                    if (kind == TYPE_OF_KIND) typeOfReached += parameterIndex
                }
            }
        }

        override fun visitJumpInsn(opcode: Opcode, label: Label) {
            prefix.jump(opcode, label)
            if (opcode == Opcode.GOTO) {
                keepingHeldValue { add { it.visitJumpInsn(opcode, label) } }
                transparentIndices += ops.lastIndex
            } else {
                add { it.visitJumpInsn(opcode, label) }
            }
        }

        override fun visitLabel(label: Label) {
            prefix.label(label)
            ops += { it.visitLabel(label) }
            labelIndices += ops.lastIndex
        }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: Type
        ) {
            val handlerType = type.internalName
            prefix.tryCatch(start, end, handler, handlerType)
            if (!access.isTrusted(handlerType) && !access.isPublicClass(handlerType)) {
                reject(
                    "a try/catch handler type $handlerType, which is neither a platform or stdlib class nor a public class",
                )
            }
            tryCatchOps += { it.visitTryCatchBlock(start, end, handler, type) }
        }

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) {
            val concat = bootstrapMethodHandle?.owner == JvmTypes.STRING_CONCAT_FACTORY.toString() &&
                bootstrapMethodArguments.all { it is String || it is Int }
            if (concat) prefix.dynamic(descriptor) else prefix.unsupported("an invokedynamic before the suspension")
            val labels = typeSwitchLabels(bootstrapMethodHandle, bootstrapMethodArguments)
            if (concat || labels != null) {
                labels?.firstOrNull { !access.isTrusted(it) && !access.isPublicClass(it) }?.let {
                    reject("a typeSwitch label $it, which is neither a platform or stdlib class nor a public class")
                }
                add { it.visitInvokeDynamicInsn(name, descriptor, bootstrapMethodHandle, *bootstrapMethodArguments) }
            } else {
                reject("invokedynamic $name$descriptor")
            }
        }

        /** The classes a `typeSwitch` bootstrap switches over, `null` for any other call or a non-class label. */
        private fun typeSwitchLabels(handle: Handle?, arguments: Array<out Any?>): List<JvmInternalName>? {
            if (handle?.owner != JvmTypes.SWITCH_BOOTSTRAPS.toString() || handle.name != "typeSwitch") return null
            val types = arguments.filterIsInstance<AsmType>().filter { it.sort == AsmType.OBJECT }
            return types.takeIf { it.size == arguments.size }?.map { JvmInternalName(it.internalName) }
        }

        override fun visitMultiANewArrayInsn(descriptor: Descriptor, numDimensions: Int) =
            reject("multianewarray $descriptor")

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label
        ) {
            prefix.unsupported("a switch before the suspension")
            add { it.visitTableSwitchInsn(min, max, dflt, *labels) }
        }

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray?,
            labels: Array<Label>?
        ) {
            prefix.unsupported("a switch before the suspension")
            add { it.visitLookupSwitchInsn(dflt, keys, labels) }
        }

        override fun visitLineNumber(line: Int, start: Label) {}

        override fun visitFrame(
            type: FrameType,
            numLocal: Int,
            local: Array<Any?>?,
            numStack: Int,
            stack: Array<Any?>?
        ) {}

        override fun visitLocalVariable(
            name: NonEmptyString,
            descriptor: Descriptor,
            signature: String?,
            start: Label,
            end: Label,
            index: Int,
        ) {}

        override fun visitMaxs(maxStack: Int, maxLocals: Int) {
            this.maxLocals = maxLocals
        }

        override fun visitCode() {}

        /** Counts the suspension a call is and keeps the prefix honest; whether it can be the host's state machine call. */
        private fun noteCall(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ): Boolean {
            val candidate = isStateMachineCallShape(opcode, owner, descriptor) && continuationLoadPrecedes(ops.size)
            if (isSuspendingCall(owner, descriptor)) {
                suspensionCount++
                if (!candidate) otherSuspensions += ops.size
            }
            when {
                owner == JvmTypes.INLINE_MARKER -> {
                    prefix.inlineMarker()
                    markerOps += listOf(ops.lastIndex, ops.size)
                }

                !candidate -> prefix.call(opcode, owner, name, descriptor)
            }
            return candidate
        }

        /** A static or virtual call taking the trailing `Continuation`, or the interface call of a suspending function value. */
        private fun isStateMachineCallShape(
            opcode: Opcode,
            owner: JvmInternalName,
            descriptor: Descriptor,
        ): Boolean = when (opcode) {
            Opcode.INVOKESTATIC, Opcode.INVOKEVIRTUAL ->
                descriptor.toString().endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL)

            Opcode.INVOKEINTERFACE -> isFunctionValueCall(owner, descriptor)

            else -> false
        }

        /** The host's continuation is loaded right before the call at [callIndex], with only labels and inline markers between. */
        private fun continuationLoadPrecedes(callIndex: Int): Boolean = lastContinuationLoadIndex >= 0 &&
            (lastContinuationLoadIndex + 1..<callIndex).all { it in labelIndices || it in markerOps }

        private fun recordStatefulCall(opcode: Opcode, descriptor: Descriptor) {
            val receiverSlots = if (opcode == Opcode.INVOKESTATIC) 0 else 1
            val argumentSlots = Type.getArgumentTypes(descriptor).sumOf { it.size } + receiverSlots
            statefulCalls += StatefulCall(
                continuationLoadIndex = lastContinuationLoadIndex,
                callIndex = ops.lastIndex,
                argumentSlots = argumentSlots,
                stack = prefix.stack,
                continuationDirectlyBefore = continuationLoadPrecedes(ops.lastIndex),
                locals = prefix.localsSnapshot(),
                refusal = prefix.refusal ?: "a local that holds different types on different paths".takeIf {
                    prefix.hasAmbiguousLocal
                },
            )
            prefix.suspended(argumentSlots)
        }

        private fun resultIsConsumed(callIndex: Int): Boolean {
            val probe = ResultUseProbe()
            val castIndices = suspendCasts.map { it.index }.toSet()
            for (index in callIndex + 1..<ops.size) {
                if (index in castIndices) probe.cast() else ops[index](probe)
                if (probe.decided) break
            }
            return probe.consumed
        }

        private fun statefulRefusal(): String? = shapeRefusal() ?: continuationRefusal() ?: pointRefusal()

        private fun shapeRefusal(): String? = when {
            suspendVariant == null ->
                "the result of a suspend call is used, but this variant has no method of its own to resume into"

            suspensionCount != statefulCalls.size ->
                "the result of a suspend call is used in a host with a suspension point that is not a plain static call"

            castingParameter != null || replacesResult ->
                "a suspend call result is cast to a reified type in a host whose call result is also used"

            else -> null
        }

        private fun continuationRefusal(): String? = when {
            continuationLoads != statefulCalls.size || statefulCalls.any { !it.continuationDirectlyBefore } ||
                continuationReassigned || continuationLocal == null ->
                "the host's continuation is used other than as the last argument of its suspend calls"

            else -> null
        }

        private fun pointRefusal(): String? {
            val unknown = statefulCalls.last().refusal ?: prefix.nullAssignedInLoop
            val misaligned = statefulCalls.firstOrNull { !it.aligned }
            val unspillable = statefulCalls.flatMap { it.held }.firstNotNullOfOrNull(::heldRefusal)
            val inaccessible = statefulCalls.flatMap { it.locals.values }.firstNotNullOfOrNull { local ->
                local.narrowTo?.takeIf { it.startsWith("[") || !(access.isTrusted(it) || access.isPublicClass(it)) }
            }
            return when {
                unknown != null -> "the operand stack at the suspension point is unknown: $unknown"

                misaligned != null -> "the arguments of a suspend call are not whole operand stack entries"

                unspillable != null -> "the operand stack under a suspend call cannot be kept: $unspillable"

                inaccessible != null ->
                    "a local kept across a suspension has the type $inaccessible, which the variant cannot name"

                else -> null
            }
        }

        private fun heldRefusal(value: StackValue): String? {
            val type = value.type
            return when {
                value.uninitialized -> "an object that is still being constructed"

                value.kind != SpillKind.OBJECT -> null

                type == null -> "a reference of unknown type"

                type.startsWith("[") || !(access.isTrusted(type) || access.isPublicClass(type)) ->
                    "a value of the type $type, which the variant cannot name"

                cloner.retarget(type) != type || type in capturedSuperclasses ->
                    "a value of the type $type, which the variant replaces"

                else -> null
            }
        }

        private fun parameterLocals(): Map<Int, PrefixLocal> {
            val types = suspendVariant?.let { Type.getArgumentTypes(it.descriptor) }.orEmpty()
            val arguments = types.takeWhile { it.descriptor != JvmTypes.CONTINUATION_DESCRIPTOR }
            var local = leading
            val receiver = if (isStatic) emptyMap() else mapOf(0 to PrefixLocal(SpillKind.OBJECT, hostOwner))
            return receiver + arguments.associate { type ->
                val kind = slotKind(type.descriptor)
                local to PrefixLocal(kind, type.internalName.takeIf { kind == SpillKind.OBJECT }).also {
                    local += type.size
                }
            }
        }

        private fun slotKind(descriptor: Descriptor): SpillKind = when (descriptor.toString().first()) {
            'Z', 'C', 'B', 'S', 'I' -> SpillKind.INT
            'J' -> SpillKind.LONG
            'F' -> SpillKind.FLOAT
            'D' -> SpillKind.DOUBLE
            else -> SpillKind.OBJECT
        }

        /**
         * Per suspension point, the locals the generated continuation keeps: every argument of the variant and each
         * local set before that point. A variant slot of a kind has the same spill field at every point.
         */
        private fun spillSites(arguments: List<Type>): List<PointSites> {
            val nextIndex = mutableMapOf<SpillKind, Int>()
            val spills = mutableMapOf<Pair<SpillKind, Int>, Spill>()

            fun spill(kind: SpillKind, variantSlot: Int) = spills.getOrPut(kind to variantSlot) {
                Spill(kind, nextIndex.getOrDefault(kind, 0).also { nextIndex[kind] = it + 1 })
            }
            var local = leading
            val argumentSites = arguments.map { type ->
                val kind = slotKind(type.descriptor)
                SpillSite(spill(kind, slot(local)), slot(local), type.internalName.takeIf { kind == SpillKind.OBJECT })
                    .also { local += type.size }
            }
            val continuationIndex = local
            val parkingBase = freeSlot + 2
            return statefulCalls.map { call ->
                var parking = parkingBase
                val parked = (call.held + call.arguments).map { value ->
                    ParkedValue(value.kind, parking).also { parking += value.slots }
                }
                PointSites(
                    locals = argumentSites + call.locals
                        .filterKeys { it > continuationIndex }
                        .map { (index, held) ->
                            SpillSite(
                                spill(held.kind, slot(index)).takeUnless { held.isNull },
                                slot(index),
                                held.narrowTo,
                            )
                        },
                    held = call.held.zip(parked).map { (value, place) ->
                        SpillSite(spill(value.kind, place.slot).takeUnless { value.isNull }, place.slot, value.type)
                    },
                    parked = parked,
                )
            }
        }

        private fun buildStateMachine() {
            val consumed = statefulCalls.map { it !== replacedCall && resultIsConsumed(it.callIndex) }
            if (consumed.none { it }) {
                if (otherSuspensions.any(::resultIsConsumed)) reject(UNSUPPORTED_CONSUMED_CALL)
                return
            }
            if (otherSuspensions.any(::resultIsConsumed)) {
                reject(UNSUPPORTED_CONSUMED_CALL)
                return
            }
            replaceSuspendCastsByPlainCasts()
            val refusal = statefulRefusal()
            if (refusal != null) {
                reject(refusal)
                return
            }
            val variant = suspendVariant ?: return
            val continuation = continuationLocal ?: return
            val types = Type.getArgumentTypes(variant.descriptor)
            val continuationIndex = types.indexOfLast { it.descriptor == JvmTypes.CONTINUATION_DESCRIPTOR }
            val arguments = types.take(continuationIndex.coerceAtLeast(0))
            val afterContinuation = types.drop(continuationIndex + 1)
            val trailing = afterContinuation.takeLast(tailSlots)
            val evidence = afterContinuation.dropLast(tailSlots)
            if (continuationIndex < 0 || evidence.size != reified.size || arguments.sumOf { it.size } != continuation ||
                hostParameterSlots != continuation + 1 + tailSlots
            ) {
                reject(
                    "the variant ${variant.name}${variant.descriptor} does not take its continuation after the host's own arguments",
                )
                return
            }
            val sites = spillSites(arguments)
            val layout = ReifiedSuspendContinuation.Layout(
                name = JvmInternalName(
                    "${variant.facade}$CONTINUATION_CLASS_INFIX${variant.name}$" +
                        variant.descriptor
                            .toString()
                            .hashCode()
                            .toUInt()
                            .toString(HEX_RADIX),
                ),
                host = variant.facade,
                variantName = variant.name,
                hostIsStatic = false,
                storesReceiver = variant.storesReceiver,
                evidence = evidence.map { it.descriptor },
                arguments = arguments.map { it.descriptor },
                spills = sites.flatMap { it.locals + it.held }.mapNotNull { it.spill }.toSet(),
                trailing = trailing.map { it.descriptor },
            )
            val frame = ReifiedSuspendContinuation.Frame(
                continuationParameter = slot(continuation + leading),
                continuationSlot = freeSlot,
                resultSlot = freeSlot + 1,
                evidenceSlots = reified.indices.map(::rawClassSlot),
            )
            installStateMachine(layout, frame, sites)
        }

        /** In a state machine a suspend result is an ordinary value, so `as T` of it needs no casting continuation. */
        private fun replaceSuspendCastsByPlainCasts() {
            for (site in suspendCasts) {
                ops[site.index] =
                    { it.cast(site.bound) { visitVarInsn(Opcode.ALOAD, site.cls) } }
            }
            suspendCasts.clear()
            castingParameter = null
        }

        private fun installStateMachine(
            layout: ReifiedSuspendContinuation.Layout,
            frame: ReifiedSuspendContinuation.Frame,
            sites: List<PointSites>,
        ) {
            val start = Label()
            val stubs = statefulCalls.map { Label() }
            val resumes = statefulCalls.map { Label() }
            dispatchOps = listOf { visitor ->
                with(layout) { visitor.emitPrologue(frame, listOf(start) + stubs) }
                // The reload runs outside any try range: inside one, a handler would see the locals as unset.
                stubs.forEachIndexed { index, stub ->
                    visitor.visitLabel(stub)
                    hostInstanceOp()?.invoke(visitor)
                    for (evidenceOp in evidenceOps()) evidenceOp(visitor)
                    for (site in sites[index].locals) visitor.reloadLocal(layout, frame, site)
                    for (site in sites[index].held) visitor.reloadHeld(layout, frame, site)
                    visitor.visitJumpInsn(Opcode.GOTO, resumes[index])
                }
                visitor.visitLabel(start)
            }
            generatedClasses = mapOf(layout.name to layout.generate())
            statefulCalls.forEachIndexed { index, call ->
                installSuspensionPoint(layout, frame, call, sites[index], index + 1, resumes[index])
            }
        }

        /** Sets the local of [site] again on a resumption: a value from its spill, or `null` when it held the constant. */
        private fun MethodVisitor.reloadLocal(
            layout: ReifiedSuspendContinuation.Layout,
            frame: ReifiedSuspendContinuation.Frame,
            site: SpillSite,
        ) {
            if (site.spill == null) {
                visitInsn(Opcode.ACONST_NULL)
                visitVarInsn(Opcode.ASTORE, site.variantSlot)
            } else {
                with(layout) { emitReload(frame, site.spill, site.variantSlot, site.narrowTo) }
            }
        }

        private fun MethodVisitor.reloadHeld(
            layout: ReifiedSuspendContinuation.Layout,
            frame: ReifiedSuspendContinuation.Frame,
            site: SpillSite,
        ) {
            if (site.spill == null) {
                visitInsn(Opcode.ACONST_NULL)
            } else {
                with(layout) { emitReloadOntoStack(frame, site.spill, site.narrowTo) }
            }
        }

        private fun installSuspensionPoint(
            layout: ReifiedSuspendContinuation.Layout,
            frame: ReifiedSuspendContinuation.Frame,
            call: StatefulCall,
            sites: PointSites,
            label: Int,
            resume: Label,
        ) {
            val join = Label()
            ops[call.continuationLoadIndex] = { visitor ->
                val parked = if (sites.held.isEmpty()) emptyList() else sites.parked
                with(layout) {
                    for (place in parked.asReversed()) visitor.visitVarInsn(place.kind.store, place.slot)
                    for (site in sites.locals + sites.held) {
                        site.spill?.let { visitor.emitSpill(frame, it, site.variantSlot) }
                    }
                    visitor.emitSetLabel(frame, label)
                    for (place in parked) visitor.visitVarInsn(place.kind.load, place.slot)
                    visitor.emitLoadContinuation(frame)
                }
            }
            val suspendingCall = ops[call.callIndex]
            ops[call.callIndex] = { visitor ->
                suspendingCall(visitor)
                with(ReifiedSuspendContinuation) { visitor.emitReturnIfSuspended() }
                visitor.visitJumpInsn(Opcode.GOTO, join)
                visitor.visitLabel(resume)
                with(layout) { visitor.emitThrowOnFailure(frame) }
                visitor.visitVarInsn(Opcode.ALOAD, frame.resultSlot)
                visitor.visitLabel(join)
            }
        }

        override fun visitEnd() {
            if (pendingKind != null) reject("a reified marker is not followed by its operation")
            if (statefulCalls.isNotEmpty() || otherSuspensions.isNotEmpty()) buildStateMachine()
        }
    }
}
