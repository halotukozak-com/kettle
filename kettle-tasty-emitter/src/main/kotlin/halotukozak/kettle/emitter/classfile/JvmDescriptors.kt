package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.classfile.JvmDescriptors.KOTLINC_HOST_ALIASES
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/** The descriptor of `java.lang.Object`. */
internal val OBJECT_DESCRIPTOR: Descriptor = Descriptor("Ljava/lang/Object;")

/**
 * The erasure table: turns any [Scala3TypeRef] Kettle can pickle into the exact JVM descriptor its
 * erasure uses. TASTY carries types by name; bytecode carries them by descriptor. [descriptorOf] and
 * [internalNameOf] forward onto [JvmErasure] (kettle-model), shared with kettle-mapper's own
 * `JvmErasure`; this file adds the unboxing/boxed-name helpers classfile emission needs plus the one
 * kotlinc-host-specific override ([KOTLINC_HOST_ALIASES]) that [JvmErasure] has no opinion on.
 *
 * A Kotlin nested class (`Either.Left`) reaches a real descriptor position: its runtime backing needs the
 * real JVM name `Owner$Inner` (recursing through [Scala3TypeRef.owner]'s own chain), while a genuinely
 * non-JVM-representable owner-qualified ref (e.g. `scala.deriving.Mirror.Product`, which never has runtime
 * backing of its own) simply never gets passed here in practice; no separate discriminator distinguishes
 * the two cases, because BOTH resolve to the same `<Owner>$<Inner>` rendering, and only
 * [Scala3TypeRef]-producing call sites that genuinely need a JVM name pass one through. `Owner$Inner` is
 * simultaneously kotlinc's REAL nested-class JVM name and Scala's own object-member flatname — the
 * coincidence the whole companion-object nested-class model rests on. An applied ref erases like the JVM
 * itself erases generics: `scala.Array[T]` keeps its element type as part of the descriptor (`[T`), every
 * other applied type (`Box[String]`) drops its type arguments and erases to its raw head's descriptor.
 *
 * A type-parameter ref erases to the caller-supplied bound's raw erasure when the caller supplies a
 * `typeParamBounds` map naming it, else to `Ljava/lang/Object;` (the default for every caller that does
 * not pass a map). See [descriptorOf]'s own KDoc for the exact rule.
 *
 * [descriptorOf] and [methodDescriptor] also take a `kotlincHost` flag: the default (`false`) computes
 * scalac's own erasure, which is what a Scala call site links against and what a Kettle-emitted facade
 * method must declare; `kotlincHost = true` computes the real kotlinc-compiled host method's own erasure,
 * which differs from scalac's only for `scala.Nothing` (`java.lang.Void`, see [KOTLINC_HOST_ALIASES]).
 */
internal object JvmDescriptors {
    /** kotlinc's own erasure where it differs from scalac's: a real compiled host method declares
     *  `java.lang.Void` for a `Nothing`-typed parameter or return, never `scala.runtime.Nothing$`. Passed
     *  as [JvmErasure.descriptorOf]'s `hostAliases` -- the only row kotlinc and scalac disagree on. */
    private val KOTLINC_HOST_ALIASES: Map<NonEmptyString, Descriptor> = mapOf(
        NES("scala.Nothing") to Descriptor("Ljava/lang/Void;"),
        NES("scala.Null") to Descriptor("Ljava/lang/Void;"),
    )

    private val KOTLIN_UNIT: Scala3TypeRef = Scala3TypeRef.TopLevel(NES("kotlin"), NES("Unit"))
    private val BOXED_UNIT: Scala3TypeRef = Scala3TypeRef.TopLevel(NES("scala.runtime"), NES("BoxedUnit"))

    /** What `scala.Unit` erases to in a return position; a parameter cannot take it. */
    internal val VOID_DESCRIPTOR: Descriptor = descriptorOf(Scala3TypeRef.UNIT)

