package kotlininterop

class InlineClassModelTest extends munit.FunSuite:

  test("InlineClassInfo constructs without error") {
    val info = InlineClassInfo(
      className = "kotlin/time/Duration",
      underlyingPropertyName = "rawValue",
      underlyingType = KotlinType("kotlin/Long"),
      typeParams = Nil,
    )
    assertEquals(info.className, "kotlin/time/Duration")
    assertEquals(info.underlyingPropertyName, "rawValue")
    assertEquals(info.underlyingType.className, "kotlin/Long")
    assertEquals(info.typeParams, Nil)
  }

  test("ScanResult(Nil, Nil) still compiles with default inlineClasses = Nil") {
    val result = ScanResult(Nil, Nil)
    assertEquals(result.inlineClasses, Nil)
  }

  test("ScanResult with explicit inlineClasses has correct size") {
    val info = InlineClassInfo("a", "b", KotlinType("kotlin/Long"), Nil)
    val result = ScanResult(Nil, Nil, Nil, List(info))
    assertEquals(result.inlineClasses.size, 1)
  }

  test("SkipReason.InlineClassMangledMethod constructs without error") {
    val reason: SkipReason.InlineClassMangledMethod =
      SkipReason.InlineClassMangledMethod("kotlin/time/Duration", "plus-LRDsOJo")
    assertEquals(reason.className, "kotlin/time/Duration")
    assertEquals(reason.methodName, "plus-LRDsOJo")
  }
