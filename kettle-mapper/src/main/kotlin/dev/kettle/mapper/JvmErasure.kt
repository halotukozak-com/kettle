package dev.kettle.mapper

import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * JVM-erasure descriptor computation, used only for the erased-signature collision guard in
 * [KotlinToScala3Mapper.resolveDefaultOverloadCollisions].
 *
 * This is a **deliberate, documented duplicate** of `dev.kettle.emitter.classfile.JvmDescriptors` (like
 * `CaseClassRuntimeBacking`/`EnumRuntimeBacking`'s own duplicated `pushInt`), **not a visibility widening**:
 * `kettle-mapper`'s `build.gradle.kts` declares only `api(project(":kettle-model"))`, so
 * `kettle-tasty-emitter`'s copy is genuinely unreachable from here. The two must be kept in sync by hand —
 * any change to the erasure table below must be mirrored in
 * `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (`descriptorOf` /
 * `internalNameOf`) and vice versa.
 *
 * The algorithm mirrors `JvmDescriptors.descriptorOf` exactly: a type-parameter ref erases to its bound's
 * raw erasure when a `typeParamBounds` map names it, else to `Ljava/lang/Object;`; an
 * owner-qualified (nested) ref erases to `L<Owner$Inner>;`; the nine primitives and five reference aliases
 * are written literally; `scala.Array[T]` keeps its single element type (`[` + element descriptor); every
 * other applied type erases to its raw head's descriptor (the JVM drops generic type arguments).
 *
 * [overloadKey] deliberately keeps the empty-map default -- speculatively widening it is an
 * anti-pattern to avoid.
 *
 * This table models the facade's own overload identity, which is always scalac-side, so
 * `kettle-tasty-emitter`'s own kotlinc host-only mapping (`scala.Nothing` -> `java.lang.Void`, reached only
 * through its own `kotlincHost` flag) is deliberately NOT mirrored here -- `ErasureTableAgreementTest`
 * (kettle-tasty-emitter) pins that the two tables still agree on every row they DO share.
 */
internal object JvmErasure {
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

    /** The JVM internal name of [ref], recursing through the [Scala3TypeRef.owner] chain and `$`-joining. */
    fun internalNameOf(ref: Scala3TypeRef): String {
        val aliasExpansion = ref.aliasExpansion
        val owner = ref.owner
        return when {
            aliasExpansion != null -> internalNameOf(aliasExpansion)
            owner != null -> internalNameOf(owner) + "$" + ref.simpleName
            ref.packageName.isEmpty() -> ref.simpleName
            else -> ref.packageName.replace('.', '/') + "/" + ref.simpleName
        }
    }

    /**
     * The exact JVM descriptor [ref] erases to.
     *
     * A BOUNDED type parameter erases to the raw erasure of the bound the caller supplies: the mapper's
     * `upperBound`, which puts a class bound first and otherwise keeps declaration order, matching kotlinc
     * (mirrors `JvmDescriptors.descriptorOf` exactly, including its non-recursion rule: the bound is
     * resolved with an EMPTY map, so [typeParamBounds] is never forwarded through that recursive call; an
     * `Array`'s own element type DOES get the caller's [typeParamBounds] forwarded, so a bounded vararg
     * element erases to its bound too).
     */
    val descriptorOf =
        DeepRecursiveFunction<Pair<Scala3TypeRef, Map<String, Scala3TypeRef>>, String> { (ref, typeParamBounds) ->
            val aliasExpansion = ref.aliasExpansion
            when {
                aliasExpansion != null -> {
                    callRecursive(aliasExpansion to typeParamBounds)
                }

                ref.isTypeParamRef -> {
                    typeParamBounds[ref.simpleName]?.let { callRecursive(it to emptyMap()) } ?: OBJECT_DESCRIPTOR
                }

                ref.isNested -> {
                    "L${internalNameOf(ref)};"
                }

                else -> {
                    PRIMITIVES[ref.dottedName] ?: REFERENCE_ALIASES[ref.dottedName] ?: if (ref.isApplied) {
                        if (ref.simpleName == "Array") {
                            require(ref.typeArguments.size == 1) {
                                "JvmErasure.descriptorOf: scala.Array must carry exactly one type argument, got " +
                                    "${ref.typeArguments.size} for ${ref.dottedName}"
                            }
                            "[" + callRecursive(ref.typeArguments[0] to typeParamBounds)
                        } else {
                            callRecursive(ref.copy(typeArguments = emptyList()) to emptyMap())
                        }
                    } else {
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

    /** Name + erased parameter descriptors — the JVM's own overload identity. The RETURN type is
     *  deliberately excluded: the JVM permits two methods differing only in return type, but scalac will
     *  not let a consumer disambiguate them, and Kettle must not emit a pair a consumer cannot call. A
     *  suspend def's trailing `using` Continuation is a real JVM parameter and is included here too. */
    fun overloadKey(def: Scala3DefDef): String = def.name +
        (listOfNotNull(def.receiverParam) + def.contextParams + def.params + listOfNotNull(def.trailingUsingParam))
            .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
}
