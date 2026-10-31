package dev.kettle.emitter.classfile

/**
 * Which runtime shape a [RuntimeBackingSpec] variant describes -- one `data class` per shape, replacing
 * an earlier flat `data class` + discriminator enum: Kotlin's own exhaustive `when (spec) { is X -> ... }`
 * type dispatch now does the discriminating, and each variant below carries ONLY the fields its own shape
 * actually uses.
 *
 * [RuntimeBackingSpec.DefaultForward] patches a real, already kotlinc-compiled root class DIRECTLY
 * (no facade indirection, unlike a top-level function or a plain `object`'s methods): an ordinary Kotlin
 * class member method with a trailing-default-suffix overload is called straight through TASTY onto its
 * own root class, so the new reduced-arity overload must land on that SAME class. See
 * [DefaultForwarderRuntimeBacking] for the shared body-emission logic, and
 * [ModuleFacadeRuntimeBacking]/[CaseClassRuntimeBacking] for the sibling case (a facade/module/companion
 * class's own [RuntimeBackingSpec.FacadeForwarders.defaultForwarders]) that reuses the identical bytecode
 * shape but targets a DIFFERENT (Kettle-authored) class.
 *
 * [RuntimeBackingSpec.OperatorAliasRoot] is [RuntimeBackingSpec.DefaultForward]'s sibling: an ordinary
 * Kotlin class member operator function (e.g. `operator fun plus(other: Vec): Vec`) is likewise
 * root-direct, so its extra Scala-symbolic-named alias method (`operatorAliases`) lands there too --
 * simpler than [RuntimeBackingSpec.DefaultForward] since every parameter is always supplied (no dummy
 * values, no mask). A plain Kotlin `object`'s (or companion's) own operator member reaches the FACADE path
 * instead -- [RuntimeBackingSpec.FacadeForwarders.operatorAliases] sits on a
 * [RuntimeBackingSpec.ModuleFacade]/[RuntimeBackingSpec.CaseClass] spec's own [RuntimeBackingSpec.CaseClass.facade]
 * exactly the way [RuntimeBackingSpec.FacadeForwarders.defaultForwarders] already does -- see
 * [OperatorAliasRuntimeBacking].
 *
 * [RuntimeBackingSpec.CtorDefaultForward] is [RuntimeBackingSpec.DefaultForward]'s constructor sibling,
 * root-direct the same way: a Kotlin class whose PRIMARY constructor carries a defaulted parameter gets one
 * reduced-arity `Scala3DefDef` named [CONSTRUCTOR_NAME] per omittable parameter set
 * (`KotlinToScala3Mapper.mapClassDef`), appended to `Scala3ClassDef.methods`. Structurally different from
 * [RuntimeBackingSpec.DefaultForward] in one way (ctor default ABI: marker-mask): kotlinc never compiles a
 * static `<init>$default` (a JVM `<init>` can't be `INVOKESTATIC`d), so the new overload's body
 * `INVOKESPECIAL`s kotlinc's own real marker+mask `<init>` instead -- see [CtorDefaultForwarderRuntimeBacking].
 *
 * [RuntimeBackingSpec.SuspendForward] names TWO related but distinct shapes sharing a
 * [RuntimeBackingSpec.Forwarder] list: as its own variant, a class or interface root's OWN suspend members
 * (abstract and concrete alike), verified directly against the real root class and never written -- see
 * [SuspendRuntimeBacking] and [RuntimeBackingPass]'s own branch. As
 * [RuntimeBackingSpec.FacadeForwarders.suspendForwarders] ON a
 * [RuntimeBackingSpec.ModuleFacade]/[RuntimeBackingSpec.CaseClass] spec's own facade (never its own
 * variant), a top-level/object/companion suspend member's facade forwarder, backed the same way an ordinary
 * forwarder entry is (reusing [ModuleFacadeRuntimeBacking]'s `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL`
 * shape unchanged -- only the classification differs, so a mismatch is diagnosed as suspend-specific).
 *
 * [RuntimeBackingSpec.ValueClass] patches a derived `@JvmInline value class`'s companion `apply` --
 * synthesized by `KotlinToScala3Mapper` only when the primary constructor is public -- to `INVOKESTATIC`
 * the real, kotlinc-compiled static `box-impl` factory and return its result directly. Its sidecar
 * filename (`value_class`) is a deliberate ordering choice: it sorts AFTER [RuntimeBackingSpec.ModuleFacade]'s
 * (`module_facade`) in [RuntimeBackingPass]'s alphabetical sidecar walk, so the companion module class
 * already exists (with `MODULE$`) by the time this AUGMENTS it, rather than building it fresh the way
 * [RuntimeBackingSpec.CaseClass]/[RuntimeBackingSpec.EnumClass]/[RuntimeBackingSpec.ModuleFacade] do -- see
 * [ValueClassRuntimeBacking].
 *
 * [RuntimeBackingSpec.DirectBoxBridgeRoot] patches a NEW method whose descriptor is the TASTY-declared one
 * (real `kotlin.Result[T]` at every bridged position) but whose BODY calls the real, kotlinc-compiled host
 * method under ITS OWN descriptor (bare `java.lang.Object` at those positions -- kotlinc never boxes a
 * direct, non-nullable `Result<T>` position itself): `INVOKESTATIC kotlin/Result.box-impl` on the raw
 * return when [RuntimeBackingSpec.DirectBoxBridge.returnBridged], `INVOKEVIRTUAL kotlin/Result.unbox-impl`
 * on each marked argument BEFORE the real call -- see [DirectBoxBridgeRuntimeBacking]. As its own variant
 * (this entry), it's root-direct for a class member method, mirroring [RuntimeBackingSpec.OperatorAliasRoot].
 * A top-level/object/companion function's bridge instead rides on
 * [RuntimeBackingSpec.FacadeForwarders.directBoxBridges], a list on the SAME
 * [RuntimeBackingSpec.ModuleFacade]/[RuntimeBackingSpec.CaseClass] spec's facade [facadeForwarders]'s
 * ordinary forwarders already builds, applied in the SAME pass ([ModuleFacadeRuntimeBacking]) -- no extra
 * sidecar-ordering dependency, unlike [RuntimeBackingSpec.ValueClass].
 *
 * [RuntimeBackingSpec.ValueClassMemberBridgeRoot] patches a real instance method onto a `@JvmInline value
 * class`'s own root for a member whose compiled form has a different name: `INVOKEVIRTUAL`s the real
 * name-mangled instance form when one exists, otherwise `GETFIELD`s the underlying value and
 * `INVOKESTATIC`s the real static twin -- see [ValueClassMemberBridgeRuntimeBacking]. Root-direct only.
 *
 * [RuntimeBackingSpec.ValueClassErasureBridge] patches a plain-named instance method onto an ORDINARY
 * class's own root for a member whose parameter (or return type, or receiver) erases through a value class
 * (`def.valueClassMangledHost`): `INVOKEVIRTUAL`s the real, kotlinc-compiled `<name>-<hash>` instance
 * method -- see [ValueClassErasureBridgeRuntimeBacking]. [RuntimeBackingSpec.ValueClassMemberBridgeRoot]'s
 * sibling, never both at once ([RuntimeBackingSpec.ValueClassMemberBridgeRoot] is a value class's OWN
 * member; this is another class's member calling INTO a value-class-erased parameter). Root-direct only.
 * The same variant also carries [RuntimeBackingSpec.ValueClassErasureBridge.erasedCtorDescriptor] when the
 * primary constructor erased a value-class parameter -- kotlinc compiles that constructor PRIVATE, so
 * [ValueClassErasureBridgeRuntimeBacking] widens it to PUBLIC before a Scala `new`/`apply`/`copy` can link
 * against it.
 *
 * What post-compile runtime backing needs to know that a `.class` file cannot tell it, overall:
 * `IrGenerationExtension` time is when Kettle knows a Kotlin declaration is a data class or an enum
 * class; post-compile time — [dev.kettle.emitter.classfile.TastyAttributionPass]'s slot — is when
 * kotlinc's real `.class` files finally exist to augment. A class file kotlinc is about to write cannot
 * be patched from the IR hook, so this sidecar is the channel between the two. Descriptors are recorded
 * here from the Scala 3 model, but the eventual writer treats kotlinc's own class file as the source of
 * truth and reports a mismatch rather than emitting bytecode that lies.
 *
 * The model (this file) is deliberately separate from the two logic files that build and persist it:
 * [RuntimeBackingSpecBuilders.kt] holds `allFor`/`of`/`facadeForwarders` and every variant builder,
 * [RuntimeBackingSpecCodec.kt] holds `render`/`parse`/`sidecarKindTag`, and
 * [RuntimeBackingSidecarFormat.kt] holds the low-level sidecar text-format constants/helpers the codec
 * uses. All three extend [RuntimeBackingSpec.Companion] so every existing `RuntimeBackingSpec.xxx(...)`
 * call site -- in production code and in tests alike -- keeps working unchanged.
 */

