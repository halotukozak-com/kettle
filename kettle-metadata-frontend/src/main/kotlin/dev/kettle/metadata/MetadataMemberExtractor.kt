package dev.kettle.metadata

import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KValueParam
import kotlin.metadata.KmFunction
import kotlin.metadata.KmProperty
import kotlin.metadata.MemberKind
import kotlin.metadata.Modality
import kotlin.metadata.isOperator
import kotlin.metadata.isVar
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

/** The synthesized name Kettle gives an extension receiver — mirrors `IrModuleExtractor.RECEIVER_BASE_NAME`
 * exactly. Unlike the IR path (which occasionally reuses a legal-identifier IR name, e.g. when it is not the
 * compiler-internal `<this>` synthetic), metadata carries NO receiver name at all — only its type
 * (`KmFunction.receiverParameterType`) — so this base name is ALWAYS synthesized here, never reused. */
private const val RECEIVER_BASE_NAME = "self"

/**
 * The owning class's facts [isSynthesizedMember] needs — Kotlin's synthesized members are only synthesized
 * relative to an owner kind, exactly as `IrModuleExtractor`'s own `parent as? IrClass` check is. A top-level
 * file-facade caller (no owning class) uses [NONE] — a facade can never be a data class or an enum, so its
 * members are never eligible for this filter. [kind] is carried for symmetry with the IR-side check (which
 * inspects both `IrClass.isData` and `ClassKind.ENUM_CLASS`) even though no branch of [isSynthesizedMember]
 * currently reads it — an enum's own `KmClass.functions`/`.properties` never contains a synthesized entry
 * to filter.
 */
data class OwnerFacts(
    val isData: Boolean,
    val kind: KDeclKind,
) {
    companion object {
        val NONE = OwnerFacts(isData = false, kind = KDeclKind.CLASS)
    }
}

/**
 * Maps `KmFunction`/`KmProperty` onto `kettle-model`'s `KFunctionDecl`/`KPropertyDecl`, structurally
 * mirroring `IrModuleExtractor.extractFunction`/`extractProperty` — with fewer eligibility filters than the
 * IR path, each documented below with why:
 *
 * - **Fake overrides**: no filter needed — `KmClass.functions`/`KmClass.properties` list only declared
 *   members.
 * - **Property accessors**: no filter needed — accessors are never separate entries in `KmClass.functions`;
 *   they live on `KmProperty.getter`/`.setter` instead, so there is nothing to double-count.
 * - **`MemberKind.FAKE_OVERRIDE`/`DELEGATION`**: skipped defensively even though the metadata-level list is
 *   already declared-only.
 * - **Kotlin's synthesized data-class members**: filtered by [isSynthesizedMember], purely by
 *   `MemberKind`: every Kotlin-generated data-class member (`copy`/`component1`/`component2`/`equals`/
 *   `hashCode`/`toString`) reads `MemberKind.SYNTHESIZED`, while a user-overridden `toString` reads
 *   `MemberKind.DECLARATION` — the decisive discriminator. Unlike
 *   `IrModuleExtractor.isSynthesizedDataClassMember` (which name-matches `copy`/`componentN`
 *   unconditionally and origin-checks `equals`/`hashCode`/`toString`), this filter needs no name heuristic
 *   and no origin string, because the metadata surface's own `MemberKind` already answers the question.
 *   **Enum statics need no filter at all**: `values`/`valueOf`/`entries` never appear in an enum's own
 *   `KmClass.functions`/`.properties` at all — there is nothing synthesized on the metadata surface for an
 *   enum's own `KmClass` to filter out.
 *
 * `jvmOwnerInternalName` is passed in by the caller (the class's own JVM internal name) — the one
 * authoritative source for that field. [extractProperty] and [extractFunction] derive
 * [KPropertyDecl.jvmGetterName]/[KPropertyDecl.jvmFieldName]/[KFunctionDecl.jvmMethodName] straight off the
 * `KmProperty`/`KmFunction` argument already in hand, via [JvmSignatureFacts] — never an ASM scan, never a
 * name heuristic.
 */
