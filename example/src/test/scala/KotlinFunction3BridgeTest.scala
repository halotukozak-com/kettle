import munit.FunSuite
import kotlin.collections._ktInterop.*
import kotlin.sequences._ktInterop.{
  asSequence,
  toList,
  scanIndexed,
  runningFoldIndexed,
  runningReduceIndexed,
}
import arrow.core._ktInterop.*
import scala.jdk.CollectionConverters.*

/**
 * Runtime tests for Phase 35 Function3+ bridge generation.
 *
 * Covers FUNCN-03 — exercises the Function3..Function10 wrapper instantiations Phase 35
 * Plan 35-01 unlocked via the `isSimpleType` predicate split (arity 3..22 admitted regardless
 * of `ext.isInline`).
 *
 * Adapted scope (per Plan 35-01 SUMMARY): the audit's optimistic "foldIndexed/reduceIndexed
 * on Iterable" surface is BLOCKED by `hasUnboundTypeParams` (raw Iterable/List/Array
 * receivers — see CodeGenerator.scala:1539-1566). Only Sequence and Map receivers slip
 * through, so this file exercises:
 *   - kotlin-stdlib Function3 on `kotlin.sequences.Sequence`: scanIndexed,
 *     runningFoldIndexed, runningReduceIndexed (the 3 audit-listed Function3 stdlib methods
 *     that actually emit, all in `kotlin_sequences_extensions.scala`).
 *   - arrow-core Function3+ on `kotlin.sequences.Sequence`: SequenceKt.zip arity 3..10
 *     (NON-INLINE — the strongest possible regression guard for FUNCN-01: if Plan 35-01's
 *     `ext.isInline` removal is reverted, the `def zip` arity-3 overload disappears from
 *     `arrow_core_extensions.scala` and this file fails to COMPILE).
 *   - arrow-core Function3 on `java.util.Map`: MapKt.padZip arity-3.
 *   - arrow-core Function2 on `java.util.Map` (regression guard): MapKt.zip arity-2.
 *
 * Project rules (per global CLAUDE.md + memory):
 * - No semicolons, no runtime type checks (no `instanceOf` / `cast` patterns)
 * - Braceless colon-lambda formatting throughout (no arrow `either` Raise builder used —
 *   `zipOrAccumulate` is NOT generated in current 4-jar scope, so no brace-block exception
 *   needed)
 */
