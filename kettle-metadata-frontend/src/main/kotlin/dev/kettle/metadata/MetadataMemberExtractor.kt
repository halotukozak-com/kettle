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
 * RELATIVE to an owner kind, exactly as `IrModuleExtractor`'s own `parent as? IrClass` check is. A top-level
 * file-facade caller (no owning class) uses [NONE] — a facade can never be a data class or an enum, so its
 * members are never eligible for this filter. [kind] is carried for symmetry with the IR-side check (which
 * inspects both `IrClass.isData` and `ClassKind.ENUM_CLASS`) even though, per the measured finding below, no
 * branch of [isSynthesizedMember] currently reads it — an enum's own `KmClass.functions`/`.properties` never
 * contains a synthesized entry to filter (21-01-SUMMARY.md, MEASURED).
 */
data class OwnerFacts(val isData: Boolean, val kind: KDeclKind) {
    companion object {
        val NONE = OwnerFacts(isData = false, kind = KDeclKind.CLASS)
    }
}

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
 * - **Kotlin's synthesized data-class members**: filtered by [isSynthesizedMember], per 21-01-SUMMARY.md's
 *   own recorded `FILTER DECISION: kind-based` — MEASURED against the real `kettle.dataenum.Money`/`Circle`
 *   fixtures: every Kotlin-generated data-class member (`copy`/`component1`/`component2`/`equals`/`hashCode`/
 *   `toString`) reads `MemberKind.SYNTHESIZED`, while `Ratio`'s user-overridden `toString` reads
 *   `MemberKind.DECLARATION` — the decisive discriminator. Unlike `IrModuleExtractor.isSynthesizedDataClassMember`
 *   (which name-matches `copy`/`componentN` unconditionally and origin-checks `equals`/`hashCode`/`toString`),
 *   this filter is PURELY kind-based: no name heuristic, no origin string, because the metadata surface's own
 *   `MemberKind` already answers the question the IR path needs two different signals for. **Enum statics need
 *   NO filter at all**: a second, unanticipated MEASURED finding — `values`/`valueOf`/`entries` never appear in
 *   an enum's own `KmClass.functions`/`.properties` AT ALL (`kettle.dataenum.Palette`/`Suit`, both measured
 *   empty besides `Palette`'s own user-declared `label`, which correctly reads `DECLARATION`) — there is
 *   nothing synthesized on the metadata surface for an enum's own `KmClass` to filter out.
 *
 * `jvmOwnerInternalName` is passed in by the caller (the class's own JVM internal name) — the ONE
 * authoritative source for that field. Phase 38 (COMPANION-01/COMPANION-02) is the "future
 * runtime-backing-forwarder caller" this class's own KDoc once only anticipated: [extractProperty] and
 * [extractFunction] now derive [KPropertyDecl.jvmGetterName]/[KPropertyDecl.jvmFieldName]/
 * [KFunctionDecl.jvmMethodName] straight off the `KmProperty`/`KmFunction` argument already in hand, via
 * [JvmSignatureFacts] — never an ASM scan, never a name heuristic.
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
        owner: OwnerFacts = OwnerFacts.NONE,
    ): KFunctionDecl? {
        if (fn.kind == MemberKind.FAKE_OVERRIDE || fn.kind == MemberKind.DELEGATION) {
            diagnostics.skip(fn.name, "MemberKind.${fn.kind} function, not a declared member", location)
            return null
        }
        if (isSynthesizedMember(fn.kind, owner)) {
            // Kotlin's own synthesized data-class member (copy/componentN/equals/hashCode/toString) --
            // EXPECTED, not a refusal: dropped SILENTLY, exactly as IrModuleExtractor.isSynthesizedDataClassMember
            // drops it, never touching `diagnostics` (a synthesized member is not a "skip with warning" case --
            // see this class's own KDoc, MEASURED against 21-01's fixture).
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
            jvmMethodName = JvmSignatureFacts.jvmName(fn)?.takeIf { it != fn.name },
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
        owner: OwnerFacts = OwnerFacts.NONE,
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
        if (isSynthesizedMember(property.kind, owner)) {
            // No Phase-21 fixture measures a synthesized data-class OR enum PROPERTY (21-01-SUMMARY.md: Money/
            // Ratio's own properties are plain declared vals; an enum's `entries` never surfaces in
            // `KmClass.properties` at all) -- this branch is therefore unexercised on any real fixture today,
            // but implemented for symmetry with extractFunction's own filter and to degrade safely, not
            // silently mis-map, should a future fixture ever measure otherwise.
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
            jvmGetterName = JvmSignatureFacts.getterName(property),
            jvmFieldName = JvmSignatureFacts.fieldName(property),
        )
    }

    /**
     * The name Kettle gives an extension receiver in emitted TASTY — mirrors
     * `IrModuleExtractor.receiverName`'s collision-avoidance rule (`_` appended as many times as needed to
     * avoid colliding with [takenNames]), minus the "reuse a legal IR name" branch that has no metadata
     * equivalent (see [RECEIVER_BASE_NAME]'s own KDoc).
     */
    private fun receiverName(takenNames: List<String>): String = generateSequence(RECEIVER_BASE_NAME) { it + "_" }.first { it !in takenNames }

    /**
     * **FILTER DECISION: kind-based** (21-01-SUMMARY.md, MEASURED against the real `kettle.dataenum.*`
     * fixture) — a data class's own `copy`/`componentN`/`equals`/`hashCode`/`toString` all read
     * `MemberKind.SYNTHESIZED` on the pinned `kotlin-metadata-jvm 2.4.0`; a user override (`Ratio.toString`)
     * reads `MemberKind.DECLARATION`. This is strictly simpler than `IrModuleExtractor.isSynthesizedDataClassMember`
     * (which must NAME-match `copy`/`componentN` unconditionally, since IR does not distinguish them from a
     * user override any other way, and ORIGIN-check `equals`/`hashCode`/`toString`) — the metadata surface's
     * own `MemberKind` already carries the answer both signals exist to approximate on the IR side, so no
     * name heuristic is needed here at all.
     *
     * `owner.kind` is intentionally NOT read: an enum's `values`/`valueOf`/`entries` never appear in
     * `KmClass.functions`/`.properties` in the first place (measured on both `Palette`, which has a bodied
     * entry and a user-declared member, and the minimal `Suit`) — there is nothing on the metadata surface for
     * an enum-kind branch to filter.
     */
    private fun isSynthesizedMember(
        kind: MemberKind,
        owner: OwnerFacts,
    ): Boolean = owner.isData && kind == MemberKind.SYNTHESIZED
}
