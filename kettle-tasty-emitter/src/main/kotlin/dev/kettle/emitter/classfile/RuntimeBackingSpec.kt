package dev.kettle.emitter.classfile

import dev.kettle.emitter.VarargOverloadDisambiguation
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.OPERATOR_CHAR_ENCODINGS
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildDefaultForwarder
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildDirectBoxBridge
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildOperatorAlias
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildValueClassMemberBridge
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.facadeForwarders
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.nestedSpecsFor
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.plainAccessorsSpec
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.resolveVarargDescriptorCollisions
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.scalaJvmOperatorName
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.standaloneNestedModuleSpecsFor
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.util.assume
import dev.kettle.util.assumeNotNull
import dev.kettle.util.getOrAbort
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.runCatchingOrNull

/**
 * Which runtime shape a [RuntimeBackingSpec] describes.
 *
 * [RuntimeBackingKind.DEFAULT_FORWARD] (default-value half) is the one kind that patches a
 * REAL, already kotlinc-compiled root class DIRECTLY, rather than a Kettle-authored facade/module class:
 * an ordinary Kotlin class member method with a trailing-default-suffix overload is called straight
 * through TASTY onto its own real root class (no facade indirection at all, unlike a top-level function or
 * a plain `object`'s own methods), so the new reduced-arity overload must be added to that SAME real class.
 * See [DefaultForwarderRuntimeBacking] for the shared body-emission logic, and
 * [ModuleFacadeRuntimeBacking]/[CaseClassRuntimeBacking] for the sibling case (a facade/module/companion
 * class's own [RuntimeBackingSpec.defaultForwarders]) that reuses the identical bytecode shape but targets
 * a DIFFERENT (Kettle-authored) class.
 *
 * [RuntimeBackingKind.OPERATOR_ALIAS] is [DEFAULT_FORWARD]'s own sibling: an ordinary Kotlin
 * class member operator function (e.g. `operator fun plus(other: Vec): Vec`) is likewise called straight
 * through TASTY onto its own real root class, so its extra Scala-symbolic-named alias method
 * (`RuntimeBackingSpec.operatorAliases`) must land there too — patched DIRECTLY onto the real root class,
 * simpler than [DEFAULT_FORWARD] since every parameter is always supplied (no dummy values, no mask). A
 * plain Kotlin `object`'s (or companion's) own operator member function reaches the FACADE path instead —
 * [RuntimeBackingSpec.operatorAliases] sits on a [MODULE_FACADE]/[CASE_CLASS] spec exactly the way
 * [RuntimeBackingSpec.defaultForwarders] already does — see [OperatorAliasRuntimeBacking] for the shared
 * body-emission logic.
 *
 * [RuntimeBackingKind.CTOR_DEFAULT_FORWARD] is [DEFAULT_FORWARD]'s constructor sibling: a Kotlin class
 * whose PRIMARY constructor carries a defaulted parameter gets one reduced-arity `Scala3DefDef` named
 * [CONSTRUCTOR_NAME] per omittable parameter set (`KotlinToScala3Mapper.mapClassDef`), appended to
 * `Scala3ClassDef.methods` exactly like [DEFAULT_FORWARD]'s own trailing-default-suffix overloads —
 * patched DIRECTLY onto the real, kotlinc-compiled root class, never a facade. Structurally DIFFERENT from
 * [DEFAULT_FORWARD] in exactly one way (ctor default ABI: marker-mask): kotlinc never compiles a static
 * `<init>$default` (a JVM `<init>` can never be `INVOKESTATIC`d), so the new constructor overload's body
 * `INVOKESPECIAL`s kotlinc's own real, already-compiled marker+mask `<init>` instead — see
 * [CtorDefaultForwarderRuntimeBacking].
 *
 * [RuntimeBackingKind.SUSPEND_FORWARD] names TWO related but distinct shapes sharing [suspendForwarders]:
 * as [spec.kind], a class or interface root's OWN suspend members (abstract and concrete alike), verified
 * directly against the real root class and never written — see [SuspendRuntimeBacking] and
 * [RuntimeBackingPass]'s own branch. As a list ON a [MODULE_FACADE]/[CASE_CLASS] spec (never its own
 * `kind`), a top-level/object/companion suspend member's facade forwarder, backed the same way an ordinary
 * [forwarders] entry is (reusing [ModuleFacadeRuntimeBacking]'s `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL`
 * shape unchanged — a suspend forwarder's real ABI needs no new emission code, only this distinct
 * classification so a mismatch is diagnosed as suspend-specific in a build log).
 *
 * [RuntimeBackingKind.VALUE_CLASS] patches a derived `@JvmInline value class`'s companion `apply` --
 * synthesized by `KotlinToScala3Mapper` only when the class's primary constructor is public -- to
 * `INVOKESTATIC` the real, kotlinc-compiled static `box-impl` factory and return its result directly. Its
 * own sidecar filename (`value_class`) is a deliberate ordering choice: it sorts AFTER
 * [MODULE_FACADE]'s (`module_facade`) in [RuntimeBackingPass]'s alphabetical sidecar walk, so the
 * companion module class already exists (with `MODULE$`) by the time this AUGMENTS it, rather than
 * building the module fresh the way [CASE_CLASS]/[ENUM]/[MODULE_FACADE] do -- see [ValueClassRuntimeBacking].
 *
 * [RuntimeBackingKind.DIRECT_BOX_BRIDGE] patches a NEW method whose descriptor is the TASTY-declared
 * one (real `kotlin.Result[T]` at every bridged position) but whose BODY calls the real, kotlinc-compiled
 * host method under ITS OWN real descriptor (bare `java.lang.Object` at those same positions -- kotlinc
 * never boxes a DIRECT, non-nullable `Result<T>` position itself), `INVOKESTATIC kotlin/Result.box-impl`
 * on its raw return when [RuntimeBackingSpec.DirectBoxBridge.returnBridged], and `INVOKEVIRTUAL
 * kotlin/Result.unbox-impl` on each marked incoming argument BEFORE the real call — see
 * [DirectBoxBridgeRuntimeBacking]. As its own dedicated `kind` (this enum entry), it patches a real,
 * kotlinc-compiled ROOT class directly for a class member method -- no facade indirection, mirroring
 * [OPERATOR_ALIAS]. A top-level/object/companion function's own bridge instead rides on
 * [RuntimeBackingSpec.directBoxBridges], a list carried directly on the SAME [MODULE_FACADE]/[CASE_CLASS]
 * spec [facadeForwarders]'s ordinary [forwarders] already builds for it, and is applied in the SAME pass
 * ([ModuleFacadeRuntimeBacking]) -- no extra sidecar-ordering dependency needed there, unlike [VALUE_CLASS].
 *
 * [RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE] patches a real instance method onto a `@JvmInline
 * value class`'s own root class for a member whose real compiled form has a different name: it
 * `INVOKEVIRTUAL`s the real name-mangled instance form when one exists, otherwise `GETFIELD`s the
 * underlying value and `INVOKESTATIC`s the real static twin -- see [ValueClassMemberBridgeRuntimeBacking].
 * Root-direct only.
 *
 * [RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE] patches a plain-named instance method onto an ORDINARY
 * class's own real root for a member whose parameter (or return type, or receiver) erases through a value
 * class (`def.valueClassMangledHost`): it `INVOKEVIRTUAL`s the real, kotlinc-compiled `<name>-<hash>`
 * instance method -- see [ValueClassErasureBridgeRuntimeBacking]. [VALUE_CLASS_MEMBER_BRIDGE]'s own sibling,
 * never both at once ([VALUE_CLASS_MEMBER_BRIDGE] is a value class's OWN member; this is any other class's
 * member calling INTO a value-class-erased parameter). Root-direct only. The SAME spec/kind also carries
 * [RuntimeBackingSpec.erasedCtorDescriptor] when the class's own primary constructor erased a value-class
 * parameter -- kotlinc compiles that constructor PRIVATE, so [ValueClassErasureBridgeRuntimeBacking] widens
 * it to PUBLIC before a Scala `new`/`apply`/`copy` can link against it.
 */
enum class RuntimeBackingKind { CASE_CLASS, ENUM, MODULE_FACADE, PLAIN_ACCESSORS, DEFAULT_FORWARD, OPERATOR_ALIAS, CTOR_DEFAULT_FORWARD, SUSPEND_FORWARD, VALUE_CLASS, DIRECT_BOX_BRIDGE, VALUE_CLASS_MEMBER_BRIDGE, VALUE_CLASS_ERASURE_BRIDGE }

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
     * ([RuntimeBackingKind.DEFAULT_FORWARD]) — its own `this` (local slot 0) IS the correct receiver, with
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
 * What post-compile runtime backing needs to know that a `.class` file cannot tell it.
 *
 * `IrGenerationExtension` time is when Kettle knows a Kotlin declaration is a data class or an enum
 * class; post-compile time — [dev.kettle.emitter.classfile.TastyAttributionPass]'s slot — is when
 * kotlinc's real `.class` files finally exist to augment. A class file kotlinc is about to write cannot
 * be patched from the IR hook, so this sidecar is the channel between the two.
 *
 * Descriptors are recorded here from the Scala 3 model, but the eventual writer treats kotlinc's own
 * class file as the source of truth and reports a mismatch rather than emitting bytecode that lies.
 */
