package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}
import munit.FunSuite

class WrapperGeneratorTest extends FunSuite:

  val durationInfo = InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long"))
  val uintInfo = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))

  val nelInfo = InlineClassInfo(
    "arrow/core/NonEmptyList",
    "all",
    KotlinType("kotlin/collections/List", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
    typeParams = List("E"),
  )
  val nsetInfo = InlineClassInfo(
    "arrow/core/NonEmptySet",
    "elements",
    KotlinType("kotlin/collections/Set", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
    typeParams = List("E"),
  )

  // Test 1: generate returns one entry per InlineClassInfo
  test("generate returns one file entry per InlineClassInfo") {
    val result = WrapperGenerator.generate(List(durationInfo, uintInfo))
    assertEquals(result.wrapperFiles.size, 2)
  }

  // Test 2: Duration wrapper content
  // Duration (kotlin.time.Duration) is a conflicting Kotlin stdlib class — its JVM classfile
  // uses special encoding that the Scala 3 compiler cannot parse. WrapperGenerator generates
  // a type alias + factory function instead of an opaque type to avoid companion-object name
  // collision. The factory has NO explicit return type annotation to prevent classfile lookup.
  test("Duration wrapper contains correct package, type alias and factory (conflicting class)") {
    val result = WrapperGenerator.generate(List(durationInfo))
    val content = result.wrapperFiles.values.head
    assert(content.contains("package kotlin.time"), s"Missing package declaration, got:\n$content")
    assert(content.contains("type Duration = Long"), s"Missing type alias, got:\n$content")
    assert(!content.contains("opaque type Duration"), s"Should NOT have opaque type (conflicting class), got:\n$content")
    // Factory MUST NOT have explicit return type annotation (would trigger classfile lookup)
    assert(
      content.contains("inline def Duration(rawValue: Long) = rawValue"),
      s"Missing factory function, got:\n$content",
    )
  }

  // Test 3: UInt wrapper content
  // UInt (kotlin.UInt) is also a conflicting Kotlin stdlib class — same type alias + factory pattern.
  test("UInt wrapper contains correct package, type alias and factory (conflicting class)") {
    val result = WrapperGenerator.generate(List(uintInfo))
    val content = result.wrapperFiles.values.head
    assert(content.contains("package kotlin"), s"Missing package declaration, got:\n$content")
    assert(content.contains("type UInt = Int"), s"Missing type alias, got:\n$content")
    assert(!content.contains("opaque type UInt"), s"Should NOT have opaque type (conflicting class), got:\n$content")
    // Factory MUST NOT have explicit return type annotation (would trigger classfile lookup)
    assert(content.contains("inline def UInt(data: Int) = data"), s"Missing factory function, got:\n$content")
  }

  // Test 4: file naming convention
  test("file naming convention uses underscored package path with _wrapper suffix") {
    val result = WrapperGenerator.generate(List(durationInfo, uintInfo))
    assert(
      result.wrapperFiles.contains("kotlin_time_Duration_wrapper.scala"),
      s"Missing Duration key, keys: ${result.wrapperFiles.keys}",
    )
    assert(
      result.wrapperFiles.contains("kotlin_UInt_wrapper.scala"),
      s"Missing UInt key, keys: ${result.wrapperFiles.keys}",
    )
  }

  // Test 5: type alias fallback
  test("renderTypeAliasFallback generates package and type alias without opaque") {
    val content = WrapperGenerator.renderTypeAliasFallback(durationInfo)
    assert(content.contains("package kotlin.time"), s"Missing package, got:\n$content")
    assert(content.contains("type Duration = Long"), s"Missing type alias, got:\n$content")
    assert(!content.contains("opaque"), s"Should NOT contain 'opaque', got:\n$content")
  }

  // Test 6: SkipReason.WrapperCompileFailed model
  test("SkipReason.WrapperCompileFailed has className and detail fields") {
    val reason: SkipReason.WrapperCompileFailed =
      SkipReason.WrapperCompileFailed("kotlin/time/Duration", "some error")
    assertEquals(reason.className, "kotlin/time/Duration")
    assertEquals(reason.detail, "some error")
  }

  // Test 7: generated wrapper compiles via CompileTestHarness
  test("generated Duration wrapper compiles without errors") {
    val result = WrapperGenerator.generate(List(durationInfo))
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(harness.failures, Nil, s"Expected no compile failures, got: ${harness.failures}")
  }

  // Tests for kotlin/Result support (generic inline class)
  val resultInfo = InlineClassInfo(
    "kotlin/Result",
    "value",
    KotlinType("__TP__T", isNullable = true),
    typeParams = List("T"),
  )

  // Test 8: kotlin/Result bypasses conflict detection and gets opaque type
  test("kotlin/Result is not treated as conflicting — gets opaque type wrapper") {
    val result = WrapperGenerator.generate(List(resultInfo))
    val content = result.wrapperFiles.values.head
    assert(content.contains("opaque type Result[T]"), s"Expected opaque type Result[T], got:\n$content")
    assert(!content.contains("type Result = "), s"Should NOT have type alias for Result, got:\n$content")
    // After generate, classesWithOpaqueWrapper must contain kotlin/Result
    assert(
      result.classesWithOpaqueWrapper.contains("kotlin/Result"),
      s"classesWithOpaqueWrapper should contain kotlin/Result, got: ${result.classesWithOpaqueWrapper}",
    )
  }

  // Test 9: generate populates inlineClassPropNames registry
  test("generate populates inlineClassPropNames with underlying property name") {
    val result = WrapperGenerator.generate(List(resultInfo, durationInfo))
    assertEquals(
      result.inlineClassPropNames.get("kotlin/Result"),
      Some("value"),
      "Expected kotlin/Result -> value in inlineClassPropNames",
    )
    assertEquals(
      result.inlineClassPropNames.get("kotlin/time/Duration"),
      Some("rawValue"),
      "Expected kotlin/time/Duration -> rawValue in inlineClassPropNames",
    )
  }

  // Test 10: generated Result wrapper contains correct generic opaque type structure
  test("Result wrapper contains opaque type Result[T] = T | Null with typed factory and extension") {
    val result = WrapperGenerator.generate(List(resultInfo))
    val content = result.wrapperFiles.values.head
    assert(content.contains("opaque type Result[T]"), s"Missing opaque type Result[T], got:\n$content")
    // Nullable underlying type: T | Null
    assert(
      content.contains("T | Null"),
      s"Expected T | Null as underlying type, got:\n$content",
    )
    // Typed factory
    assert(
      content.contains("inline def apply[T]"),
      s"Missing typed factory apply[T], got:\n$content",
    )
    // Typed extension
    assert(
      content.contains("extension [T]"),
      s"Missing typed extension [T], got:\n$content",
    )
  }

  // Test 11: proxy methods contain setAccessible(true)
  test("proxy methods in renderWrapper use setAccessible(true) before invoke") {
    val implFns = List(
      KotlinExtensionFunction(
        name = "isSuccess-impl",
        receiverType = KotlinType("kotlin/Result"),
        returnType = KotlinType("kotlin/Boolean"),
        parameters = Nil,
        containingClass = "kotlin/Result",
        facadeClass = None,
      ),
    )
    val result = WrapperGenerator.generate(List(resultInfo), Map("kotlin/Result" -> implFns))
    val content = result.wrapperFiles.values.head
    assert(content.contains("setAccessible(true)"), s"Expected setAccessible(true) in proxy, got:\n$content")
  }

  // Test 12: generated Result wrapper compiles via CompileTestHarness
  test("generated Result[T] wrapper compiles without errors") {
    val result = WrapperGenerator.generate(List(resultInfo))
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(harness.failures, Nil, s"Expected no compile failures, got: ${harness.failures}")
  }

  // ── Phase 14: mangled operator proxy tests ─────────────────────────────────

  // Helper: synthetic mangled function fixture
  private def mkMangledFn(
    name: String,
    containingClass: String,
    paramTypes: List[KotlinType] = Nil,
    returnType: KotlinType = KotlinType("kotlin/Int"),
    isOperator: Boolean = true,
  ): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = name,
      receiverType = KotlinType(containingClass),
      returnType = returnType,
      parameters = paramTypes.zipWithIndex.map: (t, i) =>
        KotlinParam(s"p$i", t),
      containingClass = containingClass,
      facadeClass = None,
      isOperator = isOperator,
    )

  // T1a: renderConflictingWrapper with a mangled plus fixture emits backtick-quoted JVM name
  test("mangled operators: renderConflictingWrapper emits backtick-quoted JVM name for plus-LRDsOJo") {
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    WrapperGenerator.generate(List(icUInt)) // populate conflictingClassProxyObjects sidecar
    val mangledFn = mkMangledFn(
      name = "plus-LRDsOJo",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content =
      WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).wrapperFiles.values.head
    assert(
      content.contains("`plus-LRDsOJo`"),
      s"Expected backtick-quoted JVM name `plus-LRDsOJo` in proxy block, got:\n$content",
    )
    // Must NOT use $minus encoding
    assert(
      !content.contains("plus$minusLRDsOJo"),
      s"Proxy must NOT use $$minus encoding (Pitfall 2), got:\n$content",
    )
  }

  // T1b: arity offset — getParameterCount == 2 for a 1-param mangled function
  test("mangled operators: proxy uses getParameterCount == 2 for 1-param mangled function (arity offset)") {
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val mangledFn = mkMangledFn(
      name = "plus-LRDsOJo",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content =
      WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).wrapperFiles.values.head
    assert(
      content.contains("getParameterCount == 2"),
      s"Expected getParameterCount == 2 (1 receiver + 1 param = 2), got:\n$content",
    )
  }

  // T1c: literal JVM name string in reflection lookup (hyphen preserved, NOT $minus)
  test("mangled operators: reflection lookup uses literal string \"plus-LRDsOJo\" with hyphen") {
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val mangledFn = mkMangledFn(
      name = "plus-LRDsOJo",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content =
      WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).wrapperFiles.values.head
    assert(
      content.contains("\"plus-LRDsOJo\""),
      s"Expected literal string \"plus-LRDsOJo\" in reflection lookup (Pitfall 2), got:\n$content",
    )
  }

  // T1d: compareTo mangled fixture emits exactly one proxy def
  test("mangled operators: compareTo-7apg3OU fixture emits exactly one proxy def with backticked name") {
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val compareToFn = mkMangledFn(
      name = "compareTo-7apg3OU",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content =
      WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(compareToFn))).wrapperFiles.values.head
    assert(
      content.contains("`compareTo-7apg3OU`"),
      s"Expected backtick-quoted `compareTo-7apg3OU` in proxy, got:\n$content",
    )
    // Should appear exactly once as def (no duplicate)
    val defCount = "`compareTo-7apg3OU`".r.findAllIn(content).length
    assert(defCount == 1, s"Expected exactly 1 occurrence of `compareTo-7apg3OU`, got $defCount in:\n$content")
  }

  // T1e: renderWrapper (non-conflicting path) with mangled function
  test("mangled operators: renderWrapper (opaque type path) emits backtick-quoted proxy for mangled method") {
    val resultInfo2 =
      InlineClassInfo("kotlin/Result", "value", KotlinType("kotlin/Any", isNullable = true), typeParams = List("T"))
    val mangledFn = mkMangledFn(
      name = "isOk-XYZ123",
      containingClass = "kotlin/Result",
      paramTypes = Nil,
      returnType = KotlinType("kotlin/Boolean"),
    )
    val content =
      WrapperGenerator.generate(List(resultInfo2), Map("kotlin/Result" -> List(mangledFn))).wrapperFiles.values.head
    assert(
      content.contains("`isOk-XYZ123`"),
      s"Expected backtick-quoted `isOk-XYZ123` in renderWrapper proxy, got:\n$content",
    )
  }

  // T1f: mixed -impl + mangled non-impl — both proxies emitted in same block
  test("mangled operators: mixed -impl and mangled non-impl functions both appear in proxy block") {
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val implFn = mkMangledFn(
      name = "toInt-impl",
      containingClass = "kotlin/UInt",
      paramTypes = Nil,
      returnType = KotlinType("kotlin/Int"),
      isOperator = false,
    )
    val mangledFn = mkMangledFn(
      name = "plus-LRDsOJo",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content =
      WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(implFn, mangledFn))).wrapperFiles.values.head
    assert(
      content.contains("`toInt-impl`"),
      s"Expected `toInt-impl` in proxy block, got:\n$content",
    )
    assert(
      content.contains("`plus-LRDsOJo`"),
      s"Expected `plus-LRDsOJo` in proxy block alongside -impl, got:\n$content",
    )
  }

  // ── Phase 18-02: Arrow NEL/NSet wrapper generics ───────────────────────────

  // NEL-A: NonEmptyList wrapper with a direct-E-return proxy compiles and carries [E]
  test("NEL-A: NonEmptyList wrapper compiles via CompileTestHarness") {
    val getFn = KotlinExtensionFunction(
      name = "get-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("__TP__E"),
      parameters = List(KotlinParam("index", KotlinType("kotlin/Int"))),
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(List(nelInfo), Map("arrow/core/NonEmptyList" -> List(getFn)))
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(harness.failures, Nil, s"Expected no compile failures, got: ${harness.failures}")
    val content = result.wrapperFiles.values.head
    assert(content.contains("opaque type NonEmptyList[E]"), s"Missing opaque type, got:\n$content")
    assert(content.contains("extension [E]"), s"Missing extension [E], got:\n$content")
    // NEL-02 marker: method-level [E] must be emitted when return type directly references E
    assert(content.contains("`get-impl`[E]"), s"Expected `get-impl`[E] method-level type param (NEL-02), got:\n$content")
  }

  // NEL-B: proxy returning List<E> (nested type arg) must also be [E]-parameterized
  test("NEL-B: NonEmptyList proxy returning List[E] is type-parameterized (nested-arg recursion)") {
    val toListFn = KotlinExtensionFunction(
      name = "toList-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("kotlin/collections/List", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      parameters = Nil,
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(List(nelInfo), Map("arrow/core/NonEmptyList" -> List(toListFn)))
    val content = result.wrapperFiles.values.head
    // Smoking gun for NEL-02: nested List<E> return must add [E] to the proxy method
    assert(
      content.contains("`toList-impl`[E]"),
      s"Expected `toList-impl`[E] (nested-arg recursion must detect E-usage), got:\n$content",
    )
  }

  // NEL-C: NonEmptySet parallel — underlying Set<E>, same guarantees as NEL-A
  test("NEL-C: NonEmptySet wrapper compiles via CompileTestHarness") {
    val headFn = KotlinExtensionFunction(
      name = "head-impl",
      receiverType = KotlinType("arrow/core/NonEmptySet", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("__TP__E"),
      parameters = Nil,
      containingClass = "arrow/core/NonEmptySet",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(List(nsetInfo), Map("arrow/core/NonEmptySet" -> List(headFn)))
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(harness.failures, Nil, s"Expected no compile failures, got: ${harness.failures}")
    val content = result.wrapperFiles.values.head
    assert(content.contains("opaque type NonEmptySet[E]"), s"Missing opaque type, got:\n$content")
    assert(content.contains("extension [E]"), s"Missing extension [E], got:\n$content")
  }

  // NEL-D: Realistic fixture — 3 proxies with E at different nesting depths all get [E]
  test("NEL-D: Realistic NEL fixture with 3 proxy methods at different E-nesting depths (NEL-05 surrogate)") {
    // (i) direct E return: get-impl(index: Int): E
    val getFn = KotlinExtensionFunction(
      name = "get-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("__TP__E"),
      parameters = List(KotlinParam("index", KotlinType("kotlin/Int"))),
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    // (ii) nested List<E> return: toList-impl(): List<E>
    val toListFn = KotlinExtensionFunction(
      name = "toList-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("kotlin/collections/List", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      parameters = Nil,
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    // (iii) E in param type: contains-impl(element: E): Boolean
    val containsFn = KotlinExtensionFunction(
      name = "contains-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = List(KotlinParam("element", KotlinType("__TP__E"))),
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(
      List(nelInfo),
      Map("arrow/core/NonEmptyList" -> List(getFn, toListFn, containsFn)),
    )
    val content = result.wrapperFiles.values.head
    // All three methods reference E — all must carry [E]
    assert(content.contains("`get-impl`[E]"), s"Expected `get-impl`[E], got:\n$content")
    assert(content.contains("`toList-impl`[E]"), s"Expected `toList-impl`[E] (nested List<E>), got:\n$content")
    assert(content.contains("`contains-impl`[E]"), s"Expected `contains-impl`[E] (E in param), got:\n$content")
    // Must compile
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(
      harness.failures,
      Nil,
      s"Expected no compile failures for 3-proxy NEL fixture, got: ${harness.failures}",
    )
  }

  // NEL-E: Result[T] regression guard — wrapper must remain unchanged after the NEL fix
  test("NEL-E: Result[T] wrapper regression guard — opaque type, apply[T], extension [T] all present and harness GREEN") {
    val resultInfoLocal = InlineClassInfo(
      "kotlin/Result",
      "value",
      KotlinType("__TP__T", isNullable = true),
      typeParams = List("T"),
    )
    val result = WrapperGenerator.generate(List(resultInfoLocal))
    val content = result.wrapperFiles.values.head
    assert(content.contains("opaque type Result[T]"), s"Missing opaque type Result[T], got:\n$content")
    assert(content.contains("inline def apply[T]"), s"Missing apply[T], got:\n$content")
    assert(content.contains("extension [T]"), s"Missing extension [T], got:\n$content")
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result.wrapperFiles, cp)
    assertEquals(harness.failures, Nil, s"Result[T] regression: expected no compile failures, got: ${harness.failures}")
  }

  // NEL-F: Negative — non-generic Duration must NOT grow spurious [T] on its proxy methods
  test("NEL-F: Non-generic Duration proxy does NOT get method-level type param (negative guard)") {
    val isFiniteFn = KotlinExtensionFunction(
      name = "isFinite-impl",
      receiverType = KotlinType("kotlin/time/Duration"),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/time/Duration",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(List(durationInfo), Map("kotlin/time/Duration" -> List(isFiniteFn)))
    val content = result.wrapperFiles.values.head
    // Duration is not generic — isFinite-impl must NOT have a [T] method-level type param
    assert(
      !content.contains("`isFinite-impl`["),
      s"Duration proxy must NOT have method-level type param, got:\n$content",
    )
  }

  // NEL-G: Negative — NEL proxy for size (returns Int) must NOT get [E] — conservative check
  test("NEL-G: NEL proxy returning primitive Int does NOT get [E] method-level type param (negative guard)") {
    val sizeFn = KotlinExtensionFunction(
      name = "size-impl",
      receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
      returnType = KotlinType("kotlin/Int"),
      parameters = Nil,
      containingClass = "arrow/core/NonEmptyList",
      facadeClass = None,
    )
    val result = WrapperGenerator.generate(List(nelInfo), Map("arrow/core/NonEmptyList" -> List(sizeFn)))
    val content = result.wrapperFiles.values.head
    // size-impl returns Int — no E reference — must NOT carry [E]
    assert(!content.contains("`size-impl`["), s"size-impl must NOT have [E] when no E is referenced, got:\n$content")
  }

  // ── Phase 29-01: generateOpaqueOperatorRelays unit tests ──────────────────

  // Shared fixture helpers for UArray tests
  private def uArrayWrapperResult(classNames: String*): WrapperGenerator.WrapperResult =
    WrapperGenerator.WrapperResult(
      wrapperFiles = Map.empty,
      classesWithOpaqueWrapper = Set.empty,
      conflictingClassProxyObjects = classNames
        .map(cn => cn -> s"kotlin.interop._${cn.split('/').last.head.toLower + cn.split('/').last.tail}Ops")
        .toMap,
      conflictingClassUnderlyingTypes = classNames
        .map: cn =>
          cn ->
            (cn match
              case "kotlin/UByteArray" => "Array[Byte]"
              case "kotlin/UIntArray" => "Array[Int]"
              case "kotlin/ULongArray" => "Array[Long]"
              case "kotlin/UShortArray" => "Array[Short]"
              case _ => "Array[Byte]")
        .toMap,
      conflictingRelayObjectNames = Nil,
      inlineClassPropNames = Map.empty,
    )

  private def mkUArrayFn(
    name: String,
    containingClass: String,
    paramTypes: List[KotlinType],
    returnType: KotlinType,
  ): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = name,
      receiverType = KotlinType(containingClass),
      returnType = returnType,
      parameters = paramTypes.zipWithIndex.map: (t, i) =>
        KotlinParam(if i == 0 then "i" else "v", t),
      containingClass = containingClass,
      facadeClass = None,
    )

  // Test 1: UByteArray apply (get-w2LRezQ)
  test("generateOpaqueOperatorRelays emits apply on _root_.kotlin.UByteArray"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val getFn = mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte"))
    val result = WrapperGenerator.generateOpaqueOperatorRelays(
      Map("kotlin/UByteArray" -> List(getFn)),
      wr,
    )
    val content = result.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      content.contains("extension (self: _root_.kotlin.UByteArray)"),
      s"Missing opaque receiver, got:\n${content.take(800)}",
    )
    assert(
      content.contains("def apply(i: Int): _root_.kotlin.UByte"),
      s"Missing apply signature, got:\n${content.take(800)}",
    )
    assert(
      content.contains("""getDeclaredMethods.find(m => m.getName == "get-w2LRezQ" && m.getParameterCount == 2)"""),
      s"Missing dispatch literal, got:\n${content.take(800)}",
    )
    assert(content.contains("setAccessible(true)"), s"Missing setAccessible, got:\n${content.take(800)}")
    assert(content.contains(".byteValue()"), s"Missing byteValue() cast, got:\n${content.take(800)}")

  // Test 2: UByteArray update (set-VurrAj0)
  test("generateOpaqueOperatorRelays emits update on _root_.kotlin.UByteArray"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val setFn = mkUArrayFn(
      "set-VurrAj0",
      "kotlin/UByteArray",
      List(KotlinType("kotlin/Int"), KotlinType("kotlin/UByte")),
      KotlinType("kotlin/Unit"),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(
      Map("kotlin/UByteArray" -> List(setFn)),
      wr,
    )
    val content = result.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      content.contains("def update(i: Int, v: _root_.kotlin.UByte): Unit"),
      s"Missing update signature, got:\n${content.take(800)}",
    )
    assert(
      content.contains("""m.getName == "set-VurrAj0" && m.getParameterCount == 3"""),
      s"Missing dispatch literal, got:\n${content.take(800)}",
    )
    assert(content.contains("setAccessible(true)"), s"Missing setAccessible, got:\n${content.take(800)}")
    assert(
      !content.contains(".byteValue()"),
      s"update MUST NOT have byteValue() cast (returns Unit), got:\n${content.take(800)}",
    )

  // Test 3: UIntArray
  test("generateOpaqueOperatorRelays emits apply/update on _root_.kotlin.UIntArray"):
    val wr = uArrayWrapperResult("kotlin/UIntArray")
    val fns = List(
      mkUArrayFn("get-pVg5ArA", "kotlin/UIntArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UInt")),
      mkUArrayFn(
        "set-VXSXFK8",
        "kotlin/UIntArray",
        List(KotlinType("kotlin/Int"), KotlinType("kotlin/UInt")),
        KotlinType("kotlin/Unit"),
      ),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UIntArray" -> fns), wr)
    val content = result.files("kotlin_interop_uIntArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.UIntArray"), s"Missing UIntArray receiver, got:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.UInt"), s"Missing UInt element type, got:\n${content.take(800)}")
    assert(content.contains("get-pVg5ArA"), s"Missing get-pVg5ArA, got:\n${content.take(800)}")
    assert(content.contains("set-VXSXFK8"), s"Missing set-VXSXFK8, got:\n${content.take(800)}")
    assert(content.contains(".intValue()"), s"Missing intValue() cast, got:\n${content.take(800)}")

  // Test 4: ULongArray
  test("generateOpaqueOperatorRelays emits apply/update on _root_.kotlin.ULongArray"):
    val wr = uArrayWrapperResult("kotlin/ULongArray")
    val fns = List(
      mkUArrayFn("get-s-VKNKU", "kotlin/ULongArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/ULong")),
      mkUArrayFn(
        "set-k8EXiF4",
        "kotlin/ULongArray",
        List(KotlinType("kotlin/Int"), KotlinType("kotlin/ULong")),
        KotlinType("kotlin/Unit"),
      ),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/ULongArray" -> fns), wr)
    val content = result.files("kotlin_interop_uLongArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.ULongArray"), s"Missing ULongArray receiver, got:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.ULong"), s"Missing ULong element type, got:\n${content.take(800)}")
    assert(content.contains("get-s-VKNKU"), s"Missing get-s-VKNKU, got:\n${content.take(800)}")
    assert(content.contains("set-k8EXiF4"), s"Missing set-k8EXiF4, got:\n${content.take(800)}")
    assert(content.contains(".longValue()"), s"Missing longValue() cast, got:\n${content.take(800)}")

  // Test 5: UShortArray
  test("generateOpaqueOperatorRelays emits apply/update on _root_.kotlin.UShortArray"):
    val wr = uArrayWrapperResult("kotlin/UShortArray")
    val fns = List(
      mkUArrayFn("get-Mh2AYeg", "kotlin/UShortArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UShort")),
      mkUArrayFn(
        "set-01HTLdE",
        "kotlin/UShortArray",
        List(KotlinType("kotlin/Int"), KotlinType("kotlin/UShort")),
        KotlinType("kotlin/Unit"),
      ),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UShortArray" -> fns), wr)
    val content = result.files("kotlin_interop_uShortArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.UShortArray"), s"Missing UShortArray receiver, got:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.UShort"), s"Missing UShort element type, got:\n${content.take(800)}")
    assert(content.contains("get-Mh2AYeg"), s"Missing get-Mh2AYeg, got:\n${content.take(800)}")
    assert(content.contains("set-01HTLdE"), s"Missing set-01HTLdE, got:\n${content.take(800)}")
    assert(content.contains(".shortValue()"), s"Missing shortValue() cast, got:\n${content.take(800)}")

  // Test 6: shadow prevention — no Array[X] receivers in opaque-op relay output
  test("generateOpaqueOperatorRelays does NOT emit Array[Byte] receiver"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" -> List(
        mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte")),
        mkUArrayFn(
          "set-VurrAj0",
          "kotlin/UByteArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UByte")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/UIntArray" -> List(
        mkUArrayFn("get-pVg5ArA", "kotlin/UIntArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UInt")),
        mkUArrayFn(
          "set-VXSXFK8",
          "kotlin/UIntArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UInt")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/ULongArray" -> List(
        mkUArrayFn("get-s-VKNKU", "kotlin/ULongArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/ULong")),
        mkUArrayFn(
          "set-k8EXiF4",
          "kotlin/ULongArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/ULong")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/UShortArray" -> List(
        mkUArrayFn("get-Mh2AYeg", "kotlin/UShortArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UShort")),
        mkUArrayFn(
          "set-01HTLdE",
          "kotlin/UShortArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UShort")),
          KotlinType("kotlin/Unit"),
        ),
      ),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    for (key, content) <- result.files do
      assert(!content.contains("extension (self: Array[Byte])"), s"Shadow: Array[Byte] receiver in $key")
      assert(!content.contains("extension (self: Array[Int])"), s"Shadow: Array[Int] receiver in $key")
      assert(!content.contains("extension (self: Array[Long])"), s"Shadow: Array[Long] receiver in $key")
      assert(!content.contains("extension (self: Array[Short])"), s"Shadow: Array[Short] receiver in $key")

  // Test 7: file keys produced
  test("generateOpaqueOperatorRelays produces 4 file keys for 4 UArray classes"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" ->
        List(mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte"))),
      "kotlin/UIntArray" ->
        List(mkUArrayFn("get-pVg5ArA", "kotlin/UIntArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UInt"))),
      "kotlin/ULongArray" ->
        List(mkUArrayFn("get-s-VKNKU", "kotlin/ULongArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/ULong"))),
      "kotlin/UShortArray" ->
        List(mkUArrayFn("get-Mh2AYeg", "kotlin/UShortArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UShort"))),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    assert(
      result.files.contains("kotlin_interop_uByteArrayOps_relay.scala"),
      s"Missing uByteArrayOps key, keys: ${result.files.keys}",
    )
    assert(
      result.files.contains("kotlin_interop_uIntArrayOps_relay.scala"),
      s"Missing uIntArrayOps key, keys: ${result.files.keys}",
    )
    assert(
      result.files.contains("kotlin_interop_uLongArrayOps_relay.scala"),
      s"Missing uLongArrayOps key, keys: ${result.files.keys}",
    )
    assert(
      result.files.contains("kotlin_interop_uShortArrayOps_relay.scala"),
      s"Missing uShortArrayOps key, keys: ${result.files.keys}",
    )

  // Test 8: relay object names
  test("generateOpaqueOperatorRelays relayObjectNames contains 4 FQNs for 4 UArray classes"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" ->
        List(mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte"))),
      "kotlin/UIntArray" ->
        List(mkUArrayFn("get-pVg5ArA", "kotlin/UIntArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UInt"))),
      "kotlin/ULongArray" ->
        List(mkUArrayFn("get-s-VKNKU", "kotlin/ULongArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/ULong"))),
      "kotlin/UShortArray" ->
        List(mkUArrayFn("get-Mh2AYeg", "kotlin/UShortArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UShort"))),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    assert(
      result.relayObjectNames.contains("kotlin.interop._uByteArrayOpsInterop"),
      s"Missing uByteArrayOpsInterop, got: ${result.relayObjectNames}",
    )
    assert(
      result.relayObjectNames.contains("kotlin.interop._uIntArrayOpsInterop"),
      s"Missing uIntArrayOpsInterop, got: ${result.relayObjectNames}",
    )
    assert(
      result.relayObjectNames.contains("kotlin.interop._uLongArrayOpsInterop"),
      s"Missing uLongArrayOpsInterop, got: ${result.relayObjectNames}",
    )
    assert(
      result.relayObjectNames.contains("kotlin.interop._uShortArrayOpsInterop"),
      s"Missing uShortArrayOpsInterop, got: ${result.relayObjectNames}",
    )

  // Test 9: non-conflicting class is not emitted
  test("generateOpaqueOperatorRelays skips non-conflicting classes (filter by wrapperResult)"):
    // Class NOT in conflictingClassProxyObjects
    val wr = uArrayWrapperResult("kotlin/UByteArray") // only UByteArray is conflicting
    val fns = Map(
      "kotlin/UByteArray" ->
        List(mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte"))),
      "arrow/core/NonEmptyList" ->
        List(mkUArrayFn("get-impl", "arrow/core/NonEmptyList", List(KotlinType("kotlin/Int")), KotlinType("kotlin/Any"))),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    assert(
      !result.files.contains("kotlin_interop_nonEmptyListOps_relay.scala"),
      s"Non-conflicting class must NOT appear in opaque-op relay output, files: ${result.files.keys}",
    )
    assertEquals(
      result.files.size,
      1,
      s"Expected exactly 1 file (only UByteArray), got ${result.files.size}: ${result.files.keys}",
    )

  // Test 10: non-get/set names are filtered out
  test("generateOpaqueOperatorRelays does not emit non-get/set mangled methods"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val plusFn = mkUArrayFn("plus-WZ4Q5Ns", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/Int"))
    val result = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(plusFn)), wr)
    assert(
      result.files.isEmpty,
      s"Non-get/set operators MUST NOT appear in opaque-op relay, files: ${result.files.keys}",
    )

  // Test 11: setAccessible count matches extension count
  test("generateOpaqueOperatorRelays setAccessible(true) count matches extension count"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" -> List(
        mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte")),
        mkUArrayFn(
          "set-VurrAj0",
          "kotlin/UByteArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UByte")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/UIntArray" -> List(
        mkUArrayFn("get-pVg5ArA", "kotlin/UIntArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UInt")),
        mkUArrayFn(
          "set-VXSXFK8",
          "kotlin/UIntArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UInt")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/ULongArray" -> List(
        mkUArrayFn("get-s-VKNKU", "kotlin/ULongArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/ULong")),
        mkUArrayFn(
          "set-k8EXiF4",
          "kotlin/ULongArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/ULong")),
          KotlinType("kotlin/Unit"),
        ),
      ),
      "kotlin/UShortArray" -> List(
        mkUArrayFn("get-Mh2AYeg", "kotlin/UShortArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UShort")),
        mkUArrayFn(
          "set-01HTLdE",
          "kotlin/UShortArray",
          List(KotlinType("kotlin/Int"), KotlinType("kotlin/UShort")),
          KotlinType("kotlin/Unit"),
        ),
      ),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    for (key, content) <- result.files do
      val count = "setAccessible\\(true\\)".r.findAllIn(content).length
      assertEquals(
        count,
        2,
        s"Expected 2 setAccessible(true) per file in $key (1 get + 1 set), got $count:\n${content.take(800)}",
      )

  // Test 12: parameter count math
  test("generateOpaqueOperatorRelays emits getParameterCount == 2 for get- and == 3 for set-"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val getFn = mkUArrayFn("get-w2LRezQ", "kotlin/UByteArray", List(KotlinType("kotlin/Int")), KotlinType("kotlin/UByte"))
    val setFn = mkUArrayFn(
      "set-VurrAj0",
      "kotlin/UByteArray",
      List(KotlinType("kotlin/Int"), KotlinType("kotlin/UByte")),
      KotlinType("kotlin/Unit"),
    )
    val result = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(getFn, setFn)), wr)
    val content = result.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      content.contains("getParameterCount == 2"),
      s"Expected getParameterCount == 2 for get-, got:\n${content.take(800)}",
    )
    assert(
      content.contains("getParameterCount == 3"),
      s"Expected getParameterCount == 3 for set-, got:\n${content.take(800)}",
    )

