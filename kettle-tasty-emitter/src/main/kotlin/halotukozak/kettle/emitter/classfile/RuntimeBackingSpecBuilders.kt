@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Accessor
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.BoxedReturn
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CaseClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CopyOverload
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CtorDefaultForwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DefaultForwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.EnumClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.FacadeForwarders
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.HostNameResolution
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ModuleFacade
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.OperatorAlias
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.PlainAccessors
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridgeRoot
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3CopyOverload
import halotukozak.kettle.model.scala3.Scala3CtorDefaultApply
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.DeepRecursiveFunction2
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.assumeNotNull
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.catchToNull
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.mapNullable
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replaceFirstChar
import halotukozak.kettle.util.substringAfterLast

/**
 * Builds a [RuntimeBackingSpec] from the Scala 3 model -- [RuntimeBackingSpec.allFor]/[RuntimeBackingSpec.of]
 * (top-level entry points) plus [RuntimeBackingSpec.facadeForwarders] and every per-variant builder they
 * delegate to. Declared as extension functions on `RuntimeBackingSpec.Companion` rather than genuine
 * members, so every existing `RuntimeBackingSpec.allFor(...)`/`RuntimeBackingSpec.of(...)`/
 * `RuntimeBackingSpec.facadeForwarders(...)` call site -- in production code and in tests alike -- keeps
 * resolving identically while the bulk of this logic lives in its own file, physically apart from the
 * sealed-interface model in `RuntimeBackingSpec.kt` and the sidecar codec in `RuntimeBackingSpecCodec.kt`.
 */

/** kotlinc's real marker FQN for a defaulted-constructor synthetic overload (javap-measured). */
private val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = NES("Lkotlin/jvm/internal/DefaultConstructorMarker;")

/**
 * Every [RuntimeBackingSpec] [unit] needs: the unit's own spec (if any), PLUS one per nested case
 * class -- a Kotlin nested data class (`Either.Left`) needs the same case-class runtime
 * backing a top-level one gets, against kotlinc's real `Owner$Inner.class`. Walks
 * [Scala3ObjectDef.nestedClasses] (paired with [Scala3ObjectDef.nestedObjects]) RECURSIVELY, since
 * a nested class's own companion is itself an ordinary [Scala3ObjectDef] that could in principle
 * carry a further level of nesting -- the current mapper never builds one, but this walk
 * does not assume it never will.
 *
 * The unit's own spec follows exactly [RuntimeBackingSpec.of]'s rules (see its own KDoc, preserved here
 * verbatim); [RuntimeBackingSpec.of] delegates to `allFor(unit).firstOrNull()` so no pre-existing caller's
 * behaviour changes.
 */
