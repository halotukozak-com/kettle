package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.replace

/**
 * How a [RuntimeBackingSpec.DefaultForwarder]'s new method body obtains the leading RECEIVER argument it
 * must pass to the real `<name>$default` static method, when the original function is an instance member
 * (a static original, e.g. a top-level function, needs none — [NONE]). Measured, real shapes only — see
 * `DefaultArgumentGroundTruthTest` and [ModuleFacadeRuntimeBacking]'s own KDoc for [GETSTATIC_INSTANCE] /
 * [RuntimeBackingSpec.Forwarder.companionOuterInternalName]'s KDoc for [GETSTATIC_COMPANION_FIELD].
 */
public enum class DefaultReceiverSource {
    /** The original function is static (e.g. a top-level/file-facade function) — no receiver argument at all. */
    NONE,

    /**
     * The new method is added DIRECTLY to the real class that declares the original instance method
     * ([RuntimeBackingSpec.DefaultForward]) — its own `this` (local slot 0) IS the correct receiver, with
     * exactly the right static type already.
     */
    ALOAD_THIS,

    /**
     * The new method is added to a Kettle-authored FACADE for a plain Kotlin `object`'s own instance
     * methods — the real singleton is reached via `GETSTATIC host.INSTANCE`, exactly like an ordinary
     * (non-default) [RuntimeBackingSpec.Forwarder] with `hostIsStatic = false` and no companion fields.
     */
    GETSTATIC_INSTANCE,

    /**
     * The new method is added to a case/enum class's COMPANION facade — the companion singleton is reached
     * via the OUTER class's own named static field, exactly like an ordinary [RuntimeBackingSpec.Forwarder]
     * with [RuntimeBackingSpec.Forwarder.companionOuterInternalName]/[RuntimeBackingSpec.Forwarder.companionFieldName] set.
     */
    GETSTATIC_COMPANION_FIELD,

    /**
     * This new method's OWN first declared parameter IS the receiver — load it from local slot 1, never
     * `this`/`GETSTATIC`. The ONLY case for an EXTENSION function's own receiver
     * (`Scala3DefDef.receiverParam != null`) — see `facadeForwarders`' `defaultForwarders` val for the exact
     * decision-tree placement.
     */
    LOAD_LEADING_PARAM,
}

/**
 * One `data class` variant per runtime shape: Kotlin's own exhaustive `when (spec) { is X -> ... }`
 * dispatches, and each variant below carries only the fields its own shape uses.
 *
 * What this spec records that a `.class` file alone cannot: `IrGenerationExtension` time is when Kettle
 * knows a declaration is a data class or enum; post-compile time --
 * [halotukozak.kettle.emitter.classfile.TastyAttributionPass]'s slot -- is when kotlinc's real `.class` files exist
 * to augment, so this sidecar is the channel between the two. The eventual writer still treats kotlinc's
 * own class file as the source of truth and reports a mismatch rather than emitting bytecode that lies.
 *
 * The model (this file) is deliberately separate from the logic that builds and persists it:
 * `RuntimeBackingSpecBuilders.kt` holds `allFor`/`of`/`facadeForwarders` and every variant builder,
 * `RuntimeBackingSpecCodec.kt` holds `render`/`parse`/`sidecarKindTag`. Both extend
 * `RuntimeBackingSpec.Companion`.
 */
public sealed interface RuntimeBackingSpec {
    public val rootInternalName: JvmInternalName
    public val moduleInternalName: JvmInternalName?
    public val simpleName: NonEmptyString

    /**
     * A Scala 3 case class's runtime backing. [facade] is null when the data class has no companion
     * (a companion is optional for a data class) or its companion declares nothing beyond the synthesized
     * `apply`/`unapply`.
     */
    public data class CaseClass(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val accessors: List<Accessor> = [],
        val facade: FacadeForwarders? = null,
        val copyOverloads: List<CopyOverload> = [],
        /** The reduced-arity companion `apply` overloads, each constructing [rootInternalName] through the same
         *  marker+mask `<init>` its matching reduced constructor overload uses. */
        val ctorDefaultApplies: List<CtorDefaultForwarder> = [],
        /** Set when the primary constructor takes a generic value class: the members Scala sees take and return
         *  the box class at the bridged positions, while kotlinc's fields and constructor keep the erased type. */
        val genericCtorBridge: GenericCtorBridge? = null,
    ) : RuntimeBackingSpec

    /**
     * A Scala 3 enum's runtime backing: [entryNames] plus the enum's own public property [accessors]
     * (`values`/`valueOf`/`fromOrdinal` are synthesized; the companion's own declared members are forwarded via [facade]).
     */
    public data class EnumClass(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val entryNames: List<NonEmptyString> = [],
        val accessors: List<Accessor> = [],
        /** The enum's own Kotlin companion members, forwarded from the module class; null when it declares none. */
        val facade: FacadeForwarders? = null,
    ) : RuntimeBackingSpec

    /**
     * A plain Kotlin `object`'s (or a class's companion's) module-class runtime backing. [facade] is
     * always built here (never null), unlike [CaseClass]'s own.
     */
    public data class ModuleFacade(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val facade: FacadeForwarders,
        val interfaceInternalNames: List<JvmInternalName> = [],
    ) : RuntimeBackingSpec

    /** A plain (non-case, non-enum) class's own constructor `val`/`var` property accessors. */
    public data class PlainAccessors(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val accessors: List<Accessor> = [],
    ) : RuntimeBackingSpec