// ── Phase 31-01: NullAwareUArrayContentEquals unit tests ──────────────────

class NullAwareUArrayContentEqualsTest extends munit.FunSuite:

  // ─── Fixtures ─────────────────────────────────────────────────────────────

  private def uArrayWrapperResult(classNames: String*): WrapperGenerator.WrapperResult =
    WrapperGenerator.WrapperResult(
      wrapperFiles = Map.empty,
      classesWithOpaqueWrapper = Set.empty,
      conflictingClassProxyObjects = classNames
        .map(cn => cn -> s"kotlin.interop._${cn.split('/').last.head.toLower + cn.split('/').last.tail}Ops")
        .toMap,
      conflictingClassUnderlyingTypes = classNames
        .map: cn =>
          cn ->
            (cn match
              case "kotlin/UByteArray" => "Array[Byte]"
              case "kotlin/UIntArray" => "Array[Int]"
              case "kotlin/ULongArray" => "Array[Long]"
              case "kotlin/UShortArray" => "Array[Short]"
              case _ => "Array[Byte]")
        .toMap,
      conflictingRelayObjectNames = Nil,
      inlineClassPropNames = Map.empty,
    )

  private def mkUArrayCeqFn(jvmName: String, cls: String): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = jvmName,
      containingClass = cls,
      receiverType = KotlinType(cls, isNullable = true),
      parameters = List(KotlinParam("other", KotlinType(cls, isNullable = true))),
      returnType = KotlinType("kotlin/Boolean"),
      facadeClass = None,
    )

  // ─── Test 1: UByteArray ceq fn emits relay file ───────────────────────────

  test("NULLARG-T1: contentEquals-kV0jMPg emits a relay file for kotlin/UByteArray"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    assert(
      res.files.contains("kotlin_interop_uByteArrayOps_relay.scala"),
      s"Expected relay file for UByteArray, got: ${res.files.keys}",
    )

  // ─── Test 2: null-aware extension block ───────────────────────────────────

  test("NULLARG-T2: UByteArray relay file contains extension (self: _root_.kotlin.UByteArray | Null) block"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      body.contains("extension (self: _root_.kotlin.UByteArray | Null)"),
      s"Expected null-aware extension block, got:\n${body.take(1000)}",
    )

  // ─── Test 3: contentEquals signature ─────────────────────────────────────

  test("NULLARG-T3: UByteArray relay file contains def contentEquals(other: _root_.kotlin.UByteArray | Null): Boolean"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      body.contains("def contentEquals(other: _root_.kotlin.UByteArray | Null): Boolean"),
      s"Expected contentEquals signature, got:\n${body.take(1000)}",
    )

  // ─── Test 4: mangled JVM name + parameterCount == 2 ──────────────────────

  test("NULLARG-T4: UByteArray relay file contains \"contentEquals-kV0jMPg\" with getParameterCount == 2"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(body.contains("\"contentEquals-kV0jMPg\""), s"Expected mangled JVM name literal, got:\n${body.take(1000)}")
    assert(body.contains("getParameterCount == 2"), s"Expected getParameterCount == 2, got:\n${body.take(1000)}")

  // ─── Test 5: null-pre-check branches ─────────────────────────────────────

  test("NULLARG-T5: UByteArray relay file contains null-pre-check pattern (both branches)"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      body.contains("if self == null && other == null then true"),
      s"Expected null+null branch, got:\n${body.take(1000)}",
    )
    assert(
      body.contains("else if self == null || other == null then false"),
      s"Expected either-null branch, got:\n${body.take(1000)}",
    )

  // ─── Test 6: boolean unbox ────────────────────────────────────────────────

  test("NULLARG-T6: UByteArray relay file contains .asInstanceOf[java.lang.Boolean].booleanValue()"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      body.contains(".asInstanceOf[java.lang.Boolean].booleanValue()"),
      s"Expected boolean unbox, got:\n${body.take(1000)}",
    )

  // ─── Test 7: mixed get-/set- + contentEquals — both blocks present ────────

  test("NULLARG-T7: mixed get-/set- and contentEquals fns produce both non-null and | Null extension blocks"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fns = List(
      KotlinExtensionFunction(
        name = "get-w2LRezQ",
        containingClass = "kotlin/UByteArray",
        receiverType = KotlinType("kotlin/UByteArray"),
        parameters = List(KotlinParam("i", KotlinType("kotlin/Int"))),
        returnType = KotlinType("kotlin/UByte"),
        facadeClass = None,
      ),
      mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray"),
    )
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> fns), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      body.contains("extension (self: _root_.kotlin.UByteArray)"),
      s"Expected non-null extension block, got:\n${body.take(1200)}",
    )
    assert(
      body.contains("extension (self: _root_.kotlin.UByteArray | Null)"),
      s"Expected null-aware extension block, got:\n${body.take(1200)}",
    )

  // ─── Test 8: parametrised across all 4 UArray classes ────────────────────

  private val uArrayCeqTable = List(
    ("kotlin/UByteArray", "contentEquals-kV0jMPg", "kotlin.UByteArray"),
    ("kotlin/UIntArray", "contentEquals-KJPZfPQ", "kotlin.UIntArray"),
    ("kotlin/ULongArray", "contentEquals-lec5QzE", "kotlin.ULongArray"),
    ("kotlin/UShortArray", "contentEquals-FGO6Aew", "kotlin.UShortArray"),
  )

  for (cls, jvmName, fqn) <- uArrayCeqTable do
    test(s"NULLARG-T8: $fqn relay contains mangled name $jvmName and correct opaque | Null receiver"):
      val wr = uArrayWrapperResult(cls)
      val fn = mkUArrayCeqFn(jvmName, cls)
      val res = WrapperGenerator.generateOpaqueOperatorRelays(Map(cls -> List(fn)), wr)
      val expectedKey = s"kotlin_interop_${fqn.split('.').last.head.toLower + fqn.split('.').last.tail}Ops_relay.scala"
      val body = res.files(expectedKey)
      assert(body.contains(s"\"$jvmName\""), s"Expected mangled JVM name literal $jvmName, got:\n${body.take(1000)}")
      assert(
        body.contains(s"extension (self: _root_.$fqn | Null)"),
        s"Expected _root_.$fqn | Null receiver, got:\n${body.take(1000)}",
      )

  // ─── Test 9: shadow-prevention — no Array[X] | Null ──────────────────────

  test("NULLARG-T9: relay files MUST NOT declare extension on Array[Byte/Int/Long/Short] | Null receivers"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" -> List(mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")),
      "kotlin/UIntArray" -> List(mkUArrayCeqFn("contentEquals-KJPZfPQ", "kotlin/UIntArray")),
      "kotlin/ULongArray" -> List(mkUArrayCeqFn("contentEquals-lec5QzE", "kotlin/ULongArray")),
      "kotlin/UShortArray" -> List(mkUArrayCeqFn("contentEquals-FGO6Aew", "kotlin/UShortArray")),
    )
    val res = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    for (key, body) <- res.files do
      assert(!body.contains("extension (self: Array[Byte] | Null)"), s"Shadow: Array[Byte] | Null in $key")
      assert(!body.contains("extension (self: Array[Int] | Null)"), s"Shadow: Array[Int] | Null in $key")
      assert(!body.contains("extension (self: Array[Long] | Null)"), s"Shadow: Array[Long] | Null in $key")
      assert(!body.contains("extension (self: Array[Short] | Null)"), s"Shadow: Array[Short] | Null in $key")

  // ─── Test 10: negative — only get-/set- fns → no null-aware block ─────────

  test("NULLARG-T10: only get-/set- fns in implMethodsByClass must NOT emit extension (self: ... | Null) block"):
    val wr = uArrayWrapperResult("kotlin/UByteArray")
    val fn = KotlinExtensionFunction(
      name = "get-w2LRezQ",
      containingClass = "kotlin/UByteArray",
      receiverType = KotlinType("kotlin/UByteArray"),
      parameters = List(KotlinParam("i", KotlinType("kotlin/Int"))),
      returnType = KotlinType("kotlin/UByte"),
      facadeClass = None,
    )
    val res = WrapperGenerator.generateOpaqueOperatorRelays(Map("kotlin/UByteArray" -> List(fn)), wr)
    val body = res.files("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      !body.contains("extension (self: _root_.kotlin.UByteArray | Null)"),
      s"Expected NO null-aware block when only get-/set- fns present, got:\n${body.take(1000)}",
    )

  // ─── Test 11: 4-jar pipeline regression guard ────────────────────────────

  private lazy val pipelineCeqFiles: Map[String, String] =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars.map(MetadataReader.scanJarFull).foldLeft(ScanResult.empty)((a, r) => a.merge(r))
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    // Phase 31: widen the filter to also include contentEquals fns keyed by receiver class.
    // MetadataReader returns the Kotlin-metadata name "contentEquals" (not the JVM-mangled
    // "contentEquals-kV0jMPg"). generateOpaqueOperatorRelays uses ceqJvmNames table for the
    // actual JVM mangled name. Mirrors GeneratorMain's widened implMethodsByClass (Phase 31).
    val memberFns = scanResult.functions
      .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
      .groupBy(_.containingClass)
    val uArrayCeqFns = scanResult.functions
      .filter(fn => fn.name == "contentEquals" && fn.receiverType.className.startsWith("kotlin/U"))
      .groupBy(_.receiverType.className)
    val implMethodsByClass = memberFns ++ uArrayCeqFns.map: (cls, fns) =>
      cls -> (memberFns.getOrElse(cls, Nil) ++ fns)
    val wr = WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    val orr = WrapperGenerator.generateOpaqueOperatorRelays(implMethodsByClass, wr)
    orr.files

  test(
    "NULLARG-T11: 4-jar pipeline relay files contain all 4 UArray contentEquals mangled names and null-aware blocks",
  ):
    val expected = List(
      ("kotlin_interop_uByteArrayOps_relay.scala", "contentEquals-kV0jMPg", "kotlin.UByteArray"),
      ("kotlin_interop_uIntArrayOps_relay.scala", "contentEquals-KJPZfPQ", "kotlin.UIntArray"),
      ("kotlin_interop_uLongArrayOps_relay.scala", "contentEquals-lec5QzE", "kotlin.ULongArray"),
      ("kotlin_interop_uShortArrayOps_relay.scala", "contentEquals-FGO6Aew", "kotlin.UShortArray"),
    )
    for (fileKey, jvmName, fqn) <- expected do
      assert(pipelineCeqFiles.contains(fileKey), s"Missing relay file $fileKey in pipeline output")
      val body = pipelineCeqFiles(fileKey)
      assert(body.contains(s"\"$jvmName\""), s"Missing mangled name $jvmName in $fileKey")
      assert(body.contains(s"extension (self: _root_.$fqn | Null)"), s"Missing null-aware block in $fileKey")

  // ─── Test 12: 4 UArray classes still produce exactly 4 file keys ─────────

  test("NULLARG-T12: 4 UArray classes with ceq fns still produce exactly 4 relay file keys"):
    val wr = uArrayWrapperResult("kotlin/UByteArray", "kotlin/UIntArray", "kotlin/ULongArray", "kotlin/UShortArray")
    val fns = Map(
      "kotlin/UByteArray" -> List(mkUArrayCeqFn("contentEquals-kV0jMPg", "kotlin/UByteArray")),
      "kotlin/UIntArray" -> List(mkUArrayCeqFn("contentEquals-KJPZfPQ", "kotlin/UIntArray")),
      "kotlin/ULongArray" -> List(mkUArrayCeqFn("contentEquals-lec5QzE", "kotlin/ULongArray")),
      "kotlin/UShortArray" -> List(mkUArrayCeqFn("contentEquals-FGO6Aew", "kotlin/UShortArray")),
    )
    val res = WrapperGenerator.generateOpaqueOperatorRelays(fns, wr)
    assertEquals(res.files.size, 4, s"Expected exactly 4 relay files, got ${res.files.size}: ${res.files.keys}")

