package halotukozak.kettle.model.scala3

import halotukozak.kettle.model.scala3.JvmErasure.PRIMITIVES
import halotukozak.kettle.model.scala3.JvmErasure.REFERENCE_ALIASES
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replace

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
public object JvmErasure {
    /** `Scala3TypeRef.dottedName` -> one-letter primitive descriptor. Written literally, not derived. */
    private val PRIMITIVES: Map<NonEmptyString, Descriptor> = listOf(
        "scala.Int" to "I",
        "scala.Long" to "J",
        "scala.Short" to "S",
        "scala.Byte" to "B",
        "scala.Boolean" to "Z",
        "scala.Char" to "C",
        "scala.Float" to "F",
        "scala.Double" to "D",
        "scala.Unit" to "V",
    ).associate { [key, value] -> NES(key) to Descriptor(value) }

    /** `Scala3TypeRef.dottedName` -> reference-descriptor alias, for names that are not their own class. */
    private val REFERENCE_ALIASES: Map<NonEmptyString, Descriptor> = mapOf(
        "scala.Any" to JvmTypes.OBJECT_DESCRIPTOR,
        "scala.AnyRef" to JvmTypes.OBJECT_DESCRIPTOR,
        "java.lang.Object" to JvmTypes.OBJECT_DESCRIPTOR,
        "scala.Nothing" to JvmTypes.SCALA_NOTHING_DESCRIPTOR,
        "scala.Null" to JvmTypes.SCALA_NULL_DESCRIPTOR,
    ).mapKeys { NES(it.key) }

    private val internalNameOfFunction: DeepRecursiveFunction<Scala3TypeRef, JvmInternalName> =
        DeepRecursiveFunction { ref ->
            when (ref) {
                is Scala3TypeRef.Alias -> callRecursive(ref.aliasExpansion)

                is Scala3TypeRef.EmptyPackageAlias -> callRecursive(ref.aliasExpansion)

                is Scala3TypeRef.EmptyPackageTopLevel -> JvmInternalName(ref.simpleName.toString())

                is Scala3TypeRef.Nested -> {
                    val simpleNames = mutableListOf<String>()
                    var outermost: Scala3TypeRef = ref
                    while (outermost is Scala3TypeRef.Nested) {
                        simpleNames += outermost.simpleName.toString()
                        outermost = outermost.owner
                    }

                    val joined = StringBuilder(callRecursive(outermost).toString())
                    for (simpleName in simpleNames.asReversed()) joined.append('$').append(simpleName)
                    JvmInternalName(joined.toString())
                }

                is Scala3TypeRef.TypeParam -> JvmInternalName(ref.simpleName.toString())

                is Scala3TypeRef.BoundedWildcard -> callRecursive(ref.upperBound)

                is Scala3TypeRef.ModuleSingleton -> {
                    val name = callRecursive(ref.objectRef)
                    if (ref.isScalaModule) JvmInternalName("$name$") else name
                }

                is Scala3TypeRef.TopLevel ->
                    JvmInternalName("${ref.packageName.replace('.', '/')}/${ref.simpleName}")
            }
        }

    /** The JVM internal name of `ref`, recursing through the [Scala3TypeRef.owner] chain and `$`-joining. */
    public fun internalNameOf(ref: Scala3TypeRef): JvmInternalName = internalNameOfFunction(ref)

    /**
     * The exact JVM descriptor `ref` erases to.
     *
     * A BOUNDED type parameter erases to the raw erasure of the bound the caller supplies: the mapper's
     * `upperBound`, which puts a class bound first and otherwise keeps declaration order, matching kotlinc
     * (the bound is resolved with the remaining bounds, so `S : T` with `T : Number?` erases to `Number`; an
     * `Array`'s own element type gets the caller's `typeParamBounds` forwarded too, so a bounded vararg element
     * erases to its bound as well).
     *
     * `hostAliases` is consulted FIRST, ahead of [PRIMITIVES]/[REFERENCE_ALIASES], at every leaf reached by
     * the recursion (the alias expansion, the type-param bound, the Array element, and the raw
     * applied-head fallback). Empty for every caller that does not pass one (kettle-mapper never does);
     * kettle-tasty-emitter's kotlinc-host erasure passes its own `scala.Nothing -> java.lang.Void` override
     * through it instead of carrying a second, separate copy of this whole table.
     */
    private val descriptorOfFunction: DeepRecursiveFunction3<
        Scala3TypeRef,
        Map<NonEmptyString, Scala3TypeRef>,
        Map<NonEmptyString, Descriptor>,
        Descriptor,
    > = DeepRecursiveFunction3 { [ref, typeParamBounds, hostAliases] ->
        when (ref) {
            is Scala3TypeRef.Alias -> callRecursive(ref.aliasExpansion, typeParamBounds, hostAliases)

            is Scala3TypeRef.EmptyPackageAlias -> callRecursive(ref.aliasExpansion, typeParamBounds, hostAliases)

            is Scala3TypeRef.EmptyPackageTopLevel ->
                if (ref.isApplied) {
                    callRecursive(ref.withTypeArguments([]), emptyMap(), hostAliases)
                } else {
                    Descriptor("L${ref.simpleName};")
                }

            is Scala3TypeRef.TypeParam ->
                typeParamBounds[ref.simpleName]?.let {
                    callRecursive(it, typeParamBounds - ref.simpleName, hostAliases)
                }
                    ?: JvmTypes.OBJECT_DESCRIPTOR

            is Scala3TypeRef.Nested -> internalNameOfFunction.callRecursive(ref).asDescriptor()

            is Scala3TypeRef.BoundedWildcard -> callRecursive(ref.upperBound, typeParamBounds, hostAliases)

            // The module class of the object: what scalac erases `X.type` to. The host code kotlinc compiled
            // names the object's own class instead; see [Scala3TypeRef.withObjectsAsHostClasses].
            is Scala3TypeRef.ModuleSingleton -> internalNameOfFunction.callRecursive(ref).asDescriptor()

            is Scala3TypeRef.TopLevel ->
                ref.valueErasure?.let { callRecursive(it, typeParamBounds, hostAliases) }
                    ?: JvmTypes.OBJECT_DESCRIPTOR.takeIf { ref.orNull }
                    ?: hostAliases[ref.dottedName] ?: PRIMITIVES[ref.dottedName] ?: REFERENCE_ALIASES[ref.dottedName]
                    ?: when {
                        ref.isApplied && ref.isScalaArray -> {
                            require(ref.typeArguments.size == 1) {
                                "JvmErasure.descriptorOf: scala.Array must carry exactly one type " +
                                    "argument, got ${ref.typeArguments.size} for ${ref.dottedName}"
                            }
                            Descriptor("[${callRecursive(ref.typeArguments[0], typeParamBounds, hostAliases)}")
                        }

                        ref.isApplied -> callRecursive(ref.withTypeArguments([]), emptyMap(), hostAliases)

                        else -> {
                            val internalPackage = ref.packageName.toString().replace('.', '/') + "/"
                            Descriptor("L$internalPackage${ref.simpleName};")
                        }
                    }
        }
    }

    public fun Scala3TypeRef.descriptor(
        typeParamBounds: Map<NonEmptyString, Scala3TypeRef> = emptyMap(),
        hostAliases: Map<NonEmptyString, Descriptor> = emptyMap(),
    ): Descriptor = descriptorOfFunction(this, typeParamBounds, hostAliases)
}
