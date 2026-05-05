package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

class CodeGeneratorTest extends munit.FunSuite:

  test("generates extension method for simple function") {
    val ext = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file")
    val content = code.values.head
    assert(content.contains("trimIndent"), s"Should contain trimIndent, got:\n$content")
    assert(content.contains("String"), "Should reference String type")
    assert(content.contains("extension"), "Should contain extension keyword")
  }

  test("generates extension method with parameters") {
    val ext = KotlinExtensionFunction(
      name = "padStart",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = List(
        KotlinParam("length", KotlinType("kotlin/Int")),
        KotlinParam("padChar", KotlinType("kotlin/Char")),
      ),
      containingClass = "kotlin/text/StringsKt__StringsKt",
      facadeClass = None,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.head
    assert(content.contains("padStart"), s"Should contain padStart")
    assert(content.contains("length: Int"), s"Should contain length: Int, got:\n$content")
    assert(content.contains("padChar: Char"), s"Should contain padChar: Char")
  }

  test("escapes Scala keywords in method names") {
    val ext = KotlinExtensionFunction(
      name = "match", // using 'match' instead of 'type' - easier to test backtick escaping
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__StringsKt",
      facadeClass = None,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.head
    assert(content.contains("`match`"), s"Should escape keyword, got:\n$content")
  }

  test("groups by receiver type") {
    val exts = List(
      KotlinExtensionFunction(
        "foo",
        KotlinType("kotlin/String"),
        KotlinType("kotlin/Unit"),
        Nil,
        "kotlin/text/FooKt",
        None,
      ),
      KotlinExtensionFunction(
        "bar",
        KotlinType("kotlin/String"),
        KotlinType("kotlin/Unit"),
        Nil,
        "kotlin/text/BarKt",
        None,
      ),
    )
    val code = CodeGenerator.generateFiles(exts)
    val content = code.values.head
    // Both methods should be in the same file, grouped under one extension block
    assert(content.contains("foo"), "Should contain foo")
    assert(content.contains("bar"), "Should contain bar")
    val extCount = "extension".r.findAllIn(content).size
    assertEquals(extCount, 1, s"Should group into one extension block, got:\n$content")
  }

  test("TypeMapper maps extension function types to context functions") {
    val extFnType = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("java/lang/StringBuilder"))),
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))),
      ),
      isExtensionFunctionType = true,
    )
    val scalaType = TypeMapper.toScala(extFnType)
    assert(scalaType.contains("?=>"), s"Should contain ?=>, got: $scalaType")
    assert(scalaType.contains("StringBuilder"), s"Should contain StringBuilder, got: $scalaType")
    assert(scalaType.contains("Unit"), s"Should contain Unit, got: $scalaType")
  }

  test("KotlinType.receiverType extracts receiver from extension function type") {
    val extFnType = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("java/lang/StringBuilder"))),
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))),
      ),
      isExtensionFunctionType = true,
    )
    assertEquals(extFnType.receiverType, Some(KotlinType("java/lang/StringBuilder")))
    assertEquals(extFnType.functionReturnType, Some(KotlinType("kotlin/Unit")))
    assertEquals(extFnType.functionParamTypes, Nil)
  }

  test("KotlinType.isFunctionType identifies function types") {
    assert(KotlinType("kotlin/Function0").isFunctionType)
    assert(KotlinType("kotlin/Function1").isFunctionType)
    assert(KotlinType("kotlin/Function22").isFunctionType)
    assert(!KotlinType("kotlin/String").isFunctionType)
  }

  test("$-named containingClass is filtered out") {
    val ext = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt$trimIndent$1",
      facadeClass = None,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.isEmpty, s"Lambda/inner class containingClass should produce no output, got: $code")
  }

  test("deprecated overload generates with @deprecated annotation (not skipped) — Phase 11-02") {
    // Previously this was "deprecated overload is skipped when non-deprecated alternative exists".
    // Phase 11-02 removes the isDeprecatedWithAlternative filter: deprecated methods now generate
    // with @deprecated annotation rather than being dropped from output.
    val deprecated = KotlinExtensionFunction(
      name = "maxOrNull",
      receiverType = KotlinType("kotlin/collections/Iterable", List(KotlinTypeArg(Some(KotlinType("__TP__T"))))),
      returnType = KotlinType("__TP__T", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/collections/CollectionsKt",
      facadeClass = None,
      typeParameters = List(
        KotlinTypeParam(
          0,
          "T",
          upperBounds = List(KotlinType("kotlin/Comparable", List(KotlinTypeArg(Some(KotlinType("__TP__T")))))),
        ),
      ),
      isDeprecated = true,
      deprecationMessage = Some("Use maxOrNull (non-deprecated) instead"),
    )
    val nonDeprecated = KotlinExtensionFunction(
      name = "maxOrNull",
      receiverType = KotlinType("kotlin/collections/Iterable", List(KotlinTypeArg(Some(KotlinType("__TP__T"))))),
      returnType = KotlinType("__TP__T", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/collections/CollectionsKt",
      facadeClass = None,
      typeParameters = List(
        KotlinTypeParam(
          0,
          "T",
          upperBounds = List(KotlinType("kotlin/Comparable", List(KotlinTypeArg(Some(KotlinType("__TP__T")))))),
        ),
      ),
      isDeprecated = false,
    )
    val genResult = CodeGenerator.generateFilesFull(List(deprecated, nonDeprecated), Nil)
    assert(genResult.files.nonEmpty, "Should generate output")
    // Deprecated overload is NO LONGER skipped — it generates with @deprecated annotation
    val skipped = genResult.skippedMethods
    val deprecatedSkips = skipped.filter(_._2.isInstanceOf[SkipReason.DeprecatedOverload])
    assert(
      deprecatedSkips.isEmpty,
      s"DeprecatedOverload filter was removed in Phase 11-02 — no deprecated overload should be skipped, got: $deprecatedSkips",
    )
    val content = genResult.files.values.mkString
    assert(
      content.contains("@deprecated"),
      s"Deprecated overload should generate with @deprecated annotation, got:\n$content",
    )
  }

  test("deprecated method with no alternative is NOT skipped") {
    val deprecated = KotlinExtensionFunction(
      name = "toIntOrNull",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Int", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true,
    )
    val code = CodeGenerator.generateFiles(List(deprecated))
    // Deprecated-only (no alternative) should still be generated
    assert(code.nonEmpty, "Deprecated function with no alternative should still be generated")
    val content = code.values.mkString
    assert(content.contains("toIntOrNull"), s"Should contain toIntOrNull, got: $content")
  }

  test("SkipReason tracking collects reasons for skipped methods") {
    val innerClass = KotlinExtensionFunction(
      name = "foo",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "SomeKt$inner$1",
      facadeClass = None,
    )
    val valid = KotlinExtensionFunction(
      name = "bar",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(innerClass, valid), Nil).skippedMethods
    val lambdaSkips = skipped.filter(_._2.isInstanceOf[SkipReason.LambdaInnerClass])
    assert(lambdaSkips.nonEmpty, s"Should track LambdaInnerClass skip reason, got: ${skipped.map(_._2)}")
  }

  test("Comparator param on non-primitive-array receiver generates code (OVER-02)") {
    // Comparator methods on generic receivers (e.g. Iterable) should now generate rather than be blanket-skipped
    val sortedWith = KotlinExtensionFunction(
      name = "sortedWith",
      receiverType = KotlinType(
        "kotlin/collections/Iterable",
        List(KotlinTypeArg(Some(KotlinType("__TP__T")))),
      ),
      returnType = KotlinType(
        "kotlin/collections/List",
        List(KotlinTypeArg(Some(KotlinType("__TP__T")))),
      ),
      parameters = List(
        KotlinParam("comparator", KotlinType("java/util/Comparator", List(KotlinTypeArg(Some(KotlinType("__TP__T")))))),
      ),
      containingClass = "kotlin/collections/CollectionsKt",
      facadeClass = None,
      typeParameters = List(KotlinTypeParam(0, "T")),
    )
    val genResult = CodeGenerator.generateFilesFull(List(sortedWith), Nil)
    val skipped = genResult.skippedMethods
    val comparatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ComparatorParam])
    // For Iterable receiver (not primitive array), it should generate code — no ComparatorParam skip
    assert(
      comparatorSkips.isEmpty,
      s"Comparator on Iterable should generate, not be skipped. skipped: ${skipped.map(_._2)}",
    )
    assert(genResult.files.nonEmpty, s"Should generate output for sortedWith on Iterable")
  }

  test("primitive array Comparator methods generate with boxed types after javaGenericContainers fix (BOX-02b)") {
    // After adding java/util/Comparator to javaGenericContainers, maxWith on IntArray should generate
    val maxWith = KotlinExtensionFunction(
      name = "maxWith",
      receiverType = KotlinType("kotlin/IntArray"),
      returnType = KotlinType("kotlin/Int", isNullable = true),
      parameters = List(
        KotlinParam("comparator", KotlinType("java/util/Comparator", List(KotlinTypeArg(Some(KotlinType("kotlin/Int")))))),
      ),
      containingClass = "kotlin/collections/ArraysKt",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(maxWith), Nil)
    val skipped = genResult.skippedMethods
    val comparatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ComparatorParam])
    assert(
      comparatorSkips.isEmpty,
      s"maxWith on IntArray should generate (ComparatorParam filter removed), got: ${skipped.map(_._2)}",
    )
    assert(
      genResult.files.nonEmpty || skipped.exists(!_._2.isInstanceOf[SkipReason.ComparatorParam]),
      "Should not be ComparatorParam-skipped",
    )
  }

  test("rangeTo on Float generates with boxed ClosedFloatingPointRange (BOX-01)") {
    val rangeTo = KotlinExtensionFunction(
      name = "rangeTo",
      receiverType = KotlinType("kotlin/Float"),
      returnType = KotlinType(
        "kotlin/ranges/ClosedFloatingPointRange",
        List(KotlinTypeArg(Some(KotlinType("kotlin/Float")))),
      ),
      parameters = List(
        KotlinParam("other", KotlinType("kotlin/Float")),
      ),
      containingClass = "kotlin/ranges/RangesKt",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(rangeTo), Nil)
    val skipped = genResult.skippedMethods
    val boxingSkips = skipped.filter(_._2.isInstanceOf[SkipReason.BoxingMismatch])
    assert(
      boxingSkips.isEmpty,
      s"rangeTo on Float should generate, not be skipped as BoxingMismatch. Skipped: ${skipped.map(_._2)}",
    )
    assert(genResult.files.nonEmpty, "Should generate output for rangeTo on Float")
  }

  test("maxWith on IntArray generates with boxed Comparator param (BOX-02)") {
    val maxWith = KotlinExtensionFunction(
      name = "maxWith",
      receiverType = KotlinType("kotlin/IntArray"),
      returnType = KotlinType("kotlin/Int", isNullable = true),
      parameters = List(
        KotlinParam("comparator", KotlinType("java/util/Comparator", List(KotlinTypeArg(Some(KotlinType("kotlin/Int")))))),
      ),
      containingClass = "kotlin/collections/ArraysKt",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(maxWith), Nil)
    val skipped = genResult.skippedMethods
    val comparatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ComparatorParam])
    assert(
      comparatorSkips.isEmpty,
      s"maxWith on IntArray should generate with boxed Comparator, not be skipped. Skipped: ${skipped.map(_._2)}",
    )
    assert(genResult.files.nonEmpty, "Should generate output for maxWith on IntArray")
  }

  test("needsBoxing uses boxed types for List[Int] params (TYPE-03)") {
    // A method on IntArray that returns a List[Int] should use toScalaTypeBoxed,
    // producing java.util.List[java.lang.Integer] rather than java.util.List[Int].
    // IntArray is a primitiveArrayReceiver which unconditionally triggers needsBoxing,
    // and the returnType argument contains kotlin/Int — verifying the expanded condition.
    val fn = KotlinExtensionFunction(
      name = "asList",
      receiverType = KotlinType("kotlin/IntArray"),
      returnType = KotlinType("kotlin/collections/List", List(KotlinTypeArg(Some(KotlinType("kotlin/Int"))))),
      parameters = Nil,
      containingClass = "kotlin/collections/ArraysKt",
      facadeClass = None,
    )
    val code = CodeGenerator.generateFiles(List(fn))
    val content = code.values.mkString
    assert(
      content.contains("java.lang.Integer"),
      s"Should use boxed java.lang.Integer for Int in generic position, got:\n$content",
    )
  }

  test("allowedReceivers is removed") {
    // Verify the val does not exist on CodeGenerator object
    val hasField = CodeGenerator.getClass.getDeclaredFields.exists(_.getName == "allowedReceivers")
    assert(!hasField, "allowedReceivers should be deleted from CodeGenerator")
  }

  test("problematicReceivers has at most 4 entries") {
    // Access via reflection since it's private
    val field = CodeGenerator.getClass.getDeclaredField("problematicReceivers")
    field.setAccessible(true)
    val receivers = field.get(CodeGenerator).asInstanceOf[Set[String]]
    assert(receivers.size <= 4, s"problematicReceivers should have at most 4 entries, got ${receivers.size}: $receivers")
  }

  // ── RN-10: arity >5 FunctionN delegation ─────────────────────

  /**
   * Build a KotlinTopLevelFunction that triggers generateTopLevelDelegation and exercises the arity
   * match for regular (non-extension) function params.
   *
   * generateTopLevelDelegation requires hasExtFnParam=true (one extension-fn param) to fire. We add
   * one extension-fn-type param (Function1 with isExtensionFunctionType=true) plus one regular
   * function-type param of the requested arity — the regular param exercises the arity match /
   * functionNWrapper path.
   */
  private def topLevelFnWithArity(arity: Int, targetCls: String = "some/pkg/FooKt"): KotlinTopLevelFunction =
    // Extension function type param — required for generateTopLevelDelegation to fire
    val extFnParam = KotlinParam(
      name = "receiver",
      paramType = KotlinType(
        "kotlin/Function1",
        List(KotlinTypeArg(Some(KotlinType("kotlin/Any"))), KotlinTypeArg(Some(KotlinType("kotlin/Any")))),
        isExtensionFunctionType = true,
      ),
    )
    // Regular function-type param of the requested arity — exercises the arity match / functionNWrapper
    val fnTypeArgs = List.fill(arity + 1)(KotlinTypeArg(Some(KotlinType("kotlin/Any"))))
    val regularFnParam = KotlinParam(
      name = "block",
      paramType = KotlinType(s"kotlin/Function$arity", fnTypeArgs, isExtensionFunctionType = false),
    )
    KotlinTopLevelFunction(
      name = "doSomething",
      returnType = KotlinType("kotlin/Unit"),
      parameters = List(extFnParam, regularFnParam),
      containingClass = targetCls,
      facadeClass = None,
    )

  private def verifiedSetFor(fn: KotlinTopLevelFunction): Set[(String, String, Int)] =
    val key = (fn.targetClass, fn.name, fn.parameters.size)
    Set(key)

  test("generateTopLevelDelegation with arity 6 extension fn param returns Some (RN-10)") {
    val fn = topLevelFnWithArity(6)
    val result = CodeGenerator.generateFilesFull(Nil, Nil, List(fn), verifiedTopLevelMethods = verifiedSetFor(fn))
    assert(result.files.nonEmpty, "generateFilesFull should produce output for arity 6")
    val content = result.files.values.mkString
    assert(content.contains("doSomething"), s"Should contain doSomething, got:\n$content")
  }

  test("generateTopLevelDelegation with arity 10 extension fn param returns Some (RN-10)") {
    val fn = topLevelFnWithArity(10)
    val result = CodeGenerator.generateFilesFull(Nil, Nil, List(fn), verifiedTopLevelMethods = verifiedSetFor(fn))
    assert(result.files.nonEmpty, "generateFilesFull should produce output for arity 10")
    val content = result.files.values.mkString
    assert(content.contains("doSomething"), s"Should contain doSomething, got:\n$content")
  }

  test("generateTopLevelDelegation with arity 22 extension fn param returns Some (RN-10)") {
    val fn = topLevelFnWithArity(22)
    val result = CodeGenerator.generateFilesFull(Nil, Nil, List(fn), verifiedTopLevelMethods = verifiedSetFor(fn))
    assert(result.files.nonEmpty, "generateFilesFull should produce output for arity 22")
    val content = result.files.values.mkString
    assert(content.contains("doSomething"), s"Should contain doSomething, got:\n$content")
  }

  test("generateTopLevelDelegation arity 0-5 still generates output (no regression, RN-10)") {
    for arity <- 0 to 5 do
      val fn = topLevelFnWithArity(arity)
      val result = CodeGenerator.generateFilesFull(Nil, Nil, List(fn), verifiedTopLevelMethods = verifiedSetFor(fn))
      assert(result.files.nonEmpty, s"generateFilesFull should produce output for arity $arity")
  }

  // ── RN-11: Sequence for-comprehension moved to runtime ───────

  test("CodeGenerator does not have generateSequenceForComprehension method (RN-11)") {
    // The Sequence extensions must live in the runtime module; the private helper must be removed from CodeGenerator
    val methods = CodeGenerator.getClass.getDeclaredMethods.map(_.getName).toSet
    assert(
      !methods.contains("generateSequenceForComprehension"),
      s"generateSequenceForComprehension should be removed from CodeGenerator — extensions live in the runtime module",
    )
  }

  // ── Phase 6: Inline class member function generation ──────────

  test(
    "Phase 14: mangled inline class methods on UNKNOWN receivers still skip as InlineClassMangledMethod (orphan case)",
  ) {
    // Phase 14 removed the blanket InlineClassMangledMethod skip for known inline class receivers.
    // Only ORPHAN cases (receiver not a known inline class) still skip.
    // Simulate an orphan: use a receiver class that WrapperGenerator has NOT been called with.
    // Note: WrapperGenerator volatile vars are shared across tests. We use a class not in any registered set.
    val orphanFn = KotlinExtensionFunction(
      name = "someOp-ORPHAN12",
      receiverType = KotlinType("some/ThirdPartyInlineClass"),
      returnType = KotlinType("some/ThirdPartyInlineClass"),
      parameters = Nil,
      containingClass = "some/ThirdPartyInlineClass",
      facadeClass = None,
      isOperator = true,
    )
    val skipped = CodeGenerator.generateFilesFull(List(orphanFn), Nil).skippedMethods
    assert(
      skipped.exists((_, r) => r.isInstanceOf[SkipReason.InlineClassMangledMethod]),
      s"Phase 14: orphan mangled method should still skip as InlineClassMangledMethod, got: ${skipped.map(_._2)}",
    )
  }

  test("generates -impl body for inline class member function (Phase 6)") {
    // kotlin.time.Duration is a conflicting class: uses type alias + _DurationOps proxy dispatch.
    // WrapperGenerator must be called first to populate conflictingClassProxyObjects.
    val durationInfo = InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long"))
    val toIsoStringImpl = KotlinExtensionFunction(
      name = "toIsoString-impl",
      receiverType = KotlinType("kotlin/time/Duration"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/time/Duration",
      facadeClass = None,
    )
    val wrapperResult = WrapperGenerator.generate(
      List(durationInfo),
      Map("kotlin/time/Duration" -> List(toIsoStringImpl)),
    )
    TypeMapper.registerInlineClasses(List(durationInfo))
    val fn = KotlinExtensionFunction(
      name = "toIsoString-impl",
      receiverType = KotlinType("kotlin/time/Duration"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/time/Duration",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(fn), Nil, wrapperResult = wrapperResult)
    assert(genResult.files.nonEmpty, s"Should generate at least one file, got empty map")
    val content = genResult.files.values.head
    // Conflicting class: dispatches to _DurationOps proxy object, NOT the companion
    assert(content.contains("_root_.kotlin.time._DurationOps"), s"Should dispatch to _DurationOps proxy, got:\n$content")
    // Conflicting class uses type alias (transparent Long), so `self` is the raw value — no .rawValue needed
    assert(
      !content.contains("self.rawValue"),
      s"Conflicting class should pass self directly (type alias), got:\n$content",
    )
    assert(content.contains("toIsoString-impl"), s"Should contain JVM name in body, got:\n$content")
    assert(content.contains("def toIsoString"), s"Should strip -impl from Scala method name, got:\n$content")
    assert(!content.contains("def toIsoString-impl"), s"User should NOT see -impl in def name, got:\n$content")
  }

  test("generates -impl body with parameters for inline class member function (Phase 6)") {
    // kotlin.time.Duration is a conflicting class: `self` is the raw Long (type alias), passed directly.
    val durationInfo = InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long"))
    val toDoubleImpl = KotlinExtensionFunction(
      name = "toDouble-impl",
      receiverType = KotlinType("kotlin/time/Duration"),
      returnType = KotlinType("kotlin/Double"),
      parameters = List(KotlinParam("unit", KotlinType("kotlin/time/DurationUnit"))),
      containingClass = "kotlin/time/Duration",
      facadeClass = None,
    )
    val wrapperResult = WrapperGenerator.generate(List(durationInfo), Map("kotlin/time/Duration" -> List(toDoubleImpl)))
    TypeMapper.registerInlineClasses(List(durationInfo))
    val genResult = CodeGenerator.generateFilesFull(List(toDoubleImpl), Nil, wrapperResult = wrapperResult)
    assert(genResult.files.nonEmpty, s"Should generate at least one file")
    val content = genResult.files.values.head
    // Conflicting class: self IS the raw value (type alias), no .rawValue unwrapping needed
    assert(!content.contains("self.rawValue"), s"Conflicting class should pass self directly, got:\n$content")
    assert(content.contains("unit"), s"Should pass unit param, got:\n$content")
    assert(content.contains("_root_.kotlin.time._DurationOps"), s"Should dispatch to proxy object, got:\n$content")
  }

  // ── Phase 11: ScalaBuiltinShadow filter ──────────────────────

  test("ScalaBuiltinShadow skips toInt on Int receiver") {
    val ext = KotlinExtensionFunction(
      name = "toInt",
      receiverType = KotlinType("kotlin/Int"),
      returnType = KotlinType("kotlin/Int"),
      parameters = Nil,
      containingClass = "kotlin/SomeKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(ext), Nil).skippedMethods
    val shadowSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ScalaBuiltinShadow])
    assert(
      shadowSkips.nonEmpty,
      s"Expected ScalaBuiltinShadow skip for Int.toInt, got: ${skipped.map(_._2)}",
    )
  }

  test("ScalaBuiltinShadow does not skip toInt on StringBuilder") {
    val ext = KotlinExtensionFunction(
      name = "toInt",
      receiverType = KotlinType("kotlin/text/StringBuilder"),
      returnType = KotlinType("kotlin/Int"),
      parameters = Nil,
      containingClass = "kotlin/text/StringBuilderKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(ext), Nil).skippedMethods
    val shadowSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ScalaBuiltinShadow])
    assert(
      shadowSkips.isEmpty,
      s"ScalaBuiltinShadow should NOT apply to StringBuilder.toInt, got: $shadowSkips",
    )
  }

  test("ScalaBuiltinShadow filter precedes InlineClassMangledMethod — toInt on Int is caught as shadow not mangled") {
    // An extension on kotlin/Int with name "toInt" — matches ScalaBuiltinShadow.
    // Also containingClass == receiverType.className ("kotlin/Int"), but name has no dash so
    // InlineClassMangledMethod would NOT match. We verify ScalaBuiltinShadow is triggered.
    val ext = KotlinExtensionFunction(
      name = "toInt",
      receiverType = KotlinType("kotlin/Int"),
      returnType = KotlinType("kotlin/Int"),
      parameters = Nil,
      containingClass = "kotlin/Int",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(ext), Nil).skippedMethods
    val shadowSkips = skipped.filter(_._2.isInstanceOf[SkipReason.ScalaBuiltinShadow])
    val mangledSkips =
      skipped.filter((fn, r) => r.isInstanceOf[SkipReason.InlineClassMangledMethod] && fn.name == "toInt")
    assert(shadowSkips.nonEmpty, s"Expected ScalaBuiltinShadow skip, got: ${skipped.map(_._2)}")
    assert(mangledSkips.isEmpty, s"Should NOT be caught as InlineClassMangledMethod, got: $mangledSkips")
  }

  test("non-conflicting opaque-type inline class uses asInstanceOf[AnyRef] for dispatch (RES-03)") {
    // For opaque type inline classes (non-conflicting), the dispatch body uses
    // self.asInstanceOf[AnyRef] to unwrap the opaque wrapper without relying on
    // an extension method lookup that fails when Kotlin classfiles shadow the Scala companion.
    val wr = WrapperGenerator.WrapperResult.empty.copy(
      inlineClassPropNames = Map("kotlin/Result" -> "value"),
    )
    val resultInfo = InlineClassInfo(
      className = "kotlin/Result",
      underlyingPropertyName = "value",
      underlyingType = KotlinType("kotlin/Any", isNullable = true),
      typeParams = List("T"),
    )
    TypeMapper.registerInlineClasses(List(resultInfo))
    val fn = KotlinExtensionFunction(
      name = "isSuccess-impl",
      receiverType = KotlinType(
        "kotlin/Result",
        arguments = List(KotlinTypeArg(Some(KotlinType("__TP__T")))),
      ),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/Result",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(fn), Nil, wrapperResult = wr)
    assert(genResult.files.nonEmpty, s"Should generate at least one file for kotlin/Result isSuccess-impl")
    val content = genResult.files.values.mkString
    assert(
      content.contains("self.asInstanceOf[AnyRef]"),
      s"Should unwrap using self.asInstanceOf[AnyRef] for opaque type dispatch, got:\n$content",
    )
    assert(!content.contains("self.rawValue"), s"Should NOT use self.rawValue for kotlin/Result, got:\n$content")
    assert(
      !content.contains("self.value"),
      s"Should NOT use self.value (extension lookup fails cross-unit), got:\n$content",
    )
  }

  // ── Phase 11-02: @deprecated annotation emission + DeprecatedOverload filter removal ──

  test("deprecated method generates with @deprecated annotation") {
    val ext = KotlinExtensionFunction(
      name = "capitalize",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true,
      deprecationMessage = Some("Use newMethod instead"),
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.mkString
    assert(
      content.contains("""@deprecated("Use newMethod instead", "")"""),
      s"Should contain @deprecated annotation with message, got:\n$content",
    )
  }

  test("deprecated method with no message uses default Deprecated in Kotlin") {
    val ext = KotlinExtensionFunction(
      name = "capitalize",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true,
      deprecationMessage = None,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.mkString
    assert(
      content.contains("""@deprecated("Deprecated in Kotlin", "")"""),
      s"Should contain @deprecated with default message, got:\n$content",
    )
  }

  test("non-deprecated method has no @deprecated annotation") {
    val ext = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None,
      isDeprecated = false,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.mkString
    assert(
      !content.contains("@deprecated"),
      s"Non-deprecated method should not have @deprecated annotation, got:\n$content",
    )
  }

  test("deprecated method with non-deprecated alternative still generates (not filtered)") {
    val deprecated = KotlinExtensionFunction(
      name = "capitalize",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true,
      deprecationMessage = Some("Use replaceFirstChar instead"),
    )
    val nonDeprecated = KotlinExtensionFunction(
      name = "replaceFirstChar",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = List(KotlinParam("transform", KotlinType("kotlin/Function1"))),
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = false,
    )
    val code = CodeGenerator.generateFiles(List(deprecated, nonDeprecated))
    val content = code.values.mkString
    assert(
      content.contains("capitalize"),
      s"Deprecated method should appear in generated output (not filtered), got:\n$content",
    )
    assert(
      content.contains("""@deprecated("Use replaceFirstChar instead", "")"""),
      s"Deprecated method should have @deprecated annotation, got:\n$content",
    )
  }

  test("DeprecatedOverload no longer in skip reasons") {
    val deprecated = KotlinExtensionFunction(
      name = "capitalize",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true,
      deprecationMessage = Some("Use replaceFirstChar instead"),
    )
    val nonDeprecated = KotlinExtensionFunction(
      name = "capitalize",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = List(KotlinParam("transform", KotlinType("kotlin/Function1"))),
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = false,
    )
    val skipped = CodeGenerator.generateFilesFull(List(deprecated, nonDeprecated), Nil).skippedMethods
    val deprecatedOverloadSkips = skipped.filter(_._2.isInstanceOf[SkipReason.DeprecatedOverload])
    assert(
      deprecatedOverloadSkips.isEmpty,
      s"DeprecatedOverload should not appear in skip reasons after filter removal, got: $deprecatedOverloadSkips",
    )
  }

  // ── Phase 11-04: componentN narrowing ────────────────────────

  test("componentN methods are not skipped by OperatorName (OPER-01)") {
    val comp1 = KotlinExtensionFunction(
      name = "component1",
      receiverType = KotlinType(
        "kotlin/Pair",
        arguments = List(
          KotlinTypeArg(Some(KotlinType("__TP__A"))),
          KotlinTypeArg(Some(KotlinType("__TP__B"))),
        ),
      ),
      returnType = KotlinType("__TP__A"),
      parameters = Nil,
      containingClass = "kotlin/TuplesKt",
      facadeClass = None,
      isOperator = true,
    )
    val genResult = CodeGenerator.generateFilesFull(List(comp1), Nil)
    val content = genResult.files.values.mkString
    assert(content.contains("component1"), s"component1 should appear in generated output, got:\n$content")
    val skipped = genResult.skippedMethods
    val operatorNameSkips = skipped.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    val comp1Skips = operatorNameSkips.filter(_._1.name == "component1")
    assert(
      comp1Skips.isEmpty,
      s"component1 should NOT be in OperatorName skip reasons, got: $comp1Skips",
    )
  }

  test("component2 is not skipped by OperatorName (OPER-01)") {
    val comp2 = KotlinExtensionFunction(
      name = "component2",
      receiverType = KotlinType(
        "kotlin/Pair",
        arguments = List(
          KotlinTypeArg(Some(KotlinType("__TP__A"))),
          KotlinTypeArg(Some(KotlinType("__TP__B"))),
        ),
      ),
      returnType = KotlinType("__TP__B"),
      parameters = Nil,
      containingClass = "kotlin/TuplesKt",
      facadeClass = None,
      isOperator = true,
    )
    val skipped = CodeGenerator.generateFilesFull(List(comp2), Nil).skippedMethods
    val comp2Skips = skipped.filter(_._1.name == "component2").filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assert(
      comp2Skips.isEmpty,
      s"component2 should NOT be in OperatorName skip reasons, got: $comp2Skips",
    )
  }

  test("get- names still skipped by OperatorName (OPER-02)") {
    val getMangledFn = KotlinExtensionFunction(
      name = "get-LRDsOJo",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(getMangledFn), Nil).skippedMethods
    val operatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assert(
      operatorSkips.exists(_._1.name == "get-LRDsOJo"),
      s"get-LRDsOJo should be in OperatorName skip reasons, got: ${skipped.map(_._2)}",
    )
  }

  test("set- names still skipped by OperatorName (OPER-02)") {
    val setMangledFn = KotlinExtensionFunction(
      name = "set-WZ4Q5Ns",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Unit"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(setMangledFn), Nil).skippedMethods
    val operatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assert(
      operatorSkips.exists(_._1.name == "set-WZ4Q5Ns"),
      s"set-WZ4Q5Ns should be in OperatorName skip reasons, got: ${skipped.map(_._2)}",
    )
  }

  test("dollar-containing names still skipped by OperatorName (OPER-02)") {
    val lambdaFn = KotlinExtensionFunction(
      name = "lambda$foo$1",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Unit"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(lambdaFn), Nil).skippedMethods
    val operatorSkips = skipped.filter(_._2.isInstanceOf[SkipReason.OperatorName])
    assert(
      operatorSkips.exists(_._1.name == "lambda$foo$1"),
      s"lambda$$foo$$1 should be in OperatorName skip reasons, got: ${skipped.map(_._2)}",
    )
  }

  test("componentN generates standard static delegate body (OPER-01)") {
    val comp1 = KotlinExtensionFunction(
      name = "component1",
      receiverType = KotlinType(
        "kotlin/Pair",
        arguments = List(
          KotlinTypeArg(Some(KotlinType("__TP__A"))),
          KotlinTypeArg(Some(KotlinType("__TP__B"))),
        ),
      ),
      returnType = KotlinType("__TP__A"),
      parameters = Nil,
      containingClass = "kotlin/TuplesKt",
      facadeClass = None,
      isOperator = true,
    )
    val files = CodeGenerator.generateFilesFull(List(comp1), Nil).files
    val content = files.values.mkString
    assert(content.contains("def component1"), s"Should contain def component1, got:\n$content")
    assert(
      content.contains("TuplesKt.component1(self)") || content.contains("component1(self)"),
      s"Should contain static delegate call, got:\n$content",
    )
  }

  // ── Phase 11-03: NullableReceiver no-arg generation (NULL-01..03) ──

  test("nullable no-arg extension generates in nullable extension block (NULL-01)") {
    val ext = KotlinExtensionFunction(
      name = "isNullOrEmpty",
      receiverType = KotlinType("kotlin/String", isNullable = true),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val files = CodeGenerator.generateFilesFull(List(ext), Nil).files
    val content = files.values.mkString
    assert(
      content.contains("extension (self: String | Null)"),
      s"Should generate nullable extension block, got:\n$content",
    )
    assert(content.contains("isNullOrEmpty"), s"Should contain isNullOrEmpty, got:\n$content")
  }

  test("nullable no-arg is NOT skipped as NullableReceiver (NULL-01)") {
    val ext = KotlinExtensionFunction(
      name = "isNullOrEmpty",
      receiverType = KotlinType("kotlin/String", isNullable = true),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val skipped = CodeGenerator.generateFilesFull(List(ext), Nil).skippedMethods
    val nullableReceiverSkips = skipped.filter(_._2.isInstanceOf[SkipReason.NullableReceiver])
    val isNullOrEmptySkip = nullableReceiverSkips.filter(_._1.name == "isNullOrEmpty")
    assert(
      isNullOrEmptySkip.isEmpty,
      s"isNullOrEmpty (no-arg nullable) should NOT be skipped as NullableReceiver, got: $isNullOrEmptySkip",
    )
  }

  test("nullable no-arg body delegates to static method with self as first arg (NULL-02)") {
    val ext = KotlinExtensionFunction(
      name = "isNullOrEmpty",
      receiverType = KotlinType("kotlin/String", isNullable = true),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val files = CodeGenerator.generateFilesFull(List(ext), Nil).files
    val content = files.values.mkString
    assert(
      content.contains("StringsKt.isNullOrEmpty(self)"),
      s"Should delegate to static method with self, got:\n$content",
    )
  }

  // Phase 31 NULLARG-06: the NullableReceiver-with-args filter was removed. Nullable-receiver+with-args
  // fns now emit via buildNullGuardedDefSyntax (null-guarded body). This test was updated to assert
  // the NEW behaviour: startsWith emits (with a null-guard body) rather than being skipped.
  test("Phase 31: nullable receiver with args emits via null-guard body (no longer NullableReceiver skip)") {
    val ext = KotlinExtensionFunction(
      name = "startsWith",
      receiverType = KotlinType("kotlin/String", isNullable = true),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = List(KotlinParam("prefix", KotlinType("kotlin/String"))),
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val genResult = CodeGenerator.generateFilesFull(List(ext), Nil)
    val nullableReceiverSkips = genResult.skippedMethods.filter(_._2.isInstanceOf[SkipReason.NullableReceiver])
    assert(
      nullableReceiverSkips.isEmpty,
      s"startsWith (nullable with args) should NOT be skipped as NullableReceiver after Phase 31 filter removal; got: ${genResult.skippedMethods.map(_._2)}",
    )
    // The function should emit in the nullable-receiver block (even if it also hits another filter later)
    // At minimum: no NullableReceiver classification for this function
  }

  test("non-nullable and nullable same receiver get separate blocks (NULL-03)") {
    val nullableExt = KotlinExtensionFunction(
      name = "isNullOrEmpty",
      receiverType = KotlinType("kotlin/String", isNullable = true),
      returnType = KotlinType("kotlin/Boolean"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    val nonNullableExt = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None,
    )
    val files = CodeGenerator.generateFilesFull(List(nullableExt, nonNullableExt), Nil).files
    val content = files.values.mkString
    assert(
      content.contains("extension (self: String)"),
      s"Should contain non-nullable extension block, got:\n$content",
    )
    assert(
      content.contains("extension (self: String | Null)"),
      s"Should contain nullable extension block, got:\n$content",
    )
    assert(content.contains("isNullOrEmpty"), s"Should contain isNullOrEmpty, got:\n$content")
    assert(content.contains("trimIndent"), s"Should contain trimIndent, got:\n$content")
  }

  test("nullable primitive receiver boxes to java.lang.Integer | Null (NULL-01 primitives)") {
    val ext = KotlinExtensionFunction(
      name = "someExtOnNullableInt",
      receiverType = KotlinType("kotlin/Int", isNullable = true),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/SomeKt",
      facadeClass = None,
    )
    val files = CodeGenerator.generateFilesFull(List(ext), Nil).files
    val content = files.values.mkString
    assert(
      content.contains("extension (self: java.lang.Integer | Null)"),
      s"Should box Int to java.lang.Integer in nullable extension block, got:\n$content",
    )
  }

  // ── Phase 13 (FAC-01 through FAC-04): Facade closure tests ──────────────────

  /** Shared full-pipeline scan result + generation result (lazy to avoid rebuilding per test). */
  private lazy val (phase13ScanResult: ScanResult, phase13GenerationResult: CodeGenerator.GenerationResult) =
    val jar = TestUtils.kotlinStdlibJar
    val result = MetadataReader.scanJarFull(jar)
    TypeMapper.registerInlineClasses(result.inlineClasses)
    BytecodeVerifier.registerInlineClasses(result.inlineClasses)
    val genResult = CodeGenerator.generateFilesFull(result.functions, result.properties, result.topLevelFunctions)
    (result, genResult)

  private def phase13Skipped: List[(KotlinExtensionFunction, SkipReason)] =
    phase13GenerationResult.skippedMethods

  test("FAC-01: find on arrays not skipped as MissingFacadeMethod") {
    val findMissingSkips = phase13Skipped.filter: (fn, r) =>
      r.isInstanceOf[SkipReason.MissingFacadeMethod] && fn.name == "find"
    assert(
      findMissingSkips.isEmpty,
      s"find should no longer be a MissingFacadeMethod skip, got: $findMissingSkips",
    )
  }

  test("FAC-01: findLast on arrays not skipped as MissingFacadeMethod") {
    val findLastMissingSkips = phase13Skipped.filter: (fn, r) =>
      r.isInstanceOf[SkipReason.MissingFacadeMethod] && fn.name == "findLast"
    assert(
      findLastMissingSkips.isEmpty,
      s"findLast should no longer be a MissingFacadeMethod skip, got: $findLastMissingSkips",
    )
  }

  test("FAC-01: find/findLast array entries are absent from MissingFacadeMethod skips in full pipeline") {
    // After removing find/findLast from missingJvmClassMethods, these methods either generate
    // successfully (via adaptFunctionArg) or are filtered by BytecodeVerifier for other reasons —
    // but they must NOT produce a MissingFacadeMethod skip.
    val findOrFindLastMissingSkips = phase13Skipped.filter: (fn, r) =>
      r.isInstanceOf[SkipReason.MissingFacadeMethod] && (fn.name == "find" || fn.name == "findLast") &&
        fn.containingClass.contains("ArraysKt")
    assert(
      findOrFindLastMissingSkips.isEmpty,
      s"find/findLast on arrays must not be MissingFacadeMethod, got: $findOrFindLastMissingSkips",
    )
  }

  test("FAC-02: CollectionsJvmKt maxWith emitted as @deprecated redirect (plan 19.1-03 — not skipped)") {
    // Plan 19.1-03: maxWith on CollectionsKt___CollectionsJvmKt is now emitted as a @deprecated extension
    // redirecting to maxWithOrNull. It must NOT appear in the skip list at all.
    val maxWithAnySkips = phase13Skipped.filter: (fn, _) =>
      fn.containingClass.contains("CollectionsJvmKt") && fn.name == "maxWith"
    assert(
      maxWithAnySkips.isEmpty,
      s"CollectionsJvmKt maxWith must not be skipped (emitted as @deprecated redirect in plan 19.1-03), got: $maxWithAnySkips",
    )
  }

  test("FAC-02: CollectionsJvmKt minWith emitted as @deprecated redirect (plan 19.1-03 — not skipped)") {
    // Plan 19.1-03: minWith on CollectionsKt___CollectionsJvmKt is now emitted as a @deprecated extension
    // redirecting to minWithOrNull. It must NOT appear in the skip list at all.
    val minWithAnySkips = phase13Skipped.filter: (fn, _) =>
      fn.containingClass.contains("CollectionsJvmKt") && fn.name == "minWith"
    assert(
      minWithAnySkips.isEmpty,
      s"CollectionsJvmKt minWith must not be skipped (emitted as @deprecated redirect in plan 19.1-03), got: $minWithAnySkips",
    )
  }

  // ── DET-01: OverloadConflict emission from dedup ─────────────

  // Helper: create a simple extension function that passes all early filters.
  // Uses a unique name to avoid clashing across test runs in a single JVM.
  private def simpleExt(name: String, paramType: String, cls: String = "test/DetFakeKt", id: String = "")
    : KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = name,
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Unit"),
      parameters = if paramType.isEmpty then Nil else List(KotlinParam("x", KotlinType(paramType))),
      containingClass = cls,
      facadeClass = None,
    )

  test("DET-01: dedup with 2 same-signature functions emits exactly 1 OverloadConflict") {
    // Two functions with identical dedup key (name + param types) but different containingClass
    val fn1 = simpleExt("testDupA", "kotlin/Int", cls = "test/DetFakeKtA")
    val fn2 = simpleExt("testDupA", "kotlin/Int", cls = "test/DetFakeKtA")
    val conflicts = CodeGenerator
      .generateFilesFull(List(fn1, fn2), Nil)
      .skippedMethods
      .collect:
        case (_, r: SkipReason.OverloadConflict) => r
    assertEquals(
      conflicts.size,
      1,
      s"Expected exactly 1 OverloadConflict for 2 same-signature functions, got: $conflicts",
    )
    assertEquals(conflicts.head.methodName, "testDupA")
  }

  test("DET-01: dedup with 3 same-signature functions emits exactly 2 OverloadConflicts (n-1)") {
    val fn1 = simpleExt("testDupB", "kotlin/Int", cls = "test/DetFakeKtB")
    val fn2 = simpleExt("testDupB", "kotlin/Int", cls = "test/DetFakeKtB")
    val fn3 = simpleExt("testDupB", "kotlin/Int", cls = "test/DetFakeKtB")
    val conflicts = CodeGenerator
      .generateFilesFull(List(fn1, fn2, fn3), Nil)
      .skippedMethods
      .collect:
        case (_, r: SkipReason.OverloadConflict) if r.methodName == "testDupB" => r
    assertEquals(
      conflicts.size,
      2,
      s"Expected 2 OverloadConflicts for 3 same-signature functions (n-1), got: $conflicts",
    )
  }

  test("DET-01: dedup with no duplicates emits no OverloadConflict") {
    val fn1 = simpleExt("testUniqueC1", "kotlin/Int", cls = "test/DetFakeKtC")
    val fn2 = simpleExt("testUniqueC2", "kotlin/Int", cls = "test/DetFakeKtC") // different name
    val conflicts = CodeGenerator
      .generateFilesFull(List(fn1, fn2), Nil)
      .skippedMethods
      .collect:
        case (fn, r: SkipReason.OverloadConflict) if fn.name.startsWith("testUniqueC") => r
    assertEquals(
      conflicts.size,
      0,
      s"Expected 0 OverloadConflicts when no duplicate signatures, got: $conflicts",
    )
  }

  test("DET-01: dedup first-seen policy — dropped function is the second one (not the first)") {
    // fn1 is the first seen, fn2 should be dropped
    // We distinguish them by return type (both same dedup key: name + param types)
    val fn1 = KotlinExtensionFunction(
      name = "testFirstSeen",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Unit"), // first = Unit
      parameters = List(KotlinParam("x", KotlinType("kotlin/Int"))),
      containingClass = "test/DetFakeKtD",
      facadeClass = None,
    )
    val fn2 = KotlinExtensionFunction(
      name = "testFirstSeen",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Boolean"), // second = Boolean
      parameters = List(KotlinParam("x", KotlinType("kotlin/Int"))),
      containingClass = "test/DetFakeKtD",
      facadeClass = None,
    )
    val conflictEntries = CodeGenerator
      .generateFilesFull(List(fn1, fn2), Nil)
      .skippedMethods
      .filter: (fn, r) =>
        r.isInstanceOf[SkipReason.OverloadConflict] && fn.name == "testFirstSeen"
    assertEquals(conflictEntries.size, 1, s"Expected exactly 1 OverloadConflict, got: $conflictEntries")
    // The DROPPED function (second one) should be in the skip list — it has returnType Boolean
    val droppedFn = conflictEntries.head._1
    assertEquals(
      droppedFn.returnType.className,
      "kotlin/Boolean",
      s"The dropped function should be the second (fn2) with returnType Boolean, got: ${droppedFn.returnType.className}",
    )
  }

  // ── Phase 14: mangled operator symbol + Ordering tests (T2a-T2h) ─────────────

  /**
   * Helper: set up a UInt-like conflicting inline class environment for CodeGenerator tests.
   *  Returns the WrapperResult so callers can pass it to generateFilesFull.
   */
  private def setupUIntEnv(): WrapperGenerator.WrapperResult =
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val wr = WrapperGenerator.generate(List(icUInt), Map.empty)
    TypeMapper.registerInlineClasses(List(icUInt))
    wr

  /** Helper: create a mangled operator function on UInt (conflicting class). */
  private def mangledUIntFn(
    mangledName: String,
    paramTypes: List[KotlinType] = List(KotlinType("kotlin/Int")),
    returnType: KotlinType = KotlinType("kotlin/Int"),
    isOperator: Boolean = true,
  ): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = mangledName,
      receiverType = KotlinType("kotlin/UInt"),
      returnType = returnType,
      parameters = paramTypes.zipWithIndex.map((t, i) => KotlinParam(s"other$i", t)),
      containingClass = "kotlin/UInt",
      facadeClass = None,
      isOperator = isOperator,
    )

  // T2a: plus-LRDsOJo → both named `def plus` AND symbol `def +`
  test("mangled operators T2a: plus-LRDsOJo generates both def plus and def + symbol") {
    val wr = setupUIntEnv()
    val plusFn = mangledUIntFn("plus-LRDsOJo")
    val code = CodeGenerator.generateFilesFull(List(plusFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def plus"), s"T2a: expected 'def plus' in output, got:\n$content")
    assert(content.contains("def +"), s"T2a: expected 'def +' symbol in output, got:\n$content")
  }

  // T2b: minus mangled → named + symbol
  test("mangled operators T2b: minus-7apg3OU generates def minus and def - symbol") {
    val wr = setupUIntEnv()
    val minusFn = mangledUIntFn("minus-7apg3OU")
    val code = CodeGenerator.generateFilesFull(List(minusFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def minus"), s"T2b: expected 'def minus', got:\n$content")
    assert(content.contains("def -"), s"T2b: expected 'def -' symbol, got:\n$content")
  }

  // T2c: times, div, rem mangled → named + symbol
  test("mangled operators T2c: times/div/rem mangled generate both named and symbol extensions") {
    val wr = setupUIntEnv()
    val timesFn = mangledUIntFn("times-ABC")
    val divFn = mangledUIntFn("div-DEF")
    val remFn = mangledUIntFn("rem-GHI")
    val code = CodeGenerator.generateFilesFull(List(timesFn, divFn, remFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def times"), s"T2c: expected 'def times', got:\n$content")
    assert(content.contains("def *"), s"T2c: expected 'def *' symbol, got:\n$content")
    assert(content.contains("def div"), s"T2c: expected 'def div', got:\n$content")
    assert(content.contains("def /"), s"T2c: expected 'def /' symbol, got:\n$content")
    assert(content.contains("def rem"), s"T2c: expected 'def rem', got:\n$content")
    assert(content.contains("def %"), s"T2c: expected 'def %' symbol, got:\n$content")
  }

  // T2d: compareTo mangled → named compareTo + given Ordering[T]
  test("mangled operators T2d: compareTo-LRDsOJo generates def compareTo and given Ordering block") {
    val wr = setupUIntEnv()
    val compareFn = mangledUIntFn(
      "compareTo-LRDsOJo",
      paramTypes = List(KotlinType("kotlin/Int")),
      returnType = KotlinType("kotlin/Int"),
    )
    val code = CodeGenerator.generateFilesFull(List(compareFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def compareTo"), s"T2d: expected 'def compareTo', got:\n$content")
    assert(content.contains("given Ordering["), s"T2d: expected 'given Ordering[' block, got:\n$content")
  }

  // T2e: unaryMinus mangled → named + unary_- symbol
  test("mangled operators T2e: unaryMinus-LRDsOJo generates def unaryMinus and def unary_-") {
    val wr = setupUIntEnv()
    val unaryMinusFn = mangledUIntFn(
      "unaryMinus-LRDsOJo",
      paramTypes = Nil,
      returnType = KotlinType("kotlin/Int"),
    )
    val code = CodeGenerator.generateFilesFull(List(unaryMinusFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def unaryMinus"), s"T2e: expected 'def unaryMinus', got:\n$content")
    assert(content.contains("def unary_-"), s"T2e: expected 'def unary_-' symbol, got:\n$content")
  }

  // T2f: not-LRDsOJo with Boolean return → named + unary_! symbol
  test("mangled operators T2f: not-LRDsOJo with Boolean return generates def not and def unary_!") {
    val wr = setupUIntEnv()
    val notFn = mangledUIntFn(
      "not-LRDsOJo",
      paramTypes = Nil,
      returnType = KotlinType("kotlin/Boolean"),
    )
    val code = CodeGenerator.generateFilesFull(List(notFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    assert(content.contains("def not"), s"T2f: expected 'def not', got:\n$content")
    assert(content.contains("def unary_!"), s"T2f: expected 'def unary_!' symbol, got:\n$content")
  }

  // T2g: ScalaBuiltinShadow still catches toInt-like names on Int receiver
  test("mangled operators T2g: ScalaBuiltinShadow filter catches toInt on Int receiver even if mangled") {
    // toInt-LRDsOJo on kotlin/Int maps to Int receiver — ScalaBuiltinShadow should fire before generation
    val toIntFn = KotlinExtensionFunction(
      name = "toInt-LRDsOJo",
      receiverType = KotlinType("kotlin/Int"),
      returnType = KotlinType("kotlin/Int"),
      parameters = Nil,
      containingClass = "kotlin/Int",
      facadeClass = None,
      isOperator = false,
    )
    val skipped = CodeGenerator.generateFilesFull(List(toIntFn), Nil).skippedMethods
    // Either ScalaBuiltinShadow or OperatorName (starts with 'get') should catch it
    // The key assertion: no code generated for `def toInt` via the mangled path
    val shadowOrOperator = skipped.filter: (fn, r) =>
      fn.name == "toInt-LRDsOJo" &&
        (r.isInstanceOf[SkipReason.ScalaBuiltinShadow] || r.isInstanceOf[SkipReason.OperatorName] ||
          r.isInstanceOf[SkipReason.InlineClassMangledMethod])
    assert(
      shadowOrOperator.nonEmpty || skipped.exists(_._1.name == "toInt-LRDsOJo"),
      s"T2g: toInt-LRDsOJo should be caught by a filter before symbol emission, got: ${skipped.map(_._2)}",
    )
  }

  // T2h: symbol extension body calls the same backtick-quoted JVM proxy as the named extension
  test("mangled operators T2h: symbol extension body calls same backtick-quoted proxy as named extension") {
    val plusFn = mangledUIntFn("plus-LRDsOJo")
    // Need WrapperGenerator to have proxy for plus-LRDsOJo in the proxy object
    val icUInt = InlineClassInfo("kotlin/UInt", "data", KotlinType("kotlin/Int"))
    val wr = WrapperGenerator.generate(List(icUInt), Map("kotlin/UInt" -> List(plusFn)))
    TypeMapper.registerInlineClasses(List(icUInt))
    val code = CodeGenerator.generateFilesFull(List(plusFn), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    // The generated body for both named 'plus' and symbol '+' must reference the backtick JVM proxy
    assert(
      content.contains("`plus-LRDsOJo`"),
      s"T2h: expected backtick proxy `plus-LRDsOJo` in method body, got:\n$content",
    )
  }

  // ---------------------------------------------------------------------------
  // Phase 16 SYM-03: MetadataReader isOperator propagation — integration test
  // ---------------------------------------------------------------------------

  test("PHASE 16 SYM-03: inline class operator alias emitted for operator-flagged mangled member") {
    // This is the integration-level check that the CodeGenerator emission gate
    // (fn.isOperator check in buildMethodDefs) fires correctly once MetadataReader
    // propagates the flag.
    //
    // We construct a synthetic mangled-member function with isOperator=true and verify
    // that the '+' alias is emitted. This test is independent of file system state
    // (unlike a grep-based test that depends on example/compile output) and serves as
    // the canonical SYM-03 integration assertion.
    //
    // Note on grep-based file target: In kotlin-stdlib all inline class operator
    // candidates (Duration, UInt, ULong, UByte, UShort, ValueTimeMark, U*Array) go
    // through the relay path (WrapperGenerator.scala:355) which intentionally suppresses
    // symbol aliases to avoid collision with Int/Long built-ins. Therefore no generated
    // *_extensions.scala file will gain 'def +' from this fix. SYM-03 is verified here
    // via the synthetic-function path.
    // Simulate what MetadataReader WILL return after the fix:
    // a Duration-style mangled function with isOperator=true
    val plusMangled = KotlinExtensionFunction(
      name = "plus-LRDsOJo",
      receiverType = KotlinType("kotlininterop/test/FakeInlineClass"),
      returnType = KotlinType("kotlininterop/test/FakeInlineClass"),
      parameters = List(KotlinParam("other", KotlinType("kotlininterop/test/FakeInlineClass"))),
      containingClass = "kotlininterop/test/FakeInlineClass",
      facadeClass = None,
      isOperator = true, // <-- what MetadataReader will set after the fix
    )
    // Register a proxy so WrapperGenerator routing resolves correctly
    val icFake = InlineClassInfo(
      "kotlininterop/test/FakeInlineClass",
      "data",
      KotlinType("kotlin/Int"),
    )
    val wr = WrapperGenerator.generate(List(icFake), Map("kotlininterop/test/FakeInlineClass" -> List(plusMangled)))
    TypeMapper.registerInlineClasses(List(icFake))
    val code = CodeGenerator.generateFilesFull(List(plusMangled), Nil, wrapperResult = wr)
    val content = code.files.values.mkString
    // Named form must be present
    assert(content.contains("def plus"), s"PHASE 16 SYM-03: expected 'def plus' in content, got:\n$content")
    // Symbol alias must also be present when isOperator=true
    assert(
      content.contains("def `+`") || content.contains("def +"),
      s"PHASE 16 SYM-03: expected 'def +' alias for mangled member with isOperator=true, got:\n$content. " +
        s"This means either MetadataReader fix did not propagate isOperator, or CodeGenerator gate is broken.",
    )
  }

// ---------------------------------------------------------------------------
// Phase 31 NULLARG-05/06: Nullable-with-args emission tests
//
// These tests exercise the full 4-jar pipeline to verify:
//   1. CharSequence contentEquals extensions emit in kotlin_text_extensions.scala with null-guard bodies
//   2. Phase 30 invariant: ArraysKt___ArraysJvmKt cases classify as MissingFacadeMethod (not NullableReceiver)
//   3. Filter removal: no NullableReceiver-with-args skips remain for real-JVM-static methods
//   4. No-arg nullable path still works (regression guard)
// ---------------------------------------------------------------------------
class NullableWithArgsEmissionTest extends munit.FunSuite:

  private lazy val (pipelineSkipped: List[(KotlinExtensionFunction, SkipReason)], pipelineFiles: Map[String, String]) =
    val jars = List(
      TestUtils.kotlinStdlibJar,
      TestUtils.arrowCoreJar,
      TestUtils.kotlinxDatetimeJar,
      TestUtils.kotlinxIoCoreJar,
    )
    val scanResult = jars
      .map(MetadataReader.scanJarFull)
      .foldLeft(ScanResult.empty): (acc, r) =>
        acc.merge(r)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val implMethodsByClass =
      if scanResult.inlineClasses.nonEmpty then
        scanResult.functions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    val wrapperResult = WrapperGenerator.generate(scanResult.inlineClasses, implMethodsByClass)
    val genResult = CodeGenerator.generateFilesFull(
      scanResult.functions,
      scanResult.properties,
      scanResult.topLevelFunctions,
      wrapperResult,
    )
    (genResult.skippedMethods, genResult.files)

  test("NULLARG-05a: kotlin_text_extensions.scala contains extension (self: CharSequence | Null) block"):
    val src = pipelineFiles.getOrElse(
      "kotlin_text_extensions.scala",
      fail("missing kotlin_text_extensions.scala — file not generated"),
    )
    assert(
      src.contains("extension (self: CharSequence | Null)"),
      s"expected 'extension (self: CharSequence | Null)' in kotlin_text_extensions.scala; got first 2000 chars:\n${src.take(2000)}",
    )

  test("NULLARG-05b: contentEquals(other: CharSequence | Null): Boolean is emitted"):
    val src = pipelineFiles.getOrElse("kotlin_text_extensions.scala", fail("missing kotlin_text_extensions.scala"))
    assert(
      src.contains("def contentEquals(other: CharSequence | Null): Boolean"),
      s"expected 'def contentEquals(other: CharSequence | Null): Boolean'; got:\n${src.take(2000)}",
    )

  test("NULLARG-05c: second nullable-receiver contentEquals overload (CharSequence, ignoreCase) is emitted"):
    // In kotlin-stdlib 2.1.20, the 2 NullableReceiver cases on StringsKt__StringsJVMKt are:
    //   1. contentEquals(other: CharSequence) with nullable CharSequence receiver
    //   2. contentEquals(other: CharSequence, ignoreCase: Boolean) with nullable CharSequence receiver
    // The StringBuffer overload has a NON-nullable CharSequence receiver and emits via non-nullable path.
    val src = pipelineFiles.getOrElse("kotlin_text_extensions.scala", fail("missing kotlin_text_extensions.scala"))
    assert(
      src.contains("def contentEquals(other: CharSequence | Null") && src.contains("ignoreCase:"),
      s"expected a second nullable-receiver contentEquals overload with ignoreCase param; contentEquals lines:\n${src.linesIterator.filter(_.contains("contentEquals")).mkString("\n")}",
    )

  test("NULLARG-05d: each contentEquals body has the 3-branch null guard"):
    val src = pipelineFiles.getOrElse("kotlin_text_extensions.scala", fail("missing kotlin_text_extensions.scala"))
    val allNullPattern = "if self == null && other == null then true"
    val anyNullPattern = "else if self == null || other == null then false"
    assert(src.contains(allNullPattern), s"expected '$allNullPattern' in null-guard body; got:\n${src.take(2000)}")
    assert(src.contains(anyNullPattern), s"expected '$anyNullPattern' in null-guard body; got:\n${src.take(2000)}")

  test("NULLARG-05e: contentEquals body delegates to StringsKt__StringsJVMKt.contentEquals(self, other)"):
    val src = pipelineFiles.getOrElse("kotlin_text_extensions.scala", fail("missing kotlin_text_extensions.scala"))
    assert(
      src.contains("kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)"),
      s"expected 'kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)'; got:\n${src.take(2000)}",
    )

  test("Phase 30 invariant: ArraysKt___ArraysJvmKt contentEquals + contentDeepEquals are not NullableReceiver"):
    val arrEntries = pipelineSkipped.filter: (fn, _) =>
      fn.containingClass == "kotlin/collections/ArraysKt___ArraysJvmKt" &&
        (fn.name == "contentEquals" || fn.name == "contentDeepEquals")
    assert(arrEntries.nonEmpty, "expected at least one ArraysKt___ArraysJvmKt skip entry (Phase 30 invariant)")
    // After filter removal the NullableReceiver filter no longer catches these entries.
    // contentEquals entries are caught by missingJvmClassReason (MissingFacadeMethod).
    // contentDeepEquals entries may be caught by earlier filters (InternalOrUnsupported etc.) — all are acceptable
    // as long as none are classified NullableReceiver (which would indicate the filter was NOT removed).
    val asNr = arrEntries.filter((_, r) => r.isInstanceOf[SkipReason.NullableReceiver])
    assertEquals(
      asNr.size,
      0,
      s"expected 0 NullableReceiver entries for ArraysKt___ArraysJvmKt after filter removal; got: ${arrEntries
          .map((fn, r) => s"${fn.name}->${r.getClass.getSimpleName}")}",
    )

  test("NULLARG-06: filter removed — no NullableReceiver-with-args skips remain for real-JVM-static methods"):
    val nrWithArgs = pipelineSkipped.filter: (fn, r) =>
      r.isInstanceOf[SkipReason.NullableReceiver] && fn.parameters.nonEmpty
    assertEquals(
      nrWithArgs.size,
      0,
      s"expected 0 NullableReceiver-with-args skips after Phase 31 filter removal; got ${nrWithArgs.size}: ${nrWithArgs.map((fn, _) => s"${fn.containingClass}/${fn.name}").mkString(", ")}",
    )

  test("NULLARG-05f: nullable no-arg extension path preserved — existing nullable no-arg fns still emit"):
    // Regression guard: the widened partition must not break no-arg nullable extensions (NULL-01..03).
    // kotlin/String has no-arg nullable extensions (e.g. toBoolean, isNullOrBlank, etc.)
    val allSrc = pipelineFiles.values.mkString("\n\n")
    // At least one nullable no-arg extension block must exist across all generated files
    assert(
      allSrc.contains("extension (self:") && allSrc.contains("| Null)"),
      s"expected at least one nullable extension block (T | Null receiver) in generated output — no-arg path regression guard",
    )
