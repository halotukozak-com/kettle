@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("RuntimeBackingSpecBuildersKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Accessor
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CaseClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CopyOverload
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CtorDefaultForward
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DefaultForward
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridgeRoot
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.EnumClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ErasureOverloadRoot
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ModuleFacade
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.PlainAccessors
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ReifiedMemberRoot
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridgeRoot
import halotukozak.kettle.emitter.pickle.isDeferredVar
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3CopyOverload
import halotukozak.kettle.model.scala3.Scala3CtorDefaultApply
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.model.scala3.erasesAnyVal
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.catchToNull
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.plus

/*
 * Builds a [RuntimeBackingSpec] from the Scala 3 model -- [RuntimeBackingSpec.allFor]/[RuntimeBackingSpec.of]
 * (top-level entry points) plus [RuntimeBackingSpec.facadeForwarders] and every per-variant builder they
 * delegate to. Declared as extension functions on `RuntimeBackingSpec.Companion`, so every
 * `RuntimeBackingSpec.allFor(...)`/`of(...)`/`facadeForwarders(...)` call site resolves as a member call.
 */

/**
 * Every [RuntimeBackingSpec] [unit] needs: the unit's own spec (if any), PLUS one per nested case
 * class -- a Kotlin nested data class (`Either.Left`) needs the same case-class runtime
 * backing a top-level one gets, against kotlinc's real `Owner$Inner.class`. Walks
 * [Scala3ObjectDef.nestedClasses] (paired with [Scala3ObjectDef.nestedObjects]) RECURSIVELY, since
 * a nested class's own companion is itself an ordinary [Scala3ObjectDef] that could in principle
 * carry a further level of nesting -- the current mapper never builds one, but this walk
 * does not assume it never will.
 *
 * The unit's own spec follows exactly [RuntimeBackingSpec.of]'s rules; [RuntimeBackingSpec.of] delegates
 * to `allFor(unit).firstOrNull()`.
 */
public companion fun RuntimeBackingSpec.allFor(unit: Scala3SourceUnit): List<RuntimeBackingSpec> {
    val classDef = unit.classDef
    val objectDef = unit.objectDef

    val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
    val moduleInternalName =
        objectDef?.let { KettleClassFileWriter.internalName(unit.packageName, it.moduleClassName) }

    if (classDef?.isKotlinObject == true) {
        val objectSpec = kotlinObjectSpec(rootInternalName, classDef)
        val namespace = objectDef ?: return [objectSpec]
        // A root name of its own: a sidecar is keyed by root and kind, and the object's class already has one.
        val namespaceSpec = ModuleFacade(
            rootInternalName = JvmInternalName("$rootInternalName\$ns"),
            moduleInternalName = moduleInternalName,
            simpleName = unit.rootName,
            facade = facadeForwarders(namespace, companionOuterInternalName = rootInternalName),
        )
        return [objectSpec, namespaceSpec] + nestedSpecsFor(namespace)
    }

    val ownSpec = when (unit) {
        is Scala3ObjectUnit -> {
            val facadeObject = unit.objectDef
            ModuleFacade(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                facade = facadeForwarders(facadeObject),
                interfaceInternalNames = facadeObject.traitParents.map { JvmDescriptors.internalNameOf(it) },
            )
        }

        is Scala3ClassUnit -> {
            classOwnSpec(unit, unit.classDef, rootInternalName, moduleInternalName)
        }

        is Scala3ClassAndObjectUnit -> {
            classOwnSpec(unit, unit.classDef, rootInternalName, moduleInternalName)
        }
    }
    // A Kotlin class's OWN methods (`classDef.methods`, default-value half) get NO
    // module-class forwarder at all -- unlike a top-level function or a plain `object`'s own
    // methods, they are called straight through TASTY onto their real root class, whatever `kind`
    // (or lack of one) that root class's `ownSpec` above is. A trailing-default-suffix overload
    // among them therefore needs its OWN spec, independent of `ownSpec`'s branch, that patches
    // [rootInternalName] DIRECTLY (kotlinc's real, already-compiled class) rather than a
    // Kettle-authored facade. Does NOT recurse into a nested class's own methods (`nestedSpecsFor` below).
    //
    // A constructor overload reuses `Scala3DefDef.synthesis` as a [Scala3DefaultForward] (see `CONSTRUCTOR_NAME`'s
    // KDoc), so it must be excluded HERE -- a JVM `<init>` can never be `INVOKESTATIC`d, and
    // [ctorDefaultForwardSpec] below already builds its correct `INVOKESPECIAL` forwarder.
    val defaultForwardSpec = classDef?.let { defaultForwardSpecFor(it, rootInternalName, unit.rootName) }

    // [DefaultForward]'s own sibling -- a Kotlin class's OWN operator member methods
    // (`classDef.methods`) likewise get NO module-class forwarder at all, called straight through
    // TASTY onto their real root class. Its own OperatorAliasRoot spec, independent of `ownSpec`'s
    // branch, patches [rootInternalName] DIRECTLY.
    val operatorAliasSpec = classDef?.let { operatorAliasRootSpecFor(it, rootInternalName, unit.rootName) }

    val directBoxBridgeSpec = directBoxBridgeSpecFor(
        rootInternalName,
        unit.rootName,
        classDef?.let { memberBoxBridges(it, rootInternalName) + propertyBridges(it, rootInternalName) }.orEmpty(),
    )

    // [ValueClassMemberBridgeRoot]'s own root-direct spec -- one entry per marked member
    // (`def.valueClassMemberBridge`/`value.valueClassMemberBridge`, either shape) of a value
    // class, patching [rootInternalName] DIRECTLY. Independent of [valueClassConstructionSpec]
    // below (which augments the COMPANION module class instead) -- a public-constructor value
    // class with a marked member gets BOTH. Covers BOTH methods (`cd.methods`) and properties
    // (`cd.values`, e.g. `kotlin.Result.isFailure`/`isSuccess`) -- the two
    // `buildValueClassMemberBridge` overloads share the exact same bridge shape (zero-arg for a
    // property, since a getter is always zero-arg). Written as a guard-clause `run { ... }`
    // rather than a nested `?.let { ... ?.let { ... } }` chain.
    val valueClassMemberBridgeSpec = classDef
        ?.takeUnless { it.isAnyValClass }
        ?.let { valueClassMemberBridgeSpec(it, rootInternalName, unit.rootName) }

    // [ValueClassErasureBridge]'s own root-direct spec -- [ValueClassMemberBridgeRoot]'s sibling
    // for any OTHER class's own member (never a value class's own, and never already covered by a
    // more specific marker): a member whose parameter/return/receiver erased through a value class
    // (`def.valueClassMangledHost`) but which is not itself a value-class member bridge, not
    // abstract (nothing to patch a forwarder onto), not a constructor, and not already carrying its own
    // default-forward/operator-alias/receiver shape (each of those already builds its OWN
    // forwarder elsewhere in this function). A suspend member's descriptor carries the trailing
    // Continuation and the Object return. `rootClassDef.isValueClass`/`isTrait` are excluded: a value class's own member
    // belongs to [valueClassMemberBridgeSpec] above, and an interface has no root-class method body
    // to patch a forwarder onto.
    // This spec ALSO carries [ValueClassErasureBridge.erasedCtorDescriptor] when the class's own primary
    // constructor erased a value-class parameter (never a value class's own, never an abstract/
    // sealed host -- nothing a real `new`/`apply`/`copy` could ever call there anyway): the
    // constructor-widening half ([ValueClassErasureBridgeRuntimeBacking]) rides the SAME variant
    // as the member-forwarder half above, so a class with ctor-only erasure (no erased member) still
    // gets a spec built for it, not silently dropped by the member list's own emptiness check.
    val valueClassErasureForwarderEntries = classDef
        ?.takeIf { !it.isValueClass }
        ?.methods
        ?.asSequence()
        ?.filter { d ->
            val abstractBoxedSuspend = d.isAbstract && d.suspendClause?.boxedReturn != null
            val abstractResultReturn = d.isAbstract && d.returnType.isKotlinResult()
            val bridgedAbstract = d.erasesAnyVal() || abstractBoxedSuspend || abstractResultReturn
            val suspendResultDefault = !d.isAbstract && d.boxedResultReturn() != null
            (!classDef.isTrait || (d.isAbstract && bridgedAbstract) || suspendResultDefault) &&
                (!d.isAbstract || bridgedAbstract) &&
                d.valueClassMangledHost && !d.valueClassMemberBridge && !d.anyValDispatch &&
                !d.bridgesGenericValueClass() && (!d.directBridgeReturn || d.suspendClause != null) &&
                d.name != CONSTRUCTOR_NAME && d.synthesis !is Scala3DefaultForward &&
                d.synthesis !is Scala3OperatorAlias &&
                (d.receiverParam == null || d.erasesAnyVal())
        }?.mapNotNull { d ->
            catchToNull {
                val facade = if (d.suspendClause != null) {
                    // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                    @Suppress("ForbiddenMethodCall")
                    requireNotNull(VarargOverloadDisambiguation.descriptorsOf(d)).host
                } else {
                    memberDescriptor(d, kotlincHost = false)
                }
                ValueClassErasureForwarder(
                    scalaJvmName(d.name),
                    facade,
                    rootInternalName,
                    d.name,
                    d.boxedReturn() ?: d.boxedResultReturn(),
                    if (d.suspendClause == null &&
                        d.mentionsNullableAnyVal()
                    ) {
                        memberDescriptor(d, kotlincHost = true)
                    } else {
                        facade
                    },
                )
            }
        }.orEmpty()
        .toList()
    val erasedCtorDescriptor = classDef
        ?.takeIf {
            !it.isValueClass && !it.isTrait && it.valueClassErasedCtor && !it.isAbstract && !it.isSealed &&
                it.ctorParams.none { param -> param.type.isNullableAnyVal }
        }?.let { cd ->
            catchToNull {
                JvmDescriptors.methodDescriptor(
                    cd.ctorParams.map { it.type },
                    Scala3TypeRef.UNIT,
                    cd.hostBounds,
                )
            }
        }
    val erasedSecondaryCtorDescriptors = classDef
        ?.takeIf { !it.isValueClass && !it.isTrait && !it.isAbstract && !it.isSealed }
        ?.let { cd ->
            cd.erasedSecondaryCtors.mapNotNull { params ->
                catchToNull {
                    JvmDescriptors.methodDescriptor(params.map { it.type }, Scala3TypeRef.UNIT, cd.hostBounds)
                }
            }
        }.orEmpty()
    val genericCtorBridge = classDef?.takeIf { !it.isTrait }?.let(::genericCtorBridgeOf)
    val valueClassErasureBridgeSpec = classDef
        ?.takeIf {
            valueClassErasureForwarderEntries.isNotEmpty() || erasedCtorDescriptor != null ||
                erasedSecondaryCtorDescriptors.isNotEmpty() ||
                genericCtorBridge != null
        }?.let {
            ValueClassErasureBridge(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                valueClassErasureForwarders = valueClassErasureForwarderEntries,
                erasedCtorDescriptor = erasedCtorDescriptor,
                erasedSecondaryCtorDescriptors = erasedSecondaryCtorDescriptors,
                genericCtorBridge = genericCtorBridge,
            )
        }

    // [CtorDefaultForward]'s own spec -- a Kotlin class's OWN reduced-arity
    // constructor overloads (`classDef.methods` entries named CONSTRUCTOR_NAME, one per omittable
    // defaulted primary-constructor parameter set) likewise patch [rootInternalName] DIRECTLY, no
    // facade indirection, exactly parallel to [defaultForwardSpec]/[operatorAliasSpec] above.
    val ctorDefaultForwardSpec = classDef?.let { ctorDefaultForwardSpecFor(it, rootInternalName, unit.rootName) }

    // A class/interface's OWN suspend members (abstract and concrete alike) are called straight
    // through TASTY onto their real root class, exactly like defaultForwardSpec/operatorAliasSpec
    // above -- no facade indirection. Its own SuspendForward spec, independent of ownSpec's branch,
    // never filters on isAbstract: an interface's abstract suspend member needs the exact same
    // real-descriptor verification a concrete one does.
    val suspendMemberSpec = classDef
        ?.methods
        ?.filter {
            it.suspendClause != null && it.synthesis == null && !it.valueClassMemberBridge &&
                it.reifiedClassParams.isEmpty() && !it.bridgesGenericValueClass()
        }?.mapNotNull { def -> classMemberSuspendForwarder(def, host = rootInternalName) }
        ?.takeIf { it.isNotEmpty() }
        ?.let { entries ->
            SuspendForward(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                suspendForwarders = entries,
            )
        }

    // A PLAIN (non-case, non-enum) class's own companion object gets a ModuleFacade: without one,
    // `Point$.class` is an empty stub with no `MODULE$` field and any companion member call (including the
    // "companion factory" `operator fun invoke(...)` idiom) throws `NoSuchFieldError: MODULE$` at the
    // consumer's runtime. Independent of `ownSpec` above (a plain class can have BOTH its own constructor
    // properties -- PlainAccessors -- AND a companion): [objectDef] is the companion's own model,
    // `companionOuterInternalName = rootInternalName` (the outer class holding the static
    // `Companion` field), [moduleInternalName] is the companion's Kettle-authored facade class
    // (`Point$`).
    val companionFacadeSpec = ifOrNull(
        classDef != null && !classDef.isCase && !classDef.isEnum &&
            objectDef != null,
    ) {
        val facade = facadeForwarders(objectDef, companionOuterInternalName = rootInternalName)
        ModuleFacade(
            rootInternalName = rootInternalName,
            moduleInternalName = moduleInternalName,
            simpleName = unit.rootName,
            facade = facade,
            interfaceInternalNames = objectDef.traitParents.map { JvmDescriptors.internalNameOf(it) },
        )
    }

    // A derived value class's companion `apply` -- present in `objectDef.methods` exactly when
    // KotlinToScala3Mapper synthesized it (a public primary constructor) -- needs its real bytecode
    // body patched to INVOKESTATIC the root's own box-impl. companionFacadeSpec above already built
    // the module's base ModuleFacade shape (MODULE$ plus any ordinary companion members, which
    // filters this member out via its own Scala3ValueClassConstructor exclusion); this spec AUGMENTS
    // that already-written module class rather than building it fresh -- see
    // [RuntimeBackingSpec.ValueClass]'s own KDoc for the sidecar-ordering reasoning this depends on.
    // Written as a guard-clause `run { ... }` rather than a nested `?.let { ... }` chain.
    val valueClassConstructionSpec = nullable {
        val valueClass = classDef.nn()
        assume(valueClass.isValueClass)
        val constructionMethod = objectDef
            ?.methods
            ?.singleOrNull { it.synthesis is Scala3ValueClassConstructor }
        // A value class derived as a Scala AnyVal class needs its root patched even when it has no `apply`.
        assume(valueClass.isAnyValClass || constructionMethod != null)
        if (valueClass.isAnyValClass) {
            val parameter = valueClass.ctorParams.single()
            val members = valueClass.methods.mapNotNull {
                buildValueClassMemberBridge(it, rootInternalName, parameter.name)
            }
            val rootForwards = valueClass.methods.mapNotNull {
                buildAnyValRootForward(it, rootInternalName, parameter)
            }
            ValueClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName
                    .takeIf { constructionMethod != null || members.isNotEmpty() || rootForwards.isNotEmpty() },
                simpleName = unit.rootName,
                accessors = [Accessor(parameter.name, JvmDescriptors.descriptorOf(parameter.type))],
                anyValAccessor = anyValAccessorName(valueClass, parameter.name),
                anyValMembers = members,
                anyValRootForwards = rootForwards,
            )
        } else {
            // The synthesized apply's own param already carries the root type box-impl takes.
            val underlying = constructionMethod.nn().params.single()
            // A bounded type parameter (`T : CharSequence`) erases to its bound in kotlinc's box-impl and in scalac's apply.
            val bounds = constructionMethod.nn().typeParams.associate { it.name to it.upperBound }
            ValueClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                accessors = [
                    Accessor(underlying.name, JvmDescriptors.descriptorOf(underlying.type, bounds)),
                ],
            )
        }
    }

    // A Scala implementor of a TASTY trait gets a mixin forwarder per concrete member that calls the trait's
    // `<name>$` static; the real Kotlin interface declares none.
    // A class or interface member whose Scala-side erasure differs from kotlinc's gets an overload with the
    // Scala-side descriptor next to it, from its own root-direct spec.
    val erasureOverloadSpec = classDef?.let { erasureOverloadRootFor(it, rootInternalName, unit.rootName) }

    val reifiedMemberSpec = classDef?.let { reifiedMemberSpec(it, rootInternalName, unit.rootName) }

    val usingLastSpec = classDef?.let { usingLastSpec(it, rootInternalName, unit.rootName) }

    val interfaceStaticForwardersSpec = classDef?.takeIf { it.isTrait }?.let {
        InterfaceStaticForwarders(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = unit.rootName,
        )
    }

    return listOfNotNull(
        ownSpec,
        classDef?.let { caseBodyAccessorsSpec(it, rootInternalName, unit.rootName) },
        defaultForwardSpec,
        operatorAliasSpec,
        directBoxBridgeSpec,
        valueClassMemberBridgeSpec,
        valueClassErasureBridgeSpec,
        ctorDefaultForwardSpec,
        suspendMemberSpec,
        companionFacadeSpec,
        valueClassConstructionSpec,
        erasureOverloadSpec,
        reifiedMemberSpec,
        usingLastSpec,
        interfaceStaticForwardersSpec,
    ) + (objectDef?.let { nestedSpecsFor(it) }.orEmpty())
}

