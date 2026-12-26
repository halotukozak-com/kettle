package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.PropertyExtraction
import halotukozak.kettle.model.intermediate.extensionPropertyAccessors
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.holds
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.toDescriptor
import halotukozak.kettle.util.toNonEmpty
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmFunction
import kotlin.metadata.KmProperty
import kotlin.metadata.KmType
import kotlin.metadata.MemberKind
import kotlin.metadata.Modality
import kotlin.metadata.Visibility
import kotlin.metadata.isNullable
import kotlin.metadata.isOperator
import kotlin.metadata.isReified
import kotlin.metadata.isSuspend
import kotlin.metadata.isVar
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

/** The synthesized name Kettle gives an extension receiver — mirrors `IrModuleExtractor.RECEIVER_BASE_NAME`
 * exactly. Unlike the IR path (which occasionally reuses a legal-identifier IR name, e.g. when it is not the
 * compiler-internal `<this>` synthetic), metadata carries NO receiver name at all — only its type
 * (`KmFunction.receiverParameterType`) — so this base name is ALWAYS synthesized here, never reused. */
private const val RECEIVER_BASE_NAME = "self"

/**
 * The owning class's facts `isSynthesizedMember` needs — Kotlin's synthesized members are only synthesized
 * relative to an owner kind, exactly as `IrModuleExtractor`'s own `parent as? IrClass` check is. A top-level
 * file-facade caller (no owning class) uses [NONE] — a facade can never be a data class or an enum, so its
 * members are never eligible for this filter. [kind] is carried for symmetry with the IR-side check (which
 * inspects both `IrClass.isData` and `ClassKind.ENUM_CLASS`) even though no branch of `isSynthesizedMember`
 * currently reads it — an enum's own `KmClass.functions`/`.properties` never contains a synthesized entry
 * to filter.
 */
internal class OwnerFacts(public val isData: Boolean, public val kind: KDeclKind) {
    companion {
        internal val NONE: OwnerFacts = OwnerFacts(isData = false, kind = KDeclKind.CLASS)
    }
}

/**
 * Maps `KmFunction`/`KmProperty` onto `kettle-model`'s `KFunctionDecl`/`KPropertyDecl`, structurally
 * mirroring `IrModuleExtractor.extractFunction`/`extractProperty` -- with fewer eligibility filters than
 * the IR path: `KmClass.functions`/`.properties` list only declared members (no fake-override filter
 * needed), and accessors live on `KmProperty.getter`/`.setter` rather than as separate entries (nothing to
 * double-count). `MemberKind.DELEGATION` (kotlinc's real interface-delegation forwarders, compiled with
 * bodies on the delegating class) is extracted like an ordinary declaration, with a delegated property
 * marked `isOverride`, as on the IR path.
 *
 * Kotlin's synthesized data-class members are filtered by [isSynthesizedMember] purely by `MemberKind`:
 * every Kotlin-generated member reads `MemberKind.SYNTHESIZED`, while a user override reads
 * `MemberKind.DECLARATION` -- unlike `IrModuleExtractor`'s name/origin heuristic, this needs neither, since
 * the metadata surface's own `MemberKind` already answers the question. Enum statics need no filter at
 * all -- they never appear in an enum's own `KmClass.functions`/`.properties`.
 *
 * `jvmOwnerInternalName` is passed in by the caller as the one authoritative source; [extractProperty] and
 * [extractFunction] derive the JVM name fields straight off the `KmProperty`/`KmFunction` argument already
 * in hand, via `JvmSignatureFacts.kt`'s extension facts -- never an ASM scan, never a name heuristic.
 */
