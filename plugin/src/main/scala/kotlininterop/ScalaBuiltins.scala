package kotlininterop

/**
 * Hardcoded set of (Scala receiver type, method name) pairs where a Kotlin extension
 * would shadow a Scala built-in. Keyed on MAPPED Scala type names (after TypeMapper),
 * not raw Kotlin class names.
 *
 * v2.1: Start conservative with AnyVal numeric conversion collisions.
 * Expand iteratively when new collisions surface in CompileTestFailure.
 */
object ScalaBuiltins:

  // Scala AnyVal numeric conversions — present on ALL numeric types
  private val anyValConversions = Set(
    "toInt",
    "toLong",
    "toByte",
    "toShort",
    "toFloat",
    "toDouble",
    "toChar",
  )

  // Scala numeric types that have the AnyVal conversion methods
  private val scalaNumericTypes = Set(
    "Int",
    "Long",
    "Byte",
    "Short",
    "Float",
    "Double",
    "Char",
  )

  // Object methods already handled by ObjectMethod filter — but include here for
  // receivers that map to Any (toString, hashCode, equals on all types)
  // Actually: ObjectMethod filter already handles these globally. Do NOT duplicate.
  // ScalaBuiltinShadow is specifically for type-specific collisions that ObjectMethod
  // does not cover (AnyVal conversion methods on numeric receivers).

  // The shadow set: (scalaReceiverType, methodName) pairs
  private val scalaBuiltinShadows: Set[(String, String)] =
    for
      receiverType <- scalaNumericTypes
      method <- anyValConversions
    yield (receiverType, method)

  /**
   * Check whether a Kotlin extension function would shadow a Scala built-in.
   * @param receiverScalaType The MAPPED Scala type of the receiver (e.g. "Int", not "kotlin/Int")
   * @param methodName The method name (e.g. "toInt")
   */
  def isScalaBuiltinShadow(receiverScalaType: String, methodName: String): Boolean =
    scalaBuiltinShadows.contains((receiverScalaType, methodName))