class KotlinFunction3BridgeTest extends FunSuite:

  // Helper: build a kotlin.sequences.Sequence[T] from varargs via the generated
  // Iterator.asSequence extension (verified pattern from KotlinSequenceTest.scala).
  private def seqOf[T](items: T*): kotlin.sequences.Sequence[T] =
    val jList = java.util.ArrayList[T]()
    items.foreach(jList.add)
    jList.iterator().asSequence()

  // ── kotlin-stdlib scanIndexed (Function3 on Sequence) ────────────────────

  test("scanIndexed on three-element Sequence produces running totals (initial + 3 entries)"):
    // scanIndexed returns a Sequence with `1 + receiver.size` elements: initial first, then
    // accumulated values. Index is 0-based, applied to each operation invocation.
    val xs = seqOf(1, 2, 3)
    val result = xs.scanIndexed(0, (i, acc, v) => acc + v).toList().asScala.toList
    // initial=0; i=0: 0+1=1; i=1: 1+2=3; i=2: 3+3=6
    assertEquals(result, List(0, 1, 3, 6))

  test("scanIndexed on empty Sequence returns single-element Sequence containing only the initial"):
    val xs = seqOf[Int]()
    val result = xs.scanIndexed(42, (i, acc, v) => acc + v).toList().asScala.toList
    assertEquals(result, List(42))

  test("scanIndexed weights values by their index"):
    // Confirms the Int index parameter actually receives the position, not a constant.
    val xs = seqOf(10, 20, 30)
    val result = xs.scanIndexed(0, (i, acc, v) => acc + i * v).toList().asScala.toList
    // initial=0; i=0: 0 + 0*10 = 0; i=1: 0 + 1*20 = 20; i=2: 20 + 2*30 = 80
    assertEquals(result, List(0, 0, 20, 80))

  // ── kotlin-stdlib runningFoldIndexed (Function3 on Sequence) ─────────────

  test("runningFoldIndexed builds index-aware string prefixes"):
    val xs = seqOf(10, 20)
    val result = xs.runningFoldIndexed("", (i, acc, v) => s"$acc[$i:$v]").toList().asScala.toList
    // initial=""; i=0: "[0:10]"; i=1: "[0:10][1:20]"
    assertEquals(result, List("", "[0:10]", "[0:10][1:20]"))

  test("runningFoldIndexed on single-element Sequence applies operation exactly once"):
    val xs = seqOf(99)
    val result = xs.runningFoldIndexed("seed", (i, acc, v) => s"$acc-$i:$v").toList().asScala.toList
    assertEquals(result, List("seed", "seed-0:99"))

  // ── kotlin-stdlib runningReduceIndexed (Function3 on Sequence) ───────────

  test("runningReduceIndexed accumulates with index-aware operation starting from first element"):
    // runningReduceIndexed uses the receiver's first element as the initial accumulator,
    // operation runs `receiver.size - 1` times with indices 1..size-1. Explicit parameter
    // types on the lambda required because the generated extension's `S` is unbound by the
    // receiver type alone (and Scala 3 can't reach into the extension type params via
    // explicit `[S, T]` since `xs.method[T]` is parsed as Function1 apply).
    val xs = seqOf(10, 20, 30)
    val result =
      xs.runningReduceIndexed((i: Int, acc: Int, v: Int) => acc + i * v).toList().asScala.toList
    // first=10; i=1: 10 + 1*20 = 30; i=2: 30 + 2*30 = 90
    assertEquals(result, List(10, 30, 90))

  test("runningReduceIndexed on single-element Sequence returns single-element Sequence (no operation invocations)"):
    val xs = seqOf(7)
    val result =
      xs.runningReduceIndexed((i: Int, acc: Int, v: Int) => acc + i * v).toList().asScala.toList
    assertEquals(result, List(7))

  // ── arrow.core SequenceKt.zip arity-3 (LOAD-BEARING — Function3 non-inline path) ──

  test("arrow SequenceKt.zip arity-3 zips three equal-length Sequences with String transform"):
    // arrow.core.SequenceKt.zip is NON-INLINE — its `def zip` arity-3 overload only exists
    // in generated source after Plan 35-01's `isSimpleType` `ext.isInline` removal. If
    // Plan 35-01 is reverted, THIS test fails to COMPILE — not just assert. That makes it
    // the strongest possible regression guard for FUNCN-01.
    val xs = seqOf(1, 2, 3)
    val ys = seqOf("a", "b", "c")
    val zs = seqOf(100L, 200L, 300L)
    val result = xs.zip(ys, zs, (a, b, c) => s"$a-$b-$c").toList().asScala.toList
    assertEquals(result, List("1-a-100", "2-b-200", "3-c-300"))

  test("arrow SequenceKt.zip arity-3 truncates to shortest input Sequence"):
    val xs = seqOf(1, 2, 3, 4, 5)
    val ys = seqOf("a", "b")
    val zs = seqOf(100, 200, 300)
    val result = xs.zip(ys, zs, (a, b, c) => s"$a/$b/$c").toList().asScala.toList
    // Bounded by ys (length 2): only first 2 triples zipped.
    assertEquals(result, List("1/a/100", "2/b/200"))

  test("arrow SequenceKt.zip arity-3 with custom case-class transform"):
    case class Triple3(a: Int, b: String, c: Long)
    val xs = seqOf(1, 2)
    val ys = seqOf("x", "y")
    val zs = seqOf(10L, 20L)
    val result = xs.zip(ys, zs, (a, b, c) => Triple3(a, b, c)).toList().asScala.toList
    assertEquals(result, List(Triple3(1, "x", 10L), Triple3(2, "y", 20L)))

  test("arrow SequenceKt.zip arity-3 on empty Sequences returns empty Sequence"):
    val xs = seqOf[Int]()
    val ys = seqOf[String]()
    val zs = seqOf[Long]()
    val result = xs.zip(ys, zs, (a, b, c) => s"$a-$b-$c").toList().asScala.toList
    assertEquals(result, List.empty[String])

  // ── arrow.core SequenceKt.zip arity-4+ (Function4+ wrapper coverage) ─────

  test("arrow SequenceKt.zip arity-4 proves the arity ladder works past Function3"):
    // Arity-4 case: confirms Function4 wrapper (different bridge slot than Function3)
    // also emits and round-trips data correctly. Pitfall 7 mitigation — the higher the
    // arity tested, the more confidence we have the FunctionN ladder is wired up.
    val a = seqOf(1, 2)
    val b = seqOf("a", "b")
    val c = seqOf(10L, 20L)
    val d = seqOf(true, false)
    val result = a.zip(b, c, d, (i, s, l, bool) => s"$i-$s-$l-$bool").toList().asScala.toList
    assertEquals(result, List("1-a-10-true", "2-b-20-false"))

  test("arrow SequenceKt.zip arity-7 exercises a higher slot in the FunctionN ladder"):
    // Arity-7 uses Function7 wrapper. Pitfall 7: Scala 3.8.3 ICE on TupleXXL boundary
    // (~Tuple23) — arity 7 is well below that boundary, but still tests a non-trivial
    // slot in the wrapper ladder.
    val s1 = seqOf(1)
    val s2 = seqOf(2)
    val s3 = seqOf(3)
    val s4 = seqOf(4)
    val s5 = seqOf(5)
    val s6 = seqOf(6)
    val s7 = seqOf(7)
    val result = s1
      .zip(s2, s3, s4, s5, s6, s7, (a, b, c, d, e, f, g) => a + b + c + d + e + f + g)
      .toList()
      .asScala
      .toList
    assertEquals(result, List(28))

  // ── arrow.core MapKt.padZip arity-3 (Function3 on Map receiver) ──────────

  test("arrow MapKt.padZip arity-3 merges two Maps with a 3-arg combiner"):
    // padZip combines two Maps over the union of keys; each value is nullable since a key
    // may be missing from one side. The 3-arg form invokes `(K, A | Null, B | Null) => C`
    // for each key-pair.
    val left: java.util.Map[String, Integer] = java.util.HashMap[String, Integer]()
    left.put("a", 1)
    left.put("b", 2)
    val right: java.util.Map[String, Integer] = java.util.HashMap[String, Integer]()
    right.put("b", 20)
    right.put("c", 30)
    val merged: java.util.Map[String, String] = left.padZip(
      right,
      (k, va, vb) =>
        val leftStr = if va == null then "_" else va.toString
        val rightStr = if vb == null then "_" else vb.toString
        s"$k:$leftStr+$rightStr",
    )
    // Three keys total: a (left only), b (both), c (right only). Order isn't guaranteed
    // by HashMap, so check via key lookups.
    assertEquals(merged.size(), 3)
    assertEquals(merged.get("a"), "a:1+_")
    assertEquals(merged.get("b"), "b:2+20")
    assertEquals(merged.get("c"), "c:_+30")

  // ── arrow.core MapKt.zip arity-2 (Function2 regression guard) ────────────

  test("arrow MapKt.zip arity-2 still works post-Plan-35-01 (Function2 regression guard)"):
    // Plan 35-01 only widened arity 3..22; arity 0/1/2 retain the inline gate. This test
    // proves the Function2 path on Map receivers is unaffected.
    val left: java.util.Map[String, Integer] = java.util.HashMap[String, Integer]()
    left.put("a", 1)
    left.put("b", 2)
    val right: java.util.Map[String, String] = java.util.HashMap[String, String]()
    right.put("a", "x")
    right.put("b", "y")
    right.put("c", "ignored")
    // MapKt.zip arity-2 returns Map[K, Pair[A, B]] over INTERSECTION of keys.
    val zipped: java.util.Map[String, kotlin.Pair[Integer, String]] = left.zip(right)
    assertEquals(zipped.size(), 2)
    assertEquals(zipped.get("a").getFirst, Integer.valueOf(1))
    assertEquals(zipped.get("a").getSecond, "x")
    assertEquals(zipped.get("b").getFirst, Integer.valueOf(2))
    assertEquals(zipped.get("b").getSecond, "y")