class MetadataMemberExtractor(
    private val types: MetadataTypeMapper,
    private val diagnostics: MetadataDiagnostics,
) {
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation, scope: TypeParameterScope)
    fun extractFunction(
        fn: KmFunction,
        ownerInternalName: String,
        owner: OwnerFacts = OwnerFacts.NONE,
    ): KFunctionDecl? =
        types.run {
            if (fn.kind == MemberKind.FAKE_OVERRIDE || fn.kind == MemberKind.DELEGATION) {
                diagnostics.skip(fn.name, "MemberKind.${fn.kind} function, not a declared member")
                null
            } else {
                if (isSynthesizedMember(fn.kind, owner)) {
                    // Kotlin's own synthesized data-class member (copy/componentN/equals/hashCode/toString) --
                    // expected, not a refusal: dropped silently, exactly as
                    // IrModuleExtractor.isSynthesizedDataClassMember drops it, never touching `diagnostics`.
                    null
                } else {
                    // Push BEFORE mapping the return/value/receiver/context types, exactly as the numeric-id scope
                    // stack requires: this function's own type parameters (if any) must be resolvable while mapping its
                    // own signature.
                    context(scope.push(fn.typeParameters)) {
                        // metadata's `valueParameters` already excludes the receiver/context parameters (they are separate,
                        // first-class fields) -- unlike IR's flat `parameters` list, no `IrParameterKind` partition is
                        // needed, so `skippedParameterKinds` stays empty (trivial, as today).
                        val takenNames = fn.valueParameters.map { it.name } + fn.contextParameters.map { it.name }
                        KFunctionDecl(
                            name = fn.name,
                            returnType = fn.returnType.toK(),
                            typeParameters = fn.typeParameters.map { it.toK() },
                            valueParameters = fn.valueParameters.map { it.toK() },
                            extensionReceiver =
                                fn.receiverParameterType?.let { receiverType ->
                                    KValueParam(
                                        name = receiverName(takenNames),
                                        type = receiverType.toK(),
                                    )
                                },
                            // Named, Kotlin 2.2+ metadata (`KmFunction.contextParameters`) -- unlike the receiver, these are
                            // named at the metadata level already, matching IR's own behavior exactly, so no synthesis is
                            // needed here. The older, unnamed `KmFunction.contextReceiverTypes` fallback is deliberately not
                            // wired: kotlin-metadata-jvm 2.4.0's own KDoc on that field says it "is no longer being read or
                            // written" -- it is permanently empty on this pinned version, and any legacy unnamed context
                            // receiver is already represented as a "_"-named entry inside `contextParameters` itself (same
                            // KDoc). Reading it would be untestable dead code.
                            contextParameters = fn.contextParameters.map { it.toK() },
                            hasParameterClause = true,
                            isAbstract = fn.modality == Modality.ABSTRACT,
                            visibility = fn.visibility.toK(),
                            skippedParameterKinds = emptyList(),
                            location = location,
                            jvmOwnerInternalName = ownerInternalName,
                            isOperator = fn.isOperator,
                            jvmMethodName = JvmSignatureFacts.jvmName(fn)?.takeIf { it != fn.name },
                        )
                    }
                }
            }
        }

    /**
     * Kotlin extension properties and contextual properties are skipped here, mirroring
     * `IrProperty.hasExtensionReceiver()`/`hasContextParameters()`: the real compiled JVM getter takes extra
     * leading arguments a plain `KPropertyDecl` cannot represent — a `NoSuchMethodError` waiting to happen
     * for a Scala consumer. This guard exists so an unrepresentable construct degrades safely instead of
     * silently mis-mapping.
     */
    @OptIn(ExperimentalContextParameters::class)
    context(location: KSourceLocation, scope: TypeParameterScope)
    fun extractProperty(
        property: KmProperty,
        ownerInternalName: String,
        owner: OwnerFacts = OwnerFacts.NONE,
    ): KPropertyDecl? =
        types.run {
            return if (property.receiverParameterType != null) {
                diagnostics.skip(
                    property.name,
                    "extension property (has a receiver type) is not representable here",
                )
                null
            } else if (property.contextParameters.isNotEmpty()) {
                diagnostics.skip(
                    property.name,
                    "contextual property (has context parameters) is not representable here",
                )
                null
            } else if (property.kind == MemberKind.FAKE_OVERRIDE || property.kind == MemberKind.DELEGATION) {
                diagnostics.skip(property.name, "MemberKind.${property.kind} property, not a declared member")
                null
            } else if (isSynthesizedMember(property.kind, owner)) {
                // A data class's own properties are plain declared vals, and an enum's `entries` never
                // surfaces in `KmClass.properties` at all, so this branch is unexercised in practice -- kept
                // for symmetry with extractFunction's own filter, to degrade safely rather than silently
                // mis-map if a synthesized property ever does appear.
                null
            } else {
                KPropertyDecl(
                    name = property.name,
                    type = property.returnType.toK(),
                    isMutable = property.isVar,
                    isAbstract = property.modality == Modality.ABSTRACT,
                    visibility = property.visibility.toK(),
                    location = location,
                    jvmOwnerInternalName = ownerInternalName,
                    jvmGetterName = JvmSignatureFacts.getterName(property),
                    jvmFieldName = JvmSignatureFacts.fieldName(property),
                )
            }
        }

    /**
     * The name Kettle gives an extension receiver in emitted TASTY — mirrors
     * `IrModuleExtractor.receiverName`'s collision-avoidance rule (`_` appended as many times as needed to
     * avoid colliding with [takenNames]), minus the "reuse a legal IR name" branch that has no metadata
     * equivalent (see [RECEIVER_BASE_NAME]'s own KDoc).
     */
    private fun receiverName(takenNames: List<String>): String =
        generateSequence(RECEIVER_BASE_NAME) { it + "_" }.first { it !in takenNames }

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
    private fun isSynthesizedMember(
        kind: MemberKind,
        owner: OwnerFacts,
    ): Boolean = owner.isData && kind == MemberKind.SYNTHESIZED
}
