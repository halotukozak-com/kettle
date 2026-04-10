import kotlin._ktInterop.*  // let, also, run, apply, takeIf, takeUnless (auto-generated extensions)
import kotlin.`with`        // auto-generated top-level
import kotlin.interop.*     // repeat (runtime)

class KotlinScopeFunctionsTest extends munit.FunSuite:

  // ── let ─────────────────────────────────────────────────────

  test("let transforms value") {
    val result = "hello".let(_.length)
    assertEquals(result, 5)
  }

  test("let chains transformations") {
    val result = "  hello  "
      .let(_.trim)
      .let(_.toUpperCase)
      .let(_.length)
    assertEquals(result, 5)
  }

  test("let with complex block") {
    val result = 42.let { n =>
      val doubled = n * 2
      val asString = doubled.toString
      s"Result: $asString"
    }
    assertEquals(result, "Result: 84")
  }

  // ── also ────────────────────────────────────────────────────

  test("also returns original value") {
    val result = "hello".also(_ => ())
    assertEquals(result, "hello")
  }

  test("also executes side effect") {
    var sideEffect = ""
    val result = "hello".also(s => sideEffect = s.toUpperCase)
    assertEquals(result, "hello")
    assertEquals(sideEffect, "HELLO")
  }

  test("also chains with let") {
    var log = List.empty[String]
    val result = "hello"
      .also(s => log = log :+ s"got: $s")
      .let(_.length)
      .also(n => log = log :+ s"len: $n")
    assertEquals(result, 5)
    assertEquals(log, List("got: hello", "len: 5"))
  }

  // ── run (context function / receiver) ───────────────────────

  test("run executes block with receiver") {
    val result = "hello world".run {
      val self = summon[String]
      self.length
    }
    assertEquals(result, 11)
  }

  test("run with StringBuilder receiver") {
    val result = StringBuilder().run {
      val sb = summon[StringBuilder]
      sb.append("hello")
      sb.append(" ")
      sb.append("world")
      sb.toString
    }
    assertEquals(result, "hello world")
  }

  test("run returns block result") {
    val result = 42.run {
      val n = summon[Int]
      n * 2 + 1
    }
    assertEquals(result, 85)
  }

  // ── `apply` (context function / receiver, returns self) ──────

  test("`apply` returns self after block") {
    val builder = new java.lang.StringBuilder()
    val sb = builder.`apply` {
      val self = summon[java.lang.StringBuilder]
      self.append("hello")
      self.append(" world")
    }
    assertEquals(sb.toString, "hello world")
  }

  test("`apply` chains") {
    val list = new java.util.ArrayList[String]()
    val result = list.`apply` {
      val l = summon[java.util.ArrayList[String]]
      l.add("a")
      l.add("b")
      l.add("c")
    }
    assertEquals(result.size(), 3)
    assertEquals(result.get(0), "a")
  }

  // ── takeIf / takeUnless ─────────────────────────────────────

  test("takeIf returns value when predicate is true") {
    val result = 42.takeIf(_ > 0)
    assertEquals(result, 42)
  }

  test("takeIf returns null when predicate is false") {
    val result: Int | Null = -1.takeIf(_ > 0)
    assert(result == null)
  }

  test("takeUnless returns value when predicate is false") {
    val result = "hello".takeUnless(_.isEmpty)
    assertEquals(result, "hello")
  }

  test("takeUnless returns null when predicate is true") {
    val result: String | Null = "".takeUnless(_.isEmpty)
    assert(result == null)
  }

  test("takeIf chains with let") {
    val input = "42"
    val result: String | Null = input
      .takeIf(_.nonEmpty)
    assert(result != null)
    assertEquals(result, "42")
  }

  // ── `with` ───────────────────────────────────────────────────

  test("`with` provides receiver context") {
    val result = `with`(StringBuilder()) {
      val sb = summon[StringBuilder]
      sb.append("kotlin")
      sb.append(" from ")
      sb.append("scala")
      sb.toString
    }
    assertEquals(result, "kotlin from scala")
  }

  test("`with` with numeric receiver") {
    val result = `with`(42) {
      val n = summon[Int]
      n.toString + " is the answer"
    }
    assertEquals(result, "42 is the answer")
  }

  // ── repeat ──────────────────────────────────────────────────

  test("repeat executes action n times") {
    var count = 0
    repeat(5) { _ => count += 1 }
    assertEquals(count, 5)
  }

  test("repeat passes index to action") {
    val indices = scala.collection.mutable.ListBuffer[Int]()
    repeat(3) { i => indices += i }
    assertEquals(indices.toList, List(0, 1, 2))
  }

  test("repeat with 0 does nothing") {
    var called = false
    repeat(0) { _ => called = true }
    assert(!called)
  }

  // ── combined usage patterns ─────────────────────────────────

  test("Kotlin-style builder pattern with `apply`") {
    case class Config(var host: String = "", var port: Int = 0, var debug: Boolean = false)

    val cfg = Config()
    val config = cfg.`apply` {
      val c = summon[Config]
      c.host = "localhost"
      c.port = 8080
      c.debug = true
    }
    assertEquals(config.host, "localhost")
    assertEquals(config.port, 8080)
    assert(config.debug)
  }

  test("Kotlin-style pipeline with let + also") {
    var log = ""
    val result = "  Hello, World!  "
      .let(_.trim)
      .also(s => log = s"Trimmed: '$s'")
      .let(_.toLowerCase)
      .also(s => log += s" -> '$s'")
    assertEquals(result, "hello, world!")
    assertEquals(log, "Trimmed: 'Hello, World!' -> 'hello, world!'")
  }

  test("scope functions work with Kotlin string extensions") {
    import kotlin.text._ktInterop.*

    val result = "  |  Hello  |  World  "
      .let(_.trim)
      .let(_.substringAfter("|", ""))
      .let(_.trim)
      .let(_.substringBefore("|", ""))
      .let(_.trim)
    assertEquals(result, "Hello")
  }