data class RuntimeBackingSpec(
    val kind: RuntimeBackingKind,
    val rootInternalName: String,
    val moduleInternalName: String,
    val simpleName: String,
    val accessors: List<Accessor> = emptyList(),
    val entryNames: List<String> = emptyList(),
    val forwarders: List<Forwarder> = emptyList(),
    /**
     * One [Forwarder] per suspend member. On a [MODULE_FACADE]/[CASE_CLASS] spec, one per top-level/
     * object/companion suspend member among the SAME object's methods that [forwarders] already covers for
     * non-suspend members. On a [RuntimeBackingKind.SUSPEND_FORWARD] spec, one per class/interface-body
     * suspend member declared directly on [rootInternalName] (abstract or concrete), verified against that
     * real root class and never written. Kept as a SEPARATE list from [forwarders] purely so a suspend-
     * specific mismatch is diagnosed as such — see [RuntimeBackingKind.SUSPEND_FORWARD]'s own KDoc.
     */
    val suspendForwarders: List<Forwarder> = emptyList(),
    /**
     * MODULE_FACADE only: the JVM internal name of the real class this Kotlin `object` extends,
     * when it is not the trivial `java.lang.Object` default — e.g. `arrow/core/Option` for
     * `object None : Option<Nothing>()`. Null for every plain object/`$package` facade. See
     * [ModuleFacadeRuntimeBacking] for how this is turned into a safe JVM
     * `extends`/`super()` pair, degrading to plain `Object` when no accessible parent constructor can be
     * confirmed on the real `.class` file.
     */
    val parentInternalName: String? = null,
    /**
     * MODULE_FACADE only: the JVM internal names of every real interface this Kotlin `object` implements
     * (`Scala3ObjectDef.traitParents`, already real/representable -- refused earlier if not) -- e.g.
     * `kotlin/coroutines/CoroutineContext` for `object EmptyCoroutineContext : CoroutineContext`. Empty for
     * a plain object/`$package` facade implementing nothing. Real, measured gap without this: the
     * synthesized module class used to be built with ZERO declared interfaces regardless of what the real
     * object implements, so consumer bytecode that holds the module-mirror value through its real
     * interface type (e.g. `kotlin.coroutines.jvm.internal.ContinuationImpl.intercepted` reading a
     * `CoroutineContext`) hit a real `IncompatibleClassChangeError: Class EmptyCoroutineContext$ does not
     * implement the requested interface CoroutineContext` the moment it was used as that interface type.
     */
    val interfaceInternalNames: List<String> = emptyList(),
    /**
     * One entry per trailing-default-suffix overload (default-value half) whose new method
     * lands on THIS spec's own target class: [moduleInternalName] for MODULE_FACADE/CASE_CLASS/ENUM (a
     * Kettle-authored facade — same target [forwarders] already uses), or [rootInternalName] for
     * DEFAULT_FORWARD (a real, kotlinc-compiled root class, patched directly). See
     * [DefaultForwarderRuntimeBacking] for the shared body it turns each entry into.
     */
    val defaultForwarders: List<DefaultForwarder> = emptyList(),
    /**
     * One entry per operator-alias forwarder whose new method lands on THIS spec's own
     * target class: [moduleInternalName] for MODULE_FACADE/CASE_CLASS (a Kettle-authored facade/companion
     * — same target [forwarders]/[defaultForwarders] already use), or [rootInternalName] for OPERATOR_ALIAS
     * (a real, kotlinc-compiled root class, patched directly). See [OperatorAliasRuntimeBacking] for the
     * shared body it turns each entry into.
     */
    val operatorAliases: List<OperatorAlias> = emptyList(),
    /**
     * One entry per synthesized partial-`copy` overload whose new `copy` method
     * lands on THIS spec's own [rootInternalName] (kotlinc's real, already-compiled data-class root,
     * patched directly alongside the unchanged full-arity `copy`). See [CopyOverload] and
     * [dev.kettle.emitter.classfile.CaseClassRuntimeBacking] for the `ALOAD 0; GETFIELD`-sourced body.
     */
    val copyOverloads: List<CopyOverload> = emptyList(),
    /**
     * One entry per synthesized reduced-arity constructor overload whose new `<init>`
     * lands on THIS spec's own [rootInternalName] (kotlinc's real, already-compiled root class, patched
     * directly). See [CtorDefaultForwarder] and
     * [dev.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking] for the `INVOKESPECIAL`-into-
     * kotlinc's-own-marker+mask-`<init>` body.
     */
    val ctorDefaultForwarders: List<CtorDefaultForwarder> = emptyList(),
    /**
     * One entry per getter-less, `@JvmField`-hoisted companion `val` whose new module-class
     * accessor lands on THIS spec's own [moduleInternalName] -- same target [forwarders] already uses. See
     * [CompanionFieldRuntimeBacking] for the `GETSTATIC`-bodied backing it turns each entry into.
     */
    val fieldForwarders: List<FieldForwarder> = emptyList(),
    /**
     * One entry per DIRECT-position `kotlin.Result<T>` box/unbox bridge whose new method lands on THIS
     * spec's own target class: [moduleInternalName] for MODULE_FACADE/CASE_CLASS (a Kettle-authored
     * facade/companion -- same target [forwarders]/[operatorAliases] already use), or [rootInternalName]
     * for [RuntimeBackingKind.DIRECT_BOX_BRIDGE] (a real, kotlinc-compiled root class, a class member
     * method patched directly). See [DirectBoxBridge] and [DirectBoxBridgeRuntimeBacking].
     */
    val directBoxBridges: List<DirectBoxBridge> = emptyList(),
    /**
     * One entry per value-class member whose real compiled form kotlinc gave a different name -- lands
     * DIRECTLY on THIS spec's own [rootInternalName] (a real, kotlinc-compiled root class, a class member
     * method patched directly, exactly like [directBoxBridges] on a [RuntimeBackingKind.DIRECT_BOX_BRIDGE]
     * spec). See [ValueClassMemberBridge] and [ValueClassMemberBridgeRuntimeBacking].
     */
    val valueClassMemberBridges: List<ValueClassMemberBridge> = emptyList(),
    /**
     * One entry per ORDINARY class member whose parameter erases through a value class -- lands DIRECTLY
     * on THIS spec's own [rootInternalName] (a real, kotlinc-compiled root class, a class member method
     * patched directly, exactly like [valueClassMemberBridges] on a [RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE]
     * spec, but for any OTHER class's own member, never a value class's own). See [ValueClassErasureForwarder]
     * and [ValueClassErasureBridgeRuntimeBacking].
     */
    val valueClassErasureForwarders: List<ValueClassErasureForwarder> = emptyList(),
    /**
     * [RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE] only: the real, kotlinc-compiled descriptor of a
     * primary constructor whose declared TASTY shape erased a value-class parameter --
     * [dev.kettle.model.scala3.Scala3ClassDef.valueClassErasedCtor]. kotlinc compiles that constructor
     * PRIVATE, pairing it with a public synthetic `DefaultConstructorMarker` twin only Kotlin callers use;
     * [ValueClassErasureBridgeRuntimeBacking] widens it to PUBLIC so a Scala caller's `new`/`apply`/`copy`
     * can link. Null when the class has no value-class-erased ctor parameter.
     */
    val erasedCtorDescriptor: String? = null,
    /**
     * One diagnostic per Seq-descriptor collision [resolveVarargDescriptorCollisions] found and reverted --
     * two same-named vararg overloads on this facade whose Seq-shaped descriptors collapsed to the same
     * signature. Surfaced by [ModuleFacadeRuntimeBacking.apply] into `Applied.skippedMembers`, never
     * silently dropped.
     */
    val varargCollisionDiagnostics: List<String> = emptyList(),
) {
    /**
     * One synthesized partial-`copy` overload's runtime backing: a NEW instance method named
     * `copy` whose [suppliedIndices] arguments come from local slots and whose every OTHER constructor
     * parameter is read from the receiver's own field via `ALOAD 0; GETFIELD`. Indices point into
     * [RuntimeBackingSpec.accessors], which is in constructor-parameter order.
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
     *  [RuntimeBackingKind.PLAIN_ACCESSORS] backing (a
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
     * descriptor as [realMethodName] (unlike [DefaultForwarder], no mask or dropped/dummy parameters —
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
        val paramBridgedIndices: Set<Int> = emptySet(),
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
         * `kotlin.Result<T>` -- see [RuntimeBackingKind.SUSPEND_FORWARD]'s own KDoc and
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
        val directBridgeParamIndices: Set<Int> = emptySet(),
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
        const val SIDECAR_EXTENSION: String = "kettle-backing"

        /** kotlinc's real marker FQN for a defaulted-constructor synthetic overload (javap-measured). */
        private const val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = "Lkotlin/jvm/internal/DefaultConstructorMarker;"

        /**
         * Every [RuntimeBackingSpec] [unit] needs: the unit's own spec (if any), PLUS one per nested case
         * class (08-07) — a Kotlin nested data class (`Either.Left`) needs the same case-class runtime
         * backing a top-level one gets, against kotlinc's real `Owner$Inner.class`. Walks
         * [Scala3ObjectDef.nestedClasses] (paired with [Scala3ObjectDef.nestedObjects]) RECURSIVELY, since
         * a nested class's own companion is itself an ordinary [Scala3ObjectDef] that could in principle
         * carry a further level of nesting — the current mapper (08-07) never builds one, but this walk
         * does not assume it never will.
         *
         * The unit's own spec follows exactly [of]'s pre-08-07 rules (see its own KDoc, preserved here
         * verbatim); [of] now delegates to `allFor(unit).firstOrNull()` so no pre-08-07 caller's behaviour
         * changes — the only unit shape this changes anything for (a non-case/non-enum classDef whose
         * companion carries nested case classes) never occurred before 08-07 added
         * [Scala3ObjectDef.nestedClasses].
         */
        fun allFor(unit: Scala3SourceUnit): List<RuntimeBackingSpec> {
            val objectDef = unit.objectDef
            val classDef = unit.classDef
            if (classDef == null && objectDef == null) return emptyList()

            val rootInternalName = KettleClassFileWriter.internalName(unit.packageName, unit.rootName)
            val moduleInternalName =
                objectDef?.let { KettleClassFileWriter.internalName(unit.packageName, it.moduleClassName) } ?: ""

            val ownSpec = when {
                classDef == null -> {
                    // objectDef is non-null here (the classDef==null && objectDef==null case returned above).
                    val obj = requireNotNull(objectDef)
                    val facade = facadeForwarders(obj)
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.MODULE_FACADE,
                        rootInternalName = rootInternalName,
                        moduleInternalName = moduleInternalName,
                        simpleName = unit.rootName,
                        forwarders = facade.forwarders,
                        suspendForwarders = facade.suspendForwarders,
                        defaultForwarders = facade.defaultForwarders,
                        operatorAliases = facade.operatorAliases,
                        fieldForwarders = facade.fieldForwarders,
                        directBoxBridges = facade.directBoxBridges,
                        varargCollisionDiagnostics = facade.varargCollisionDiagnostics,
                        parentInternalName = obj.classParent
                            .takeIf { it != Scala3TypeRef.OBJECT }
                            ?.let { JvmDescriptors.internalNameOf(it) },
                        interfaceInternalNames = obj.traitParents.map { JvmDescriptors.internalNameOf(it) },
                    )
                }

                classDef.isCase -> {
                    // A data class's OWN Kotlin companion can declare extra methods
                    // beyond the synthesized apply/unapply (e.g. a custom `origin()` factory).
                    // KotlinToScala3Mapper.mapDataClassCompanion already merges those into this
                    // unit's objectDef; without this, they typecheck (TASTY says they're companion
                    // members) but had NO runtime backing at all -- a real, reproduced
                    // NoSuchMethodError. Empty when there is no companion (a data class can be
                    // declared with none) or it declares nothing beyond apply/unapply.
                    val facade = objectDef?.let {
                        facadeForwarders(it, companionOuterInternalName = rootInternalName)
                    }
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.CASE_CLASS,
                        rootInternalName = rootInternalName,
                        moduleInternalName = moduleInternalName,
                        simpleName = unit.rootName,
                        accessors = classDef.caseAccessors.map {
                            Accessor(it.name, JvmDescriptors.descriptorOf(it.type))
                        },
                        forwarders = facade?.forwarders.orEmpty(),
                        suspendForwarders = facade?.suspendForwarders.orEmpty(),
                        defaultForwarders = facade?.defaultForwarders.orEmpty(),
                        operatorAliases = facade?.operatorAliases.orEmpty(),
                        fieldForwarders = facade?.fieldForwarders.orEmpty(),
                        directBoxBridges = facade?.directBoxBridges.orEmpty(),
                        varargCollisionDiagnostics = facade?.varargCollisionDiagnostics.orEmpty(),
                        // One entry per synthesized reduced-arity `copy` overload among the
                        // synthesized case-class members -- patched directly onto the real root class.
                        copyOverloads = classDef.methods.mapNotNull { m ->
                            m.copyOverload?.let { CopyOverload(it.suppliedIndices) }
                        },
                    )
                }

                classDef.isEnum -> {
                    // Enum companions (values()/valueOf()/fromOrdinal()) are fully synthesized by
                    // EnumSynthesis, never forwarded to real Kotlin bytecode -- objectDef is required
                    // here (an enum root always gets a companion).
                    val obj = requireNotNull(objectDef) { "an enum root must have a companion objectDef" }
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.ENUM,
                        rootInternalName = rootInternalName,
                        moduleInternalName = moduleInternalName,
                        simpleName = unit.rootName,
                        entryNames = obj.enumCases.sortedBy { it.ordinal }.map { it.name },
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
                classDef.values.any { !it.isAbstract && !it.valueClassMemberBridge } -> {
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
            // A constructor overload REUSES `Scala3DefDef.defaultForward` (see `CONSTRUCTOR_NAME`'s own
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
                    )
                }?.takeIf { it.isNotEmpty() }
                ?.let { entries ->
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.DEFAULT_FORWARD,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        defaultForwarders = entries,
                    )
                }

            // [DEFAULT_FORWARD]'s own sibling -- a Kotlin class's OWN operator member methods
            // (`classDef.methods`) likewise get NO module-class forwarder at all, called straight through
            // TASTY onto their real root class. Its own OPERATOR_ALIAS spec, independent of `ownSpec`'s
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
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.OPERATOR_ALIAS,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        operatorAliases = entries,
                    )
                }

            // [DIRECT_BOX_BRIDGE]'s own root-direct spec -- a Kotlin class's OWN member method carrying
            // either new marker field is called straight through TASTY onto its own real root class, exactly
            // parallel to [operatorAliasSpec] immediately above (ALOAD_THIS: this new method's own `this`
            // IS the real receiver).
            //
            // ITS OWN SIBLING, a NAME-only (never type) mismatch: an ABSTRACT Kotlin property whose real
            // compiled JVM getter name differs from the Kotlin-source name TASTY exposes it under (e.g.
            // `kotlin.coroutines.Continuation.context`, really compiled `getContext`) -- real, measured gap
            // (`AbstractMethodError` on `Continuation.getContext`): `plainAccessorsSpec` deliberately
            // excludes an abstract property (nothing concrete to forward FROM there -- see its own KDoc),
            // so without this, the REAL always-abstract getter stays permanently unsatisfiable by a Scala
            // subclass overriding only the Kotlin-idiomatic name. A bare `@targetName` on the abstract
            // TASTY declaration alone is NOT enough (measured directly against `scalac`: dotc additionally
            // requires the IMPLEMENTING subclass's own override to carry the identical annotation, which
            // would mean every Kettle consumer overriding such a property needs its own manual
            // `@targetName` -- exactly the per-consumer workaround this fix exists to avoid). Reuses
            // DirectBoxBridgeRuntimeBacking's existing reverse-bridge mechanism with ZERO box/unbox
            // (`returnBridged = false`, no bridged params) -- a pure two-way name forwarder, the same shape
            // `resumeWith`'s own type-erasure case already needed, minus the box-impl/unbox-impl steps.
            // An INTERFACE host is always safe: a Java interface can never declare a `final` method, so a
            // brand-new method name introduced here can never collide with one. A CLASS host is bridged
            // only for a property the mapper left WITHOUT a `targetName` -- a fresh abstract declaration
            // that overrides nothing. An abstract OVERRIDE keeps its `targetName` and is never bridged:
            // `kotlin.collections.AbstractList`'s `abstract override val size` would otherwise gain a
            // brand-new `size()` colliding with the inherited, always-final `AbstractCollection.size()`
            // Java-interop bridge kotlinc generates -- a real, measured
            // `java.lang.IncompatibleClassChangeError` the moment anything loads the class.
            val propertyNameBridges = classDef
                ?.values
                ?.mapNotNull { value ->
                    val realGetterName = value.jvmGetterName
                    val bridgeable = classDef.isTrait || value.targetName == null
                    if (!value.isAbstract || !bridgeable || realGetterName == null || realGetterName == value.name) {
                        null
                    } else {
                        val descriptor = runCatchingOrNull {
                            JvmDescriptors.methodDescriptor(emptyList(), value.type)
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

            val directBoxBridgeSpec = (
                classDef
                    ?.methods
                    // An abstract member has no root-class method body to patch a forwarder onto.
                    ?.filterNot { it.isAbstract }
                    ?.mapNotNull { def ->
                        buildDirectBoxBridge(
                            def,
                            host = rootInternalName,
                            receiverSource = DefaultReceiverSource.ALOAD_THIS,
                        )
                    }.orEmpty() + propertyNameBridges
            ).takeIf { it.isNotEmpty() }
                ?.let { entries ->
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.DIRECT_BOX_BRIDGE,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        directBoxBridges = entries,
                    )
                }

            // [VALUE_CLASS_MEMBER_BRIDGE]'s own root-direct spec -- one entry per marked member
            // (`def.valueClassMemberBridge`/`value.valueClassMemberBridge`, either shape) of a value
            // class, patching [rootInternalName] DIRECTLY. Independent of [valueClassConstructionSpec]
            // below (which augments the COMPANION module class instead) -- a public-constructor value
            // class with a marked member gets BOTH. Covers BOTH methods (`cd.methods`) and properties
            // (`cd.values`, e.g. `kotlin.Result.isFailure`/`isSuccess`) -- the two
            // `buildValueClassMemberBridge` overloads share the exact same bridge shape (zero-arg for a
            // property, since a getter is always zero-arg).
            val valueClassMemberBridgeSpec = classDef
                ?.takeIf { it.isValueClass }
                ?.let { cd ->
                    cd.ctorParams.singleOrNull()?.let { underlying ->
                        (
                            cd.methods
                                .asSequence()
                                .mapNotNull { def ->
                                    buildValueClassMemberBridge(
                                        def,
                                        host = rootInternalName,
                                        underlying.name,
                                    )
                                } +
                                cd.values
                                    .asSequence()
                                    .mapNotNull { value ->
                                        buildValueClassMemberBridge(
                                            value,
                                            host = rootInternalName,
                                            underlying.name,
                                        )
                                    }
                        ).toList()
                    }
                }?.takeIf { it.isNotEmpty() }
                ?.let { entries ->
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        valueClassMemberBridges = entries,
                    )
                }

            // [VALUE_CLASS_ERASURE_BRIDGE]'s own root-direct spec -- [VALUE_CLASS_MEMBER_BRIDGE]'s sibling
            // for any OTHER class's own member (never a value class's own, and never already covered by a
            // more specific marker): a member whose parameter/return/receiver erased through a value class
            // (`def.valueClassMangledHost`) but which is not itself a value-class member bridge, not
            // abstract (nothing to patch a forwarder onto), not a constructor, not suspend (refused in the
            // mapper already), and not already carrying its own default-forward/operator-alias/receiver/
            // context-param shape (each of those already builds its OWN forwarder elsewhere in this
            // function). `rootClassDef.isValueClass`/`isTrait` are excluded: a value class's own member
            // belongs to [valueClassMemberBridgeSpec] above, and an interface has no root-class method body
            // to patch a forwarder onto.
            // This spec ALSO carries [RuntimeBackingSpec.erasedCtorDescriptor] when the class's own primary
            // constructor erased a value-class parameter (never a value class's own, never an abstract/
            // sealed host -- nothing a real `new`/`apply`/`copy` could ever call there anyway): the
            // constructor-widening half ([ValueClassErasureBridgeRuntimeBacking]) rides the SAME spec/kind
            // as the member-forwarder half above, so a class with ctor-only erasure (no erased member) still
            // gets a spec built for it, not silently dropped by the member list's own emptiness check.
            val valueClassErasureForwarderEntries = classDef
                ?.takeIf { !it.isValueClass && !it.isTrait }
                ?.methods
                ?.asSequence()
                ?.filter { d ->
                    d.valueClassMangledHost && !d.valueClassMemberBridge && !d.isAbstract && !d.isSuspend &&
                        d.name != CONSTRUCTOR_NAME && d.defaultForward == null && d.operatorAlias == null &&
                        d.receiverParam == null && d.contextParams.isEmpty()
                }?.mapNotNull { d ->
                    runCatchingOrNull {
                        ValueClassErasureForwarder(
                            d.name,
                            JvmDescriptors.methodDescriptor(d.params.map { it.type }, d.returnType),
                            rootInternalName,
                            d.name,
                        )
                    }
                }.orEmpty()
                .toList()
            val erasedCtorDescriptor = classDef
                ?.takeIf {
                    !it.isValueClass && !it.isTrait && it.valueClassErasedCtor && !it.isAbstract && !it.isSealed
                }?.let { cd ->
                    runCatchingOrNull {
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
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        valueClassErasureForwarders = valueClassErasureForwarderEntries,
                        erasedCtorDescriptor = erasedCtorDescriptor,
                    )
                }

            // [CTOR_DEFAULT_FORWARD]'s own spec -- a Kotlin class's OWN reduced-arity
            // constructor overloads (`classDef.methods` entries named CONSTRUCTOR_NAME, one per omittable
            // defaulted primary-constructor parameter set) likewise patch [rootInternalName] DIRECTLY, no
            // facade indirection, exactly parallel to [defaultForwardSpec]/[operatorAliasSpec] above.
            val ctorDefaultForwardSpec = classDef
                ?.methods
                ?.filter { it.name == CONSTRUCTOR_NAME }
                ?.mapNotNull { def -> buildCtorDefaultForwarder(def, classDef) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { entries ->
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.CTOR_DEFAULT_FORWARD,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        ctorDefaultForwarders = entries,
                    )
                }

            // A class/interface's OWN suspend members (abstract and concrete alike) are called straight
            // through TASTY onto their real root class, exactly like defaultForwardSpec/operatorAliasSpec
            // above -- no facade indirection. Its own SUSPEND_FORWARD spec, independent of ownSpec's branch,
            // never filters on isAbstract: an interface's abstract suspend member needs the exact same
            // real-descriptor verification a concrete one does.
            val suspendMemberSpec = classDef
                ?.methods
                ?.filter { it.isSuspend }
                ?.mapNotNull { def -> classMemberSuspendForwarder(def, host = rootInternalName) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { entries ->
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.SUSPEND_FORWARD,
                        rootInternalName = rootInternalName,
                        moduleInternalName = "",
                        simpleName = unit.rootName,
                        suspendForwarders = entries,
                    )
                }

            // Companion-facade gap: a PLAIN (non-case, non-enum) class's own companion object previously
            // got NO runtime backing at all -- `Point$.class` was written as a completely empty stub
            // (`ClassFileEditor`'s zero-member shape) with no `MODULE$` field, so ANY companion member
            // call, including the "companion factory" `operator fun invoke(...)` idiom, threw a real,
            // reproduced `NoSuchFieldError: MODULE$` at the CONSUMER's runtime -- only ever typechecked
            // (`TopLevelAndObjectAcceptanceTest` proved companion LINKAGE, never companion EXECUTION).
            // Independent of `ownSpec` above (a plain
            // class can have BOTH its own constructor properties -- PLAIN_ACCESSORS -- AND a companion at
            // once), reusing the EXACT SAME MODULE_FACADE machinery a plain top-level object and a case
            // class's own companion already get: [objectDef] is the companion's own model,
            // `companionOuterInternalName = rootInternalName` (the outer class holding the static
            // `Companion` field), [moduleInternalName] is the companion's Kettle-authored facade class
            // (`Point$`).
            val companionFacadeSpec = if (classDef != null && !classDef.isCase && !classDef.isEnum &&
                objectDef != null
            ) {
                val facade = facadeForwarders(objectDef, companionOuterInternalName = rootInternalName)
                RuntimeBackingSpec(
                    kind = RuntimeBackingKind.MODULE_FACADE,
                    rootInternalName = rootInternalName,
                    moduleInternalName = moduleInternalName,
                    simpleName = unit.rootName,
                    forwarders = facade.forwarders,
                    suspendForwarders = facade.suspendForwarders,
                    defaultForwarders = facade.defaultForwarders,
                    operatorAliases = facade.operatorAliases,
                    fieldForwarders = facade.fieldForwarders,
                    directBoxBridges = facade.directBoxBridges,
                    varargCollisionDiagnostics = facade.varargCollisionDiagnostics,
                    interfaceInternalNames = objectDef.traitParents.map { JvmDescriptors.internalNameOf(it) },
                )
            } else {
                null
            }

            // A derived value class's companion `apply` -- present in `objectDef.methods` exactly when
            // KotlinToScala3Mapper synthesized it (a public primary constructor) -- needs its real bytecode
            // body patched to INVOKESTATIC the root's own box-impl. companionFacadeSpec above already built
            // the module's base MODULE_FACADE shape (MODULE$ plus any ordinary companion members, which
            // filters this member out via its own isValueClassConstructor exclusion); this spec AUGMENTS
            // that already-written module class rather than building it fresh -- see RuntimeBackingKind
            // .VALUE_CLASS's own KDoc for the sidecar-ordering reasoning this depends on.
            val valueClassConstructionSpec = classDef
                ?.takeIf { it.isValueClass }
                ?.let { objectDef?.methods?.singleOrNull { it.isValueClassConstructor } }
                ?.let { constructionMethod ->
                    // The synthesized apply's own param already carries the root type box-impl takes.
                    val underlying = constructionMethod.params.single()
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.VALUE_CLASS,
                        rootInternalName = rootInternalName,
                        moduleInternalName = moduleInternalName,
                        simpleName = unit.rootName,
                        accessors = listOf(
                            Accessor(underlying.name, JvmDescriptors.descriptorOf(underlying.type)),
                        ),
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
            ) + (objectDef?.let { nestedSpecsFor(it) }.orEmpty())
        }

        /**
         * The [RuntimeBackingSpec] for [unit]'s OWN root/companion pair only — never a nested one. See
         * [allFor]'s KDoc for the one unit shape where this now differs from calling [allFor] and taking
         * the first result yourself.
         *
         * Returns null only when [unit] carries a [Scala3ClassDef][dev.kettle.model.scala3.Scala3ClassDef]
         * but no [dev.kettle.model.scala3.Scala3ObjectDef] companion (CASE_CLASS/ENUM backing needs both).
         * A plain `object` or the `$package` facade — [unit.classDef] null, [unit.objectDef] non-null — now
         * ALWAYS gets a [RuntimeBackingKind.MODULE_FACADE] spec: the `NoSuchFieldError: MODULE$` gap this
         * closes affects every such class file Kettle authors, not only the ones with a forwarder to build
         * (a spec with an empty [forwarders] list still gets a real `MODULE$`, which is strictly better
         * than [KettleClassFileWriter.emptyClass]'s zero-member stub).
         */
        fun of(unit: Scala3SourceUnit): RuntimeBackingSpec? = allFor(unit).firstOrNull()

        /**
         * One [RuntimeBackingSpec] per STANDALONE nested singleton in [objectDef] — a `nestedObjects`
         * entry with NO matching `nestedClasses` sibling, i.e. a Kotlin `object`/`data object` that is a
         * sealed-hierarchy child declared in its parent's class body (http4k's real `sealed class BodyMode
         * { data object Memory }` shape). Without this, `Body2.Mem` would TYPECHECK (once the
         * mapper/pickler routes it) but fail at EXECUTION with a missing `MODULE$`, exactly like the
         * top-level `object` gap [RuntimeBackingKind.MODULE_FACADE] already closed.
         * [JvmDescriptors.internalNameOf] does the SAME `$`-joining [nestedSpecsFor] already uses for a
         * nested case class's companion — no second owner-computation path. Recurses into the standalone
         * object's own [Scala3ObjectDef.nestedObjects] for symmetry with [nestedSpecsFor]'s own recursion,
         * even though the current mapper never nests one two levels deep.
         */
        private fun standaloneNestedModuleSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> {
            val pairedNames = objectDef.nestedClasses.map { it.simpleName }.toSet()
            val ownerRef = Scala3TypeRef(objectDef.packageName, objectDef.simpleName)
            return objectDef.nestedObjects.filterNot { it.simpleName in pairedNames }.flatMap { nested ->
                val nestedRef = Scala3TypeRef("", nested.simpleName, owner = ownerRef)
                val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
                val facade = facadeForwarders(nested)
                val ownSpec = RuntimeBackingSpec(
                    kind = RuntimeBackingKind.MODULE_FACADE,
                    rootInternalName = nestedRootInternalName,
                    moduleInternalName = "$nestedRootInternalName$",
                    simpleName = nested.simpleName,
                    forwarders = facade.forwarders,
                    suspendForwarders = facade.suspendForwarders,
                    defaultForwarders = facade.defaultForwarders,
                    operatorAliases = facade.operatorAliases,
                    varargCollisionDiagnostics = facade.varargCollisionDiagnostics,
                    parentInternalName = nested.classParent
                        .takeIf { it != Scala3TypeRef.OBJECT }
                        ?.let { JvmDescriptors.internalNameOf(it) },
                    interfaceInternalNames = nested.traitParents.map { JvmDescriptors.internalNameOf(it) },
                )
                listOf(ownSpec) + nestedSpecsFor(nested)
            }
        }

        /**
         * The PLAIN_ACCESSORS spec for a class's own constructor `val`/`var` properties — shared by the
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
         * wrong body) the moment anything calls `result.isFailure`. [VALUE_CLASS_MEMBER_BRIDGE]'s own spec
         * (see its KDoc) backs it correctly instead.
         */
        private fun plainAccessorsSpec(
            rootInternalName: String,
            simpleName: String,
            values: List<Scala3ValDef>,
        ): RuntimeBackingSpec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.PLAIN_ACCESSORS,
            rootInternalName = rootInternalName,
            moduleInternalName = "",
            simpleName = simpleName,
            accessors = values
                .filterNot { it.isAbstract || it.valueClassMemberBridge }
                .map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable) },
        )

        /**
         * One [RuntimeBackingSpec] per nested case OR plain class in [objectDef], recursing into each one's
         * own companion. A nested case class gets a [RuntimeBackingKind.CASE_CLASS] spec; a nested plain
         * (non-case, non-enum, non-trait) class with constructor properties gets [plainAccessorsSpec] instead
         * — the same PLAIN_ACCESSORS mechanism a top-level plain class already gets. [JvmDescriptors.internalNameOf]
         * does the `$`-joining — byte-identical to kotlinc's own real nested-class JVM naming (see that
         * function's own KDoc). Also yields one spec per STANDALONE nested singleton — see
         * [standaloneNestedModuleSpecsFor].
         */
        private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
            objectDef.nestedClasses.flatMap { cls ->
                val nestedRef = Scala3TypeRef("", cls.simpleName, owner = requireNotNull(cls.owner))
                val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
                val ownSpecs = when {
                    cls.isCase -> {
                        listOf(
                            RuntimeBackingSpec(
                                kind = RuntimeBackingKind.CASE_CLASS,
                                rootInternalName = nestedRootInternalName,
                                moduleInternalName = "$nestedRootInternalName$",
                                simpleName = cls.simpleName,
                                accessors = cls.caseAccessors.map {
                                    Accessor(it.name, JvmDescriptors.descriptorOf(it.type))
                                },
                                // Partial `copy` is TOP-LEVEL-data-class only (see
                                // CaseClassSynthesis.classMembers' `synthesizePartialCopy` KDoc) -- a nested case
                                // class never carries a Scala3DefDef.copyOverload, so no entry is produced here.
                                copyOverloads = cls.methods.mapNotNull { m ->
                                    m.copyOverload?.let { CopyOverload(it.suppliedIndices) }
                                },
                            ),
                        )
                    }

                    !cls.isEnum && !cls.isTrait && cls.values.any { !it.isAbstract && !it.valueClassMemberBridge } -> {
                        listOf(plainAccessorsSpec(nestedRootInternalName, cls.simpleName, cls.values))
                    }

                    else -> {
                        emptyList()
                    }
                }
                val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
                ownSpecs + (nestedCompanion?.let { nestedSpecsFor(it) }.orEmpty())
            } + standaloneNestedModuleSpecsFor(objectDef)

        /**
         * One [Forwarder] per public member of [objectDef], targeting the real Kotlin JVM host [Task 1/2][
         * dev.kettle.model.scala3.Scala3DefDef.jvmOwnerInternalName] recorded — falling back to the
         * object's own [dev.kettle.model.scala3.Scala3ObjectDef.jvmFacadeInternalName] when a member's own
         * owner is empty. A member whose type is not descriptor-representable or whose own host is unknown
         * is dropped from the list rather than propagating an exception into the caller's build: [of] must
         * never throw.
         *
         * A generic method (`typeParams.isNotEmpty()`) is not filtered out here. Its erasure
         * IS already computable: a bare type-parameter reference erases to `Ljava/lang/Object;`
         * ([JvmDescriptors.descriptorOf]'s `isTypeParamRef` branch, unchanged), and an applied reference
         * whose own type argument is a type parameter (e.g. `Box<A>`) erases to its raw head's descriptor
         * (the same [JvmDescriptors] rule every non-generic applied-type forwarder also relies on) — the
         * exact JVM erasure rule, not a guess. `runCatching` below still catches the case a
         * genuinely-unrepresentable type reaches here (e.g. an owner-qualified ref), so a computation
         * failure still safely drops that one forwarder rather than throwing.
         */
        /**
         * @param companionOuterInternalName non-null ONLY when [objectDef] is a COMPANION object's
         *   TASTY-side model — the outer class's internal name, so each forwarder can carry
         *   the `GETSTATIC outer.<CompanionSimpleName> Louter$CompanionSimpleName;` shape a companion's
         *   singleton actually needs, in place of the plain-object `GETSTATIC host.INSTANCE` shape. Null
         *   for the `$package` facade and plain top-level `object` callers, which really do use `INSTANCE`.
         */

        /** What [facadeForwarders] produces: ordinary forwarders, plus any trailing-default-suffix
         *  overload forwarders, plus any operator-alias forwarders, for the same members. */
        private data class FacadeForwarders(
            val forwarders: List<Forwarder>,
            val defaultForwarders: List<DefaultForwarder>,
            val operatorAliases: List<OperatorAlias> = emptyList(),
            val fieldForwarders: List<FieldForwarder> = emptyList(),
            val varargCollisionDiagnostics: List<String> = emptyList(),
            val suspendForwarders: List<Forwarder> = emptyList(),
            val directBoxBridges: List<DirectBoxBridge> = emptyList(),
        )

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
            facadeName: String,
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
            val diagnostics = collidingGroups.map { (key, group) ->
                val (name, facadeDescriptor) = key
                "kettle: $facadeName.$name has ${group.size} overloads whose repeated parameters both erase to " +
                    "$facadeDescriptor (${group.joinToString(", ") { it.hostDescriptor }}) and could not be given " +
                    "distinct JVM names -- all reverted to their array descriptors; Scala T* call syntax will " +
                    "not link for them"
            }
            return FacadeForwarders(resolved, emptyList(), varargCollisionDiagnostics = diagnostics)
        }

        private fun facadeForwarders(
            objectDef: Scala3ObjectDef,
            companionOuterInternalName: String? = null,
        ): FacadeForwarders {
            // A companion class's own simple Kotlin name (the Kotlin-real, `$`-joined internal name's last
            // segment, e.g. "Companion" from "kettle/sample/Point$Companion") IS the outer class's static
            // field name holding it — Kotlin's own, measured convention.
            fun companionFieldNameFor(hostInternalName: String): String? =
                companionOuterInternalName?.let { hostInternalName.substringAfterLast('$') }

            // Computed ONCE from the full, unfiltered member list -- Scala3TreePickler's own
            // pickleObject makes the identical call over the identical list, so the two sides can never
            // disagree about which colliding vararg overload gets which real JVM name.
            val varargTargetNames = VarargOverloadDisambiguation.targetNames(objectDef.methods)

            val methodForwarders = objectDef.methods.mapNotNull { def ->
                nullable {
                    // Found 2026-08-29 (feature-showcase example, a batch of many declarations sharing one
                    // module facade -- masked in every prior single-construct acceptance test, see this
                    // function's own class-level note below): a synthesized default-forward or
                    // operator-alias `def` (`def.defaultForward`/`def.operatorAlias` non-null) is NOT an
                    // ordinary same-named passthrough member -- its real host method is a DIFFERENT
                    // name/descriptor (a `$default` bounce, or the unaliased operator name), which
                    // `defaultForwarders`/`operatorAliases` below already builds the correct forwarder for.
                    // Falling through to an ordinary [Forwarder] here targets a same-named host method that
                    // never exists (e.g. a bare `greet(String)` when kotlinc only ever compiles
                    // `greet(String,String)` and `greet$default`), always failing its own verify() check.
                    // Harmless in isolation -- the correct forwarder from defaultForwarders/operatorAliases
                    // still gets emitted right after, since a skipped ordinary attempt never calls the ASM
                    // `method(...)` builder -- but it prints a confusing, wrong "expected ... but that host
                    // declares under ...: []" skip reason for every default/operator-aliased top-level
                    // function or plain-object/companion member, real signal noise in a real build log.
                    // A suspend def (def.isSuspend) is routed into suspendForwarders below instead --
                    // NAMED distinctly (RuntimeBackingKind.SUSPEND_FORWARD) so a suspend-specific mismatch is
                    // diagnosed as such, even though the body-emission shape this block would produce is
                    // otherwise identical (51-03's own measurement).
                    // A synthesized value-class construction entry (def.isValueClassConstructor) is excluded
                    // for the exact same reason -- its real host method is `box-impl` on the ROOT class, a
                    // different name and owner than an ordinary same-named companion forwarder would target,
                    // which would always fail its own verify() check and print confusing skip noise.
                    assume(
                        def.defaultForward == null && def.operatorAlias == null && !def.isSuspend &&
                            !def.isValueClassConstructor,
                    )
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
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
                    // Kotlin context parameters erase to ORDINARY LEADING JVM method parameters -- measured by
                    // javap against real kotlinc 2.4.0 output: `context(l: Logger) fun greet(name: String)`
                    // compiles to `greet(Logger, String)`, i.e. Context, then ExtensionReceiver, then Regular.
                    // That is exactly the order Scala3TreePickler.defDef() writes the clauses in, so the
                    // forwarder descriptor built here lines up with the real host method with no other change.
                    // If it ever did not, the forwarder would be emitted with a descriptor that does not exist
                    // on the host class -- a NoSuchMethodError at the first real call, which is precisely what
                    // ContextParameterAcceptanceTest executes to rule out.
                    // kotlinc erases a BOUNDED method type parameter to its first bound, not to Object. Without
                    // this map the forwarder's descriptor cannot match the real host method and
                    // RuntimeBackingSpec skips it (the measured skip: "kettle/sample/MaxOf$.maxOf expected
                    // kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but
                    // that host declares under 'maxOf':
                    // [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]").
                    // FIRST bound only -- the multi-bound self-referencing erasedGlb divergence stays
                    // refused by KotlinToScala3Mapper's narrowed FBOUNDED_METHOD_TYPE_PARAMETER guard.
                    // VarargOverloadDisambiguation.descriptorsOf computes typeParamBounds itself.
                    val descriptors = assumeNotNull(
                        runCatching { VarargOverloadDisambiguation.descriptorsOf(def) }.getOrAbort(),
                    )
                    Forwarder(
                        name = varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name,
                        descriptor = descriptors.facade,
                        hostDescriptor = descriptors.host,
                        varargElementInternalName = descriptors.varargElementInternalName,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                        // An @JvmName-renamed declaration's real compiled method name diverges
                        // from its Kotlin source name (http4k's `@JvmName("create") operator fun invoke`) --
                        // target the real name, falling back to `def.name` for every non-diverging member.
                        hostName = def.jvmMethodName ?: def.name,
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                        // A value-class-erased `fun` forwards to kotlinc's name-mangled method.
                        hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
                    )
                }
            }
            // One Forwarder per suspend member -- the SAME Forwarder-building shape as methodForwarders
            // above (a suspend function's real ABI diverges from an ordinary one only by one extra trailing
            // reference parameter and an Object return, both already carried in def's own descriptor via
            // VarargOverloadDisambiguation.descriptorsOf's suspend-aware branch, 51-01) -- kept as a SEPARATE
            // list so RuntimeBackingKind.SUSPEND_FORWARD's own verify step can diagnose a suspend-specific
            // mismatch distinctly, per SC2 ("fails loud, a located skip").
            val suspendForwarders = objectDef.methods.mapNotNull { def ->
                nullable {
                    assume(def.isSuspend)
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
                    val descriptors = assumeNotNull(
                        runCatching { VarargOverloadDisambiguation.descriptorsOf(def) }.getOrAbort(),
                    )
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
                    val hostDescriptor =
                        DirectBoxBridgeRuntimeBacking.substituteObjectAt(descriptors.host, bridgedParamIndices)
                    Forwarder(
                        name = varargTargetNames[VarargOverloadDisambiguation.keyOf(def)] ?: def.name,
                        descriptor = descriptors.facade,
                        hostDescriptor = hostDescriptor,
                        varargElementInternalName = descriptors.varargElementInternalName,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                        hostName = def.jvmMethodName ?: def.name,
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                        hostNameResolution = if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
                        directBridgeReturn = def.directBridgeReturn,
                        directBridgeParamIndices = bridgedParamIndices,
                    )
                }
            }
            // A top-level/module/companion `val` property (objectDef.values) had NO forwarder
            // at all before this -- only methods were ever walked. Its real JVM host method is Kotlin's own
            // `get<Name>` getter, never the bare property name TASTY calls it by -- forwarding under the
            // bare name is exactly what produced a real, reproduced NoSuchMethodError.
            val valueForwarders = objectDef.values.mapNotNull { value ->
                nullable {
                    // A getter-less, @JvmField-hoisted value has no Kotlin getter to forward
                    // to at all -- it is routed to fieldForwarders below instead.
                    assume(value.jvmGetterName != null || value.jvmFieldName == null)
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
                    val descriptor = runCatching {
                        JvmDescriptors.methodDescriptor(emptyList(), value.type)
                    }.getOrAbort()

                    Forwarder(
                        name = value.name,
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
            }
            // A module/object/companion's own MUTABLE value gets a setter forwarder too -- mirrors
            // valueForwarders' own getter shape immediately above, dispatching to the real compiled
            // set<Name> instance method (javap-confirmed on kotlin-logging-jvm's own
            // KotlinLoggingConfiguration: setLoggerFactory/setLogStartupMessage), never a direct field
            // write (a Kotlin object's own var compiles a PRIVATE static field plus a real PUBLIC INSTANCE
            // setter method -- the field itself may not even be stably visible/named across kotlinc
            // versions).
            val setterForwarders = objectDef.values.mapNotNull { value ->
                nullable {
                    assume(value.isMutable)
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
                    val descriptor = runCatching {
                        JvmDescriptors.methodDescriptor(listOf(value.type), Scala3TypeRef.UNIT)
                    }.getOrAbort()
                    Forwarder(
                        // The facade's own exposed name must be the REAL JVM-legal, NameTransformer-encoded
                        // name (`mutable_$eq`), not the bare TASTY-visible `mutable_=` -- real scalac's own
                        // compiled call site for an assignment invokes the ENCODED name (measured via the
                        // same mechanism scalaJvmOperatorName's own KDoc documents for an operator alias;
                        // mutableSetterDefDef's own TASTY DEFDEF name stays unencoded, matching dotc).
                        name = scalaJvmOperatorName("${value.name}_="),
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = value.jvmOwnerIsStatic,
                        hostName = kotlinSetterName(value.name),
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                    )
                }
            }
            // A getter-less, @JvmField-hoisted companion val (KmProperty.getterSignature == null,
            // KmProperty.fieldSignature set -- http4k's real Status.OK shape) has no Kotlin getter at all;
            // its real backing is a static FIELD read instead. Inside a companion object that field is
            // hoisted onto the immediate OUTER class (companionOuterInternalName); a plain top-level object
            // has no hoisting, so the field sits on the object class itself (host) -- the documented,
            // stable Kotlin @JvmField JVM-ABI convention.
            val fieldForwarders = objectDef.values.mapNotNull { value ->
                nullable {
                    assume(value.jvmGetterName == null && value.jvmFieldName != null)
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
                    val descriptor = runCatching { JvmDescriptors.methodDescriptor(emptyList(), value.type) }
                        .getOrAbort()
                    FieldForwarder(
                        name = value.name,
                        descriptor = descriptor,
                        fieldOwnerInternalName = companionOuterInternalName ?: host,
                        fieldName = requireNotNull(value.jvmFieldName),
                    )
                }
            }
            // One DefaultForwarder per trailing-default-suffix overload
            // among objectDef.methods (a top-level function, a plain object's own method, or a case/enum
            // class's own companion method) -- see buildDefaultForwarder's own KDoc for the receiver-shape
            // decision (NONE/GETSTATIC_INSTANCE/GETSTATIC_COMPANION_FIELD).
            val defaultForwarders = objectDef.methods.mapNotNull { def ->
                nullable {
                    assumeNotNull(def.defaultForward)
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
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
            val operatorAliases = objectDef.methods.mapNotNull { def ->
                nullable {
                    assume(def.operatorAlias != null && def.receiverParam == null)
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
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
            }
            // One DirectBoxBridge per top-level/object/companion function carrying any of the three marker
            // fields (Scala3DefDef.directBridgeReturn/directBridgeParamIndices/directBridgeReceiver) -- a
            // direct, non-nullable kotlin.Result<T> position real kotlinc never boxes itself. Excludes every
            // SYNTHESIZED sibling (default-forward/operator-alias/suspend/value-class-construction) the same
            // way methodForwarders' own primary-shaped filter does above -- those siblings call through to a
            // DIFFERENT real host shape ($default bounce, unaliased operator method, ...), which this
            // bridge's own bare-Object-descriptor assumption does not hold for. Same receiver-shape decision
            // as operatorAliases immediately above.
            val directBoxBridges = objectDef.methods.mapNotNull { def ->
                nullable {
                    assume(
                        def.defaultForward == null && def.operatorAlias == null && !def.isSuspend &&
                            !def.isValueClassConstructor,
                    )
                    assume(
                        def.directBridgeReturn || def.directBridgeParamIndices.isNotEmpty() || def.directBridgeReceiver,
                    )
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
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
            }
            // The extension-operator gap: an EXTENSION operator's alias
            // (`def.operatorAlias != null && def.receiverParam != null`) reuses the ORDINARY [Forwarder]
            // shape, not [OperatorAlias] -- its real host method is a STATIC method whose receiver is an
            // ordinary leading parameter, structurally IDENTICAL to the primary, dot-syntax `Forwarder` this
            // SAME function already gets from `methodForwarders` above (which `methodForwarders`'s own
            // `def.operatorAlias != null` filter deliberately excludes THIS alias `def` from, so there is no
            // double-forwarder). `hostName` carries the REAL, unaliased Kotlin method name (`plus`), `name`
            // carries the NameTransformer-encoded JVM-legal alias name (`$plus`) -- the exact split
            // [Forwarder.hostName] was already built for (originally property getters). Zero new
            // `DefaultReceiverSource` variant, zero [OperatorAliasRuntimeBacking]/[ModuleFacadeRuntimeBacking]
            // change needed: [ModuleFacadeRuntimeBacking.apply]'s existing `Forwarder`-processing loop
            // already verifies-against-real-bytes and emits this exact INVOKESTATIC-with-full-descriptor
            // shape.
            val extensionOperatorAliasForwarders = objectDef.methods.mapNotNull { def ->
                nullable {
                    val realName = def.operatorAlias.nn()
                    assumeNotNull(def.receiverParam)
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    assume(host.isNotEmpty())
                    val descriptors = assumeNotNull(
                        runCatching { VarargOverloadDisambiguation.descriptorsOf(def) }.getOrAbort(),
                    )
                    Forwarder(
                        name = scalaJvmOperatorName(def.name),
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
            }
            val collisionsResolved = resolveVarargDescriptorCollisions(
                methodForwarders + valueForwarders + setterForwarders + extensionOperatorAliasForwarders,
                objectDef.jvmFacadeInternalName.ifEmpty { objectDef.simpleName },
            )
            return FacadeForwarders(
                forwarders = collisionsResolved.forwarders,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                fieldForwarders = fieldForwarders,
                varargCollisionDiagnostics = collisionsResolved.varargCollisionDiagnostics,
                suspendForwarders = suspendForwarders,
                directBoxBridges = directBoxBridges,
            )
        }

        /**
         * Builds one [DefaultForwarder] for [def] (a default-argument overload (a trailing run, or one
         * non-trailing drop) -- `def.defaultForward` must be non-null; returns null otherwise, or when a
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
            host: String,
            receiverSource: DefaultReceiverSource,
            companionOuterInternalName: String? = null,
            companionFieldName: String? = null,
        ): DefaultForwarder? {
            val forward = def.defaultForward ?: return null
            // kotlinc erases a bounded type parameter to its bound, so the real `$default` host's
            // slots carry the bound, not Object -- an unbounded one still erases to Object.
            val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
            return runCatchingOrNull {
                val descriptor = JvmDescriptors.methodDescriptor(
                    listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
                    def.returnType,
                    typeParamBounds,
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
                        "L$host;"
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
                    val type = if (forward.mask and (1 shl i) != 0) {
                        forward.droppedParams[droppedIdx++].type
                    } else {
                        def.params[suppliedIdx++].type
                    }
                    JvmDescriptors.descriptorOf(type, typeParamBounds)
                }
                val defaultMethodDescriptor = "($receiverDescriptor$fullParamDescriptors" +
                    "ILjava/lang/Object;)" +
                    JvmDescriptors.descriptorOf(def.returnType, typeParamBounds)
                DefaultForwarder(
                    name = def.name,
                    descriptor = descriptor,
                    hostInternalName = host,
                    defaultMethodDescriptor = defaultMethodDescriptor,
                    receiverSource = receiverSource,
                    mask = forward.mask,
                    droppedParamDescriptors = forward.droppedParams.map {
                        JvmDescriptors.descriptorOf(
                            it.type,
                            typeParamBounds,
                        )
                    },
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldName,
                    // A value-class-mangled `$default` target is left on the Kotlin name, same as today --
                    // that shape is unmeasured against this divergence and stays out of scope here.
                    hostName = if (def.valueClassMangledHost) def.name else def.jvmMethodName ?: def.name,
                )
            }
        }

        /**
         * Builds one [OperatorAlias] for [def] (a synthesized operator-alias forwarder -- `def.operatorAlias`
         * must be non-null; returns null otherwise, or when a type is not descriptor-representable) that
         * lands on [host], the real class declaring [def.operatorAlias]'s plain-named method. [def]'s own
         * `name`/`params`/`returnType` are IDENTICAL to that real method's (see [Scala3DefDef.operatorAlias]'s
         * own KDoc), so unlike [buildDefaultForwarder] this new method's descriptor is the SAME as the real
         * method's -- no receiver descriptor, no mask/marker suffix. Mirrors [facadeForwarders]'s own
         * never-throw contract: a computation failure drops just this one alias.
         */
        private fun buildOperatorAlias(
            def: Scala3DefDef,
            host: String,
            receiverSource: DefaultReceiverSource,
            companionOuterInternalName: String? = null,
            companionFieldName: String? = null,
        ): OperatorAlias? {
            val realName = def.operatorAlias ?: return null
            return runCatchingOrNull {
                val descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType)
                OperatorAlias(
                    name = scalaJvmOperatorName(def.name),
                    descriptor = descriptor,
                    hostInternalName = host,
                    // Target the real @JvmName-compiled method name, falling back to the
                    // Kotlin operator name (realName) for every non-diverging alias.
                    realMethodName = def.jvmMethodName ?: realName,
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldName,
                )
            }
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
         * (measured: 62.1-03's own derived-stdlib-slice proof over the real `kotlin.time.Duration` class).
         */
        private fun buildValueClassMemberBridge(
            def: Scala3DefDef,
            host: String,
            underlyingFieldName: String,
        ): ValueClassMemberBridge? = if (!def.valueClassMemberBridge) {
            null
        } else {
            runCatchingOrNull {
                ValueClassMemberBridge(
                    name = def.name,
                    descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType),
                    hostInternalName = host,
                    hostName = def.name,
                    underlyingFieldName = underlyingFieldName,
                )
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
            host: String,
            underlyingFieldName: String,
        ): ValueClassMemberBridge? = if (!value.valueClassMemberBridge) {
            null
        } else {
            runCatchingOrNull {
                ValueClassMemberBridge(
                    name = value.name,
                    descriptor = JvmDescriptors.methodDescriptor(emptyList(), value.type),
                    hostInternalName = host,
                    hostName = kotlinGetterName(value.name),
                    underlyingFieldName = underlyingFieldName,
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
         * `kotlin.Result[T]` at every bridged position; [hostDescriptor] substitutes `Ljava/lang/Object;` at
         * exactly those same positions, matching kotlinc's own real, measured direct-position ABI. Omits
         * `typeParamBounds` exactly like the pre-existing return/param computation did -- a bounded method
         * type parameter at a bridged position is a recorded, pre-existing residual, not fixed here. Mirrors
         * [facadeForwarders]'s own never-throw contract: a computation failure drops just this one bridge.
         */
        private fun buildDirectBoxBridge(
            def: Scala3DefDef,
            host: String,
            receiverSource: DefaultReceiverSource,
            companionOuterInternalName: String? = null,
            companionFieldName: String? = null,
        ): DirectBoxBridge? {
            if (!def.directBridgeReturn && def.directBridgeParamIndices.isEmpty() &&
                !def.directBridgeReceiver
            ) {
                return null
            }
            return runCatchingOrNull {
                val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
                val all = leading + def.params.map { it.type } + listOfNotNull(def.trailingUsingParam?.type)
                val bridged = (if (def.directBridgeReceiver) setOf(def.contextParams.size) else emptySet()) +
                    def.directBridgeParamIndices.map { it + leading.size }
                val descriptor = JvmDescriptors.methodDescriptor(all, def.returnType)
                val hostParamDescriptors = all.mapIndexed { index, type ->
                    if (index in bridged) "Ljava/lang/Object;" else JvmDescriptors.descriptorOf(type)
                }
                val hostReturnDescriptor = if (def.directBridgeReturn) {
                    "Ljava/lang/Object;"
                } else {
                    JvmDescriptors.descriptorOf(def.returnType)
                }
                val hostDescriptor = "(${hostParamDescriptors.joinToString("")})$hostReturnDescriptor"
                DirectBoxBridge(
                    name = def.name,
                    descriptor = descriptor,
                    hostInternalName = host,
                    hostName = def.jvmMethodName ?: def.name,
                    hostDescriptor = hostDescriptor,
                    returnBridged = def.directBridgeReturn,
                    paramBridgedIndices = bridged,
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldName,
                )
            }
        }

        /**
         * Builds one [Forwarder] for [def] (a class/interface-body suspend member, `def.isSuspend`) that
         * verifies straight against [host], its own real root class -- no receiver indirection, no mask:
         * unlike [buildDefaultForwarder]/[buildOperatorAlias] this never lands a NEW method anywhere, it only
         * checks kotlinc's real compiled descriptor (see [SuspendRuntimeBacking]). Returns null when [def]'s
         * descriptor is not computable, mirroring every other builder in this file's never-throw contract.
         */
        private fun classMemberSuspendForwarder(def: Scala3DefDef, host: String): Forwarder? = nullable {
            val descriptors = runCatchingOrNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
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
         * `def.name == CONSTRUCTOR_NAME` and `def.defaultForward` must be non-null; returns null otherwise,
         * or when a type is not descriptor-representable). The full ORIGINAL constructor parameter list is
         * read straight from [classDef.ctorParams][Scala3ClassDef.ctorParams] -- already in original
         * declaration order, so no mask-driven reconstruction from `def.params + def.defaultForward.droppedParams`
         * is needed and cannot drift. Mirrors [buildDefaultForwarder]/[buildOperatorAlias]'s own never-throw
         * contract: a computation failure drops just this one forwarder.
         */
        private fun buildCtorDefaultForwarder(def: Scala3DefDef, classDef: Scala3ClassDef): CtorDefaultForwarder? =
            nullable {
                val forward = def.defaultForward.nn()
                return runCatchingOrNull {
                    val descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, Scala3TypeRef.UNIT)
                    val fullParamDescriptors = classDef.ctorParams.joinToString(
                        "",
                    ) { JvmDescriptors.descriptorOf(it.type) }
                    val defaultCtorDescriptor = "($fullParamDescriptors" + "I$DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)V"
                    CtorDefaultForwarder(
                        descriptor = descriptor,
                        defaultCtorDescriptor = defaultCtorDescriptor,
                        mask = forward.mask,
                        droppedParamDescriptors = forward.droppedParams.map { JvmDescriptors.descriptorOf(it.type) },
                    )
                }
            }

        /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName]. A
         *  name already shaped like `isValid` (its 3rd char not lowercase) keeps its own name verbatim --
         *  kotlinc never double-prefixes it to `getIsValid`. */
        private fun kotlinGetterName(propertyName: String): String = if (startsWithIsPrefix(propertyName)) {
            propertyName
        } else {
            "get" + propertyName.replaceFirstChar { it.uppercaseChar() }
        }

        private fun startsWithIsPrefix(name: String): Boolean =
            name.startsWith("is") && name.length > 2 && name[2] !in 'a'..'z'

        /** Kotlin's own JavaBean-style setter-method convention for a property named [propertyName]. */
        private fun kotlinSetterName(propertyName: String): String =
            "set" + propertyName.replaceFirstChar { it.uppercaseChar() }

        /**
         * `scala.reflect.NameTransformer`'s own per-character encoding of a JVM-illegal-for-tooling
         * symbolic identifier character into its `$word` form — the STANDARD table real dotc's own JVM
         * backend applies to EVERY reference to a symbolic-named method, at BOTH the definition site (were
         * dotc itself compiling one) and every CALL site, regardless of where that method is really defined.
         * Ground-truth measured: a real scalac 3.x consumer compiling `a + b` against
         * this alias's OWN TASTY name (`Scala3DefDef.name`, e.g. literally `"+"`, pickled UNENCODED --
         * `Scala3TreePickler` needs no change) emits `INVOKEVIRTUAL Vec.$plus(...)`, not `INVOKEVIRTUAL
         * Vec.+(...)` -- so the REAL JVM method Kettle patches onto the host class must be named `$plus`,
         * never the bare TASTY name, or the consumer's own compiled call site finds no such method
         * (`NoSuchMethodError`, reproduced before this table existed). `unary_-`-style mixed identifiers
         * encode PER-CHARACTER, leaving an alphanumeric/underscore prefix like `unary_` untouched --
         * `unary_-` -> `unary_$minus` -- exactly what this function does by mapping one [Char] at a time.
         */
        private val OPERATOR_CHAR_ENCODINGS: Map<Char, String> = mapOf(
            '~' to $$"$tilde",
            '=' to $$"$eq",
            '<' to $$"$less",
            '>' to $$"$greater",
            '!' to $$"$bang",
            '#' to $$"$hash",
            '%' to $$"$percent",
            '^' to $$"$up",
            '&' to $$"$amp",
            '|' to $$"$bar",
            '+' to $$"$plus",
            '-' to $$"$minus",
            ':' to $$"$colon",
            '\\' to $$"$bslash",
            '/' to $$"$div",
            '*' to $$"$times",
            '?' to $$"$qmark",
            '@' to $$"$at",
        )

        /** Encodes [name] (a TASTY-visible Scala method name, e.g. `+` or `unary_-`) into the real JVM-legal
         *  method name real scalac itself would emit/expect for it -- see [OPERATOR_CHAR_ENCODINGS]'s own KDoc. */
        private fun scalaJvmOperatorName(name: String): String = name
            .map { ch ->
                OPERATOR_CHAR_ENCODINGS[ch] ?: ch.toString()
            }.joinToString("")

        /** Renders one [Forwarder] line under [directive] (`"forwarder"` or `"suspendforwarder"`) --
         *  shared by [spec.forwarders] and [spec.suspendForwarders], which carry the identical [Forwarder]
         *  shape and only ever differ by which directive names them in the sidecar. */

        /** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
        fun render(spec: RuntimeBackingSpec): String {
            val lines = mutableListOf<String>()
            lines += FORMAT_HEADER
            lines += "kind " + when (spec.kind) {
                RuntimeBackingKind.CASE_CLASS -> KIND_CASE
                RuntimeBackingKind.ENUM -> KIND_ENUM
                RuntimeBackingKind.MODULE_FACADE -> KIND_FACADE
                RuntimeBackingKind.PLAIN_ACCESSORS -> KIND_PLAIN
                RuntimeBackingKind.DEFAULT_FORWARD -> KIND_DEFAULT_FORWARD
                RuntimeBackingKind.OPERATOR_ALIAS -> KIND_OPERATOR_ALIAS
                RuntimeBackingKind.CTOR_DEFAULT_FORWARD -> KIND_CTOR_DEFAULT_FORWARD
                RuntimeBackingKind.SUSPEND_FORWARD -> KIND_SUSPEND_FORWARD
                RuntimeBackingKind.VALUE_CLASS -> KIND_VALUE_CLASS
                RuntimeBackingKind.DIRECT_BOX_BRIDGE -> KIND_DIRECT_BOX_BRIDGE
                RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE -> KIND_VALUE_CLASS_MEMBER_BRIDGE
                RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE -> KIND_VALUE_CLASS_ERASURE_BRIDGE
            }
            lines += "root ${spec.rootInternalName}"
            lines += "module ${spec.moduleInternalName}"
            lines += "simple ${spec.simpleName}"
            // Content lines are printed whenever non-empty, independent of `kind` -- CASE_CLASS has
            // its own `forwarders` too, so gating strictly by kind would silently drop them from the
            // sidecar.
            for ((name, descriptor, isMutable) in spec.accessors) {
                lines += "accessor $name $descriptor${if (isMutable) " mutable" else ""}"
            }
            for (entry in spec.entryNames) {
                lines += "entry $entry"
            }
            spec.parentInternalName?.let { lines += "parent $it" }
            for (iface in spec.interfaceInternalNames) {
                lines += "interface $iface"
            }
            for (forwarder in spec.forwarders) {
                lines += forwarderLine("forwarder", forwarder)
            }
            // One line per suspend forwarder -- IDENTICAL 5-or-8-part (+vararg/mangled) shape to an ordinary
            // `forwarder` line, under a distinct `suspendforwarder` directive so a suspend-specific forwarder
            // round-trips through the sidecar as such (see RuntimeBackingKind.SUSPEND_FORWARD's own KDoc).
            for (forwarder in spec.suspendForwarders) {
                lines += forwarderLine("suspendforwarder", forwarder)
            }
            // One line per vararg descriptor collision [resolveVarargDescriptorCollisions] reported.
            for (diagnostic in spec.varargCollisionDiagnostics) {
                lines += "collision $diagnostic"
            }
            // One line per getter-less, @JvmField-hoisted companion val -- no companion/mangled
            // suffix needed, since fieldOwnerInternalName already carries the resolved outer-vs-host rule.
            for ((name, descriptor, fieldOwnerInternalName, fieldName) in spec.fieldForwarders) {
                lines += "fieldforwarder $name $descriptor $fieldOwnerInternalName $fieldName"
            }
            // One line per trailing-default-suffix overload (default-value half). Descriptors
            // never contain a space, and droppedParamDescriptors is comma-joined (a JVM descriptor never
            // contains a comma either), so this splits by space exactly like `forwarder` does.
            for ((name, descriptor, hostInternalName, defaultMethodDescriptor, receiverSource, mask, droppedParamDescriptors, companionOuterInternalName, companionFieldName, hostName) in spec.defaultForwarders) {
                val receiverText = when (receiverSource) {
                    DefaultReceiverSource.NONE -> RECEIVER_NONE
                    DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
                    DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
                    DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
                    DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
                }
                val companionSuffix =
                    if (companionOuterInternalName != null && companionFieldName != null) {
                        " ${SidecarSuffixTag.COMPANION.token} $companionOuterInternalName $companionFieldName"
                    } else {
                        ""
                    }
                // Omitted whenever hostName == name (every pre-existing forwarder, and still every forwarder
                // with no real-host divergence): keeps the line 7/10-part shape byte-identical to before.
                val hostSuffix =
                    if (hostName !=
                        name
                    ) {
                        " ${SidecarSuffixTag.HOST.token} $hostName"
                    } else {
                        ""
                    }
                lines += "defaultforward $name $descriptor $hostInternalName " +
                    "$defaultMethodDescriptor $mask $receiverText " +
                    droppedParamDescriptors.joinToString(",") + companionSuffix + hostSuffix
            }
            // One line per synthesized partial-`copy` overload, carrying the
            // supplied ctor-parameter indices comma-joined. The literal `-` is the empty-list sentinel: an
            // empty token would collapse under space-splitting, and the zero-argument `p.copy()` overload
            // legitimately supplies no indices.
            for ((suppliedIndices) in spec.copyOverloads) {
                lines += "copyoverload " + (if (suppliedIndices.isEmpty()) "-" else suppliedIndices.joinToString(","))
            }
            // One line per operator-alias forwarder. Same 5-or-8-part shape as `forwarder`
            // (no mask/droppedParamDescriptors field, unlike `defaultforward` -- every parameter is always
            // supplied).
            for ((name, descriptor, hostInternalName, realMethodName, receiverSource, companionOuterInternalName, companionFieldName) in spec.operatorAliases) {
                val receiverText = when (receiverSource) {
                    DefaultReceiverSource.NONE -> RECEIVER_NONE
                    DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
                    DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
                    DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
                    DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
                }
                val companionSuffix = if (companionOuterInternalName != null && companionFieldName != null) {
                    " ${SidecarSuffixTag.COMPANION.token} $companionOuterInternalName $companionFieldName"
                } else {
                    ""
                }
                lines += "operatoralias $name $descriptor $hostInternalName $realMethodName " +
                    receiverText + companionSuffix
            }
            // One line per direct-position kotlin.Result box/unbox bridge. paramBridgedIndices is
            // comma-joined (ascending) with `-` as the empty-set sentinel, same convention as
            // `copyoverload`/`defaultforward`; returnBridged is a bare `0`/`1` flag.
            for ((name, descriptor, hostInternalName, hostName, hostDescriptor, returnBridged, paramBridgedIndices, receiverSource, companionOuterInternalName, companionFieldName) in spec.directBoxBridges) {
                val receiverText = when (receiverSource) {
                    DefaultReceiverSource.NONE -> RECEIVER_NONE
                    DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
                    DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
                    DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
                    DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
                }
                val companionSuffix =
                    if (companionOuterInternalName != null && companionFieldName != null) {
                        " companion $companionOuterInternalName $companionFieldName"
                    } else {
                        ""
                    }
                val paramIndicesText = if (paramBridgedIndices.isEmpty()) {
                    "-"
                } else {
                    paramBridgedIndices.sorted().joinToString(",")
                }
                lines += "directboxbridge $name $descriptor $hostInternalName " +
                    "$hostName $hostDescriptor ${if (returnBridged) 1 else 0} " +
                    "$paramIndicesText $receiverText" + companionSuffix
            }
            // One line per reduced-arity constructor overload. Descriptors never
            // contain a space; droppedParamDescriptors is comma-joined (a JVM descriptor never contains a
            // comma either) with `-` as the empty-list sentinel, same convention as `copyoverload`/
            // `defaultforward`.
            for ((descriptor, defaultCtorDescriptor, mask, droppedParamDescriptors) in spec.ctorDefaultForwarders) {
                lines += "ctordefaultforward $descriptor $defaultCtorDescriptor $mask " +
                    (
                        if (droppedParamDescriptors.isEmpty()) {
                            "-"
                        } else {
                            droppedParamDescriptors.joinToString(",")
                        }
                    )
            }
            // One line per value-class member bridge. Descriptors never contain a space.
            for ((name, descriptor, hostInternalName, hostName, underlyingFieldName) in spec.valueClassMemberBridges) {
                lines += "valueclassmemberbridge $name $descriptor $hostInternalName " +
                    "$hostName $underlyingFieldName"
            }
            // One line per value-class erasure forwarder (an ORDINARY class's own member, never a value
            // class's own -- see valueclassmemberbridge above). Descriptors never contain a space.
            for ((name, descriptor, hostInternalName, hostName) in spec.valueClassErasureForwarders) {
                lines += "valueclasserasureforwarder $name $descriptor " +
                    "$hostInternalName $hostName"
            }
            // The erased-constructor access-widening descriptor, when this class's own primary constructor
            // erased a value-class parameter. Never contains a space.
            spec.erasedCtorDescriptor?.let { lines += "erasedctor $it" }
            return lines.joinToString("\n", postfix = "\n")
        }

        /** Parses [text] back into a [RuntimeBackingSpec]. Inverse of [render]. */
        fun parse(text: String): RuntimeBackingSpec {
            val lines = text.trimEnd('\n').split("\n")
            require(lines.isNotEmpty() && lines[0] == FORMAT_HEADER) {
                "not a $FORMAT_HEADER sidecar: first line was '${lines.firstOrNull()}'"
            }

            var kind: RuntimeBackingKind? = null
            var root: String? = null
            var module: String? = null
            var simple: String? = null
            val accessors = mutableListOf<Accessor>()
            val entries = mutableListOf<String>()
            val forwarders = mutableListOf<Forwarder>()
            val suspendForwarders = mutableListOf<Forwarder>()
            val defaultForwarders = mutableListOf<DefaultForwarder>()
            val operatorAliases = mutableListOf<OperatorAlias>()
            val copyOverloads = mutableListOf<CopyOverload>()
            val ctorDefaultForwarders = mutableListOf<CtorDefaultForwarder>()
            val fieldForwarders = mutableListOf<FieldForwarder>()
            val directBoxBridges = mutableListOf<DirectBoxBridge>()
            val valueClassMemberBridges = mutableListOf<ValueClassMemberBridge>()
            val valueClassErasureForwarders = mutableListOf<ValueClassErasureForwarder>()
            val varargCollisionDiagnostics = mutableListOf<String>()
            val interfaceInternalNames = mutableListOf<String>()
            var parent: String? = null
            var erasedCtorDescriptor: String? = null

            for (line in lines.drop(1)) {
                when {
                    line.startsWith("kind ") -> {
                        kind = when (val value = line.removePrefix("kind ")) {
                            KIND_CASE -> RuntimeBackingKind.CASE_CLASS
                            KIND_ENUM -> RuntimeBackingKind.ENUM
                            KIND_FACADE -> RuntimeBackingKind.MODULE_FACADE
                            KIND_PLAIN -> RuntimeBackingKind.PLAIN_ACCESSORS
                            KIND_DEFAULT_FORWARD -> RuntimeBackingKind.DEFAULT_FORWARD
                            KIND_OPERATOR_ALIAS -> RuntimeBackingKind.OPERATOR_ALIAS
                            KIND_CTOR_DEFAULT_FORWARD -> RuntimeBackingKind.CTOR_DEFAULT_FORWARD
                            KIND_SUSPEND_FORWARD -> RuntimeBackingKind.SUSPEND_FORWARD
                            KIND_VALUE_CLASS -> RuntimeBackingKind.VALUE_CLASS
                            KIND_DIRECT_BOX_BRIDGE -> RuntimeBackingKind.DIRECT_BOX_BRIDGE
                            KIND_VALUE_CLASS_MEMBER_BRIDGE -> RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE
                            KIND_VALUE_CLASS_ERASURE_BRIDGE -> RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE
                            else -> throw IllegalArgumentException("unknown kind '$value' in line '$line'")
                        }
                    }

                    line.startsWith("root ") -> {
                        root = line.removePrefix("root ")
                    }

                    line.startsWith("module ") -> {
                        module = line.removePrefix("module ")
                    }

                    line.startsWith("simple ") -> {
                        simple = line.removePrefix("simple ")
                    }

                    line.startsWith("accessor ") -> {
                        val parts = line.removePrefix("accessor ").split(" ")
                        require(parts.size == 2 || (parts.size == 3 && parts[2] == "mutable")) {
                            "malformed accessor line '$line'"
                        }
                        accessors += Accessor(parts[0], parts[1], isMutable = parts.size == 3)
                    }

                    line.startsWith("entry ") -> {
                        entries += line.removePrefix("entry ")
                    }

                    line.startsWith("parent ") -> {
                        parent = line.removePrefix("parent ")
                    }

                    line.startsWith("interface ") -> {
                        interfaceInternalNames += line.removePrefix("interface ")
                    }

                    line.startsWith("forwarder ") -> {
                        forwarders += parseForwarder(line, line.removePrefix("forwarder "))
                    }

                    // IDENTICAL 5-or-8-part (+vararg/mangled) shape to "forwarder " -- see
                    // RuntimeBackingSpec.suspendForwarders' own KDoc for why this is a separate list/directive
                    // rather than folded into "forwarder ".
                    line.startsWith("suspendforwarder ") -> {
                        suspendForwarders += parseForwarder(line, line.removePrefix("suspendforwarder "))
                    }

                    line.startsWith("collision ") -> {
                        varargCollisionDiagnostics += line.removePrefix("collision ")
                    }

                    line.startsWith("defaultforward ") -> {
                        val parts = line.removePrefix("defaultforward ").split(" ")
                        // Fixed 7-token prefix: name, descriptor, hostInternalName, defaultMethodDescriptor,
                        // mask, receiver, droppedParamDescriptors. Everything after that is an optional
                        // "companion <outer> <field>" and/or "host <name>" tagged suffix -- see
                        // SidecarSuffixTag -- in any combination, scanned left to right.
                        require(parts.size >= 7) { "malformed defaultforward line '$line'" }
                        val suffixes = parseSidecarSuffixes(parts, from = 7, originalLine = line)
                        val receiverSource = when (parts[5]) {
                            RECEIVER_NONE -> DefaultReceiverSource.NONE

                            RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                            RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                            // RECEIVER_GETSTATIC_INSTANCE shares its literal text with RECEIVER_NONE's
                            // sibling constant HOST_INSTANCE, not with any other defaultforward token,
                            // so this branch is unambiguous within this line's own 7/9/10/12-part shape.
                            RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                            RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                            else -> throw IllegalArgumentException("malformed defaultforward line '$line'")
                        }
                        val droppedParamDescriptors = if (parts[6].isEmpty()) emptyList() else parts[6].split(",")
                        val (companionOuter, companionField) = suffixes[SidecarSuffixTag.COMPANION]
                            ?.let { it[0] to it[1] } ?: (null to null)
                        val name = parts[0]
                        defaultForwarders += DefaultForwarder(
                            name = name,
                            descriptor = parts[1],
                            hostInternalName = parts[2],
                            defaultMethodDescriptor = parts[3],
                            receiverSource = receiverSource,
                            mask = parts[4].toInt(),
                            droppedParamDescriptors = droppedParamDescriptors,
                            companionOuterInternalName = companionOuter,
                            companionFieldName = companionField,
                            hostName = suffixes[SidecarSuffixTag.HOST]?.single() ?: name,
                        )
                    }

                    line.startsWith("copyoverload ") -> {
                        // `-` is the empty-list sentinel (the zero-argument `p.copy()` overload).
                        val value = line.removePrefix("copyoverload ")
                        copyOverloads +=
                            CopyOverload(if (value == "-") emptyList() else value.split(",").map { it.toInt() })
                    }

                    line.startsWith("operatoralias ") -> {
                        val parts = line.removePrefix("operatoralias ").split(" ")
                        // Fixed 5-token prefix: name, descriptor, hostInternalName, realMethodName, receiver.
                        // An optional trailing "companion <outer> <field>" suffix follows -- see SidecarSuffixTag.
                        require(parts.size >= 5) { "malformed operatoralias line '$line'" }
                        val suffixes = parseSidecarSuffixes(parts, from = 5, originalLine = line)
                        val receiverSource = when (parts[4]) {
                            RECEIVER_NONE -> DefaultReceiverSource.NONE

                            RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                            RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                            // Same unambiguous-within-this-line's-own-shape reasoning as `defaultforward`'s
                            // own RECEIVER_GETSTATIC_INSTANCE branch above.
                            RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                            RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                            else -> throw IllegalArgumentException("malformed operatoralias line '$line'")
                        }
                        val (companionOuter, companionField) = suffixes[SidecarSuffixTag.COMPANION]
                            ?.let { it[0] to it[1] } ?: (null to null)
                        operatorAliases += OperatorAlias(
                            name = parts[0],
                            descriptor = parts[1],
                            hostInternalName = parts[2],
                            realMethodName = parts[3],
                            receiverSource = receiverSource,
                            companionOuterInternalName = companionOuter,
                            companionFieldName = companionField,
                        )
                    }

                    line.startsWith("directboxbridge ") -> {
                        val parts = line.removePrefix("directboxbridge ").split(" ")
                        require(parts.size == 8 || parts.size == 11) { "malformed directboxbridge line '$line'" }
                        val receiverSource = when (parts[7]) {
                            RECEIVER_NONE -> DefaultReceiverSource.NONE
                            RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS
                            RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
                            RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE
                            RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM
                            else -> throw IllegalArgumentException("malformed directboxbridge line '$line'")
                        }
                        val (companionOuter, companionField) = if (parts.size == 11) {
                            require(parts[8] == "companion") { "malformed directboxbridge line '$line'" }
                            parts[9] to parts[10]
                        } else {
                            null to null
                        }
                        val paramBridgedIndices = if (parts[6] == "-") {
                            emptySet()
                        } else {
                            parts[6].split(",").map { it.toInt() }.toSet()
                        }
                        directBoxBridges += DirectBoxBridge(
                            name = parts[0],
                            descriptor = parts[1],
                            hostInternalName = parts[2],
                            hostName = parts[3],
                            hostDescriptor = parts[4],
                            returnBridged = parts[5] == "1",
                            paramBridgedIndices = paramBridgedIndices,
                            receiverSource = receiverSource,
                            companionOuterInternalName = companionOuter,
                            companionFieldName = companionField,
                        )
                    }

                    line.startsWith("valueclassmemberbridge ") -> {
                        val parts = line.removePrefix("valueclassmemberbridge ").split(" ")
                        require(parts.size == 5) { "malformed valueclassmemberbridge line '$line'" }
                        valueClassMemberBridges += ValueClassMemberBridge(
                            name = parts[0],
                            descriptor = parts[1],
                            hostInternalName = parts[2],
                            hostName = parts[3],
                            underlyingFieldName = parts[4],
                        )
                    }

                    line.startsWith("valueclasserasureforwarder ") -> {
                        val parts = line.removePrefix("valueclasserasureforwarder ").split(" ")
                        require(parts.size == 4) { "malformed valueclasserasureforwarder line '$line'" }
                        valueClassErasureForwarders += ValueClassErasureForwarder(
                            name = parts[0],
                            descriptor = parts[1],
                            hostInternalName = parts[2],
                            hostName = parts[3],
                        )
                    }

                    line.startsWith("erasedctor ") -> {
                        erasedCtorDescriptor = line.removePrefix("erasedctor ")
                    }

                    line.startsWith("fieldforwarder ") -> {
                        val parts = line.removePrefix("fieldforwarder ").split(" ")
                        require(parts.size == 4) { "malformed fieldforwarder line '$line'" }
                        fieldForwarders += FieldForwarder(
                            name = parts[0],
                            descriptor = parts[1],
                            fieldOwnerInternalName = parts[2],
                            fieldName = parts[3],
                        )
                    }

                    line.startsWith("ctordefaultforward ") -> {
                        val parts = line.removePrefix("ctordefaultforward ").split(" ")
                        require(parts.size == 4) { "malformed ctordefaultforward line '$line'" }
                        val droppedParamDescriptors = if (parts[3] == "-") emptyList() else parts[3].split(",")
                        ctorDefaultForwarders += CtorDefaultForwarder(
                            descriptor = parts[0],
                            defaultCtorDescriptor = parts[1],
                            mask = parts[2].toInt(),
                            droppedParamDescriptors = droppedParamDescriptors,
                        )
                    }

                    else -> {
                        throw IllegalArgumentException("unknown kettle-backing directive in line '$line'")
                    }
                }
            }

            return RuntimeBackingSpec(
                kind = requireNotNull(kind) { "kettle-backing text is missing a 'kind' line" },
                rootInternalName = requireNotNull(root) { "kettle-backing text is missing a 'root' line" },
                moduleInternalName = requireNotNull(module) { "kettle-backing text is missing a 'module' line" },
                simpleName = requireNotNull(simple) { "kettle-backing text is missing a 'simple' line" },
                accessors = accessors,
                entryNames = entries,
                forwarders = forwarders,
                suspendForwarders = suspendForwarders,
                parentInternalName = parent,
                interfaceInternalNames = interfaceInternalNames,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                copyOverloads = copyOverloads,
                ctorDefaultForwarders = ctorDefaultForwarders,
                fieldForwarders = fieldForwarders,
                directBoxBridges = directBoxBridges,
                valueClassMemberBridges = valueClassMemberBridges,
                valueClassErasureForwarders = valueClassErasureForwarders,
                erasedCtorDescriptor = erasedCtorDescriptor,
                varargCollisionDiagnostics = varargCollisionDiagnostics,
            )
        }
    }
}