companion fun RuntimeBackingSpec.allFor(unit: Scala3SourceUnit): List<RuntimeBackingSpec> {
    val objectDef = unit.objectDef
    val classDef = unit.classDef
    if (classDef == null && objectDef == null) return []

    val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
    val moduleInternalName =
        objectDef?.let { KettleClassFileWriter.internalName(unit.packageName, it.moduleClassName) }

    val ownSpec = when {
        classDef == null -> {
            ModuleFacade(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                facade = facadeForwarders(objectDef!!),
                parentInternalName = objectDef.classParent
                    .takeIf { it != Scala3TypeRef.OBJECT }
                    ?.let { JvmDescriptors.internalNameOf(it) },
                interfaceInternalNames = objectDef.traitParents.map { JvmDescriptors.internalNameOf(it) },
            )
        }

        classDef.isCase -> {
            // A data class's OWN Kotlin companion can declare extra methods
            // beyond the synthesized apply/unapply (e.g. a custom `origin()` factory).
            // KotlinToScala3Mapper.mapDataClassCompanion already merges those into this
            // unit's objectDef; without this, they typecheck (TASTY says they're companion
            // members) but had NO runtime backing at all -- a real, reproduced
            // NoSuchMethodError. Null when there is no companion (a data class can be
            // declared with none) or it declares nothing beyond apply/unapply.
            val facade = objectDef
                ?.let { facadeForwarders(it, companionOuterInternalName = rootInternalName) }
                ?.takeUnless { it.isEmpty() }
            CaseClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                accessors = classDef.caseAccessors.map {
                    Accessor(it.name, JvmDescriptors.descriptorOf(it.type))
                },
                facade = facade,
                // One entry per synthesized reduced-arity `copy` overload among the
                // synthesized case-class members -- patched directly onto the real root class.
                copyOverloads = classDef.methods.mapNotNull { m -> m.synthesis as? Scala3CopyOverload }
                    .map { CopyOverload(it.suppliedIndices) },
                // One entry per reduced-arity companion `apply` overload, built like the matching reduced
                // constructor overload's own forwarder.
                ctorDefaultApplies = objectDef?.methods.orEmpty().mapNotNull { m ->
                    (m.synthesis as? Scala3CtorDefaultApply)?.let { buildCtorDefaultForwarder(m.params, it.forward) }
                },
            )
        }

        classDef.isEnum -> {
            // Enum companions (values()/valueOf()/fromOrdinal()) are fully synthesized by
            // EnumSynthesis, never forwarded to real Kotlin bytecode -- objectDef is required
            // here (an enum root always gets a companion).
            val obj = requireNotNull(objectDef) { "an enum root must have a companion objectDef" }
            EnumClass(
                rootInternalName = rootInternalName,
                moduleInternalName = moduleInternalName,
                simpleName = unit.rootName,
                entryNames = obj.enumCases.sortedBy { it.ordinal }.map { it.name },
                accessors = plainAccessorsSpec(rootInternalName, unit.rootName, classDef.values).accessors,
            )
        }

        // A PLAIN (non-case, non-enum) Kotlin class's own constructor `val`/`var`
        // properties (Scala3ClassDef.values, pickled as real class-body VALDEFs by
        // Scala3TreePickler regardless of case-ness) had NO runtime backing at all -- TASTY
        // says e.g. `Box.value` is a real member, but kotlinc's own root class only ever
        // declares `getValue()`, not `value()`; a real, reproduced NoSuchMethodError. Needs no
        // objectDef (a plain class need not have a companion at all, e.g. `class
        // Box<out T>(val value: T)`). A companion's own extra methods, if this class DOES have
        // one, get their OWN separate spec below (`companionFacadeSpec`) -- independent of this
        // `ownSpec` branch, since a plain class can have both properties AND a companion.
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

    // A Kotlin class's OWN methods (`classDef.methods`, default-value half) get NO
    // module-class forwarder at all -- unlike a top-level function or a plain `object`'s own
    // methods, they are called straight through TASTY onto their real root class, whatever `kind`
    // (or lack of one) that root class's `ownSpec` above is. A trailing-default-suffix overload
    // among them therefore needs its OWN spec, independent of `ownSpec`'s branch, that patches
    // [rootInternalName] DIRECTLY (kotlinc's real, already-compiled class) rather than a
    // Kettle-authored facade. Deliberately does NOT recurse into a nested class's own methods
    // (`nestedSpecsFor` below) -- out of scope, same "documented gap, not this phase's job" shape
    // [nestedSpecsFor]'s own KDoc already accepts for nested case classes' methods in general.
    //
    // A constructor overload REUSES `Scala3DefDef.synthesis` as a [Scala3DefaultForward] (see `CONSTRUCTOR_NAME`'s own
    // KDoc) rather than adding a new marker type, so it must be excluded HERE -- otherwise this
    // ordinary default-forwarder walk also tries to build a static `<init>$default` forwarder for
    // it (which never exists; a
    // JVM `<init>` can never be `INVOKESTATIC`d), producing a spurious runtime-backing skip even
    // though [ctorDefaultForwardSpec] below already builds its correct `INVOKESPECIAL` forwarder.
    val defaultForwardSpec = classDef
        ?.methods
        ?.filter { it.name != CONSTRUCTOR_NAME }
        ?.mapNotNull { def ->
            buildDefaultForwarder(
                def,
                host = rootInternalName,
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
                valueClassUnderlying = classDef.ctorParams.singleOrNull()?.takeIf {
                    classDef.isValueClass && def.valueClassMemberBridge
                },
            )
        }?.takeIf { it.isNotEmpty() }
        ?.let { entries ->
            DefaultForward(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                defaultForwarders = entries,
            )
        }

    // [DefaultForward]'s own sibling -- a Kotlin class's OWN operator member methods
    // (`classDef.methods`) likewise get NO module-class forwarder at all, called straight through
    // TASTY onto their real root class. Its own OperatorAliasRoot spec, independent of `ownSpec`'s
    // branch, patches [rootInternalName] DIRECTLY.
    val operatorAliasSpec = classDef
        ?.methods
        ?.mapNotNull { def ->
            buildOperatorAlias(
                def,
                host = rootInternalName,
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        }?.takeIf { it.isNotEmpty() }
        ?.let { entries ->
            OperatorAliasRoot(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                operatorAliases = entries,
            )
        }

    // [DirectBoxBridgeRoot]'s own root-direct spec, parallel to [operatorAliasSpec] above (ALOAD_THIS).
    // Its sibling case: an ABSTRACT property whose real compiled JVM getter name differs from the
    // Kotlin-source name TASTY exposes (e.g. `Continuation.context` -> real `getContext`) -- a measured
    // `AbstractMethodError` gap, since `plainAccessorsSpec` excludes abstract properties (nothing
    // concrete to forward FROM). A bare `@targetName` on the TASTY declaration alone is NOT enough
    // (measured: dotc also requires the overriding subclass to carry the identical annotation). Reuses
    // DirectBoxBridgeRuntimeBacking's reverse-bridge with zero box/unbox, a pure name forwarder. An
    // INTERFACE host is always safe (no `final` method to collide with); a CLASS host is bridged only
    // for a property left WITHOUT a `targetName` -- an abstract OVERRIDE keeps its targetName and is
    // never bridged, since e.g. `AbstractList.size` would otherwise collide with `AbstractCollection`'s
    // inherited Java-interop bridge (measured `IncompatibleClassChangeError`).
    val propertyNameBridges = classDef
        ?.values
        ?.mapNotNull { value ->
            val realGetterName = value.jvmGetterName
            val bridgeable = classDef.isTrait || value.targetName == null
            ifOrNull(value.isAbstract && bridgeable && realGetterName != null && realGetterName != value.name) {
                val descriptor = catchToNull {
                    JvmDescriptors.methodDescriptor([], value.type)
                }
                descriptor?.let {
                    DirectBoxBridge(
                        name = value.name,
                        descriptor = it,
                        hostInternalName = rootInternalName,
                        hostName = realGetterName,
                        hostDescriptor = it,
                        returnBridged = false,
                        receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    )
                }
            }
        }.orEmpty()

    val getterBridges = classDef?.values?.mapNotNull { value ->
        buildGetterBridge(value, host = rootInternalName, receiverSource = DefaultReceiverSource.ALOAD_THIS)
    }.orEmpty()

    val directBoxBridgeSpec = (
        classDef
            ?.methods
            ?.asSequence()
            // An abstract member has no root-class method body to patch a forwarder onto.
            ?.filterNot { it.isAbstract || it.valueClassMemberBridge }
            ?.mapNotNull { def ->
                buildDirectBoxBridge(
                    def,
                    host = rootInternalName,
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                )
            }.orEmpty() + propertyNameBridges + getterBridges
        ).toList()
        .takeIf { it.isNotEmpty() }
        ?.let { entries ->
            DirectBoxBridgeRoot(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                directBoxBridges = entries,
            )
        }

    // [ValueClassMemberBridgeRoot]'s own root-direct spec -- one entry per marked member
    // (`def.valueClassMemberBridge`/`value.valueClassMemberBridge`, either shape) of a value
    // class, patching [rootInternalName] DIRECTLY. Independent of [valueClassConstructionSpec]
    // below (which augments the COMPANION module class instead) -- a public-constructor value
    // class with a marked member gets BOTH. Covers BOTH methods (`cd.methods`) and properties
    // (`cd.values`, e.g. `kotlin.Result.isFailure`/`isSuccess`) -- the two
    // `buildValueClassMemberBridge` overloads share the exact same bridge shape (zero-arg for a
    // property, since a getter is always zero-arg). Written as a guard-clause `run { ... }`
    // rather than a nested `?.let { ... ?.let { ... } }` chain.
    val valueClassMemberBridgeSpec = nullable {
        val cd = classDef?.takeIf { it.isValueClass }.nn()
        val underlying = cd.ctorParams.singleOrNull().nn()
        val entries = (
            cd.methods
                .asSequence()
                .mapNotNull { def ->
                    buildValueClassMemberBridge(def, host = rootInternalName, underlying.name)
                } +
                cd.values
                    .asSequence()
                    .mapNotNull { value ->
                        buildValueClassMemberBridge(value, host = rootInternalName, underlying.name)
                    }
            ).toList()
        assume(entries.isNotEmpty())
        ValueClassMemberBridgeRoot(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = unit.rootName,
            valueClassMemberBridges = entries,
        )
    }

    // [ValueClassErasureBridge]'s own root-direct spec -- [ValueClassMemberBridgeRoot]'s sibling
    // for any OTHER class's own member (never a value class's own, and never already covered by a
    // more specific marker): a member whose parameter/return/receiver erased through a value class
    // (`def.valueClassMangledHost`) but which is not itself a value-class member bridge, not
    // abstract (nothing to patch a forwarder onto), not a constructor, and not already carrying its own
    // default-forward/operator-alias/receiver/context-param shape (each of those already builds its OWN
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
        ?.takeIf { !it.isValueClass && !it.isTrait }
        ?.methods
        ?.asSequence()
        ?.filter { d ->
            d.valueClassMangledHost && !d.valueClassMemberBridge && !d.isAbstract &&
                !d.bridgesGenericValueClass() && d.name != CONSTRUCTOR_NAME && d.synthesis !is Scala3DefaultForward &&
                d.synthesis !is Scala3OperatorAlias &&
                d.receiverParam == null && d.contextParams.isEmpty()
        }?.mapNotNull { d ->
            catchToNull {
                ValueClassErasureForwarder(
                    scalaJvmName(d.name),
                    if (d.suspendClause != null) {
                        requireNotNull(VarargOverloadDisambiguation.descriptorsOf(d)).host
                    } else {
                        JvmDescriptors.methodDescriptor(d.params.map { it.type }, d.returnType)
                    },
                    rootInternalName,
                    d.name,
                    d.boxedReturn(),
                )
            }
        }.orEmpty()
        .toList()
    val erasedCtorDescriptor = classDef
        ?.takeIf {
            !it.isValueClass && !it.isTrait && it.valueClassErasedCtor && !it.isAbstract && !it.isSealed
        }?.let { cd ->
            catchToNull {
                JvmDescriptors.methodDescriptor(
                    cd.ctorParams.map { it.type },
                    Scala3TypeRef.UNIT,
                )
            }
        }
    val valueClassErasureBridgeSpec = classDef
        ?.takeIf { !it.isValueClass && !it.isTrait }
        ?.takeIf { valueClassErasureForwarderEntries.isNotEmpty() || erasedCtorDescriptor != null }
        ?.let {
            ValueClassErasureBridge(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                valueClassErasureForwarders = valueClassErasureForwarderEntries,
                erasedCtorDescriptor = erasedCtorDescriptor,
            )
        }

    // [CtorDefaultForward]'s own spec -- a Kotlin class's OWN reduced-arity
    // constructor overloads (`classDef.methods` entries named CONSTRUCTOR_NAME, one per omittable
    // defaulted primary-constructor parameter set) likewise patch [rootInternalName] DIRECTLY, no
    // facade indirection, exactly parallel to [defaultForwardSpec]/[operatorAliasSpec] above.
    val ctorDefaultForwardSpec = classDef
        ?.methods
        ?.filter { it.name == CONSTRUCTOR_NAME }
        ?.mapNotNull { def -> buildCtorDefaultForwarder(def) }
        ?.takeIf { it.isNotEmpty() }
        ?.let { entries ->
            CtorDefaultForward(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                ctorDefaultForwarders = entries,
            )
        }

    // A class/interface's OWN suspend members (abstract and concrete alike) are called straight
    // through TASTY onto their real root class, exactly like defaultForwardSpec/operatorAliasSpec
    // above -- no facade indirection. Its own SuspendForward spec, independent of ownSpec's branch,
    // never filters on isAbstract: an interface's abstract suspend member needs the exact same
    // real-descriptor verification a concrete one does.
    val suspendMemberSpec = classDef
        ?.methods
        ?.filter { it.suspendClause != null && it.synthesis == null && !it.valueClassMemberBridge }
        ?.mapNotNull { def -> classMemberSuspendForwarder(def, host = rootInternalName) }
        ?.takeIf { it.isNotEmpty() }
        ?.let { entries ->
            SuspendForward(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = unit.rootName,
                suspendForwarders = entries,
            )
        }

    // Companion-facade gap: a PLAIN (non-case, non-enum) class's own companion object previously
    // got NO runtime backing at all -- `Point$.class` was written as a completely empty stub
    // (`ClassFileEditor`'s zero-member shape) with no `MODULE$` field, so ANY companion member
    // call, including the "companion factory" `operator fun invoke(...)` idiom, threw a real,
    // reproduced `NoSuchFieldError: MODULE$` at the CONSUMER's runtime -- only ever typechecked.
    // Independent of `ownSpec` above (a plain
    // class can have BOTH its own constructor properties -- PlainAccessors -- AND a companion at
    // once), reusing the EXACT SAME ModuleFacade machinery a plain top-level object and a case
    // class's own companion already get: [objectDef] is the companion's own model,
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
        assume(classDef.nn().isValueClass)
        val constructionMethod = objectDef
            ?.methods
            ?.singleOrNull { it.synthesis is Scala3ValueClassConstructor }
            .nn()
        // The synthesized apply's own param already carries the root type box-impl takes.
        val underlying = constructionMethod.params.single()
        ValueClass(
            rootInternalName = rootInternalName,
            moduleInternalName = moduleInternalName,
            simpleName = unit.rootName,
            accessors = [
                Accessor(underlying.name, JvmDescriptors.descriptorOf(underlying.type)),
            ],
        )
    }

    // A Scala implementor of a TASTY trait gets a mixin forwarder per concrete member that calls the trait's
    // `<name>$` static; the real Kotlin interface declares none.
    val interfaceStaticForwardersSpec = classDef?.takeIf { it.isTrait }?.let {
        InterfaceStaticForwarders(
            rootInternalName = rootInternalName,
            moduleInternalName = null,
            simpleName = unit.rootName,
        )
    }

    return listOfNotNull(
        ownSpec,
        defaultForwardSpec,
        operatorAliasSpec,
        directBoxBridgeSpec,
        valueClassMemberBridgeSpec,
        valueClassErasureBridgeSpec,
        ctorDefaultForwardSpec,
        suspendMemberSpec,
        companionFacadeSpec,
        valueClassConstructionSpec,
        interfaceStaticForwardersSpec,
    ) + (objectDef?.let { nestedSpecsFor(it) }.orEmpty())
}

