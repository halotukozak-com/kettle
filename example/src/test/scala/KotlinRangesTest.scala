import kotlin.ranges._ktInterop.*

class KotlinRangesTest extends munit.FunSuite:

  test("Long.downTo Long creates descending LongProgression") {
    val prog = 10L.downTo(1L)
    assertEquals(prog.getFirst, 10L)
    assertEquals(prog.getLast, 1L)
    assertEquals(prog.getStep, -1L)
  }

  test("Long.until Long creates exclusive range") {
    val range = 0L.until(10L)
    assertEquals(range.getFirst, 0L)
    assertEquals(range.getLast, 9L)
  }

  test("Char.downTo creates descending CharProgression") {
    val prog = 'z'.downTo('a')
    assertEquals(prog.getFirst, 'z')
    assertEquals(prog.getLast, 'a')
  }

  test("Char.until creates exclusive char range") {
    val range = 'a'.until('f')
    assertEquals(range.getFirst, 'a')
    assertEquals(range.getLast, 'e')
  }

  test("Long.downTo Byte") {
    val prog = 10L.downTo(1.toByte)
    assertEquals(prog.getFirst, 10L)
    assertEquals(prog.getLast, 1L)
  }

  test("Long.until Byte") {
    val range = 0L.until(10.toByte)
    assertEquals(range.getFirst, 0L)
    assertEquals(range.getLast, 9L)
  }

  test("Long.downTo Short") {
    val prog = 10L.downTo(1.toShort)
    assertEquals(prog.getFirst, 10L)
    assertEquals(prog.getLast, 1L)
  }

  test("Long.until Short") {
    val range = 0L.until(5.toShort)
    assertEquals(range.getFirst, 0L)
    assertEquals(range.getLast, 4L)
  }
