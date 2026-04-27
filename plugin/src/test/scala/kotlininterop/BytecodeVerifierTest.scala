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

    val verifyResult = BytecodeVerifier.verify(List(existing, nonExisting), methods)
    assertEquals(verifyResult.verified.size, 1)
    assertEquals(verifyResult.verified.head.name, "trimIndent")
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

    val verifyResult = BytecodeVerifier.verify(List(ext), statics)
    assertEquals(
      verifyResult.verified.size,
      1,
      "Duration extension should pass verification after inline class registration",
    )
    assertEquals(verifyResult.verified.head.name, "toIsoString")
  }

  // ── DET-02: PrimitiveArrayAmbiguity / OverloadConflict emission from verify ──

  // Build a KotlinExtensionFunction for testing verify ambiguity
  private def bvExtFn(name: String, receiver: String, paramType: String, cls: String): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = name,
      receiverType = KotlinType(receiver),
      returnType = KotlinType("kotlin/Unit"),
      parameters = List(KotlinParam("x", KotlinType(paramType))),
      containingClass = cls,
      facadeClass = None,
    )

  // Two static methods that trigger ambiguity: one exact + one with Object supertypes
  private def twoAmbiguousStatics(
    methodName: String,
    cls: String,
    receiverJvm: String,
    paramJvm: String,
  ): Set[BytecodeVerifier.StaticMethod] = Set(
    BytecodeVerifier.StaticMethod(cls, methodName, 2, List(receiverJvm, paramJvm), "V"),
    BytecodeVerifier.StaticMethod(cls, methodName, 2, List("java/lang/Object", "java/lang/Object"), "V"),
  )

  test("DET-02: verify emits PrimitiveArrayAmbiguity for IntArray receiver ambiguity") {
    val cls = "test/DET02PrimKt"
    val ext = bvExtFn("sortInts", "kotlin/IntArray", "kotlin/Int", cls)
    val statics = twoAmbiguousStatics("sortInts", cls, "[I", "I")
    val result = BytecodeVerifier.verify(List(ext), statics)
    assertEquals(result.verified.size, 0, s"Ambiguous IntArray function should be filtered out, got: ${result.verified}")
    val skips = result.ambiguousSkips
    assertEquals(skips.size, 1, s"Expected 1 ambiguous skip, got: $skips")
    assert(
      skips.head._2.isInstanceOf[SkipReason.PrimitiveArrayAmbiguity],
      s"Expected PrimitiveArrayAmbiguity for kotlin/IntArray receiver, got: ${skips.head._2}",
    )
    assertEquals(
      skips.head._2.asInstanceOf[SkipReason.PrimitiveArrayAmbiguity].methodName,
      "sortInts",
    )
  }

  test("DET-02: verify emits OverloadConflict for non-primitive-array receiver ambiguity") {
    val cls = "test/DET02StringKt"
    val ext = bvExtFn("joinTo", "kotlin/String", "kotlin/Int", cls)
    val statics = twoAmbiguousStatics("joinTo", cls, "java/lang/String", "I")
    val result = BytecodeVerifier.verify(List(ext), statics)
    assertEquals(result.verified.size, 0, s"Ambiguous String function should be filtered out, got: ${result.verified}")
    val skips = result.ambiguousSkips
    assertEquals(skips.size, 1, s"Expected 1 ambiguous skip, got: $skips")
    assert(
      skips.head._2.isInstanceOf[SkipReason.OverloadConflict],
      s"Expected OverloadConflict for kotlin/String receiver (not primitive array), got: ${skips.head._2}",
    )
  }

  test("DET-02: verify emits nothing when exactly one match and no ambiguity") {
    val cls = "test/DET02NoAmbKt"
    val ext = bvExtFn("uniqueMethod", "kotlin/String", "kotlin/Int", cls)
    val statics = Set(
      BytecodeVerifier.StaticMethod(cls, "uniqueMethod", 2, List("java/lang/String", "I"), "V"),
    )
    val result = BytecodeVerifier.verify(List(ext), statics)
    assertEquals(result.verified.size, 1, s"Non-ambiguous function should pass through, got: ${result.verified}")
    val skips = result.ambiguousSkips
    assertEquals(skips.size, 0, s"Expected no ambiguous skips when no ambiguity, got: $skips")
  }

  test("DET-02: ambiguousSkips accumulates correctly across multiple ambiguous functions") {
    val cls = "test/DET02MultiKt"
    val ext1 = bvExtFn("methodAlpha", "kotlin/String", "kotlin/Int", cls)
    val ext2 = bvExtFn("methodBeta", "kotlin/String", "kotlin/Int", cls)
    val statics = Set(
      BytecodeVerifier.StaticMethod(cls, "methodAlpha", 2, List("java/lang/String", "I"), "V"),
      BytecodeVerifier.StaticMethod(cls, "methodAlpha", 2, List("java/lang/Object", "java/lang/Object"), "V"),
      BytecodeVerifier.StaticMethod(cls, "methodBeta", 2, List("java/lang/String", "I"), "V"),
      BytecodeVerifier.StaticMethod(cls, "methodBeta", 2, List("java/lang/Object", "java/lang/Object"), "V"),
    )
    val result = BytecodeVerifier.verify(List(ext1, ext2), statics)
    assertEquals(result.verified.size, 0, s"Both ambiguous functions should be filtered out, got: ${result.verified}")
    val skips = result.ambiguousSkips
    assertEquals(
      skips.size,
      2,
      s"Expected 2 accumulated ambiguous skips (one per function), got: $skips",
    )
  }