/** The bridge for a class whose primary constructor takes a generic value class, or null when it takes none. */
internal fun Scala3DefDef.mentionsNullableAnyVal(): Boolean =
    (contextParams + listOfNotNull(receiverParam) + params).any { it.type.isNullableAnyVal } ||
        returnType.isNullableAnyVal

internal fun memberDescriptor(d: Scala3DefDef, kotlincHost: Boolean): Descriptor = JvmDescriptors.methodDescriptor(
    (d.contextParams + listOfNotNull(d.receiverParam) + d.params).map { it.type },
    d.returnType,
    kotlincHost = kotlincHost,
)

internal fun genericCtorBridgeOf(classDef: Scala3ClassDef): RuntimeBackingSpec.GenericCtorBridge? = classDef
    .takeIf {
        it.genericValueClassCtorParams.isNotEmpty() ||
            (!it.isEnum && it.ctorParams.any { param -> param.type.isNullableAnyVal })
    }?.let { cd ->
        catchToNull {
            RuntimeBackingSpec.GenericCtorBridge(
                JvmDescriptors.methodDescriptor(cd.ctorParams.map { it.type }, Scala3TypeRef.UNIT, cd.facadeBounds),
                JvmDescriptors.methodDescriptor(
                    cd.ctorParams.mapIndexed { index, param -> cd.genericValueClassCtorParams[index] ?: param.type },
                    Scala3TypeRef.UNIT,
                    cd.hostBounds,
                    kotlincHost = cd.ctorParams.any { param -> param.type.isNullableAnyVal },
                ),
            )
        }
    }

