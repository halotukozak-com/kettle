package kotlininterop

/**
 * Generates Scala 3 opaque type wrapper files from InlineClassInfo data.
 *
 * Output contract: generate returns Map[String, String] (fileName -> content),
 * following the same contract as SealedClassGenerator.generate.
 */
object WrapperGenerator:

  /** Result returned by WrapperGenerator.generate(), carrying all previously-@volatile data. */
  case class WrapperResult(
    wrapperFiles: Map[String, String],
    classesWithOpaqueWrapper: Set[String],
    conflictingClassProxyObjects: Map[String, String],
    conflictingClassUnderlyingTypes: Map[String, String],
    conflictingRelayObjectNames: List[String],
    inlineClassPropNames: Map[String, String],
  )

  object WrapperResult:
    val empty: WrapperResult =
      WrapperResult(Map.empty, Set.empty, Map.empty, Map.empty, Nil, Map.empty)

  /** Result returned by generateConflictingRelays(). */
  case class RelayResult(
    files: Map[String, String],
    relayObjectNames: List[String],
  )

  /**
   * Generate opaque type wrapper files for detected inline classes.
   * Returns Map[String, String] of (fileName -> content), following the
   * SealedClassGenerator.generate output contract.
   *
   * @param implMethods Map from JVM class name (e.g. "kotlin/time/Duration") to the list of
   *                    inline class member functions (those with -impl suffix). When non-empty,
   *                    the generated companion object includes reflection-based proxy methods so
   *                    that extension bodies referencing `Duration.isFinite-impl(rawValue)` compile
   *                    in both single-pass (sbt) and two-pass (CompileTestHarness) contexts.
   */
  def generate(
    inlineClasses: List[InlineClassInfo],
    implMethods: Map[String, List[KotlinExtensionFunction]] = Map.empty,
  ): WrapperResult =
    // Detect which inline classes have a conflicting classfile in the Kotlin stdlib (or other deps).
    // Kotlin inline class JVM files use a special encoding that the Scala compiler cannot parse.
    // When our Scala opaque type companion `object Duration` is defined in the same package as
    // the Kotlin `kotlin.time.Duration` class, the Scala compiler tries to load the Kotlin classfile
    // and fails with "class file broken (version 52.0)". To avoid this, we detect such conflicts
    // at generation time by trying to load the class via the current classloader and checking if
    // reflection raises an error. If the classfile is unreadable, we use a type alias fallback instead.
    val conflictingClasses: Set[String] = inlineClasses
      .filter: ic =>
        hasConflictingKotlinClassfile(ic.className)
      .map(_.className)
      .toSet

    val wrapperFilesLocal = inlineClasses
      .map: ic =>
        val content =
          if conflictingClasses.contains(ic.className) then
            renderConflictingWrapper(ic, implMethods.getOrElse(ic.className, Nil), conflictingClasses)
          else renderWrapper(ic, implMethods.getOrElse(ic.className, Nil))
        fileNameFor(ic) -> content
      .toMap
    // Compute all result fields as pure local vals
    val classesWithOpaqueWrapperLocal: Set[String] = inlineClasses
      .filterNot(ic => conflictingClasses.contains(ic.className))
      .map(_.className)
      .toSet
    val inlineClassPropNamesLocal: Map[String, String] = inlineClasses
      .map: ic =>
        ic.className -> ic.underlyingPropertyName
      .toMap
    val conflictingClassProxyObjectsLocal: Map[String, String] = inlineClasses
      .filter(ic => conflictingClasses.contains(ic.className))
      .map: ic =>
        val (scalaPackage, simpleName) = packageAndName(ic)
        ic.className -> s"$scalaPackage._${simpleName}Ops"
      .toMap
    val conflictingClassUnderlyingTypesLocal: Map[String, String] = inlineClasses
      .filter(ic => conflictingClasses.contains(ic.className))
      .map: ic =>
        ic.className -> TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
      .toMap
    WrapperResult(
      wrapperFiles = wrapperFilesLocal,
      classesWithOpaqueWrapper = classesWithOpaqueWrapperLocal,
      conflictingClassProxyObjects = conflictingClassProxyObjectsLocal,
      conflictingClassUnderlyingTypes = conflictingClassUnderlyingTypesLocal,
      conflictingRelayObjectNames = Nil,
      inlineClassPropNames = inlineClassPropNamesLocal,
    )

  /**
   * Generate "relay" files in `package kotlin.interop` for each conflicting inline class.
   * Each relay file defines extension methods on the UNDERLYING type (e.g. Long) and uses
   * embedded reflection calls without any source-level reference to the conflicting package
   * (e.g. `kotlin.time`). This allows test code to import `kotlin.interop._ktInterop.*`
   * and call e.g. `7_200_000_000_000L.toIsoString()` without triggering a scan of
   * `kotlin/time/` on the classpath.
   *
   * @param implMethodsByClass Map from JVM class name to impl methods (same as passed to generate())
   * @return Map of fileName -> content for relay files
   */
  def generateConflictingRelays(
    implMethodsByClass: Map[String, List[KotlinExtensionFunction]],
    wrapperResult: WrapperResult = WrapperResult.empty,
  ): RelayResult =
    // Method names already exported by kotlin._ktInterop.* for each underlying type.
    // Adding relay methods with these names would create export conflicts in kotlin_interop_all.
    // Arithmetic operators (plus, minus, times, div, rem, compareTo, and, or, xor, inv, shl, shr)
    // are NOT in this set — they don't conflict with the main kotlin extension file.
    val knownConflictingMethodNames: Set[String] = Set(
      "floorDiv",
      "floorMod",
      "mod",
      "rotateLeft",
      "rotateRight",
      "toBigDecimal",
      "toBigInteger",
      "countLeadingZeroBits",
      "countOneBits",
      "countTrailingZeroBits",
      "takeHighestOneBit",
      "takeLowestOneBit",
    )
    // Underlying types where adding relay operators is safe (unique, scalar, no cross-relay conflicts).
    // Long is excluded: shared by Duration and ULong. Array types are excluded (conflict with collections).
    val safeRelayOperatorUnderlyingTypes = Set("Int", "Byte", "Short")
    val underlyingTypeCount = wrapperResult.conflictingClassProxyObjects.keys
      .flatMap(cn => wrapperResult.conflictingClassUnderlyingTypes.get(cn))
      .groupBy(identity)
      .view
      .mapValues(_.size)
      .toMap

    val pairs: List[(String, String)] = wrapperResult.conflictingClassProxyObjects.keys.toList.flatMap: className =>
      val allFns = implMethodsByClass.getOrElse(className, Nil)
      // -impl methods: passed through isSafeForRelay (parameter/return types must be non-conflicting)
      val safeFns = allFns.filter(fn => fn.name.endsWith("-impl")).filter(fn => isSafeForRelayR(fn, wrapperResult))
      // Hash-mangled non-impl methods: add to relay for classes with unique scalar underlying types,
      // excluding names that conflict with kotlin._ktInterop.* exports.
      val underlyingType = wrapperResult.conflictingClassUnderlyingTypes.getOrElse(className, "")
      val isUnderlyingUnique = underlyingTypeCount.getOrElse(underlyingType, 0) == 1
      val mangledFns =
        if isUnderlyingUnique && safeRelayOperatorUnderlyingTypes.contains(underlyingType) then
          allFns
            .filter(fn => fn.name.contains("-") && !fn.name.endsWith("-impl"))
            .filter(fn => !knownConflictingMethodNames.contains(stripMangleSuffix(fn.name)))
            .filter(fn => isMangledSafeForRelayR(fn, wrapperResult))
        else Nil
      // Don't generate relay if no safe methods, OR if class name contains $ (lambda/inner class)
      if (safeFns.isEmpty && mangledFns.isEmpty) || className.contains("$") then None
      else
        val simpleName = className.replace('/', '.').split('.').last
        Some(renderConflictingRelayR(className, simpleName, safeFns, mangledFns, wrapperResult))
    // pairs: List[(fileKey, content)]
    val relayObjectNames: List[String] = pairs.flatMap: (fileKey, _) =>
      // fileKey: kotlin_interop_duration_relay.scala → base: duration → objFqn: kotlin.interop._durationInterop
      val base = fileKey.stripPrefix("kotlin_interop_").stripSuffix("_relay.scala")
      Option.when(base.nonEmpty)(s"kotlin.interop._${base}Interop")
    RelayResult(files = pairs.toMap, relayObjectNames = relayObjectNames)

  /**
   * Strip the hash-mangled suffix from a method name, leaving the base operator name.
   * E.g. "plus-WZ4Q5Ns" -> "plus", "compareTo-7apg3OU" -> "compareTo", "toByte-impl" -> "toByte-impl" (no change).
   */
  private def stripMangleSuffix(name: String): String =
    val i = name.indexOf('-')
    if i > 0 && !name.endsWith("-impl") then name.substring(0, i) else name

  private def resolveTypeForRelayR(t: KotlinType, wr: WrapperResult): String =
    wr.conflictingClassUnderlyingTypes.get(t.className) match
      case Some(underlying) => underlying
      case None => TypeMapper.toScala(t.copy(isNullable = false))

  private def isMangledSafeForRelayR(fn: KotlinExtensionFunction, wr: WrapperResult): Boolean =
    def isResolvedSafe(t: KotlinType): Boolean =
      if t.className.startsWith("__TP__") then false
      else if wr.conflictingClassProxyObjects.contains(t.className) then true
      else if t.isFunctionType then false
      else if t.className.startsWith("kotlin/") then safeKotlinTypesForRelay.contains(t.className)
      else t.arguments.flatMap(_.argType).forall(isResolvedSafe)
    isResolvedSafe(fn.returnType) && fn.parameters.forall(p => isResolvedSafe(p.paramType))

  // Kotlin primitive and universal types that are safe to reference in relay file signatures
  // (they either map to standard JVM types or are well-known Scala types).
  private val safeKotlinTypesForRelay: Set[String] = Set(
    "kotlin/String",
    "kotlin/Int",
    "kotlin/Long",
    "kotlin/Short",
    "kotlin/Byte",
    "kotlin/Float",
    "kotlin/Double",
    "kotlin/Boolean",
    "kotlin/Char",
    "kotlin/Any",
    "kotlin/Unit",
    "kotlin/Nothing",
    "kotlin/CharSequence",
    "kotlin/Number",
    "kotlin/Comparable",
  )

  /**
   * Check whether a KotlinType is safe to include in a relay file signature.
   * A type is safe if it's a function type, a known Kotlin primitive/universal type,
   * or a non-kotlin-package type (java.*, scala.*, etc.).
   * Types are UNSAFE if they:
   *  - reference a conflicting inline class (would trigger Kotlin stdlib classfile scan)
   *  - reference any kotlin-root-package type not in the safe set
   *    (these may reference Kotlin-specific classfiles)
   *  - contain an unbound type parameter (__TP__ prefix in className)
   */
  private def isSafeTypeForRelayR(t: KotlinType, wr: WrapperResult): Boolean =
    if t.isFunctionType then
      t.functionParamTypes.forall(isSafeTypeForRelayR(_, wr)) &&
      t.functionReturnType.forall(isSafeTypeForRelayR(_, wr)) && t.receiverType.forall(isSafeTypeForRelayR(_, wr))
    else if t.className.startsWith("__TP__") then false
    else if wr.conflictingClassProxyObjects.contains(t.className) then false
    else if t.className.startsWith("kotlin/") then safeKotlinTypesForRelay.contains(t.className)
    else t.arguments.flatMap(_.argType).forall(isSafeTypeForRelayR(_, wr))

  private def isSafeForRelayR(fn: KotlinExtensionFunction, wr: WrapperResult): Boolean =
    isSafeTypeForRelayR(fn.returnType, wr) && fn.parameters.forall(p => isSafeTypeForRelayR(p.paramType, wr))

  private def renderConflictingRelayR(
    className: String,
    simpleName: String,
    implFns: List[KotlinExtensionFunction],
    mangledFns: List[KotlinExtensionFunction] = Nil,
    wr: WrapperResult = WrapperResult.empty,
  ): (String, String) =
    renderConflictingRelay(className, simpleName, implFns, mangledFns, wr)

  private def renderConflictingRelay(
    className: String,
    simpleName: String,
    implFns: List[KotlinExtensionFunction],
    mangledFns: List[KotlinExtensionFunction] = Nil,
    wr: WrapperResult = WrapperResult.empty,
  ): (String, String) =
    val fqJvmClass = className.replace('/', '.') // e.g. "kotlin.time.Duration"
    val underlyingType = wr.conflictingClassUnderlyingTypes.getOrElse(className, "Long")
    val lowerName = simpleName.head.toLower + simpleName.tail // e.g. "duration"
    val relayObjName = s"_${lowerName}Interop"
    val relayHelperName = s"_${simpleName}Relay"
    val fileKey = s"kotlin_interop_${lowerName}_relay.scala"

    // Determine underlying kotlin type for primBoxed calls (receiver boxing)
    val underlyingKotlinType = underlyingType match
      case "Int" => "kotlin/Int"
      case "Long" => "kotlin/Long"
      case "Short" => "kotlin/Short"
      case "Byte" => "kotlin/Byte"
      case "Float" => "kotlin/Float"
      case "Double" => "kotlin/Double"
      case "Boolean" => "kotlin/Boolean"
      case "Char" => "kotlin/Char"
      case _ => "kotlin/Long" // fallback: AnyRef-like, no boxing needed

    // implFns are pre-filtered by generateConflictingRelays to only include -impl methods
    // whose parameter and return types do not reference conflicting classes.
    val implProxies = implFns
      .map: fn =>
        val jvmName = fn.name // e.g. "isNegative-impl"
        val scalaName = fn.name.stripSuffix("-impl") // e.g. "isNegative"
        val returnScala = TypeMapper.toScala(fn.returnType.copy(isNullable = false))
        val paramParts = scala.collection.mutable.ListBuffer.empty[String]
        paramParts += s"rawValue: $underlyingType"
        for p <- fn.parameters do
          val pScala = TypeMapper.toScala(p.paramType.copy(isNullable = false))
          paramParts += s"${p.name}: $pScala"
        val paramsDecl = paramParts.mkString(", ")
        val argParts = scala.collection.mutable.ListBuffer.empty[String]
        argParts += primBoxed("rawValue", underlyingKotlinType)
        for p <- fn.parameters do argParts += primBoxed(p.name, p.paramType.className)
        val argsInvoke = argParts.mkString(", ")
        val totalJvmParams = 1 + fn.parameters.size
        // setAccessible(true) is required: Kotlin inline class members are private static on JVM.
        val invokeCall =
          s"""{ val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get; _m.setAccessible(true); _m.invoke(null, $argsInvoke) }"""
        val cast = castInvoke(fn.returnType.className, returnScala, invokeCall)
        val proxyMethod = s"  def `$jvmName`($paramsDecl): $returnScala =\n    $cast"
        val extArgParts = scala.collection.mutable.ListBuffer.empty[String]
        extArgParts += "self"
        for p <- fn.parameters do extArgParts += p.name
        val extArgsStr = extArgParts.mkString(", ")
        val extParamDecls = fn.parameters
          .map: p =>
            val pScala = TypeMapper.toScala(p.paramType.copy(isNullable = false))
            s"${p.name}: $pScala"
          .mkString(", ")
        // Always emit () for the extension method parameter list, even if empty.
        // Zero-paren extension methods (def foo: T) can't be called with foo() in Scala 3.
        // Using def foo(): T ensures callers can write x.foo() which is the Kotlin idiom.
        val extParamsStr = s"($extParamDecls)"
        val extMethod = s"    def $scalaName$extParamsStr: $returnScala = $relayHelperName.`$jvmName`($extArgsStr)"
        (proxyMethod, extMethod)
      .unzip

    // Mangled non-impl methods: hash-mangled operators (e.g. plus-WZ4Q5Ns, compareTo-7apg3OU).
    // Conflicting class type parameters are replaced with their underlying Scala primitive types.
    // Only emit named Scala method (e.g. "plus") — symbolic aliases ("+") conflict with Int/Long built-ins.
    // Dedup: if multiple mangled variants map to the same stripped name + param types, keep first.
    val seenMangledSig = scala.collection.mutable.Set.empty[String]
    val mangledProxies = mangledFns
      .flatMap: fn =>
        val jvmName = fn.name // e.g. "plus-WZ4Q5Ns"
        val strippedName = stripMangleSuffix(jvmName) // e.g. "plus"
        val returnScala = resolveTypeForRelayR(fn.returnType, wr)
        val paramParts = scala.collection.mutable.ListBuffer.empty[String]
        paramParts += s"rawValue: $underlyingType"
        for p <- fn.parameters do
          val pScala = resolveTypeForRelayR(p.paramType, wr)
          paramParts += s"${p.name}: $pScala"
        val paramsDecl = paramParts.mkString(", ")
        // Dedup: skip if we've already emitted a method with this (strippedName, paramDecl) signature
        val dedupKey = s"$strippedName($paramsDecl): $returnScala"
        if seenMangledSig.contains(dedupKey) then None
        else
          seenMangledSig += dedupKey
          val argParts = scala.collection.mutable.ListBuffer.empty[String]
          // Receiver: primBoxed with the receiver's underlying kotlin type
          argParts += primBoxed("rawValue", underlyingKotlinType)
          // Parameters: primBoxed handles conflicting class names (kotlin/UInt, etc.) already
          for p <- fn.parameters do argParts += primBoxed(p.name, p.paramType.className)
          val argsInvoke = argParts.mkString(", ")
          val totalJvmParams = 1 + fn.parameters.size
          // setAccessible(true) is required: Kotlin inline class operators are private static on JVM.
          val invokeCall =
            s"""{ val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get; _m.setAccessible(true); _m.invoke(null, $argsInvoke) }"""
          // castInvoke handles conflicting class names directly (kotlin/UInt, kotlin/ULong, etc.)
          // passing fn.returnType.className works even when it's a conflicting class name.
          val cast = castInvoke(fn.returnType.className, returnScala, invokeCall)
          val proxyMethod = s"  def `$jvmName`($paramsDecl): $returnScala =\n    $cast"
          val extArgParts = scala.collection.mutable.ListBuffer.empty[String]
          extArgParts += "self"
          for p <- fn.parameters do extArgParts += p.name
          val extArgsStr = extArgParts.mkString(", ")
          val extParamDecls = fn.parameters
            .map: p =>
              val pScala = resolveTypeForRelayR(p.paramType, wr)
              s"${p.name}: $pScala"
            .mkString(", ")
          val extParamsStr = s"($extParamDecls)"
          // Named method only — symbolic aliases (+, -, etc.) conflict with Int/Long built-ins
          val extMethod = s"    def $strippedName$extParamsStr: $returnScala = $relayHelperName.`$jvmName`($extArgsStr)"
          Some((proxyMethod, extMethod))
      .unzip

    val allProxyMethods = implProxies._1 ++ mangledProxies._1
    val allExtMethods = implProxies._2 ++ mangledProxies._2

    val proxyBlock =
      s"""private object $relayHelperName:
  private lazy val _cls: java.lang.Class[?] = java.lang.Class.forName("$fqJvmClass")
${allProxyMethods.mkString("\n")}
"""

    val extBlock =
      s"""object $relayObjName:
  extension (self: $underlyingType) {
${allExtMethods.mkString("\n")}
  }
"""

    val content =
      s"""// Auto-generated: $simpleName extension relay (test-safe, no $fqJvmClass package reference)
// Extension methods on $underlyingType allow test code to call $simpleName methods without importing
// the ${fqJvmClass.substring(
          0,
          fqJvmClass.lastIndexOf('.'),
        )} package (which triggers loading the broken Kotlin stdlib classfile).
package kotlin.interop

$proxyBlock
$extBlock"""

    fileKey -> content

  /**
   * Generate "opaque-receiver operator relay" files in `package kotlin.interop` for UArray
   * inline classes (UByteArray, UIntArray, ULongArray, UShortArray).
   *
   * The existing `generateConflictingRelays` emits extensions on the *underlying* type
   * (e.g. `Array[Byte]`), which would shadow Scala built-in `Array[X].apply`/`update`.
   * This method emits a *separate* file with extensions on the opaque-type wrapper itself
   * (e.g. `_root_.kotlin.UByteArray`) so callers can write `arr(i)` and `arr(i) = v`
   * without colliding with the Scala built-in array operations.
   *
   * Only `get-*` and `set-*` mangled methods (not `-impl` methods) are processed.
   * Only classes present in `wrapperResult.conflictingClassProxyObjects` are considered.
   *
   * @param implMethodsByClass Map from JVM class name to impl methods (same as passed to generate())
   * @param wrapperResult      Result from generate() — provides the conflicting-class set
   * @return RelayResult with one file per UArray class that has get-/set- operator methods
   */
  def generateOpaqueOperatorRelays(
    implMethodsByClass: Map[String, List[KotlinExtensionFunction]],
    wrapperResult: WrapperResult,
  ): RelayResult =
    // Element-type mapping: opaque receiver FQN, element opaque FQN, unboxing cast suffix
    val elementMeta: Map[String, (String, String)] = Map(
      "kotlin/UByteArray"  -> ("_root_.kotlin.UByte",  ".asInstanceOf[java.lang.Byte].byteValue()"),
      "kotlin/UIntArray"   -> ("_root_.kotlin.UInt",   ".asInstanceOf[java.lang.Integer].intValue()"),
      "kotlin/ULongArray"  -> ("_root_.kotlin.ULong",  ".asInstanceOf[java.lang.Long].longValue()"),
      "kotlin/UShortArray" -> ("_root_.kotlin.UShort", ".asInstanceOf[java.lang.Short].shortValue()"),
    )

    // Phase 31 NULLARG-01..04: JVM-mangled contentEquals names for each UArray class.
    // Confirmed via `cellar get-external org.jetbrains.kotlin:kotlin-stdlib:2.1.20 kotlin.collections.unsigned.UArraysKt___UArraysKt`.
    // These are used both (a) when implMethodsByClass contains already-mangled synthetic fns (unit tests)
    // and (b) as a hardcoded fallback when only the metadata-level "contentEquals" name is present
    // (4-jar pipeline: MetadataReader returns Kotlin-metadata names, not JVM-mangled names).
    val ceqJvmNames: Map[String, String] = Map(
      "kotlin/UByteArray"  -> "contentEquals-kV0jMPg",
      "kotlin/UIntArray"   -> "contentEquals-KJPZfPQ",
      "kotlin/ULongArray"  -> "contentEquals-lec5QzE",
      "kotlin/UShortArray" -> "contentEquals-FGO6Aew",
    )

    // Process conflicting classes in deterministic order
    val pairs: List[(String, String)] =
      wrapperResult.conflictingClassProxyObjects.keys.toList.sorted.flatMap: className =>
        val allFns = implMethodsByClass.getOrElse(className, Nil)
        // Keep only get- / set- mangled operators (not -impl)
        val opFns = allFns.filter: fn =>
          (fn.name.startsWith("get-") || fn.name.startsWith("set-")) && !fn.name.endsWith("-impl")
        // Phase 31 NULLARG-01..04: contentEquals functions → null-aware extension block.
        // Accept both:
        //   (a) already-mangled names like "contentEquals-kV0jMPg" (unit-test synthetic fixtures)
        //   (b) metadata-level name "contentEquals" (real 4-jar pipeline: MetadataReader returns
        //       Kotlin-metadata names, not JVM-mangled names for extension functions)
        // In case (b), the hardcoded ceqJvmNames table provides the correct JVM mangled name.
        val hasCeq = ceqJvmNames.contains(className) &&
          allFns.exists(fn => fn.name == "contentEquals" || fn.name.startsWith("contentEquals-"))
        Option.when(opFns.nonEmpty || hasCeq):
          val fqJvmClass = className.replace('/', '.') // e.g. "kotlin.UByteArray"
          val simpleName = fqJvmClass.split('.').last  // e.g. "UByteArray"
          val lowerName = simpleName.head.toLower + simpleName.tail // e.g. "uByteArray"
          val fileKey = s"kotlin_interop_${lowerName}Ops_relay.scala"
          val objName = s"_${lowerName}OpsInterop"
          val (elemOpaque, _) = elementMeta.getOrElse(className, ("_root_." + fqJvmClass, ""))

          val underlyingComment = fqJvmClass match
            case "kotlin.UByteArray"  => "Array[Byte]"
            case "kotlin.UIntArray"   => "Array[Int]"
            case "kotlin.ULongArray"  => "Array[Long]"
            case "kotlin.UShortArray" => "Array[Short]"
            case _                    => "underlying"

          val extensionMethods = opFns.map: fn =>
            if fn.name.startsWith("get-") then
              val jvmName = fn.name
              val (retOpaque, castSuffix) = elementMeta.getOrElse(className, ("AnyRef", ""))
              s"""    def apply(i: Int): $retOpaque =
      { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == 2).get
        _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], i.asInstanceOf[AnyRef]) }$castSuffix"""
            else // set-
              val jvmName = fn.name
              val (paramOpaque, _) = elementMeta.getOrElse(className, ("AnyRef", ""))
              s"""    def update(i: Int, v: $paramOpaque): Unit =
      { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == 3).get
        _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], i.asInstanceOf[AnyRef], v.asInstanceOf[AnyRef]) }"""

          // Phase 31: null-aware contentEquals extensions (receiver: _root_.UXxxArray | Null).
          // Receiver MUST stay on the opaque wrapper (not Array[X] | Null) to avoid shadowing the
          // Phase 30 ArrayContentEqualsSyntax shims. Dispatches to the mangled JVM static via
          // reflection (same setAccessible pattern as Phase 29 get-/set- ops).
          // jvmName: prefer the already-mangled name from allFns (unit-test path), falling back to
          // the hardcoded ceqJvmNames table (pipeline path where MetadataReader gives Kotlin names).
          val ceqJvmName: Option[String] =
            allFns
              .find(fn => fn.name.startsWith("contentEquals-") && !fn.name.endsWith("-impl"))
              .map(_.name)
              .orElse(Option.when(hasCeq)(ceqJvmNames(className)))

          val nullableBlock =
            ceqJvmName match
              case None => ""
              case Some(jvmName) =>
                val ceqMethod =
                  s"""    def contentEquals(other: _root_.$fqJvmClass | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == 2).get
             _m.setAccessible(true)
             _m.invoke(null, self.asInstanceOf[AnyRef], other.asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue() }"""
                s"""  extension (self: _root_.$fqJvmClass | Null)
$ceqMethod
"""

          val nonNullBlock =
            if opFns.isEmpty then ""
            else
              s"""  extension (self: _root_.$fqJvmClass)
${extensionMethods.mkString("\n")}
"""

          val content =
            s"""// Auto-generated: $simpleName operator extensions on opaque receiver (Phase 29 + Phase 31)
// Extensions live on _root_.$fqJvmClass (the opaque wrapper), NOT on the underlying $underlyingComment.
// This avoids shadowing Scala built-in $underlyingComment.apply / update / contentEquals.
package kotlin.interop

object $objName:
  private lazy val _cls: java.lang.Class[?] = java.lang.Class.forName("$fqJvmClass")

$nonNullBlock$nullableBlock"""
          fileKey -> content

    val relayObjectNames: List[String] = pairs.map: (fileKey, _) =>
      val base = fileKey.stripPrefix("kotlin_interop_").stripSuffix("_relay.scala")
      s"kotlin.interop._${base}Interop"
    RelayResult(files = pairs.toMap, relayObjectNames = relayObjectNames)

  /**
   * Check if an inline class has a corresponding Kotlin stdlib classfile that causes the Scala 3
   * compiler to fail with "class file broken" errors. This specific failure occurs for Kotlin's
   * built-in inline/value classes (UByte, UInt, UShort, ULong, Duration, etc.) that use a special
   * JVM encoding incompatible with Scala 3's classfile reader.
   *
   * Third-party Kotlin library value classes (like Arrow's NonEmptyList) use different encoding
   * and do not cause this issue.
   *
   * Detection: only flag classes in the `kotlin` package itself (stdlib), which are the known
   * problem classes. Classes in `arrow.*`, `kotlinx.*` etc. are not affected.
   */
  private def hasConflictingKotlinClassfile(className: String): Boolean =
    // Only Kotlin stdlib classes (in "kotlin/*" packages) cause "class file broken" errors.
    // These use a special Kotlin-specific JVM class format that Scala 3 cannot parse.
    val isKotlinStdlib = className.startsWith("kotlin/") && !className.startsWith("kotlin/collections/") &&
      !className.startsWith("kotlin/sequences/") && !className.startsWith("kotlin/text/") &&
      !className.startsWith("kotlin/io/") && !className.startsWith("kotlin/jvm/") &&
      !className.startsWith("kotlin/ranges/") && !className.startsWith("kotlin/math/") &&
      !className.startsWith("kotlin/reflect/") && !className.startsWith("kotlin/internal/")
    if !isKotlinStdlib then return false
    // Result uses opaque type + companion directly — its classfile does not trigger the Scala 3
    // fatal scan issue that Duration and unsigned types do. Route it to renderWrapper instead.
    val nonConflictingKotlinClasses = Set("kotlin/Result")
    if nonConflictingKotlinClasses.contains(className) then return false
    // Verify the class actually exists on the classpath (not just hypothetically conflicting)
    val javaName = className.replace('/', '.')
    try
      val cls = Class.forName(javaName)
      val methods = cls.getDeclaredMethods
      val hasImplMethods = methods.exists(m => m.getName.endsWith("-impl"))
      hasImplMethods
    catch
      case _: ClassNotFoundException => false
      case _: Throwable => false

  /**
   * Generate a wrapper for inline classes whose JVM classfile conflicts with the Scala compiler.
   * Uses a type alias (not an opaque type) + a top-level factory function to avoid the
   * companion-object name collision that causes "class file broken" errors.
   *
   * Unlike a Scala companion object, a top-level def does NOT trigger the Scala compiler's
   * classfile lookup for the Kotlin stdlib class. The `-impl` proxy methods are placed in a
   * private object with a non-conflicting name (e.g. `_DurationOps`) for the same reason.
   *
   * CodeGenerator uses `conflictingClassProxyObjects` to dispatch -impl method calls to the
   * proxy object instead of the (non-existent) companion object.
   */
  private def renderConflictingWrapper(
    ic: InlineClassInfo,
    implFns: List[KotlinExtensionFunction],
    conflictingClasses: Set[String] = Set.empty,
  ): String =
    val (scalaPackage, simpleName) = packageAndName(ic)
    val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
    val propName = ic.underlyingPropertyName
    val fqJvmClass = ic.className.replace('/', '.') // e.g. "kotlin.time.Duration"
    val proxyObjName = s"_${simpleName}Ops"

    val header = s"// Auto-generated wrapper (type alias + factory) for Kotlin inline class $scalaPackage.$simpleName\n"
    val pkgDecl =
      s"// Uses type alias + top-level factory to avoid Scala compiler conflict with kotlin stdlib classfile.\npackage $scalaPackage\n\n"

    // Type alias: transparent everywhere (no opaque restriction)
    val typeAlias = s"type $simpleName = $underlyingScala\n\n"

    // Top-level factory function — does NOT create a Scala companion object,
    // so the Scala compiler never tries to load the conflicting Kotlin classfile.
    // IMPORTANT: No explicit return type annotation (e.g. no `: Duration`). Adding `: $simpleName`
    // would cause the Scala compiler to load the conflicting Kotlin stdlib classfile to verify the
    // type, resulting in "Cyclic reference involving class Duration". Without the annotation, the
    // compiler infers the return type as the underlying type (= $simpleName) without classfile lookup.
    val factoryFn = s"inline def $simpleName($propName: $underlyingScala) = $propName\n"

    // Private proxy object for reflection-based -impl method dispatch.
    // The non-conflicting name (e.g. _DurationOps) avoids triggering Kotlin classfile lookup.
    // Filter: exclude functions whose return type or parameter types cannot be safely referenced
    // as source-level Scala types. `isSafeForRelayR` checks that all referenced types are either
    // primitive Kotlin types or non-kotlin-package types. Types like `kotlin.ranges.UIntRange`
    // are NOT safe — they transitively reference conflicting unsigned inline classes (UInt)
    // and cause "Cyclic reference involving class UInt" errors in the Scala compiler.
    val partialWr = WrapperResult.empty.copy(conflictingClassProxyObjects = conflictingClasses.map(_ -> "").toMap)
    val safeImplFns = implFns.filter(fn => isSafeForRelayR(fn, partialWr))
    val proxyBlock: String =
      if safeImplFns.isEmpty then ""
      else
        val proxies = safeImplFns
          .map: fn =>
            val jvmName = fn.name // e.g. "isFinite-impl"
            val returnScala = TypeMapper.toScala(fn.returnType.copy(isNullable = false))
            // Parameter list: rawValue (underlying type) + explicit parameters.
            // For conflicting classes, the receiver IS the raw value (type alias = transparent),
            // so we name the first param `rawValue` directly.
            val paramParts = scala.collection.mutable.ListBuffer.empty[String]
            paramParts += s"rawValue: $underlyingScala"
            for p <- fn.parameters do
              val pScala = TypeMapper.toScala(p.paramType.copy(isNullable = false))
              paramParts += s"${p.name}: $pScala"
            val paramsDecl = paramParts.mkString(", ")
            val argParts = scala.collection.mutable.ListBuffer.empty[String]
            argParts += primBoxed("rawValue", ic.underlyingType.className)
            for p <- fn.parameters do argParts += primBoxed(p.name, p.paramType.className)
            val argsInvoke = argParts.mkString(", ")
            val totalJvmParams = 1 + fn.parameters.size
            val invokeCall =
              s"""_implClass.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get.invoke(null, $argsInvoke)"""
            val cast = castInvoke(fn.returnType.className, returnScala, invokeCall)
            s"""  def `$jvmName`($paramsDecl): $returnScala =
    $cast"""
          .mkString("\n")
        s"""private object $proxyObjName:
  private lazy val _implClass: java.lang.Class[?] = java.lang.Class.forName("$fqJvmClass")
$proxies
"""

    s"$header$pkgDecl$typeAlias$factoryFn$proxyBlock"

  /**
   * Generate type alias fallback content for when wrapper compilation fails.
   * Preserves the FQN so extension methods still compile with a named type.
   */
  def renderTypeAliasFallback(ic: InlineClassInfo): String =
    val (scalaPackage, simpleName) = packageAndName(ic)
    val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
    val tpDecl = if ic.typeParams.nonEmpty then s"[${ic.typeParams.mkString(", ")}]" else ""
    s"""|// Auto-generated type alias fallback for $scalaPackage.$simpleName
        |// (wrapper compilation failed - using type alias for named type preservation)
        |// Note: extensions referencing $simpleName in return position are removed by compile-test.
        |package $scalaPackage
        |
        |type $simpleName$tpDecl = $underlyingScala
        |""".stripMargin

  /**
   * Compute the output file name for an inline class wrapper.
   * Convention: package_ClassName_wrapper.scala (mirrors _extensions, _mirrors patterns).
   */
  def fileNameFor(ic: InlineClassInfo): String =
    ic.className.replace('/', '_') + "_wrapper.scala"

  private def renderWrapper(ic: InlineClassInfo, implFns: List[KotlinExtensionFunction]): String =
    val (scalaPackage, simpleName) = packageAndName(ic)
    val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
    val propName = ic.underlyingPropertyName
    val fqJvmClass = ic.className.replace('/', '.') // e.g. "kotlin.time.Duration"

    // Generic type parameter support: for inline classes like Result<T>, thread the type param
    // through the opaque type declaration, factory, and extension.
    val tpDecl = if ic.typeParams.nonEmpty then ic.typeParams.mkString("[", ", ", "]") else ""
    // For generic inline classes, the underlying type uses the type param (e.g. T | Null for Result<T>)
    val underlyingWithTp =
      if ic.typeParams.nonEmpty then TypeMapper.toScala(ic.underlyingType)
      else underlyingScala

    val header = s"// Auto-generated opaque type wrapper for Kotlin inline class $scalaPackage.$simpleName\n"
    val pkgDecl = s"package $scalaPackage\n\n"

    // Generate reflection-based proxy methods for inline class member functions (-impl suffix).
    // These proxy methods allow the generated extension bodies to call e.g.
    //   _root_.kotlin.time.Duration.`isFinite-impl`(self.rawValue)
    // through the Scala companion object, avoiding the Kotlin Java class name shadowing
    // issue that occurs during sbt single-pass source compilation.
    // setAccessible(true) is called before invoke to handle @InlineOnly (ACC_PRIVATE) methods.
    val proxyBlock: String =
      if implFns.isEmpty then ""
      else
        val proxies = implFns
          .map: fn =>
            val jvmName = fn.name // e.g. "isFinite-impl"
            val returnScala = TypeMapper.toScala(fn.returnType.copy(isNullable = false))
            // For generic wrappers, add [T] only if the method actually references the type param
            // in its return type or parameters. This avoids ambiguous overload errors when the
            // Kotlin classfile method (e.g. isSuccess-impl(Object): Boolean) is also on the classpath.
            def referencesTypeParam(t: kotlininterop.KotlinType): Boolean =
              t.className.startsWith("__TP__") || t.arguments.flatMap(_.argType).exists(referencesTypeParam)
            val usesTypeParam = ic.typeParams.nonEmpty &&
              (referencesTypeParam(fn.returnType) || fn.parameters.exists(p => referencesTypeParam(p.paramType)))
            val methodTpDecl = if usesTypeParam then tpDecl else ""
            val receiverType = if ic.typeParams.nonEmpty then underlyingWithTp else underlyingScala
            // Parameter list: propName (underlying type) + explicit parameters
            val paramParts = scala.collection.mutable.ListBuffer.empty[String]
            paramParts += s"$propName: $receiverType"
            for p <- fn.parameters do
              val pScala = TypeMapper.toScala(p.paramType.copy(isNullable = false))
              paramParts += s"${p.name}: $pScala"
            val paramsDecl = paramParts.mkString(", ")
            // Boxed argument list for Method.invoke (primitives must be boxed to AnyRef)
            val argParts = scala.collection.mutable.ListBuffer.empty[String]
            argParts += primBoxed(propName, ic.underlyingType.className)
            for p <- fn.parameters do argParts += primBoxed(p.name, p.paramType.className)
            val argsInvoke = argParts.mkString(", ")
            // Total JVM parameter count (receiver rawValue + explicit params)
            val totalJvmParams = 1 + fn.parameters.size
            // setAccessible(true) handles @InlineOnly (ACC_PRIVATE) methods like getOrNull-impl
            val invokeCall =
              s"""{ val _m = _implClass.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get; _m.setAccessible(true); _m.invoke(null, $argsInvoke) }"""
            val cast = castInvoke(fn.returnType.className, returnScala, invokeCall)
            s"""  def `$jvmName`$methodTpDecl($paramsDecl): $returnScala =
    $cast"""
          .mkString("\n")
        s"""  private lazy val _implClass: java.lang.Class[?] = java.lang.Class.forName("$fqJvmClass")
$proxies
"""

    // Phase 29: emit apply/update extensions for get-impl/set-impl operator-impl methods.
    // Delegates to the existing companion proxies (already in proxyBlock) — no new reflection.
    // NEL has only get-impl (immutable); caches have both. Cache set-impl returns V (not void)
    // — Scala update returns V to match the JVM contract.
    val operatorImplExtensions: String =
      val opFns = implFns.filter(fn => fn.name == "get-impl" || fn.name == "set-impl")
      val emissions = opFns.map: fn =>
        val isGet = fn.name == "get-impl"
        val scalaName = if isGet then "apply" else "update"
        val returnScala = TypeMapper.toScala(fn.returnType.copy(isNullable = false))
        val paramDecls = fn.parameters
          .map: p =>
            val pScala = TypeMapper.toScala(p.paramType.copy(isNullable = false))
            s"${p.name}: $pScala"
          .mkString(", ")
        val callArgs = ("self" :: fn.parameters.map(_.name)).mkString(", ")
        s"    def $scalaName($paramDecls): $returnScala = `${fn.name}`($callArgs)"
      emissions.mkString("\n")

    val body =
      val operatorBlock = if operatorImplExtensions.isEmpty then "" else "\n" + operatorImplExtensions
      s"""opaque type $simpleName$tpDecl = $underlyingWithTp
object $simpleName:
  inline def apply$tpDecl($propName: $underlyingWithTp): $simpleName$tpDecl = $propName
  extension $tpDecl(self: $simpleName$tpDecl)
    def $propName: $underlyingWithTp = self
    def toString: String = self.toString$operatorBlock
$proxyBlock"""
    s"$header$pkgDecl$body"

  /**
   * Box a primitive value to AnyRef for java.lang.reflect.Method.invoke.
   *  Kotlin stdlib inline classes (UInt, ULong, UByte, UShort, Duration) are type aliases
   *  for their underlying primitives and must be boxed the same way as those primitives.
   */
  private def primBoxed(name: String, className: String): String = className match
    case "kotlin/Long" | "kotlin/Int" | "kotlin/Short" | "kotlin/Byte" | "kotlin/Float" | "kotlin/Double" |
        "kotlin/Boolean" | "kotlin/Char" =>
      s"$name.asInstanceOf[AnyRef]"
    // Inline classes whose underlying type is a primitive: box as their underlying primitive type.
    // These are conflicting stdlib classes (type aliases) — the Scala value IS the underlying primitive.
    case "kotlin/UInt" => s"$name.asInstanceOf[AnyRef]" // UInt = Int
    case "kotlin/ULong" => s"$name.asInstanceOf[AnyRef]" // ULong = Long
    case "kotlin/UByte" => s"$name.asInstanceOf[AnyRef]" // UByte = Byte
    case "kotlin/UShort" => s"$name.asInstanceOf[AnyRef]" // UShort = Short
    case "kotlin/time/Duration" => s"$name.asInstanceOf[AnyRef]" // Duration = Long
    case _ => name

  /**
   * Wrap a Method.invoke call with the correct unboxing cast for the return type.
   *  Inline class families return their underlying primitive — unbox accordingly.
   */
  private def castInvoke(returnClassName: String, scalaType: String, invoke: String): String =
    returnClassName match
      case "kotlin/Long" | "kotlin/time/Duration" | "kotlin/ULong" =>
        s"$invoke.asInstanceOf[java.lang.Long].longValue()"
      case "kotlin/Int" | "kotlin/UInt" =>
        s"$invoke.asInstanceOf[java.lang.Integer].intValue()"
      case "kotlin/Double" => s"$invoke.asInstanceOf[java.lang.Double].doubleValue()"
      case "kotlin/Float" => s"$invoke.asInstanceOf[java.lang.Float].floatValue()"
      case "kotlin/Boolean" => s"$invoke.asInstanceOf[java.lang.Boolean].booleanValue()"
      case "kotlin/Short" | "kotlin/UShort" =>
        s"$invoke.asInstanceOf[java.lang.Short].shortValue()"
      case "kotlin/Byte" | "kotlin/UByte" =>
        s"$invoke.asInstanceOf[java.lang.Byte].byteValue()"
      case _ => s"$invoke.asInstanceOf[$scalaType]"

  private def packageAndName(ic: InlineClassInfo): (String, String) =
    val parts = ic.className.replace('/', '.').split('.')
    val scalaPackage = parts.dropRight(1).mkString(".")
    val simpleName = parts.last
    (scalaPackage, simpleName)