internal class MetadataMemberExtractor(types: MetadataTypeMapper, private val diagnostics: MetadataDiagnostics) :
    MetadataTypeMapper by types {
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation, scope: TypeParameterScope)
    internal fun extractFunction(
        fn: KmFunction,
        ownerInternalName: JvmInternalName,
        owner: OwnerFacts = OwnerFacts.NONE,
        hostBytes: () -> ByteArray? = { null },
        classBytes: (JvmInternalName) -> ByteArray? = { null },
        syntheticMethods: Set<String> = emptySet(),
    ): KFunctionDecl? = when (fn.kind) {
        MemberKind.FAKE_OVERRIDE ->
            diagnostics
                .skip(NES(fn.name), "MemberKind.${fn.kind} function, not a declared member")

        // A `@Deprecated(level = HIDDEN)` function: no caller can name it, and it can share a name with the visible one.
        else if (fn.jvmMethodKey in syntheticMethods) -> null

        else if (isSynthesizedMember(fn.kind, owner)) -> {
            // Kotlin's own synthesized data-class member (copy/componentN/equals/hashCode/toString) --
            // expected, not a refusal: dropped silently, exactly as
            // IrModuleExtractor.isSynthesizedDataClassMember drops it, never touching `diagnostics`.
            null
        }

        else -> {
            // Push BEFORE mapping the return/value/receiver/context types, exactly as the numeric-id scope
            // stack requires: this function's own type parameters (if any) must be resolvable while mapping its
            // own signature.
            context(scope.push(fn.typeParameters)) {
                // metadata's `valueParameters` already excludes the receiver/context parameters (they are separate,
                // first-class fields) -- unlike IR's flat `parameters` list, no `IrParameterKind` partition is
                // needed.
                val takenNames = fn.valueParameters.map { it.name } + fn.contextParameters.map { it.name }
                val returnType = fn.returnType.toKotlin().let { rt ->
                    // A plain function returns its primitive as a primitive, so a box return descriptor means it
                    // overrides a generic `T` member (`IntIterator.next`), whether declared or delegated.
                    if (returnsOwnBox(fn.returnType, fn.erasedDescriptor)) {
                        rt.copy(overridesPrimitiveGenericSupertypeMember = true)
                    } else {
                        rt
                    }
                }
                val capturedSuperclasses = fn.reifiedCapturedSuperclasses(hostBytes, classBytes)
                val delegateDescriptor = fn.reifiedDelegateDescriptor(hostBytes)
                KFunctionDecl(
                    name = NES(fn.name),
                    returnType = returnType,
                    typeParameters = fn.typeParameters.map { it.toKotlin() },
                    valueParameters = fn.valueParameters.map { it.toKotlin() },
                    extensionReceiver = fn.receiverParameterType?.let { receiverType ->
                        KValueParam(name = NES(receiverName(takenNames)), type = receiverType.toKotlin())
                    },
                    // Named, Kotlin 2.2+ metadata (`KmFunction.contextParameters`) -- unlike the receiver, these are
                    // named at the metadata level already, matching IR's own behavior exactly, so no synthesis is
                    // needed here. The older, unnamed `KmFunction.contextReceiverTypes` fallback is deliberately not
                    // wired: kotlin-metadata-jvm 2.4.0's own KDoc on that field says it "is no longer being read or
                    // written" -- it is permanently empty on this pinned version, and any legacy unnamed context
                    // receiver is already represented as a "_"-named entry inside `contextParameters` itself (same
                    // KDoc). Reading it would be untestable dead code.
                    contextParameters = fn.contextParameters.map { it.toKotlin() },
                    hasParameterClause = true,
                    isAbstract = fn.modality == Modality.ABSTRACT,
                    isFinal = fn.modality == Modality.FINAL,
                    visibility = fn.visibility.toKotlin(),
                    location = location,
                    jvmOwnerInternalName = ownerInternalName,
                    isOperator = fn.isOperator,
                    isSuspend = fn.isSuspend,
                    jvmMethodName = fn.jvmName?.takeIf { it.toString() != fn.name },
                    hostHoldsReifiedMarker = fn.hostHoldsReifiedMarker(hostBytes),
                    reifiedMarkersAreSimple =
                        delegateDescriptor != null || fn.reifiedMarkersAreSimple(hostBytes, classBytes),
                    reifiedDelegateDescriptor = delegateDescriptor,
                    reifiedKTypeParameterNames =
                        (fn.reifiedTypeOfParameters(hostBytes, classBytes) + capturedSuperclasses.keys).distinct(),
                    reifiedCapturedSuperclasses = capturedSuperclasses,
                )
            }
        }
    }

    /** Only a function with a `reified` type parameter needs the host bytes; `null` when they cannot be read. */
    private fun KmFunction.hostHoldsReifiedMarker(hostBytes: () -> ByteArray?): Boolean? = nullable {
        assume(typeParameters.any { it.isReified })
        val bytes = hostBytes().nn()
        val name = jvmName.nn()
        val descriptor = erasedDescriptor.nn()
        AsmClassFacts.hostHoldsReifiedMarker(bytes, name, descriptor).nn()
    }

    /** The metadata-front-end half of [KFunctionDecl.reifiedKTypeParameterNames]; empty when the host bytes cannot be read. */
    private fun KmFunction.reifiedTypeOfParameters(
        hostBytes: () -> ByteArray?,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): List<NonEmptyString> = nullable {
        assume(typeParameters.any { it.isReified })
        val bytes = hostBytes().nn()
        val name = jvmName.nn()
        val descriptor = erasedDescriptor.nn()
        AsmClassFacts.reifiedTypeOfParameters(bytes, name, descriptor, classBytes)
    }.orEmpty()

    /** The overload that a reified suspend host only delegates to; see [ReifiedDelegation]. */
    private fun KmFunction.reifiedDelegateDescriptor(hostBytes: () -> ByteArray?): Descriptor? = nullable {
        assume(typeParameters.any { it.isReified } && isSuspend)
        val bytes = hostBytes().nn()
        val name = jvmName.nn()
        val descriptor = erasedDescriptor.nn()
        ReifiedDelegation.overloadOf(bytes, name, descriptor).nn()
    }

    /** The metadata-front-end half of [KFunctionDecl.reifiedMarkersAreSimple]; `false` when the host bytes cannot be read. */
    private fun KmFunction.reifiedMarkersAreSimple(
        hostBytes: () -> ByteArray?,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): Boolean = nullable {
        assume(typeParameters.any { it.isReified })
        val bytes = hostBytes().nn()
        val name = jvmName.nn()
        val descriptor = erasedDescriptor.nn()
        AsmClassFacts.reifiedMarkersAreSimple(
            bytes,
            name,
            descriptor,
            capturableTypeVariables = typeParameters.filter { it.isReified }.mapTo(mutableSetOf()) { it.name },
            classBytes = classBytes,
        )
    } ?: false

    /**
     * The superclass of the object expression, by reified parameter, that the host reads the type back from
     * (`object : TypeReference<T>() {}`). Each such parameter takes `KTypeOf` evidence like a `typeOf` parameter.
     * Empty unless every reified parameter is captured, and when the host bytes cannot be read.
     */
    private fun KmFunction.reifiedCapturedSuperclasses(
        hostBytes: () -> ByteArray?,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): Map<NonEmptyString, NonEmptyString> = nullable {
        assume(typeParameters.any { it.isReified })
        val bytes = hostBytes().nn()
        val name = jvmName.nn()
        val descriptor = erasedDescriptor.nn()
        val reified = typeParameters.filter { it.isReified }.map { it.name.toNonEmpty() }
        AsmClassFacts.reifiedCaptureParameters(bytes, name, descriptor, reified, classBytes)
    }.orEmpty()

    /**
     * An ordinary property becomes a [KPropertyDecl]; an extension property becomes the accessor functions it
     * compiles to (see [extensionPropertyAccessors]). A contextual property that is not an extension is skipped:
     * its real compiled getter takes extra leading arguments a plain property cannot represent, a
     * `NoSuchMethodError` waiting to happen for a Scala consumer, so it degrades safely instead of silently
     * mis-mapping.
     */
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation, scope: TypeParameterScope)
    internal fun extractProperty(
        property: KmProperty,
        ownerInternalName: JvmInternalName,
        owner: OwnerFacts = OwnerFacts.NONE,
    ): PropertyExtraction {
        if (!isDeclaredAndRepresentable(property, owner)) return PropertyExtraction()
        val receiver = property.receiverParameterType
            ?: return PropertyExtraction(properties = [extractOrdinaryProperty(property, ownerInternalName)])
        return PropertyExtraction(
            functions = extractExtensionAccessors(property, receiver, ownerInternalName).orEmpty(),
        )
    }

    /** False, with a diagnostic when it is a refusal, for a property that is not a declared member or declares
     *  context parameters without an extension receiver, and silently for a Kotlin-synthesized one. */
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation)
    private fun isDeclaredAndRepresentable(property: KmProperty, owner: OwnerFacts): Boolean {
        val refusal = when {
            property.receiverParameterType == null && property.contextParameters.isNotEmpty() ->
                "contextual property (has context parameters) is not representable here"

            property.kind == MemberKind.FAKE_OVERRIDE -> "MemberKind.${property.kind} property, not a declared member"

            else -> null
        }
        if (refusal != null) {
            diagnostics.skip(NES(property.name), refusal)
            return false
        }
        // A data class's own properties are plain declared vals, and an enum's `entries` never surfaces in
        // `KmClass.properties` at all, so a synthesized property is unexercised in practice -- dropped
        // for symmetry with extractFunction's own filter, to degrade safely rather than silently mis-map.
        return !isSynthesizedMember(property.kind, owner)
    }

    /** The getter, and for a `var` the setter, an extension property compiles to; null (with a diagnostic) when
     *  the metadata does not name a compiled accessor, since a name is never recomputed. */
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun extractExtensionAccessors(
        property: KmProperty,
        receiver: KmType,
        ownerInternalName: JvmInternalName,
    ): List<KFunctionDecl>? {
        val getterName = property.getterName
            ?: return diagnostics.skip(NES(property.name), "extension property has no getter signature in its metadata")
        val setterName = property.setterName.takeIf { property.isVar }
        if (property.isVar && setterName == null) {
            return diagnostics.skip(NES(property.name), "extension property has no setter signature in its metadata")
        }
        return context(scope.push(property.typeParameters)) {
            extensionPropertyAccessors(
                name = NES(property.name),
                receiver = KValueParam(name = NES(RECEIVER_BASE_NAME), type = receiver.toKotlin()),
                typeParameters = property.typeParameters.map { it.toKotlin() },
                contextParameters = property.contextParameters.map { it.toKotlin() },
                type = property.returnType.toKotlin(),
                getterJvmName = getterName,
                setterJvmName = setterName,
                isAbstract = property.modality == Modality.ABSTRACT,
                isFinal = property.modality == Modality.FINAL,
                visibility = property.visibility.toKotlin(),
                location = location,
                jvmOwnerInternalName = ownerInternalName,
            )
        }
    }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun extractOrdinaryProperty(property: KmProperty, ownerInternalName: JvmInternalName): KPropertyDecl {
        val getterDescriptor = property.getterSignature?.descriptor?.toDescriptor()
        // A `var` keeps its unboxed accessors beside a boxed bridge, so only a read-only property is told by its getter.
        val boxedReturn = (property.kind == MemberKind.DELEGATION || !property.isVar) &&
            returnsOwnBox(property.returnType, getterDescriptor)
        val type = property.returnType.toKotlin().let { t ->
            if (boxedReturn) t.copy(overridesPrimitiveGenericSupertypeMember = true) else t
        }
        return KPropertyDecl(
            name = NES(property.name),
            type = type,
            // An internal setter is compiled under a mangled name that a consumer cannot call.
            isMutable = property.isVar && property.setter?.visibility != Visibility.INTERNAL,
            isAbstract = property.modality == Modality.ABSTRACT,
            isFinal = property.modality == Modality.FINAL,
            visibility = property.visibility.toKotlin(),
            location = location,
            jvmOwnerInternalName = ownerInternalName,
            jvmGetterName = property.getterName?.let(::instanceGetterName),
            jvmFieldName = property.fieldName,
            isOverride = property.kind == MemberKind.DELEGATION,
        )
    }

    /**
     * A value class compiles a member property getter to a static `getX-impl` helper (plus an instance `getX` for an
     * override). The helper's name is not what Scala calls the accessor and, hyphen included, is mangled to
     * `getX$minusimpl` by scalac, a method the class does not declare; the instance accessor keeps the bare name.
     */
    private fun instanceGetterName(getterName: NonEmptyString): NonEmptyString =
        getterName.toString().takeIf { it.endsWith("-impl") }?.let { NES(it.removeSuffix("-impl")) } ?: getterName

    /**
     * The name Kettle gives an extension receiver in emitted TASTY — mirrors
     * `IrModuleExtractor.receiverName`'s collision-avoidance rule (`_` appended as many times as needed to
     * avoid colliding with [takenNames]), minus the "reuse a legal IR name" branch that has no metadata
     * equivalent (see [RECEIVER_BASE_NAME]'s own KDoc).
     */
    private fun receiverName(takenNames: List<String>): String =
        generateSequence(RECEIVER_BASE_NAME) { it + "_" }.first { it !in takenNames }

    /** True when [descriptor]'s return is the JVM box of [type]'s own non-null primitive classifier (`kotlin/Int`
     *  returned as `Ljava/lang/Integer;`): kotlinc boxes a member that overrides a generic `T` or nullable return,
     *  and the metadata descriptor is what it actually compiled -- including for classfile-less built-in
     *  supertypes (`List`, `Function1`) where no interface signature can be read. */
    private fun returnsOwnBox(type: KmType, descriptor: Descriptor?): Boolean = holds {
        assume(descriptor != null && !type.isNullable)
        val classifier = (type.classifier as? KmClassifier.Class)?.name.nn()
        val box = PRIMITIVE_BOX_DESCRIPTORS[classifier].nn()
        descriptor.endsWith(")$box")
    }

    /**
     * Filter decision: kind-based. A data class's own `copy`/`componentN`/`equals`/`hashCode`/`toString`
     * all read `MemberKind.SYNTHESIZED` on the pinned `kotlin-metadata-jvm 2.4.0`; a user override reads
     * `MemberKind.DECLARATION`. This is strictly simpler than `IrModuleExtractor.isSynthesizedDataClassMember`
     * (which must name-match `copy`/`componentN` unconditionally, since IR does not distinguish them from a
     * user override any other way, and origin-check `equals`/`hashCode`/`toString`) — the metadata surface's
     * own `MemberKind` already carries the answer both signals exist to approximate on the IR side, so no
     * name heuristic is needed here at all.
     *
     * `owner.kind` is intentionally not read: an enum's `values`/`valueOf`/`entries` never appear in
     * `KmClass.functions`/`.properties` in the first place — there is nothing on the metadata surface for an
     * enum-kind branch to filter.
     */
    private fun isSynthesizedMember(kind: MemberKind, owner: OwnerFacts): Boolean =
        owner.isData && kind == MemberKind.SYNTHESIZED
}
