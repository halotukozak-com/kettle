package kotlininterop

class TypeMapperCollectionRuleTest extends munit.FunSuite:

  // ── kotlin/collections/* positive cases ───────────────────────────────────

  test("kotlin/collections/List maps to java.util.List") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/List")),
      "java.util.List",
    )
  }

  test("kotlin/collections/MutableList maps to java.util.List (Mutable stripped)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableList")),
      "java.util.List",
    )
  }

  test("kotlin/collections/Set maps to java.util.Set") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Set")),
      "java.util.Set",
    )
  }

  test("kotlin/collections/MutableSet maps to java.util.Set (Mutable stripped)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableSet")),
      "java.util.Set",
    )
  }

  test("kotlin/collections/Map maps to java.util.Map") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Map")),
      "java.util.Map",
    )
  }

  test("kotlin/collections/MutableMap maps to java.util.Map (Mutable stripped)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableMap")),
      "java.util.Map",
    )
  }

  test("kotlin/collections/Iterable maps to java.lang.Iterable (Iterable exception)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Iterable")),
      "java.lang.Iterable",
    )
  }

  test("kotlin/collections/MutableIterable maps to java.lang.Iterable (Mutable stripped, Iterable exception)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableIterable")),
      "java.lang.Iterable",
    )
  }

  test("kotlin/collections/Collection maps to java.util.Collection") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Collection")),
      "java.util.Collection",
    )
  }

  test("kotlin/collections/MutableCollection maps to java.util.Collection (Mutable stripped)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableCollection")),
      "java.util.Collection",
    )
  }

  test("kotlin/collections/Iterator maps to java.util.Iterator") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Iterator")),
      "java.util.Iterator",
    )
  }

  test("kotlin/collections/ListIterator maps to java.util.ListIterator") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/ListIterator")),
      "java.util.ListIterator",
    )
  }

  test("kotlin/collections/MutableListIterator maps to java.util.ListIterator (Mutable stripped)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/MutableListIterator")),
      "java.util.ListIterator",
    )
  }

  test("kotlin/collections/Map.Entry maps to java.util.Map.Entry") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/Map.Entry")),
      "java.util.Map.Entry",
    )
  }

  // ── kotlin/collections/* parameterized ────────────────────────────────────

  test("kotlin/collections/List[String] maps to java.util.List[String]") {
    val listOfString = KotlinType(
      "kotlin/collections/List",
      List(KotlinTypeArg(Some(KotlinType("kotlin/String")))),
    )
    assertEquals(TypeMapper.toScala(listOfString), "java.util.List[String]")
  }

  test("kotlin/collections/MutableSet[Int] maps to java.util.Set[Int]") {
    val setOfInt = KotlinType(
      "kotlin/collections/MutableSet",
      List(KotlinTypeArg(Some(KotlinType("kotlin/Int")))),
    )
    assertEquals(TypeMapper.toScala(setOfInt), "java.util.Set[Int]")
  }

  // ── kotlin/{Throwable,Exception,Error} positive cases ─────────────────────

  test("kotlin/Throwable maps to java.lang.Throwable") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Throwable")),
      "java.lang.Throwable",
    )
  }

  test("kotlin/Exception maps to java.lang.Exception") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Exception")),
      "java.lang.Exception",
    )
  }

  test("kotlin/Error maps to java.lang.Error") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Error")),
      "java.lang.Error",
    )
  }

  // ── kotlin/RuntimeException stays hardcoded ────────────────────────────────

  test("kotlin/RuntimeException maps to java.lang.RuntimeException (hardcoded, not derived)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/RuntimeException")),
      "java.lang.RuntimeException",
    )
  }

  // ── nullable collection types ─────────────────────────────────────────────

  test("nullable kotlin/collections/List maps to java.util.List | Null") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/List", isNullable = true)),
      "java.util.List | Null",
    )
  }

  test("nullable kotlin/Throwable maps to java.lang.Throwable | Null") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Throwable", isNullable = true)),
      "java.lang.Throwable | Null",
    )
  }

  // ── negative cases: rule must NOT match ───────────────────────────────────

  test("kotlin/Int must NOT match the derive rule (primitives are hardcoded)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Int")),
      "Int",
    )
  }

  test("kotlin/String must NOT match the derive rule") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/String")),
      "String",
    )
  }

  test("kotlin/foo/Bar must NOT match the derive rule (unknown package)") {
    // Falls through to default: replace '/' with '.' → kotlin.foo.Bar
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/foo/Bar")),
      "kotlin.foo.Bar",
    )
  }

  test("arrow/core/Either must NOT match the derive rule (non-kotlin prefix)") {
    assertEquals(
      TypeMapper.toScala(KotlinType("arrow/core/Either")),
      "arrow.core.Either",
    )
  }

  test("kotlin/RuntimeException must NOT be derived (it stays in classNameMap)") {
    // Explicitly checking that RuntimeException is NOT derived by the rule
    // kotlin/RuntimeException → rule would not match (not in kotlin/collections/ and not Throwable/Exception/Error)
    // So must still map correctly via classNameMap
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/RuntimeException")),
      "java.lang.RuntimeException",
    )
  }