    /** The descriptor of the `kotlin.Unit` object, how kotlinc declares a `Unit` parameter. */
    internal val KOTLIN_UNIT_DESCRIPTOR: Descriptor = descriptorOf(KOTLIN_UNIT)

    /** The descriptor of `scala.runtime.BoxedUnit`, how scalac erases a `Unit` parameter. */
    internal val BOXED_UNIT_DESCRIPTOR: Descriptor = descriptorOf(BOXED_UNIT)

    /** The internal name of `kotlin.Unit`. */
    internal val KOTLIN_UNIT_INTERNAL_NAME: JvmInternalName = internalNameOf(KOTLIN_UNIT)

    private val UNBOX_METHODS: Map<Descriptor, NonEmptyString> = listOf(
        "Z" to "unboxToBoolean",
        "B" to "unboxToByte",
        "C" to "unboxToChar",
        "S" to "unboxToShort",
        "I" to "unboxToInt",
        "J" to "unboxToLong",
        "F" to "unboxToFloat",
        "D" to "unboxToDouble",
    ).associate { [key, value] -> Descriptor(key) to NES(value) }

    private val BOXED_INTERNAL_NAMES: Map<Descriptor, JvmInternalName> = listOf(
        "Z" to "java/lang/Boolean",
        "B" to "java/lang/Byte",
        "C" to "java/lang/Character",
        "S" to "java/lang/Short",
        "I" to "java/lang/Integer",
        "J" to "java/lang/Long",
        "F" to "java/lang/Float",
        "D" to "java/lang/Double",
    ).associate { [key, value] -> Descriptor(key) to JvmInternalName(value) }

    /**
     * The JVM internal name of [ref], e.g. `kettle/sample/Point`. Never called for a type-param ref.
     *
     * A nested ref ([Scala3TypeRef.owner] non-null) recurses through the owner chain and `$`-joins, e.g.
     * `arrow/core/Either$Left` for `Either.Left`, or `arrow/core/Either$Left$Deeper` for a two-level chain
     * — byte-identical to kotlinc's own real nested-class JVM naming (see the file KDoc).
     */
    internal fun internalNameOf(ref: Scala3TypeRef): JvmInternalName =
        JvmErasure.internalNameOf(ref.withObjectsAsHostClasses())

    /**
     * The exact JVM descriptor [ref] erases to. See the file KDoc for the guard rails.
     *
     * A BOUNDED type parameter erases to the raw erasure of the bound the caller supplies: the mapper's
     * `upperBound`, which puts a class bound first and otherwise keeps declaration order, matching kotlinc,
     * measured against real kotlinc+javap:
     *   `fun <T : Comparable<T>> maxOf(a: T, b: T): T`
     *     -> `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`
     * An UNBOUNDED parameter, or any caller that does not supply [typeParamBounds], keeps the default
     * Object erasure. The bound is looked up ONCE and resolved with an EMPTY map, which makes
     * unbounded-bound recursion structurally impossible (a bare-type-param bound falls straight through to
     * [halotukozak.kettle.model.scala3.JvmErasure.OBJECT_DESCRIPTOR]) -- do NOT pass [typeParamBounds] through
     * that inner recursive call. An `Array`'s
     * own element type erases with the SAME [typeParamBounds] map the caller supplied, so a bounded vararg
     * element (`vararg T` where `T : Comparable<T>`) erases to its bound too, exactly as kotlinc does.
     *
     * [kotlincHost]: `false` (the default) computes scalac's own erasure; `true` computes the real
     * kotlinc-compiled host method's erasure instead, which differs from scalac's only for `scala.Nothing`
     * (see [KOTLINC_HOST_ALIASES]). The flag is forwarded through every recursive call -- the alias
     * expansion, the type-param bound lookup, the Array element, and the raw applied-head fallback -- so a
     * `Nothing` reached through any of those still erases to `java.lang.Void` in host mode.
     *
     * [moduleSingletons]: `true` keeps a Kotlin object used as a type (`X.type`) as its module class (`LX$;`), the
     * descriptor scalac links against; `false` names the object's own class (`LX;`), the one kotlinc compiled.
     */
    internal fun descriptorOf(
        ref: Scala3TypeRef,
        typeParamBounds: Map<NonEmptyString, Scala3TypeRef> = emptyMap(),
        kotlincHost: Boolean = false,
        moduleSingletons: Boolean = false,
    ): Descriptor {
        require(!(ref.packageName == NES("scala") && ref.simpleName == NES("<repeated>"))) {
            "JvmDescriptors.descriptorOf: scala.<repeated> is a signature-only type and has no JVM descriptor; " +
                "use the parameter's own scala.Array mapping (real host) or Scala3TypeRef.SCALA_IMMUTABLE_SEQ " +
                "(facade forwarder) instead, got $ref"
        }
        val hostAliases = if (kotlincHost) KOTLINC_HOST_ALIASES else emptyMap()
        // Unless [moduleSingletons] asks for the Scala-visible shape, an emitted method names the object's own
        // class, the one kotlinc compiled the host code with: a module singleton (`X.type`) is pickled in the
        // TASTY, and its module-class descriptor is what scalac calls.
        val withObjects = if (moduleSingletons) ref else ref.withObjectsAsHostClasses()
        // kotlinc keeps a nullable value class over a primitive boxed, where scalac erases `X | Null` to Object.
        val erased = if (kotlincHost && withObjects.isNullableAnyVal) {
            (withObjects as Scala3TypeRef.TopLevel).copy(orNull = false)
        } else {
            withObjects
        }
        return erased.descriptor(typeParamBounds, hostAliases)
    }

