package arrow.core

import munit.FunSuite
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.ConcurrentHashMap

/** Phase 29 OPARROW-01..03: behavior contract for Arrow operator extensions Plan 02 emits.
  * Exercises the SAME JVM statics the generated extensions dispatch to via reflection.
  * RESEARCH.md javap-verified signatures (arrow-core-jvm 2.1.2).
  *
  * JVM static signatures:
  *   arrow.core.NonEmptyList                get-impl(List<? extends E>, int): E
  *   arrow.core.AtomicMemoizationCache      get-impl(AtomicReference<Map<K,V>>, K): V
  *   arrow.core.AtomicMemoizationCache      set-impl(AtomicReference<Map<K,V>>, K, V): V
  *   arrow.core.ConcurrentMapMemoizationCache  get-impl(ConcurrentMap<K,V>, K): V
  *   arrow.core.ConcurrentMapMemoizationCache  set-impl(ConcurrentMap<K,V>, K, V): V
  *
  * Memoization cache semantics (javap-verified):
  *   AtomicMemoizationCache.set-impl: CAS loop — stores key->value if absent, returns CURRENT value
  *     (i.e. the stored value on first insert, or the pre-existing value if key already present).
  *     This is "get-or-set" not "replace" — memoization is write-once.
  *   ConcurrentMapMemoizationCache.set-impl: calls ConcurrentMap.putIfAbsent, then:
  *     - if absent (putIfAbsent returns null): returns the new value
  *     - if present (putIfAbsent returns existing): returns the existing value
  *     Again, "get-or-set" semantics.
  *
  * NOTE: NEL receiver is List<? extends E> at the JVM level (opaque type erases to its underlying).
  * Cache receivers are AtomicReference<Map<K,V>> and ConcurrentMap<K,V> respectively.
  */
