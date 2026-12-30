@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("RuntimeBackingSpecBuildersKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DefaultForwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.FacadeForwarders
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.HostNameResolution
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.OperatorAlias
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.model.scala3.erasesAnyVal
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.assumeNotNull
import halotukozak.kettle.util.catchToNull
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.mapNullable
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.toNonEmpty

/**
 * The JVM name of the facade method a Scala call links to: the def's `@targetName` (a `@JvmName`-renamed overload
 * that kept its Kotlin name), else the name chosen for a same-erasure vararg overload, else the def's own name.
 * The host method it forwards to keeps the def's real compiled name.
 */
private fun Scala3DefDef.forwarderName(varargTargetNames: Map<String, String>): String =
    targetName?.toString() ?: varargTargetNames[VarargOverloadDisambiguation.keyOf(this)] ?: name.toString()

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
internal companion fun RuntimeBackingSpec.facadeForwarders(
    objectDef: Scala3ObjectDef,
    companionOuterInternalName: JvmInternalName? = null,
): FacadeForwarders {
    // A companion class's own simple Kotlin name (the Kotlin-real, `$`-joined internal name's last
    // segment, e.g. "Companion" from "kettle/sample/Point$Companion") IS the outer class's static
    // field name holding it — Kotlin's own, measured convention.
    fun companionFieldNameFor(hostInternalName: JvmInternalName): NonEmptyString? =
        companionOuterInternalName?.let { hostInternalName.toNonEmptyString().substringAfterLast('$') }

    // Computed ONCE from the full, unfiltered member list -- Scala3TreePickler's own
    // pickleObject makes the identical call over the identical list, so the two sides can never
    // disagree about which colliding vararg overload gets which real JVM name.
    val varargTargetNames = VarargOverloadDisambiguation.targetNames(objectDef.methods)

    // A multi-bound method type parameter is called with its Scala erasure by Scala 3.3 and, because the file is marked
    // as Scala 2 sourced, with kotlinc's first bound by Scala 3.5 and newer: each gets a forwarder.
    val firstBoundTwins = objectDef.methods
        .filter { def -> def.typeParams.any { it.scalaErasure != null } }
        .map { def -> def.copy(typeParams = def.typeParams.map { it.copy(scalaErasure = null) }) }
    val methodForwarders = (objectDef.methods + firstBoundTwins).mapNullable { def ->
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
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName)
        assumeNotNull(host)
        // A def carrying a direct-position Result marker (return, a param, or the receiver) that
        // ALSO gets a real DirectBoxBridge must not ALSO get this ordinary forwarder: the
        // ordinary shape is typed `Lkotlin/Result;` at the bridged position, a descriptor real
        // kotlinc never compiles there, so it would always fail its own verify() and print a
        // misleading skip for a member the bridge already backs. Suppression is keyed off
        // whether buildDirectBoxBridge ACTUALLY builds for this exact def -- a def whose bridge
        // fails to build (a real, measured divergence) keeps its ordinary forwarder here, so its
        // own located skip still surfaces rather than going silent.
        if (def.hasDirectBridge) {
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
            name = scalaJvmName(NES(def.forwarderName(varargTargetNames))),
            descriptor = descriptors.facade,
            hostDescriptor = descriptors.host,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            // An @JvmName-renamed declaration's real compiled method name diverges
            // from its Kotlin source name (http4k's `@JvmName("create") operator fun invoke`) --
            // target the real name, falling back to `def.name` for every non-diverging member.
            hostName = if (def.valueClassMangledHost) {
                // A property accessor's Scala name (`x_=`) is not its compiled name (`setX`), which the metadata carries with the hash.
                def.hostSourceName ?: def.jvmMethodName?.let { "$it".substringBefore('-').toNonEmpty() } ?: def.name
            } else {
                def.jvmMethodName ?: def.name
            },
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            // A value-class-erased `fun` forwards to kotlinc's name-mangled method.
            hostNameResolution = if (def.valueClassMangledHost) {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
            reifiedClassParams = def.reifiedClassParams,
            reifiedKTypeParams = def.reifiedKTypeParams,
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
        // A suspend def bridging a value class is backed by its DirectBoxBridge below.
        assume(def.synthesis == null && !def.bridgesGenericValueClass())
        val host = (def.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName)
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
            name = scalaJvmName(NES(def.forwarderName(varargTargetNames))),
            descriptor = descriptors.facade,
            hostDescriptor = hostDescriptor,
            varargElementInternalName = descriptors.varargElementInternalName,
            hostInternalName = host,
            hostIsStatic = def.jvmOwnerIsStatic,
            hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            hostNameResolution = if (def.valueClassMangledHost) {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
            directBridgeReturn = def.directBridgeReturn,
            directBridgeParamIndices = bridgedParamIndices,
            reifiedClassParams = def.reifiedClassParams,
            reifiedKTypeParams = def.reifiedKTypeParams,
            reifiedDelegateDescriptor = def.reifiedDelegateDescriptor,
            reifiedDelegatesToOverload = def.reifiedDelegatesToOverload,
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
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName)
        assumeNotNull(host)
        val descriptor = catchToNull { JvmDescriptors.methodDescriptor([], value.type) }.nn()
        val getterName = value.jvmGetterName ?: kotlinGetterName(value.name)

        Forwarder(
            name = value.targetName ?: value.name,
            descriptor = descriptor,
            hostInternalName = host,
            hostIsStatic = value.jvmOwnerIsStatic,
            // value.jvmGetterName, when present, is the REAL compiled getter name straight from
            // metadata -- INCLUDING kotlinc's own mangle hash for a value-class-typed property
            // (`Duration.Companion.ZERO`'s real `getZERO-UwyO8pc`, measured) -- preferred over
            // the unmangled naming-convention guess, which only matches when no mangle applies.
            hostName = getterName,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
            // The instance getter of a property typed by a value class derived as AnyVal is `getX-<hash>`, which the
            // metadata of a companion does not carry; a top-level one keeps the plain name.
            hostNameResolution = if (!value.jvmOwnerIsStatic && value.erasesAnyVal() && '-' !in "$getterName") {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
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
        assume(value.isMutable && !value.directBridgeGetter)
        // A getter-less `@JvmField var` has no Kotlin setter either; fieldSetters below writes its field.
        assume(value.jvmGetterName != null || value.jvmFieldName == null)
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
            hostNameResolution = if (value.erasesAnyVal()) {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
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
        // An object's instance, a namespace handle and the term standing for a hosted object are not companion
        // properties hoisted onto the outer class.
        val hoistedOwner = companionOuterInternalName.takeIf {
            value.role == Scala3ValRole.MEMBER && value.type !is Scala3TypeRef.ModuleSingleton
        }
        FieldForwarder(
            name = value.targetName ?: value.name,
            descriptor = descriptor,
            fieldOwnerInternalName = hoistedOwner ?: host,
            fieldName = value.jvmFieldName.nn(),
        )
    }
    // The assignment of a mutable `@JvmField`: the Scala setter writes the same static field.
    val fieldSetters = objectDef.values.mapNullable { value ->
        assume(value.jvmGetterName == null && value.isMutable)
        assumeNotNull(value.jvmFieldName)
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val descriptor = catchToNull { JvmDescriptors.methodDescriptor([value.type], Scala3TypeRef.UNIT) }.nn()
        FieldForwarder(
            name = scalaJvmName(NES("${value.name}_=")),
            descriptor = descriptor,
            fieldOwnerInternalName = companionOuterInternalName ?: host,
            fieldName = value.jvmFieldName.nn(),
            isSetter = true,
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
            // The reduced overloads of colliding varargs are linked under their renamed names too.
            def.copy(targetName = NES(def.forwarderName(varargTargetNames))),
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
        // A usingLast alias is reached through its adapter, which calls the aliased method itself.
        assume(def.synthesis is Scala3OperatorAlias && def.receiverParam == null && !def.usingLast)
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
    val setterBridges = objectDef.values.mapNullable { value ->
        assume(value.isMutable && value.directBridgeGetter)
        val host = (value.jvmOwnerInternalName ?: objectDef.jvmFacadeInternalName).nn()
        val receiverSource = when {
            value.jvmOwnerIsStatic -> DefaultReceiverSource.NONE
            companionOuterInternalName != null -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        buildSetterBridge(
            value,
            host = host,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    val directBoxBridges = objectDef.methods.mapNullable { def ->
        assume(def.synthesis == null || def.isBackedLikePrimary)
        assume(def.suspendClause == null || def.bridgesGenericValueClass())
        assume(def.hasDirectBridge)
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
        val realName = def.aliasedMethodName.nn()
        assume(!def.isBackedLikePrimary)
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
            hostName = def.jvmMethodName ?: realName,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldNameFor(host),
        )
    }
    val collisionsResolved = resolveVarargDescriptorCollisions(
        methodForwarders + valueForwarders + setterForwarders + extensionOperatorAliasForwarders,
        objectDef.jvmFacadeInternalName?.toNonEmptyString() ?: objectDef.simpleName,
    )
    return FacadeForwarders(
        forwarders = collisionsResolved.forwarders,
        defaultForwarders = defaultForwarders,
        operatorAliases = operatorAliases,
        fieldForwarders = fieldForwarders + fieldSetters,
        varargCollisionDiagnostics = collisionsResolved.varargCollisionDiagnostics,
        suspendForwarders = suspendForwarders,
        directBoxBridges = directBoxBridges + getterBridges + setterBridges,
        usingLastAdapters = usingLastAdapters(
            objectDef.methods,
            linkedName = { it.forwarderName(varargTargetNames) },
            facadeName = { def ->
                if (def.hasDirectBridge && def.synthesis !is Scala3DefaultForward) {
                    def.targetName?.toString() ?: def.name.toString()
                } else {
                    def.forwarderName(varargTargetNames)
                }
            },
        ),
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
