package dev.kettle.model.scala3

import dev.kettle.model.scala3.JvmErasure.PRIMITIVES
import dev.kettle.model.scala3.JvmErasure.REFERENCE_ALIASES
import dev.kettle.util.callRecursive

/**
 * The JVM-erasure descriptor table shared by every module that turns a [Scala3TypeRef] into its exact
 * erased JVM descriptor or internal name (TASTY carries types by name; bytecode carries them by
 * descriptor). Lives in kettle-model -- upstream of both kettle-mapper (the facade's own overload
 * identity) and kettle-tasty-emitter (bytecode emission) -- so the two depend on ONE implementation
 * instead of two hand-synced copies.
 *
 * A Kotlin nested class (`Either.Left`) reaches a real descriptor position: its runtime backing needs the
 * real JVM name `Owner$Inner` (recursing through [Scala3TypeRef.owner]'s own chain), while a genuinely
 * non-JVM-representable owner-qualified ref (e.g. `scala.deriving.Mirror.Product`, which never has runtime
 * backing of its own) simply never gets passed here in practice; no separate discriminator distinguishes
 * the two cases, because BOTH resolve to the same `<Owner>$<Inner>` rendering, and only
 * [Scala3TypeRef]-producing call sites that genuinely need a JVM name pass one through. `Owner$Inner` is
 * simultaneously kotlinc's REAL nested-class JVM name and Scala's own object-member flatname -- the
 * coincidence the whole companion-object nested-class model rests on. An applied ref erases like the JVM
 * itself erases generics: `scala.Array[T]` keeps its element type as part of the descriptor (`[T`), every
 * other applied type (`Box[String]`) drops its type arguments and erases to its raw head's descriptor.
 *
 * A type-parameter ref erases to the caller-supplied bound's raw erasure when the caller supplies a
 * `typeParamBounds` map naming it, else to `Ljava/lang/Object;` (the default for every caller that does not
 * pass a map).
 */
object JvmErasure {
    const val OBJECT_DESCRIPTOR = "Ljava/lang/Object;"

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

    /** The JVM internal name of [ref], recursing through the [Scala3TypeRef.owner] chain and `$`-joining. */
    val internalNameOf = DeepRecursiveFunction<Scala3TypeRef, String> { ref ->
        when {
            ref.aliasExpansion != null -> callRecursive(ref.aliasExpansion)
            ref.owner != null -> callRecursive(ref.owner) + "$" + ref.simpleName
            ref.packageName.isEmpty() -> ref.simpleName
            else -> ref.packageName.replace('.', '/') + "/" + ref.simpleName
        }
    }

    /**
     * The exact JVM descriptor [ref] erases to.
     *
     * A BOUNDED type parameter erases to the raw erasure of the bound the caller supplies: the mapper's
     * `upperBound`, which puts a class bound first and otherwise keeps declaration order, matching kotlinc
     * (the bound is resolved with an EMPTY map, so [typeParamBounds] is never forwarded through that
     * recursive call; an `Array`'s own element type DOES get the caller's [typeParamBounds] forwarded, so a
     * bounded vararg element erases to its bound too).
     *
     * [hostAliases] is consulted FIRST, ahead of [PRIMITIVES]/[REFERENCE_ALIASES], at every leaf reached by
     * the recursion (the alias expansion, the type-param bound, the Array element, and the raw
     * applied-head fallback). Empty for every caller that does not pass one (kettle-mapper never does);
     * kettle-tasty-emitter's kotlinc-host erasure passes its own `scala.Nothing -> java.lang.Void` override
     * through it instead of carrying a second, separate copy of this whole table.
     */
    val descriptorOf = DeepRecursiveFunction<
        Triple<Scala3TypeRef, Map<String, Scala3TypeRef>, Map<String, String>>,
        String,
    > { (ref, typeParamBounds, hostAliases) ->
        when {
            ref.aliasExpansion != null -> {
                callRecursive(ref.aliasExpansion, typeParamBounds, hostAliases)
            }

            ref.isTypeParamRef -> {
                typeParamBounds[ref.simpleName]?.let { callRecursive(it, emptyMap(), hostAliases) }
                    ?: OBJECT_DESCRIPTOR
            }

            ref.isNested -> {
                "L${internalNameOf.callRecursive(ref)};"
            }

            else -> {
                hostAliases[ref.dottedName] ?: PRIMITIVES[ref.dottedName] ?: REFERENCE_ALIASES[ref.dottedName]
                    ?: when {
                        ref.isApplied && ref.simpleName == "Array" -> {
                            require(ref.typeArguments.size == 1) {
                                "JvmErasure.descriptorOf: scala.Array must carry exactly one type " +
                                    "argument, got ${ref.typeArguments.size} for ${ref.dottedName}"
                            }
                            "[" + callRecursive(ref.typeArguments[0], typeParamBounds, hostAliases)
                        }

                        ref.isApplied -> {
                            callRecursive(ref.copy(typeArguments = []), emptyMap(), hostAliases)
                        }

                        else -> {
                            val internalPackage = if (ref.packageName.isEmpty()) {
                                ""
                            } else {
                                ref.packageName.replace('.', '/') +
                                    "/"
                            }
                            "L$internalPackage${ref.simpleName};"
                        }
                    }
            }
        }
    }
}