class ArrowOperatorTest extends FunSuite:

  // Helper: invoke a static mangled method by getDeclaredMethods.find lookup, mirroring
  // the v2.1 reflection pattern the generated extensions use.
  private def invokeStatic(className: String, jvmName: String, args: AnyRef*): AnyRef =
    val cls = Class.forName(className)
    val m = cls.getDeclaredMethods
      .find(meth => meth.getName == jvmName && meth.getParameterCount == args.size)
      .get
    m.setAccessible(true)
    try m.invoke(null, args*)
    catch
      case e: InvocationTargetException => throw e.getCause

  // Build a plain java.util.ArrayList to use as NEL's underlying JVM receiver.
  // NonEmptyList is an opaque type that erases to java.util.List at runtime.
  // The get-impl static takes List<? extends E> as its first argument — a plain ArrayList works.
  private def buildNelList(items: AnyRef*): java.util.ArrayList[AnyRef] =
    val list = new java.util.ArrayList[AnyRef]()
    items.foreach: it =>
      list.add(it)
    list

  // Build the AtomicMemoizationCache underlying receiver (AtomicReference<Map<K,V>>).
  // The opaque type erases to AtomicReference — this is what the generated extension passes.
  private def buildAtomicRef[K, V](): AtomicReference[java.util.Map[K, V]] =
    new AtomicReference[java.util.Map[K, V]](java.util.Collections.emptyMap[K, V]())

  // Build the ConcurrentMapMemoizationCache underlying receiver (ConcurrentMap<K,V>).
  private def buildConcurrentMap[K, V](): java.util.concurrent.ConcurrentMap[K, V] =
    new ConcurrentHashMap[K, V]()

  // ── NonEmptyList tests ────────────────────────────────────────────────────

  test("OPARROW-01a: NonEmptyList get-impl returns head element at index 0"):
    val list = buildNelList(
      java.lang.Integer.valueOf(1),
      java.lang.Integer.valueOf(2),
      java.lang.Integer.valueOf(3),
    )
    val result = invokeStatic("arrow.core.NonEmptyList", "get-impl", list, java.lang.Integer.valueOf(0))
    assertEquals(result, java.lang.Integer.valueOf(1))

  test("OPARROW-01b: NonEmptyList get-impl returns middle element at index 1"):
    val list = buildNelList(
      java.lang.Integer.valueOf(10),
      java.lang.Integer.valueOf(20),
      java.lang.Integer.valueOf(30),
    )
    val result = invokeStatic("arrow.core.NonEmptyList", "get-impl", list, java.lang.Integer.valueOf(1))
    assertEquals(result, java.lang.Integer.valueOf(20))

  test("OPARROW-01c: NonEmptyList get-impl propagates IndexOutOfBoundsException"):
    val list = buildNelList(
      java.lang.Integer.valueOf(1),
      java.lang.Integer.valueOf(2),
    )
    intercept[IndexOutOfBoundsException]:
      invokeStatic("arrow.core.NonEmptyList", "get-impl", list, java.lang.Integer.valueOf(10))

  test("OPARROW-01d: NonEmptyList get-impl single-element list returns that element"):
    val list = buildNelList(java.lang.Integer.valueOf(42))
    val result = invokeStatic("arrow.core.NonEmptyList", "get-impl", list, java.lang.Integer.valueOf(0))
    assertEquals(result, java.lang.Integer.valueOf(42))

  // ── AtomicMemoizationCache tests ──────────────────────────────────────────
  // Contract (javap-verified): set-impl is memoization get-or-set.
  //   - On first insert (key absent): stores value, returns the stored value.
  //   - On repeat call (key present): does NOT update, returns the existing value.
  // This matches MemoizationCache semantics: "compute once, cache forever."

  test("OPARROW-02a: AtomicMemoizationCache set-impl then get-impl returns same value"):
    val ref = buildAtomicRef[String, java.lang.Integer]()
    val stored = invokeStatic("arrow.core.AtomicMemoizationCache", "set-impl", ref, "k1", java.lang.Integer.valueOf(42))
    // set-impl on first insert returns the stored value (not null)
    assertEquals(stored, java.lang.Integer.valueOf(42), "set-impl should return 42 after first insert")
    val retrieved = invokeStatic("arrow.core.AtomicMemoizationCache", "get-impl", ref, "k1")
    assertEquals(retrieved, java.lang.Integer.valueOf(42), "get-impl should return same 42")

  test("OPARROW-02b: AtomicMemoizationCache set-impl is memoize-once — second call returns existing value (OPARROW-02 contract)"):
    val ref = buildAtomicRef[String, java.lang.Integer]()
    // First insert
    invokeStatic("arrow.core.AtomicMemoizationCache", "set-impl", ref, "k1", java.lang.Integer.valueOf(42))
    // Second call: key already present — returns existing value, does NOT overwrite
    val second = invokeStatic("arrow.core.AtomicMemoizationCache", "set-impl", ref, "k1", java.lang.Integer.valueOf(99))
    assertEquals(second, java.lang.Integer.valueOf(42), "second set-impl should return existing 42, NOT 99")
    // Value in cache is still 42, not overwritten
    val current = invokeStatic("arrow.core.AtomicMemoizationCache", "get-impl", ref, "k1")
    assertEquals(current, java.lang.Integer.valueOf(42), "cache should still hold 42 — memoization is write-once")

  test("OPARROW-02c: AtomicMemoizationCache get-impl returns null on missing key"):
    val ref = buildAtomicRef[String, java.lang.Integer]()
    val result = invokeStatic("arrow.core.AtomicMemoizationCache", "get-impl", ref, "missing")
    assertEquals(result, null, "get-impl on missing key should return null")

  // ── ConcurrentMapMemoizationCache tests ───────────────────────────────────
  // Contract (javap-verified): set-impl calls ConcurrentMap.putIfAbsent.
  //   - If key was absent (putIfAbsent returns null): returns the new value.
  //   - If key was present (putIfAbsent returns existing): returns the existing value.
  // Same memoize-once semantics as AtomicMemoizationCache.

  test("OPARROW-03a: ConcurrentMapMemoizationCache set-impl then get-impl returns same value"):
    val map = buildConcurrentMap[String, java.lang.Integer]()
    val stored = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "set-impl", map, "k1", java.lang.Integer.valueOf(42))
    // set-impl on first insert returns the stored value (not null)
    assertEquals(stored, java.lang.Integer.valueOf(42), "set-impl should return 42 after first insert")
    val retrieved = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "get-impl", map, "k1")
    assertEquals(retrieved, java.lang.Integer.valueOf(42), "get-impl should return same 42")

  test("OPARROW-03b: ConcurrentMapMemoizationCache set-impl is memoize-once — second call returns existing value (OPARROW-03 contract)"):
    val map = buildConcurrentMap[String, java.lang.Integer]()
    // First insert
    invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "set-impl", map, "k1", java.lang.Integer.valueOf(42))
    // Second call: key already present — returns existing value, does NOT overwrite
    val second = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "set-impl", map, "k1", java.lang.Integer.valueOf(99))
    assertEquals(second, java.lang.Integer.valueOf(42), "second set-impl should return existing 42, NOT 99")
    // Value in cache is still 42, not overwritten
    val current = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "get-impl", map, "k1")
    assertEquals(current, java.lang.Integer.valueOf(42), "cache should still hold 42 — memoization is write-once")

  test("OPARROW-03c: ConcurrentMapMemoizationCache get-impl returns null on missing key"):
    val map = buildConcurrentMap[String, java.lang.Integer]()
    val result = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "get-impl", map, "missing")
    assertEquals(result, null, "get-impl on missing key should return null")

  // ── Cross-cutting tests ───────────────────────────────────────────────────

  test("OPARROW-cross: all 5 Arrow -impl statics resolve via reflection"):
    val expected = List(
      ("arrow.core.NonEmptyList",                  "get-impl"),
      ("arrow.core.AtomicMemoizationCache",        "get-impl"),
      ("arrow.core.AtomicMemoizationCache",        "set-impl"),
      ("arrow.core.ConcurrentMapMemoizationCache", "get-impl"),
      ("arrow.core.ConcurrentMapMemoizationCache", "set-impl"),
    )
    expected.foreach: (cn, mn) =>
      val found = Class.forName(cn).getDeclaredMethods.exists(m => m.getName == mn)
      assert(found, s"expected $cn to declare static method $mn (arrow-core ABI break detected?)")

  test("OPARROW-cross-immutable: NEL has NO set-impl static (immutable collection)"):
    val cls = Class.forName("arrow.core.NonEmptyList")
    val hasSetImpl = cls.getDeclaredMethods.exists(m => m.getName == "set-impl")
    assert(!hasSetImpl, "NEL is immutable — set-impl must not exist. If this fires, Plan 02 generator emitted update for NEL unexpectedly")

  // ── Additional edge-case and integration tests ────────────────────────────

  test("OPARROW-edge-01: AtomicMemoizationCache independent keys do not interfere"):
    val ref = buildAtomicRef[String, java.lang.Integer]()
    invokeStatic("arrow.core.AtomicMemoizationCache", "set-impl", ref, "a", java.lang.Integer.valueOf(1))
    invokeStatic("arrow.core.AtomicMemoizationCache", "set-impl", ref, "b", java.lang.Integer.valueOf(2))
    val a = invokeStatic("arrow.core.AtomicMemoizationCache", "get-impl", ref, "a")
    val b = invokeStatic("arrow.core.AtomicMemoizationCache", "get-impl", ref, "b")
    assertEquals(a, java.lang.Integer.valueOf(1))
    assertEquals(b, java.lang.Integer.valueOf(2))

  test("OPARROW-edge-02: ConcurrentMapMemoizationCache independent keys do not interfere"):
    val map = buildConcurrentMap[String, java.lang.Integer]()
    invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "set-impl", map, "x", java.lang.Integer.valueOf(10))
    invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "set-impl", map, "y", java.lang.Integer.valueOf(20))
    val x = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "get-impl", map, "x")
    val y = invokeStatic("arrow.core.ConcurrentMapMemoizationCache", "get-impl", map, "y")
    assertEquals(x, java.lang.Integer.valueOf(10))
    assertEquals(y, java.lang.Integer.valueOf(20))

  test("OPARROW-edge-03: NonEmptyList get-impl last-element roundtrip"):
    val list = buildNelList(
      java.lang.Integer.valueOf(100),
      java.lang.Integer.valueOf(200),
      java.lang.Integer.valueOf(300),
    )
    val result = invokeStatic("arrow.core.NonEmptyList", "get-impl", list, java.lang.Integer.valueOf(2))
    assertEquals(result, java.lang.Integer.valueOf(300))
