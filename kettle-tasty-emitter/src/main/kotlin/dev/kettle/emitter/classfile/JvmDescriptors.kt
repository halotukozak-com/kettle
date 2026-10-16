package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.JvmDescriptors.OBJECT_DESCRIPTOR
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * The erasure table: turns any [Scala3TypeRef] Kettle can pickle into the exact JVM descriptor its
 * erasure uses. TASTY carries types by name; bytecode carries them by descriptor.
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
object JvmDescriptors {
    private const val OBJECT_DESCRIPTOR = "Ljava/lang/Object;"

    /** `Scala3TypeRef.dottedName` -> one-letter primitive descriptor. Written literally, not derived. */
    private val PRIMITIVES: Map<String, String> = mapOf(
        "scala.Int" to "I",
        "scala.Long" to "J",
        "scala.Short" to "S",
        "scala.Byte" to "B",
        "scala.Boolean" to "Z",
        "scala.Char" to "C",
        "scala.Float" to "F",
        "scala.Double" to "D",
        "scala.Unit" to "V",
    )

    /** `Scala3TypeRef.dottedName` -> reference-descriptor alias, for names that are not their own class. */
    private val REFERENCE_ALIASES: Map<String, String> = mapOf(
        "scala.Any" to OBJECT_DESCRIPTOR,
        "scala.AnyRef" to OBJECT_DESCRIPTOR,
        "java.lang.Object" to OBJECT_DESCRIPTOR,
        "scala.Nothing" to "Lscala/runtime/Nothing$;",
        "scala.Null" to "Lscala/runtime/Null$;",
    )

    /** kotlinc's own erasure where it differs from scalac's: a real compiled host method declares
     *  `java.lang.Void` for a `Nothing`-typed parameter or return, never `scala.runtime.Nothing$`. */
    private val KOTLINC_HOST_ALIASES: Map<String, String> = mapOf(
        "scala.Nothing" to "Ljava/lang/Void;",
    )

    private val UNBOX_METHODS: Map<String, String> = mapOf(
        "Z" to "unboxToBoolean",
        "B" to "unboxToByte",
        "C" to "unboxToChar",
        "S" to "unboxToShort",
        "I" to "unboxToInt",
        "J" to "unboxToLong",
        "F" to "unboxToFloat",
        "D" to "unboxToDouble",
    )

    private val BOXED_INTERNAL_NAMES: Map<String, String> = mapOf(
        "Z" to "java/lang/Boolean",
        "B" to "java/lang/Byte",
        "C" to "java/lang/Character",
        "S" to "java/lang/Short",
        "I" to "java/lang/Integer",
        "J" to "java/lang/Long",
        "F" to "java/lang/Float",
        "D" to "java/lang/Double",
    )