/**
 * The [RuntimeBackingSpec] for [unit]'s OWN root/companion pair only — never a nested one. See
 * [allFor]'s KDoc for the one unit shape where this now differs from calling [allFor] and taking
 * the first result yourself.
 *
 * Returns null only when [unit] carries a [Scala3ClassDef][halotukozak.kettle.model.scala3.Scala3ClassDef]
 * but no [halotukozak.kettle.model.scala3.Scala3ObjectDef] companion (CaseClass/EnumClass backing needs
 * both). A plain `object` or the `$package` facade — `unit.classDef` null, `unit.objectDef`
 * non-null — now ALWAYS gets a [ModuleFacade] spec: the `NoSuchFieldError: MODULE$` gap this
 * closes affects every such class file Kettle authors, not only the ones with a forwarder to build
 * (a spec with an empty forwarders list still gets a real `MODULE$`, which is strictly better
 * than [KettleClassFileWriter.emptyClass]'s zero-member stub).
 */
companion fun RuntimeBackingSpec.of(unit: Scala3SourceUnit): RuntimeBackingSpec? = allFor(unit).firstOrNull()

/**
 * A private nested class or object is a hidden implementor of a sealed type that exists in the Scala view only;
 * no client can name it and its real JVM class (if any) is the Kotlin compiler's, so neither walk below writes
 * a spec for it or for anything hosted beneath it.
 *
 * One [RuntimeBackingSpec] per STANDALONE nested singleton in [objectDef] — a `nestedObjects`
 * entry with NO matching `nestedClasses` sibling, i.e. a Kotlin `object`/`data object` that is a
 * sealed-hierarchy child declared in its parent's class body (http4k's real `sealed class BodyMode
 * { data object Memory }` shape). Without this, `Body2.Mem` would TYPECHECK (once the
 * mapper/pickler routes it) but fail at EXECUTION with a missing `MODULE$`, exactly like the
 * top-level `object` gap [ModuleFacade] already closed.
 * [JvmDescriptors.internalNameOf] does the SAME `$`-joining [nestedSpecsFor] already uses for a
 * nested case class's companion — no second owner-computation path. Recurses into the standalone
 * object's own [Scala3ObjectDef.nestedObjects] for symmetry with [nestedSpecsFor]'s own recursion,
 * even though the current mapper never nests one two levels deep.
 */
private fun standaloneNestedModuleSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    standaloneNestedModuleSpecsForFunction(objectDef, null)

/**
 * The second argument is the owner of [Scala3ObjectDef] itself (`null` for a top-level object), so an
 * object hosted in a nested class companion qualifies its own nested objects by the real chain
 * (`Outer$Mid$Deep$`), not by a flat `pkg.Mid`.
 */
private val standaloneNestedModuleSpecsForFunction:
    DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, List<RuntimeBackingSpec>> =
    DeepRecursiveFunction { (objectDef, objectOwner) ->
        val pairedNames = objectDef.nestedClasses.map { it.simpleName }.toSet()
        val ownerRef = objectDef.ownRef(objectOwner)
        objectDef.nestedObjects.filterNot { it.simpleName in pairedNames || it.isPrivate }.flatMap { nested ->
            val nestedRef = Scala3TypeRef(null, nested.simpleName, owner = ownerRef)
            val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
            val facade = RuntimeBackingSpec.facadeForwarders(nested)
            val ownSpec = ModuleFacade(
                rootInternalName = nestedRootInternalName,
                moduleInternalName = NES("$nestedRootInternalName$"),
                simpleName = nested.simpleName,
                facade = facade,
                parentInternalName = nested.classParent
                    .takeIf { it != Scala3TypeRef.OBJECT }
                    ?.let { JvmDescriptors.internalNameOf(it) },
                interfaceInternalNames = nested.traitParents.map { JvmDescriptors.internalNameOf(it) },
            )
            [ownSpec] + callRecursive(nestedSpecsForFunction, nested, ownerRef)
        }
    }

/**
 * The [PlainAccessors] spec for a class's own constructor `val`/`var` properties — shared by the
 * top-level `ownSpec` branch above and [nestedSpecsFor] below, so a nested plain class gets exactly
 * the same accessor resolution ([PlainAccessorRuntimeBacking]) a top-level one already does.
 *
 * Excludes an `isAbstract` [Scala3ValDef]: an abstract property (e.g. an open class re-declaring an
 * inherited Kotlin interface property, like `kotlin.collections.AbstractList` re-abstracting
 * `Collection.size`) has no concrete implementation on THIS class to back -- real, measured crash
 * without this filter: `PlainAccessorRuntimeBacking` wrote a brand-new, non-final `size()` forwarder
 * directly onto `AbstractList.class` (`INVOKEVIRTUAL getSize(); IRETURN`), which collides with the
 * REAL, inherited, Kotlin-compiled `AbstractCollection.size()` -- a permanently `final` Java-interop
 * bridge method completely unrelated to this property's own getter -- producing a real JVM
 * `IncompatibleClassChangeError: class AbstractList overrides final method
 * AbstractCollection.size()I` the moment anything loads the class. A genuinely abstract property has
 * nothing to forward to yet; only a concrete class further down the hierarchy should ever get backing
 * for it.
 *
 * Also excludes a `valueClassMemberBridge` [Scala3ValDef] (`kotlin.Result.isFailure`, real compiled
 * `isFailure-impl(Object): Boolean`, static-only, no field of that name exists to back a plain
 * accessor from): real, measured gap -- this property was silently routed through THIS accessor
 * kind, which assumes a real instance FIELD under the property's own name, producing a
 * `NoSuchMethodError` (the bogus accessor either never matched the real class shape or patched a
 * wrong body) the moment anything calls `result.isFailure`. [ValueClassMemberBridgeRoot]'s own spec
 * (see its KDoc) backs it correctly instead.
 */
private fun plainAccessorsSpec(
    rootInternalName: NonEmptyString,
    simpleName: NonEmptyString,
    values: List<Scala3ValDef>,
): PlainAccessors = PlainAccessors(
    rootInternalName = rootInternalName,
    moduleInternalName = null,
    simpleName = simpleName,
    accessors = values
        .asSequence()
        .filterNot { it.isAbstract || it.valueClassMemberBridge || it.directBridgeGetter }
        .map {
            Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable)
        }.toList(),
)

