import kotlin.interop.all.*

class KotlinAutoImportTest extends munit.FunSuite:

  test("auto-import provides scope functions") {
    val result = "hello".let(_.length)
    assertEquals(result, 5)
  }

  test("auto-import provides string extensions") {
    val result = "  hello  ".trimIndent()
    assert(result.nonEmpty)
  }

  test("auto-import provides collection extensions") {
    val list = java.util.List.of(1, 2, 3)
    assertEquals(list.count(), 3)
  }