// ── Phase 29-01: full 4-jar pipeline integration tests ────────────────────

class OperatorRelayPipelineTest extends munit.FunSuite:

  private lazy val (relayFiles: Map[String, String], opaqueOpRelayFiles: Map[String, String]) =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars.map(MetadataReader.scanJarFull).foldLeft(ScanResult.empty)((a, r) => a.merge(r))
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass = scanResult.functions
      .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
      .groupBy(_.containingClass)
    val wr = WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    val rr = WrapperGenerator.generateConflictingRelays(implMethodsByClass, wr)
    val orr = WrapperGenerator.generateOpaqueOperatorRelays(implMethodsByClass, wr)
    (rr.files, orr.files)

  // OPUARR-01: UByteArray apply extension via get-w2LRezQ
  test("OPUARR-01: kotlin.UByteArray apply via _root_ receiver and get-w2LRezQ dispatch"):
    assert(
      opaqueOpRelayFiles.contains("kotlin_interop_uByteArrayOps_relay.scala"),
      s"Expected kotlin_interop_uByteArrayOps_relay.scala in opaque-op relay output, got: ${opaqueOpRelayFiles.keys}",
    )
    val content = opaqueOpRelayFiles("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      content.contains("extension (self: _root_.kotlin.UByteArray)"),
      s"Expected _root_.kotlin.UByteArray receiver:\n${content.take(800)}",
    )
    assert(
      content.contains("def apply(i: Int): _root_.kotlin.UByte"),
      s"Expected apply signature:\n${content.take(800)}",
    )
    assert(
      content.contains("""getDeclaredMethods.find(m => m.getName == "get-w2LRezQ" && m.getParameterCount == 2)"""),
      s"Expected get-w2LRezQ dispatch:\n${content.take(800)}",
    )
    assert(content.contains("setAccessible(true)"), s"Expected setAccessible(true):\n${content.take(800)}")
    assert(content.contains(".byteValue()"), s"Expected .byteValue() cast:\n${content.take(800)}")

  // OPUARR-02: UByteArray update extension via set-VurrAj0
  test("OPUARR-02: kotlin.UByteArray update via set-VurrAj0 dispatch returning Unit"):
    val content = opaqueOpRelayFiles("kotlin_interop_uByteArrayOps_relay.scala")
    assert(
      content.contains("def update(i: Int, v: _root_.kotlin.UByte): Unit"),
      s"Expected update signature:\n${content.take(800)}",
    )
    assert(
      content.contains("""m.getName == "set-VurrAj0" && m.getParameterCount == 3"""),
      s"Expected set-VurrAj0 dispatch:\n${content.take(800)}",
    )

  // OPUARR-03: UIntArray apply/update via get-pVg5ArA / set-VXSXFK8
  test("OPUARR-03: UIntArray apply/update with get-pVg5ArA / set-VXSXFK8"):
    assert(
      opaqueOpRelayFiles.contains("kotlin_interop_uIntArrayOps_relay.scala"),
      s"Expected kotlin_interop_uIntArrayOps_relay.scala, got: ${opaqueOpRelayFiles.keys}",
    )
    val content = opaqueOpRelayFiles("kotlin_interop_uIntArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.UIntArray"), s"Expected UIntArray receiver:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.UInt"), s"Expected UInt element:\n${content.take(800)}")
    assert(content.contains("get-pVg5ArA"), s"Expected get-pVg5ArA:\n${content.take(800)}")
    assert(content.contains("set-VXSXFK8"), s"Expected set-VXSXFK8:\n${content.take(800)}")
    assert(content.contains(".intValue()"), s"Expected .intValue():\n${content.take(800)}")

  // OPUARR-04: ULongArray apply/update via get-s-VKNKU / set-k8EXiF4
  test("OPUARR-04: ULongArray apply/update with get-s-VKNKU / set-k8EXiF4"):
    assert(
      opaqueOpRelayFiles.contains("kotlin_interop_uLongArrayOps_relay.scala"),
      s"Expected kotlin_interop_uLongArrayOps_relay.scala, got: ${opaqueOpRelayFiles.keys}",
    )
    val content = opaqueOpRelayFiles("kotlin_interop_uLongArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.ULongArray"), s"Expected ULongArray receiver:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.ULong"), s"Expected ULong element:\n${content.take(800)}")
    assert(content.contains("get-s-VKNKU"), s"Expected get-s-VKNKU:\n${content.take(800)}")
    assert(content.contains("set-k8EXiF4"), s"Expected set-k8EXiF4:\n${content.take(800)}")
    assert(content.contains(".longValue()"), s"Expected .longValue():\n${content.take(800)}")

  // OPUARR-05: UShortArray apply/update via get-Mh2AYeg / set-01HTLdE
  test("OPUARR-05: UShortArray apply/update with get-Mh2AYeg / set-01HTLdE"):
    assert(
      opaqueOpRelayFiles.contains("kotlin_interop_uShortArrayOps_relay.scala"),
      s"Expected kotlin_interop_uShortArrayOps_relay.scala, got: ${opaqueOpRelayFiles.keys}",
    )
    val content = opaqueOpRelayFiles("kotlin_interop_uShortArrayOps_relay.scala")
    assert(content.contains("_root_.kotlin.UShortArray"), s"Expected UShortArray receiver:\n${content.take(800)}")
    assert(content.contains("_root_.kotlin.UShort"), s"Expected UShort element:\n${content.take(800)}")
    assert(content.contains("get-Mh2AYeg"), s"Expected get-Mh2AYeg:\n${content.take(800)}")
    assert(content.contains("set-01HTLdE"), s"Expected set-01HTLdE:\n${content.take(800)}")
    assert(content.contains(".shortValue()"), s"Expected .shortValue():\n${content.take(800)}")

  // OPUARR-06: setAccessible(true) appears in all 8 emission sites (4 files × 2 each)
  test("OPUARR-06: setAccessible(true) appears in all 8 emission sites across 4 opaque-op relay files"):
    val total = opaqueOpRelayFiles.values
      .map: content =>
        "setAccessible\\(true\\)".r.findAllIn(content).length
      .sum
    assertEquals(total, 8, s"Expected 8 setAccessible(true) occurrences across all 4 UArray relay files, got $total")

  // OPUARR-07: opaque-op relay files do NOT contain Array[X] receiver
  test("OPUARR-07: opaque-op relay files do NOT contain Array[X] receiver (shadow prevention)"):
    for (key, content) <- opaqueOpRelayFiles do
      assert(
        !content.contains("extension (self: Array[Byte])"),
        s"Shadow: extension (self: Array[Byte]) found in $key:\n${content.take(400)}",
      )
      assert(
        !content.contains("extension (self: Array[Int])"),
        s"Shadow: extension (self: Array[Int]) found in $key:\n${content.take(400)}",
      )
      assert(
        !content.contains("extension (self: Array[Long])"),
        s"Shadow: extension (self: Array[Long]) found in $key:\n${content.take(400)}",
      )
      assert(
        !content.contains("extension (self: Array[Short])"),
        s"Shadow: extension (self: Array[Short]) found in $key:\n${content.take(400)}",
      )