/**
 * One [RuntimeBackingSpec] per nested case OR plain class in [objectDef], recursing into each one's
 * own companion. A nested case class gets a [CaseClass] spec; a nested plain
 * (non-case, non-enum, non-trait) class with constructor properties gets [plainAccessorsSpec] instead
 * — the same PlainAccessors mechanism a top-level plain class already gets. [JvmDescriptors.internalNameOf]
 * does the `$`-joining — byte-identical to kotlinc's own real nested-class JVM naming (see that
 * function's own KDoc). Also yields one spec per STANDALONE nested singleton — see
 * [standaloneNestedModuleSpecsFor].
 */
private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    nestedSpecsForFunction(objectDef, null)

private fun Scala3ObjectDef.ownRef(owner: Scala3TypeRef?): Scala3TypeRef =
    if (owner == null) Scala3TypeRef.inPackage(packageName, simpleName) else Scala3TypeRef(null, simpleName, owner = owner)

private val nestedSpecsForFunction: DeepRecursiveFunction2<Scala3ObjectDef, Scala3TypeRef?, List<RuntimeBackingSpec>> =
    DeepRecursiveFunction { (objectDef, objectOwner) ->
        objectDef.nestedClasses.filterNot { it.isPrivate }.flatMap { cls ->
            val nestedRef = Scala3TypeRef(null, cls.simpleName, owner = requireNotNull(cls.owner))
            val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
            val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
            val ownSpecs = when {
                cls.isEnum -> {
                    listOfNotNull(
                        nestedCompanion?.let { companion ->
                            EnumClass(
                                rootInternalName = nestedRootInternalName,
                                moduleInternalName = NES("$nestedRootInternalName$"),
                                simpleName = cls.simpleName,
                                entryNames = companion.enumCases.sortedBy { it.ordinal }.map { it.name },
                                accessors = plainAccessorsSpec(nestedRootInternalName, cls.simpleName, cls.values)
                                    .accessors,
                            )
                        },
                    )
                }

                cls.isCase -> {
                    [
                        CaseClass(
                            rootInternalName = nestedRootInternalName,
                            moduleInternalName = NES("$nestedRootInternalName$"),
                            simpleName = cls.simpleName,
                            accessors = cls.caseAccessors.map {
                                Accessor(it.name, JvmDescriptors.descriptorOf(it.type))
                            },
                            // Partial `copy` is TOP-LEVEL-data-class only (see
                            // CaseClassSynthesis.classMembers' `synthesizePartialCopy` KDoc) -- a nested case
                            // class never carries a Scala3DefDef whose synthesis is Scala3CopyOverload, so no
                            // entry is produced here.
                            copyOverloads = cls.methods.mapNotNull { m -> m.synthesis as? Scala3CopyOverload }
                                .map { CopyOverload(it.suppliedIndices) },
                        ),
                    ]
                }

                !cls.isEnum && !cls.isTrait && cls.values.any { !it.isAbstract && !it.valueClassMemberBridge } -> {
                    [plainAccessorsSpec(nestedRootInternalName, cls.simpleName, cls.values)]
                }

                else -> {
                    []
                }
            }
            ownSpecs + (nestedCompanion?.let { callRecursive(nestedSpecsForFunction, it, cls.owner) }.orEmpty())
        } + callRecursive(standaloneNestedModuleSpecsForFunction, objectDef, objectOwner)
    }

/**
 * One [Forwarder] per public member of [objectDef], targeting the real Kotlin JVM host [Task 1/2][
 * halotukozak.kettle.model.scala3.Scala3DefDef.jvmOwnerInternalName] recorded — falling back to the
 * object's own [halotukozak.kettle.model.scala3.Scala3ObjectDef.jvmFacadeInternalName] when a member's own
 * owner is `null`. A member whose type is not descriptor-representable or whose own host is unknown
 * is dropped from the list rather than propagating an exception into the caller's build: [RuntimeBackingSpec.of]
 * must never throw.
 *
 * A generic method (`typeParams.isNotEmpty()`) is not filtered out here. Its erasure
 * IS already computable: a bare type-parameter reference erases to `Ljava/lang/Object;`
 * ([JvmDescriptors.descriptorOf]'s `isTypeParamRef` branch, unchanged), and an applied reference
 * whose own type argument is a type parameter (e.g. `Box<A>`) erases to its raw head's descriptor
 * (the same [JvmDescriptors] rule every non-generic applied-type forwarder also relies on) — the
 * exact JVM erasure rule, not a guess. `runCatching` below still catches the case a
 * genuinely-unrepresentable type reaches here (e.g. an owner-qualified ref), so a computation
 * failure still safely drops that one forwarder rather than throwing.
 *
 * @param companionOuterInternalName non-null ONLY when [objectDef] is a COMPANION object's
 *   TASTY-side model — the outer class's internal name, so each forwarder can carry
 *   the `GETSTATIC outer.<CompanionSimpleName> Louter$CompanionSimpleName;` shape a companion's
 *   singleton actually needs, in place of the plain-object `GETSTATIC host.INSTANCE` shape. Null
 *   for the `$package` facade and plain top-level `object` callers, which really do use `INSTANCE`.
 */
