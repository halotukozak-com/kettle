package kotlininterop

class BytecodeVerifierTest extends munit.FunSuite:

  val kotlinStdlibJar: String = TestUtils.kotlinStdlibJar

  test("collectStaticMethods finds methods in kotlin-stdlib") {
    val methods = BytecodeVerifier.collectStaticMethods(kotlinStdlibJar)
    assert(methods.nonEmpty, "Should find static methods")
    assert(methods.size > 1000, s"Expected >1000 methods, got ${methods.size}")
  }

  test("finds trimIndent static method") {
    val methods = BytecodeVerifier.collectStaticMethods(kotlinStdlibJar)
    val trimIndent = methods.filter(m => m.methodName == "trimIndent" && m.paramCount == 1)
    assert(trimIndent.nonEmpty, "Should find trimIndent(String)")
  }

  test("verify filters out non-existent methods") {
    val methods = BytecodeVerifier.collectStaticMethods(kotlinStdlibJar)

    val existing = KotlinExtensionFunction(
      name = "trimIndent",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = Some("kotlin/text/StringsKt")
    )

    val nonExisting = KotlinExtensionFunction(
      name = "fakeMethod",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None
    )

    val verified = BytecodeVerifier.verify(List(existing, nonExisting), methods)
    assertEquals(verified.size, 1)
    assertEquals(verified.head.name, "trimIndent")
  }
