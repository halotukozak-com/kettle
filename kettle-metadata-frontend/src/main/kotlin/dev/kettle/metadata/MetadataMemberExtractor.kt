package dev.kettle.metadata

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
 * Maps `KmFunction`/`KmProperty` onto `kettle-model`'s `KFunctionDecl`/`KPropertyDecl`, one literal
 * structural mirror of `IrModuleExtractor.extractFunction`/`extractProperty` (20-03-PLAN.md) — with FEWER
 * eligibility filters than the IR path, each documented below with why:
 *
 * - **Fake overrides**: no filter needed — `KmClass.functions`/`KmClass.properties` list only DECLARED
 *   members (19-SPIKE-VERDICT.md §4, MEASURED).
 * - **Property accessors**: no filter needed — accessors are never separate entries in `KmClass.functions`;
 *   they live on `KmProperty.getter`/`.setter` instead, so there is nothing to double-count.
 * - **`MemberKind.FAKE_OVERRIDE`/`DELEGATION`**: skipped defensively even though the metadata-level list is
 *   already declared-only (belt-and-braces, cheap, harmless for this phase's fixtures).
 * - **Kotlin's synthesized data-class members / enum statics**: deliberately NOT filtered here — Phase 20's
 *   fixture set contains no data class or enum (20-CONTEXT.md), so writing an untested name-heuristic filter
 *   now risks a silent, unverified divergence from `IrModuleExtractor`'s own rule. Whether
 *   `MemberKind.SYNTHESIZED` improves on the IR path's pure NAME-match heuristic is 20-RESEARCH.md's Open
 *   Question 1 — DEFERRED to Phase 21, which actually has a data class/enum fixture to measure against.
 *
 * `jvmOwnerInternalName` is passed in by the caller (the class's own JVM internal name) — the ONE
 * authoritative source for that field. The real erased descriptor and any `@JvmName`/mangled JVM member name
 * are NOT read here: they come off the metadata signature objects via [JvmSignatureFacts.erasedDescriptor]/
 * [JvmSignatureFacts.jvmName] (plan 20-02) when a future runtime-backing-forwarder caller needs them — never
 * an ASM scan, and not currently consumed by `KFunctionDecl`/`KPropertyDecl` themselves (neither type carries
 * a per-member JVM name field beyond `jvmOwnerInternalName`).
 */
class MetadataMemberExtractor(
    private val types: MetadataTypeMapper,
    private val diagnostics: MetadataDiagnostics,
) {
    @OptIn(ExperimentalContextParameters::class)
    fun extractFunction(
        fn: KmFunction,
        ownerInternalName: String,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KFunctionDecl? {
        if (fn.kind == MemberKind.FAKE_OVERRIDE || fn.kind == MemberKind.DELEGATION) {
            diagnostics.skip(fn.name, "MemberKind.${fn.kind} function, not a declared member", location)
            return null
        }
        // Push BEFORE mapping the return/value/receiver/context types, exactly as the numeric-id scope
        // stack requires: this function's own type parameters (if any) must be resolvable while mapping its
        // own signature.
        val methodScope = scope.push(fn.typeParameters)
        // metadata's `valueParameters` already excludes the receiver/context parameters (they are separate,
        // first-class fields) -- unlike IR's flat `parameters` list, no `IrParameterKind` partition is
        // needed, so `skippedParameterKinds` stays empty (trivial, as today).
        val takenNames = fn.valueParameters.map { it.name } + fn.contextParameters.map { it.name }
        return KFunctionDecl(
            name = fn.name,
            returnType = types.toKTypeRef(fn.returnType, methodScope, location),
            typeParameters = fn.typeParameters.map { types.toKTypeParam(it, methodScope, location) },
            valueParameters = fn.valueParameters.map { types.toKValueParam(it, methodScope, location) },
            extensionReceiver =
                fn.receiverParameterType?.let { receiverType ->
                    KValueParam(
                        name = receiverName(takenNames),
                        type = types.toKTypeRef(receiverType, methodScope, location),
                    )
                },
            // NAMED, Kotlin 2.2+ metadata (`KmFunction.contextParameters`) -- unlike the receiver, these ARE
            // named at the metadata level already, matching IR's own behavior exactly, so no synthesis is
            // needed here. The older, UNNAMED `KmFunction.contextReceiverTypes` fallback 20-RESEARCH.md's
            // "read both" note anticipated is NOT wired: kotlin-metadata-jvm 2.4.0's own KDoc on that field
            // says it "is no longer being read or written" -- it is permanently empty on this pinned version,
            // and any legacy unnamed context receiver is ALREADY represented as a "_"-named entry inside
            // `contextParameters` itself (same KDoc). Reading it would be untestable dead code.
            contextParameters = fn.contextParameters.map { types.toKValueParam(it, methodScope, location) },
            hasParameterClause = true,
            isAbstract = fn.modality == Modality.ABSTRACT,
            visibility = types.toKVisibility(fn.visibility),
            skippedParameterKinds = emptyList(),
            location = location,
            jvmOwnerInternalName = ownerInternalName,
            isOperator = fn.isOperator,
        )
    }

    /**
     * Kotlin extension PROPERTIES and contextual properties are skipped here, mirroring
     * `IrProperty.hasExtensionReceiver()`/`hasContextParameters()` for the same measured reason: the real
     * compiled JVM getter takes extra leading arguments a plain `KPropertyDecl` cannot represent — a
     * `NoSuchMethodError` waiting to happen for a Scala consumer. Phase 20's fixture set has neither
     * construct (20-CONTEXT.md); this guard exists so a future fixture degrades safely instead of silently
     * mis-mapping.
     */
    @OptIn(ExperimentalContextParameters::class)
    fun extractProperty(
        property: KmProperty,
        ownerInternalName: String,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KPropertyDecl? {
        if (property.receiverParameterType != null) {
            diagnostics.skip(property.name, "extension property (has a receiver type) is not representable here", location)
            return null
        }
        if (property.contextParameters.isNotEmpty()) {
            diagnostics.skip(property.name, "contextual property (has context parameters) is not representable here", location)
            return null
        }
        if (property.kind == MemberKind.FAKE_OVERRIDE || property.kind == MemberKind.DELEGATION) {
            diagnostics.skip(property.name, "MemberKind.${property.kind} property, not a declared member", location)
            return null
        }
        return KPropertyDecl(
            name = property.name,
            type = types.toKTypeRef(property.returnType, scope, location),
            isMutable = property.isVar,
            isAbstract = property.modality == Modality.ABSTRACT,
            visibility = types.toKVisibility(property.visibility),
            location = location,
            jvmOwnerInternalName = ownerInternalName,
        )
    }

    /**
     * The name Kettle gives an extension receiver in emitted TASTY — mirrors
     * `IrModuleExtractor.receiverName`'s collision-avoidance rule (`_` appended as many times as needed to
     * avoid colliding with [takenNames]), minus the "reuse a legal IR name" branch that has no metadata
     * equivalent (see [RECEIVER_BASE_NAME]'s own KDoc).
     */
    private fun receiverName(takenNames: List<String>): String = generateSequence(RECEIVER_BASE_NAME) { it + "_" }.first { it !in takenNames }
}
