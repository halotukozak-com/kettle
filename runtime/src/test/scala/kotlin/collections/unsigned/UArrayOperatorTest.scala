package kotlin.collections.unsigned

import munit.FunSuite
import java.lang.reflect.InvocationTargetException

/**
 * Phase 29 OPUARR-01..05: behavior contract for UArray operator extensions Plan 01 emits.
 * Exercises the SAME JVM statics the generated extensions dispatch to via reflection.
 * RESEARCH.md javap-verified signatures (kotlin-stdlib 2.1.20).
 *
 * JVM static signatures:
 *   kotlin.UByteArray  get-w2LRezQ(byte[], int): byte
 *   kotlin.UByteArray  set-VurrAj0(byte[], int, byte): void
 *   kotlin.UIntArray   get-pVg5ArA(int[], int): int
 *   kotlin.UIntArray   set-VXSXFK8(int[], int, int): void
 *   kotlin.ULongArray  get-s-VKNKU(long[], int): long
 *   kotlin.ULongArray  set-k8EXiF4(long[], int, long): void
 *   kotlin.UShortArray get-Mh2AYeg(short[], int): short
 *   kotlin.UShortArray set-01HTLdE(short[], int, short): void
 */
class UArrayOperatorTest extends FunSuite:

  // Helper: invoke a static mangled method by getDeclaredMethods.find lookup, mirroring
  // the v2.1 reflection pattern the generated extensions use.
  // The paramCount allows disambiguation when multiple overloads share a mangled name.
  private def invokeStatic(className: String, jvmName: String, args: AnyRef*): AnyRef =
    val cls = Class.forName(className)
    val m = cls.getDeclaredMethods
      .find(meth => meth.getName == jvmName && meth.getParameterCount == args.size)
      .get
    m.setAccessible(true)
    try m.invoke(null, args*)
    catch case e: InvocationTargetException => throw e.getCause

  // ── UByteArray tests ──────────────────────────────────────────────────────

  test("OPUARR-01a: kotlin.UByteArray get-w2LRezQ returns indexed byte"):
    val storage = Array[Byte](0x10, 0x20, 0x30)
    val result = invokeStatic("kotlin.UByteArray", "get-w2LRezQ", storage, java.lang.Integer.valueOf(1))
    assertEquals(result.asInstanceOf[java.lang.Byte].byteValue(), 0x20.toByte)

  test("OPUARR-01b: kotlin.UByteArray set-VurrAj0 writes byte to indexed position"):
    val storage = Array[Byte](0, 0, 0)
    invokeStatic(
      "kotlin.UByteArray",
      "set-VurrAj0",
      storage,
      java.lang.Integer.valueOf(1),
      java.lang.Byte.valueOf(0x55.toByte),
    )
    assertEquals(storage(1), 0x55.toByte)

  test("OPUARR-01c: kotlin.UByteArray get-w2LRezQ propagates ArrayIndexOutOfBoundsException"):
    val storage = Array[Byte](1, 2, 3)
    intercept[ArrayIndexOutOfBoundsException]:
      invokeStatic("kotlin.UByteArray", "get-w2LRezQ", storage, java.lang.Integer.valueOf(5))

  test("OPUARR-01d: kotlin.UByteArray unsigned range — 0xFF bit pattern preserved (signed byte = -1)"):
    val storage = Array[Byte](0)
    invokeStatic(
      "kotlin.UByteArray",
      "set-VurrAj0",
      storage,
      java.lang.Integer.valueOf(0),
      java.lang.Byte.valueOf(0xff.toByte),
    )
    val result = invokeStatic("kotlin.UByteArray", "get-w2LRezQ", storage, java.lang.Integer.valueOf(0))
    // UByte 255 stored as signed byte -1 — bit pattern preserved end-to-end
    assertEquals(result.asInstanceOf[java.lang.Byte].byteValue(), 0xff.toByte)

  test("OPUARR-01e: kotlin.UByteArray set-VurrAj0 overwrites existing value"):
    val storage = Array[Byte](0x10, 0x20, 0x30)
    invokeStatic(
      "kotlin.UByteArray",
      "set-VurrAj0",
      storage,
      java.lang.Integer.valueOf(0),
      java.lang.Byte.valueOf(0x77.toByte),
    )
    assertEquals(storage(0), 0x77.toByte)
    // Other elements unchanged
    assertEquals(storage(1), 0x20.toByte)
    assertEquals(storage(2), 0x30.toByte)

  test("OPUARR-01f: kotlin.UByteArray get-w2LRezQ out-of-bounds negative index"):
    val storage = Array[Byte](1, 2)
    intercept[ArrayIndexOutOfBoundsException]:
      invokeStatic("kotlin.UByteArray", "get-w2LRezQ", storage, java.lang.Integer.valueOf(-1))

  // ── UIntArray tests ───────────────────────────────────────────────────────

  test("OPUARR-03a: kotlin.UIntArray get-pVg5ArA returns indexed int"):
    val storage = Array[Int](100, 200, 300)
    val result = invokeStatic("kotlin.UIntArray", "get-pVg5ArA", storage, java.lang.Integer.valueOf(2))
    assertEquals(result.asInstanceOf[java.lang.Integer].intValue(), 300)

  test("OPUARR-03b: kotlin.UIntArray set-VXSXFK8 writes int to indexed position"):
    val storage = Array[Int](0, 0, 0)
    invokeStatic(
      "kotlin.UIntArray",
      "set-VXSXFK8",
      storage,
      java.lang.Integer.valueOf(0),
      java.lang.Integer.valueOf(0xdeadbeef.toInt),
    )
    assertEquals(storage(0), 0xdeadbeef.toInt)

  test("OPUARR-03c: kotlin.UIntArray get-pVg5ArA out-of-bounds negative index propagates exception"):
    val storage = Array[Int](1, 2, 3)
    intercept[ArrayIndexOutOfBoundsException]:
      invokeStatic("kotlin.UIntArray", "get-pVg5ArA", storage, java.lang.Integer.valueOf(-1))

  // ── ULongArray tests ──────────────────────────────────────────────────────

  test("OPUARR-04a: kotlin.ULongArray get-s-VKNKU returns indexed long"):
    val storage = Array[Long](1L, 2L, 3L)
    val result = invokeStatic("kotlin.ULongArray", "get-s-VKNKU", storage, java.lang.Integer.valueOf(1))
    assertEquals(result.asInstanceOf[java.lang.Long].longValue(), 2L)

  test("OPUARR-04b: kotlin.ULongArray set-k8EXiF4 writes Long.MaxValue to indexed position"):
    val storage = Array[Long](0L, 0L)
    invokeStatic(
      "kotlin.ULongArray",
      "set-k8EXiF4",
      storage,
      java.lang.Integer.valueOf(1),
      java.lang.Long.valueOf(Long.MaxValue),
    )
    assertEquals(storage(1), Long.MaxValue)

  test("OPUARR-04c: kotlin.ULongArray signed-long bit pattern preserved — all bits set (-1L = ULong max)"):
    val storage = Array[Long](0L)
    invokeStatic("kotlin.ULongArray", "set-k8EXiF4", storage, java.lang.Integer.valueOf(0), java.lang.Long.valueOf(-1L))
    val result = invokeStatic("kotlin.ULongArray", "get-s-VKNKU", storage, java.lang.Integer.valueOf(0))
    // ULong.MAX_VALUE stored as -1L (all-bits-set) — signed bit pattern preserved
    assertEquals(result.asInstanceOf[java.lang.Long].longValue(), -1L)

  // ── UShortArray tests ─────────────────────────────────────────────────────

  test("OPUARR-05a: kotlin.UShortArray get-Mh2AYeg returns indexed short"):
    val storage = Array[Short](10.toShort, 20.toShort)
    val result = invokeStatic("kotlin.UShortArray", "get-Mh2AYeg", storage, java.lang.Integer.valueOf(0))
    assertEquals(result.asInstanceOf[java.lang.Short].shortValue(), 10.toShort)

  test("OPUARR-05b: kotlin.UShortArray set-01HTLdE writes short to indexed position"):
    val storage = Array[Short](0.toShort, 0.toShort)
    invokeStatic(
      "kotlin.UShortArray",
      "set-01HTLdE",
      storage,
      java.lang.Integer.valueOf(1),
      java.lang.Short.valueOf(30000.toShort),
    )
    assertEquals(storage(1), 30000.toShort)

  test("OPUARR-05c: kotlin.UShortArray unsigned range — 0xFFFF bit pattern preserved (signed short = -1)"):
    val storage = Array[Short](0.toShort)
    invokeStatic(
      "kotlin.UShortArray",
      "set-01HTLdE",
      storage,
      java.lang.Integer.valueOf(0),
      java.lang.Short.valueOf(0xffff.toShort),
    )
    val result = invokeStatic("kotlin.UShortArray", "get-Mh2AYeg", storage, java.lang.Integer.valueOf(0))
    // UShort 65535 stored as signed short -1 — bit pattern preserved end-to-end
    assertEquals(result.asInstanceOf[java.lang.Short].shortValue(), 0xffff.toShort)

  // ── Cross-cutting static-existence guard ──────────────────────────────────

  test("OPUARR-cross: all 8 UArray operator statics resolve via reflection"):
    val expected = List(
      ("kotlin.UByteArray", "get-w2LRezQ"),
      ("kotlin.UByteArray", "set-VurrAj0"),
      ("kotlin.UIntArray", "get-pVg5ArA"),
      ("kotlin.UIntArray", "set-VXSXFK8"),
      ("kotlin.ULongArray", "get-s-VKNKU"),
      ("kotlin.ULongArray", "set-k8EXiF4"),
      ("kotlin.UShortArray", "get-Mh2AYeg"),
      ("kotlin.UShortArray", "set-01HTLdE"),
    )
    expected.foreach: (cn, mn) =>
      val found = Class.forName(cn).getDeclaredMethods.exists(m => m.getName == mn)
      assert(found, s"expected $cn to declare static method $mn (kotlin-stdlib JVM rename detected?)")

  // ── Additional edge cases ─────────────────────────────────────────────────

  test("OPUARR-edge-01: UByteArray apply+update roundtrip on all three positions"):
    val storage = Array[Byte](0, 0, 0)
    for i <- 0 until 3 do
      val v = (i * 10 + 5).toByte
      invokeStatic("kotlin.UByteArray", "set-VurrAj0", storage, java.lang.Integer.valueOf(i), java.lang.Byte.valueOf(v))
    for i <- 0 until 3 do
      val expected = (i * 10 + 5).toByte
      val result = invokeStatic("kotlin.UByteArray", "get-w2LRezQ", storage, java.lang.Integer.valueOf(i))
      assertEquals(result.asInstanceOf[java.lang.Byte].byteValue(), expected, s"mismatch at index $i")

  test("OPUARR-edge-02: UIntArray first-element roundtrip"):
    val storage = Array[Int](0, 99, 200)
    val result = invokeStatic("kotlin.UIntArray", "get-pVg5ArA", storage, java.lang.Integer.valueOf(0))
    assertEquals(result.asInstanceOf[java.lang.Integer].intValue(), 0)
    invokeStatic("kotlin.UIntArray", "set-VXSXFK8", storage, java.lang.Integer.valueOf(0), java.lang.Integer.valueOf(42))
    val updated = invokeStatic("kotlin.UIntArray", "get-pVg5ArA", storage, java.lang.Integer.valueOf(0))
    assertEquals(updated.asInstanceOf[java.lang.Integer].intValue(), 42)

  test("OPUARR-edge-03: ULongArray zero-value roundtrip (0 is valid ULong min)"):
    val storage = Array[Long](Long.MinValue)
    invokeStatic("kotlin.ULongArray", "set-k8EXiF4", storage, java.lang.Integer.valueOf(0), java.lang.Long.valueOf(0L))
    val result = invokeStatic("kotlin.ULongArray", "get-s-VKNKU", storage, java.lang.Integer.valueOf(0))
    assertEquals(result.asInstanceOf[java.lang.Long].longValue(), 0L)
