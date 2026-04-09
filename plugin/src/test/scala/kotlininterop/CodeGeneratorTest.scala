package kotlininterop

class CodeGeneratorTest extends munit.FunSuite:

  test("generates extension method for simple function") {
    val ext = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None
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
      facadeClass = None
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.head
    assert(content.contains("padStart"), s"Should contain padStart")
    assert(content.contains("length: Int"), s"Should contain length: Int, got:\n$content")
    assert(content.contains("padChar: Char"), s"Should contain padChar: Char")
  }

  test("escapes Scala keywords in method names") {
    val ext = KotlinExtensionFunction(
      name = "match",  // using 'match' instead of 'type' - easier to test backtick escaping
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__StringsKt",
      facadeClass = None
    )
    val code = CodeGenerator.generateFiles(List(ext))
    val content = code.values.head
    assert(content.contains("`match`"), s"Should escape keyword, got:\n$content")
  }

  test("groups by receiver type") {
    val exts = List(
      KotlinExtensionFunction("foo", KotlinType("kotlin/String"), KotlinType("kotlin/Unit"),
        Nil, "kotlin/text/FooKt", None),
      KotlinExtensionFunction("bar", KotlinType("kotlin/String"), KotlinType("kotlin/Unit"),
        Nil, "kotlin/text/BarKt", None),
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
        KotlinTypeArg(Some(KotlinType("kotlin/Unit")))
      ),
      isExtensionFunctionType = true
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
        KotlinTypeArg(Some(KotlinType("kotlin/Unit")))
      ),
      isExtensionFunctionType = true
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
      facadeClass = None
    )
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.isEmpty, s"Lambda/inner class containingClass should produce no output, got: $code")
  }

  test("deprecated overload is skipped when non-deprecated alternative exists") {
    val deprecated = KotlinExtensionFunction(
      name = "maxOrNull",
      receiverType = KotlinType("kotlin/collections/Iterable",
        List(KotlinTypeArg(Some(KotlinType("__TP__T"))))),
      returnType = KotlinType("__TP__T", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/collections/CollectionsKt",
      facadeClass = None,
      typeParameters = List(KotlinTypeParam(0, "T", upperBounds = List(KotlinType("kotlin/Comparable",
        List(KotlinTypeArg(Some(KotlinType("__TP__T")))))))),
      isDeprecated = true
    )
    val nonDeprecated = KotlinExtensionFunction(
      name = "maxOrNull",
      receiverType = KotlinType("kotlin/collections/Iterable",
        List(KotlinTypeArg(Some(KotlinType("__TP__T"))))),
      returnType = KotlinType("__TP__T", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/collections/CollectionsKt",
      facadeClass = None,
      typeParameters = List(KotlinTypeParam(0, "T", upperBounds = List(KotlinType("kotlin/Comparable",
        List(KotlinTypeArg(Some(KotlinType("__TP__T")))))))),
      isDeprecated = false
    )
    val code = CodeGenerator.generateFiles(List(deprecated, nonDeprecated))
    // Should generate output (non-deprecated version passes through)
    assert(code.nonEmpty, "Should generate output for non-deprecated overload")
    // The deprecated overload should be tracked
    val skipped = CodeGenerator.lastSkippedMethods
    val deprecatedSkips = skipped.filter(_._2.isInstanceOf[SkipReason.DeprecatedOverload])
    assert(deprecatedSkips.nonEmpty,
      s"Should have tracked DeprecatedOverload skip reason, got: ${skipped.map(_._2)}")
  }

  test("deprecated method with no alternative is NOT skipped") {
    val deprecated = KotlinExtensionFunction(
      name = "toIntOrNull",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/Int", isNullable = true),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isDeprecated = true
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
      facadeClass = None
    )
    val valid = KotlinExtensionFunction(
      name = "bar",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None
    )
    CodeGenerator.generateFiles(List(innerClass, valid))
    val skipped = CodeGenerator.lastSkippedMethods
    val lambdaSkips = skipped.filter(_._2.isInstanceOf[SkipReason.LambdaInnerClass])
    assert(lambdaSkips.nonEmpty, s"Should track LambdaInnerClass skip reason, got: ${skipped.map(_._2)}")
  }