// ── Phase 29-02: Arrow operator-impl extension unit tests ─────────────────

class ArrowOperatorImplExtensionTest extends munit.FunSuite:

  // ─── Fixtures ───────────────────────────────────────────────────────────

  private val nelInfo = InlineClassInfo(
    "arrow/core/NonEmptyList",
    "all",
    KotlinType("kotlin/collections/List", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
    typeParams = List("E"),
  )

  private val atomicCacheInfo = InlineClassInfo(
    "arrow/core/AtomicMemoizationCache",
    "ref",
    KotlinType(
      "java/util/concurrent/atomic/AtomicReference",
      List(
        KotlinTypeArg(
          Some(
            KotlinType(
              "java/util/Map",
              List(KotlinTypeArg(Some(KotlinType("__TP__K"))), KotlinTypeArg(Some(KotlinType("__TP__V")))),
            ),
          ),
        ),
      ),
    ),
    typeParams = List("K", "V"),
  )

  private val concurrentCacheInfo = InlineClassInfo(
    "arrow/core/ConcurrentMapMemoizationCache",
    "cache",
    KotlinType(
      "java/util/concurrent/ConcurrentMap",
      List(KotlinTypeArg(Some(KotlinType("__TP__K"))), KotlinTypeArg(Some(KotlinType("__TP__V")))),
    ),
    typeParams = List("K", "V"),
  )

  private val resultInfo = InlineClassInfo(
    "kotlin/Result",
    "value",
    KotlinType("__TP__T", isNullable = true),
    typeParams = List("T"),
  )

  private def nelGetImplFn = KotlinExtensionFunction(
    name = "get-impl",
    receiverType = KotlinType("arrow/core/NonEmptyList", List(KotlinTypeArg(Some(KotlinType("__TP__E"))))),
    returnType = KotlinType("__TP__E"),
    parameters = List(KotlinParam("index", KotlinType("kotlin/Int"))),
    containingClass = "arrow/core/NonEmptyList",
    facadeClass = None,
  )

  private def cacheGetImplFn(containingClass: String) = KotlinExtensionFunction(
    name = "get-impl",
    receiverType = KotlinType(containingClass),
    returnType = KotlinType("__TP__V"),
    parameters = List(KotlinParam("key", KotlinType("__TP__K"))),
    containingClass = containingClass,
    facadeClass = None,
  )

  private def cacheSetImplFn(containingClass: String) = KotlinExtensionFunction(
    name = "set-impl",
    receiverType = KotlinType(containingClass),
    returnType = KotlinType("__TP__V"),
    parameters = List(KotlinParam("key", KotlinType("__TP__K")), KotlinParam("value", KotlinType("__TP__V"))),
    containingClass = containingClass,
    facadeClass = None,
  )

  private def resultGetOrNullFn = KotlinExtensionFunction(
    name = "getOrNull-impl",
    receiverType = KotlinType("kotlin/Result"),
    returnType = KotlinType("__TP__T", isNullable = true),
    parameters = Nil,
    containingClass = "kotlin/Result",
    facadeClass = None,
  )

  private def resultIsSuccessFn = KotlinExtensionFunction(
    name = "isSuccess-impl",
    receiverType = KotlinType("kotlin/Result"),
    returnType = KotlinType("kotlin/Boolean"),
    parameters = Nil,
    containingClass = "kotlin/Result",
    facadeClass = None,
  )

  // ─── Test 1: NEL apply emission ──────────────────────────────────────────

  test("OPARROW-T1: NEL renderWrapper emits def apply in extension block delegating to `get-impl`"):
    val result = WrapperGenerator.generate(
      List(nelInfo),
      Map("arrow/core/NonEmptyList" -> List(nelGetImplFn)),
    )
    val content = result.wrapperFiles.values.head
    assert(
      content.contains("def apply(index: Int): E = `get-impl`(self, index)"),
      s"Expected def apply(index: Int): E = `get-impl`(self, index) in extension block; preview:\n${content.take(1000)}",
    )

  // ─── Test 2: NEL has NO update ────────────────────────────────────────────

  test("OPARROW-T2: NEL renderWrapper does NOT emit def update (no set-impl exists on NEL)"):
    val result = WrapperGenerator.generate(
      List(nelInfo),
      Map("arrow/core/NonEmptyList" -> List(nelGetImplFn)),
    )
    val content = result.wrapperFiles.values.head
    assert(
      !content.contains("def update"),
      s"NEL must NOT have def update (no set-impl); preview:\n${content.take(1000)}",
    )

  // ─── Test 3: AtomicMemoizationCache apply+update emission ────────────────

  test("OPARROW-T3: AtomicMemoizationCache emits def apply and def update(V) in extension block"):
    val cls = "arrow/core/AtomicMemoizationCache"
    val result = WrapperGenerator.generate(
      List(atomicCacheInfo),
      Map(cls -> List(cacheGetImplFn(cls), cacheSetImplFn(cls))),
    )
    val content = result.wrapperFiles.values.head
    assert(
      content.contains("def apply(key: K): V = `get-impl`(self, key)"),
      s"Expected def apply(key: K): V = `get-impl`(self, key); preview:\n${content.take(1200)}",
    )
    assert(
      content.contains("def update(key: K, value: V): V = `set-impl`(self, key, value)"),
      s"Expected def update(key: K, value: V): V = `set-impl`(self, key, value) (return V not Unit); preview:\n${content.take(1200)}",
    )

  // ─── Test 4: ConcurrentMapMemoizationCache apply+update emission ─────────

  test("OPARROW-T4: ConcurrentMapMemoizationCache emits def apply and def update(V) in extension block"):
    val cls = "arrow/core/ConcurrentMapMemoizationCache"
    val result = WrapperGenerator.generate(
      List(concurrentCacheInfo),
      Map(cls -> List(cacheGetImplFn(cls), cacheSetImplFn(cls))),
    )
    val content = result.wrapperFiles.values.head
    assert(
      content.contains("def apply(key: K): V = `get-impl`(self, key)"),
      s"Expected def apply(key: K): V = `get-impl`(self, key); preview:\n${content.take(1200)}",
    )
    assert(
      content.contains("def update(key: K, value: V): V = `set-impl`(self, key, value)"),
      s"Expected def update(key: K, value: V): V = `set-impl`(self, key, value); preview:\n${content.take(1200)}",
    )

  // ─── Test 5: non-operator -impl methods unaffected (Result) ──────────────

  test("OPARROW-T5: Result[T] with getOrNull-impl and isSuccess-impl does NOT emit def apply or def update"):
    val result = WrapperGenerator.generate(
      List(resultInfo),
      Map("kotlin/Result" -> List(resultGetOrNullFn, resultIsSuccessFn)),
    )
    val content = result.wrapperFiles.values.head
    assert(
      !content.contains("def apply("),
      s"Result must NOT have def apply extension (no get-impl); preview:\n${content.take(1000)}",
    )
    assert(
      !content.contains("def update("),
      s"Result must NOT have def update (no set-impl); preview:\n${content.take(1000)}",
    )

  // ─── Test 6: set-impl absent → no update ─────────────────────────────────

  test("OPARROW-T6: cache with only get-impl emits apply but NOT update"):
    val cls = "arrow/core/AtomicMemoizationCache"
    val result = WrapperGenerator.generate(
      List(atomicCacheInfo),
      Map(cls -> List(cacheGetImplFn(cls))), // only get-impl, no set-impl
    )
    val content = result.wrapperFiles.values.head
    assert(
      content.contains("def apply(key: K): V = `get-impl`(self, key)"),
      s"Expected def apply when get-impl present; preview:\n${content.take(1000)}",
    )
    assert(
      !content.contains("def update("),
      s"Must NOT emit def update when set-impl absent; preview:\n${content.take(1000)}",
    )

  // ─── Test 7: proxy block still emitted alongside extension ───────────────

  test("OPARROW-T7: proxy block and apply extension both coexist in NEL wrapper"):
    val result = WrapperGenerator.generate(
      List(nelInfo),
      Map("arrow/core/NonEmptyList" -> List(nelGetImplFn)),
    )
    val content = result.wrapperFiles.values.head
    // Proxy (implementation) must still be present in companion
    assert(
      content.contains("`get-impl`[E]"),
      s"Expected `get-impl`[E] proxy method in companion; preview:\n${content.take(1200)}",
    )
    // Surface apply (using the proxy) must also be present
    assert(
      content.contains("def apply(index: Int): E = `get-impl`(self, index)"),
      s"Expected def apply delegating to `get-impl` in extension; preview:\n${content.take(1200)}",
    )

  // ─── Test 8: type params inherited from extension — no per-method [K,V] ──

  test("OPARROW-T8: cache apply/update do NOT have per-method [K, V] type param declaration"):
    val cls = "arrow/core/AtomicMemoizationCache"
    val result = WrapperGenerator.generate(
      List(atomicCacheInfo),
      Map(cls -> List(cacheGetImplFn(cls), cacheSetImplFn(cls))),
    )
    val content = result.wrapperFiles.values.head
    // The extension methods use K/V from the surrounding extension [K, V] clause.
    // The COMPANION factory `inline def apply[K, V]` is fine; we check the EXTENSION apply does NOT have [K.
    // The extension apply is emitted as "    def apply(key: K)" (4-space indent, no inline, no [K]).
    assert(
      !content.contains("    def apply[K"),
      s"extension apply must NOT declare its own [K, ...] — type params come from extension clause; preview:\n${content.take(1200)}",
    )
    assert(
      !content.contains("    def update[K"),
      s"extension update must NOT declare its own [K, ...] — type params come from extension clause; preview:\n${content.take(1200)}",
    )

// ── Phase 29-02: Arrow operator wrapper full 4-jar pipeline tests ─────────

class ArrowOperatorWrapperPipelineTest extends munit.FunSuite:

  private lazy val wrapperFiles: Map[String, String] =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars.map(MetadataReader.scanJarFull).foldLeft(ScanResult.empty)((a, r) => a.merge(r))
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass = scanResult.functions
      .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
      .groupBy(_.containingClass)
    WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass).wrapperFiles

  // OPARROW-01: NonEmptyList wrapper contains apply extension delegating to get-impl
  test("OPARROW-01: NonEmptyList wrapper contains apply extension delegating to get-impl"):
    assert(
      wrapperFiles.contains("arrow_core_NonEmptyList_wrapper.scala"),
      s"Expected arrow_core_NonEmptyList_wrapper.scala in wrapper output, keys: ${wrapperFiles.keys.filter(_.contains("arrow")).toList.sorted}",
    )
    val content = wrapperFiles("arrow_core_NonEmptyList_wrapper.scala")
    assert(
      content.contains("extension [E](self: NonEmptyList[E])"),
      s"Expected extension [E](self: NonEmptyList[E]); preview:\n${content.take(1000)}",
    )
    assert(
      content.contains("def apply(") && content.contains("`get-impl`(self,"),
      s"Expected def apply( ... = `get-impl`(self,...); preview:\n${content.take(1000)}",
    )
    assert(
      !content.contains("def update"),
      s"NEL must NOT have def update (immutable, no set-impl); preview:\n${content.take(1000)}",
    )

  // OPARROW-02a: AtomicMemoizationCache wrapper contains apply extension delegating to get-impl
  test("OPARROW-02a: AtomicMemoizationCache wrapper contains apply extension delegating to get-impl"):
    assert(
      wrapperFiles.contains("arrow_core_AtomicMemoizationCache_wrapper.scala"),
      s"Expected arrow_core_AtomicMemoizationCache_wrapper.scala, keys: ${wrapperFiles.keys.filter(_.contains("arrow")).toList.sorted}",
    )
    val content = wrapperFiles("arrow_core_AtomicMemoizationCache_wrapper.scala")
    assert(
      content.contains("extension [K, V](self: AtomicMemoizationCache[K, V])"),
      s"Expected extension [K, V](self: AtomicMemoizationCache[K, V]); preview:\n${content.take(1000)}",
    )
    assert(
      content.contains("def apply(") && content.contains("`get-impl`(self,"),
      s"Expected def apply(...): V = `get-impl`(self,...); preview:\n${content.take(1000)}",
    )

  // OPARROW-02b: AtomicMemoizationCache update returns V (not Unit) and delegates to set-impl
  test("OPARROW-02b: AtomicMemoizationCache update returns V (not Unit) and delegates to set-impl"):
    val content = wrapperFiles("arrow_core_AtomicMemoizationCache_wrapper.scala")
    assert(
      content.contains("def update(") && content.contains("): V = `set-impl`(self,"),
      s"Expected def update(...): V = `set-impl`(self,...); preview:\n${content.take(1000)}",
    )
    assert(
      !content.contains("): Unit = `set-impl`("),
      s"update must NOT return Unit — set-impl returns V; preview:\n${content.take(1000)}",
    )

  // OPARROW-03a: ConcurrentMapMemoizationCache wrapper contains apply extension delegating to get-impl
  test("OPARROW-03a: ConcurrentMapMemoizationCache wrapper contains apply extension delegating to get-impl"):
    assert(
      wrapperFiles.contains("arrow_core_ConcurrentMapMemoizationCache_wrapper.scala"),
      s"Expected arrow_core_ConcurrentMapMemoizationCache_wrapper.scala, keys: ${wrapperFiles.keys.filter(_.contains("arrow")).toList.sorted}",
    )
    val content = wrapperFiles("arrow_core_ConcurrentMapMemoizationCache_wrapper.scala")
    assert(
      content.contains("extension [K, V](self: ConcurrentMapMemoizationCache[K, V])"),
      s"Expected extension [K, V](self: ConcurrentMapMemoizationCache[K, V]); preview:\n${content.take(1000)}",
    )
    assert(
      content.contains("def apply(") && content.contains("`get-impl`(self,"),
      s"Expected def apply(...): V = `get-impl`(self,...); preview:\n${content.take(1000)}",
    )

  // OPARROW-03b: ConcurrentMapMemoizationCache update returns V and delegates to set-impl
  test("OPARROW-03b: ConcurrentMapMemoizationCache update returns V and delegates to set-impl"):
    val content = wrapperFiles("arrow_core_ConcurrentMapMemoizationCache_wrapper.scala")
    assert(
      content.contains("def update(") && content.contains("): V = `set-impl`(self,"),
      s"Expected def update(...): V = `set-impl`(self,...); preview:\n${content.take(1000)}",
    )
    assert(
      !content.contains("): Unit = `set-impl`("),
      s"update must NOT return Unit — set-impl returns V; preview:\n${content.take(1000)}",
    )

  // OPARROW-companion-proxies: each cache wrapper has both proxy and extension coexisting
  test("OPARROW-companion-proxies: cache wrappers have both get-impl/set-impl proxy and apply/update extension"):
    for cls <- List(
        "arrow_core_AtomicMemoizationCache_wrapper.scala",
        "arrow_core_ConcurrentMapMemoizationCache_wrapper.scala",
      )
    do
      val content = wrapperFiles(cls)
      assert(
        content.contains("`get-impl`"),
        s"$cls must contain `get-impl` proxy in companion; preview:\n${content.take(1000)}",
      )
      assert(
        content.contains("def apply("),
        s"$cls must contain def apply extension; preview:\n${content.take(1000)}",
      )
      assert(
        content.contains("`set-impl`"),
        s"$cls must contain `set-impl` proxy in companion; preview:\n${content.take(1000)}",
      )
      assert(
        content.contains("def update("),
        s"$cls must contain def update extension; preview:\n${content.take(1000)}",
      )

  // OPARROW-control: Result<T> wrapper unchanged — no get-impl/set-impl, no apply/update extension
  test("OPARROW-control: Result<T> wrapper unchanged — no apply or update operator extensions"):
    assert(
      wrapperFiles.contains("kotlin_Result_wrapper.scala"),
      s"Expected kotlin_Result_wrapper.scala, keys: ${wrapperFiles.keys.filter(_.contains("Result")).toList}",
    )
    val content = wrapperFiles("kotlin_Result_wrapper.scala")
    // Result has getOrNull-impl and isSuccess-impl but NOT get-impl or set-impl
    assert(
      !content.contains("def apply(") || !content.contains("`get-impl`(self,"),
      s"Result must NOT have apply extension delegating to get-impl; preview:\n${content.take(800)}",
    )
    assert(
      !content.contains("): V = `set-impl`("),
      s"Result must NOT have update extension delegating to set-impl; preview:\n${content.take(800)}",
    )