    /**
     * The JVM internal name of [ref], e.g. `kettle/sample/Point`. Never called for a type-param ref.
     *
     * A nested ref ([Scala3TypeRef.owner] non-null) recurses through the owner chain and `$`-joins, e.g.
     * `arrow/core/Either$Left` for `Either.Left`, or `arrow/core/Either$Left$Deeper` for a two-level chain
     * — byte-identical to kotlinc's own real nested-class JVM naming (see the file KDoc).
     */
    fun internalNameOf(ref: Scala3TypeRef): String {
        val aliasExpansion = ref.aliasExpansion
        val owner = ref.owner
        return when {
            aliasExpansion != null -> {
                internalNameOf(aliasExpansion)
            }

            owner != null -> {
                internalNameOf(owner) + "$" + ref.simpleName
            }

            ref.packageName.isEmpty() -> {
                ref.simpleName
            }

            else -> {
                ref.packageName.replace(
                    '.',
                    '/',
                ) + "/" + ref.simpleName
            }
        }
    }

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
     * [OBJECT_DESCRIPTOR]) -- do NOT pass [typeParamBounds] through that inner recursive call. An `Array`'s
     * own element type erases with the SAME [typeParamBounds] map the caller supplied, so a bounded vararg
     * element (`vararg T` where `T : Comparable<T>`) erases to its bound too, exactly as kotlinc does.
     *
     * [kotlincHost]: `false` (the default) computes scalac's own erasure; `true` computes the real
     * kotlinc-compiled host method's erasure instead, which differs from scalac's only for `scala.Nothing`
     * (see [KOTLINC_HOST_ALIASES]). The flag is forwarded through every recursive call -- the alias
     * expansion, the type-param bound lookup, the Array element, and the raw applied-head fallback -- so a
     * `Nothing` reached through any of those still erases to `java.lang.Void` in host mode.
     */
    fun descriptorOf(
        ref: Scala3TypeRef,
        typeParamBounds: Map<String, Scala3TypeRef> = emptyMap(),
        kotlincHost: Boolean = false,
    ): String {
        require(!(ref.packageName == "scala" && ref.simpleName == "<repeated>")) {
            "JvmDescriptors.descriptorOf: scala.<repeated> is a signature-only type and has no JVM descriptor; " +
                "use the parameter's own scala.Array mapping (real host) or Scala3TypeRef.SCALA_IMMUTABLE_SEQ " +
                "(facade forwarder) instead, got $ref"
        }
        val aliasExpansion = ref.aliasExpansion
        return when {
            // An alias-named ref (a use-site reference to a top-level type alias) erases through its
            // expansion -- the alias's own name never reaches a JVM descriptor.
            aliasExpansion != null -> {
                descriptorOf(aliasExpansion, typeParamBounds, kotlincHost)
            }

            ref.isTypeParamRef -> {
                typeParamBounds[ref.simpleName]?.let { descriptorOf(it, emptyMap(), kotlincHost) } ?: OBJECT_DESCRIPTOR
            }

            // A nested ref reaches a real descriptor position -- runtime backing for a Kotlin nested case
            // class (Either$Left) needs it. `internalNameOf` already recurses the owner chain.
            ref.isNested -> {
                "L${internalNameOf(ref)};"
            }

            else -> {
                (if (kotlincHost) KOTLINC_HOST_ALIASES[ref.dottedName] else null)
                    ?: PRIMITIVES[ref.dottedName] ?: REFERENCE_ALIASES[ref.dottedName] ?: if (ref.isApplied) {
                        if (ref.simpleName == "Array") {
                            require(ref.typeArguments.size == 1) {
                                "JvmDescriptors.descriptorOf: scala.Array must carry exactly one type argument, got " +
                                    "${ref.typeArguments.size} for ${ref.dottedName}"
                            }
                            "[" + descriptorOf(ref.typeArguments[0], typeParamBounds, kotlincHost)
                        } else {
                            // An ordinary applied type (Box<String>, Either<A, B>) erases by dropping its type
                            // arguments entirely -- unlike Array, whose element type is part of its own
                            // descriptor -- so the erased descriptor is just the raw (unapplied) head's.
                            descriptorOf(ref.copy(typeArguments = emptyList()), kotlincHost = kotlincHost)
                        }
                    } else {
                        val internalPackage =
                            if (ref.packageName.isEmpty()) "" else ref.packageName.replace('.', '/') + "/"
                        "L$internalPackage${ref.simpleName};"
                    }
            }
        }
    }

    /**
     * Composes a JVM method descriptor from ordered [params] and [returnType]. [typeParamBounds]
     * is forwarded to every [descriptorOf] call, params and return type alike, defaulted to empty
     * for every existing caller. [kotlincHost] is forwarded the same way -- see [descriptorOf]'s own KDoc.
     */
    fun methodDescriptor(
        params: List<Scala3TypeRef>,
        returnType: Scala3TypeRef,
        typeParamBounds: Map<String, Scala3TypeRef> = emptyMap(),
        kotlincHost: Boolean = false,
    ): String = params.joinToString("", "(", ")") { descriptorOf(it, typeParamBounds, kotlincHost) } +
        descriptorOf(returnType, typeParamBounds, kotlincHost)

    /** True when [descriptor] is one of the nine one-letter primitive descriptors. */
    fun isPrimitive(descriptor: String): Boolean = descriptor.length == 1 && descriptor in PRIMITIVE_LETTERS

    /** `"I"` -> `"java/lang/Integer"`; null when [descriptor] is not primitive. */
    fun boxedInternalName(descriptor: String): String? = BOXED_INTERNAL_NAMES[descriptor]

    /** The `scala.runtime.BoxesRunTime` unbox method for a primitive [descriptor], or null. */
    fun boxesRunTimeUnboxMethod(descriptor: String): String? = UNBOX_METHODS[descriptor]

    private val PRIMITIVE_LETTERS = setOf("I", "J", "S", "B", "Z", "C", "F", "D", "V")
}