private companion fun RuntimeBackingSpec.classOwnSpec(
    unit: Scala3SourceUnit,
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    moduleInternalName: JvmInternalName?,
): RuntimeBackingSpec? {
    val objectDef = unit.objectDef
    return when {
        classDef.isCase -> {
            // A data class's OWN Kotlin companion can declare extra methods
            // beyond the synthesized apply/unapply (e.g. a custom `origin()` factory).
            // KotlinToScala3Mapper.mapDataClassCompanion already merges those into this
            // unit's objectDef; without this facade they would typecheck but throw NoSuchMethodError.
            // Null when there is no companion (a data class can be
            // declared with none) or it declares nothing beyond apply/unapply.
            val facade = objectDef
                ?.let { facadeForwarders(it, companionOuterInternalName = rootInternalName) }
                ?.takeUnless { it.isEmpty() }
            CaseClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                accessors = classDef.caseAccessors.map {
                    Accessor(it.name, JvmDescriptors.descriptorOf(it.type, classDef.facadeBounds))
                },
                facade = facade,
                // One entry per synthesized reduced-arity `copy` overload among the
                // synthesized case-class members -- patched directly onto the real root class.
                copyOverloads = classDef.methods
                    .mapNotNull { m -> m.synthesis as? Scala3CopyOverload }
                    .map { CopyOverload(it.suppliedIndices) },
                // One entry per reduced-arity companion `apply` overload, built like the matching reduced
                // constructor overload's own forwarder.
                ctorDefaultApplies = objectDef?.methods.orEmpty().mapNotNull { m ->
                    (m.synthesis as? Scala3CtorDefaultApply)?.let {
                        buildCtorDefaultForwarder(
                            m.params,
                            it.forward,
                            classDef.typeParams,
                            classDef.genericValueClassCtorParams,
                        )
                    }
                },
                genericCtorBridge = genericCtorBridgeOf(classDef),
            )
        }

        classDef.isEnum && unit is Scala3ClassAndObjectUnit -> {
            // values()/valueOf()/fromOrdinal() are synthesized by EnumSynthesis; only the companion's own
            // declared members are forwarded to the real Kotlin companion.
            val obj = unit.objectDef
            EnumClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                entryNames = obj.enumCases.sortedBy { it.ordinal }.map { it.name },
                accessors = plainAccessorsSpec(rootInternalName, unit.rootName, classDef.values).accessors,
                facade = facadeForwarders(obj, companionOuterInternalName = rootInternalName)
                    .takeUnless { it.isEmpty() },
            )
        }

        // A PLAIN (non-case, non-enum) Kotlin class's own constructor `val`/`var`
        // properties (Scala3ClassDef.values, pickled as real class-body VALDEFs by
        // Scala3TreePickler regardless of case-ness) need runtime backing -- TASTY
        // says e.g. `Box.value` is a real member, but kotlinc's own root class only ever
        // declares `getValue()`, not `value()`. Needs no objectDef (a plain class need not have a
        // companion at all, e.g. `class Box<out T>(val value: T)`). A companion's own extra methods get
        // their OWN separate spec below (`companionFacadeSpec`).
        // Abstract-only or value-class-member-bridge-only values (nothing a plain field-backed
        // accessor can back, see plainAccessorsSpec's own KDoc) must not trigger a spurious
        // empty-accessors spec here. An interface's own abstract property has no root-class
        // method body to forward to; a NON-abstract one (a default-bodied trait member) does.
        classDef.values.any { !it.isAbstract && !it.valueClassMemberBridge && !it.directBridgeGetter } -> {
            plainAccessorsSpec(rootInternalName, unit.rootName, classDef.values)
        }

        else -> {
            null
        }
    }
}

