package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3TypeRef

/**
 * The erasure table: turns any [Scala3TypeRef] Kettle can pickle into the exact JVM descriptor its
 * erasure uses. TASTY carries types by name; bytecode carries them by descriptor — Kettle has never
 * needed this translation before [ClassFileEditor] and [RuntimeBackingSpec] existed.
 *
 * Guard rails are deliberately loud: an owner-qualified ref (`Mirror.Product`) reaching a descriptor
 * position means a caller bug, not a shape to silently erase. An applied ref (08-06) erases like the JVM
 * itself erases generics: `scala.Array[T]` keeps its element type as part of the descriptor (`[T`), every
 * other applied type (`Box[String]`) drops its type arguments and erases to its raw head's descriptor.
 */
object JvmDescriptors {
    private const val OBJECT_DESCRIPTOR = "Ljava/lang/Object;"

    /** `Scala3TypeRef.dottedName` -> one-letter primitive descriptor. Written literally, not derived. */
    private val PRIMITIVES: Map<String, String> =
        mapOf(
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
    private val REFERENCE_ALIASES: Map<String, String> =
        mapOf(
            "scala.Any" to OBJECT_DESCRIPTOR,
            "scala.AnyRef" to OBJECT_DESCRIPTOR,
            "java.lang.Object" to OBJECT_DESCRIPTOR,
            "scala.Nothing" to "Lscala/runtime/Nothing$;",
            "scala.Null" to "Lscala/runtime/Null$;",
        )

    private val UNBOX_METHODS: Map<String, String> =
        mapOf(
            "Z" to "unboxToBoolean",
            "B" to "unboxToByte",
            "C" to "unboxToChar",
            "S" to "unboxToShort",
            "I" to "unboxToInt",
            "J" to "unboxToLong",
            "F" to "unboxToFloat",
            "D" to "unboxToDouble",
        )

    private val BOXED_INTERNAL_NAMES: Map<String, String> =
        mapOf(
            "Z" to "java/lang/Boolean",
            "B" to "java/lang/Byte",
            "C" to "java/lang/Character",
            "S" to "java/lang/Short",
            "I" to "java/lang/Integer",
            "J" to "java/lang/Long",
            "F" to "java/lang/Float",
            "D" to "java/lang/Double",
        )

    /** The JVM internal name of [ref], e.g. `kettle/sample/Point`. Never called for a type-param ref. */
    fun internalNameOf(ref: Scala3TypeRef): String {
        require(!ref.isNested) { "internalNameOf: owner-qualified ref ${ref.dottedName} has no internal name" }
        return if (ref.packageName.isEmpty()) {
            ref.simpleName
        } else {
            ref.packageName.replace(
                '.',
                '/',
            ) + "/" + ref.simpleName
        }
    }

    /** The exact JVM descriptor [ref] erases to. See the file KDoc for the guard rails. */
    fun descriptorOf(ref: Scala3TypeRef): String {
        require(!ref.isNested) {
            "JvmDescriptors.descriptorOf: owner-qualified ref ${ref.dottedName} can never reach a descriptor position"
        }
        if (ref.isTypeParamRef) return OBJECT_DESCRIPTOR

        PRIMITIVES[ref.dottedName]?.let { return it }
        REFERENCE_ALIASES[ref.dottedName]?.let { return it }

        if (ref.isApplied) {
            if (ref.simpleName == "Array") {
                require(ref.typeArguments.size == 1) {
                    "JvmDescriptors.descriptorOf: scala.Array must carry exactly one type argument, got " +
                        "${ref.typeArguments.size} for ${ref.dottedName}"
                }
                return "[" + descriptorOf(ref.typeArguments[0])
            }
            // 08-06: an ordinary applied type (Box<String>, Either<A, B>) is now representable
            // (Scala3TypeMapping maps type arguments recursively). The JVM erases an ordinary generic
            // type by dropping its type arguments entirely -- unlike Array, whose element type is part
            // of its own descriptor -- so the erased descriptor is just the raw (unapplied) head's.
            return descriptorOf(ref.copy(typeArguments = emptyList()))
        }

        val internalPackage = if (ref.packageName.isEmpty()) "" else ref.packageName.replace('.', '/') + "/"
        return "L$internalPackage${ref.simpleName};"
    }

    /** Composes a JVM method descriptor from ordered [params] and [returnType]. */
    fun methodDescriptor(
        params: List<Scala3TypeRef>,
        returnType: Scala3TypeRef,
    ): String = params.joinToString("", "(", ")") { descriptorOf(it) } + descriptorOf(returnType)

    /** True when [descriptor] is one of the nine one-letter primitive descriptors. */
    fun isPrimitive(descriptor: String): Boolean = descriptor.length == 1 && descriptor in PRIMITIVE_LETTERS

    /** `"I"` -> `"java/lang/Integer"`; null when [descriptor] is not primitive. */
    fun boxedInternalName(descriptor: String): String? = BOXED_INTERNAL_NAMES[descriptor]

    /** The `scala.runtime.BoxesRunTime` unbox method for a primitive [descriptor], or null. */
    fun boxesRunTimeUnboxMethod(descriptor: String): String? = UNBOX_METHODS[descriptor]

    private val PRIMITIVE_LETTERS = setOf("I", "J", "S", "B", "Z", "C", "F", "D", "V")
}
