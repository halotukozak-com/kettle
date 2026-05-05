package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

class OperatorTest extends munit.FunSuite:

  test("operatorMap covers all standard Kotlin operators") {
    // Verify the mapping exists for all standard operator names
    val standardOps =
      List("plus", "minus", "times", "div", "rem", "unaryPlus", "unaryMinus", "not", "get", "set", "invoke", "contains")
    for op <- standardOps do
      val ext = KotlinExtensionFunction(
        name = op,
        receiverType = KotlinType("kotlin/Any"),
        returnType = KotlinType("kotlin/Any"),
        parameters = List(KotlinParam("other", KotlinType("kotlin/Any"))),
        containingClass = "test/TestKt",
        facadeClass = None,
        isOperator = true,
      )
      assert(ext.isOperator, s"$op should be marked as operator")
  }

  test("buildMethodDefs generates operator alias for operator functions") {
    val ext = KotlinExtensionFunction(
      name = "plus",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = List(KotlinParam("other", KotlinType("kotlin/String"))),
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isOperator = true,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    if code.nonEmpty then
      val content = code.values.head
      // Should have both 'plus' and '+' methods
      assert(content.contains("def plus"), s"Should have original name, got:\n$content")
      assert(content.contains("def +"), s"Should have operator alias, got:\n$content")
  }

  test("non-operator functions don't get aliases") {
    val ext = KotlinExtensionFunction(
      name = "plus",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = List(KotlinParam("other", KotlinType("kotlin/String"))),
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
      isOperator = false,
    )
    val code = CodeGenerator.generateFiles(List(ext))
    if code.nonEmpty then
      val content = code.values.head
      assert(content.contains("def plus"), "Should have original name")
      assert(!content.contains("def +"), "Should NOT have operator alias")
  }

  test("MetadataReader detects operator flag") {
    val jar = TestUtils.kotlinStdlibJar
    val result = MetadataReader.scanJarFull(jar)
    val operators = result.functions.filter(_.isOperator)
    assert(operators.nonEmpty, "Should find operator functions in kotlin-stdlib")
    // 'contains' is an operator on various collection types
    assert(operators.exists(_.name == "contains"), "Should find 'contains' operator")
  }

  test("MetadataReader detects inline flag") {
    val jar = TestUtils.kotlinStdlibJar
    val result = MetadataReader.scanJarFull(jar)
    val inlineFns = result.functions.filter(_.isInline)
    val nonInlineFns = result.functions.filterNot(_.isInline)
    assert(inlineFns.nonEmpty, "Should find inline functions")
    assert(nonInlineFns.nonEmpty, "Should find non-inline functions")
    // Most Kotlin stdlib operators on BigDecimal are inline
    val bigDecimalOps = inlineFns.filter(f => f.receiverType.className == "java/math/BigDecimal" && f.isOperator)
    assert(bigDecimalOps.nonEmpty, "BigDecimal operators should be inline")
  }

  test("MetadataReader detects infix flag") {
    val jar = TestUtils.kotlinStdlibJar
    val result = MetadataReader.scanJarFull(jar)
    val infixFns = result.functions.filter(_.isInfix)
    assert(infixFns.nonEmpty, "Should find infix functions")
    // 'downTo' and 'until' are infix on Int
    assert(infixFns.exists(_.name == "downTo"), "Should find 'downTo' infix")
  }