/**
 * How a [RuntimeBackingSpec.DefaultForwarder]'s new method body obtains the leading RECEIVER argument it
 * must pass to the real `<name>$default` static method, when the original function is an instance member
 * (a static original, e.g. a top-level function, needs none — [NONE]). Measured, real shapes only — see
 * [DefaultArgumentGroundTruthTest] and [ModuleFacadeRuntimeBacking]'s own KDoc for [GETSTATIC_INSTANCE] /
 * [Forwarder.companionOuterInternalName]'s KDoc for [GETSTATIC_COMPANION_FIELD].
 */
enum class DefaultReceiverSource {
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
 * A sealed interface with one `data class` variant per runtime shape -- see each variant's own KDoc above
 * for what it replaces and why it carries only the fields it does.
 */
sealed interface RuntimeBackingSpec {
    val rootInternalName: String
    val moduleInternalName: String?
    val simpleName: String

    /**
     * A Scala 3 case class's runtime backing. [facade] is null when the data class has no companion
     * (a companion is optional for a data class) or its companion declares nothing beyond the synthesized
     * `apply`/`unapply`.
     */
    data class CaseClass(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val accessors: List<Accessor> = [],
        val facade: FacadeForwarders? = null,
        val copyOverloads: List<CopyOverload> = [],
    ) : RuntimeBackingSpec

