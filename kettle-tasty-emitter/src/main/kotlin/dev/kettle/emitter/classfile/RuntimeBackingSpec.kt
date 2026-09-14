package dev.kettle.emitter.classfile

// DEFARG-03, ctor default abi: marker-mask; aux ctor route: methods-list (14-DEFARG-VERDICT.md)

import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.OPERATOR_CHAR_ENCODINGS
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildDefaultForwarder
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.buildOperatorAlias
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.facadeForwarders
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.nestedSpecsFor
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.scalaJvmOperatorName
import dev.kettle.emitter.classfile.RuntimeBackingSpec.Companion.standaloneNestedModuleSpecsFor
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * Which runtime shape a [RuntimeBackingSpec] describes.
 *
 * [RuntimeBackingKind.DEFAULT_FORWARD] (FIDELITY-01, default-value half) is the one kind that patches a
 * REAL, already kotlinc-compiled root class DIRECTLY, rather than a Kettle-authored facade/module class:
 * an ordinary Kotlin class member method with a trailing-default-suffix overload is called straight
 * through TASTY onto its own real root class (no facade indirection at all, unlike a top-level function or
 * a plain `object`'s own methods), so the new reduced-arity overload must be added to that SAME real class.
 * See [DefaultForwarderRuntimeBacking] for the shared body-emission logic, and
 * [ModuleFacadeRuntimeBacking]/[CaseClassRuntimeBacking] for the sibling case (a facade/module/companion
 * class's own [RuntimeBackingSpec.defaultForwarders]) that reuses the identical bytecode shape but targets
 * a DIFFERENT (Kettle-authored) class.
 *
 * [RuntimeBackingKind.OPERATOR_ALIAS] (FIDELITY-02) is [DEFAULT_FORWARD]'s own sibling: an ordinary Kotlin
 * class member operator function (e.g. `operator fun plus(other: Vec): Vec`) is likewise called straight
 * through TASTY onto its own real root class, so its extra Scala-symbolic-named alias method
 * (`RuntimeBackingSpec.operatorAliases`) must land there too — patched DIRECTLY onto the real root class,
 * simpler than [DEFAULT_FORWARD] since every parameter is always supplied (no dummy values, no mask). A
 * plain Kotlin `object`'s (or companion's) own operator member function reaches the FACADE path instead —
 * [RuntimeBackingSpec.operatorAliases] sits on a [MODULE_FACADE]/[CASE_CLASS] spec exactly the way
 * [RuntimeBackingSpec.defaultForwarders] already does — see [OperatorAliasRuntimeBacking] for the shared
 * body-emission logic.
 *
 * [RuntimeBackingKind.CTOR_DEFAULT_FORWARD] (DEFARG-03, Phase 14) is [DEFAULT_FORWARD]'s constructor
 * sibling: a Kotlin class whose PRIMARY constructor carries a defaulted parameter gets one reduced-arity
 * `Scala3DefDef` named [CONSTRUCTOR_NAME] per omittable parameter set (`KotlinToScala3Mapper.mapClassDef`),
 * appended to `Scala3ClassDef.methods` exactly like [DEFAULT_FORWARD]'s own trailing-default-suffix
 * overloads — patched DIRECTLY onto the real, kotlinc-compiled root class, never a facade. Structurally
 * DIFFERENT from [DEFAULT_FORWARD] in exactly one way (`14-DEFARG-VERDICT.md`, `ctor default abi:
 * marker-mask`): kotlinc never compiles a static `<init>$default` (a JVM `<init>` can never be
 * `INVOKESTATIC`d), so the new constructor overload's body `INVOKESPECIAL`s kotlinc's own real,
 * already-compiled marker+mask `<init>` instead — see [CtorDefaultForwarderRuntimeBacking].
 */
enum class RuntimeBackingKind { CASE_CLASS, ENUM, MODULE_FACADE, PLAIN_ACCESSORS, DEFAULT_FORWARD, OPERATOR_ALIAS, CTOR_DEFAULT_FORWARD }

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
     * `this`/`GETSTATIC` (DEFAULTBRIDGE-01). The ONLY case for an EXTENSION function's own receiver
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
 * kotlinc's real `.class` files finally exist to augment. 03-07 established that a class file kotlinc
 * is about to write cannot be patched from the IR hook, so this sidecar is the channel between the two.
 *
 * Descriptors are recorded here from the Scala 3 model, but the eventual writer (04-11/04-12) treats
 * kotlinc's own class file as the source of truth and reports a mismatch rather than emitting bytecode
 * that lies.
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
     * MODULE_FACADE only (08-08): the JVM internal name of the real class this Kotlin `object` extends,
     * when it is not the trivial `java.lang.Object` default — e.g. `arrow/core/Option` for
     * `object None : Option<Nothing>()`. Null for every plain object/`$package` facade (the pre-08-08
     * shape, unchanged). See [ModuleFacadeRuntimeBacking] for how this is turned into a safe JVM
     * `extends`/`super()` pair, degrading to plain `Object` when no accessible parent constructor can be
     * confirmed on the real `.class` file.
     */
    val parentInternalName: String? = null,
    /**
     * One entry per trailing-default-suffix overload (FIDELITY-01, default-value half) whose new method
     * lands on THIS spec's own target class: [moduleInternalName] for MODULE_FACADE/CASE_CLASS/ENUM (a
     * Kettle-authored facade — same target [forwarders] already uses), or [rootInternalName] for
     * DEFAULT_FORWARD (a real, kotlinc-compiled root class, patched directly). See
     * [DefaultForwarderRuntimeBacking] for the shared body it turns each entry into.
     */
    val defaultForwarders: List<DefaultForwarder> = emptyList(),
    /**
     * One entry per operator-alias forwarder (FIDELITY-02) whose new method lands on THIS spec's own
     * target class: [moduleInternalName] for MODULE_FACADE/CASE_CLASS (a Kettle-authored facade/companion
     * — same target [forwarders]/[defaultForwarders] already use), or [rootInternalName] for OPERATOR_ALIAS
     * (a real, kotlinc-compiled root class, patched directly). See [OperatorAliasRuntimeBacking] for the
     * shared body it turns each entry into.
     */
    val operatorAliases: List<OperatorAlias> = emptyList(),
    /**
     * One entry per synthesized partial-`copy` overload (DEFARG-01, Phase 14) whose new `copy` method
     * lands on THIS spec's own [rootInternalName] (kotlinc's real, already-compiled data-class root,
     * patched directly alongside the unchanged full-arity `copy`). See [CopyOverload] and
     * [dev.kettle.emitter.classfile.CaseClassRuntimeBacking] for the `ALOAD 0; GETFIELD`-sourced body.
     */
    val copyOverloads: List<CopyOverload> = emptyList(),
    /**
     * One entry per synthesized reduced-arity constructor overload (DEFARG-03, Phase 14) whose new `<init>`
     * lands on THIS spec's own [rootInternalName] (kotlinc's real, already-compiled root class, patched
     * directly). See [CtorDefaultForwarder] and
     * [dev.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking] for the `INVOKESPECIAL`-into-
     * kotlinc's-own-marker+mask-`<init>` body.
     */
    val ctorDefaultForwarders: List<CtorDefaultForwarder> = emptyList(),
    /**
     * One entry per getter-less, `@JvmField`-hoisted companion `val` (COMPANION-01) whose new module-class
     * accessor lands on THIS spec's own [moduleInternalName] -- same target [forwarders] already uses. See
     * [CompanionFieldRuntimeBacking] for the `GETSTATIC`-bodied backing it turns each entry into.
     */
    val fieldForwarders: List<FieldForwarder> = emptyList(),
) {
    /**
     * One synthesized partial-`copy` overload's runtime backing (DEFARG-01): a NEW instance method named
     * `copy` whose [suppliedIndices] arguments come from local slots and whose every OTHER constructor
     * parameter is read from the receiver's own field via `ALOAD 0; GETFIELD`. Indices point into
     * [RuntimeBackingSpec.accessors], which is in constructor-parameter order.
     */
    data class CopyOverload(val suppliedIndices: List<Int>)

    /**
     * One reduced-arity constructor overload's runtime backing (DEFARG-03): a NEW `<init>` on the real,
     * kotlinc-compiled root class whose body loads `this`, interleaves the supplied arguments and a dummy
     * per dropped parameter at their ORIGINAL positions, pushes [mask] and a null
     * `DefaultConstructorMarker`, and `INVOKESPECIAL`s kotlinc's own marker+mask `<init>` on the same
     * class. Nothing about this shape appears in Kettle's emitted TASTY — the TASTY declares an ordinary
     * reduced-arity Scala constructor (`.planning/ROADMAP.md` Phase 14 success criterion 4).
     */
    data class CtorDefaultForwarder(
        /** This new `<init>`'s OWN descriptor: the supplied parameters only, returning V. */
        val descriptor: String,
        /** The real marker+mask `<init>` descriptor kotlinc compiled, measured in 14-01. */
        val defaultCtorDescriptor: String,
        /** Bitmask over ALL original constructor value parameters, 0-indexed. */
        val mask: Int,
        /** JVM descriptor of each DROPPED parameter, in ORIGINAL declaration order. */
        val droppedParamDescriptors: List<String>,
    )

    /** One case-class/plain-class accessor: its name and its JVM descriptor. [isMutable] (row 26,
     *  `.planning/FEATURE-PARITY.md`) is read only by [RuntimeBackingKind.PLAIN_ACCESSORS] backing (a
     *  case-class accessor is a constructor `val`, never a class-body `var` — always false there) — when
     *  true, [dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking] also backs the `<name>_=` setter
     *  [Scala3TreePickler]'s `mutableSetterDefDef` pickled alongside the getter. */
    data class Accessor(
        val name: String,
        val descriptor: String,
        val isMutable: Boolean = false,
    )

    /**
     * One trailing-default-suffix overload's runtime backing (FIDELITY-01, default-value half): a NEW,
     * reduced-arity, INSTANCE method whose body reconstructs the real `$default` argument list by walking
     * the ORIGINAL value-parameter positions — pushing a dummy from [droppedParamDescriptors] at each
     * position [mask] marks dropped (not necessarily a trailing suffix since DEFARG-02) and loading the next
     * supplied local slot otherwise — pushes [mask], pushes a `null` marker, and `INVOKESTATIC`s kotlinc's
     * own real `<name>$default` on [hostInternalName]
     * — see [DefaultForwarderRuntimeBacking.emitBody]. Every one of these new methods is an INSTANCE
     * method (never `static`), whether it lands on a Kettle-authored facade/module/companion class (whose
     * own singleton is this method's `this`) or directly on a real root class (whose own instance is this
     * method's `this`) — [receiverSource] says how the SEPARATE, real `$default` receiver argument (if the
     * ORIGINAL Kotlin function is an instance member) is obtained, never what this new method's own kind is.
     */
    data class DefaultForwarder(
        /** The Scala-visible name of BOTH this new method and the real function it forwards to (they always match — unlike [Forwarder.hostName], no getter-style renaming ever applies to a `fun`). */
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
         *  trailing suffix since DEFARG-02) — [mask] says which original positions they occupy, and
         *  [DefaultForwarderRuntimeBacking.emitBody] interleaves them accordingly. A correctly-shaped dummy
         *  (0/0L/0.0f/0.0d/`aconst_null`) is pushed for each. */
        val droppedParamDescriptors: List<String>,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionOuterInternalName]. */
        val companionOuterInternalName: String? = null,
        /** [DefaultReceiverSource.GETSTATIC_COMPANION_FIELD] only — mirrors [Forwarder.companionFieldName]. */
        val companionFieldName: String? = null,
    )

    /**
     * One operator-alias forwarder's runtime backing (FIDELITY-02): a NEW, INSTANCE method with the SAME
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

    /** One module-class method that forwards into kotlinc's own real bytecode (08-05). */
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
         * Kotlin's own `get<Name>` getter-method convention name instead (FIDELITY-10 in
         * `.planning/REQUIREMENTS.md`): a Scala 3 `val` member's TASTY-visible name (called with no `get`
         * prefix, e.g. `defaultOrigin`) never matches the JavaBean-style getter kotlinc actually compiles a
         * Kotlin property to (`getDefaultOrigin`) — forwarding under the WRONG name is exactly what produced
         * a real, reproduced `NoSuchMethodError` before this field existed.
         */
        val hostName: String = name,
        /**
         * Non-null ONLY when [hostInternalName] is a COMPANION object's class (FIDELITY-09). A companion's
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
         * VALCLASS-01 (Phase 17): [EXACT][HostNameResolution.EXACT] for a plain `fun` / a FIDELITY-10
         * getter — the real host method is named exactly [hostName].
         * [KOTLIN_VALUE_CLASS_MANGLED][HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED] means the real host
         * method carries kotlinc's undocumented `-<hash>` value-class name-mangle, so
         * [ModuleFacadeRuntimeBacking] must resolve it by scanning the compiled host `.class` for the single
         * method whose name `startsWith("$name-")` and whose descriptor is exactly [descriptor] (already the
         * erased `(D)D`-style descriptor, because `Scala3TypeMapping` erased the value class before
         * [JvmDescriptors] ran).
         */
        val hostNameResolution: HostNameResolution = HostNameResolution.EXACT,
    )

    /** See [Forwarder.hostNameResolution]. */
    enum class HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }

    /**
     * One module-class accessor whose real backing is a `@JvmField`-hoisted STATIC FIELD on the
     * companion's OUTER class, never a getter method on the companion itself (COMPANION-01): http4k's real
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
        const val FORMAT_HEADER: String = "kettle-backing 1"

        private const val KIND_CASE = "case"
        private const val KIND_ENUM = "enum"
        private const val KIND_PLAIN = "plain"
        private const val KIND_FACADE = "facade"
        private const val KIND_DEFAULT_FORWARD = "default_forward"
        private const val KIND_OPERATOR_ALIAS = "operator_alias"
        private const val KIND_CTOR_DEFAULT_FORWARD = "ctor_default_forward"

        /** kotlinc's real marker FQN for a defaulted-constructor synthetic overload (measured, 14-01). */
        private const val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = "Lkotlin/jvm/internal/DefaultConstructorMarker;"
        private const val HOST_STATIC = "static"
        private const val HOST_INSTANCE = "instance"

        /** VALCLASS-01: the optional trailing `forwarder` sidecar token — see [Forwarder.hostNameResolution]. */
        private const val FORWARDER_MANGLED = "mangled"
        private const val RECEIVER_NONE = "none"
        private const val RECEIVER_ALOAD_THIS = "this"
        private const val RECEIVER_GETSTATIC_INSTANCE = "instance"
        private const val RECEIVER_GETSTATIC_COMPANION_FIELD = "companion"
        private const val RECEIVER_LOAD_LEADING_PARAM = "leading_param"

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

            val ownSpec =
                when {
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
                            defaultForwarders = facade.defaultForwarders,
                            operatorAliases = facade.operatorAliases,
                            fieldForwarders = facade.fieldForwarders,
                            parentInternalName =
                                obj.classParent
                                    .takeIf { it != Scala3TypeRef.OBJECT }
                                    ?.let { JvmDescriptors.internalNameOf(it) },
                        )
                    }

                    classDef.isCase -> {
                        // FIDELITY-09: a data class's OWN Kotlin companion can declare extra methods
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
                            accessors =
                                classDef.caseAccessors.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type)) },
                            forwarders = facade?.forwarders ?: emptyList(),
                            defaultForwarders = facade?.defaultForwarders ?: emptyList(),
                            operatorAliases = facade?.operatorAliases ?: emptyList(),
                            fieldForwarders = facade?.fieldForwarders ?: emptyList(),
                            // DEFARG-01: one entry per synthesized reduced-arity `copy` overload among the
                            // synthesized case-class members -- patched directly onto the real root class.
                            copyOverloads =
                                classDef.methods.mapNotNull { m ->
                                    m.copyOverload?.let { CopyOverload(it.suppliedIndices) }
                                },
                        )
                    }

                    classDef.isEnum -> {
                        // Enum companions (values()/valueOf()/fromOrdinal()) are fully synthesized by
                        // EnumSynthesis, never forwarded to real Kotlin bytecode -- objectDef is required
                        // here exactly as it always was pre-08-11 (an enum root always gets a companion).
                        val obj = requireNotNull(objectDef) { "an enum root must have a companion objectDef" }
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.ENUM,
                            rootInternalName = rootInternalName,
                            moduleInternalName = moduleInternalName,
                            simpleName = unit.rootName,
                            entryNames = obj.enumCases.sortedBy { it.ordinal }.map { it.name },
                        )
                    }

                    // FIDELITY-11: a PLAIN (non-case, non-enum) Kotlin class's own constructor `val`/`var`
                    // properties (Scala3ClassDef.values, pickled as real class-body VALDEFs by
                    // Scala3TreePickler regardless of case-ness) had NO runtime backing at all -- TASTY
                    // says e.g. `Box.value` is a real member, but kotlinc's own root class only ever
                    // declares `getValue()`, not `value()`; a real, reproduced NoSuchMethodError. Needs no
                    // objectDef (a plain class need not have a companion at all, e.g. `class
                    // Box<out T>(val value: T)`). A companion's own extra methods, if this class DOES have
                    // one, get their OWN separate spec below (`companionFacadeSpec`) -- independent of this
                    // `ownSpec` branch, since a plain class can have both properties AND a companion.
                    classDef.values.isNotEmpty() -> {
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.PLAIN_ACCESSORS,
                            rootInternalName = rootInternalName,
                            moduleInternalName = "",
                            simpleName = unit.rootName,
                            accessors =
                                classDef.values.map {
                                    Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable)
                                },
                        )
                    }

                    else -> {
                        null
                    }
                }

            // FIDELITY-01 (default-value half): a Kotlin class's OWN methods (`classDef.methods`) get NO
            // module-class forwarder at all -- unlike a top-level function or a plain `object`'s own
            // methods, they are called straight through TASTY onto their real root class, whatever `kind`
            // (or lack of one) that root class's `ownSpec` above is. A trailing-default-suffix overload
            // among them therefore needs its OWN spec, independent of `ownSpec`'s branch, that patches
            // [rootInternalName] DIRECTLY (kotlinc's real, already-compiled class) rather than a
            // Kettle-authored facade. Deliberately does NOT recurse into a nested class's own methods
            // (`nestedSpecsFor` below) -- out of scope, same "documented gap, not this phase's job" shape
            // [nestedSpecsFor]'s own KDoc already accepts for nested case classes' methods in general.
            //
            // DEFARG-03 (Phase 14, found by this plan's own mandatory acceptance run): a constructor
            // overload REUSES `Scala3DefDef.defaultForward` (see `CONSTRUCTOR_NAME`'s own KDoc) rather than
            // adding a new marker type, so it must be excluded HERE -- otherwise this ordinary FIDELITY-01
            // walk also tries to build a static `<init>$default` forwarder for it (which never exists; a
            // JVM `<init>` can never be `INVOKESTATIC`d), producing a spurious runtime-backing skip even
            // though [ctorDefaultForwardSpec] below already builds its correct `INVOKESPECIAL` forwarder.
            val defaultForwardSpec =
                classDef?.methods
                    ?.filter { it.name != CONSTRUCTOR_NAME }
                    ?.mapNotNull { def ->
                        buildDefaultForwarder(
                            def,
                            host = rootInternalName,
                            receiverSource = DefaultReceiverSource.ALOAD_THIS,
                        )
                    }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { entries ->
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.DEFAULT_FORWARD,
                            rootInternalName = rootInternalName,
                            moduleInternalName = "",
                            simpleName = unit.rootName,
                            defaultForwarders = entries,
                        )
                    }

            // FIDELITY-02: [DEFAULT_FORWARD]'s own sibling -- a Kotlin class's OWN operator member methods
            // (`classDef.methods`) likewise get NO module-class forwarder at all, called straight through
            // TASTY onto their real root class. Its own OPERATOR_ALIAS spec, independent of `ownSpec`'s
            // branch, patches [rootInternalName] DIRECTLY.
            val operatorAliasSpec =
                classDef?.methods
                    ?.mapNotNull { def ->
                        buildOperatorAlias(
                            def,
                            host = rootInternalName,
                            receiverSource = DefaultReceiverSource.ALOAD_THIS,
                        )
                    }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { entries ->
                        RuntimeBackingSpec(
                            kind = RuntimeBackingKind.OPERATOR_ALIAS,
                            rootInternalName = rootInternalName,
                            moduleInternalName = "",
                            simpleName = unit.rootName,
                            operatorAliases = entries,
                        )
                    }

            // DEFARG-03 (Phase 14): [CTOR_DEFAULT_FORWARD]'s own spec -- a Kotlin class's OWN reduced-arity
            // constructor overloads (`classDef.methods` entries named CONSTRUCTOR_NAME, one per omittable
            // defaulted primary-constructor parameter set) likewise patch [rootInternalName] DIRECTLY, no
            // facade indirection, exactly parallel to [defaultForwardSpec]/[operatorAliasSpec] above.
            val ctorDefaultForwardSpec =
                classDef?.methods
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

            // Companion-facade gap (found 2026-08-29, verifying FIDELITY-05): a PLAIN (non-case, non-enum)
            // class's own companion object previously got NO runtime backing at all -- `Point$.class` was
            // written as a completely empty stub (`ClassFileEditor`'s zero-member shape) with no `MODULE$`
            // field, so ANY companion member call, including the "companion factory" `operator fun
            // invoke(...)` idiom FIDELITY-05 targets, threw a real, reproduced `NoSuchFieldError: MODULE$`
            // at the CONSUMER's runtime -- only ever typechecked (03-01's `TopLevelAndObjectAcceptanceTest`
            // proved companion LINKAGE, never companion EXECUTION). Independent of `ownSpec` above (a plain
            // class can have BOTH its own constructor properties -- PLAIN_ACCESSORS -- AND a companion at
            // once), reusing the EXACT SAME MODULE_FACADE machinery a plain top-level object and a case
            // class's own companion already get: [objectDef] is the companion's own model,
            // `companionOuterInternalName = rootInternalName` (the outer class holding the static
            // `Companion` field), [moduleInternalName] is the companion's Kettle-authored facade class
            // (`Point$`).
            val companionFacadeSpec =
                if (classDef != null && !classDef.isCase && !classDef.isEnum && objectDef != null) {
                    val facade = facadeForwarders(objectDef, companionOuterInternalName = rootInternalName)
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.MODULE_FACADE,
                        rootInternalName = rootInternalName,
                        moduleInternalName = moduleInternalName,
                        simpleName = unit.rootName,
                        forwarders = facade.forwarders,
                        defaultForwarders = facade.defaultForwarders,
                        operatorAliases = facade.operatorAliases,
                        fieldForwarders = facade.fieldForwarders,
                    )
                } else {
                    null
                }

            return listOfNotNull(
                ownSpec,
                defaultForwardSpec,
                operatorAliasSpec,
                ctorDefaultForwardSpec,
                companionFacadeSpec,
            ) +
                (objectDef?.let { nestedSpecsFor(it) } ?: emptyList())
        }

        /**
         * The [RuntimeBackingSpec] for [unit]'s OWN root/companion pair only — never a nested one. Retained
         * for every pre-08-07 caller; see [allFor]'s KDoc for the one unit shape (introduced by 08-07) where
         * this now differs from calling [allFor] and taking the first result yourself.
         *
         * Returns null only when [unit] carries a [Scala3ClassDef][dev.kettle.model.scala3.Scala3ClassDef]
         * but no [dev.kettle.model.scala3.Scala3ObjectDef] companion (CASE_CLASS/ENUM backing needs both).
         * A plain `object` or the `$package` facade — [unit.classDef] null, [unit.objectDef] non-null — now
         * ALWAYS gets a [RuntimeBackingKind.MODULE_FACADE] spec (08-05): the `NoSuchFieldError: MODULE$`
         * gap this closes affects every such class file Kettle authors, not only the ones with a forwarder
         * to build (a spec with an empty [forwarders] list still gets a real `MODULE$`, which is strictly
         * better than [KettleClassFileWriter.emptyClass]'s zero-member stub).
         */
        fun of(unit: Scala3SourceUnit): RuntimeBackingSpec? = allFor(unit).firstOrNull()

        /**
         * DATAOBJ-01 (Phase 31): one [RuntimeBackingSpec] per STANDALONE nested singleton in [objectDef] —
         * a `nestedObjects` entry with NO matching `nestedClasses` sibling, i.e. a Kotlin `object`/`data
         * object` that is a sealed-hierarchy child declared in its parent's class body (http4k's real
         * `sealed class BodyMode { data object Memory }` shape; see `31-NESTED-OBJECT-VERDICT.md`). Without
         * this, `Body2.Mem` would TYPECHECK (once the mapper/pickler routes it) but fail at EXECUTION with a
         * missing `MODULE$`, exactly like the pre-08-05 top-level `object` gap [RuntimeBackingKind.MODULE_FACADE]
         * already closed. [JvmDescriptors.internalNameOf] does the SAME `$`-joining [nestedSpecsFor] already
         * uses for a nested case class's companion — no second owner-computation path. Recurses into the
         * standalone object's own [Scala3ObjectDef.nestedObjects] for symmetry with [nestedSpecsFor]'s own
         * recursion, even though the current mapper (31-04) never nests one two levels deep.
         */
        private fun standaloneNestedModuleSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> {
            val pairedNames = objectDef.nestedClasses.map { it.simpleName }.toSet()
            val ownerRef = Scala3TypeRef(objectDef.packageName, objectDef.simpleName)
            return objectDef.nestedObjects.filterNot { it.simpleName in pairedNames }.flatMap { nested ->
                val nestedRef = Scala3TypeRef("", nested.simpleName, owner = ownerRef)
                val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
                val facade = facadeForwarders(nested)
                val ownSpec =
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.MODULE_FACADE,
                        rootInternalName = nestedRootInternalName,
                        moduleInternalName = "$nestedRootInternalName$",
                        simpleName = nested.simpleName,
                        forwarders = facade.forwarders,
                        defaultForwarders = facade.defaultForwarders,
                        operatorAliases = facade.operatorAliases,
                        parentInternalName =
                            nested.classParent
                                .takeIf { it != Scala3TypeRef.OBJECT }
                                ?.let { JvmDescriptors.internalNameOf(it) },
                    )
                listOf(ownSpec) + nestedSpecsFor(nested)
            }
        }

        /**
         * One [RuntimeBackingSpec] per nested case class in [objectDef], recursing into each one's own
         * companion. [JvmDescriptors.internalNameOf] does the `$`-joining — byte-identical to kotlinc's own
         * real nested-class JVM naming (see that function's own KDoc). Also yields one spec per STANDALONE
         * nested singleton (DATAOBJ-01) — see [standaloneNestedModuleSpecsFor].
         */
        private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
            objectDef.nestedClasses.filter { it.isCase }.flatMap { cls ->
                val nestedRef = Scala3TypeRef("", cls.simpleName, owner = requireNotNull(cls.owner))
                val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
                val ownSpec =
                    RuntimeBackingSpec(
                        kind = RuntimeBackingKind.CASE_CLASS,
                        rootInternalName = nestedRootInternalName,
                        moduleInternalName = "$nestedRootInternalName$",
                        simpleName = cls.simpleName,
                        accessors = cls.caseAccessors.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type)) },
                        // DEFARG-01 partial `copy` is TOP-LEVEL-data-class only (see
                        // CaseClassSynthesis.classMembers' `synthesizePartialCopy` KDoc) -- a nested case
                        // class never carries a Scala3DefDef.copyOverload, so no entry is produced here.
                        copyOverloads =
                            cls.methods.mapNotNull { m ->
                                m.copyOverload?.let { CopyOverload(it.suppliedIndices) }
                            },
                    )
                val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
                listOf(ownSpec) + (nestedCompanion?.let { nestedSpecsFor(it) } ?: emptyList())
            } + standaloneNestedModuleSpecsFor(objectDef)

        /**
         * One [Forwarder] per public member of [objectDef], targeting the real Kotlin JVM host [Task 1/2][
         * dev.kettle.model.scala3.Scala3DefDef.jvmOwnerInternalName] recorded — falling back to the
         * object's own [dev.kettle.model.scala3.Scala3ObjectDef.jvmFacadeInternalName] when a member's own
         * owner is empty. A member whose type is not descriptor-representable or whose own host is unknown
         * is dropped from the list rather than propagating an exception into the caller's build: [of] must
         * never throw.
         *
         * 08-06: a generic method (`typeParams.isNotEmpty()`) is no longer filtered out here. Its erasure
         * IS already computable: a bare type-parameter reference erases to `Ljava/lang/Object;`
         * ([JvmDescriptors.descriptorOf]'s `isTypeParamRef` branch, unchanged), and an applied reference
         * whose own type argument is a type parameter (e.g. `Box<A>`) erases to its raw head's descriptor
         * (the same 08-06 [JvmDescriptors] change every non-generic applied-type forwarder now also relies
         * on) — the exact JVM erasure rule, not a guess. `runCatching` below still catches the case a
         * genuinely-unrepresentable type reaches here (e.g. an owner-qualified ref), so a computation
         * failure still safely drops that one forwarder rather than throwing.
         */
        /**
         * @param companionOuterInternalName non-null ONLY when [objectDef] is a COMPANION object's
         *   TASTY-side model (FIDELITY-09) — the outer class's internal name, so each forwarder can carry
         *   the `GETSTATIC outer.<CompanionSimpleName> Louter$CompanionSimpleName;` shape a companion's
         *   singleton actually needs, in place of the plain-object `GETSTATIC host.INSTANCE` shape. Null
         *   for the `$package` facade and plain top-level `object` callers, which really do use `INSTANCE`.
         */

        /** What [facadeForwarders] produces: ordinary forwarders, plus (FIDELITY-01) any trailing-default-suffix
         *  overload forwarders, plus (FIDELITY-02) any operator-alias forwarders, for the same members. */
        private data class FacadeForwarders(
            val forwarders: List<Forwarder>,
            val defaultForwarders: List<DefaultForwarder>,
            val operatorAliases: List<OperatorAlias> = emptyList(),
            val fieldForwarders: List<FieldForwarder> = emptyList(),
        )

        private fun facadeForwarders(
            objectDef: Scala3ObjectDef,
            companionOuterInternalName: String? = null,
        ): FacadeForwarders {
            // A companion class's own simple Kotlin name (the Kotlin-real, `$`-joined internal name's last
            // segment, e.g. "Companion" from "kettle/sample/Point$Companion") IS the outer class's static
            // field name holding it — Kotlin's own, measured convention.
            fun companionFieldNameFor(hostInternalName: String): String? =
                companionOuterInternalName?.let { hostInternalName.substringAfterLast('$') }

            val methodForwarders =
                objectDef.methods.mapNotNull { def ->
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
                    if (def.defaultForward != null || def.operatorAlias != null) return@mapNotNull null
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    // CTXREC-01 (Phase 10): Kotlin context parameters erase to ORDINARY LEADING JVM method
                    // parameters -- measured by javap against real kotlinc 2.4.0 output (10-RESEARCH.md
                    // Pattern 1): `context(l: Logger) fun greet(name: String)` compiles to
                    // `greet(Logger, String)`, i.e. Context, then ExtensionReceiver, then Regular. That is
                    // exactly the order Scala3TreePickler.defDef() writes the clauses in, so the forwarder
                    // descriptor built here lines up with the real host method with no other change. If it
                    // ever did not, the forwarder would be emitted with a descriptor that does not exist on
                    // the host class -- a NoSuchMethodError at the first real call, which is precisely what
                    // ContextParameterAcceptanceTest (Task 2/3) executes to rule out.
                    // FBOUND-01 (Phase 37): kotlinc erases a BOUNDED method type parameter to its first
                    // bound, not to Object. Without this map the forwarder's descriptor cannot match the
                    // real host method and RuntimeBackingSpec skips it (the measured skip:
                    // "kettle/sample/MaxOf$.maxOf expected
                    // kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but
                    // that host declares under 'maxOf':
                    // [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]").
                    // FIRST bound only -- the multi-bound self-referencing erasedGlb divergence stays
                    // refused by KotlinToScala3Mapper's narrowed FBOUNDED_METHOD_TYPE_PARAMETER guard
                    // (15-02-SUMMARY.md "Problem A").
                    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
                    val descriptor =
                        runCatching {
                            JvmDescriptors.methodDescriptor(
                                def.contextParams.map { it.type } +
                                    listOfNotNull(def.receiverParam?.type) +
                                    def.params.map { it.type },
                                def.returnType,
                                typeParamBounds,
                            )
                        }.getOrNull() ?: return@mapNotNull null
                    Forwarder(
                        name = def.name,
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                        // COMPANION-02: an @JvmName-renamed declaration's real compiled method name diverges
                        // from its Kotlin source name (http4k's `@JvmName("create") operator fun invoke`) --
                        // target the real name, falling back to `def.name` for every non-diverging member.
                        hostName = def.jvmMethodName ?: def.name,
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                        // VALCLASS-01: a value-class-erased `fun` forwards to kotlinc's name-mangled method.
                        hostNameResolution =
                            if (def.valueClassMangledHost) {
                                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
                            } else {
                                HostNameResolution.EXACT
                            },
                    )
                }
            // FIDELITY-10: a top-level/module/companion `val` property (objectDef.values) had NO forwarder
            // at all before this -- only methods were ever walked. Its real JVM host method is Kotlin's own
            // `get<Name>` getter, never the bare property name TASTY calls it by -- forwarding under the
            // bare name is exactly what produced a real, reproduced NoSuchMethodError.
            val valueForwarders =
                objectDef.values.mapNotNull { value ->
                    // COMPANION-01: a getter-less, @JvmField-hoisted value has no Kotlin getter to forward
                    // to at all -- it is routed to fieldForwarders below instead.
                    if (value.jvmGetterName == null && value.jvmFieldName != null) return@mapNotNull null
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val descriptor =
                        runCatching { JvmDescriptors.methodDescriptor(emptyList(), value.type) }.getOrNull()
                            ?: return@mapNotNull null
                    Forwarder(
                        name = value.name,
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = value.jvmOwnerIsStatic,
                        hostName = kotlinGetterName(value.name),
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                    )
                }
            // COMPANION-01: a getter-less, @JvmField-hoisted companion val (KmProperty.getterSignature ==
            // null, KmProperty.fieldSignature set -- http4k's real Status.OK shape) has no Kotlin getter at
            // all; its real backing is a static FIELD read instead. Inside a companion object that field is
            // hoisted onto the immediate OUTER class (companionOuterInternalName); a plain top-level object
            // has no hoisting, so the field sits on the object class itself (host) -- the documented,
            // stable Kotlin @JvmField JVM-ABI convention (38-RESEARCH.md "Don't Hand-Roll" row 3).
            val fieldForwarders =
                objectDef.values.mapNotNull { value ->
                    if (value.jvmGetterName != null || value.jvmFieldName == null) return@mapNotNull null
                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val descriptor =
                        runCatching { JvmDescriptors.methodDescriptor(emptyList(), value.type) }.getOrNull()
                            ?: return@mapNotNull null
                    FieldForwarder(
                        name = value.name,
                        descriptor = descriptor,
                        fieldOwnerInternalName = companionOuterInternalName ?: host,
                        fieldName = requireNotNull(value.jvmFieldName),
                    )
                }
            // FIDELITY-01 (default-value half): one DefaultForwarder per trailing-default-suffix overload
            // among objectDef.methods (a top-level function, a plain object's own method, or a case/enum
            // class's own companion method) -- see buildDefaultForwarder's own KDoc for the receiver-shape
            // decision (NONE/GETSTATIC_INSTANCE/GETSTATIC_COMPANION_FIELD).
            val defaultForwarders =
                objectDef.methods.mapNotNull { def ->
                    if (def.defaultForward == null) return@mapNotNull null
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val receiverSource =
                        when {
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
            // FIDELITY-02: one OperatorAlias per operator-alias forwarder among objectDef.methods -- a plain
            // Kotlin `object`'s own operator member function (e.g. `object Origin { operator fun plus(...) }`)
            // or a companion's own operator member function (e.g. `companion object { operator fun invoke(...) }`)
            // both reach this FACADE path. `def.receiverParam != null` (an EXTENSION operator, 22-02) is
            // DELIBERATELY excluded here -- it is routed through `extensionOperatorAliasForwarders` below
            // instead, as an ordinary [Forwarder], not an [OperatorAlias]: measured (22-02 Task 1, a
            // throwaway probe against the real 22-01 `extContextFixtureJar`) that `buildOperatorAlias`'s own
            // descriptor computation (`def.params` only, no receiver) computes the WRONG descriptor for an
            // extension operator's real host method -- that method is STATIC with the receiver as an
            // ordinary LEADING parameter (exactly the same shape the primary, dot-syntax `Forwarder` for the
            // SAME function already targets correctly, proven end-to-end by 22-01's own rung-3 evidence).
            // Same receiver-shape decision as defaultForwarders above.
            val operatorAliases =
                objectDef.methods.mapNotNull { def ->
                    if (def.operatorAlias == null || def.receiverParam != null) return@mapNotNull null
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val receiverSource =
                        when {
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
            // 22-02 (CPARITY-04, the extension-operator gap): an EXTENSION operator's alias
            // (`def.operatorAlias != null && def.receiverParam != null`) reuses the ORDINARY [Forwarder]
            // shape, not [OperatorAlias] -- its real host method is a STATIC method whose receiver is an
            // ordinary leading parameter, structurally IDENTICAL to the primary, dot-syntax `Forwarder` this
            // SAME function already gets from `methodForwarders` above (which `methodForwarders`'s own
            // `def.operatorAlias != null` filter deliberately excludes THIS alias `def` from, so there is no
            // double-forwarder). `hostName` carries the REAL, unaliased Kotlin method name (`plus`), `name`
            // carries the NameTransformer-encoded JVM-legal alias name (`$plus`) -- the exact split
            // [Forwarder.hostName] was already built for (originally FIDELITY-10 getters). Zero new
            // `DefaultReceiverSource` variant, zero [OperatorAliasRuntimeBacking]/[ModuleFacadeRuntimeBacking]
            // change needed: [ModuleFacadeRuntimeBacking.apply]'s existing `Forwarder`-processing loop
            // already verifies-against-real-bytes and emits this exact INVOKESTATIC-with-full-descriptor
            // shape.
            val extensionOperatorAliasForwarders =
                objectDef.methods.mapNotNull { def ->
                    val realName = def.operatorAlias ?: return@mapNotNull null
                    if (def.receiverParam == null) return@mapNotNull null
                    val host = def.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
                    if (host.isEmpty()) return@mapNotNull null
                    val descriptor =
                        runCatching {
                            JvmDescriptors.methodDescriptor(
                                def.contextParams.map { it.type } +
                                    listOfNotNull(def.receiverParam?.type) +
                                    def.params.map { it.type },
                                def.returnType,
                            )
                        }.getOrNull() ?: return@mapNotNull null
                    Forwarder(
                        name = scalaJvmOperatorName(def.name),
                        descriptor = descriptor,
                        hostInternalName = host,
                        hostIsStatic = def.jvmOwnerIsStatic,
                        hostName = realName,
                        companionOuterInternalName = companionOuterInternalName,
                        companionFieldName = companionFieldNameFor(host),
                    )
                }
            return FacadeForwarders(
                methodForwarders + valueForwarders + extensionOperatorAliasForwarders,
                defaultForwarders,
                operatorAliases,
                fieldForwarders,
            )
        }

        /**
         * Builds one [DefaultForwarder] for [def] (a trailing-default-suffix overload -- `def.defaultForward`
         * must be non-null; returns null otherwise, or when a type is not descriptor-representable) that
         * lands on [host], its own `<name>$default` real host. [receiverSource] decides how the SEPARATE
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
            return runCatching {
                val descriptor =
                    JvmDescriptors.methodDescriptor(
                        listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
                        def.returnType,
                    )
                val receiverDescriptor =
                    when (receiverSource) {
                        DefaultReceiverSource.NONE -> {
                            ""
                        }

                        DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                            JvmDescriptors.descriptorOf(
                                requireNotNull(def.receiverParam) {
                                    "${def.name}: LOAD_LEADING_PARAM needs a receiverParam"
                                }.type,
                            )
                        }

                        else -> {
                            "L$host;"
                        }
                    }
                val fullParamDescriptors =
                    (def.params.map { it.type } + forward.droppedParams.map { it.type })
                        .joinToString("") { JvmDescriptors.descriptorOf(it) }
                val defaultMethodDescriptor =
                    "($receiverDescriptor$fullParamDescriptors" +
                        "ILjava/lang/Object;)" +
                        JvmDescriptors.descriptorOf(def.returnType)
                DefaultForwarder(
                    name = def.name,
                    descriptor = descriptor,
                    hostInternalName = host,
                    defaultMethodDescriptor = defaultMethodDescriptor,
                    receiverSource = receiverSource,
                    mask = forward.mask,
                    droppedParamDescriptors = forward.droppedParams.map { JvmDescriptors.descriptorOf(it.type) },
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldName,
                )
            }.getOrNull()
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
            return runCatching {
                val descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType)
                OperatorAlias(
                    name = scalaJvmOperatorName(def.name),
                    descriptor = descriptor,
                    hostInternalName = host,
                    // COMPANION-02: target the real @JvmName-compiled method name, falling back to the
                    // Kotlin operator name (realName) for every non-diverging alias.
                    realMethodName = def.jvmMethodName ?: realName,
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuterInternalName,
                    companionFieldName = companionFieldName,
                )
            }.getOrNull()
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
        private fun buildCtorDefaultForwarder(def: Scala3DefDef, classDef: Scala3ClassDef): CtorDefaultForwarder? {
            val forward = def.defaultForward ?: return null
            return runCatching {
                val descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, Scala3TypeRef.UNIT)
                val fullParamDescriptors = classDef.ctorParams.joinToString("") { JvmDescriptors.descriptorOf(it.type) }
                val defaultCtorDescriptor = "($fullParamDescriptors" + "I$DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)V"
                CtorDefaultForwarder(
                    descriptor = descriptor,
                    defaultCtorDescriptor = defaultCtorDescriptor,
                    mask = forward.mask,
                    droppedParamDescriptors = forward.droppedParams.map { JvmDescriptors.descriptorOf(it.type) },
                )
            }.getOrNull()
        }

        /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName]. */
        private fun kotlinGetterName(propertyName: String): String =
            "get" + propertyName.replaceFirstChar { it.uppercaseChar() }

        /**
         * `scala.reflect.NameTransformer`'s own per-character encoding of a JVM-illegal-for-tooling
         * symbolic identifier character into its `$word` form — the STANDARD table real dotc's own JVM
         * backend applies to EVERY reference to a symbolic-named method, at BOTH the definition site (were
         * dotc itself compiling one) and every CALL site, regardless of where that method is really defined.
         * Ground-truth measured (FIDELITY-02 Task 2): a real scalac 3.x consumer compiling `a + b` against
         * this alias's OWN TASTY name (`Scala3DefDef.name`, e.g. literally `"+"`, pickled UNENCODED --
         * `Scala3TreePickler` needs no change) emits `INVOKEVIRTUAL Vec.$plus(...)`, not `INVOKEVIRTUAL
         * Vec.+(...)` -- so the REAL JVM method Kettle patches onto the host class must be named `$plus`,
         * never the bare TASTY name, or the consumer's own compiled call site finds no such method
         * (`NoSuchMethodError`, reproduced before this table existed). `unary_-`-style mixed identifiers
         * encode PER-CHARACTER, leaving an alphanumeric/underscore prefix like `unary_` untouched --
         * `unary_-` -> `unary_$minus` -- exactly what this function does by mapping one [Char] at a time.
         */
        private val OPERATOR_CHAR_ENCODINGS: Map<Char, String> =
            mapOf(
                '~' to "\$tilde",
                '=' to "\$eq",
                '<' to "\$less",
                '>' to "\$greater",
                '!' to "\$bang",
                '#' to "\$hash",
                '%' to "\$percent",
                '^' to "\$up",
                '&' to "\$amp",
                '|' to "\$bar",
                '+' to "\$plus",
                '-' to "\$minus",
                ':' to "\$colon",
                '\\' to "\$bslash",
                '/' to "\$div",
                '*' to "\$times",
                '?' to "\$qmark",
                '@' to "\$at",
            )

        /** Encodes [name] (a TASTY-visible Scala method name, e.g. `+` or `unary_-`) into the real JVM-legal
         *  method name real scalac itself would emit/expect for it -- see [OPERATOR_CHAR_ENCODINGS]'s own KDoc. */
        private fun scalaJvmOperatorName(name: String): String =
            name.map { ch -> OPERATOR_CHAR_ENCODINGS[ch] ?: ch.toString() }.joinToString("")

        /** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
        fun render(spec: RuntimeBackingSpec): String {
            val lines = mutableListOf<String>()
            lines += FORMAT_HEADER
            lines +=
                "kind " +
                when (spec.kind) {
                    RuntimeBackingKind.CASE_CLASS -> KIND_CASE
                    RuntimeBackingKind.ENUM -> KIND_ENUM
                    RuntimeBackingKind.MODULE_FACADE -> KIND_FACADE
                    RuntimeBackingKind.PLAIN_ACCESSORS -> KIND_PLAIN
                    RuntimeBackingKind.DEFAULT_FORWARD -> KIND_DEFAULT_FORWARD
                    RuntimeBackingKind.OPERATOR_ALIAS -> KIND_OPERATOR_ALIAS
                    RuntimeBackingKind.CTOR_DEFAULT_FORWARD -> KIND_CTOR_DEFAULT_FORWARD
                }
            lines += "root ${spec.rootInternalName}"
            lines += "module ${spec.moduleInternalName}"
            lines += "simple ${spec.simpleName}"
            // Content lines are printed whenever non-empty, independent of `kind` -- 08-11 gave CASE_CLASS
            // its own `forwarders` too (FIDELITY-09), so gating strictly by kind (the pre-08-11 shape)
            // would have silently dropped them from the sidecar.
            spec.accessors.forEach {
                lines +=
                    "accessor ${it.name} ${it.descriptor}${if (it.isMutable) " mutable" else ""}"
            }
            spec.entryNames.forEach { lines += "entry $it" }
            spec.parentInternalName?.let { lines += "parent $it" }
            spec.forwarders.forEach {
                val companionSuffix =
                    if (it.companionOuterInternalName != null && it.companionFieldName != null) {
                        " companion ${it.companionOuterInternalName} ${it.companionFieldName}"
                    } else {
                        ""
                    }
                // VALCLASS-01: an optional trailing " mangled" token (always LAST, after any companion
                // suffix) marks a forwarder whose real host method name must be resolved by a value-class
                // name-mangle .class scan. Absent => EXACT, so every pre-17-02 sidecar parses unchanged.
                val mangledSuffix = if (it.hostNameResolution ==
                    HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
                ) {
                    " $FORWARDER_MANGLED"
                } else {
                    ""
                }
                lines +=
                    "forwarder ${it.name} ${it.hostName} ${it.descriptor} ${it.hostInternalName} " +
                    (if (it.hostIsStatic) HOST_STATIC else HOST_INSTANCE) + companionSuffix + mangledSuffix
            }
            // COMPANION-01: one line per getter-less, @JvmField-hoisted companion val -- no companion/mangled
            // suffix needed, since fieldOwnerInternalName already carries the resolved outer-vs-host rule.
            spec.fieldForwarders.forEach {
                lines += "fieldforwarder ${it.name} ${it.descriptor} ${it.fieldOwnerInternalName} ${it.fieldName}"
            }
            // FIDELITY-01 (default-value half): one line per trailing-default-suffix overload. Descriptors
            // never contain a space, and droppedParamDescriptors is comma-joined (a JVM descriptor never
            // contains a comma either), so this splits by space exactly like `forwarder` does.
            spec.defaultForwarders.forEach {
                val receiverText =
                    when (it.receiverSource) {
                        DefaultReceiverSource.NONE -> RECEIVER_NONE
                        DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
                        DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
                        DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
                        DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
                    }
                val companionSuffix =
                    if (it.companionOuterInternalName != null && it.companionFieldName != null) {
                        " companion ${it.companionOuterInternalName} ${it.companionFieldName}"
                    } else {
                        ""
                    }
                lines +=
                    "defaultforward ${it.name} ${it.descriptor} ${it.hostInternalName} ${it.defaultMethodDescriptor} " +
                    "${it.mask} $receiverText ${it.droppedParamDescriptors.joinToString(",")}" + companionSuffix
            }
            // DEFARG-01 (Phase 14): one line per synthesized partial-`copy` overload, carrying the
            // supplied ctor-parameter indices comma-joined. The literal `-` is the empty-list sentinel: an
            // empty token would collapse under space-splitting, and the zero-argument `p.copy()` overload
            // legitimately supplies no indices.
            spec.copyOverloads.forEach {
                lines +=
                    "copyoverload " + (if (it.suppliedIndices.isEmpty()) "-" else it.suppliedIndices.joinToString(","))
            }
            // FIDELITY-02: one line per operator-alias forwarder. Same 5-or-8-part shape as `forwarder`
            // (no mask/droppedParamDescriptors field, unlike `defaultforward` -- every parameter is always
            // supplied).
            spec.operatorAliases.forEach {
                val receiverText =
                    when (it.receiverSource) {
                        DefaultReceiverSource.NONE -> RECEIVER_NONE
                        DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
                        DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
                        DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
                        DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
                    }
                val companionSuffix =
                    if (it.companionOuterInternalName != null && it.companionFieldName != null) {
                        " companion ${it.companionOuterInternalName} ${it.companionFieldName}"
                    } else {
                        ""
                    }
                lines +=
                    "operatoralias ${it.name} ${it.descriptor} ${it.hostInternalName} ${it.realMethodName} " +
                    receiverText + companionSuffix
            }
            // DEFARG-03 (Phase 14): one line per reduced-arity constructor overload. Descriptors never
            // contain a space; droppedParamDescriptors is comma-joined (a JVM descriptor never contains a
            // comma either) with `-` as the empty-list sentinel, same convention as `copyoverload`/
            // `defaultforward`.
            spec.ctorDefaultForwarders.forEach {
                lines +=
                    "ctordefaultforward ${it.descriptor} ${it.defaultCtorDescriptor} ${it.mask} " +
                    (
                        if (it.droppedParamDescriptors.isEmpty()) {
                            "-"
                        } else {
                            it.droppedParamDescriptors.joinToString(
                                ",",
                            )
                        }
                    )
            }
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
            val defaultForwarders = mutableListOf<DefaultForwarder>()
            val operatorAliases = mutableListOf<OperatorAlias>()
            val copyOverloads = mutableListOf<CopyOverload>()
            val ctorDefaultForwarders = mutableListOf<CtorDefaultForwarder>()
            val fieldForwarders = mutableListOf<FieldForwarder>()
            var parent: String? = null

            for (line in lines.drop(1)) {
                when {
                    line.startsWith("kind ") -> {
                        kind =
                            when (val value = line.removePrefix("kind ")) {
                                KIND_CASE -> RuntimeBackingKind.CASE_CLASS
                                KIND_ENUM -> RuntimeBackingKind.ENUM
                                KIND_FACADE -> RuntimeBackingKind.MODULE_FACADE
                                KIND_PLAIN -> RuntimeBackingKind.PLAIN_ACCESSORS
                                KIND_DEFAULT_FORWARD -> RuntimeBackingKind.DEFAULT_FORWARD
                                KIND_OPERATOR_ALIAS -> RuntimeBackingKind.OPERATOR_ALIAS
                                KIND_CTOR_DEFAULT_FORWARD -> RuntimeBackingKind.CTOR_DEFAULT_FORWARD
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

                    line.startsWith("forwarder ") -> {
                        val rawParts = line.removePrefix("forwarder ").split(" ")
                        // VALCLASS-01: strip an optional trailing " mangled" token before the arity check,
                        // so a pre-17-02 5-or-8-part line still parses identically.
                        val mangled = rawParts.lastOrNull() == FORWARDER_MANGLED
                        val parts = if (mangled) rawParts.dropLast(1) else rawParts
                        require(parts.size == 5 || parts.size == 8) { "malformed forwarder line '$line'" }
                        val hostIsStatic =
                            when (parts[4]) {
                                HOST_STATIC -> true
                                HOST_INSTANCE -> false
                                else -> throw IllegalArgumentException("malformed forwarder line '$line'")
                            }
                        // FIDELITY-09: an optional "companion <outer> <field>" suffix -- a companion's
                        // singleton is reached via a named static field on its OUTER class, never via an
                        // INSTANCE field on the companion class itself.
                        val (companionOuter, companionField) =
                            if (parts.size == 8) {
                                require(parts[5] == "companion") { "malformed forwarder line '$line'" }
                                parts[6] to parts[7]
                            } else {
                                null to null
                            }
                        forwarders +=
                            Forwarder(
                                parts[0],
                                parts[2],
                                parts[3],
                                hostIsStatic,
                                hostName = parts[1],
                                companionOuterInternalName = companionOuter,
                                companionFieldName = companionField,
                                hostNameResolution =
                                    if (mangled) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
                            )
                    }

                    line.startsWith("defaultforward ") -> {
                        val parts = line.removePrefix("defaultforward ").split(" ")
                        require(parts.size == 7 || parts.size == 10) { "malformed defaultforward line '$line'" }
                        val receiverSource =
                            when (parts[5]) {
                                RECEIVER_NONE -> DefaultReceiverSource.NONE

                                RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                                RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                                // RECEIVER_GETSTATIC_INSTANCE shares its literal text with RECEIVER_NONE's
                                // sibling constant HOST_INSTANCE, not with any other defaultforward token,
                                // so this branch is unambiguous within this line's own 7/10-part shape.
                                RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                                RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                                else -> throw IllegalArgumentException("malformed defaultforward line '$line'")
                            }
                        val droppedParamDescriptors = if (parts[6].isEmpty()) emptyList() else parts[6].split(",")
                        val (companionOuter, companionField) =
                            if (parts.size == 10) {
                                require(parts[7] == "companion") { "malformed defaultforward line '$line'" }
                                parts[8] to parts[9]
                            } else {
                                null to null
                            }
                        defaultForwarders +=
                            DefaultForwarder(
                                name = parts[0],
                                descriptor = parts[1],
                                hostInternalName = parts[2],
                                defaultMethodDescriptor = parts[3],
                                receiverSource = receiverSource,
                                mask = parts[4].toInt(),
                                droppedParamDescriptors = droppedParamDescriptors,
                                companionOuterInternalName = companionOuter,
                                companionFieldName = companionField,
                            )
                    }

                    line.startsWith("copyoverload ") -> {
                        // DEFARG-01: `-` is the empty-list sentinel (the zero-argument `p.copy()` overload).
                        val value = line.removePrefix("copyoverload ")
                        copyOverloads +=
                            CopyOverload(if (value == "-") emptyList() else value.split(",").map { it.toInt() })
                    }

                    line.startsWith("operatoralias ") -> {
                        val parts = line.removePrefix("operatoralias ").split(" ")
                        require(parts.size == 5 || parts.size == 8) { "malformed operatoralias line '$line'" }
                        val receiverSource =
                            when (parts[4]) {
                                RECEIVER_NONE -> DefaultReceiverSource.NONE

                                RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                                RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                                // Same unambiguous-within-this-line's-own-shape reasoning as `defaultforward`'s
                                // own RECEIVER_GETSTATIC_INSTANCE branch above.
                                RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                                RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                                else -> throw IllegalArgumentException("malformed operatoralias line '$line'")
                            }
                        val (companionOuter, companionField) =
                            if (parts.size == 8) {
                                require(parts[5] == "companion") { "malformed operatoralias line '$line'" }
                                parts[6] to parts[7]
                            } else {
                                null to null
                            }
                        operatorAliases +=
                            OperatorAlias(
                                name = parts[0],
                                descriptor = parts[1],
                                hostInternalName = parts[2],
                                realMethodName = parts[3],
                                receiverSource = receiverSource,
                                companionOuterInternalName = companionOuter,
                                companionFieldName = companionField,
                            )
                    }

                    line.startsWith("fieldforwarder ") -> {
                        val parts = line.removePrefix("fieldforwarder ").split(" ")
                        require(parts.size == 4) { "malformed fieldforwarder line '$line'" }
                        fieldForwarders +=
                            FieldForwarder(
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
                        ctorDefaultForwarders +=
                            CtorDefaultForwarder(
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
                parentInternalName = parent,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                copyOverloads = copyOverloads,
                ctorDefaultForwarders = ctorDefaultForwarders,
                fieldForwarders = fieldForwarders,
            )
        }
    }
}