/**
 * The [RuntimeBackingSpec] for [unit]'s OWN root/companion pair only — never a nested one. See
 * [allFor]'s KDoc for the one unit shape where this now differs from calling [allFor] and taking
 * the first result yourself.
 *
 * Returns null only when [unit] carries a [Scala3ClassDef][halotukozak.kettle.model.scala3.Scala3ClassDef]
 * but no [halotukozak.kettle.model.scala3.Scala3ObjectDef] companion (CaseClass/EnumClass backing needs
 * both). A plain `object` or the `$package` facade — a [Scala3ObjectUnit] — ALWAYS gets a [ModuleFacade]
 * spec, even with an empty forwarders list, so the class has a real `MODULE$` rather than
 * [KettleClassFileWriter.emptyClass]'s zero-member stub.
 */
public companion fun RuntimeBackingSpec.of(unit: Scala3SourceUnit): RuntimeBackingSpec? = allFor(unit).firstOrNull()

/** A module facade whose module is the Kotlin object's own class: the forwarders are added to that class. */
internal fun kotlinObjectSpec(
    internalName: JvmInternalName,
    classDef: Scala3ClassDef,
    companionOuterInternalName: JvmInternalName? = null,
): RuntimeBackingSpec = ModuleFacade(
    rootInternalName = internalName,
    moduleInternalName = internalName,
    simpleName = classDef.simpleName,
    facade = RuntimeBackingSpec.facadeForwarders(
        Scala3ObjectDef(
            classDef.packageName,
            classDef.simpleName,
            methods = classDef.methods,
            values = classDef.values,
            jvmFacadeInternalName = internalName,
        ),
        companionOuterInternalName = companionOuterInternalName,
    ),
    interfaceInternalNames = [],
)