    /**
     * A Scala 3 enum's runtime backing. Carries nothing but [entryNames] -- no forwarders/accessors at all
     * (see [allFor]'s own enum branch: companions are fully synthesized, never forwarded).
     */
    data class EnumClass(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val entryNames: List<String> = [],
    ) : RuntimeBackingSpec

    /**
     * A plain Kotlin `object`'s (or a class's companion's) module-class runtime backing. [facade] is
     * always built here (never null), unlike [CaseClass]'s own.
     */
    data class ModuleFacade(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val facade: FacadeForwarders,
        val parentInternalName: String? = null,
        val interfaceInternalNames: List<String> = [],
    ) : RuntimeBackingSpec

    /** A plain (non-case, non-enum) class's own constructor `val`/`var` property accessors. */
    data class PlainAccessors(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val accessors: List<Accessor> = [],
    ) : RuntimeBackingSpec

    /** A Kotlin class member method's own trailing-default-suffix overload (root-direct: an ordinary
     *  class member's default-suffix overload, patched directly onto [rootInternalName]). */
    data class DefaultForward(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val defaultForwarders: List<DefaultForwarder> = [],
    ) : RuntimeBackingSpec

    /** A Kotlin class member operator function's own alias forwarder (root-direct). Named *Root* to avoid
     *  colliding with the nested [OperatorAlias] entry-payload type. */
    data class OperatorAliasRoot(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val operatorAliases: List<OperatorAlias> = [],
    ) : RuntimeBackingSpec

