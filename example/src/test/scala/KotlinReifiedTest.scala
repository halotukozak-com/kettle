import kotlin.collections._ktInterop.*
import kotlin._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinReifiedTest extends munit.FunSuite:

  private def mixedList(items: Any*): java.lang.Iterable[Any] =
    val list = java.util.ArrayList[Any]()
    items.foreach(list.add)
    list

  test("filterIsInstance filters Strings from mixed list") {
    val strings = mixedList("hello", 1, "world", 2).filterIsInstance[String]
    assertEquals(strings.asScala.toList, List("hello", "world"))
  }

  test("filterIsInstance filters boxed Integers") {
    val ints = mixedList("a", 1: Integer, 2: Integer, "b", 3: Integer).filterIsInstance[Integer]
    assertEquals(ints.asScala.toList, List[Integer](1, 2, 3))
  }

  test("filterIsInstance returns empty when no matches") {
    val strings = mixedList(1, 2, 3).filterIsInstance[String]
    assert(strings.isEmpty)
  }

  test("filterIsInstance keeps all when all match") {
    val strings = mixedList("a", "b", "c").filterIsInstance[String]
    assertEquals(strings.asScala.toList, List("a", "b", "c"))
  }

  test("filterIsInstance on empty iterable") {
    val result = mixedList().filterIsInstance[String]
    assert(result.isEmpty)
  }

  test("filterIsInstance with Double") {
    val doubles = mixedList(1, 2L, 3.0: java.lang.Double, 4.0f).filterIsInstance[java.lang.Double]
    assertEquals(doubles.size(), 1)
  }

  test("filterIsInstance infers ClassTag at call site") {
    def getOnly[T: scala.reflect.ClassTag](items: java.lang.Iterable[Any]): java.util.List[T] =
      items.filterIsInstance[T]

    val result = getOnly[String](mixedList("x", 1, "y"))
    assertEquals(result.asScala.toList, List("x", "y"))
  }

  test("filterIsInstance works with custom class hierarchy") {
    trait Animal
    class Cat extends Animal
    class Dog extends Animal

    val animals = mixedList(Cat(), Dog(), Cat(), "not animal")
    assertEquals(animals.filterIsInstance[Cat].size(), 2)
    assertEquals(animals.filterIsInstance[Dog].size(), 1)
    assertEquals(animals.filterIsInstance[Animal].size(), 3)
  }

  test("filterIsInstance + scope function chain") {
    val result = mixedList("a", 1, "b", 2, "c")
      .filterIsInstance[String]
      .also(l => assert(l.size() == 3))
      .let(_.asScala.toList.mkString(","))
    assertEquals(result, "a,b,c")
  }