    /**
     * Composes a JVM method descriptor from ordered [params] and [returnType]. [typeParamBounds]
     * is forwarded to every [descriptorOf] call, params and return type alike, defaulted to empty
     * for every existing caller. [kotlincHost] is forwarded the same way -- see [descriptorOf]'s own KDoc.
     */
    internal fun methodDescriptor(
        params: List<Scala3TypeRef>,
        returnType: Scala3TypeRef,
        typeParamBounds: Map<NonEmptyString, Scala3TypeRef> = emptyMap(),
        kotlincHost: Boolean = false,
        moduleSingletons: Boolean = false,
        unitAsBoxed: Boolean = false,
    ): Descriptor = Descriptor(
        params.joinToString("", "(", ")") {
            parameterDescriptor(it, typeParamBounds, kotlincHost, moduleSingletons, unitAsBoxed).toString()
        } +
            descriptorOf(returnType, typeParamBounds, kotlincHost, moduleSingletons),
    )

    /**
     * A parameter of type `Unit` is the `kotlin.Unit` object on the JVM, or `scala.runtime.BoxedUnit` where
     * [unitAsBoxed] asks for the shape scalac erases it to; `V` is valid only as a return type.
     */
    private fun parameterDescriptor(
        ref: Scala3TypeRef,
        typeParamBounds: Map<NonEmptyString, Scala3TypeRef>,
        kotlincHost: Boolean,
        moduleSingletons: Boolean,
        unitAsBoxed: Boolean,
    ): Descriptor {
        val descriptor = descriptorOf(ref, typeParamBounds, kotlincHost, moduleSingletons)
        return when {
            descriptor != VOID_DESCRIPTOR -> descriptor
            unitAsBoxed -> BOXED_UNIT_DESCRIPTOR
            else -> KOTLIN_UNIT_DESCRIPTOR
        }
    }

    /** `"I"` -> `"java/lang/Integer"`; null when [descriptor] is not primitive. */
    internal fun boxedInternalName(descriptor: Descriptor): JvmInternalName? = BOXED_INTERNAL_NAMES[descriptor]

    /** The `scala.runtime.BoxesRunTime` unbox method for a primitive [descriptor], or null. */
    internal fun boxesRunTimeUnboxMethod(descriptor: Descriptor): NonEmptyString? = UNBOX_METHODS[descriptor]
}
