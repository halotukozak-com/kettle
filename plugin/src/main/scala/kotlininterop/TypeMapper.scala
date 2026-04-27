package kotlininterop

import scala.meta.*
import scala.collection.mutable

object TypeMapper:

  private val kotlinPrimitives = Set(
    "kotlin/Int",
    "kotlin/Long",
    "kotlin/Short",
    "kotlin/Byte",
    "kotlin/Float",
    "kotlin/Double",
    "kotlin/Boolean",
    "kotlin/Char",
  )

  private val NullType: Type = Type.Name("Null")

  private def boxedType(name: String): Type = parseFqn(name match
    case "kotlin/Int" => "java.lang.Integer"
    case "kotlin/Long" => "java.lang.Long"
    case "kotlin/Short" => "java.lang.Short"
    case "kotlin/Byte" => "java.lang.Byte"
    case "kotlin/Float" => "java.lang.Float"
    case "kotlin/Double" => "java.lang.Double"
    case "kotlin/Boolean" => "java.lang.Boolean"
    case "kotlin/Char" => "java.lang.Character"
    case _ => "Any")

  /** Map a Kotlin type to a scalameta Type tree */
  def toScalaType(kt: KotlinType): Type =
    val base =
      if kt.isFunctionType then mapFunctionType(kt)
      else
        val cls = mapClassName(kt.className)
        if kt.arguments.isEmpty then cls
        else
          val args = kt.arguments.map(mapTypeArg)
          Type.Apply(cls, Type.ArgClause(args))
    if kt.isNullable then
      val nullableBase = if kotlinPrimitives.contains(kt.className) then boxedType(kt.className) else base
      Type.ApplyInfix(nullableBase, Type.Name("|"), NullType)
    else base

  /**
   * Map a Kotlin type with primitives boxed in generic positions.
   * Use this for return types and params of array extension methods
   * where JVM uses boxed types (e.g. List<Integer> not List<int>).
   */
  def toScalaTypeBoxed(kt: KotlinType): Type =
    val base =
      if kt.isFunctionType then mapFunctionType(kt)
      else
        val cls = mapClassName(kt.className)
        if kt.arguments.isEmpty then cls
        else
          val args = kt.arguments.map(mapTypeArgBoxed)
          Type.Apply(cls, Type.ArgClause(args))
    if kt.isNullable then
      val nullableBase = if kotlinPrimitives.contains(kt.className) then boxedType(kt.className) else base
      Type.ApplyInfix(nullableBase, Type.Name("|"), NullType)
    else base

  def toScalaBoxed(kt: KotlinType): String = toScalaTypeBoxed(kt).syntax

  private def mapTypeArgBoxed(arg: KotlinTypeArg): Type =
    arg.argType match
      case None => "?".parse[Type].get
      case Some(t) =>
        // Box primitives when they appear as type arguments (JVM erasure)
        val mapped =
          if kotlinPrimitives.contains(t.className) && !t.isFunctionType then boxedType(t.className)
          else toScalaTypeBoxed(t) // recurse for nested generics
        arg.variance match
          case TypeVariance.Invariant => mapped
          case TypeVariance.Out => s"? <: ${mapped.syntax}".parse[Type].get
          case TypeVariance.In => s"? >: ${mapped.syntax}".parse[Type].get

  /**
   * Render a Kotlin type as "T | Null" for nullable receiver extension blocks.
   * Uses the base (non-nullable) Scala type with "| Null" appended.
   * Primitives are boxed (Int -> java.lang.Integer | Null) since JVM nullable primitives
   * are always boxed.
   * The isNullable flag on kt is ignored — the caller decides when to use nullable rendering.
   */
  def toScalaNullable(kt: KotlinType): String =
    val baseType =
      if kotlinPrimitives.contains(kt.className) then boxedType(kt.className).syntax
      else mapClassName(kt.className).syntax
    s"$baseType | Null"

  /** String convenience */
  def toScala(kt: KotlinType): String = toScalaType(kt).syntax

  // ── Class name mapping ─────────────────────────────────────

  private val inlineClassScalaNames: mutable.Map[String, String] = mutable.Map.empty

  def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
    for ic <- classes do inlineClassScalaNames(ic.className) = ic.className.replace('/', '.')

  def isInlineClass(className: String): Boolean = inlineClassScalaNames.contains(className)

  private val classNameMap: Map[String, String] = Map(
    "kotlin/String" -> "String",
    "kotlin/Int" -> "Int",
    "kotlin/Long" -> "Long",
    "kotlin/Short" -> "Short",
    "kotlin/Byte" -> "Byte",
    "kotlin/Float" -> "Float",
    "kotlin/Double" -> "Double",
    "kotlin/Boolean" -> "Boolean",
    "kotlin/Char" -> "Char",
    "kotlin/Any" -> "Any",
    "kotlin/Unit" -> "scala.Unit",
    "kotlin/Nothing" -> "Nothing",
    "kotlin/CharSequence" -> "CharSequence",
    "kotlin/Number" -> "Number",
    "kotlin/Comparable" -> "Comparable",
    "kotlin/CharArray" -> "Array[Char]",
    "kotlin/IntArray" -> "Array[Int]",
    "kotlin/LongArray" -> "Array[Long]",
    "kotlin/ByteArray" -> "Array[Byte]",
    "kotlin/ShortArray" -> "Array[Short]",
    "kotlin/FloatArray" -> "Array[Float]",
    "kotlin/DoubleArray" -> "Array[Double]",
    "kotlin/BooleanArray" -> "Array[Boolean]",
    "kotlin/Array" -> "Array",
    // kotlin/collections/* and kotlin/{Throwable,Exception,Error} are handled by deriveCollectionMapping.
    // Arrow NEL fix (NEL-01): ListIterator/MutableListIterator both derive to java.util.ListIterator via the rule.
    "kotlin/RuntimeException" -> "java.lang.RuntimeException",
    "kotlin/text/Regex" -> "kotlin.text.Regex",
    "kotlin/Pair" -> "kotlin.Pair",
    "kotlin/sequences/Sequence" -> "kotlin.sequences.Sequence",
    "kotlin/ranges/IntRange" -> "kotlin.ranges.IntRange",
    "kotlin/text/MatchResult" -> "kotlin.text.MatchResult",
  )

  // Derives the Scala/Java type name for the known JVM-backed kotlin/collections/X types
  // and kotlin/{Throwable,Exception,Error}.
  // Returns None for everything else, preserving classNameMap as the primary source of truth.
  //
  // Rule:
  //   kotlin/collections/X (where X is a known JVM-equivalent) →
  //     strip prefix, strip leading "Mutable", prepend java.util.
  //     (exception: Iterable → java.lang.Iterable, not java.util.Iterable)
  //   kotlin/Throwable | kotlin/Exception | kotlin/Error → java.lang.X
  //
  // Note: only types with direct JVM equivalents are covered; others (e.g. Grouping) fall
  // through to the default dotted-name fallback in mapClassName.
  private val jvmCollectionNames: Set[String] = Set(
    "List",
    "Set",
    "Map",
    "Iterable",
    "Collection",
    "Iterator",
    "ListIterator",
    "Map.Entry",
  )

  private def deriveCollectionMapping(klass: String): Option[String] =
    if klass.startsWith("kotlin/collections/") then
      val rest = klass.stripPrefix("kotlin/collections/").stripPrefix("Mutable")
      if jvmCollectionNames.contains(rest) then
        val pkg = if rest == "Iterable" then "java.lang" else "java.util"
        Some(s"$pkg.$rest")
      else None
    else if klass == "kotlin/Throwable" || klass == "kotlin/Exception" || klass == "kotlin/Error" then
      Some(s"java.lang.${klass.stripPrefix("kotlin/")}")
    else None

  private def mapClassName(name: String): Type =
    if name.startsWith("__TP__") then Type.Name(name.stripPrefix("__TP__")) // type parameter: T, R, etc.
    else
      val mapped = inlineClassScalaNames
        .get(name)
        .orElse(classNameMap.get(name))
        .orElse(deriveCollectionMapping(name))
        .getOrElse(name.replace('/', '.'))
      parseFqn(mapped)

  def parseFqn(fqn: String): Type =
    fqn.parse[Type].getOrElse(Type.Name(fqn))

  // ── Type arguments ─────────────────────────────────────────

  private def mapTypeArg(arg: KotlinTypeArg): Type =
    arg.argType match
      case None =>
        "?".parse[Type].get
      case Some(t) =>
        val mapped = toScalaType(t)
        arg.variance match
          case TypeVariance.Invariant => mapped
          case TypeVariance.Out => s"? <: ${mapped.syntax}".parse[Type].get
          case TypeVariance.In => s"? >: ${mapped.syntax}".parse[Type].get

  // ── Function types ─────────────────────────────────────────

  private def mapFunctionType(kt: KotlinType): Type =
    val retType = kt.functionReturnType.map(toScalaType).getOrElse(Type.Name("Unit"))
    val paramTypes = kt.functionParamTypes.map(toScalaType)

    if kt.isExtensionFunctionType then
      val receiver = kt.receiverType.map(toScalaType).getOrElse(Type.Name("Any"))
      if paramTypes.isEmpty then Type.ContextFunction(Type.FuncParamClause(List(receiver)), retType)
      else Type.Function(Type.FuncParamClause(receiver :: paramTypes), retType)
    else Type.Function(Type.FuncParamClause(paramTypes), retType)

  // ── Legacy string helper ───────────────────────────────────

  def jvmToScalaClass(jvmName: String): String =
    "_root_." + jvmName.replace('/', '.').replace('$', '.')
