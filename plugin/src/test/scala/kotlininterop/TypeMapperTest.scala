package kotlininterop

import scala.meta.*

class TypeMapperTest extends munit.FunSuite:

  test("maps basic Kotlin types to Scala") {
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/String")), "String")
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/Int")), "Int")
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/Boolean")), "Boolean")
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/Any")), "Any")
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/Unit")), "scala.Unit")
  }

  test("maps nullable reference types") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/String", isNullable = true)),
      "String | Null",
    )
  }

  test("maps nullable primitives to boxed Java types") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Int", isNullable = true)),
      "java.lang.Integer | Null",
    )
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Boolean", isNullable = true)),
      "java.lang.Boolean | Null",
    )
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/Double", isNullable = true)),
      "java.lang.Double | Null",
    )
  }

  test("maps generic types with arguments") {
    val listOfString = KotlinType(
      "kotlin/collections/List",
      List(KotlinTypeArg(Some(KotlinType("kotlin/String")))),
    )
    assertEquals(TypeMapper.toScala(listOfString), "java.util.List[String]")
  }

  test("maps plain function type () -> R") {
    val fn = KotlinType(
      "kotlin/Function0",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/String"))), // return type
      ),
    )
    assertEquals(TypeMapper.toScala(fn), "() => String")
  }

  test("maps function type (A) -> R") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/Int"))), // param
        KotlinTypeArg(Some(KotlinType("kotlin/String"))), // return
      ),
    )
    assertEquals(TypeMapper.toScala(fn), "Int => String")
  }

  test("maps function type (A, B) -> R") {
    val fn = KotlinType(
      "kotlin/Function2",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/Int"))),
        KotlinTypeArg(Some(KotlinType("kotlin/String"))),
        KotlinTypeArg(Some(KotlinType("kotlin/Boolean"))),
      ),
    )
    assertEquals(TypeMapper.toScala(fn), "(Int, String) => Boolean")
  }

  test("maps extension function type T.() -> R to T ?=> R") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/text/StringBuilder"))), // receiver
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))), // return
      ),
      isExtensionFunctionType = true,
    )
    assertEquals(TypeMapper.toScala(fn), "kotlin.text.StringBuilder ?=> scala.Unit")
  }

  // ── Lambda / function type edge cases ────────────────────────

  test("maps extension function type T.(A) -> R with extra params") {
    // T.(A) -> R has 3 type args: [T, A, R] with isExtensionFunctionType
    val fn = KotlinType(
      "kotlin/Function2",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/text/StringBuilder"))), // receiver T
        KotlinTypeArg(Some(KotlinType("kotlin/String"))), // param A
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))), // return R
      ),
      isExtensionFunctionType = true,
    )
    val result = TypeMapper.toScala(fn)
    // With receiver + extra params, falls back to tuple function
    assert(result.contains("StringBuilder"), s"Should contain StringBuilder, got: $result")
    assert(result.contains("String"), s"Should contain String, got: $result")
    assert(result.contains("Unit"), s"Should contain Unit, got: $result")
    assert(result.contains("=>"), s"Should contain =>, got: $result")
  }

  test("maps nullable function type") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/Int"))),
        KotlinTypeArg(Some(KotlinType("kotlin/String"))),
      ),
      isNullable = true,
    )
    val result = TypeMapper.toScala(fn)
    assert(result.contains("Null"), s"Should be nullable, got: $result")
    assert(result.contains("=>"), s"Should contain =>, got: $result")
  }

  test("maps function type with nullable param") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/String", isNullable = true))),
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))),
      ),
    )
    val result = TypeMapper.toScala(fn)
    assert(result.contains("String | Null"), s"Param should be nullable, got: $result")
  }

  test("maps function type with nullable return") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/String"))),
        KotlinTypeArg(Some(KotlinType("kotlin/Int", isNullable = true))),
      ),
    )
    val result = TypeMapper.toScala(fn)
    assert(result.contains("java.lang.Integer | Null"), s"Return should be boxed nullable, got: $result")
  }

  // ── Type tree structure tests ──────────────────────────────

  test("toScalaType returns proper Type tree for simple types") {
    val t = TypeMapper.toScalaType(KotlinType("kotlin/String"))
    assert(t.isInstanceOf[scala.meta.Type.Name], s"Should be Type.Name, got: ${t.getClass}")
  }

  test("toScalaType returns union type for nullable") {
    val t = TypeMapper.toScalaType(KotlinType("kotlin/String", isNullable = true))
    assert(t.syntax.contains("Null"), s"Should contain Null, got: ${t.syntax}")
  }

  test("toScalaType returns Type.Function for lambdas") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/Int"))),
        KotlinTypeArg(Some(KotlinType("kotlin/String"))),
      ),
    )
    val t = TypeMapper.toScalaType(fn)
    assert(t.isInstanceOf[scala.meta.Type.Function], s"Should be Type.Function, got: ${t.getClass}")
  }

  test("toScalaType returns Type.ContextFunction for receiver lambdas") {
    val fn = KotlinType(
      "kotlin/Function1",
      List(
        KotlinTypeArg(Some(KotlinType("kotlin/text/StringBuilder"))),
        KotlinTypeArg(Some(KotlinType("kotlin/Unit"))),
      ),
      isExtensionFunctionType = true,
    )
    val t = TypeMapper.toScalaType(fn)
    assert(t.isInstanceOf[scala.meta.Type.ContextFunction], s"Should be Type.ContextFunction, got: ${t.getClass}")
  }

  test("toScalaType returns Type.Apply for generics") {
    val t = TypeMapper.toScalaType(
      KotlinType(
        "kotlin/collections/List",
        List(KotlinTypeArg(Some(KotlinType("kotlin/String")))),
      ),
    )
    assert(t.isInstanceOf[scala.meta.Type.Apply], s"Should be Type.Apply, got: ${t.getClass}")
  }

  // ── toScalaTypeBoxed: generic position boxing ─────────────

  test("toScalaTypeBoxed boxes primitive type args in List position") {
    // TYPE-03: List[Int] in JVM must be List[java.lang.Integer]
    val listOfInt = KotlinType(
      "kotlin/collections/List",
      List(KotlinTypeArg(Some(KotlinType("kotlin/Int")))),
    )
    val result = TypeMapper.toScalaBoxed(listOfInt)
    assert(result.contains("java.lang.Integer"), s"Should box Int to java.lang.Integer, got: $result")
    assert(!result.contains("[Int]"), s"Should not contain unboxed Int in type arg, got: $result")
  }

  test("toScalaTypeBoxed does NOT box the receiver itself for primitive array types") {
    // toScalaTypeBoxed should only box type *arguments*, not top-level primitive types.
    // kotlin/IntArray (no type args) should map to Array[Int], not Array[java.lang.Integer].
    val intArray = KotlinType("kotlin/IntArray")
    val result = TypeMapper.toScalaBoxed(intArray)
    assertEquals(result, "Array[Int]")
  }

  test("toScalaTypeBoxed boxes Long in nested generic position") {
    val listOfLong = KotlinType(
      "kotlin/collections/List",
      List(KotlinTypeArg(Some(KotlinType("kotlin/Long")))),
    )
    val result = TypeMapper.toScalaBoxed(listOfLong)
    assert(result.contains("java.lang.Long"), s"Should box Long to java.lang.Long, got: $result")
  }

  // ── Legacy string helper ───────────────────────────────────

  test("maps JVM class names") {
    assertEquals(TypeMapper.jvmToScalaClass("kotlin/text/StringsKt"), "_root_.kotlin.text.StringsKt")
  }

  // ── toScalaNullable: nullable receiver rendering (NULL-01) ──

  test("toScalaNullable renders String as String | Null") {
    assertEquals(
      TypeMapper.toScalaNullable(KotlinType("kotlin/String")),
      "String | Null",
    )
  }

  test("toScalaNullable renders Int as java.lang.Integer | Null (boxed)") {
    assertEquals(
      TypeMapper.toScalaNullable(KotlinType("kotlin/Int")),
      "java.lang.Integer | Null",
    )
  }

  test("toScalaNullable renders Long as java.lang.Long | Null (boxed)") {
    assertEquals(
      TypeMapper.toScalaNullable(KotlinType("kotlin/Long")),
      "java.lang.Long | Null",
    )
  }

  test("toScalaNullable renders custom type as fqn | Null") {
    assertEquals(
      TypeMapper.toScalaNullable(KotlinType("kotlin/text/StringBuilder")),
      "kotlin.text.StringBuilder | Null",
    )
  }

  test("toScalaNullable renders nullable KotlinType the same as non-nullable (isNullable flag ignored)") {
    // toScalaNullable always renders T | Null regardless of the isNullable flag
    assertEquals(
      TypeMapper.toScalaNullable(KotlinType("kotlin/String", isNullable = true)),
      "String | Null",
    )
  }

  // ── Inline class registry ─────────────────────────────────

  test("resolves inline class type after registration") {
    TypeMapper.registerInlineClasses(
      List(
        InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long")),
      ),
    )
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/time/Duration")),
      "kotlin.time.Duration",
    )
  }

  // ── ListIterator / MutableListIterator mappings (NEL-01) ──

  test("maps kotlin/collections/ListIterator to java.util.ListIterator") {
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/collections/ListIterator")), "java.util.ListIterator")
  }

  test("maps kotlin/collections/MutableListIterator to java.util.ListIterator (alias, same as MutableList->List)") {
    assertEquals(TypeMapper.toScala(KotlinType("kotlin/collections/MutableListIterator")), "java.util.ListIterator")
  }

  test("maps parameterized ListIterator<Int> to java.util.ListIterator[Int]") {
    val listIterOfInt = KotlinType(
      "kotlin/collections/ListIterator",
      List(KotlinTypeArg(Some(KotlinType("kotlin/Int")))),
    )
    assertEquals(TypeMapper.toScala(listIterOfInt), "java.util.ListIterator[Int]")
  }

  test("maps nullable ListIterator to java.util.ListIterator | Null") {
    assertEquals(
      TypeMapper.toScala(KotlinType("kotlin/collections/ListIterator", isNullable = true)),
      "java.util.ListIterator | Null",
    )
  }