/**
 * The name bridges of an ABSTRACT property whose real compiled JVM getter name differs from the
 * Kotlin-source name TASTY exposes (e.g. `Continuation.context` -> real `getContext`) -- a measured
 * `AbstractMethodError` gap, since `plainAccessorsSpec` excludes abstract properties (nothing
 * concrete to forward FROM). A bare `@targetName` on the TASTY declaration alone is NOT enough
 * (measured: dotc also requires the overriding subclass to carry the identical annotation). Reuses
 * DirectBoxBridgeRuntimeBacking's reverse-bridge with zero box/unbox, a pure name forwarder. An
 * INTERFACE host is always safe (no `final` method to collide with); a CLASS host is bridged only
 * for a property left WITHOUT a `targetName` -- an abstract OVERRIDE keeps its targetName and is
 * never bridged, since e.g. `AbstractList.size` would otherwise collide with `AbstractCollection`'s
 * inherited Java-interop bridge (measured `IncompatibleClassChangeError`).
 */
internal fun abstractPropertyNameBridges(
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
): List<DirectBoxBridge> = nameBridges(classDef, rootInternalName) + setterNameBridges(classDef, rootInternalName)

private fun nameBridges(classDef: Scala3ClassDef, rootInternalName: JvmInternalName): List<DirectBoxBridge> =
    classDef.values.mapNotNull { value ->
        val realGetterName = value.jvmGetterName
        val bridgeable = classDef.isTrait || value.targetName == null
        ifOrNull(
            value.isAbstract && !value.directBridgeGetter && bridgeable && realGetterName != null &&
                realGetterName != value.name,
        ) {
            // A class type parameter erases to its bound in the real getter's descriptor.
            val descriptor = catchToNull { JvmDescriptors.methodDescriptor([], value.type, classDef.hostBounds) }
            descriptor?.let {
                DirectBoxBridge(
                    name = value.name,
                    descriptor = it,
                    hostInternalName = rootInternalName,
                    hostName = realGetterName,
                    hostDescriptor = if (value.type.isNullableAnyVal) {
                        JvmDescriptors.methodDescriptor([], value.type, kotlincHost = true)
                    } else {
                        it
                    },
                    returnBridged = false,
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                )
            }
        }
    }