    /** A Kotlin class's own defaulted-primary-constructor reduced-arity overloads. */
    data class CtorDefaultForward(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val ctorDefaultForwarders: List<CtorDefaultForwarder> = [],
    ) : RuntimeBackingSpec

    /** A class/interface's OWN suspend members (verify-only, never written). */
    data class SuspendForward(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val suspendForwarders: List<Forwarder> = [],
    ) : RuntimeBackingSpec

    /** A derived `@JvmInline value class`'s companion `apply`, patched to box-impl. */
    data class ValueClass(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val accessors: List<Accessor> = [],
    ) : RuntimeBackingSpec

    /** A class member method's own direct-position `kotlin.Result<T>` box/unbox bridge (root-direct).
     *  Named *Root* to avoid colliding with the nested [DirectBoxBridge] entry-payload type. */
    data class DirectBoxBridgeRoot(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val directBoxBridges: List<DirectBoxBridge> = [],
    ) : RuntimeBackingSpec

    /** A `@JvmInline value class`'s own member whose real compiled form kotlinc gave a different name.
     *  Named *Root* to avoid colliding with the nested [ValueClassMemberBridge] entry-payload type. */
    data class ValueClassMemberBridgeRoot(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val valueClassMemberBridges: List<ValueClassMemberBridge> = [],
    ) : RuntimeBackingSpec

    /** An ordinary class's own member(s) whose parameter/return/receiver erases through a value class, plus
     *  (independently) its own primary constructor's access-widening when it erased a value-class
     *  parameter. [valueClassErasureForwarders] and [erasedCtorDescriptor] are independently optional -- a
     *  class can have one, the other, or both (ctor-only erasure with no erased member still gets a spec). */
    data class ValueClassErasureBridge(
        override val rootInternalName: String,
        override val moduleInternalName: String?,
        override val simpleName: String,
        val valueClassErasureForwarders: List<ValueClassErasureForwarder> = [],
        val erasedCtorDescriptor: String? = null,
    ) : RuntimeBackingSpec

    /** What [facadeForwarders] produces: ordinary forwarders, plus any trailing-default-suffix
     *  overload forwarders, plus any operator-alias forwarders, for the same members. Carried by
     *  [CaseClass.facade] (nullable there) and [ModuleFacade.facade] (never null there). */
    data class FacadeForwarders(
        val forwarders: List<Forwarder>,
        val defaultForwarders: List<DefaultForwarder>,
        val operatorAliases: List<OperatorAlias> = [],
        val fieldForwarders: List<FieldForwarder> = [],
        val varargCollisionDiagnostics: List<String> = [],
        val suspendForwarders: List<Forwarder> = [],
        val directBoxBridges: List<DirectBoxBridge> = [],
    ) {
        /** True when every forwarder-group list is empty -- the sidecar text prints zero lines for such a
         *  value either way, so [CaseClass.facade] collapses it to null rather than an empty instance. */
        fun isEmpty(): Boolean = forwarders.isEmpty() &&
            defaultForwarders.isEmpty() &&
            operatorAliases.isEmpty() &&
            fieldForwarders.isEmpty() &&
            varargCollisionDiagnostics.isEmpty() &&
            suspendForwarders.isEmpty() &&
            directBoxBridges.isEmpty()
    }

    /**
     * One synthesized partial-`copy` overload's runtime backing: a NEW instance method named
     * `copy` whose [suppliedIndices] arguments come from local slots and whose every OTHER constructor
     * parameter is read from the receiver's own field via `ALOAD 0; GETFIELD`. Indices point into
     * [RuntimeBackingSpec.CaseClass.accessors], which is in constructor-parameter order.
     */
    data class CopyOverload(val suppliedIndices: List<Int>)

