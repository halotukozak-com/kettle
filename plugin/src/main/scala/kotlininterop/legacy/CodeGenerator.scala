package kotlininterop.legacy

import kotlininterop.*
import scala.collection.mutable
import scala.meta.*
import scala.util.chaining.scalaUtilChainingOps

given scala.meta.Dialect = scala.meta.dialects.Scala3

object CodeGenerator:

  // ── Filtering config (unchanged) ───────────────────────────

  private val objectMethods = Set(
    "toString",
    "hashCode",
    "equals",
    "getClass",
    "clone",
    "finalize",
    "notify",
    "notifyAll",
    "wait",
  )

  private val internalPackages = Set(
    "kotlin/internal",
    "kotlin/jvm/internal",
    "kotlin/coroutines/intrinsics",
    "kotlin/coroutines/jvm/internal",
    "kotlin/reflect/jvm/internal",
    // Phase 36 — kotlinx-collections-immutable internal HAMT/CHAMP impl classes
    // (PersistentVector, PersistentHashMapNode, TrieNode, SmallPersistentVector,
    // PersistentVectorBuilder, etc.) — must NOT generate extensions on these.
    "kotlinx/collections/immutable/implementations/",
    // Phase 36 — kotlinx-collections-immutable adapter wrappers
    // (ImmutableListAdapter wraps a plain java.util.List via toImmutableList(Iterable)).
    "kotlinx/collections/immutable/adapters/",
  )

  private val unsupportedReceiverTypes = Set(
    "kotlin/coroutines/Continuation",
    "kotlin/reflect/KProperty",
    "kotlin/reflect/KProperty0",
    "kotlin/reflect/KProperty1",
    "kotlin/reflect/KMutableProperty0",
    "kotlin/reflect/KMutableProperty1",
    "kotlin/reflect/KFunction",
    "kotlin/reflect/KClass",
    // kotlin.String.Companion is the Kotlin String companion object — Scala 3 cannot reference
    // kotlin.String as a type (it maps to java.lang.String in JVM, not a Scala identifier),
    // so extensions on String.Companion produce unresolvable receiver types.
    "kotlin/String.Companion",
  )

  // Unsigned array types (UByteArray, UShortArray, UIntArray, ULongArray) were previously
  // blocked here. Removed in Plan 02-02: compile-test (Plan 02-01) catches any real failures
  // at generation time. All 526 integration tests pass with this set empty.
  //
  // Plan 19-02 (ULR-02): kotlin/ranges/ULongProgression and kotlin/ranges/UIntProgression
  // added — the Scala 3 Dotty classfile reader cannot load these types at compile time
  // because their class hierarchies chain through kotlin.ULong / kotlin.UInt (@JvmInline
  // value classes) triggering cyclic reference exceptions. The initial fix added only
  // ULongProgression (which was previously masking UIntProgression's failure via cached
  // classfile state); a clean compile exposed UIntProgression also fails identically.
  // Suppressing these extension blocks eliminates compile errors without touching
  // unsupportedReceiverTypes (ULR-02 hard constraint — adding there caused 194-test regression).
  // See .planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md Section 4.
  private val problematicReceivers = Set(
    "kotlin/ranges/ULongProgression",
    "kotlin/ranges/UIntProgression",
  )

  // ── Named Kotlin class name constants ─────────────────────────
  // Used in business logic comparisons to avoid ad-hoc string literals (RN-03).

  private val KtComparable = "kotlin/Comparable"
  private val KtNothing = "kotlin/Nothing"
  private val KtArray = "kotlin/Array"
  private val KtFunctionPrefix = "kotlin/Function"
  private val KtReflectPrefix = "kotlin/reflect"

  /** Primitive array receivers — need boxed types in generic positions */
  private val primitiveArrayReceivers = Set(
    "kotlin/BooleanArray",
    "kotlin/ByteArray",
    "kotlin/ShortArray",
    "kotlin/IntArray",
    "kotlin/LongArray",
    "kotlin/FloatArray",
    "kotlin/DoubleArray",
    "kotlin/CharArray",
  )

  private val kotlinPrimitiveSet = Set(
    "kotlin/Int",
    "kotlin/Long",
    "kotlin/Short",
    "kotlin/Byte",
    "kotlin/Float",
    "kotlin/Double",
    "kotlin/Boolean",
    "kotlin/Char",
  )

  // ── Public API ─────────────────────────────────────────────

  /**
   * Default deprecation message when Kotlin @Deprecated has no message field.
   * The `since` field is intentionally empty: we don't know the Kotlin lib version that
   * introduced the deprecation; better honest than wrong.
   */
  private val DefaultDeprecationMessage = "Deprecated in Kotlin"

  /**
   * Escape a Kotlin @Deprecated.message for safe embedding as a Scala string literal.
   * Kotlin deprecation messages often contain newlines, quotes, apostrophes, and backslashes
   * that would break scalameta's `.parse[Mod]` on the generated `@deprecated("...", "")` source.
   * Order matters: backslash first, then quote, then whitespace escapes.
   */
  private def escapeForScalaStringLiteral(s: String): String =
    s.replace("\\", "\\\\")
      .replace("\"", "\\\"")
      .replace("\n", "\\n")
      .replace("\r", "\\r")
      .replace("\t", "\\t")

  case class GenerationResult(
    files: Map[String, String],
    skippedMethods: List[(KotlinExtensionFunction, SkipReason)],
  )

  object GenerationResult:
    val empty: GenerationResult = GenerationResult(Map.empty, Nil)

  def generateFiles(extensions: List[KotlinExtensionFunction]): Map[String, String] =
    generateFilesFull(extensions, Nil).files

  def generateFilesFull(
    extensions: List[KotlinExtensionFunction],
    properties: List[KotlinExtensionProperty],
    topLevelFns: List[KotlinTopLevelFunction] = Nil,
    wrapperResult: WrapperGenerator.WrapperResult = WrapperGenerator.WrapperResult.empty,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
    verifiedTopLevelMethods: Set[(String, String, Int)] = Set.empty,
  ): GenerationResult =
    val skippedMethods = mutable.ListBuffer.empty[(KotlinExtensionFunction, SkipReason)]

    /** Filter with tracked skip reason recording */
    def trackFilter(fns: List[KotlinExtensionFunction])(pred: KotlinExtensionFunction => Option[SkipReason])
      : List[KotlinExtensionFunction] =
      fns.filter: ext =>
        pred(ext) match
          case Some(reason) =>
            skippedMethods += ((ext, reason))
            false
          case None => true

    val filtered = extensions
      .pipe(trackFilter(_)(ext => Option.when(objectMethods.contains(ext.name))(SkipReason.ObjectMethod(ext.name))))
      .pipe(
        trackFilter(_)(ext =>
          Option.when(isInternalOrUnsupported(ext))(SkipReason.InternalOrUnsupported(ext.containingClass)),
        ),
      )
      // Skip methods that shadow Scala built-ins (e.g. Int.toInt, Long.toLong)
      // Must run BEFORE InlineClassMangledMethod so shadowing dominates attribution
      .pipe(trackFilter(_) { ext =>
        val receiverScala = TypeMapper.toScala(KotlinType(ext.receiverType.className))
        Option.when(ScalaBuiltins.isScalaBuiltinShadow(receiverScala, ext.name))(
          SkipReason.ScalaBuiltinShadow(ext.receiverType.className, ext.name),
        )
      })
      // InlineClassMangledMethod skip removed in Phase 14 — mangled member functions now generate
      // via WrapperGenerator proxies (see GeneratorMain.implMethodsByClass widened predicate).
      // Orphan case: mangled method whose receiver is NOT a known inline class is still skipped below.
      .pipe(trackFilter(_)(ext => Option.when(!isSimpleType(ext))(SkipReason.UnboundTypeParam(ext.name))))
      .pipe(trackFilter(_)(ext => Option.when(hasOperatorName(ext.name))(SkipReason.OperatorName(ext.name))))
      // Filter $-named containingClass — lambda/inner classes must never be static call targets
      .pipe(
        trackFilter(_)(ext =>
          Option.when(ext.containingClass.contains("$"))(SkipReason.LambdaInnerClass(ext.containingClass)),
        ),
      )
      .filter(ext => !ext.receiverType.arguments.exists(_.argType.exists(_.isNullable)))
      // Comparable upper bounds are mapped to <: Comparable[T] bounds in generated code
      // Skip 1-param compareTo (already inherited from Comparable interface)
      .filter(ext => !(ext.name == "compareTo" && ext.parameters.size == 1))
      // Skip methods with Nothing type args (JVM erasure mismatch)
      .pipe(
        trackFilter(_)(ext =>
          Option.when(hasNothingType(ext.returnType) || ext.parameters.exists(p => hasNothingType(p.paramType)))(
            SkipReason.NothingType(ext.name),
          ),
        ),
      )
      // Phase 31 NULLARG-06: removed the blanket `isNullable && parameters.nonEmpty → NullableReceiver`
      // filter. The 10 ArraysKt___ArraysJvmKt cases still classify as MissingFacadeMethod via
      // `missingJvmClassReason` (line 244 below). The 6 remaining real-JVM-static cases
      // (4 UArray contentEquals via WrapperGenerator relay — Plan 31-01; 2 CharSequence contentEquals
      // via the CodeGenerator nullableBlocks path — Plan 31-02) now emit naturally.
      // Compile-test is the safety net for any other newly-attempted nullable-with-args methods.
      // Skip methods with unbound type parameters (receiver is raw generic without type args)
      .pipe(trackFilter(_)(ext => Option.when(hasUnboundTypeParams(ext))(SkipReason.UnboundTypeParam(ext.name))))
      // Orphan case: hash-mangled member function whose receiver class is NOT a known inline class.
      // Phase 14 handles mangled methods on known inline classes (WrapperGenerator proxy path).
      // Mangled methods on unrecognized classes would have no proxy to dispatch through — skip them.
      .pipe(trackFilter(_) { ext =>
        val isMangledMember = ext.name.contains("-") && !ext.name.endsWith("-impl") &&
          ext.containingClass == ext.receiverType.className
        if isMangledMember then
          val isKnownInlineClass = wrapperResult.conflictingClassProxyObjects.contains(ext.containingClass) ||
            wrapperResult.classesWithOpaqueWrapper.contains(ext.containingClass)
          Option.when(!isKnownInlineClass)(SkipReason.InlineClassMangledMethod(ext.containingClass, ext.name))
        else None
      })
      // Previously skipped methods where Java generic containers have primitive type args (List<Char> vs List<Character>).
      // Now that needsBoxing is expanded to detect primitive args in any generic position, toScalaTypeBoxed
      // correctly generates java.util.List[java.lang.Integer] rather than java.util.List[Int].
      // The skip is no longer needed: removed as part of TYPE-03 implementation.
      // Skip extensions where the receiver itself is a function/context type (generates unencodable context param)
      .pipe(
        trackFilter(_)(ext =>
          Option.when(ext.receiverType.isFunctionType)(
            SkipReason.InternalOrUnsupported(s"FunctionTypeReceiver(${ext.name})"),
          ),
        ),
      )
      // Skip methods with Array[out T] params (variance causes overload mismatch: Array[? <: T] ≠ Array[T])
      .pipe(
        trackFilter(_)(ext =>
          Option.when(hasOutVarianceArrayParam(ext))(SkipReason.InternalOrUnsupported(s"OutVarianceArray(${ext.name})")),
        ),
      )
      // Skip methods with non-last vararg params: rendered as Array[? <: T] instead of T*,
      // causing the static delegate call to fail (Array[? <: T] doesn't match Array[T])
      .pipe(trackFilter(_)(ext =>
        val hasVararg = ext.parameters.exists(_.isVararg)
        val lastIsVararg = ext.parameters.lastOption.exists(_.isVararg)
        Option.when(hasVararg && !lastIsVararg)(SkipReason.InternalOrUnsupported(s"NonLastVararg(${ext.name})")),
      ))
      // Skip methods from problematic JVM-only classes that don't expose the static method.
      // Plan 19.1-03: DeprecatedRemoved (with replacement) + FacadeReplacedByOrNull are emitted
      // as @deprecated redirects by buildMethodDefs — do not skip them here.
      .pipe(trackFilter(_) { ext =>
        val willRedirect =
          deprecatedRemovedMethods.get((ext.containingClass, ext.name)).exists(_.replacement.isDefined) ||
            facadeReplacedByOrNull.contains((ext.containingClass, ext.name))
        if willRedirect then None
        else missingJvmClassReason(ext)
      })
    // Note: deprecated methods are NO LONGER skipped — they generate with @deprecated annotation
    // (see buildMethodDef). The isDeprecatedWithAlternative filter has been removed.

    val allowedProps = properties
      .filter(p => !p.receiverType.className.contains("internal"))
      .filter(p => !p.returnType.className.contains("internal"))
      .filter(p => !problematicReceivers.contains(p.receiverType.className))
      .filter(p => !unsupportedReceiverTypes.contains(p.receiverType.className))
      .filter(p => !hasUnboundTypeParamsInProp(p))
      // Skip properties where receiver has type parameter args — the property render drops type args
      // from the receiver (extension block uses KotlinType(className) without args), leaving T unbound
      .filter(p => !p.receiverType.arguments.exists(_.argType.exists(_.className.startsWith("__TP__"))))

    def pkgOf(cls: String): String =
      val i = cls.lastIndexOf('/')
      if i >= 0 then cls.substring(0, i) else ""

    val fnsByPackage = filtered.groupBy(ext => pkgOf(ext.containingClass))
    val propsByPackage = allowedProps.groupBy(p => pkgOf(p.containingClass))
    // Deduplicate top-level functions by (package, name) - keep first only to avoid overload ambiguity
    val dedupedTopLevel = topLevelFns.groupBy(fn => (pkgOf(fn.containingClass), fn.name)).values.map(_.head).toList
    val topLevelByPackage = dedupedTopLevel.groupBy(fn => pkgOf(fn.containingClass))
    val allPackages = fnsByPackage.keySet ++ propsByPackage.keySet ++ topLevelByPackage.keySet

    val result = allPackages.map { pkg =>
      val fileName = pkg.replace('/', '_') + "_extensions.scala"
      val fns = fnsByPackage.getOrElse(pkg, Nil)
      val props = propsByPackage.getOrElse(pkg, Nil)
      val topLevel = topLevelByPackage.getOrElse(pkg, Nil)
      (
        fileName,
        renderPackageFile(
          pkg.replace('/', '.'),
          fns,
          props,
          topLevel,
          skippedMethods,
          wrapperResult,
          inlineBodies,
          verifiedTopLevelMethods,
        ),
      )
    }.toMap
    // Capture skips AFTER renderPackageFile so dedup-emitted OverloadConflicts are included
    GenerationResult(files = result, skippedMethods = skippedMethods.toList)

  def generate(extensions: List[KotlinExtensionFunction]): String =
    generateFiles(extensions).values.mkString("\n\n")

  // ── Scalameta tree construction ────────────────────────────

  private def renderPackageFile(
    scalaPackage: String,
    extensions: List[KotlinExtensionFunction],
    properties: List[KotlinExtensionProperty],
    topLevelFns: List[KotlinTopLevelFunction] = Nil,
    skippedMethods: mutable.ListBuffer[(KotlinExtensionFunction, SkipReason)] = mutable.ListBuffer.empty,
    wrapperResult: WrapperGenerator.WrapperResult = WrapperGenerator.WrapperResult.empty,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
    verifiedTopLevelMethods: Set[(String, String, Int)] = Set.empty,
  ): String =
    // All nullable-receiver fns get T | Null receiver blocks. Phase 31 widened this
    // partition to include with-args nullable fns (previously filtered upstream — that
    // filter was removed in Phase 31 NULLARG-06). With-args nullable fns emit a custom
    // null-guarded body via buildNullGuardedDefSyntax (string template) since plain
    // buildMethodDefs would produce a body that fails -Yexplicit-nulls compile.
    val (nullableFns, nonNullableFns) = extensions.partition: fn =>
      fn.receiverType.isNullable

    val fnsByReceiver = nonNullableFns.groupBy(_.receiverType.className)
    val propsByReceiver = properties.groupBy(_.receiverType.className)
    val allReceivers = (fnsByReceiver.keySet ++ propsByReceiver.keySet).toList.sorted

    // Merge receivers that map to the same Scala type (e.g. List + MutableList → java.util.List)
    val mergedFnsByScalaReceiver = allReceivers
      .flatMap(r => fnsByReceiver.getOrElse(r, Nil))
      .groupBy(fn => TypeMapper.toScala(KotlinType(fn.receiverType.className)))
    val mergedPropsByScalaReceiver = allReceivers
      .flatMap(r => propsByReceiver.getOrElse(r, Nil))
      .groupBy(p => TypeMapper.toScala(KotlinType(p.receiverType.className)))
    val allScalaReceivers = (mergedFnsByScalaReceiver.keySet ++ mergedPropsByScalaReceiver.keySet).toList.sorted

    val extensionBlocks = allScalaReceivers.flatMap { receiverScala =>
      val fns = dedup(mergedFnsByScalaReceiver.getOrElse(receiverScala, Nil), skippedMethods)
      val props = dedupProps(mergedPropsByScalaReceiver.getOrElse(receiverScala, Nil))
      if fns.isEmpty && props.isEmpty then None
      else
        val (genericFns, simpleFns) = fns.partition(_.typeParameters.nonEmpty)
        // Simple fns need non-raw receiver; generic fns always ok (they provide type params).
        // Exception: fns on parameterized receivers (e.g. Pair[A, B]) carry receiver type args
        // that buildExtensionBlock will use to construct the [A, B] clause — allow them through.
        val hasParameterizedReceiver = simpleFns.exists(_.receiverType.arguments.nonEmpty)
        val filteredSimple = if isRawScalaType(receiverScala) && !hasParameterizedReceiver then Nil else simpleFns
        val filteredProps = if isRawScalaType(receiverScala) then Nil else props
        if filteredSimple.isEmpty && genericFns.isEmpty && filteredProps.isEmpty then None
        else
          Some(
            buildExtensionBlock(
              receiverScala,
              filteredSimple ++ genericFns,
              filteredProps,
              skippedMethods,
              wrapperResult,
              inlineBodies,
            ),
          )
    }

    // Generate separate extension blocks for nullable receivers (NULL-01..03 no-arg path +
    // Phase 31 NULLARG-05/06 with-args path). No-arg fns use buildMethodDefs (scalameta tree
    // path). With-args fns use buildNullGuardedDefSyntax (string-template path — required
    // because the plain delegate body would fail -Yexplicit-nulls when self: T | Null is
    // passed to a JVM static expecting T).
    val nullableBlocks = nullableFns
      .groupBy(fn => TypeMapper.toScalaNullable(fn.receiverType))
      .toList
      .sortBy(_._1)
      .flatMap: (nullableReceiver, fns) =>
        val dedupedFns = dedup(fns, skippedMethods)
        if dedupedFns.isEmpty then None
        else
          val (withArgsFns, noArgFns) = dedupedFns.partition(_.parameters.nonEmpty)
          // No-arg defs rendered via scalameta (existing path)
          val noArgRendered = noArgFns
            .flatMap(fn => buildMethodDefs(fn, wrapperResult, inlineBodies))
            .map(d => "    " + d.syntax)
            .mkString("\n")
          // With-args defs rendered via string-template null-guard bodies
          val withArgsRendered = withArgsFns
            .map(fn => buildNullGuardedDefSyntax(fn))
            .mkString("\n")
          val combinedDefs = List(noArgRendered, withArgsRendered).filter(_.nonEmpty).mkString("\n")
          Option.when(combinedDefs.nonEmpty):
            s"  extension (self: $nullableReceiver) {\n$combinedDefs\n  }"

    val body = (extensionBlocks ++ nullableBlocks).mkString("\n\n")

    // Generate top-level inline functions (with, repeat, either, etc.)
    val topLevelDefs = topLevelFns.flatMap(fn => buildTopLevelDef(fn, inlineBodies, verifiedTopLevelMethods))
    val topLevelBlock =
      if topLevelDefs.isEmpty then ""
      else "\n" + topLevelDefs.map(d => d.syntax).mkString("\n\n") + "\n"

    // Emit `given Ordering[T]` instances for inline class families with a mangled compareTo.
    // For conflicting/type-alias inline classes (UInt, ULong, UByte, UShort, Duration), the
    // Ordering instance must live at package level (no companion object to put it in).
    // Collect unique receiver Scala types from mangled compareTo methods in this package's extensions.
    val orderingGivens: String =
      val receivers = extensions
        .filter: fn =>
          fn.name.contains("-") && !fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className &&
            stripMangleSuffix(fn.name) == "compareTo"
        .map(fn => TypeMapper.toScala(KotlinType(fn.receiverType.className)))
        .distinct
      if receivers.isEmpty then ""
      else
        receivers
          .map: receiverScala =>
            s"given Ordering[$receiverScala] with\n  def compare(a: $receiverScala, b: $receiverScala): Int = a.compareTo(b)"
          .mkString("\n\n")

    val orderingBlock = if orderingGivens.isEmpty then "" else s"\n\n$orderingGivens"

    val header = "// Auto-generated by kotlin-interop\n"
    val pkgDecl = if scalaPackage.nonEmpty then s"package $scalaPackage\n\n" else ""
    s"$header${pkgDecl}object _ktInterop {\n\n$body\n\n}\n$topLevelBlock$orderingBlock"

  /**
   * Build an `extension (self: ReceiverType)` block with methods and properties.
   * Individual defs are constructed as scalameta trees and rendered via .syntax.
   * The extension wrapper uses raw string because scalameta parses it as Block.
   */
  private def buildExtensionBlock(
    receiverScala: String,
    fns: List[KotlinExtensionFunction],
    props: List[KotlinExtensionProperty],
    skippedMethods: mutable.ListBuffer[(KotlinExtensionFunction, SkipReason)] = mutable.ListBuffer.empty,
    wrapperResult: WrapperGenerator.WrapperResult = WrapperGenerator.WrapperResult.empty,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
  ): String =
    val (genericFns, simpleFns) = fns.partition(_.typeParameters.nonEmpty)
    val propDefs = props.map(buildPropertyDef)
    val simpleDefs = simpleFns.flatMap(fn => buildMethodDefs(fn, wrapperResult, inlineBodies))

    // Extract type parameters from receiver type args (e.g. Map[K, V] → [K, V])
    val receiverTpNames = fns.headOption.toSet.flatMap { fn =>
      fn.receiverType.arguments.flatMap(_.argType).collect {
        case t if t.className.startsWith("__TP__") => t.className.stripPrefix("__TP__")
      }
    }

    // When the receiver has type parameter arguments (e.g. kotlin.Result[T]), append them to
    // receiverScala so the extension block reads `extension [T](self: kotlin.Result[T])` rather
    // than the raw `extension [T](self: kotlin.Result)` (which fails with "Missing type parameter").
    // Also handles star-projection receivers (Collection<*>) by using the full rendered Scala type
    // (java.util.Collection[?]) to avoid emitting a raw unparameterized type.
    val receiverWithTp =
      if receiverTpNames.nonEmpty then s"$receiverScala[${receiverTpNames.mkString(", ")}]"
      else
        // Check if the first function has receiver args (e.g. star projections like Collection<*>)
        // that weren't captured as type params — use full TypeMapper rendering in that case.
        fns.headOption
          .filter(_.receiverType.arguments.nonEmpty)
          .map(fn => TypeMapper.toScala(fn.receiverType))
          .getOrElse(receiverScala)

    val simpleBlock =
      if simpleDefs.isEmpty && propDefs.isEmpty then ""
      else buildExtensionGroupSyntax(receiverTpNames, receiverWithTp, propDefs ++ simpleDefs)

    val (reifiedFns, normalGenericFns) = dedup(genericFns, skippedMethods).partition(_.typeParameters.exists(_.isReified))

    val genericBlocks = normalGenericFns.flatMap { fn =>
      val defs = buildMethodDefs(fn, wrapperResult, inlineBodies)
      if defs.isEmpty then Nil
      else
        val tpNames = fn.typeParameters.map { tp =>
          if tp.upperBounds.exists(_.className == KtComparable) then s"${tp.name} <: Comparable[${tp.name}]"
          else tp.name
        }
        val receiverWithTp = TypeMapper.toScala(fn.receiverType)
        List(buildExtensionGroupSyntax(tpNames, receiverWithTp, defs))
    }

    val reifiedBlocks = reifiedFns.flatMap(buildReifiedExtension)

    (List(simpleBlock).filter(_.nonEmpty) ++ genericBlocks ++ reifiedBlocks).mkString("\n\n")

  /**
   * Build `extension [T, R](self: ReceiverType) { defs }` using Defn.ExtensionGroup.
   * Constructs the header by parsing a template, then fills in method bodies.
   */
  private def buildExtensionGroupSyntax(
    typeParams: Iterable[String],
    receiverScala: String,
    defs: List[Defn.Def],
  ): String =
    val tpClause = if typeParams.isEmpty then "" else typeParams.mkString("[", ", ", "]")
    val body = defs.map(d => "    " + d.syntax).mkString("\n")
    val src = s"  extension $tpClause(self: $receiverScala) {\n$body\n  }"
    // Parse and re-render to validate syntax, fall back to raw if parsing fails
    src.parse[Stat] match
      case scala.meta.parsers.Parsed.Success(tree) => "  " + tree.syntax
      case _ => src

  /**
   * Strip hash-mangle suffix from a Kotlin inline class member function name.
   * "plus-LRDsOJo" → "plus", "compareTo-7apg3OU" → "compareTo", "toIsoString-impl" → unchanged.
   * Used to derive the user-facing Scala method name from the mangled JVM name.
   */
  private def stripMangleSuffix(name: String): String =
    val i = name.indexOf('-')
    if i > 0 && !name.endsWith("-impl") then name.substring(0, i) else name

  /** Kotlin operator name → Scala operator symbol */
  private val operatorMap = Map(
    ("plus", "+"),
    ("minus", "-"),
    ("times", "*"),
    ("div", "/"),
    ("rem", "%"),
    ("unaryPlus", "unary_+"),
    ("unaryMinus", "unary_-"),
    ("not", "unary_!"),
    ("get", "apply"),
    ("set", "update"),
    ("invoke", "apply"),
    ("contains", "contains"), // enables `x.contains(y)` - no symbol alias needed
    ("inc", "+"), // ++ doesn't exist in Scala, map to +
    ("dec", "-"),
  )

  /**
   * Phase 31 NULLARG-05: render a nullable-with-args extension function with the
   * null-guard pattern: pre-check both/either-null and fallthrough to a JVM static delegate.
   *
   * The plain buildMethodDefs path emits `Static.method(self, ...)` which fails
   * -Yexplicit-nulls because `self` has type `T | Null` but the JVM static expects `T`.
   *
   * For Boolean return types (the only v2.5 production scope case — contentEquals):
   *   if self == null && other == null then true
   *   else if self == null || other == null then false
   *   else Container.method(self, args...)
   *
   * For non-Boolean returns: plain delegate (compile-test is the safety net).
   *
   * Indented with 4 spaces to fit inside `  extension (self: T | Null) { ... }` block.
   */
  private def buildNullGuardedDefSyntax(fn: KotlinExtensionFunction): String =
    val containerFqn = fn.containingClass.replace('/', '.')
    // All parameter types are widened to T | Null so callers can pass null.
    // The null-guard body checks every arg before delegating to the JVM static.
    val params = fn.parameters
      .map(p => s"${p.name}: ${TypeMapper.toScalaNullable(p.paramType)}")
      .mkString(", ")
    val argList = fn.parameters.map(_.name).mkString(", ")
    val allNull = (s"self == null" :: fn.parameters.map(p => s"${p.name} == null").toList).mkString(" && ")
    val anyNull = (s"self == null" :: fn.parameters.map(p => s"${p.name} == null").toList).mkString(" || ")
    val retScala = TypeMapper.toScala(fn.returnType)
    val callArgs = if argList.isEmpty then "self" else s"self, $argList"
    if retScala == "Boolean" then s"""    def ${fn.name}($params): $retScala =
      if $allNull then true
      else if $anyNull then false
      else $containerFqn.${fn.name}($callArgs)"""
    else s"    def ${fn.name}($params): $retScala = $containerFqn.${fn.name}($callArgs)"

  /**
   * Build method def(s): original name + optional operator alias.
   *  For hash-mangled inline class member functions (e.g. plus-LRDsOJo):
   *  - The user-facing Scala name is the stripped name (e.g. "plus")
   *  - The JVM proxy dispatch uses the FULL mangled name in backticks
   *  - If the stripped name maps to a Scala operator symbol, emit the symbol alias too
   */
  private def buildMethodDefs(
    fn: KotlinExtensionFunction,
    wrapperResult: WrapperGenerator.WrapperResult = WrapperGenerator.WrapperResult.empty,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
  ): List[Defn.Def] =
    // Plan 19.1-03: redirect emission replaces the old skip path for DeprecatedRemoved +
    // FacadeReplacedByOrNull cases that have a viable replacement.
    tryEmitDeprecatedRedirect(fn) match
      case Some(redirect) => List(redirect)
      case None =>
        val isMangledMember = fn.name.contains("-") && !fn.name.endsWith("-impl") &&
          fn.containingClass == fn.receiverType.className
        if isMangledMember then
          // Mangled member function: emit named extension (user-facing stripped name)
          val strippedName = stripMangleSuffix(fn.name)
          val original = buildMethodDef(fn, Some(strippedName), wrapperResult, inlineBodies)
          // Also emit operator symbol alias if the stripped name maps to one
          if fn.isOperator then
            operatorMap.get(strippedName) match
              case Some(op) if op != strippedName =>
                // Guard: not() → unary_! only when return type is Boolean
                val guardOk = strippedName != "not" || fn.returnType.className == "kotlin/Boolean"
                // Guard: inc/dec — no Scala unary equivalent; keep named only
                val isNoAlias = strippedName == "inc" || strippedName == "dec"
                if guardOk && !isNoAlias then
                  val alias = buildMethodDef(fn, Some(op), wrapperResult, inlineBodies)
                  List(original, alias)
                else List(original)
              case _ => List(original)
          else List(original)
        else
          val original = buildMethodDef(fn, None, wrapperResult, inlineBodies)
          if fn.isOperator then
            operatorMap.get(fn.name) match
              case Some(op) if op != fn.name =>
                val alias = buildMethodDef(fn, Some(op), wrapperResult, inlineBodies)
                List(original, alias)
              case _ => List(original)
          else List(original)

  /**
   * Plan 19.1-03: emit an @deprecated extension redirecting `fn` to its replacement.
   * Returns None when the method is not in either redirect dictionary or when
   * DeprecatedRemoved.replacement is None (no viable target).
   */
  private def tryEmitDeprecatedRedirect(fn: KotlinExtensionFunction): Option[Defn.Def] =
    deprecatedRemovedMethods
      .get((fn.containingClass, fn.name))
      .flatMap: info =>
        info.replacement.map: replacement =>
          buildDeprecatedRedirectDef(
            fn,
            replacement,
            s"Removed in ${info.since} — use $replacement",
            s"since ${info.since}",
          )
      .orElse:
        facadeReplacedByOrNull
          .get((fn.containingClass, fn.name))
          .map: replacement =>
            buildDeprecatedRedirectDef(
              fn,
              replacement,
              s"Replaced by $replacement in the JVM facade",
              "",
            )

  private def buildDeprecatedRedirectDef(
    fn: KotlinExtensionFunction,
    replacement: String,
    message: String,
    since: String,
  ): Defn.Def =
    val args = fn.parameters.map(_.name).mkString(", ")
    val bodyStr = if args.isEmpty then s"self.$replacement" else s"self.$replacement($args)"
    val body = bodyStr.parse[Term].getOrElse(Term.Name("???"))
    val escapedMsg = escapeForScalaStringLiteral(message)
    val escapedSince = escapeForScalaStringLiteral(since)
    val deprecatedMod = s"""@deprecated("$escapedMsg", "$escapedSince")""".parse[Mod].get
    val params = fn.parameters.map: p =>
      Term.Param(Nil, termName(p.name), Some(TypeMapper.toScalaType(p.paramType)), None)
    val returnType = TypeMapper.toScalaType(fn.returnType)
    defDef(termName(fn.name), params, returnType, body, List(deprecatedMod))

  /** Build a `def methodName(params): ReturnType = Target.method(self, args)` */
  private def buildMethodDef(
    fn: KotlinExtensionFunction,
    nameOverride: Option[String] = None,
    wrapperResult: WrapperGenerator.WrapperResult = WrapperGenerator.WrapperResult.empty,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
  ): Defn.Def =
    val targetClassName = fn.containingClass.split('/').last

    // Detect -impl methods: inline class member functions dispatching to static -impl JVM methods
    val isImplMethod = fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className

    // Detect mangled non-impl methods: hash-mangled operator/member functions like plus-LRDsOJo
    val isMangledMember = fn.name.contains("-") && !fn.name.endsWith("-impl") &&
      fn.containingClass == fn.receiverType.className

    if isImplMethod then
      // Generate -impl static dispatch body.
      // For conflicting inline classes (stdlib Duration, UByte, etc.): the type alias makes the
      // receiver a transparent Long, so `self` IS already the raw value. Dispatch to the private
      // proxy object (e.g. _root_.kotlin.time._DurationOps) instead of the (non-existent) companion.
      // For normal opaque-type inline classes: `self.rawValue` unwraps the opaque wrapper, and we
      // dispatch to _root_.$fqClass (the Scala companion object that has the reflection proxy).
      val scalaMethodName = termName(nameOverride.getOrElse(fn.name.stripSuffix("-impl")))
      val fqClass = fn.containingClass.replace('/', '.') // e.g. "kotlin.time.Duration"
      val jvmName = fn.name // e.g. "toIsoString-impl"
      val returnType = TypeMapper.toScalaType(fn.returnType)

      val isConflicting = wrapperResult.conflictingClassProxyObjects.contains(fn.containingClass)

      val argParts = mutable.ListBuffer.empty[String]
      if isConflicting then
        // Type alias: self IS the raw value — pass it directly
        argParts += "self"
      else
        // Opaque type: unwrap via asInstanceOf[AnyRef].
        // self.propName would require an extension method lookup in a separate compilation unit
        // which fails when the Kotlin classfile (e.g. kotlin.Result) shadows the Scala companion.
        // asInstanceOf[AnyRef] is always safe: opaque type erases to its underlying type on JVM.
        argParts += "self.asInstanceOf[AnyRef]"
      for p <- fn.parameters do
        if TypeMapper.isInlineClass(p.paramType.className) && !isConflicting then
          // Parameter of opaque type: unwrap the same way
          argParts += s"${p.name}.asInstanceOf[AnyRef]"
        else argParts += p.name
      val argsStr = argParts.mkString(", ")

      val dispatchTarget =
        if isConflicting then
          // Use the proxy object name (e.g. _root_.kotlin.time._DurationOps)
          val proxyFqn = wrapperResult.conflictingClassProxyObjects(fn.containingClass)
          s"_root_.$proxyFqn"
        else s"_root_.$fqClass"

      val bodyStr = s"$dispatchTarget.`$jvmName`($argsStr)"
      val body: Term = bodyStr.parse[Term].getOrElse(Term.Name("???"))

      val params: List[Term.Param] = fn.parameters.map { p =>
        val pName = termName(p.name)
        val pType = TypeMapper.toScalaType(p.paramType)
        Term.Param(Nil, pName, Some(pType), None)
      }
      val implMods: List[Mod] =
        if fn.isDeprecated then
          val msg = fn.deprecationMessage.getOrElse(DefaultDeprecationMessage)
          val escaped = escapeForScalaStringLiteral(msg)
          val deprecatedMod = s"""@deprecated("$escaped", "")""".parse[Mod].get
          List(deprecatedMod)
        else Nil
      defDef(scalaMethodName, params, returnType, body, implMods)
    else if isMangledMember then
      // Generate mangled non-impl dispatch body (e.g. plus-LRDsOJo, compareTo-7apg3OU).
      // These are inline class member operators with hash-mangled JVM names. They are exposed
      // via WrapperGenerator reflection proxies in the companion proxy object.
      // The user-facing Scala name is the stripped name (e.g. "plus"); the JVM dispatch uses
      // the full mangled name in backticks (e.g. `plus-LRDsOJo`) to call the proxy.
      // nameOverride is used by buildMethodDefs to pass the Scala operator symbol (e.g. "+").
      val strippedName = stripMangleSuffix(fn.name)
      val scalaMethodName = termName(nameOverride.getOrElse(strippedName))
      val jvmName = fn.name // full mangled JVM name, e.g. "plus-LRDsOJo"
      val returnType = TypeMapper.toScalaType(fn.returnType)
      val isConflicting = wrapperResult.conflictingClassProxyObjects.contains(fn.containingClass)

      val argParts = mutable.ListBuffer.empty[String]
      if isConflicting then
        // Type alias: self IS the raw value — pass it directly
        argParts += "self"
      else argParts += "self.asInstanceOf[AnyRef]"
      for p <- fn.parameters do
        if TypeMapper.isInlineClass(p.paramType.className) && !isConflicting then
          argParts += s"${p.name}.asInstanceOf[AnyRef]"
        else argParts += p.name
      val argsStr = argParts.mkString(", ")

      val dispatchTarget =
        if isConflicting then
          val proxyFqn = wrapperResult.conflictingClassProxyObjects(fn.containingClass)
          s"_root_.$proxyFqn"
        else
          val fqClass = fn.containingClass.replace('/', '.')
          s"_root_.$fqClass"

      val bodyStr = s"$dispatchTarget.`$jvmName`($argsStr)"
      val body: Term = bodyStr.parse[Term].getOrElse(Term.Name("???"))

      val params: List[Term.Param] = fn.parameters.map { p =>
        val pName = termName(p.name)
        val pType = TypeMapper.toScalaType(p.paramType)
        Term.Param(Nil, pName, Some(pType), None)
      }
      val mangledMods: List[Mod] =
        if fn.isDeprecated then
          val msg = fn.deprecationMessage.getOrElse(DefaultDeprecationMessage)
          val escaped = escapeForScalaStringLiteral(msg)
          val deprecatedMod = s"""@deprecated("$escaped", "")""".parse[Mod].get
          List(deprecatedMod)
        else Nil
      defDef(scalaMethodName, params, returnType, body, mangledMods)
    else

      val methodName = termName(nameOverride.getOrElse(fn.name))
      // Use boxed types in generic positions when primitive types appear as type arguments anywhere.
      // toScalaTypeBoxed only boxes type *arguments* (not the top-level type itself), so it is safe
      // to apply broadly: Array[Int] receiver stays Array[Int], but List[Int] param becomes
      // java.util.List[java.lang.Integer] to match the JVM erasure.
      // hasJavaContainerPrimitiveBoxing is used for the recursive nested case (e.g. Iterable<IndexedValue<Char>>
      // where Char is 2 levels deep and the shallow check would miss it).
      val needsBoxing =
        primitiveArrayReceivers.contains(fn.receiverType.className) ||
          fn.receiverType.arguments.exists(_.argType.exists(a => kotlinPrimitiveSet.contains(a.className))) ||
          // Exclude function types: lambda params like (T) -> Boolean don't need JVM boxing
          fn.parameters.exists(p =>
            !p.paramType.isFunctionType &&
              p.paramType.arguments.exists(_.argType.exists(a => kotlinPrimitiveSet.contains(a.className))),
          ) || fn.returnType.arguments.exists(_.argType.exists(a => kotlinPrimitiveSet.contains(a.className))) ||
          hasJavaContainerPrimitiveBoxing(fn.returnType) ||
          fn.parameters.exists(p => hasJavaContainerPrimitiveBoxing(p.paramType))
      val typeMapper: KotlinType => scala.meta.Type =
        if needsBoxing then TypeMapper.toScalaTypeBoxed else TypeMapper.toScalaType
      val returnType = typeMapper(fn.returnType)
      val lastVarargOk = fn.parameters.lastOption.exists(_.isVararg) || !fn.parameters.exists(_.isVararg)

      val params: List[Term.Param] = fn.parameters.map { p =>
        val pName = termName(p.name)
        val pType =
          if p.isVararg && lastVarargOk then
            Type.Repeated(p.varargElementType.map(TypeMapper.toScalaType).getOrElse(Type.Name("Any")))
          else typeMapper(p.paramType)
        // Extension function type params need `inline` modifier for ?=> to work
        val pMods = if p.paramType.isExtensionFunctionType && fn.isInline then List(Mod.Inline()) else Nil
        Term.Param(pMods, pName, Some(pType), None)
      }

      val hasFnParam = fn.parameters.exists(_.paramType.isFunctionType)

      val args: List[Term] = Term.Name("self") :: fn.parameters.map { p =>
        val pName = termName(p.name)
        if p.isVararg && lastVarargOk then Term.Repeated(pName)
        else if p.paramType.isFunctionType then adaptFunctionArg(p)
        else pName
      }

      val callExpr = applyTerm(Term.Select(Term.Name(targetClassName), termName(fn.name)), args)

      // If function has lambda params with wildcards, cast the call through Any
      val directCall =
        if hasFnParam then
          val retStr = TypeMapper.toScala(fn.returnType)
          s"${callExpr.syntax}.asInstanceOf[$retStr]".parse[Term].getOrElse(callExpr)
        else callExpr

      // If the return type has an OPAQUE TYPE wrapper (not a type alias fallback), wrap the raw JVM
      // return value with `InlineClass.apply()`. In sbt single-pass compilation, the JVM method returns
      // the raw backing type (e.g. Long for Duration), but the declared return type is the Scala opaque
      // alias. The opaque type is only transparent within its companion object, not in other objects
      // within the same package. Wrapping with `apply` ensures the types match during compilation
      // regardless of compilation order.
      // Note: type alias fallbacks (used for stdlib inline classes like Duration, UInt) are transparent
      // everywhere, so no wrapping is needed for those.
      val returnTypeHasOpaqueWrapper =
        !hasFnParam && wrapperResult.classesWithOpaqueWrapper.contains(fn.returnType.className)
      val wrappedDirectCall: Term =
        if returnTypeHasOpaqueWrapper then
          val scalaRetType = TypeMapper.toScala(fn.returnType)
          s"$scalaRetType.apply(${directCall.syntax})".parse[Term].getOrElse(directCall)
        else directCall

      // Phase 32-02: sumOf hand-template detection. Bytecode names mismatch (sumOfBigDecimal /
      // sumOfBigInteger ≠ Kotlin metadata "sumOf") so inlineBodies.get returns None for these.
      // Both overloads share the same (class, name, paramCount) key — selection by return type.
      val isSumOfHandTemplate =
        fn.containingClass == "kotlin/text/StringsKt___StringsJvmKt" && fn.name == "sumOf"

      val sumOfHandTemplateBody: Option[Term] =
        Option.when(isSumOfHandTemplate):
          val zero =
            if fn.returnType.className == "java/math/BigInteger" then "java.math.BigInteger.ZERO"
            else "java.math.BigDecimal.ZERO"
          val bodyStr =
            s"{ var sum = $zero; var i = 0; while (i < self.length) { sum = sum.add(selector(self.charAt(i))); i += 1 }; sum }"
          bodyStr.parse[Term].getOrElse(Term.Name("???"))

      val key = (fn.containingClass, fn.name, fn.parameters.size + 1)
      // Try to generate a decompiled inline body for all inline functions — needsBoxing is NOT a guard here
      // because decompiled bodies do not call the JVM static delegate (the boxing concern only applies to
      // wrappedDirectCall). The original `!needsBoxing` guard was overly restrictive and blocked Constructor
      // pattern bodies like inputStream(ByteArray) where self is the array, not an array element.
      // sumOfHandTemplateBody is checked first (via orElse) — the standard inlineBodies path would return
      // None for sumOf anyway (bytecode name mismatch; see 32-RESEARCH.md Pitfall 1).
      val decompiledBody: Option[Term] =
        sumOfHandTemplateBody.orElse:
          Option
            .when(fn.isInline)(())
            .flatMap: _ =>
              inlineBodies.get(key).flatMap(InlineDecompiler.generateBody(_, fn))

      val body: Term = decompiledBody.getOrElse(wrappedDirectCall)

      // Add inline modifier when:
      //   (a) the function has extension function type params (T.() -> R → ?=>) — original trigger, OR
      //   (b) the body IS a decompiled inline body — Phase 32-01 widening: the emitted code is the inlined
      //       implementation, so `inline def` is semantically correct (matches Scala 3 inline conventions).
      //       Closes CONTEXT.md inline-modifier lock for inputStream + elementAt (Plan 32-01).
      //   (c) isSumOfHandTemplate — belt-and-suspenders for sumOf: fn.isInline is true for sumOf per Kotlin
      //       metadata AND decompiledBody.isDefined (sumOfHandTemplateBody is Some) both fire (b) anyway,
      //       but the explicit || isSumOfHandTemplate clause guarantees the modifier even if metadata edge
      //       cases set fn.isInline = false (Plan 32-02 hand-template path).
      val hasExtensionFunctionTypeParam = fn.parameters.exists(_.paramType.isExtensionFunctionType)
      val hasDecompiledInlineBody = decompiledBody.isDefined
      val needsInline =
        (fn.isInline && (hasExtensionFunctionTypeParam || hasDecompiledInlineBody)) || isSumOfHandTemplate
      val baseMods = if needsInline then List(Mod.Inline()) else Nil
      val mods =
        if fn.isDeprecated then
          val msg = fn.deprecationMessage.getOrElse(DefaultDeprecationMessage)
          val escaped = escapeForScalaStringLiteral(msg)
          val deprecatedMod = s"""@deprecated("$escaped", "")""".parse[Mod].get
          deprecatedMod :: baseMods
        else baseMods
      defDef(methodName, params, returnType, body, mods)
      // end else (non -impl branch)

  /** Generate adapter for a function-type parameter: wraps Scala function/context function into Kotlin Function1 */
  private def adaptFunctionArg(p: KotlinParam): Term =
    val kt = p.paramType
    val pName = p.name

    if kt.isExtensionFunctionType then
      // T.() -> R  →  user passes T ?=> R, we wrap to Function1
      s"(new kotlin.jvm.functions.Function1[Any, Any] { def invoke(_r: Any): Any = $pName(using _r.asInstanceOf) }).asInstanceOf[kotlin.jvm.functions.Function1[Any, Any]]"
        .parse[Term]
        .getOrElse(Term.Name(pName))
    else
      val arity = kt.arguments.size - 1
      if arity == 0 then
        s"(new kotlin.jvm.functions.Function0[Any] { def invoke(): Any = $pName() }).asInstanceOf[kotlin.jvm.functions.Function0[Any]]"
          .parse[Term]
          .getOrElse(Term.Name(pName))
      else if arity == 1 then
        s"(new kotlin.jvm.functions.Function1[Any, Any] { def invoke(_a: Any): Any = $pName(_a.asInstanceOf) }).asInstanceOf[kotlin.jvm.functions.Function1[Any, Any]]"
          .parse[Term]
          .getOrElse(Term.Name(pName))
      else if arity >= 2 && arity <= 22 then
        // Function2+ supported; 22 is the Kotlin FunctionN ceiling.
        // Reuses functionNWrapper (line 1208) — same helper called by generateTopLevelDelegation.
        val anyTypes = List.fill(arity + 1)("Any").mkString(", ")
        s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[$anyTypes]]"
          .parse[Term]
          .getOrElse(Term.Name(pName))
      else Term.Name(pName)

  /** Build a `def propName: ReturnType = Target.getXxx(self)` */
  private def buildPropertyDef(prop: KotlinExtensionProperty): Defn.Def =
    val targetClassName = prop.containingClass.split('/').last
    val propName = termName(prop.name)
    val returnType = TypeMapper.toScalaType(prop.returnType)
    val getterName = "get" + prop.name.capitalize
    val call = applyTerm(Term.Select(Term.Name(targetClassName), Term.Name(getterName)), List(Term.Name("self")))
    defDef(propName, Nil, returnType, call)

  // ── Reified type parameter functions ────────────────────────

  /**
   * Generate extension block for a function with reified type params.
   * Uses ClassTag to implement instanceof checks at runtime.
   */
  private def buildReifiedExtension(fn: KotlinExtensionFunction): Option[String] =
    val reifiedTps = fn.typeParameters.filter(_.isReified)
    val nonReifiedTps = fn.typeParameters.filterNot(_.isReified)
    Option.when(reifiedTps.nonEmpty)(reifiedTps).flatMap { reifiedTps =>
      // Use raw receiver type with Any for wildcards (star projections) — ensures extension resolution
      val receiverBase = TypeMapper.toScala(KotlinType(fn.receiverType.className))
      val receiverScala = if fn.receiverType.arguments.nonEmpty then
        val anyArgs = fn.receiverType.arguments.map(_ => "Any").mkString(", ")
        s"$receiverBase[$anyArgs]"
      else receiverBase
      val returnType = TypeMapper.toScala(fn.returnType)
      val allTpNames = fn.typeParameters.map(_.name)
      val tpClause = allTpNames.mkString("[", ", ", "]")

      // ClassTag using clauses for reified type params
      val classTagUsing = reifiedTps.map(tp => s"ct${tp.name}: scala.reflect.ClassTag[${tp.name}]").mkString(", ")

      // Generate body based on function name + receiver pattern
      val receiverCls = fn.receiverType.className
      val bodyOpt = fn.name match
        case "filterIsInstance"
            if fn.parameters.isEmpty &&
              (receiverCls.contains("Iterable") || receiverCls.contains("Collection") ||
                receiverCls.contains("List")) =>
          // filter elements by instanceof check → returns java.util.List
          val r = reifiedTps.head.name
          Some(s"""{ val _result = new java.util.ArrayList[$r](); val _it = self.iterator(); while (_it.hasNext) { val _e = _it.next(); if (ct$r.runtimeClass.isInstance(_e)) _result.add(_e.asInstanceOf[$r]) }; _result }""")
        case "filterIsInstance" if fn.parameters.isEmpty && receiverCls.contains("Sequence") =>
          // filter Sequence elements by instanceof check → returns Sequence
          val r = reifiedTps.head.name
          Some(s"""new kotlin.sequences.Sequence[$r] { def iterator(): java.util.Iterator[$r] = new java.util.Iterator[$r] { private val it = self.iterator(); private var nextElem: $r = null.asInstanceOf[$r]; private var hasNextElem: Boolean = false; private def advance(): Unit = { while (it.hasNext && !hasNextElem) { val _e = it.next(); if (ct$r.runtimeClass.isInstance(_e)) { nextElem = _e.asInstanceOf[$r]; hasNextElem = true } } }; def hasNext: Boolean = { advance(); hasNextElem }; def next(): $r = { advance(); if (!hasNextElem) throw new NoSuchElementException(); hasNextElem = false; nextElem } } }""")
        case _ =>
          None

      bodyOpt.map { body =>
        val params = fn.parameters
          .map: p =>
            s"${p.name}: ${TypeMapper.toScala(p.paramType)}"
          .mkString(", ")
        val paramClause = if params.isEmpty then "" else s"($params)"

        // ClassTag must be on the def, not on the extension — otherwise Scala can't infer R
        // Use non-reified TPs on extension, reified TPs + ClassTag on the def
        val extTpClause = if nonReifiedTps.isEmpty then "" else nonReifiedTps.map(_.name).mkString("[", ", ", "]")
        val defTpClause = reifiedTps.map(_.name).mkString("[", ", ", "]")

        s"  extension $extTpClause(self: $receiverScala) {\n    def ${fn.name}$defTpClause$paramClause(using $classTagUsing): $returnType = $body\n  }"
      }
    }

  // ── Top-level inline functions ──────────────────────────────

  private val unsupportedTopLevelTypes = Set(
    "kotlin/coroutines/Continuation",
    "arrow/core/raise/RaiseAccumulate",
  )

  /** Build an inline def for a top-level Kotlin function like `with`, `repeat`, `either`, etc. */
  private def buildTopLevelDef(
    fn: KotlinTopLevelFunction,
    inlineBodies: Map[(String, String, Int), InlineDecompiler.BodyPattern] = Map.empty,
    verifiedTopLevelMethods: Set[(String, String, Int)] = Set.empty,
  ): Option[Defn.Def] =
    // Skip functions with unsupported types (coroutines, internal types)
    val allTypes = fn.returnType :: fn.parameters.map(_.paramType)
    def collectTypes(t: KotlinType): List[String] =
      t.className :: t.arguments.flatMap(_.argType.toList.flatMap(collectTypes))
    val allTypeNames = allTypes.flatMap(collectTypes).toSet
    Option.when(!allTypeNames.exists(n => unsupportedTopLevelTypes.contains(n) || n.contains("internal")))(fn).flatMap {
      fn =>
        // Skip functions with multiple function-type params in delegation mode (complex wrapping)
        val fnParamCount = fn.parameters.count(_.paramType.isFunctionType)

        val key = (fn.containingClass, fn.name, fn.parameters.size)
        val patternOpt = inlineBodies.get(key)
        // Try decompiled body first, fall back to JVM delegation for complex functions
        val bodyOpt =
          patternOpt.flatMap(generateTopLevelBody(_, fn)).orElse(generateTopLevelDelegation(fn, verifiedTopLevelMethods))
        bodyOpt.flatMap { body =>
          val hasContextFn = fn.parameters.exists(_.paramType.isExtensionFunctionType)
          val modsStr = if hasContextFn then "inline " else ""
          val returnType = TypeMapper.toScalaType(fn.returnType)
          val tpClause =
            if fn.typeParameters.isEmpty then ""
            else fn.typeParameters.map(_.name).mkString("[", ", ", "]")

          // Curried: separate function-type params into second param list for nice syntax
          val (regularParams, fnParams) = fn.parameters.partition(!_.paramType.isFunctionType)

          def paramStr(p: KotlinParam): String =
            val inlineMod = if p.paramType.isExtensionFunctionType then "inline " else ""
            val pType = TypeMapper.toScalaType(p.paramType).syntax
            s"$inlineMod${p.name}: $pType"

          val paramsStr =
            if fnParams.size == 1 && regularParams.nonEmpty then
              s"(${regularParams.map(paramStr).mkString(", ")})(${fnParams.map(paramStr).mkString(", ")})"
            else s"(${fn.parameters.map(paramStr).mkString(", ")})"

          val src =
            s"${modsStr}def ${backtickIfNeeded(fn.name)}$tpClause$paramsStr: ${returnType.syntax} = ${body.syntax}"
          src.parse[Stat].toOption.collect { case d: Defn.Def => d }
        }
    }

  private def backtickIfNeeded(name: String): String =
    if scalaKeywords.contains(name) then s"`$name`" else name

  /** Generate body for a top-level inline function */
  private def generateTopLevelBody(pattern: InlineDecompiler.BodyPattern, fn: KotlinTopLevelFunction): Option[Term] =
    pattern match
      case InlineDecompiler.BodyPattern.InvokeThenReturnResult =>
        // Pattern: block.invoke(receiver) → block(using receiver) or block(receiver)
        val fnParam = fn.parameters.find(_.paramType.isFunctionType)
        val receiverParam = fn.parameters.find(!_.paramType.isFunctionType)
        fnParam.map { fp =>
          val blockName = fp.name
          if fp.paramType.isExtensionFunctionType then
            receiverParam match
              case Some(rp) =>
                s"$blockName(using ${rp.name})".parse[Term].getOrElse(Term.Name(blockName))
              case None =>
                Term.Apply(Term.Name(blockName), Term.ArgClause(Nil))
          else
            receiverParam match
              case Some(rp) =>
                Term.Apply(Term.Name(blockName), Term.ArgClause(List(Term.Name(rp.name))))
              case None =>
                Term.Apply(Term.Name(blockName), Term.ArgClause(Nil))
        }
      case InlineDecompiler.BodyPattern.InvokeThenReturnSelf =>
        // Pattern: block.invoke(receiver); receiver
        val fnParam = fn.parameters.find(_.paramType.isFunctionType)
        val receiverParam = fn.parameters.find(!_.paramType.isFunctionType)
        for
          fp <- fnParam
          rp <- receiverParam
        yield
          val invokeExpr =
            if fp.paramType.isExtensionFunctionType then
              s"${fp.name}(using ${rp.name})".parse[Term].getOrElse(Term.Name(fp.name))
            else Term.Apply(Term.Name(fp.name), Term.ArgClause(List(Term.Name(rp.name))))
          Term.Block(List(invokeExpr, Term.Name(rp.name)))
      case InlineDecompiler.BodyPattern.ChainedCall(links) =>
        generateTopLevelChainedCall(links, fn)
      case _ => None

  /**
   * Generate a chained call body for a top-level function (no `self` receiver — all args from fn.parameters).
   *
   * For top-level functions the first link's args come entirely from fn.parameters (not from `self`).
   * Uses the same buildChainString helper as InlineDecompiler, but with a top-level-adapted param queue.
   *
   * For a static first link with argCount N: consumes N params from the queue.
   * For subsequent static links: prev result is the first arg, remaining N-1 from queue.
   * Only handles chains up to length 3 (same limit as extension function chains).
   */
  private def generateTopLevelChainedCall(links: List[InlineDecompiler.ChainLink], fn: KotlinTopLevelFunction)
    : Option[Term] =
    if links.size > 3 then return None
    val paramNames = fn.parameters.map(_.name)
    buildTopLevelChainString(links, paramNames).flatMap(_.parse[Term].toOption)

  private def buildTopLevelChainString(links: List[InlineDecompiler.ChainLink], paramQueue0: List[String])
    : Option[String] =
    if links.size > 3 then return None

    var paramQueue = paramQueue0
    var exprSoFar = ""
    var ok = true

    links.zipWithIndex.foreach: (link, idx) =>
      if ok then
        val fqOwner = link.owner.replace('/', '.')
        val extraStrs = link.extraArgs.map(a => renderTopLevelExtraArg(a, link.name))

        if idx == 0 then
          if link.isStatic then
            // Static first link for top-level: all argCount args come from paramQueue (no self)
            val needed = link.argCount - link.extraArgs.size
            if needed < 0 || needed > paramQueue.size then ok = false
            else
              val consumed = paramQueue.take(needed)
              paramQueue = paramQueue.drop(needed)
              val allArgs = consumed ++ extraStrs
              if allArgs.isEmpty then exprSoFar = s"$fqOwner.${link.name}"
              else exprSoFar = s"$fqOwner.${link.name}(${allArgs.mkString(", ")})"
          else
            // Virtual first link for top-level: first param is receiver
            if paramQueue.isEmpty then ok = false
            else
              val receiver = paramQueue.head
              paramQueue = paramQueue.tail
              val needed = link.argCount - link.extraArgs.size
              if needed < 0 || needed > paramQueue.size then ok = false
              else
                val consumed = paramQueue.take(needed)
                paramQueue = paramQueue.drop(needed)
                val allArgs = consumed ++ extraStrs
                if allArgs.isEmpty then exprSoFar = s"$receiver.${link.name}"
                else exprSoFar = s"$receiver.${link.name}(${allArgs.mkString(", ")})"
        else if link.isStatic then
          // Static subsequent: prev result is first arg, remaining from paramQueue
          val needed = link.argCount - 1 - link.extraArgs.size
          if needed < 0 || needed > paramQueue.size then ok = false
          else
            val consumed = paramQueue.take(needed)
            paramQueue = paramQueue.drop(needed)
            val allArgs = (exprSoFar :: consumed) ++ extraStrs
            exprSoFar = s"$fqOwner.${link.name}(${allArgs.mkString(", ")})"
        else
          // Virtual subsequent: prev result is receiver
          val needed = link.argCount - link.extraArgs.size
          if needed < 0 || needed > paramQueue.size then ok = false
          else
            val consumed = paramQueue.take(needed)
            paramQueue = paramQueue.drop(needed)
            val allArgs = consumed ++ extraStrs
            if allArgs.isEmpty then exprSoFar = s"$exprSoFar.${link.name}"
            else exprSoFar = s"$exprSoFar.${link.name}(${allArgs.mkString(", ")})"

    Option.when(ok && exprSoFar.nonEmpty)(exprSoFar)

  private def renderTopLevelExtraArg(arg: InlineDecompiler.ExtraArg, linkName: String): String =
    arg match
      case InlineDecompiler.StaticFieldArg(owner, name, _) => s"${owner.replace('/', '.')}.$name"
      case InlineDecompiler.IntConstArg(v) =>
        if linkName == "append" then s"'${escapeCharForChain(v.toChar)}'"
        else v.toString
      case InlineDecompiler.StringConstArg(v) => s""""$v""""

  private def escapeCharForChain(c: Char): String = c match
    case '\n' => "\\n"
    case '\t' => "\\t"
    case '\r' => "\\r"
    case '\'' => "\\'"
    case '\\' => "\\\\"
    case other => other.toString

  /**
   * Generate a JVM delegation body for top-level functions whose bytecode can't be decompiled.
   * Wraps Scala context functions / lambdas into Kotlin Function1 and delegates to the static method.
   * Only for functions with extension function type params (context functions like either, nullable).
   */
  private def generateTopLevelDelegation(
    fn: KotlinTopLevelFunction,
    verifiedTopLevelMethods: Set[(String, String, Int)] = Set.empty,
  ): Option[Term] =
    // Only generate for functions with extension function type params (need ?=> bridge)
    val hasExtFnParam = fn.parameters.exists(_.paramType.isExtensionFunctionType)
    val verifyKey = (fn.targetClass, fn.name, fn.parameters.size)
    val overloadCount = verifiedTopLevelMethods.count(m => m._1 == fn.targetClass && m._2 == fn.name)

    if !hasExtFnParam || !verifiedTopLevelMethods.contains(verifyKey) || overloadCount > 1 then None
    else
      val targetClass = fn.targetClass.split('/').last
      val retType = TypeMapper.toScala(fn.returnType)

      // Build val bindings + adapted args, using .asInstanceOf (no type param) to let Scala infer
      val bindings = mutable.ListBuffer.empty[String]
      var unsupportedArity = false
      val argNames = fn.parameters.zipWithIndex.map { (p, i) =>
        if p.paramType.isFunctionType then
          val wrapper =
            if p.paramType.isExtensionFunctionType then
              s"new kotlin.jvm.functions.Function1[Any, Any] { def invoke(_r: Any): Any = ${p.name}(using _r.asInstanceOf) }"
            else
              val arity = p.paramType.arguments.size - 1
              if arity >= 0 && arity <= 22 then functionNWrapper(arity, p.name)
              else
                unsupportedArity = true
                ""
          val varName = s"_adapted$i"
          bindings += s"val $varName: Any = $wrapper"
          s"$varName.asInstanceOf"
        else p.name
      }

      if unsupportedArity then None
      else
        val callStr =
          s"{ ${bindings.mkString("; ")}; $targetClass.${fn.name}(${argNames.mkString(", ")}).asInstanceOf[$retType] }"
        callStr.parse[Term].toOption

  /**
   * Build an anonymous FunctionN wrapper string for a Scala lambda with the given arity.
   * Produces: new kotlin.jvm.functions.FunctionN[Any, …, Any] { def invoke(_arg0: Any, …): Any = paramName(_arg0.asInstanceOf, …) }
   * Supports arity 0–22.
   */
  private def functionNWrapper(arity: Int, paramName: String): String =
    val anyTypes = List.fill(arity + 1)("Any").mkString(", ")
    val argNames = (0 until arity).map(i => s"_arg$i").toList
    val params = argNames.map(n => s"$n: Any").mkString(", ")
    val body = argNames.map(n => s"$n.asInstanceOf").mkString(", ")
    s"new kotlin.jvm.functions.Function$arity[$anyTypes] { def invoke($params): Any = $paramName($body) }"

  // ── Scalameta helpers ──────────────────────────────────────

  private val scalaKeywords = Set(
    "type",
    "val",
    "var",
    "def",
    "class",
    "object",
    "trait",
    "enum",
    "match",
    "case",
    "if",
    "else",
    "for",
    "while",
    "do",
    "return",
    "throw",
    "try",
    "catch",
    "finally",
    "yield",
    "given",
    "using",
    "then",
    "lazy",
    "override",
    "abstract",
    "final",
    "sealed",
    "private",
    "protected",
    "import",
    "export",
    "package",
    "new",
    "extends",
    "with",
    "this",
    "super",
    "true",
    "false",
    "null",
  )

  private def termName(name: String): Term.Name =
    Term.Name(name)

  /** Non-deprecated Term.Apply */
  private def applyTerm(fun: Term, args: List[Term]): Term.Apply =
    Term.Apply(fun, Term.ArgClause(args))

  /** Non-deprecated Defn.Def */
  private def defDef(name: Term.Name, params: List[Term.Param], returnType: Type, body: Term, mods: List[Mod] = Nil)
    : Defn.Def =
    val paramClause = Member.ParamClauseGroup(Type.ParamClause(Nil), List(Term.ParamClause(params)))
    Defn.Def(mods, name, List(paramClause), Some(returnType), body)

  // ── Filtering helpers (unchanged) ──────────────────────────

  private def isInternalOrUnsupported(ext: KotlinExtensionFunction): Boolean =
    val cls = ext.containingClass
    internalPackages.exists(pkg => cls.startsWith(pkg)) ||
    unsupportedReceiverTypes.contains(ext.receiverType.className) ||
    problematicReceivers.contains(ext.receiverType.className) || ext.receiverType.className.contains("internal") ||
    ext.returnType.className.contains("internal") ||
    ext.parameters.exists(_.paramType.className.contains("internal")) ||
    ext.parameters.exists(p => !p.isVararg && problematicReceivers.contains(p.paramType.className)) ||
    problematicReceivers.contains(ext.returnType.className)

  private def isSimpleType(ext: KotlinExtensionFunction): Boolean =
    val paramsOk = ext.parameters.forall { p =>
      // Allow Function0..Function22 params for inline (decompiled by InlineDecompiler or wrapped via functionNWrapper).
      // Phase 33: arity guard widened from `<= 2` to `nonEmpty` to enable Function2+ bridge emission for zip/zipWithNext.
      //   (Arity 2 cases require `ext.isInline` per the original gate — Phase 33 closed inline arity-2 only.)
      // Phase 35 (FUNCN-01): arity 3..22 no longer requires `ext.isInline` — non-inline arrow.core.IterableKt.zip
      //   / SequenceKt.zip / MapKt.zip / RaiseKt zipOrAccumulate now reach adaptFunctionArg which wraps via
      //   functionNWrapper(arity, pName). InlineDecompiler still wins on real inline bodies via
      //   decompiledBody.getOrElse(wrappedDirectCall) at line 857 — this gate flip only changes WHICH
      //   non-inline arity-3+ functions reach emission, not how inline functions are decompiled.
      // Arity 0/1/2: keep `ext.isInline` requirement (Phase 33 invariant preserved — Function0/Function1/
      //   Function2 wrappers only emit for inline extensions). Production audit (FEATURES.md) confirmed
      //   all arity-0/1 fns in scope are inline; arity-2 non-inline cases are deliberately left gated
      //   because opening them at the 7-jar example/compile scope leaks broken InlineDecompiler outputs
      //   masked by CompileTestHarness Pass-2 infrastructure failures (Dotty internal "duplicate type
      //   Error" assertion when too many newly-emitted fns are validated together — observed during
      //   Plan 35-01 execution; tracked as FUNCN-FOLLOWUP for v3 once compile-test harness is hardened).
      //   FEATURES.md production scope has 0 non-inline arity-0/1 cases and ~6 non-inline arity-2 cases
      //   (e.g. arrow Map.padZip, RaiseKt zipOrAccumulate arity-2 overloads); the Function3+ unlock
      //   (~135 fns: 91 stdlib inline + 43 arrow non-inline + 1 kotlinx-io) covers the FUNCN-04 method
      //   yield without admitting arity-2 non-inline.
      // Extension function types (T.() -> R → ?=>) are allowed too — generated as inline def
      val isFn = p.paramType.isFunctionType
      val fnArity = if isFn then p.paramType.arguments.size - 1 else -1
      val fnOk =
        isFn && !p.paramType.isNullable && (
          (fnArity >= 3 && fnArity <= 22) || // Phase 35 FUNCN-01: arity 3..22 (no inline gate)
            (ext.isInline && fnArity >= 0 && fnArity <= 2) // Phase 33 invariant preserved: arity 0/1/2 require inline
        )
      val nonFnOk = !isFn && !p.paramType.className.contains(KtReflectPrefix) &&
        !p.paramType.className.contains("internal")
      fnOk || nonFnOk
    }
    val returnOk = !ext.returnType.className.startsWith(KtFunctionPrefix) &&
      !ext.returnType.className.contains("internal")
    paramsOk && returnOk

  private def isRawScalaType(scalaType: String): Boolean =
    val rawTypes = Set(
      "Array",
      "java.util.List",
      "java.util.Set",
      "java.util.Map",
      "java.util.Collection",
      "java.util.Iterator",
      "java.util.Enumeration",
      "java.lang.Iterable",
      "java.lang.Comparable",
      "Comparable",
      "java.util.Comparator",
      "kotlin.Pair",
      "kotlin.Triple",
      "kotlin.sequences.Sequence",
      "java.util.Optional",
      "java.util.stream.Stream",
      "java.util.stream.Collector",
    )
    rawTypes.contains(scalaType)

  /**
   * Metadata for a deprecated-and-removed JVM method.
   * Used in `deprecatedRemovedMethods` to classify methods that were deprecated in a Kotlin
   * version and subsequently removed from the JVM facade.
   */
  private case class DeprecatedRemovalInfo(since: String, replacement: Option[String])

  /**
   * Methods deprecated in a Kotlin release whose JVM static was removed from the facade.
   * Only entries with a viable replacement are listed here; those emit @deprecated redirects.
   * Key: (containingClass, methodName).
   *
   * Plan 19.1-03: removed maxWithOrNull/minWithOrNull entries (replacement=None) — no viable target,
   * so they fall through to missingJvmClassMethods classification instead.
   */
  private val deprecatedRemovedMethods: Map[(String, String), DeprecatedRemovalInfo] = Map(
    ("kotlin/collections/ArraysKt___ArraysJvmKt", "max") -> DeprecatedRemovalInfo("Kotlin 1.7", Some("maxOrNull")),
    ("kotlin/collections/ArraysKt___ArraysJvmKt", "min") -> DeprecatedRemovalInfo("Kotlin 1.7", Some("minOrNull")),
  )

  /**
   * Methods that were replaced by an *OrNull variant but that *OrNull variant is also absent from the facade.
   * These are classified as inherent SkipReason.FacadeReplacedByOrNull (isAvoidable = false).
   * Key: (containingClass, methodName) → orNull replacement name.
   */
  private val facadeReplacedByOrNull: Map[(String, String), String] = Map(
    ("kotlin/collections/CollectionsKt___CollectionsJvmKt", "maxWith") -> "maxWithOrNull",
    ("kotlin/collections/CollectionsKt___CollectionsJvmKt", "minWith") -> "minWithOrNull",
  )

  /**
   * JVM-only containingClass + method combos where the static delegate doesn't actually expose the method.
   * These are typically inline functions that got deferred to a multi-file facade that is missing that method,
   * or methods that were moved between JVM-variant classes.
   * Key: (containingClass, methodName) → reason string explaining why the method is missing.
   * Note: find/findLast on arrays are NOT listed here — they generate normally via adaptFunctionArg.
   * Note: Sequences maxWith/minWith are NOT listed here — they pass through BytecodeVerifier directly.
   * Note: max/min on ArraysJvmKt and maxWith/minWith on CollectionsJvmKt are in deprecatedRemovedMethods
   *       or facadeReplacedByOrNull above.
   */
  private val missingJvmClassMethods: Map[(String, String), String] = Map(
    // Note: ("kotlin/io/ByteStreamsKt", "inputStream") removed in Phase 32-01 — both 0-arg and 3-arg variants
    // now generate via InlineDecompiler Constructor pattern (Constructor("java/io/ByteArrayInputStream", 1/3)).
    // Single map key covers both variants; removing it unblocks both simultaneously per RESEARCH.md Pitfall 6.
    // Phase 33 close-out: zip + zipWithNext removed from this map.
    // Both methods now generate via Function2 bridge emission once isSimpleType (line 1291) accepts
    //   arity >= 2 inline function-type params and adaptFunctionArg (line 902) wraps them via
    //   functionNWrapper. See 33-RESEARCH.md "The Two Blockers in Full Detail".
    // Phase 32 close-out: inputStream + elementAt + sumOf removed from this map.
    // inputStream + elementAt: InlineDecompiler Constructor/Delegation patterns (Plan 32-01).
    // sumOf BigDecimal/BigInteger: hand-template via verifiedHandTemplate (Plan 32-02; bytecode names
    //   sumOfBigDecimal/sumOfBigInteger don't match Kotlin metadata "sumOf" — see 32-RESEARCH.md).
    // See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
    //     .planning/phases/32-inline-body-decomp-expansion/
    // Plan 19.1-03: maxWithOrNull/minWithOrNull had DeprecatedRemovalInfo(replacement=None) — no viable redirect target.
    // Removed from deprecatedRemovedMethods; classified here as MissingFacadeMethod instead.
    // These are removed-with-no-replacement cases; JVM facade does not contain these statics.
    ("kotlin/collections/CollectionsKt___CollectionsJvmKt", "maxWithOrNull") ->
      "deprecated and removed in Kotlin 1.7 with no viable replacement; no JVM static in facade",
    ("kotlin/collections/CollectionsKt___CollectionsJvmKt", "minWithOrNull") ->
      "deprecated and removed in Kotlin 1.7 with no viable replacement; no JVM static in facade",
    // Phase 30 NULLSHIM-04: ArraysKt___ArraysJvmKt contentEquals + contentDeepEquals are inline-only in Kotlin
    // stdlib (@kotlin.jvm.JvmName-annotated inline fns delegating to java.util.Arrays.equals/deepEquals).
    // No JVM static exists; runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala provides
    // hand-written nullable-receiver shims for all 10 cases (9 typed contentEquals + 1 contentDeepEquals).
    // Both method-name keys cover all 10 dedup-collapsed entries; the dedup logic in CodeGenerator handles
    // the per-typed-array overload variants under a single key, mirroring the (StringsKt___StringsJvmKt, sumOf)
    // entry which similarly covers BigDecimal + BigInteger variants under one key.
    // See .planning/phases/30-runtime-array-shims/30-CONTEXT.md and SKIP-INVESTIGATION.md.
    ("kotlin/collections/ArraysKt___ArraysJvmKt", "contentEquals") ->
      "runtime shim provides extension (ArrayContentEqualsSyntax.scala)",
    ("kotlin/collections/ArraysKt___ArraysJvmKt", "contentDeepEquals") ->
      "runtime shim provides extension (ArrayContentEqualsSyntax.scala)",
  )

  /**
   * Classes where ALL extensions should be skipped because the class is JVM-only and methods aren't exposed.
   * Key: containingClass → reason string.
   *
   * Plan 19.1-02 fix-in-place: removed two over-broad entries:
   *   - "kotlin/text/StringsKt__StringsJvmKt" (single underscore): class does NOT exist in the
   *     kotlin-stdlib jar (`javap` returns "Error: class not found"). Dead code entry.
   *   - "kotlin/text/StringsKt___StringsJvmKt" (triple underscore): was over-broad — 5 methods
   *     (toSortedSet, max, maxWith, min, minWith) have real JVM statics and can generate.
   *     The 2 inline-only methods (elementAt, sumOf) are now listed in missingJvmClassMethods above.
   * See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
   */
  private val skipContainingClasses: Map[String, String] = Map.empty

  private def missingJvmClassReason(ext: KotlinExtensionFunction): Option[SkipReason] =
    skipContainingClasses
      .get(ext.containingClass)
      .map(reason => SkipReason.MissingFacadeClass(ext.containingClass, reason))
      .orElse(
        deprecatedRemovedMethods
          .get((ext.containingClass, ext.name))
          .map(info => SkipReason.DeprecatedRemoved(ext.containingClass, ext.name, info.since, info.replacement)),
      )
      .orElse(
        facadeReplacedByOrNull
          .get((ext.containingClass, ext.name))
          .map(replacement => SkipReason.FacadeReplacedByOrNull(ext.containingClass, ext.name, replacement)),
      )
      .orElse(
        missingJvmClassMethods
          .get((ext.containingClass, ext.name))
          .map(reason => SkipReason.MissingFacadeMethod(ext.containingClass, ext.name, reason)),
      )

  /**
   * Check if any NON-VARARG parameter has an Array type with OUT-variance concrete type argument.
   * Array[out T] in Kotlin metadata becomes Array[? <: T] in Scala, which doesn't match
   * the JVM overload Array[T] — causing "None of the overloaded alternatives match" errors.
   * NOTE: vararg params naturally have OUT variance in Kotlin metadata (Array<out FileAttribute<*>>)
   * — those should NOT be filtered since the vararg is rendered as T* in Scala.
   */
  private def hasOutVarianceArrayParam(ext: KotlinExtensionFunction): Boolean =
    ext.parameters.exists { p =>
      !p.isVararg && p.paramType.className == KtArray &&
      p.paramType.arguments.exists(a => a.variance == TypeVariance.Out && a.argType.isDefined)
    }

  /**
   * Generic container classes — when parameterized with Kotlin primitives, cause boxing mismatches.
   * E.g. List<Char> at JVM level uses Character, but generated Scala sees Char (unboxed).
   * Includes both java.util.* and kotlin.collections.* since both map to JVM boxed types.
   */
  private val javaGenericContainers = Set(
    "java/util/List",
    "java/util/Set",
    "java/util/Map",
    "java/util/Collection",
    "java/util/Iterator",
    "java/util/Enumeration",
    "java/lang/Iterable",
    "java/util/HashSet",
    "java/util/TreeSet",
    "java/util/LinkedHashSet",
    "java/util/SortedSet",
    "java/util/NavigableSet",
    "java/util/ArrayList",
    "java/util/LinkedList",
    "java/util/HashMap",
    "java/util/TreeMap",
    "java/util/LinkedHashMap",
    "java/util/SortedMap",
    "java/util/NavigableMap",
    // Comparator<Int> at JVM level is Comparator<Integer> (boxed)
    "java/util/Comparator",
    "java/util/stream/Stream",
    "java/util/stream/DoubleStream",
    "java/util/stream/IntStream",
    "java/util/stream/LongStream",
    // Kotlin collection types (map to java.util.* at JVM level — same boxing issue)
    "kotlin/collections/List",
    "kotlin/collections/MutableList",
    "kotlin/collections/Set",
    "kotlin/collections/MutableSet",
    "kotlin/collections/Map",
    "kotlin/collections/MutableMap",
    "kotlin/collections/Collection",
    "kotlin/collections/MutableCollection",
    "kotlin/collections/Iterable",
    "kotlin/collections/MutableIterable",
    "kotlin/collections/Iterator",
    "kotlin/collections/MutableIterator",
    "kotlin/sequences/Sequence",
    // Kotlin tuple types (generic, use boxed types at JVM level)
    "kotlin/Pair",
    "kotlin/Triple",
    // Kotlin collections extras (IndexedValue wraps element → boxed)
    "kotlin/collections/IndexedValue",
    // ClosedRange<Int> at JVM level is ClosedRange<Integer> (boxed)
    "kotlin/ranges/ClosedRange",
    // Floating-point ranges (boxing: ClosedFloatingPointRange<Double> uses java.lang.Double at JVM level)
    "kotlin/ranges/ClosedFloatingPointRange",
    "kotlin/ranges/OpenEndRange",
  )

  /**
   * Check whether a type has a Java generic container parameterized with a Kotlin primitive.
   * Such types cause boxing mismatches: JVM uses boxed types, Scala uses unboxed.
   */
  private def hasJavaContainerPrimitiveBoxing(t: KotlinType): Boolean =
    (javaGenericContainers.contains(t.className) &&
      t.arguments.exists(_.argType.exists(a => kotlinPrimitiveSet.contains(a.className)))) ||
      t.arguments.exists(_.argType.exists(hasJavaContainerPrimitiveBoxing))

  /**
   * Check if a method references type parameters that aren't bound by the receiver or the method itself.
   * Also catches raw generic receivers (no type args) whose method-only type params produce invalid extensions.
   * E.g. AtomicReference (without [T]) with method returning T → extension(self: AtomicReference) returning T (invalid).
   */
  private def hasUnboundTypeParams(ext: KotlinExtensionFunction): Boolean =
    val methodTpNames = ext.typeParameters.map(_.name).toSet
    val receiverTpNames = ext.receiverType.arguments
      .flatMap(_.argType)
      .collect {
        case t if t.className.startsWith("__TP__") => t.className.stripPrefix("__TP__")
      }
      .toSet
    val boundNames = methodTpNames ++ receiverTpNames
    def collectTpRefs(t: KotlinType): Set[String] =
      val self = if t.className.startsWith("__TP__") then Set(t.className.stripPrefix("__TP__")) else Set.empty
      self ++ t.arguments.flatMap(_.argType.toList.flatMap(collectTpRefs))
    val allRefs = collectTpRefs(ext.returnType) ++ ext.parameters.flatMap(p => collectTpRefs(p.paramType))
    // Unbound refs: type params referenced in return/params that aren't bound by method or receiver
    val hasUnbound = (allRefs -- boundNames).nonEmpty
    // Raw generic receiver: a CONCRETE receiver class has no type args but method-only type params
    // appear in allRefs. This catches AtomicReference (raw, no [T]) with getValue returning T.
    // Does NOT apply when receiver IS a type param (e.g. let on T — receiver __TP__T is fine).
    // Exception (Phase 33): if ALL method type params appear in function-type parameters (lambda params),
    // the type is properly bound at the call site (e.g. zip[V](transform: (Char,Char) => V) — V is
    // inferred from the lambda). Such functions are NOT raw-generic-receiver cases.
    val isConcreteReceiver = !ext.receiverType.className.startsWith("__TP__")
    val allMethodTpsBoundInFnParams = methodTpNames.forall: tp =>
      ext.parameters.exists: p =>
        p.paramType.isFunctionType && collectTpRefs(p.paramType).contains(tp)
    val hasRawGenericReceiver = isConcreteReceiver && ext.receiverType.arguments.isEmpty && methodTpNames.nonEmpty &&
      allRefs.intersect(methodTpNames).nonEmpty && !allMethodTpsBoundInFnParams
    hasUnbound || hasRawGenericReceiver

  private def hasUnboundTypeParamsInProp(p: KotlinExtensionProperty): Boolean =
    val receiverTpNames = p.receiverType.arguments
      .flatMap(_.argType)
      .collect {
        case t if t.className.startsWith("__TP__") => t.className.stripPrefix("__TP__")
      }
      .toSet
    def collectTpRefs(t: KotlinType): Set[String] =
      val self = if t.className.startsWith("__TP__") then Set(t.className.stripPrefix("__TP__")) else Set.empty
      self ++ t.arguments.flatMap(_.argType.toList.flatMap(collectTpRefs))
    val refs = collectTpRefs(p.returnType)
    (refs -- receiverTpNames).nonEmpty

  private def hasNothingType(t: KotlinType): Boolean =
    t.className == KtNothing || t.arguments.exists(_.argType.exists(hasNothingType))

  private def hasOperatorName(name: String): Boolean =
    name.startsWith("get-") || name.startsWith("set-") || name.contains("$")

  private def dedupProps(props: List[KotlinExtensionProperty]): List[KotlinExtensionProperty] =
    val seen = mutable.Set.empty[String]
    props
      .filter: p =>
        if seen.contains(p.name) then false
        else
          seen += p.name
          true
      .sortBy(_.name)

  /**
   * Build a stable string key for a KotlinType that includes type arguments.
   *  Required for sumOf overload disambiguation: both BigDecimal and BigInteger variants have
   *  selector: kotlin/Function1 but with different type arguments (Char->BigDecimal vs Char->BigInteger).
   *  Without argument information, dedup would collapse them as OverloadConflict (see 32-RESEARCH.md Pitfall 3).
   */
  private def typeKey(t: KotlinType): String =
    if t.arguments.isEmpty then t.className
    else t.className + "<" + t.arguments.map(a => a.argType.map(typeKey).getOrElse("*")).mkString(",") + ">"

  private def dedup(
    fns: List[KotlinExtensionFunction],
    skippedMethods: mutable.ListBuffer[(KotlinExtensionFunction, SkipReason)],
  ): List[KotlinExtensionFunction] =
    val seen = mutable.Set.empty[String]
    fns
      .filter: fn =>
        val key = fn.name + "(" + fn.parameters.map(p => typeKey(p.paramType)).mkString(",") + ")"
        if seen.contains(key) then
          skippedMethods += ((fn, SkipReason.OverloadConflict(fn.name)))
          false
        else
          seen += key
          true
      .sortBy(fn => (fn.name, fn.parameters.size))