/**
 * The write side of [nameBridges] for an abstract `var`: `x_=` and the real `setX` call each other, so a Scala subclass
 * implements the property under its Kotlin name and Kotlin code still reaches it. A trait keeps the `@targetName` alias
 * on the getter of an aliased `var` and gets a concrete `x_=`, so a Scala write through the trait type links.
 */
private fun setterNameBridges(classDef: Scala3ClassDef, rootInternalName: JvmInternalName): List<DirectBoxBridge> =
    classDef.values.mapNotNull { value ->
        val bridgeable = value.isDeferredVar || (classDef.isTrait && value.isMutable && value.isAbstract)
        ifOrNull(bridgeable && !value.directBridgeGetter) {
            catchToNull { JvmDescriptors.methodDescriptor([value.type], Scala3TypeRef.UNIT, classDef.hostBounds) }
                ?.let {
                    DirectBoxBridge(
                        name = scalaJvmName(NES("${value.name}_=")),
                        descriptor = it,
                        hostInternalName = rootInternalName,
                        hostName = kotlinSetterName(value.name),
                        hostDescriptor = if (value.type.isNullableAnyVal) {
                            JvmDescriptors.methodDescriptor(
                                [value.type],
                                Scala3TypeRef.UNIT,
                                classDef.hostBounds,
                                kotlincHost = true,
                            )
                        } else {
                            it
                        },
                        returnBridged = false,
                        receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    )
                }
        }
    }

