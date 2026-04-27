package kotlin.interop

import scala.compiletime.testing.typeChecks

/**
 * Phase 21 (CONV-01, CONV-02): Verifies the duplicate Java↔Scala collection givens are GONE.
 *
 * Each `assert(!typeChecks(...))` succeeds only when the corresponding Conversion / extension
 * is no longer in scope from `kotlin.interop.conversions`. If any of these compile, the
 * removal is incomplete.
 *
 * Callers should use `scala.jdk.CollectionConverters.{asScala, asJava}` instead.
 */
class CollectionGivensRemovalTest extends munit.FunSuite:

  test("Conversion[java.util.List[T], List[T]] is no longer summonable from kotlin.interop.conversions") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[java.util.List[Int], List[Int]]]
    """))
  }

  test("Conversion[List[T], java.util.List[T]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[List[Int], java.util.List[Int]]]
    """))
  }

  test("Conversion[java.util.Set[T], Set[T]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[java.util.Set[Int], Set[Int]]]
    """))
  }

  test("Conversion[Set[T], java.util.Set[T]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[Set[Int], java.util.Set[Int]]]
    """))
  }

  test("Conversion[java.util.Map[K,V], Map[K,V]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[java.util.Map[String, Int], Map[String, Int]]]
    """))
  }

  test("Conversion[Map[K,V], java.util.Map[K,V]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[Map[String, Int], java.util.Map[String, Int]]]
    """))
  }

  test("Conversion[java.lang.Iterable[T], Iterable[T]] is no longer summonable") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[java.lang.Iterable[Int], Iterable[Int]]]
    """))
  }

  test("`.toScala` extension on java.util.List is no longer in scope") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.*
      val jl: java.util.List[Int] = java.util.List.of(1, 2, 3)
      jl.toScala
    """))
  }

  test("`.toScala` extension on java.util.Set is no longer in scope") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.*
      val js: java.util.Set[Int] = java.util.Set.of(1, 2, 3)
      js.toScala
    """))
  }

  test("`.toScala` extension on java.util.Map is no longer in scope") {
    assert(!typeChecks("""
      import kotlin.interop.conversions.*
      val jm: java.util.Map[String, Int] = java.util.Map.of("a", 1)
      jm.toScala
    """))
  }

  test("Pair conversions are still in scope (sanity — Phase 22 territory, must not regress)") {
    assert(typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[kotlin.Pair[Int, String], (Int, String)]]
    """))
  }

  test("Map.Entry conversion still in scope (kept — distinct semantics)") {
    assert(typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[java.util.Map.Entry[String, Int], (String, Int)]]
    """))
  }

  test("Sequence ↔ Iterator conversion still in scope (Phase 22 typeclass migration target)") {
    assert(typeChecks("""
      import kotlin.interop.conversions.given
      summon[Conversion[kotlin.sequences.Sequence[Int], Iterator[Int]]]
    """))
  }

  test("CollectionConverters is the recommended replacement (smoke check)") {
    // Confirms the migration target compiles cleanly — no kettle-specific imports needed.
    import scala.jdk.CollectionConverters.*
    val jl: java.util.List[Int] = java.util.List.of(1, 2, 3)
    val sl: List[Int] = jl.asScala.toList
    assertEquals(sl, List(1, 2, 3))

    val sm = Map("a" -> 1, "b" -> 2)
    val jm: java.util.Map[String, Int] = sm.asJava
    assertEquals(jm.get("a"), 1)
  }
