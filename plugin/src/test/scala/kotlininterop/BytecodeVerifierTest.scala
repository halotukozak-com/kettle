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
      facadeClass = Some("kotlin/text/StringsKt"),
    )

    val nonExisting = KotlinExtensionFunction(
      name = "fakeMethod",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt__IndentKt",
      facadeClass = None,
    )

    val verified = BytecodeVerifier.verify(List(existing, nonExisting), methods)
    assertEquals(verified.size, 1)
    assertEquals(verified.head.name, "trimIndent")
  }

  // ── Inline class registry ────────────────────────────────

  test("verify accepts Duration receiver after registerInlineClasses") {
    // Register Duration as inline class with underlying Long -> JVM "J"
    BytecodeVerifier.registerInlineClasses(
      List(
        InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long")),
      ),
    )

    val ext = KotlinExtensionFunction(
      name = "toIsoString",
      receiverType = KotlinType("kotlin/time/Duration"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/time/DurationKt",
      facadeClass = None,
    )

    // Static method: toIsoString(long) -> String (receiver is JVM long for inline class)
    val statics = Set(
      BytecodeVerifier.StaticMethod(
        className = "kotlin/time/DurationKt",
        methodName = "toIsoString",
        paramCount = 1,
        paramTypes = List("J"), // long = Duration's underlying JVM type
        returnType = "java/lang/String",
      ),
    )

    val verified = BytecodeVerifier.verify(List(ext), statics)
    assertEquals(verified.size, 1, "Duration extension should pass verification after inline class registration")
    assertEquals(verified.head.name, "toIsoString")
  }