/** The bridges of [classDef]'s own methods, landing on [rootInternalName], its real compiled root. */
internal fun memberBoxBridges(classDef: Scala3ClassDef, rootInternalName: JvmInternalName): List<DirectBoxBridge> =
    classDef
        .methods
        .asSequence()
        // An abstract member is bridged only over a generic value class or a `Result` return, where the bridge
        // also turns the real mangled abstract method into a default over the typed one. A default-argument overload
        // is backed by its own DefaultForwarder.
        .filterNot {
            (it.isAbstract && !it.bridgesGenericValueClass() && !it.directBridgeReturn) ||
                // A suspend member is backed by its erasure forwarder, which boxes only after a real return.
                (it.suspendClause != null && it.boxedResultReturn() != null) ||
                it.valueClassMemberBridge ||
                it.synthesis is Scala3DefaultForward
        }.mapNotNull { def ->
            buildDirectBoxBridge(
                def,
                host = rootInternalName,
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
                ownerTypeParams = classDef.typeParams,
            )
        }.toList()

/** The [DirectBoxBridgeRoot] spec of [entries], or null when there are none. */
internal fun directBoxBridgeSpecFor(
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
    entries: List<DirectBoxBridge>,
): DirectBoxBridgeRoot? = entries.takeIf { it.isNotEmpty() }?.let {
    DirectBoxBridgeRoot(
        rootInternalName = rootInternalName,
        moduleInternalName = null,
        simpleName = simpleName,
        directBoxBridges = it,
    )
}