companion fun RuntimeBackingSpec.facadeForwarders(
    objectDef: Scala3ObjectDef,
    companionOuterInternalName: NonEmptyString? = null,
): FacadeForwarders {
    // A companion class's own simple Kotlin name (the Kotlin-real, `$`-joined internal name's last
    // segment, e.g. "Companion" from "kettle/sample/Point$Companion") IS the outer class's static
    // field name holding it — Kotlin's own, measured convention.
    fun companionFieldNameFor(hostInternalName: NonEmptyString): NonEmptyString? =
        companionOuterInternalName?.let { hostInternalName.substringAfterLast('$') }

    // Computed ONCE from the full, unfiltered member list -- Scala3TreePickler's own
    // pickleObject makes the identical call over the identical list, so the two sides can never
    // disagree about which colliding vararg overload gets which real JVM name.
    val varargTargetNames = VarargOverloadDisambiguation.targetNames(objectDef.methods)

    val methodForwarders = objectDef.methods.mapNullable { def ->
        // Found 2026-08-29 (feature-showcase example): a synthesized default-forward or
        // operator-alias `def` is NOT an ordinary same-named passthrough -- its real host method is a
        // DIFFERENT name/descriptor (a `$default` bounce, or the unaliased operator name), which
        // `defaultForwarders`/`operatorAliases` below already builds correctly. Falling through to an
        // ordinary [Forwarder] here targets a same-named host method that never exists, always failing
        // verify() and printing confusing skip noise (harmless -- the correct forwarder still emits
        // right after). A suspend def is routed into suspendForwarders below instead (diagnosed
        // distinctly, even though the body shape is otherwise identical); a synthesized value-class
        // construction entry is excluded for the same reason -- its real host method is `box-impl` on
        // the ROOT class, a different owner than an ordinary companion forwarder would target.
        assume(def.synthesis == null && def.suspendClause == null)
        val host = def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName
        assumeNotNull(host)
        // A def carrying a direct-position Result marker (return, a param, or the receiver) that
        // ALSO gets a real DirectBoxBridge must not ALSO get this ordinary forwarder: the
        // ordinary shape is typed `Lkotlin/Result;` at the bridged position, a descriptor real
        // kotlinc never compiles there, so it would always fail its own verify() and print a
        // misleading skip for a member the bridge already backs. Suppression is keyed off
        // whether buildDirectBoxBridge ACTUALLY builds for this exact def -- a def whose bridge
        // fails to build (a real, measured divergence) keeps its ordinary forwarder here, so its
        // own located skip still surfaces rather than going silent.
        if (def.directBridgeReturn || def.directBridgeParamIndices.isNotEmpty() ||
            def.directBridgeReceiver
        ) {
            val bridgeReceiverSource = when {
                def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
                companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
                else -> DefaultReceiverSource.GETSTATIC_INSTANCE
            }
            assume(
                buildDirectBoxBridge(
                    def,
                    host = host,
                    receiverSource = bridgeReceiverSource,
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldNameFor(host),
                ) == null,
            )
        }
        // Kotlin context parameters erase to ORDINARY LEADING JVM parameters -- measured by javap:
        // `context(l: Logger) fun greet(name: String)` compiles to `greet(Logger, String)`, i.e.
        // Context, then ExtensionReceiver, then Regular -- the exact order Scala3TreePickler.defDef()
        // writes the clauses in, so the forwarder descriptor built here lines up with the real host
        // method. A mismatch would emit a NoSuchMethodError at the first real call (what
        // ContextParameterAcceptanceTest rules out).
        // kotlinc erases a BOUNDED method type parameter to its FIRST bound, not to Object -- without
        // this map the forwarder's descriptor cannot match the real host method and gets skipped
        // (measured). A multi-bound parameter's facade descriptor uses the Scala erasure instead.
        val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
        Forwarder(
            name = scalaJvmName(NES(varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name.toString())),
            descriptor = descriptors.facade,
            hostDescriptor = descriptors.host,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            // An @JvmName-renamed declaration's real compiled method name diverges
            // from its Kotlin source name (http4k's `@JvmName("create") operator fun invoke`) --
            // target the real name, falling back to `def.name` for every non-diverging member.
            hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            // A value-class-erased `fun` forwards to kotlinc's name-mangled method.
            hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
            reifiedClassParams = def.reifiedClassParams,
        )
    }
    // One Forwarder per suspend member -- the SAME Forwarder-building shape as methodForwarders
    // above (a suspend function's real ABI diverges from an ordinary one only by one extra trailing
    // reference parameter and an Object return, both already carried in def's own descriptor via
    // VarargOverloadDisambiguation.descriptorsOf's suspend-aware branch) -- kept as a SEPARATE
    // list so SuspendForward's own verify step can diagnose a suspend-specific
    // mismatch distinctly.
    val suspendForwarders = objectDef.methods.mapNullable { def ->
        assumeNotNull(def.suspendClause)
        assume(def.synthesis == null)
        val host = def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName
        assumeNotNull(host)
        val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
        // A suspend forwarder's own direct-position kotlin.Result PARAMETER needs the identical
        // unbox-before-call step DirectBoxBridge builds for an ordinary function -- kotlinc
        // erases a direct Result position to bare Object identically whether the function
        // suspends or not. Offset by this def's own leading context-parameter/receiver clause
        // count: def.directBridgeParamIndices are 0-based into def.params alone, never the full
        // descriptor's own parameter list (descriptorsOf prepends contextParams/receiverParam as
        // "leading" before "own"). The RETURN position never diverges for a suspend forwarder --
        // descriptorsOf already hardcodes it to Object on both facade and host (see its own
        // KDoc) -- the box-impl step there is a pure body concern (ModuleFacadeRuntimeBacking),
        // never a descriptor one.
        val leadingCount = def.contextParams.size + (if (def.receiverParam != null) 1 else 0)
        val bridgedParamIndices = def.directBridgeParamIndices.map { it + leadingCount }.toSet()
        val hostDescriptor = DirectBoxBridgeRuntimeBacking.substituteObjectAt(
            descriptors.host,
            bridgedParamIndices,
        )
        Forwarder(
            name = scalaJvmName(NES(varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name.toString())),
            descriptor = descriptors.facade,
            hostDescriptor = hostDescriptor,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
            directBridgeReturn = def.directBridgeReturn,
            directBridgeParamIndices = bridgedParamIndices,
            boxedReturn = def.boxedReturn(),
        )
    }
    // A top-level/module/companion `val` property (objectDef.values) had NO forwarder
    // at all before this -- only methods were ever walked. Its real JVM host method is Kotlin's own
    // `get<Name>` getter, never the bare property name TASTY calls it by -- forwarding under the
    // bare name is exactly what produced a real, reproduced NoSuchMethodError.
    val valueForwarders = objectDef.values.mapNullable { value ->
        // A getter-less, @JvmField-hoisted value has no Kotlin getter to forward
        // to at all -- it is routed to fieldForwarders below instead.
        assume(value.jvmGetterName != null || value.jvmFieldName == null)
        assume(!value.directBridgeGetter)
        val host = value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName
        assumeNotNull(host)
        val descriptor = catchToNull { JvmDescriptors.methodDescriptor([], value.type) }.nn()

        Forwarder(
            name = value.targetName ?: value.name,
            descriptor = descriptor,
            hostInternalName = host,
            hostIsStatic = value.jvmOwnerIsStatic,
            // value.jvmGetterName, when present, is the REAL compiled getter name straight from
            // metadata -- INCLUDING kotlinc's own mangle hash for a value-class-typed property
            // (`Duration.Companion.ZERO`'s real `getZERO-UwyO8pc`, measured) -- preferred over
            // the unmangled naming-convention guess, which only matches when no mangle applies.
            hostName = value.jvmGetterName ?: kotlinGetterName(value.name),
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    // A module/object/companion's own MUTABLE value gets a setter forwarder too -- mirrors
    // valueForwarders' own getter shape immediately above, dispatching to the real compiled
    // set<Name> instance method (javap-confirmed on kotlin-logging-jvm's own
    // KotlinLoggingConfiguration: setLoggerFactory/setLogStartupMessage), never a direct field
    // write (a Kotlin object's own var compiles a PRIVATE static field plus a real PUBLIC INSTANCE
    // setter method -- the field itself may not even be stably visible/named across kotlinc
    // versions).
    val setterForwarders = objectDef.values.mapNullable { value ->
        assume(value.isMutable)
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val descriptor = catchToNull { JvmDescriptors.methodDescriptor([value.type], Scala3TypeRef.UNIT) }.nn()
        Forwarder(
            // The facade's own exposed name must be the REAL JVM-legal, NameTransformer-encoded
            // name (`mutable_$eq`), not the bare TASTY-visible `mutable_=` -- real scalac's own
            // compiled call site for an assignment invokes the ENCODED name (measured via the
            // same mechanism scalaJvmName's own KDoc documents for an operator alias;
            // mutableSetterDefDef's own TASTY DEFDEF name stays unencoded, matching dotc).
            name = scalaJvmName(NES("${value.name}_=")),
            descriptor = descriptor,
            hostInternalName = host,
            hostIsStatic = value.jvmOwnerIsStatic,
            hostName = kotlinSetterName(value.name),
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    // A getter-less, @JvmField-hoisted companion val (KmProperty.getterSignature == null,
    // KmProperty.fieldSignature set -- http4k's real Status.OK shape) has no Kotlin getter at all;
    // its real backing is a static FIELD read instead. Inside a companion object that field is
    // hoisted onto the immediate OUTER class (companionOuterInternalName); a plain top-level object
    // has no hoisting, so the field sits on the object class itself (host) -- the documented,
    // stable Kotlin @JvmField JVM-ABI convention.
    val fieldForwarders = objectDef.values.mapNullable { value ->
        assume(value.jvmGetterName == null)
        assumeNotNull(value.jvmFieldName)
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val descriptor = catchToNull { JvmDescriptors.methodDescriptor([], value.type) }.nn()
        FieldForwarder(
            name = value.targetName ?: value.name,
            descriptor = descriptor,
            fieldOwnerInternalName = companionOuterInternalName ?: host,
            fieldName = value.jvmFieldName.nn(),
        )
    }
    // One DefaultForwarder per trailing-default-suffix overload
    // among objectDef.methods (a top-level function, a plain object's own method, or a case/enum
    // class's own companion method) -- see buildDefaultForwarder's own KDoc for the receiver-shape
    // decision (NONE/GETSTATIC_INSTANCE/GETSTATIC_COMPANION_FIELD).
    val defaultForwarders = objectDef.methods.mapNullable { def ->
        assume(def.synthesis is Scala3DefaultForward)
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val receiverSource = when {
            def.receiverParam != null -> DefaultReceiverSource.LOAD_LEADING_PARAM
            def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
            companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        buildDefaultForwarder(
            def,
            host = host,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    // One OperatorAlias per operator-alias forwarder among objectDef.methods -- a plain
    // Kotlin `object`'s own operator member function (e.g. `object Origin { operator fun plus(...) }`)
    // or a companion's own operator member function (e.g. `companion object { operator fun invoke(...) }`)
    // both reach this FACADE path. `def.receiverParam != null` (an EXTENSION operator) is
    // DELIBERATELY excluded here -- it is routed through `extensionOperatorAliasForwarders` below
    // instead, as an ordinary [Forwarder], not an [OperatorAlias]: measured that `buildOperatorAlias`'s
    // own descriptor computation (`def.params` only, no receiver) computes the WRONG descriptor for
    // an extension operator's real host method -- that method is STATIC with the receiver as an
    // ordinary LEADING parameter (exactly the same shape the primary, dot-syntax `Forwarder` for the
    // SAME function already targets correctly, proven end-to-end by rung-3 evidence).
    // Same receiver-shape decision as defaultForwarders above.
    val operatorAliases = objectDef.methods.mapNullable { def ->
        assume(def.synthesis is Scala3OperatorAlias && def.receiverParam == null)
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val receiverSource = when {
            def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
            companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        buildOperatorAlias(
            def,
            host = host,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    // One DirectBoxBridge per top-level/object/companion function carrying any of the three marker
    // fields (Scala3DefDef.directBridgeReturn/directBridgeParamIndices/directBridgeReceiver) -- a
    // direct, non-nullable kotlin.Result<T> position real kotlinc never boxes itself. Excludes every
    // SYNTHESIZED sibling (default-forward/operator-alias/suspend/value-class-construction) the same
    // way methodForwarders' own primary-shaped filter does above -- those siblings call through to a
    // DIFFERENT real host shape ($default bounce, unaliased operator method, ...), which this
    // bridge's own bare-Object-descriptor assumption does not hold for. Same receiver-shape decision
    // as operatorAliases immediately above.
    val getterBridges = objectDef.values.mapNullable { value ->
        assume(value.directBridgeGetter)
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val receiverSource = when {
            value.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
            companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        buildGetterBridge(
            value,
            host = host,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    val directBoxBridges = objectDef.methods.mapNullable { def ->
        assume(def.synthesis == null && def.suspendClause == null)
        assume(
            def.directBridgeReturn || def.directBridgeParamIndices.isNotEmpty() || def.directBridgeReceiver,
        )
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val receiverSource = when {
            def.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
            companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        buildDirectBoxBridge(
            def,
            host = host,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    // The extension-operator gap: an EXTENSION operator's alias
    // (`def.synthesis is Scala3OperatorAlias && def.receiverParam != null`) reuses the ORDINARY
    // [Forwarder] shape, not [OperatorAlias] -- its real host method is a STATIC method whose receiver
    // is an ordinary leading parameter, structurally IDENTICAL to the primary, dot-syntax `Forwarder`
    // this SAME function already gets from `methodForwarders` above (which `methodForwarders`'s own
    // `def.synthesis is Scala3OperatorAlias` filter deliberately excludes THIS alias `def` from, so
    // there is no double-forwarder). `hostName` carries the REAL, unaliased Kotlin method name
    // (`plus`), `name` carries the NameTransformer-encoded JVM-legal alias name (`$plus`) -- the exact
    // split [Forwarder.hostName] was already built for (originally property getters). Zero new
    // `DefaultReceiverSource` variant, zero [OperatorAliasRuntimeBacking]/[ModuleFacadeRuntimeBacking]
    // change needed: [ModuleFacadeRuntimeBacking.apply]'s existing `Forwarder`-processing loop
    // already verifies-against-real-bytes and emits this exact INVOKESTATIC-with-full-descriptor
    // shape.
    val extensionOperatorAliasForwarders = objectDef.methods.mapNullable { def ->
        val realName = (def.synthesis as? Scala3OperatorAlias).nn().realMethodName
        assumeNotNull(def.receiverParam)
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
        Forwarder(
            name = scalaJvmName(def.name),
            descriptor = descriptors.facade,
            hostDescriptor = descriptors.host,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            hostName = realName,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    val collisionsResolved = resolveVarargDescriptorCollisions(
        methodForwarders + valueForwarders + setterForwarders + extensionOperatorAliasForwarders,
        objectDef.jvmFacadeInternalName ?: objectDef.simpleName,
    )
    return FacadeForwarders(
        forwarders = collisionsResolved.forwarders,
        defaultForwarders = defaultForwarders,
        operatorAliases = operatorAliases,
        fieldForwarders = fieldForwarders,
        varargCollisionDiagnostics = collisionsResolved.varargCollisionDiagnostics,
        suspendForwarders = suspendForwarders,
        directBoxBridges = directBoxBridges + getterBridges,
    )
}

/**
 * The residual safety net: [VarargOverloadDisambiguation.targetNames] already renamed every
 * collision it could safely disambiguate (the ordinary, common case now), so by the time this runs
 * a colliding GROUP only remains when the disambiguation itself DECLINED to name it (two elements
 * with the same simple name, or a generated name that would clash with an existing member). Emitting
 * both under the same name+descriptor is impossible
 * ([ClassFileEditor.Emitter.method] silently declines a duplicate), and emitting one silently would
 * mean a consumer's call to the other lands on the WRONG method -- the worst outcome. BOTH revert to
 * their array-shaped descriptors instead, reproducing exactly today's already-working behaviour, at
 * the cost of `T*` syntax not linking for them -- never a silent guess.
 */
private fun resolveVarargDescriptorCollisions(
    forwarders: List<Forwarder>,
    facadeName: NonEmptyString,
): FacadeForwarders {
    val groups = forwarders.groupBy { it.name to it.descriptor }
    val collidingGroups = groups.filterValues { group ->
        group.size > 1 && group.any { it.varargElementInternalName != null }
    }
    val collidingSet = collidingGroups.values.flatten().toSet()
    val resolved = forwarders.map { fwd ->
        if (fwd in collidingSet && fwd.varargElementInternalName != null) {
            fwd.copy(descriptor = fwd.hostDescriptor, varargElementInternalName = null)
        } else {
            fwd
        }
    }
    val diagnostics = collidingGroups.map { [key, group] ->
        val [name, facadeDescriptor] = key
        "kettle: $facadeName.$name has ${group.size} overloads whose repeated parameters both erase to " +
            "$facadeDescriptor (${group.joinToString(", ") { it.hostDescriptor }}) and could not be given " +
            "distinct JVM names -- all reverted to their array descriptors; Scala T* call syntax will " +
            "not link for them"
    }
    return FacadeForwarders(resolved, [], varargCollisionDiagnostics = diagnostics)
}

/**
 * Builds one [DefaultForwarder] for [def] (a default-argument overload (a trailing run, or one
 * non-trailing drop) -- `def.synthesis` must be a [Scala3DefaultForward]; returns null otherwise, or when a
 * type is not descriptor-representable) that lands on [host], its own `<name>$default` real host.
 * The `$default` descriptor lists every original parameter in declaration order, interleaving
 * dropped ones at their [Scala3DefaultForward.mask] positions -- the same walk
 * [DefaultForwarderRuntimeBacking.emitBody] uses. [receiverSource] decides how the SEPARATE
 * `$default` receiver argument (if the original function is an instance member) is obtained; when
 * it needs one, [host] IS that receiver's static JVM type. Mirrors [facadeForwarders]'s own
 * never-throw contract: a computation failure drops just this one forwarder.
 */
private fun buildDefaultForwarder(
    def: Scala3DefDef,
    host: NonEmptyString,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: NonEmptyString? = null,
    companionFieldName: NonEmptyString? = null,
    valueClassUnderlying: Scala3Param? = null,
): DefaultForwarder? = nullable {
    val forward = (def.synthesis as? Scala3DefaultForward).nn()
    // kotlinc erases a bounded type parameter to its bound, so the real `$default` host's
    // slots carry the bound, not Object -- an unbounded one still erases to Object.
    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
    val facadeBounds = def.typeParams.associate { it.name to (it.scalaErasure ?: it.upperBound) }
    // A suspend function's compiled ABI appends the Continuation after the real parameters and
    // returns Object, both in the new method itself and in the `$default` it forwards to.
    val continuationType = def.suspendClause?.param?.type
    val returnType = if (continuationType != null) Scala3TypeRef.OBJECT else def.returnType
    val objectDescriptor = "Ljava/lang/Object;"
    catchToNull {
        val descriptor = JvmDescriptors.methodDescriptor(
            listOfNotNull(def.receiverParam?.type) + def.params.map { it.type } + listOfNotNull(continuationType),
            returnType,
            facadeBounds,
        )
        val receiverDescriptor = when (receiverSource) {
            DefaultReceiverSource.NONE -> {
                ""
            }

            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                JvmDescriptors.descriptorOf(
                    requireNotNull(def.receiverParam) {
                        "${def.name}: LOAD_LEADING_PARAM needs a receiverParam"
                    }.type,
                    typeParamBounds,
                )
            }

            else -> {
                valueClassUnderlying?.let { JvmDescriptors.descriptorOf(it.type, typeParamBounds) } ?: "L$host;"
            }
        }
        val totalCount = def.params.size + forward.droppedParams.size
        require(
            Integer.bitCount(forward.mask) == forward.droppedParams.size && forward.mask ushr totalCount == 0,
        ) {
            "${def.name}: mask ${forward.mask} does not describe ${forward.droppedParams.size} dropped of $totalCount params"
        }
        var suppliedIdx = 0
        var droppedIdx = 0
        val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
            // kotlinc compiles a direct kotlin.Result position of `$default` as bare Object.
            if (forward.mask and (1 shl i) != 0) {
                val type = forward.droppedParams[droppedIdx++].type
                if (i in forward.droppedDirectResultIndices) objectDescriptor else JvmDescriptors.descriptorOf(type, typeParamBounds)
            } else {
                val index = suppliedIdx++
                if (index in def.directBridgeParamIndices) {
                    objectDescriptor
                } else {
                    JvmDescriptors.descriptorOf(def.params[index].type, typeParamBounds)
                }
            }
        }
        val continuationDescriptor = continuationType?.let { JvmDescriptors.descriptorOf(it, typeParamBounds) } ?: ""
        val defaultMethodDescriptor = "($receiverDescriptor$fullParamDescriptors$continuationDescriptor" +
            "ILjava/lang/Object;)" +
            (if (continuationType == null && def.directBridgeReturn) objectDescriptor else JvmDescriptors.descriptorOf(returnType, typeParamBounds))
        DefaultForwarder(
            name = scalaJvmName(def.name),
            descriptor = descriptor,
            hostInternalName = host,
            defaultMethodDescriptor = NES(defaultMethodDescriptor),
            receiverSource = receiverSource,
            mask = forward.mask,
            droppedParamDescriptors = forward.droppedParams.map {
                JvmDescriptors.descriptorOf(it.type, typeParamBounds)
            },
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
            hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
            isSuspend = continuationType != null,
            hostNameResolution = if (def.valueClassMangledHost || valueClassUnderlying != null) {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
            underlyingFieldName = valueClassUnderlying?.name,
            boxedReturn = def.boxedReturn(),
        )
    }
}

/**
 * Builds one [OperatorAlias] for [def] (a synthesized operator-alias forwarder -- `def.synthesis`
 * must be a [Scala3OperatorAlias] -- or a member whose name is not a plain identifier, see
 * [encodedNameForwardDescriptor]; returns null otherwise, or when a type is not descriptor-representable) that
 * lands on [host], the real class declaring the alias's plain-named method. [def]'s own
 * `name`/`params`/`returnType` are IDENTICAL to that real method's (see [Scala3OperatorAlias]'s
 * own KDoc), so unlike [buildDefaultForwarder] this new method's descriptor is the SAME as the real
 * method's -- no receiver descriptor, no mask/marker suffix. Mirrors [facadeForwarders]'s own
 * never-throw contract: a computation failure drops just this one alias.
 */
private fun buildOperatorAlias(
    def: Scala3DefDef,
    host: NonEmptyString,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: NonEmptyString? = null,
    companionFieldName: NonEmptyString? = null,
): OperatorAlias? = nullable {
    val operatorRealName = (def.synthesis as? Scala3OperatorAlias)?.realMethodName
    val encodedMemberDescriptor = ifOrNull(operatorRealName == null) { encodedNameForwardDescriptor(def) }
    assume(operatorRealName != null || encodedMemberDescriptor != null)
    return catchToNull {
        OperatorAlias(
            name = scalaJvmName(def.name),
            descriptor = encodedMemberDescriptor ?: JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType),
            hostInternalName = host,
            // Target the real @JvmName-compiled method name, falling back to the
            // Kotlin operator name (realName) for every non-diverging alias.
            realMethodName = def.jvmMethodName ?: operatorRealName ?: def.name,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

/**
 * The descriptor shared by [def] and its real host method when [def] is an unsynthesized, directly
 * forwardable member whose name is not a plain identifier -- scalac compiles a call to it under the
 * encoded name [scalaJvmName], which the real class does not declare, so a forwarder under that name is
 * added. Null for every other def, for a shape whose facade and host descriptors differ or whose host
 * name is mangled, and for a name kotlinc itself mangled with the value-class `-impl` suffix: that name
 * belongs to a static helper with a different descriptor, not to a user-declared member.
 */
private fun encodedNameForwardDescriptor(def: Scala3DefDef): NonEmptyString? = nullable {
    assume(def.synthesis == null && def.name != CONSTRUCTOR_NAME && scalaJvmName(def.name) != def.name)
    assume(!def.valueClassMangledHost && !def.valueClassMemberBridge)
    assume(def.jvmMethodName?.endsWith("-impl") != true)
    assume(!def.directBridgeReturn && def.directBridgeParamIndices.isEmpty() && !def.directBridgeReceiver)
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    assume(descriptors.facade == descriptors.host)
    descriptors.facade
}

/**
 * Builds one [ValueClassMemberBridge] for [def] (`def.valueClassMemberBridge`; returns null when
 * unmarked, or when a type is not descriptor-representable). [underlyingFieldName] is the value
 * class's own single constructor parameter's name, read by [ValueClassMemberBridgeRuntimeBacking]
 * only for the shape-1 (static-twin) fallback. Mirrors [buildDirectBoxBridge]'s own never-throw
 * contract: a computation failure drops just this one bridge.
 *
 * `hostName` is ALWAYS [def]'s own plain, unmangled Kotlin source name -- deliberately NEVER
 * `def.jvmMethodName` (unlike every other builder in this file, which needs the real, already-known
 * exact host name for a direct-match forwarder). [ValueClassMemberBridge.hostName]'s own contract is
 * "name PREFIX of the real target (`<hostName>-impl` or `<hostName>-<hash>`)" --
 * [ValueClassMemberBridgeRuntimeBacking.resolve] discovers the real mangled suffix itself via an ASM
 * prefix scan. On the metadata front-end path, `def.jvmMethodName` already carries the FULL real
 * mangled name (metadata's own `KmFunction.signature.name`, e.g. `"plus-LRDsOJo"` for real
 * `kotlin.time.Duration.plus`) -- passing that straight through as `hostName` would make the scan
 * look for a second, nonexistent `"plus-LRDsOJo-"` prefix and skip every real Duration bridge
 * (measured against the real derived-stdlib slice over the real `kotlin.time.Duration` class).
 */
private fun buildValueClassMemberBridge(
    def: Scala3DefDef,
    host: NonEmptyString,
    underlyingFieldName: NonEmptyString,
): ValueClassMemberBridge? = if (!def.valueClassMemberBridge || def.synthesis != null) {
    null
} else {
    catchToNull {
        val leadingCount = def.contextParams.size + (if (def.receiverParam != null) 1 else 0)
        val receiverIndex = def.contextParams.size
        val bridgedParams = def.directBridgeParamIndices.map { it + leadingCount } +
            listOfNotNull(receiverIndex.takeIf { def.directBridgeReceiver })
        VarargOverloadDisambiguation.descriptorsOf(def)?.let { descriptors ->
            ValueClassMemberBridge(
                name = scalaJvmName(def.name),
                descriptor = descriptors.facade,
                hostInternalName = host,
                hostName = def.name,
                underlyingFieldName = underlyingFieldName,
                returnBridged = def.directBridgeReturn,
                paramBridgedIndices = bridgedParams.toSet(),
            )
        }
    }
}

/**
 * [buildValueClassMemberBridge]'s property-getter sibling: a zero-arg bridge for [value]
 * (`value.valueClassMemberBridge`; returns null when unmarked, or when the type is not
 * descriptor-representable) -- same two-shape resolution
 * ([ValueClassMemberBridgeRuntimeBacking.resolve] doesn't distinguish a property getter from a
 * zero-arg method; both are just a zero-arg [ValueClassMemberBridge.descriptor]). [resolve] matches
 * `"<hostName>-<hash>"` by PREFIX, so `hostName` must be the real getter's UNMANGLED base name --
 * `kotlinGetterName(value.name)` ("absoluteValue" -> "getAbsoluteValue"), never [value]'s own
 * [Scala3ValDef.jvmGetterName] (already the FULL real name INCLUDING the mangle hash, e.g.
 * `getAbsoluteValue-UwyO8pc` for real `kotlin.time.Duration` -- using it here would have `resolve`
 * search for a second, nonexistent hash suffix appended after the first).
 */
private fun buildValueClassMemberBridge(
    value: Scala3ValDef,
    host: NonEmptyString,
    underlyingFieldName: NonEmptyString,
): ValueClassMemberBridge? = ifOrNull(value.valueClassMemberBridge) {
    catchToNull {
        ValueClassMemberBridge(
            name = value.name,
            descriptor = JvmDescriptors.methodDescriptor([], value.type),
            hostInternalName = host,
            hostName = kotlinGetterName(value.name),
            underlyingFieldName = underlyingFieldName,
        )
    }
}

/**
 * Builds the bridge for a read-only property of a generic value class ([value]`.directBridgeGetter`; null when
 * unmarked or not descriptor-representable): a getter named like the property that returns the box class, calling
 * the real getter -- `getName` or `getName-<hash>`, returning the erased underlying type -- and boxing its result.
 */
private fun buildGetterBridge(
    value: Scala3ValDef,
    host: NonEmptyString,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: NonEmptyString? = null,
    companionFieldName: NonEmptyString? = null,
): DirectBoxBridge? = ifOrNull(value.directBridgeGetter) {
    catchToNull {
        DirectBoxBridge(
            name = value.name,
            descriptor = JvmDescriptors.methodDescriptor([], value.type),
            hostInternalName = host,
            hostName = value.jvmGetterName ?: kotlinGetterName(value.name),
            hostDescriptor = NES("()Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

/**
 * Builds one [DirectBoxBridge] for [def] (`def.directBridgeReturn` and/or
 * `def.directBridgeParamIndices` and/or `def.directBridgeReceiver` set; returns null when none of
 * the three markers is set, or when a type is not descriptor-representable) that lands on [host].
 * [def]'s own `descriptor` is the TASTY-declared shape, built over the FULL
 * context+receiver+params+trailing parameter list -- the same order
 * `VarargOverloadDisambiguation.descriptorsOf` builds a real host descriptor in -- with real
 * `kotlin.Result[T]` at every bridged position; `hostDescriptor` substitutes `Ljava/lang/Object;` at
 * exactly those same positions, matching kotlinc's own real, measured direct-position ABI. Omits
 * `typeParamBounds` exactly like the pre-existing return/param computation did -- a bounded method
 * type parameter at a bridged position is a recorded, pre-existing residual, not fixed here. Mirrors
 * [facadeForwarders]'s own never-throw contract: a computation failure drops just this one bridge.
 */
private fun buildDirectBoxBridge(
    def: Scala3DefDef,
    host: NonEmptyString,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: NonEmptyString? = null,
    companionFieldName: NonEmptyString? = null,
): DirectBoxBridge? = nullable {
    assume(def.directBridgeReturn || def.directBridgeParamIndices.isNotEmpty() || def.directBridgeReceiver)
    catchToNull {
        val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
        val all = leading + def.params.map { it.type } + listOfNotNull(def.suspendClause?.param?.type)
        val bridged = (if (def.directBridgeReceiver) setOf(def.contextParams.size) else emptySet()) +
            def.directBridgeParamIndices.map { it + leading.size }
        val descriptor = JvmDescriptors.methodDescriptor(all, def.returnType)
        val receiverOffset = def.contextParams.size
        val hostParamDescriptors = all.mapIndexed { index, type ->
            if (index in bridged) {
                val key = if (def.directBridgeReceiver && index == receiverOffset) {
                    Scala3DefDef.BRIDGE_RECEIVER
                } else {
                    index - leading.size
                }
                def.directBridgeUnderlying[key]?.let(JvmDescriptors::descriptorOf) ?: "Ljava/lang/Object;"
            } else {
                JvmDescriptors.descriptorOf(type)
            }
        }
        val hostReturnDescriptor = if (def.directBridgeReturn) {
            def.directBridgeUnderlying[Scala3DefDef.BRIDGE_RETURN]?.let(JvmDescriptors::descriptorOf)
                ?: "Ljava/lang/Object;"
        } else {
            JvmDescriptors.descriptorOf(def.returnType)
        }
        val hostDescriptor = "(${hostParamDescriptors.joinToString("")})$hostReturnDescriptor"
        DirectBoxBridge(
            name = scalaJvmName(def.name),
            descriptor = descriptor,
            hostInternalName = host,
            hostName = if (def.valueClassMangledHost && def.bridgesGenericValueClass()) {
                def.jvmMethodName ?: def.hostSourceName ?: def.name
            } else {
                def.jvmMethodName ?: def.name
            },
            hostDescriptor = NES(hostDescriptor),
            returnBridged = def.directBridgeReturn,
            paramBridgedIndices = bridged,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

private fun Scala3TypeRef.isKotlinResult(): Boolean = packageName == NES("kotlin") && simpleName == NES("Result")

/**
 * True when a bridged position of this def is a generic value class rather than `kotlin.Result`: the real host
 * is then `hostName` or `hostName-<hash>` and its bridged positions erase to the underlying type, so it is
 * resolved against the real class instead of matched by the exact computed key.
 */
private fun Scala3DefDef.bridgesGenericValueClass(): Boolean {
    val bridged = listOfNotNull(
        returnType.takeIf { directBridgeReturn },
        receiverParam?.type?.takeIf { directBridgeReceiver },
    ) + directBridgeParamIndices.map { params[it].type }
    return bridged.any { !it.isKotlinResult() }
}

/**
 * The box step of a suspend [def] returning a value class over a reference type, or null for every other
 * def. The value class is [def]'s own return type; `box-impl` takes the root underlying type.
 */
private fun Scala3DefDef.boxedReturn(): BoxedReturn? = suspendClause?.boxedReturn?.let { boxed ->
    BoxedReturn(
        JvmDescriptors.internalNameOf(returnType),
        JvmDescriptors.descriptorOf(boxed.rootUnderlying),
        boxed.nullableReturn,
    )
}

/**
 * Builds one [Forwarder] for [def] (a class/interface-body suspend member, `def.suspendClause != null`) that
 * verifies straight against [host], its own real root class -- no receiver indirection, no mask:
 * unlike [buildDefaultForwarder]/[buildOperatorAlias] this never lands a NEW method anywhere, it only
 * checks kotlinc's real compiled descriptor (see [SuspendRuntimeBacking]). Returns null when [def]'s
 * descriptor is not computable, mirroring every other builder in this file's never-throw contract.
 */
private fun classMemberSuspendForwarder(def: Scala3DefDef, host: NonEmptyString): Forwarder? = nullable {
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    Forwarder(
        name = def.name,
        descriptor = descriptors.facade,
        hostDescriptor = descriptors.host,
        varargElementInternalName = descriptors.varargElementInternalName,
        hostInternalName = host,
        hostIsStatic = false,
        hostName = def.jvmMethodName ?: def.name,
        hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
    )
}

/**
 * Builds one [CtorDefaultForwarder] for [def] (a synthesized reduced-arity constructor overload --
 * `def.name == CONSTRUCTOR_NAME` and `def.synthesis` must be a [Scala3DefaultForward]; returns null
 * otherwise, or when a type is not descriptor-representable). The constructor the overload forwards to
 * (the primary or a secondary one) is reconstructed by merging `def.params` with the dropped parameters
 * at the mask positions, so the marker+mask descriptor always names the real, defaulted constructor.
 * Mirrors [buildDefaultForwarder]/[buildOperatorAlias]'s own never-throw contract: a computation
 * failure drops just this one forwarder.
 */
private fun buildCtorDefaultForwarder(def: Scala3DefDef): CtorDefaultForwarder? = nullable {
    val forward = (def.synthesis as? Scala3DefaultForward).nn()
    buildCtorDefaultForwarder(def.params, forward)
}

/** [buildCtorDefaultForwarder] for a reduced-arity parameter list [params] and the [forward] that dropped the rest. */
private fun buildCtorDefaultForwarder(params: List<Scala3Param>, forward: Scala3DefaultForward): CtorDefaultForwarder? =
    catchToNull {
        val descriptor = JvmDescriptors.methodDescriptor(params.map { it.type }, Scala3TypeRef.UNIT)
        val kept = params.iterator()
        val dropped = forward.droppedParams.iterator()
        val fullParamDescriptors = (0 until params.size + forward.droppedParams.size).joinToString("") { i ->
            JvmDescriptors.descriptorOf((if (forward.mask and (1 shl i) != 0) dropped.next() else kept.next()).type)
        }
        val defaultCtorDescriptor = "($fullParamDescriptors" + "I$DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)V"
        CtorDefaultForwarder(
            descriptor = descriptor,
            defaultCtorDescriptor = NES(defaultCtorDescriptor),
            mask = forward.mask,
            droppedParamDescriptors = forward.droppedParams.map {
                JvmDescriptors.descriptorOf(it.type)
            },
        )
    }

/** Kotlin's own JavaBean-style setter-method convention for a property named [propertyName]. */
private fun kotlinSetterName(propertyName: NonEmptyString): NonEmptyString =
    NES("set") + propertyName.replaceFirstChar { it.uppercaseChar() }