    /**
     * One reduced-arity constructor overload's runtime backing: a NEW `<init>` on the real,
     * kotlinc-compiled root class whose body loads `this`, interleaves the supplied arguments and a dummy
     * per dropped parameter at their ORIGINAL positions, pushes [mask] and a null
     * `DefaultConstructorMarker`, and `INVOKESPECIAL`s kotlinc's own marker+mask `<init>` on the same
     * class. Nothing about this shape appears in Kettle's emitted TASTY — the TASTY declares an ordinary
     * reduced-arity Scala constructor.
     */
    data class CtorDefaultForwarder(
        /** This new `<init>`'s OWN descriptor: the supplied parameters only, returning V. */
        val descriptor: String,
        /** The real marker+mask `<init>` descriptor kotlinc compiled, measured directly against javap. */
        val defaultCtorDescriptor: String,
        /** Bitmask over ALL original constructor value parameters, 0-indexed. */
        val mask: Int,
        /** JVM descriptor of each DROPPED parameter, in ORIGINAL declaration order. */
        val droppedParamDescriptors: List<String>,
    )

    /** One case-class/plain-class accessor: its name and its JVM descriptor. [isMutable] is read only by
     *  [RuntimeBackingSpec.PlainAccessors] backing (a
     *  case-class accessor is a constructor `val`, never a class-body `var` — always false there) — when
     *  true, [dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking] also backs the `<name>_=` setter
     *  [Scala3TreePickler]'s `mutableSetterDefDef` pickled alongside the getter. */
    data class Accessor(
        val name: String,
        val descriptor: String,
        val isMutable: Boolean = false,
    )

