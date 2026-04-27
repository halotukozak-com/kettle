package kotlin.interop

import munit.FunSuite

import java.nio.file.{Files, Paths}

/**
 * End-to-end tests for the ULR relay implementation at
 *  `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`.
 *
 *  RED phase: fails to compile because the relay package does not exist.
 *  GREEN phase: all tests pass once ULongRangeSyntax.scala is created.
 *
 *  Uses reflection to construct ULongProgression / UIntProgression / ULongRange /
 *  UIntRange instances (their constructors are not Dotty-accessible due to the same
 *  cyclic-ref issue the relay was designed to work around).
 */
class ULongRangeRelayTest extends FunSuite:

  // ── Import relay package-level type aliases and extension methods ──────────
  // `ulr.*` brings in the 4 type aliases (top-level package members).
  // `ULongRangeSyntax.*` brings in the extension methods (object members).
  import kotlin.interop.ulr.*
  import kotlin.interop.ulr.ULongRangeSyntax.*

  // ── Relay file presence assertions ─────────────────────────────────────────

  private val relayFile = Paths.get(
    "runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala",
  )

  test("relay file exists at expected path"):
    assert(
      relayFile.toFile.exists,
      s"Expected relay file at $relayFile — create runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala",
    )

  test("relay file contains ≥ 12 def method entries"):
    assume(relayFile.toFile.exists, "relay file must exist for this test")
    val content = new String(Files.readAllBytes(relayFile))
    val defCount = content.split("\n").count(_.trim.startsWith("def "))
    assert(defCount >= 12, s"Expected ≥ 12 def lines in relay file, found $defCount")

  test("relay file contains ≥ 4 extension blocks (one per receiver type)"):
    assume(relayFile.toFile.exists, "relay file must exist for this test")
    val content = new String(Files.readAllBytes(relayFile))
    val extCount = content.split("\n").count(_.trim.startsWith("extension ("))
    assert(extCount >= 4, s"Expected ≥ 4 extension blocks, found $extCount")

  test("relay file declares 4 type aliases (one per ULR receiver type)"):
    assume(relayFile.toFile.exists, "relay file must exist for this test")
    val content = new String(Files.readAllBytes(relayFile))
    val aliasCount = content.split("\n").count(_.trim.startsWith("type "))
    assert(aliasCount >= 4, s"Expected ≥ 4 type alias lines, found $aliasCount")

  // ── Reflection helpers to construct test instances ────────────────────────

  private val _dcm: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.jvm.internal.DefaultConstructorMarker")

  private lazy val _ulpCls = java.lang.Class.forName("kotlin.ranges.ULongProgression")
  private lazy val _uipCls = java.lang.Class.forName("kotlin.ranges.UIntProgression")
  private lazy val _ulrCls = java.lang.Class.forName("kotlin.ranges.ULongRange")
  private lazy val _uirCls = java.lang.Class.forName("kotlin.ranges.UIntRange")

  /**
   * Construct a ULongProgression(first, last, step) via the synthetic constructor:
   *  ULongProgression(long, long, long, DefaultConstructorMarker).
   */
  private def mkULP(first: Long, last: Long, step: Long): ULongProgressionRelay =
    val ctor = _ulpCls.getDeclaredConstructors
      .find: c =>
        val ps = c.getParameterTypes
        ps.length == 4 && ps(0) == classOf[Long] && ps(3) == _dcm
      .getOrElse(throw new NoSuchMethodException("ULongProgression constructor not found"))
    ctor.setAccessible(true)
    ctor
      .newInstance(
        first.asInstanceOf[AnyRef],
        last.asInstanceOf[AnyRef],
        step.asInstanceOf[AnyRef],
        null,
      )
      .asInstanceOf[ULongProgressionRelay]

  /** Construct a UIntProgression(first, last, step) via the synthetic constructor. */
  private def mkUIP(first: Int, last: Int, step: Int): UIntProgressionRelay =
    val ctor = _uipCls.getDeclaredConstructors
      .find: c =>
        val ps = c.getParameterTypes
        ps.length == 4 && ps(0) == classOf[Int] && ps(3) == _dcm
      .getOrElse(throw new NoSuchMethodException("UIntProgression constructor not found"))
    ctor.setAccessible(true)
    ctor
      .newInstance(
        first.asInstanceOf[AnyRef],
        last.asInstanceOf[AnyRef],
        step.asInstanceOf[AnyRef],
        null,
      )
      .asInstanceOf[UIntProgressionRelay]

  /** Construct a ULongRange(start, endInclusive) via the synthetic constructor. */
  private def mkULR(start: Long, endInclusive: Long): ULongRangeRelay =
    val ctor = _ulrCls.getDeclaredConstructors
      .find: c =>
        val ps = c.getParameterTypes
        ps.length == 3 && ps(0) == classOf[Long] && ps(1) == classOf[Long] && ps(2) == _dcm
      .getOrElse(throw new NoSuchMethodException("ULongRange constructor not found"))
    ctor.setAccessible(true)
    ctor
      .newInstance(
        start.asInstanceOf[AnyRef],
        endInclusive.asInstanceOf[AnyRef],
        null,
      )
      .asInstanceOf[ULongRangeRelay]

  /** Construct a UIntRange(start, endInclusive) via the synthetic constructor. */
  private def mkUIR(start: Int, endInclusive: Int): UIntRangeRelay =
    val ctor = _uirCls.getDeclaredConstructors
      .find: c =>
        val ps = c.getParameterTypes
        ps.length == 3 && ps(0) == classOf[Int] && ps(1) == classOf[Int] && ps(2) == _dcm
      .getOrElse(throw new NoSuchMethodException("UIntRange constructor not found"))
    ctor.setAccessible(true)
    ctor
      .newInstance(
        start.asInstanceOf[AnyRef],
        endInclusive.asInstanceOf[AnyRef],
        null,
      )
      .asInstanceOf[UIntRangeRelay]

  // ── ULongProgression tests ──────────────────────────────────────────────────

  test("ULongProgression.isEmpty() returns false for non-empty progression"):
    val prog = mkULP(1L, 10L, 1L)
    assert(!prog.isEmpty())

  test("ULongProgression.isEmpty() returns true for empty progression (first > last, step > 0)"):
    val prog = mkULP(10L, 1L, 1L)
    assert(prog.isEmpty())

  test("ULongProgression.getFirst() returns the start value"):
    val prog = mkULP(5L, 20L, 1L)
    assertEquals(prog.getFirst(), 5L)

  test("ULongProgression.getLast() returns the last value"):
    val prog = mkULP(1L, 7L, 1L)
    assertEquals(prog.getLast(), 7L)

  test("ULongProgression.getStep() returns the step value"):
    val prog = mkULP(1L, 10L, 2L)
    assertEquals(prog.getStep(), 2L)

  test("ULongProgression.reversed() returns a non-null ULongProgressionRelay"):
    val prog = mkULP(1L, 10L, 1L)
    val rev = prog.reversed()
    assert(rev != null)
    assert(rev.isInstanceOf[ULongProgressionRelay])

  test("ULongProgression.reversed() inverts first and last"):
    val prog = mkULP(1L, 10L, 1L)
    val rev = prog.reversed()
    // reversed() of 1..10 step 1 → 10 downTo 1 step 1
    assertEquals(rev.getFirst(), 10L)
    assertEquals(rev.getLast(), 1L)
    assertEquals(rev.getStep(), -1L)

  test("ULongProgression.reversed().reversed() has same first and last as original"):
    val prog = mkULP(3L, 9L, 1L)
    val revrev = prog.reversed().reversed()
    assertEquals(revrev.getFirst(), prog.getFirst())
    assertEquals(revrev.getLast(), prog.getLast())

  test("ULongProgression.step(2L) produces every-other-element progression"):
    val prog = mkULP(1L, 10L, 1L)
    val stepped = prog.step(2L)
    assertEquals(stepped.getStep(), 2L)
    assertEquals(stepped.getFirst(), 1L)

  test("ULongProgression.first() static extension returns first value"):
    val prog = mkULP(3L, 10L, 1L)
    assertEquals(prog.first(), 3L)

  test("ULongProgression.last() static extension returns last value"):
    val prog = mkULP(3L, 10L, 1L)
    assertEquals(prog.last(), 10L)

  test("ULongProgression single-element: isEmpty false, getFirst == getLast"):
    val prog = mkULP(42L, 42L, 1L)
    assert(!prog.isEmpty())
    assertEquals(prog.getFirst(), prog.getLast())

  // ── UIntProgression tests ────────────────────────────────────────────────────

  test("UIntProgression.isEmpty() returns false for non-empty progression"):
    val prog = mkUIP(1, 10, 1)
    assert(!prog.isEmpty())

  test("UIntProgression.isEmpty() returns true for empty progression"):
    val prog = mkUIP(10, 1, 1)
    assert(prog.isEmpty())

  test("UIntProgression.getFirst() returns the start value"):
    val prog = mkUIP(7, 20, 1)
    assertEquals(prog.getFirst(), 7)

  test("UIntProgression.getLast() returns the last value"):
    val prog = mkUIP(1, 8, 1)
    assertEquals(prog.getLast(), 8)

  test("UIntProgression.getStep() returns the step value"):
    val prog = mkUIP(1, 10, 3)
    assertEquals(prog.getStep(), 3)

  test("UIntProgression.reversed() returns a non-null UIntProgressionRelay"):
    val prog = mkUIP(1, 10, 1)
    val rev = prog.reversed()
    assert(rev != null)

  test("UIntProgression.reversed() inverts first and last"):
    val prog = mkUIP(1, 10, 1)
    val rev = prog.reversed()
    assertEquals(rev.getFirst(), 10)
    assertEquals(rev.getLast(), 1)
    assertEquals(rev.getStep(), -1)

  test("UIntProgression.step(2) produces every-other-element progression"):
    val prog = mkUIP(1, 10, 1)
    val stepped = prog.step(2)
    assertEquals(stepped.getStep(), 2)

  test("UIntProgression.first() static extension returns first value"):
    val prog = mkUIP(4, 10, 1)
    assertEquals(prog.first(), 4)

  test("UIntProgression.last() static extension returns last value"):
    val prog = mkUIP(4, 10, 1)
    assertEquals(prog.last(), 10)

  test("UIntProgression single-element: isEmpty false, getFirst == getLast"):
    val prog = mkUIP(5, 5, 1)
    assert(!prog.isEmpty())
    assertEquals(prog.getFirst(), prog.getLast())

  // ── ULongRange tests ─────────────────────────────────────────────────────────
  // rawStart / rawEndInclusive / rawEndExclusive are unique relay extensions
  // (named to avoid shadowing the getStart(): ULong member from ClosedRange<ULong>).

  test("ULongRange.isEmpty() returns false for non-empty range"):
    val range = mkULR(1L, 10L)
    assert(!range.isEmpty())

  test("ULongRange.isEmpty() returns true for empty range (start > endInclusive)"):
    val range = mkULR(10L, 1L)
    assert(range.isEmpty())

  test("ULongRange.rawStart() returns the start value"):
    val range = mkULR(3L, 9L)
    assertEquals(range.rawStart(), 3L)

  test("ULongRange.rawEndInclusive() returns the end value"):
    val range = mkULR(1L, 7L)
    assertEquals(range.rawEndInclusive(), 7L)

  test("ULongRange.rawEndExclusive() equals rawEndInclusive + 1"):
    val range = mkULR(1L, 9L)
    assertEquals(range.rawEndExclusive(), range.rawEndInclusive() + 1L)

  test("ULongRange.containsRaw(Long) returns true for in-range value"):
    val range = mkULR(1L, 10L)
    assert(range.containsRaw(5L))

  test("ULongRange.containsRaw(Long) returns false for out-of-range value"):
    val range = mkULR(1L, 10L)
    assert(!range.containsRaw(11L))

  test("ULongRange.containsRaw single-element 5..5 contains 5 not 4 or 6"):
    val range = mkULR(5L, 5L)
    assert(range.containsRaw(5L))
    assert(!range.containsRaw(4L))
    assert(!range.containsRaw(6L))

  test("ULongRange.reversed() returns a reversed ULongProgressionRelay"):
    val range = mkULR(1L, 10L)
    val rev = range.reversed()
    assert(rev != null)
    assertEquals(rev.getFirst(), 10L)
    assertEquals(rev.getLast(), 1L)

  test("ULongRange.step(2L) returns a ULongProgressionRelay with step 2"):
    val range = mkULR(1L, 10L)
    val stepped = range.step(2L)
    assertEquals(stepped.getStep(), 2L)

  test("ULongRange toString returns non-null String"):
    val range = mkULR(1L, 10L)
    assert(range.toString() != null)

  // ── UIntRange tests ──────────────────────────────────────────────────────────

  test("UIntRange.isEmpty() returns false for non-empty range"):
    val range = mkUIR(1, 10)
    assert(!range.isEmpty())

  test("UIntRange.isEmpty() returns true for empty range"):
    val range = mkUIR(10, 1)
    assert(range.isEmpty())

  test("UIntRange.rawStart() returns the start value"):
    val range = mkUIR(4, 12)
    assertEquals(range.rawStart(), 4)

  test("UIntRange.rawEndInclusive() returns the end value"):
    val range = mkUIR(1, 8)
    assertEquals(range.rawEndInclusive(), 8)

  test("UIntRange.rawEndExclusive() equals rawEndInclusive + 1"):
    val range = mkUIR(1, 9)
    assertEquals(range.rawEndExclusive(), range.rawEndInclusive() + 1)

  test("UIntRange.containsRaw(Int) returns true for in-range value"):
    val range = mkUIR(1, 10)
    assert(range.containsRaw(5))

  test("UIntRange.containsRaw(Int) returns false for out-of-range value"):
    val range = mkUIR(1, 10)
    assert(!range.containsRaw(11))

  test("UIntRange.containsRaw single-element 5..5 contains 5 not 4"):
    val range = mkUIR(5, 5)
    assert(range.containsRaw(5))
    assert(!range.containsRaw(4))

  test("UIntRange.reversed() returns a reversed UIntProgressionRelay"):
    val range = mkUIR(1, 10)
    val rev = range.reversed()
    assert(rev != null)
    assertEquals(rev.getFirst(), 10)
    assertEquals(rev.getLast(), 1)

  test("UIntRange.step(2) returns a UIntProgressionRelay with step 2"):
    val range = mkUIR(1, 10)
    val stepped = range.step(2)
    assertEquals(stepped.getStep(), 2)

  test("UIntRange toString returns non-null String"):
    val range = mkUIR(1, 10)
    assert(range.toString() != null)

  // ── Edge cases ───────────────────────────────────────────────────────────────

  test("empty ULongProgression reversed is still empty"):
    val prog = mkULP(10L, 1L, 1L)
    assert(prog.isEmpty())
    val rev = prog.reversed()
    assert(rev.isEmpty())

  test("ULongRange empty range has rawStart > rawEndInclusive"):
    val range = mkULR(10L, 1L)
    assert(range.isEmpty())
    assert(range.rawStart() > range.rawEndInclusive())

  test("UIntRange empty range has rawStart > rawEndInclusive"):
    val range = mkUIR(10, 1)
    assert(range.isEmpty())
    assert(range.rawStart() > range.rawEndInclusive())

  // ── CodeGenerator.scala constraint verification ──────────────────────────────

  test("CodeGenerator.scala unsupportedReceiverTypes does not contain ULR types"):
    val codeGenPath = Paths.get(
      "plugin/src/main/scala/kotlininterop/CodeGenerator.scala",
    )
    assume(codeGenPath.toFile.exists, "CodeGenerator.scala must be present")
    val content = new String(Files.readAllBytes(codeGenPath))
    // Extract the unsupportedReceiverTypes Set block (from declaration to closing paren)
    val setBlock = content.linesIterator
      .dropWhile(!_.contains("private val unsupportedReceiverTypes"))
      .take(20) // at most 20 lines in the set
      .takeWhile(!_.trim.startsWith(")"))
      .mkString("\n")
    assert(
      !setBlock.contains("ULongProgression"),
      "ULongProgression must NOT be in unsupportedReceiverTypes (causes 194-test regression)",
    )
    assert(
      !setBlock.contains("UIntProgression"),
      "UIntProgression must NOT be in unsupportedReceiverTypes",
    )
    assert(
      !setBlock.contains("ULongRange"),
      "ULongRange must NOT be in unsupportedReceiverTypes",
    )
    assert(
      !setBlock.contains("UIntRange"),
      "UIntRange must NOT be in unsupportedReceiverTypes",
    )

  test("plugin source has zero changes (relay is runtime-only)"):
    import sys.process.*
    val diff = "git diff HEAD -- plugin/src/main".!!.trim
    assertEquals(diff, "", "plugin/src/main must have zero changes — relay is runtime-only")
