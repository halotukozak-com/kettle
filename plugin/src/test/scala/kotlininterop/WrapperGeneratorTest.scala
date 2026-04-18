package kotlininterop

import munit.FunSuite

class WrapperGeneratorTest extends FunSuite:

  val durationInfo = InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long"))
  val uintInfo = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))

  // Test 1: generate returns one entry per InlineClassInfo
  test("generate returns one file entry per InlineClassInfo") {
    val result = WrapperGenerator.generate(List(durationInfo, uintInfo))
    assertEquals(result.size, 2)
  }

  // Test 2: Duration wrapper content
  // Duration (kotlin.time.Duration) is a conflicting Kotlin stdlib class — its JVM classfile
  // uses special encoding that the Scala 3 compiler cannot parse. WrapperGenerator generates
  // a type alias + factory function instead of an opaque type to avoid companion-object name
  // collision. The factory has NO explicit return type annotation to prevent classfile lookup.
  test("Duration wrapper contains correct package, type alias and factory (conflicting class)") {
    val result = WrapperGenerator.generate(List(durationInfo))
    val content = result.values.head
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
    val content = result.values.head
    assert(content.contains("package kotlin"), s"Missing package declaration, got:\n$content")
    assert(content.contains("type UInt = Int"), s"Missing type alias, got:\n$content")
    assert(!content.contains("opaque type UInt"), s"Should NOT have opaque type (conflicting class), got:\n$content")
    // Factory MUST NOT have explicit return type annotation (would trigger classfile lookup)
    assert(content.contains("inline def UInt(data: Int) = data"), s"Missing factory function, got:\n$content")
  }

  // Test 4: file naming convention
  test("file naming convention uses underscored package path with _wrapper suffix") {
    val result = WrapperGenerator.generate(List(durationInfo, uintInfo))
    assert(result.contains("kotlin_time_Duration_wrapper.scala"), s"Missing Duration key, keys: ${result.keys}")
    assert(result.contains("kotlin_UInt_wrapper.scala"), s"Missing UInt key, keys: ${result.keys}")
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
    val harness = CompileTestHarness.validate(result, cp)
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
    val content = result.values.head
    assert(content.contains("opaque type Result[T]"), s"Expected opaque type Result[T], got:\n$content")
    assert(!content.contains("type Result = "), s"Should NOT have type alias for Result, got:\n$content")
    // After generate, classesWithOpaqueWrapper must contain kotlin/Result
    assert(
      WrapperGenerator.classesWithOpaqueWrapper.contains("kotlin/Result"),
      s"classesWithOpaqueWrapper should contain kotlin/Result, got: ${WrapperGenerator.classesWithOpaqueWrapper}",
    )
  }

  // Test 9: generate populates inlineClassPropNames registry
  test("generate populates inlineClassPropNames with underlying property name") {
    WrapperGenerator.generate(List(resultInfo, durationInfo))
    assertEquals(
      WrapperGenerator.inlineClassPropNames.get("kotlin/Result"),
      Some("value"),
      "Expected kotlin/Result -> value in inlineClassPropNames",
    )
    assertEquals(
      WrapperGenerator.inlineClassPropNames.get("kotlin/time/Duration"),
      Some("rawValue"),
      "Expected kotlin/time/Duration -> rawValue in inlineClassPropNames",
    )
  }

  // Test 10: generated Result wrapper contains correct generic opaque type structure
  test("Result wrapper contains opaque type Result[T] = T | Null with typed factory and extension") {
    val result = WrapperGenerator.generate(List(resultInfo))
    val content = result.values.head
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
    val content = result.values.head
    assert(content.contains("setAccessible(true)"), s"Expected setAccessible(true) in proxy, got:\n$content")
  }

  // Test 12: generated Result wrapper compiles via CompileTestHarness
  test("generated Result[T] wrapper compiles without errors") {
    val result = WrapperGenerator.generate(List(resultInfo))
    val cp = System.getProperty("java.class.path")
    val harness = CompileTestHarness.validate(result, cp)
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
    WrapperGenerator.generate(List(icUInt)) // populate conflictingClassProxyObjects etc.
    val mangledFn = mkMangledFn(
      name = "plus-LRDsOJo",
      containingClass = "kotlin/UInt",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val content = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).values.head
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
    val content = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).values.head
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
    val content = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(mangledFn))).values.head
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
    val content = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(compareToFn))).values.head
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
    val resultInfo2 = InlineClassInfo("kotlin/Result", "value", KotlinType("kotlin/Any", isNullable = true), typeParams = List("T"))
    val mangledFn = mkMangledFn(
      name = "isOk-XYZ123",
      containingClass = "kotlin/Result",
      paramTypes = Nil,
      returnType = KotlinType("kotlin/Boolean"),
    )
    val content = WrapperGenerator.generate(List(resultInfo2), Map("kotlin/Result" -> List(mangledFn))).values.head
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
    val content = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(implFn, mangledFn))).values.head
    assert(
      content.contains("`toInt-impl`"),
      s"Expected `toInt-impl` in proxy block, got:\n$content",
    )
    assert(
      content.contains("`plus-LRDsOJo`"),
      s"Expected `plus-LRDsOJo` in proxy block alongside -impl, got:\n$content",
    )
  }