    /** The `apply` members of a companion class that stands for its owner's bare name: each allocates
     *  [ownerInternalName] through the constructor whose descriptor is one of [constructorDescriptors], and is added
     *  to [rootInternalName], the companion's own class. Applied after every spec that adds constructors to the owner. */
    public data class CompanionCreators(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val ownerInternalName: JvmInternalName,
        val constructorDescriptors: List<Descriptor>,
    ) : RuntimeBackingSpec

    /** A derived interface's concrete members, each given the `<name>$` static a Scala implementor's mixin
     *  forwarder calls. Always applied after every other spec that adds members to the same interface, so it
     *  sees the final member set. */
    public data class InterfaceStaticForwarders(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
    ) : RuntimeBackingSpec

    /** A Kotlin class member method's own trailing-default-suffix overload (root-direct: an ordinary
     *  class member's default-suffix overload, patched directly onto [rootInternalName]). */
    public data class DefaultForward(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val defaultForwarders: List<DefaultForwarder> = [],
    ) : RuntimeBackingSpec

    /** A Kotlin class member operator function's own alias forwarder (root-direct) -- simpler than
     *  [DefaultForward] since every parameter is always supplied (no dummy values, no mask). Named *Root*
     *  to avoid colliding with the nested [OperatorAlias] entry-payload type. */
    public data class OperatorAliasRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val operatorAliases: List<OperatorAlias> = [],
    ) : RuntimeBackingSpec

    /** A Kotlin class's own defaulted-primary-constructor reduced-arity overloads. Unlike [DefaultForward],
     *  kotlinc never compiles a static `<init>$default` (a JVM `<init>` can't be `INVOKESTATIC`d), so each
     *  new overload's body `INVOKESPECIAL`s kotlinc's own real marker+mask `<init>` instead. */
    public data class CtorDefaultForward(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val ctorDefaultForwarders: List<CtorDefaultForwarder> = [],
    ) : RuntimeBackingSpec

    /** A class/interface's OWN suspend members (verify-only, never written) -- the facade-side twin,
     *  [FacadeForwarders.suspendForwarders], backs a top-level/object/companion suspend member instead,
     *  reusing the same forwarder shape. */
    public data class SuspendForward(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val suspendForwarders: List<Forwarder> = [],
    ) : RuntimeBackingSpec

    /** A derived `@JvmInline value class`'s companion `apply`, patched to box-impl. Its sidecar filename
     *  (`value_class`) deliberately sorts AFTER [ModuleFacade]'s (`module_facade`) in the sidecar walk, so
     *  the companion module class already exists by the time this augments it.
     *
     *  [anyValAccessor] is the JVM name of the accessor scalac unboxes a Scala `AnyVal` class through, set exactly
     *  when the class is derived as one: the root class then gets a public constructor and that accessor, and the
     *  companion `apply` (when [moduleInternalName] is set) returns the unboxed value. [anyValMembers] are the
     *  public members of such a class: scalac calls each as `name$extension(receiver, ...)` on the companion, so
     *  the companion gets one forwarder per entry to kotlinc's own `name-impl` or `name-<hash>` of the root.
     *  [anyValRootForwards] are the default-argument overloads of those members: kotlinc has no method for them,
     *  so each companion forwarder boxes the receiver and calls the instance method the default-argument backing
     *  patches onto the root. */
    public data class ValueClass(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val accessors: List<Accessor> = [],
        val anyValAccessor: NonEmptyString? = null,
        val anyValMembers: List<ValueClassMemberBridge> = [],
        val anyValRootForwards: List<AnyValRootForward> = [],
    ) : RuntimeBackingSpec

    /** An instance method of a value class's root, [name] with [descriptor], that its companion forwards to. */
    public data class AnyValRootForward(val name: NonEmptyString, val descriptor: Descriptor)

    /** A class member method's own direct-position `kotlin.Result<T>` box/unbox bridge (root-direct).
     *  Named *Root* to avoid colliding with the nested [DirectBoxBridge] entry-payload type. */
    public data class DirectBoxBridgeRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val directBoxBridges: List<DirectBoxBridge> = [],
    ) : RuntimeBackingSpec

    /** A `@JvmInline value class`'s own member whose real compiled form kotlinc gave a different name.
     *  Named *Root* to avoid colliding with the nested [ValueClassMemberBridge] entry-payload type. */
    public data class ValueClassMemberBridgeRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val valueClassMemberBridges: List<ValueClassMemberBridge> = [],
    ) : RuntimeBackingSpec

    /** An ordinary class's own member(s) whose parameter/return/receiver erases through a value class, plus
     *  (independently) its own primary constructor's access-widening when it erased a value-class
     *  parameter. [valueClassErasureForwarders] and [erasedCtorDescriptor] are independently optional -- a
     *  class can have one, the other, or both (ctor-only erasure with no erased member still gets a spec). */
    public data class ValueClassErasureBridge(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val valueClassErasureForwarders: List<ValueClassErasureForwarder> = [],
        /** Set when the primary constructor erased a value-class parameter -- kotlinc compiles that ctor
         *  PRIVATE, so this descriptor is widened to PUBLIC before a Scala `new`/`apply`/`copy` can link. */
        val erasedCtorDescriptor: Descriptor? = null,
        /** The same widening for each public secondary constructor that erased a value-class parameter. */
        val erasedSecondaryCtorDescriptors: List<Descriptor> = [],
        /** Set when the primary constructor takes a generic value class; see [GenericCtorBridge]. */
        val genericCtorBridge: GenericCtorBridge? = null,
    ) : RuntimeBackingSpec

    /**
     * A NEW public constructor on the real class that takes each generic value class parameter boxed and
     * unboxes it into kotlinc's private erased constructor. A parameter is unboxed exactly where
     * [descriptor] and [hostDescriptor] differ: the box class is the argument type in [descriptor], and its
     * `unbox-impl` returns the type [hostDescriptor] has there.
     */
    public data class GenericCtorBridge(
        /** The new constructor's own descriptor, with the box class at each bridged position. */
        val descriptor: Descriptor,
        /** kotlinc's own erased constructor, with the underlying type at each bridged position. */
        val hostDescriptor: Descriptor,
    )

    /** A class or interface's own members whose Scala-side erasure differs from the host's, each given an
     *  overload with the Scala-side descriptor (root-direct). Named *Root* to avoid colliding with the nested
     *  [ErasureOverload] entry-payload type. */
    public data class ErasureOverloadRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val erasureOverloads: List<ErasureOverload> = [],
    ) : RuntimeBackingSpec

    /**
     * A class's own `reified` members, replayed on the class itself (root-direct): each [forwarders] entry adds the
     * evidence-taking variant of a member, and each [defaultForwarders] entry its reduced-arity overload.
     */
    public data class ReifiedMemberRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val forwarders: List<Forwarder> = [],
        val defaultForwarders: List<DefaultForwarder> = [],
    ) : RuntimeBackingSpec

    /** The [UsingLastAdapter]s of a class's own members, added to the class itself (root-direct). */
    public data class UsingLastRoot(
        override val rootInternalName: JvmInternalName,
        override val moduleInternalName: JvmInternalName?,
        override val simpleName: NonEmptyString,
        val adapters: List<UsingLastAdapter> = [],
    ) : RuntimeBackingSpec

    /** What [facadeForwarders] produces: ordinary forwarders, plus any trailing-default-suffix
     *  overload forwarders, plus any operator-alias forwarders, for the same members. Carried by
     *  [CaseClass.facade] (nullable there) and [ModuleFacade.facade] (never null there). */
    public data class FacadeForwarders(
        val forwarders: List<Forwarder>,
        val defaultForwarders: List<DefaultForwarder>,
        val operatorAliases: List<OperatorAlias> = [],
        val fieldForwarders: List<FieldForwarder> = [],
        val varargCollisionDiagnostics: List<String> = [],
        val suspendForwarders: List<Forwarder> = [],
        val directBoxBridges: List<DirectBoxBridge> = [],
        val usingLastAdapters: List<UsingLastAdapter> = [],
    ) {
        /** These forwarders without the reified ones, whose bodies are rewritten by [ModuleFacadeRuntimeBacking]. */
        internal fun withoutReifiedForwarders(): FacadeForwarders =
            copy(forwarders = forwarders.filter { it.reifiedClassParams.isEmpty() })

        /** True when every forwarder-group list is empty -- the sidecar text prints zero lines for such a
         *  value either way, so [CaseClass.facade] collapses it to null rather than an empty instance. */
        internal fun isEmpty(): Boolean = forwarders.isEmpty() &&
            defaultForwarders.isEmpty() &&
            operatorAliases.isEmpty() &&
            fieldForwarders.isEmpty() &&
            varargCollisionDiagnostics.isEmpty() &&
            suspendForwarders.isEmpty() &&
            directBoxBridges.isEmpty() &&
            usingLastAdapters.isEmpty()
    }

    /**
     * The method behind a [halotukozak.kettle.model.scala3.Scala3DefDef.usingLast] def: [name] takes the
     * [valueCount] receiver and value arguments first and the [contextCount] context arguments after them, and calls
     * [targetName], which takes the context arguments first. Both sit on the same class.
     */
    public data class UsingLastAdapter(
        val name: NonEmptyString,
        val targetName: NonEmptyString,
        val targetDescriptor: Descriptor,
        val contextCount: Int,
        val valueCount: Int,
    )

    /**
     * One overload added next to a host member whose Scala-side erasure differs from kotlinc's: the same [name]
     * with the Scala-side [descriptor], delegating to the host member [hostName] with [hostDescriptor] after
     * casting each argument and the result where the two differ.
     */
    public data class ErasureOverload(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val hostName: NonEmptyString,
        val hostDescriptor: Descriptor,
    )

    /**
     * One synthesized partial-`copy` overload's runtime backing: a NEW instance method named
     * `copy` whose [suppliedIndices] arguments come from local slots and whose every OTHER constructor
     * parameter is read from the receiver's own field via `ALOAD 0; GETFIELD`. Indices point into
     * [RuntimeBackingSpec.CaseClass.accessors], which is in constructor-parameter order.
     */
    public data class CopyOverload(val suppliedIndices: List<Int>)

    /**
     * One reduced-arity constructor overload's runtime backing: a NEW `<init>` on the real,
     * kotlinc-compiled root class whose body loads `this`, interleaves the supplied arguments and a dummy
     * per dropped parameter at their ORIGINAL positions, pushes [mask] and a null
     * `DefaultConstructorMarker`, and `INVOKESPECIAL`s kotlinc's own marker+mask `<init>` on the same
     * class. Nothing about this shape appears in Kettle's emitted TASTY — the TASTY declares an ordinary
     * reduced-arity Scala constructor.
     */
    public data class CtorDefaultForwarder(
        /** This new `<init>`'s OWN descriptor: the supplied parameters only, returning V. */
        val descriptor: Descriptor,
        /** The real marker+mask `<init>` descriptor kotlinc compiled, measured directly against javap. */
        val defaultCtorDescriptor: Descriptor,
        /** Bitmask over ALL original constructor value parameters, 0-indexed. */
        val mask: Int,
        /** JVM descriptor of each DROPPED parameter, in ORIGINAL declaration order. */
        val droppedParamDescriptors: List<Descriptor>,
        /** True when the first parameter is an inner class's outer instance, which kotlinc's own mask does not count. */
        val leadingOuter: Boolean = false,
    )

    /** One case-class/plain-class accessor: its name and its JVM descriptor. [isMutable] is read only by
     *  [RuntimeBackingSpec.PlainAccessors] backing (a
     *  case-class accessor is a constructor `val`, never a class-body `var` — always false there) — when
     *  true, [halotukozak.kettle.emitter.classfile.PlainAccessorRuntimeBacking] also backs the `<name>_=` setter
     *  [halotukozak.kettle.emitter.pickle.Scala3TreePickler]'s `mutableSetterDefDef` pickled alongside the getter. */
    public data class Accessor(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val isMutable: Boolean = false,
        /** Set for a concrete property whose Scala member is named after its JVM getter (`@targetName`): the backing
         *  adds a method of that name and [descriptor] when kotlinc compiled the getter with the box type instead. */
        val jvmGetterName: NonEmptyString? = null,
        /** Set for a nullable `AnyVal` class: [descriptor] is `Object` where the real field and getter hold the box,
         *  whose descriptor this is. */
        val hostDescriptor: Descriptor? = null,
    )

    /**
     * One trailing-default-suffix overload's runtime backing (default-value half): a NEW,
     * reduced-arity, INSTANCE method whose body reconstructs the real `$default` argument list by walking
     * the ORIGINAL value-parameter positions — pushing a dummy from [droppedParamDescriptors] at each
     * position [mask] marks dropped (not necessarily a trailing suffix) and loading the next
     * supplied local slot otherwise — pushes [mask], pushes a `null` marker, and `INVOKESTATIC`s kotlinc's
     * own real `<name>$default` on [hostInternalName]
     * — see [DefaultForwarderRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE
     * method (never `static`); [receiverSource] says how the SEPARATE, real `$default` receiver argument (if
     * the ORIGINAL Kotlin function is an instance member) is obtained.
     */
    public data class DefaultForwarder(
        /** Scala-visible name of this new method. */
        val name: NonEmptyString,
        /** This new method's OWN descriptor, exactly as declared on the target class — its params are the SUPPLIED leading parameters only (no receiver: every new method is an instance method reached the same way this spec's other members are). */
        val descriptor: Descriptor,
        /** JVM internal name of the class that declares the real `<name>$default` static method kotlinc generated — also the class [DefaultReceiverSource.ALOAD_THIS]/[DefaultReceiverSource.GETSTATIC_INSTANCE] read the receiver's static type from. */
        val hostInternalName: JvmInternalName,
        /** The real, full `<name>$default` descriptor on [hostInternalName]: `(<receiver?>, <all original value-parameter types>, int, java.lang.Object)<returnType>` — measured by `DefaultArgumentGroundTruthTest`. */
        val defaultMethodDescriptor: Descriptor,
        /** How to obtain the `$default` call's leading receiver argument, or [DefaultReceiverSource.NONE] when the original function is static. */
        val receiverSource: DefaultReceiverSource,
        /** Bitmask over ALL of the original function's value parameters (0-indexed, receiver/context not counted): bit `i` set means value-parameter `i` is dropped by this overload. */
        val mask: Int,
        /** JVM descriptor of each DROPPED parameter, in ORIGINAL declaration order (not necessarily a
         *  trailing suffix) — [mask] says which original positions they occupy, and
         *  [DefaultForwarderRuntimeBacking.emitBody] interleaves them accordingly. A correctly-shaped dummy
         *  (0/0L/0.0f/0.0d/`aconst_null`) is pushed for each. */
        val droppedParamDescriptors: List<Descriptor>,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionOuterInternalName]. */
        val companionOuterInternalName: JvmInternalName? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionFieldName]. */
        val companionFieldName: NonEmptyString? = null,
        /** Real compiled name whose `<hostName>$default` static the body calls; differs from [name] when
         *  the Scala member was re-homed under another name (a relocated companion `apply`) or the Kotlin
         *  function carries `@JvmName`. */
        val hostName: NonEmptyString = name,
        /** The original function is `suspend`: [descriptor] and [defaultMethodDescriptor] both carry the `Continuation` after the real parameters (and, for the latter, ahead of the mask), and the return is `Object`. */
        val isSuspend: Boolean = false,
        /** [HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED] when the real `$default` carries kotlinc's `-<hash>` value-class mangle between [hostName] and `$default`; [DefaultForwarderRuntimeBacking.resolve] finds it in the host class file. */
        val hostNameResolution: HostNameResolution = HostNameResolution.EXACT,
        /** Set for a `@JvmInline value class`'s own member: the single underlying instance field the body reads after [DefaultReceiverSource.ALOAD_THIS], because kotlinc's static `$default` takes the unboxed underlying value first, never the box. */
        val underlyingFieldName: NonEmptyString? = null,
        /** Non-null for a suspend function returning a value class over a reference type; see [BoxedReturn]. */
        val boxedReturn: BoxedReturn? = null,
        /**
         * The reified type parameters of a function whose `$default` body is rewritten into a `ClassTag`-taking
         * facade method (see [halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter]): [descriptor] ends in
         * one `scala.reflect.ClassTag` per entry, and the body calls that rewritten method instead of the host's
         * static `$default`. Empty for every other forwarder.
         */
        val reifiedClassParams: List<NonEmptyString> = [],
        /**
         * The subset of [reifiedClassParams] whose evidence is a `kotlin.reflect.KType` (the erasure of `KTypeOf`)
         * in the place of a `scala.reflect.ClassTag`.
         */
        val reifiedKTypeParams: List<NonEmptyString> = [],
        /**
         * Indices into [descriptor]'s parameters that take a `@JvmInline value class` box while the `$default`
         * host takes its underlying type there: the body calls the box's `unbox-impl` after loading each one.
         */
        val valueClassArgIndices: Set<Int> = [],
        /** The `$default` host returns the underlying type of [descriptor]'s value-class return, boxed by `box-impl`. */
        val valueClassReturn: Boolean = false,
        /**
         * The number of context parameters leading [descriptor]. The `$default` host takes them after its instance
         * receiver and ahead of the extension receiver, and its mask counts them ahead of the value parameters.
         */
        val contextCount: Int = 0,
        /** The overload that a reified `suspend` host delegates to; see [Forwarder.reifiedDelegateDescriptor]. */
        val reifiedDelegateDescriptor: Descriptor? = null,
        /** True when the IR showed the host to delegate to an overload; a host that does not pair with one is refused. */
        val reifiedDelegatesToOverload: Boolean = false,
    )

    /**
     * One operator-alias forwarder's runtime backing: a NEW, INSTANCE method with the SAME
     * descriptor as [realMethodName] (unlike [DefaultForwarder], no mask or dropped/dummy parameters --
     * every parameter is always supplied) that loads every parameter from local slots, `INVOKEVIRTUAL`s
     * [realMethodName] on [hostInternalName], and returns its result directly — see
     * [OperatorAliasRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE method (never
     * `static`: a Kotlin operator convention function always needs a receiver, so [receiverSource] is never
     * [DefaultReceiverSource.NONE] in practice); [receiverSource] says how the SEPARATE, real receiver this
     * new method calls [realMethodName] ON is obtained.
     */
    public data class OperatorAlias(
        /**
         * This new method's OWN, real JVM-legal name — already `scala.reflect.NameTransformer`-encoded
         * (e.g. `$plus`, `unary_$minus`) when the TASTY-visible Scala name is symbolic; unchanged when it
         * is already a plain identifier (`apply`, `update`). The TASTY-visible name a Scala consumer
         * actually resolves `a + b` against (e.g. literally `+`) is a SEPARATE, unencoded
         * [halotukozak.kettle.model.scala3.Scala3DefDef.name] the mapper already pickled — this field is what real
         * scalac's own JVM backend expects to `INVOKEVIRTUAL`, measured ground-truth against a real scalac
         * 3.x consumer (see the encoding table's own KDoc on [scalaJvmName]).
         */
        val name: NonEmptyString,
        /** This new method's OWN descriptor — IDENTICAL to [realMethodName]'s real descriptor on [hostInternalName]: a member-extension operator's receiver is its leading parameter and a suspend one's trailing `Continuation` is included; no mask/dummy suffix (every parameter is always supplied). */
        val descriptor: Descriptor,
        /** JVM internal name of the class that declares the real [realMethodName] instance method kotlinc compiled — also the class [DefaultReceiverSource.ALOAD_THIS]/[DefaultReceiverSource.GETSTATIC_INSTANCE] read the receiver's static type from. */
        val hostInternalName: JvmInternalName,
        /** The ORIGINAL, plain-named Kotlin method this alias forwards to — always genuinely declared on [hostInternalName] with [descriptor] (verified against the real class file, never trusted blind). */
        val realMethodName: NonEmptyString,
        /** How to obtain the receiver this new method calls [realMethodName] on. */
        val receiverSource: DefaultReceiverSource,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [DefaultForwarder.companionOuterInternalName]. */
        val companionOuterInternalName: JvmInternalName? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [DefaultForwarder.companionFieldName]. */
        val companionFieldName: NonEmptyString? = null,
    )

    /**
     * One direct-position `kotlin.Result<T>` box/unbox bridge's runtime backing: a NEW, INSTANCE method
     * carrying [descriptor] (the TASTY-declared shape, real `kotlin.Result[T]` at every bridged position)
     * whose body loads every parameter from local slots -- `INVOKEVIRTUAL kotlin/Result.unbox-impl` on each
     * one whose index is in [paramBridgedIndices] first -- calls the real host method under [hostDescriptor]
     * (bare `java.lang.Object` at those same positions, [hostInternalName]/[hostName]'s own real, measured
     * shape), `INVOKESTATIC kotlin/Result.box-impl` on the raw result when [returnBridged], and returns —
     * see [DirectBoxBridgeRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE method;
     * [receiverSource] says how the SEPARATE, real receiver this new method calls the host ON is obtained
     * (or [DefaultReceiverSource.NONE] for a static real host, e.g. a top-level function).
     */
    public data class DirectBoxBridge(
        /** This new method's OWN, TASTY-visible name — always [halotukozak.kettle.model.scala3.Scala3DefDef.name] unchanged (no NameTransformer encoding: a bridge is never an operator alias). */
        val name: NonEmptyString,
        /** This new method's OWN descriptor — the TASTY-declared shape, real `kotlin.Result[T]` at every bridged position. */
        val descriptor: Descriptor,
        /** JVM internal name of the class that declares the real host method kotlinc compiled. */
        val hostInternalName: JvmInternalName,
        /** The real host method's own name — equal to [name] unless `@JvmName` diverges it. */
        val hostName: NonEmptyString = name,
        /** The real host method's own descriptor — [descriptor] with `Ljava/lang/Object;` substituted at [returnBridged]'s return position and at each [paramBridgedIndices] parameter position; every other position is identical to [descriptor]. */
        val hostDescriptor: Descriptor,
        /** True when the real host's return position needs `box-impl` after the call. */
        val returnBridged: Boolean,
        /** 0-based indices into [descriptor]'s own FULL parameter list -- context parameters, then the
         *  receiver (if any), then the ordinary params, then a trailing `using` clause (if any), the same
         *  order `VarargOverloadDisambiguation.descriptorsOf` builds a real host descriptor in -- that each
         *  need `unbox-impl` before the real call. A marked receiver's own index lands here too, never in a
         *  separate field; [emitBody]'s parameter-loading loop has no notion of "receiver" at all, it just
         *  walks every descriptor position in order. */
        val paramBridgedIndices: Set<Int> = [],
        /** How to obtain the receiver this new method calls the real host method on. */
        val receiverSource: DefaultReceiverSource,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [OperatorAlias.companionOuterInternalName]. */
        val companionOuterInternalName: JvmInternalName? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [OperatorAlias.companionFieldName]. */
        val companionFieldName: NonEmptyString? = null,
        /** Element of the trailing repeated `Seq` parameter that the real host takes as an array; null for no vararg. */
        val varargElementInternalName: JvmInternalName? = null,
        /** True when the bridged return is nullable: a null host result stays null and only a non-null one is boxed. */
        val returnNullable: Boolean = false,
        /**
         * The reified type parameters of a bridged `inline` function: [descriptor] ends in one evidence parameter
         * each, and the host body is first rewritten into a variant taking them, which the bridge then calls.
         */
        val reifiedClassParams: List<NonEmptyString> = [],
        /** The subset of [reifiedClassParams] whose evidence is a `KType` instead of a `ClassTag`. */
        val reifiedKTypeParams: List<NonEmptyString> = [],
        /** The box step of a `suspend` host returning a value class over a reference type; see [Forwarder.boxedReturn]. */
        val boxedReturn: BoxedReturn? = null,
        /** The subset of [paramBridgedIndices] holding a nullable generic value class: a null argument is forwarded as null. */
        val paramNullableIndices: Set<Int> = [],
        /** True when the real host is `<hostName>-<hash>`, which kotlinc gives a member over a value class derived as an `AnyVal` class. */
        val hostMangled: Boolean = false,
    ) {
        init {
            require(returnBridged || paramBridgedIndices.isNotEmpty() || hostMangled || name != hostName) {
                "$name: a DirectBoxBridge needs at least one bridged position (return or a parameter) " +
                    "or a real host name differing from its own -- otherwise it bridges nothing"
            }
        }
    }

    /**
     * One value-class member's bridge: a NEW, real INSTANCE method named [name] with descriptor
     * [descriptor] patched onto [hostInternalName], forwarding to whatever kotlinc's own compiled class
     * actually declares for [hostName] -- resolved and body-shaped at apply time, never here (this is pure
     * TASTY-side data; see [ValueClassMemberBridgeRuntimeBacking.resolve]/`emitBody`).
     */
    public data class ValueClassMemberBridge(
        /** TASTY-visible name of the new instance method. */
        val name: NonEmptyString,
        /** Its own descriptor -- the already-erased TASTY shape, e.g. `(J)J` for Duration.plus. */
        val descriptor: Descriptor,
        /** The value class's own root class; the patch target and the real target's owner. */
        val hostInternalName: JvmInternalName,
        /** Name prefix of the real target (`<hostName>-impl` or `<hostName>-<hash>`). */
        val hostName: NonEmptyString,
        /** The value class's single underlying instance field, read only when the target is static. */
        val underlyingFieldName: NonEmptyString,
        /** True when the real host returns a bare `Object` for a direct `kotlin.Result` and the body must `box-impl` it. */
        val returnBridged: Boolean = false,
        /** 0-based indices into [descriptor]'s parameter list that hold a direct `kotlin.Result` and need `unbox-impl` before the real call. */
        val paramBridgedIndices: Set<Int> = [],
        /**
         * The descriptor of the real host member when a bridged position is a generic value class: [descriptor]
         * with the erased underlying type (`List` for `NonEmptyList`) at every bridged position, which tells
         * same-named overloads apart. Null when every bridged position is a `kotlin.Result`, which erases to
         * `Object`.
         */
        val hostDescriptor: Descriptor? = null,
    )

    /**
     * One ordinary class member's erasure-bridge: a NEW, real INSTANCE method named [name] with
     * descriptor [descriptor] patched onto [hostInternalName] (its OWN root, never a value class's), for
     * a member whose real compiled form kotlinc name-mangles as `<hostName>-<hash>` because a parameter
     * (or the return type, or the receiver) erased through a value class -- resolved against the real
     * class file at apply time; see [ValueClassErasureBridgeRuntimeBacking].
     */
    public data class ValueClassErasureForwarder(
        /** TASTY-visible name of the new instance method. */
        val name: NonEmptyString,
        /** Its own descriptor -- the already-erased TASTY shape, e.g. `(D)D`. */
        val descriptor: Descriptor,
        /** The host class's own root; the patch target and the real target's owner. */
        val hostInternalName: JvmInternalName,
        /** Name prefix of the real, kotlinc-compiled target (`<hostName>-<hash>`). */
        val hostName: NonEmptyString,
        /** Non-null for a suspend member returning a value class over a reference type; see [BoxedReturn]. */
        val boxedReturn: BoxedReturn? = null,
        /** The real method's descriptor: [descriptor], except where it names `Object` for a nullable `AnyVal` class. */
        val hostDescriptor: Descriptor = descriptor,
    )

    /**
     * The box step of a suspend forwarder whose function returns a `@JvmInline` value class over a reference
     * type. kotlinc returns the bare underlying value when the call completes without suspending and the box
     * only after a suspension, so after the host call the forwarder returns `COROUTINE_SUSPENDED` and an
     * already boxed value unchanged and boxes anything else with the value class's own static `box-impl`.
     */
    public data class BoxedReturn(
        /** Internal name of the value class, the owner of `box-impl`. */
        val boxInternalName: JvmInternalName,
        /** JVM descriptor of the root underlying type, the single parameter of `box-impl`. */
        val rootDescriptor: Descriptor,
        /** True when the declared return is nullable: a `null` result is an absent value, not a boxed `null`. */
        val nullableReturn: Boolean,
    )

    /** One module-class method that forwards into kotlinc's own real bytecode. */
    public data class Forwarder(
        /** The Scala-visible method name on the module class. */
        val name: NonEmptyString,
        /** Its JVM descriptor, computed by [JvmDescriptors] from the [halotukozak.kettle.model.scala3.Scala3DefDef]. */
        val descriptor: Descriptor,
        val hostInternalName: JvmInternalName,
        val hostIsStatic: Boolean,
        /**
         * The REAL JVM method name on [hostInternalName] this forwarder invokes — defaults to [name] for a
         * Kotlin `fun`, where the two always match. A `val`/`var` PROPERTY's forwarder sets this to
         * Kotlin's own `get<Name>` getter-method convention name instead: a Scala 3 `val` member's
         * TASTY-visible name (called with no `get`
         * prefix, e.g. `defaultOrigin`) never matches the JavaBean-style getter kotlinc actually compiles a
         * Kotlin property to (`getDefaultOrigin`) — forwarding under the WRONG name is exactly what produced
         * a real `NoSuchMethodError`.
         */
        val hostName: NonEmptyString = name,
        /**
         * Non-null ONLY when [hostInternalName] is a COMPANION object's class. A companion's
         * singleton instance is NOT reached the way a plain top-level `object` is (`GETSTATIC
         * host.INSTANCE`) — Kotlin never puts an `INSTANCE` field on a companion class itself. Instead the
         * OUTER class carries a static field, named after the companion's own simple Kotlin name (measured:
         * `Point` declares `public static final Point$Companion Companion;`), holding the instance. When
         * set, this is that outer class's internal name (this forwarder's own [RuntimeBackingSpec.rootInternalName]
         * for every current caller); [companionFieldName] is the field to `GETSTATIC` on it.
         */
        val companionOuterInternalName: JvmInternalName? = null,
        /** The static field name on [companionOuterInternalName] holding the companion instance — see
         *  [companionOuterInternalName]'s own KDoc. Non-null exactly when that field is. */
        val companionFieldName: NonEmptyString? = null,
        /**
         * [EXACT][HostNameResolution.EXACT] for a plain `fun` / a `val`/`var` getter — the real host
         * method is named exactly [hostName].
         * [KOTLIN_VALUE_CLASS_MANGLED][HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED] means the real host
         * method carries kotlinc's undocumented `-<hash>` value-class name-mangle, so
         * [ModuleFacadeRuntimeBacking] must resolve it by scanning the compiled host `.class` for the single
         * method whose name `startsWith("$name-")` and whose descriptor is exactly [descriptor] (already the
         * erased `(D)D`-style descriptor, because `Scala3TypeMapping` erased the value class before
         * [JvmDescriptors] ran).
         */
        val hostNameResolution: HostNameResolution = HostNameResolution.EXACT,
        /** The descriptor of the REAL host method this forwarder invokes. Equal to [descriptor] for every
         *  ordinary forwarder. They DIVERGE for a Kotlin `vararg`: dotc erases the pickled
         *  `scala.<repeated>[T]` parameter to `scala.collection.immutable.Seq` at the call site, so the
         *  facade must DECLARE the Seq shape, while kotlinc's real method keeps its array shape. They ALSO
         *  diverge where kotlinc erases `scala.Nothing` to `java.lang.Void` on the real host method, while
         *  the facade keeps scalac's own `scala.runtime.Nothing$` -- see [JvmDescriptors.descriptorOf]'s own
         *  KDoc. */
        val hostDescriptor: Descriptor = descriptor,
        /** The JVM internal name of the repeated parameter's element (`java/lang/String`, `kotlin/Pair`),
         *  non-null exactly when [descriptor] and [hostDescriptor] diverge on a vararg. */
        val varargElementInternalName: JvmInternalName? = null,
        /**
         * True when this suspend forwarder's own real, synchronous fast-path return needs the conditional
         * `COROUTINE_SUSPENDED`-check-then-`box-impl` sequence kotlinc's own compiled `invokeSuspend`
         * already uses for a suspend function whose declared return is a direct, non-nullable
         * `kotlin.Result<T>` -- see [RuntimeBackingSpec.SuspendForward]'s own KDoc and
         * [DirectBoxBridgeRuntimeBacking.emitSuspendCheckedBoxReturn]. Always false for every
         * non-suspend [Forwarder] -- an ordinary function's own return-position bridge is
         * [DirectBoxBridge]'s job instead (a suspend function's real ABI return is already bare `Object` on
         * both [descriptor] and [hostDescriptor]).
         */
        val directBridgeReturn: Boolean = false,
        /**
         * 0-based indices into this forwarder's OWN [descriptor]'s parameter list (never a receiver) that
         * each need `INVOKEVIRTUAL kotlin/Result.unbox-impl` before the real call -- the suspend-forwarder
         * sibling of [DirectBoxBridge.paramBridgedIndices], computed the identical way (from the
         * pre-erasure `Scala3DefDef.directBridgeParamIndices`) but offset by this def's own leading
         * context-parameter/receiver clause, since [descriptor]'s own parameter list includes those. Always
         * empty for every non-suspend [Forwarder].
         */
        val directBridgeParamIndices: Set<Int> = [],
        /**
         * The reified type parameters of a Kotlin `inline fun <reified T>` whose host body is rewritten into a
         * `ClassTag`-taking variant (see [halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter]):
         * [descriptor] is [hostDescriptor] followed by one `scala.reflect.ClassTag` per entry, in this order, and
         * the facade method's body is the rewritten host body instead of a call. Empty for every other forwarder.
         */
        val reifiedClassParams: List<NonEmptyString> = [],
        /** Non-null for a suspend forwarder whose function returns a value class over a reference type. */
        val boxedReturn: BoxedReturn? = null,
        /**
         * The subset of [reifiedClassParams] whose evidence is a `kotlin.reflect.KType` (the erasure of `KTypeOf`)
         * in the place of a `scala.reflect.ClassTag`.
         */
        val reifiedKTypeParams: List<NonEmptyString> = [],
        /**
         * The same-named overload of the host, taking one more parameter, that a reified `suspend` variant calls with
         * that parameter built from its evidence instead of replaying the host body; see
         * [halotukozak.kettle.emitter.reified.ReifiedDelegationRewriter].
         */
        val reifiedDelegateDescriptor: Descriptor? = null,
        /** True when the IR showed the host to delegate to an overload; a host that does not pair with one is refused. */
        val reifiedDelegatesToOverload: Boolean = false,
    ) {
        init {
            val directBridged = directBridgeReturn || directBridgeParamIndices.isNotEmpty()
            require(reifiedClassParams.containsAll(reifiedKTypeParams)) {
                "Forwarder $name: KType evidence for $reifiedKTypeParams must be among the reified parameters " +
                    "$reifiedClassParams"
            }
            require(
                reifiedClassParams.isEmpty() ||
                    Type.getMethodType(descriptor).argumentCount ==
                    Type.getMethodType(hostDescriptor).argumentCount + reifiedClassParams.size,
            ) {
                "Forwarder $name: $reifiedClassParams reified ClassTag parameters must extend the host " +
                    "descriptor; got descriptor=$descriptor hostDescriptor=$hostDescriptor"
            }
            val nothingVoidDivergence =
                JvmTypes.SCALA_NOTHING_DESCRIPTORS.fold(descriptor.toString()) { replaced, nothing ->
                    replaced.replace(nothing.toString(), JvmTypes.VOID_DESCRIPTOR.toString())
                } == hostDescriptor.toString()
            require(
                hostDescriptor == descriptor || varargElementInternalName != null || directBridged ||
                    reifiedClassParams.isNotEmpty() || nothingVoidDivergence ||
                    differsOnlyInReferenceClasses(descriptor, hostDescriptor),
            ) {
                "Forwarder $name: hostDescriptor/descriptor divergence must be explained by a vararg, a " +
                    "suspend direct-bridge marker, a Nothing/Void erasure divergence, or a different bound " +
                    "erasure of a multi-bound type parameter; got " +
                    "descriptor=$descriptor hostDescriptor=$hostDescriptor " +
                    "element=$varargElementInternalName directBridgeReturn=$directBridgeReturn " +
                    "directBridgeParamIndices=$directBridgeParamIndices"
            }
        }
    }

    /** See [Forwarder.hostNameResolution]. */
    public enum class HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }

    /**
     * One module-class accessor whose real backing is a `@JvmField`-hoisted STATIC FIELD on the
     * companion's OUTER class, never a getter method on the companion itself: http4k's real
     * `Status.OK` measured off `org/http4k/core/Status.class` -- `KmProperty.getterSignature == null`,
     * `KmProperty.fieldSignature == "OK:Lorg/http4k/core/Status;"`. See [CompanionFieldRuntimeBacking].
     */
    public data class FieldForwarder(
        /** The zero-arg accessor name on the module class: the property's `@targetName` when it has one, else its own name. */
        val name: NonEmptyString,
        /** Its JVM method descriptor, e.g. `()Lkettle/companion/Signal;`. */
        val descriptor: Descriptor,
        /** The class that really declares the static field -- the companion's OUTER class. */
        val fieldOwnerInternalName: JvmInternalName,
        /** The real field name ([halotukozak.kettle.model.scala3.Scala3ValDef.jvmFieldName]). */
        val fieldName: NonEmptyString,
        /** True for the assignment of a mutable `@JvmField`: the method takes the value and writes the field. */
        val isSetter: Boolean = false,
    ) {
        /** The accessor's own value type: [descriptor]'s return type, or for a setter its one parameter. */
        val accessorValueDescriptor: Descriptor
            get() = Descriptor(
                if (isSetter) {
                    descriptor.toString().substringAfter('(').substringBefore(')')
                } else {
                    descriptor.toString().substringAfter(')')
                },
            )

        /** The real field's descriptor: [accessorValueDescriptor], with an unsigned box erased to its primitive. */
        val fieldDescriptor: Descriptor
            get() = CompanionFieldRuntimeBacking.unsignedUnderlying(accessorValueDescriptor) ?: accessorValueDescriptor
    }

    companion {
        /** The sidecar file extension `RuntimeBackingSpecCodec`'s `render`/`parse` round-trip through
         *  and [RuntimeBackingPass] walks the derived-jar output directory for. */
        internal const val SIDECAR_EXTENSION: String = "kettle-backing"
    }
}

/** True when both method descriptors have the same shape and every differing position names a class or
 *  an array in both: the erasure of a type parameter with several interface bounds. */
private fun Type.isReference(): Boolean = descriptor.startsWith("L") || descriptor.startsWith("[")

private fun differsOnlyInReferenceClasses(facade: Descriptor, host: Descriptor): Boolean {
    val facadeType = Type.getMethodType(facade)
    val hostType = Type.getMethodType(host)
    val pairs = facadeType.argumentTypes.zip(hostType.argumentTypes) + (facadeType.returnType to hostType.returnType)
    return facadeType.argumentCount == hostType.argumentCount &&
        pairs.all { [f, h] -> f == h || (f.isReference() && h.isReference()) }
}