/**
 * The [DefaultForward] spec patching [rootInternalName], a class's real compiled root, with one forwarder per
 * default-argument overload of [classDef]'s own methods; shared by the top-level walk and [nestedSpecsFor], so a
 * nested class's omitted-default call links the same way.
 */
internal fun defaultForwardSpecFor(
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): DefaultForward? = classDef.methods
    .filter { it.name != CONSTRUCTOR_NAME && it.reifiedClassParams.isEmpty() }
    .mapNotNull { def ->
        buildDefaultForwarder(
            // A class type parameter erases to its bound in the `$default` host's descriptor.
            def.copy(typeParams = classDef.typeParams + def.typeParams),
            host = rootInternalName,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            valueClassUnderlying = classDef.ctorParams.singleOrNull()?.takeIf {
                classDef.isValueClass && def.valueClassMemberBridge
            },
        )
    }.takeIf { it.isNotEmpty() }
    ?.let { entries ->
        DefaultForward(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = simpleName,
            defaultForwarders = entries,
        )
    }

/** The [CtorDefaultForward] spec adding one `<init>` per reduced-arity constructor overload of [classDef]. */
internal fun ctorDefaultForwardSpecFor(
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): CtorDefaultForward? = classDef.methods
    .filter { it.name == CONSTRUCTOR_NAME }
    .mapNotNull { def -> buildCtorDefaultForwarder(def, classDef.genericValueClassCtorParams) }
    .takeIf { it.isNotEmpty() }
    ?.let { entries ->
        CtorDefaultForward(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = simpleName,
            ctorDefaultForwarders = entries,
        )
    }

/**
 * The [OperatorAliasRoot] spec for the operator members of [classDef], patched straight onto its real class
 * [rootInternalName], or null when it has none. Shared by a top-level class and a class nested in a companion.
 */
internal fun operatorAliasRootSpecFor(
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): RuntimeBackingSpec? = classDef.methods
    // A usingLast alias is reached through its adapter, which calls the aliased method itself.
    .filterNot { it.usingLast }
    .mapNotNull { def ->
        buildOperatorAlias(
            // A class type parameter erases to its bound in the real operator method's descriptor.
            def.copy(typeParams = classDef.typeParams + def.typeParams),
            host = rootInternalName,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
    }.takeIf { it.isNotEmpty() }
    ?.let { entries ->
        RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = simpleName,
            operatorAliases = entries,
        )
    }

/** The root-direct spec holding the erasure overloads of [cls], or null when it needs none. */
internal fun erasureOverloadRootFor(
    cls: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): ErasureOverloadRoot? {
    val members = if (cls.typeParams.any { it.scalaErasure != null }) {
        buildClassErasureOverloads(cls)
    } else {
        cls.methods.mapNotNull { buildErasureOverload(it) }
    }
    val repeated = cls.repeatedOverloads.mapNotNull {
        buildRepeatedOverload(it.copy(typeParams = cls.typeParams + it.typeParams))
    }
    return (members + repeated).takeIf { it.isNotEmpty() }?.let { entries ->
        ErasureOverloadRoot(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = simpleName,
            erasureOverloads = entries,
        )
    }
}

/**
 * The JVM name scalac calls to unbox a Scala `AnyVal` class: the parameter's own name, or for a private one the name
 * scalac expands it to, `<package with $>$<Class>$$<name>`.
 */
private fun anyValAccessorName(classDef: Scala3ClassDef, parameter: NonEmptyString): NonEmptyString {
    val kind = classDef.kind as Scala3AnyValClass
    return if (kind.underlyingIsPrivate) {
        NES("${classDef.fullName.toString().replace('.', '$')}\$\$$parameter")
    } else {
        parameter
    }
}

/**
 * The bridges of [classDef]'s own properties on [root], its real compiled class: the getter and setter names an
 * abstract property is called by, and the box bridges of a property over a value class or `kotlin.Result`.
 */
internal fun propertyBridges(classDef: Scala3ClassDef, root: JvmInternalName): List<DirectBoxBridge> {
    val getterBridges = classDef
        .values
        .flatMap { value ->
            listOfNotNull(
                buildGetterBridge(value, host = root, receiverSource = DefaultReceiverSource.ALOAD_THIS),
                buildSetterBridge(value, host = root, receiverSource = DefaultReceiverSource.ALOAD_THIS),
            )
        }
    return abstractPropertyNameBridges(classDef, root) + getterBridges
}