    /**
     * One trailing-default-suffix overload's runtime backing (default-value half): a NEW,
     * reduced-arity, INSTANCE method whose body reconstructs the real `$default` argument list by walking
     * the ORIGINAL value-parameter positions — pushing a dummy from [droppedParamDescriptors] at each
     * position [mask] marks dropped (not necessarily a trailing suffix) and loading the next
     * supplied local slot otherwise — pushes [mask], pushes a `null` marker, and `INVOKESTATIC`s kotlinc's
     * own real `<name>$default` on [hostInternalName]
     * — see [DefaultForwarderRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE
     * method (never `static`), whether it lands on a Kettle-authored facade/module/companion class (whose
     * own singleton is this method's `this`) or directly on a real root class (whose own instance is this
     * method's `this`) — [receiverSource] says how the SEPARATE, real `$default` receiver argument (if the
     * ORIGINAL Kotlin function is an instance member) is obtained, never what this new method's own kind is.
     */
    data class DefaultForwarder(
        /** Scala-visible name of this new method. */
        val name: String,
        /** This new method's OWN descriptor, exactly as declared on the target class — its params are the SUPPLIED leading parameters only (no receiver: every new method is an instance method reached the same way this spec's other members are). */
        val descriptor: String,
        /** JVM internal name of the class that declares the real `<name>$default` static method kotlinc generated — also the class [DefaultReceiverSource.ALOAD_THIS]/[DefaultReceiverSource.GETSTATIC_INSTANCE] read the receiver's static type from. */
        val hostInternalName: String,
        /** The real, full `<name>$default` descriptor on [hostInternalName]: `(<receiver?>, <all original value-parameter types>, int, java.lang.Object)<returnType>` — measured by `DefaultArgumentGroundTruthTest`. */
        val defaultMethodDescriptor: String,
        /** How to obtain the `$default` call's leading receiver argument, or [DefaultReceiverSource.NONE] when the original function is static. */
        val receiverSource: DefaultReceiverSource,
        /** Bitmask over ALL of the original function's value parameters (0-indexed, receiver/context not counted): bit `i` set means value-parameter `i` is dropped by this overload. */
        val mask: Int,
        /** JVM descriptor of each DROPPED parameter, in ORIGINAL declaration order (not necessarily a
         *  trailing suffix) — [mask] says which original positions they occupy, and
         *  [DefaultForwarderRuntimeBacking.emitBody] interleaves them accordingly. A correctly-shaped dummy
         *  (0/0L/0.0f/0.0d/`aconst_null`) is pushed for each. */
        val droppedParamDescriptors: List<String>,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionOuterInternalName]. */
        val companionOuterInternalName: String? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionFieldName]. */
        val companionFieldName: String? = null,
        /** Real compiled name whose `<hostName>$default` static the body calls; differs from [name] when
         *  the Scala member was re-homed under another name (a relocated companion `apply`) or the Kotlin
         *  function carries `@JvmName`. */
        val hostName: String = name,
    )

    /**
     * One operator-alias forwarder's runtime backing: a NEW, INSTANCE method with the SAME
     * descriptor as [realMethodName] (unlike [DefaultForwarder], no mask or dropped/dummy parameters --
     * every parameter is always supplied) that loads every parameter from local slots, `INVOKEVIRTUAL`s
     * [realMethodName] on [hostInternalName], and returns its result directly — see
     * [OperatorAliasRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE method (never
     * `static`: a Kotlin operator convention function always needs a receiver, so [receiverSource] is never
     * [DefaultReceiverSource.NONE] in practice), whether it lands on a Kettle-authored facade/module/
     * companion class or directly on a real root class — [receiverSource] says how the SEPARATE, real
     * receiver this new method calls [realMethodName] ON is obtained, never what this new method's own kind
     * is.
     */
    data class OperatorAlias(
        /**
         * This new method's OWN, real JVM-legal name — already `scala.reflect.NameTransformer`-encoded
         * (e.g. `$plus`, `unary_$minus`) when the TASTY-visible Scala name is symbolic; unchanged when it
         * is already a plain identifier (`apply`, `update`). The TASTY-visible name a Scala consumer
         * actually resolves `a + b` against (e.g. literally `+`) is a SEPARATE, unencoded
         * [dev.kettle.model.scala3.Scala3DefDef.name] the mapper already pickled — this field is what real
         * scalac's own JVM backend expects to `INVOKEVIRTUAL`, measured ground-truth against a real scalac
         * 3.x consumer (see the encoding table's own KDoc on [scalaJvmOperatorName]).
         */
        val name: String,
        /** This new method's OWN descriptor — IDENTICAL to [realMethodName]'s real descriptor on [hostInternalName] (no receiver, no mask/dummy suffix: every parameter is always supplied). */
        val descriptor: String,
        /** JVM internal name of the class that declares the real [realMethodName] instance method kotlinc compiled — also the class [DefaultReceiverSource.ALOAD_THIS]/[DefaultReceiverSource.GETSTATIC_INSTANCE] read the receiver's static type from. */
        val hostInternalName: String,
        /** The ORIGINAL, plain-named Kotlin method this alias forwards to — always genuinely declared on [hostInternalName] with [descriptor] (verified against the real class file, never trusted blind). */
        val realMethodName: String,
        /** How to obtain the receiver this new method calls [realMethodName] on. */
        val receiverSource: DefaultReceiverSource,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [DefaultForwarder.companionOuterInternalName]. */
        val companionOuterInternalName: String? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [DefaultForwarder.companionFieldName]. */
        val companionFieldName: String? = null,
    )

    /**
     * One direct-position `kotlin.Result<T>` box/unbox bridge's runtime backing: a NEW, INSTANCE method
     * carrying [descriptor] (the TASTY-declared shape, real `kotlin.Result[T]` at every bridged position)
     * whose body loads every parameter from local slots -- `INVOKEVIRTUAL kotlin/Result.unbox-impl` on each
     * one whose index is in [paramBridgedIndices] first -- calls the real host method under [hostDescriptor]
     * (bare `java.lang.Object` at those same positions, [hostInternalName]/[hostName]'s own real, measured
     * shape), `INVOKESTATIC kotlin/Result.box-impl` on the raw result when [returnBridged], and returns —
     * see [DirectBoxBridgeRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE method,
     * whether it lands on a Kettle-authored facade/module/companion class or directly on a real root class
     * — [receiverSource] says how the SEPARATE, real receiver this new method calls the host ON is obtained
     * (or [DefaultReceiverSource.NONE] for a static real host, e.g. a top-level function).
     */
    data class DirectBoxBridge(
        /** This new method's OWN, TASTY-visible name — always [dev.kettle.model.scala3.Scala3DefDef.name] unchanged (no NameTransformer encoding: a bridge is never an operator alias). */
        val name: String,
        /** This new method's OWN descriptor — the TASTY-declared shape, real `kotlin.Result[T]` at every bridged position. */
        val descriptor: String,
        /** JVM internal name of the class that declares the real host method kotlinc compiled. */
        val hostInternalName: String,
        /** The real host method's own name — equal to [name] unless `@JvmName` diverges it. */
        val hostName: String = name,
        /** The real host method's own descriptor — [descriptor] with `Ljava/lang/Object;` substituted at [returnBridged]'s return position and at each [paramBridgedIndices] parameter position; every other position is identical to [descriptor]. */
        val hostDescriptor: String,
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
        val companionOuterInternalName: String? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [OperatorAlias.companionFieldName]. */
        val companionFieldName: String? = null,
    ) {
        init {
            require(returnBridged || paramBridgedIndices.isNotEmpty() || name != hostName) {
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
    data class ValueClassMemberBridge(
        /** TASTY-visible name of the new instance method. */
        val name: String,
        /** Its own descriptor -- the already-erased TASTY shape, e.g. `(J)J` for Duration.plus. */
        val descriptor: String,
        /** The value class's own root class; the patch target and the real target's owner. */
        val hostInternalName: String,
        /** Name prefix of the real target (`<hostName>-impl` or `<hostName>-<hash>`). */
        val hostName: String,
        /** The value class's single underlying instance field, read only when the target is static. */
        val underlyingFieldName: String,
    )

    /**
     * One ordinary class member's erasure-bridge: a NEW, real INSTANCE method named [name] with
     * descriptor [descriptor] patched onto [hostInternalName] (its OWN root, never a value class's), for
     * a member whose real compiled form kotlinc name-mangles as `<hostName>-<hash>` because a parameter
     * (or the return type, or the receiver) erased through a value class -- resolved against the real
     * class file at apply time; see [ValueClassErasureBridgeRuntimeBacking].
     */
    data class ValueClassErasureForwarder(
        /** TASTY-visible name of the new instance method. */
        val name: String,
        /** Its own descriptor -- the already-erased TASTY shape, e.g. `(D)D`. */
        val descriptor: String,
        /** The host class's own root; the patch target and the real target's owner. */
        val hostInternalName: String,
        /** Name prefix of the real, kotlinc-compiled target (`<hostName>-<hash>`). */
        val hostName: String,
    )

    /** One module-class method that forwards into kotlinc's own real bytecode. */
    data class Forwarder(
        /** The Scala-visible method name on the module class. */
        val name: String,
        /** Its JVM descriptor, computed by [JvmDescriptors] from the [dev.kettle.model.scala3.Scala3DefDef]. */
        val descriptor: String,
        val hostInternalName: String,
        val hostIsStatic: Boolean,
        /**
         * The REAL JVM method name on [hostInternalName] this forwarder invokes — defaults to [name] for a
         * Kotlin `fun`, where the two always match. A `val`/`var` PROPERTY's forwarder sets this to
         * Kotlin's own `get<Name>` getter-method convention name instead: a Scala 3 `val` member's
         * TASTY-visible name (called with no `get`
         * prefix, e.g. `defaultOrigin`) never matches the JavaBean-style getter kotlinc actually compiles a
         * Kotlin property to (`getDefaultOrigin`) — forwarding under the WRONG name is exactly what produced
         * a real, reproduced `NoSuchMethodError` before this field existed.
         */
        val hostName: String = name,
        /**
         * Non-null ONLY when [hostInternalName] is a COMPANION object's class. A companion's
         * singleton instance is NOT reached the way a plain top-level `object` is (`GETSTATIC
         * host.INSTANCE`) — Kotlin never puts an `INSTANCE` field on a companion class itself. Instead the
         * OUTER class carries a static field, named after the companion's own simple Kotlin name (measured:
         * `Point` declares `public static final Point$Companion Companion;`), holding the instance. When
         * set, this is that outer class's internal name (this forwarder's own [RuntimeBackingSpec.rootInternalName]
         * for every current caller); [companionFieldName] is the field to `GETSTATIC` on it.
         */
        val companionOuterInternalName: String? = null,
        /** The static field name on [companionOuterInternalName] holding the companion instance — see
         *  [companionOuterInternalName]'s own KDoc. Non-null exactly when that field is. */
        val companionFieldName: String? = null,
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
        val hostDescriptor: String = descriptor,
        /** The JVM internal name of the repeated parameter's element (`java/lang/String`, `kotlin/Pair`),
         *  non-null exactly when [descriptor] and [hostDescriptor] diverge on a vararg. */
        val varargElementInternalName: String? = null,
        /**
         * True when this suspend forwarder's own real, synchronous fast-path return needs the conditional
         * `COROUTINE_SUSPENDED`-check-then-`box-impl` sequence kotlinc's own compiled `invokeSuspend`
         * already uses for a suspend function whose declared return is a direct, non-nullable
         * `kotlin.Result<T>` -- see [RuntimeBackingSpec.SuspendForward]'s own KDoc and
         * [DirectBoxBridgeRuntimeBacking.emitSuspendCheckedBoxReturn]. Always false for every
         * non-suspend [Forwarder] -- an ordinary function's own return-position bridge is
         * [DirectBoxBridge]'s job instead, which needs a genuinely different method (a real descriptor
         * divergence at the return position, never present here since a suspend function's real ABI return
         * is already bare `Object` on both [descriptor] and [hostDescriptor]).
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
    ) {
        init {
            val directBridged = directBridgeReturn || directBridgeParamIndices.isNotEmpty()
            val nothingVoidDivergence =
                descriptor.replace("Lscala/runtime/Nothing$;", "Ljava/lang/Void;") == hostDescriptor
            require(
                hostDescriptor == descriptor || varargElementInternalName != null || directBridged ||
                    nothingVoidDivergence,
            ) {
                "Forwarder $name: hostDescriptor/descriptor divergence must be explained by a vararg, a " +
                    "suspend direct-bridge marker, or a Nothing/Void erasure divergence; got " +
                    "descriptor=$descriptor hostDescriptor=$hostDescriptor " +
                    "element=$varargElementInternalName directBridgeReturn=$directBridgeReturn " +
                    "directBridgeParamIndices=$directBridgeParamIndices"
            }
        }
    }

    /** See [Forwarder.hostNameResolution]. */
    enum class HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }

    /**
     * One module-class accessor whose real backing is a `@JvmField`-hoisted STATIC FIELD on the
     * companion's OUTER class, never a getter method on the companion itself: http4k's real
     * `Status.OK` measured off `org/http4k/core/Status.class` -- `KmProperty.getterSignature == null`,
     * `KmProperty.fieldSignature == "OK:Lorg/http4k/core/Status;"`. See [CompanionFieldRuntimeBacking].
     */
    data class FieldForwarder(
        /** The Scala-visible zero-arg accessor name on the module class (the property's own TASTY name). */
        val name: String,
        /** Its JVM method descriptor, e.g. `()Lkettle/companion/Signal;`. */
        val descriptor: String,
        /** The class that really declares the static field -- the companion's OUTER class. */
        val fieldOwnerInternalName: String,
        /** The real field name ([dev.kettle.model.scala3.Scala3ValDef.jvmFieldName]). */
        val fieldName: String,
    ) {
        /** The field's own descriptor -- always [descriptor]'s return type. */
        val fieldDescriptor: String get() = descriptor.substringAfter(')')
    }

    companion object {
        /** The sidecar file extension [RuntimeBackingSpecCodec]'s `render`/`parse` round-trip through
         *  and [RuntimeBackingPass] walks the derived-jar output directory for. */
        const val SIDECAR_EXTENSION: String = "kettle-backing"
    }
}
