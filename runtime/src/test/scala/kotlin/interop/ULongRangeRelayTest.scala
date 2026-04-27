package kotlin.interop

import munit.FunSuite

import java.lang.reflect.Method
import java.nio.file.{Files, Paths}

/** End-to-end tests for the ULR relay implementation at
 *  `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`.
 *
 *  RED phase: all relay-invocation tests fail because the relay file does not exist.
 *  GREEN phase: all tests pass once ULongRangeSyntax.scala is created.
 *
 *  Uses reflection to construct ULongProgression / UIntProgression / ULongRange /
 *  UIntRange instances (their constructors are not Dotty-accessible due to the same
 *  cyclic-ref issue the relay was designed to work around).
 */
class ULongRangeRelayTest extends FunSuite:

  // ── Relay file presence assertions (RED gating) ──────────────────────────────

  private val relayFilePath = Paths.get(
    sys.env.getOrElse("SBT_PROJECT_ROOT", ""),
    "runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala"
  )

  // Fallback: resolve relative to current working directory
  private val relayFile =
    if relayFilePath.getParent.toFile.exists then relayFilePath
    else Paths.get("runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala")

  test("relay file exists at expected path"):
    assert(
      relayFile.toFile.exists,
      s"Expected relay file at $relayFile — create runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala"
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

  // ── Reflection helpers to construct test instances ───────────────────────────

  private val _dcm = java.lang.Class.forName("kotlin.jvm.internal.DefaultConstructorMarker")

  private lazy val _ulpCls = java.lang.Class.forName("kotlin.ranges.ULongProgression")
  private lazy val _uipCls = java.lang.Class.forName("kotlin.ranges.UIntProgression")
  private lazy val _ulrCls = java.lang.Class.forName("kotlin.ranges.ULongRange")
  private lazy val _uirCls = java.lang.Class.forName("kotlin.ranges.UIntRange")

  /** Construct a ULongProgression(first, last, step) via the package-private
   *  synthetic constructor: ULongProgression(long, long, long, DefaultConstructorMarker). */
  private def mkULP(first: Long, last: Long, step: Long): AnyRef =
    val ctor = _ulpCls.getDeclaredConstructors.find: c =>
      val ps = c.getParameterTypes
      ps.length == 4 && ps(0) == classOf[Long] && ps(3) == _dcm
    .getOrElse(throw new NoSuchMethodException("ULongProgression constructor not found"))
    ctor.setAccessible(true)
    ctor.newInstance(
      first.asInstanceOf[AnyRef],
      last.asInstanceOf[AnyRef],
      step.asInstanceOf[AnyRef],
      null // DefaultConstructorMarker sentinel
    )

  /** Construct a UIntProgression(first, last, step) via the synthetic constructor. */
  private def mkUIP(first: Int, last: Int, step: Int): AnyRef =
    val ctor = _uipCls.getDeclaredConstructors.find: c =>
      val ps = c.getParameterTypes
      ps.length == 4 && ps(0) == classOf[Int] && ps(3) == _dcm
    .getOrElse(throw new NoSuchMethodException("UIntProgression constructor not found"))
    ctor.setAccessible(true)
    ctor.newInstance(
      first.asInstanceOf[AnyRef],
      last.asInstanceOf[AnyRef],
      step.asInstanceOf[AnyRef],
      null
    )

  /** Construct a ULongRange(start, endInclusive) via the synthetic constructor. */
  private def mkULR(start: Long, endInclusive: Long): AnyRef =
    val ctor = _ulrCls.getDeclaredConstructors.find: c =>
      val ps = c.getParameterTypes
      ps.length == 3 && ps(0) == classOf[Long] && ps(1) == classOf[Long] && ps(2) == _dcm
    .getOrElse(throw new NoSuchMethodException("ULongRange constructor not found"))
    ctor.setAccessible(true)
    ctor.newInstance(
      start.asInstanceOf[AnyRef],
      endInclusive.asInstanceOf[AnyRef],
      null
    )

  /** Construct a UIntRange(start, endInclusive) via the synthetic constructor. */
  private def mkUIR(start: Int, endInclusive: Int): AnyRef =
    val ctor = _uirCls.getDeclaredConstructors.find: c =>
      val ps = c.getParameterTypes
      ps.length == 3 && ps(0) == classOf[Int] && ps(1) == classOf[Int] && ps(2) == _dcm
    .getOrElse(throw new NoSuchMethodException("UIntRange constructor not found"))
    ctor.setAccessible(true)
    ctor.newInstance(
      start.asInstanceOf[AnyRef],
      endInclusive.asInstanceOf[AnyRef],
      null
    )

  // ── Import relay and invoke extensions ─────────────────────────────────────
  // These tests import kotlin.interop.ulr.ULongRangeSyntax.* and call extension methods.
  // They will fail to COMPILE until the relay file exists (RED phase).

  import kotlin.interop.ulr.ULongRangeSyntax.*

  // ── ULongProgression tests ──────────────────────────────────────────────────

  test("ULongProgression.isEmpty() returns false for non-empty progression"):
    val prog: ULongProgressionRelay = mkULP(1L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    assert(!prog.isEmpty())

  test("ULongProgression.isEmpty() returns true for empty progression (first > last with step > 0)"):
    val prog: ULongProgressionRelay = mkULP(10L, 1L, 1L).asInstanceOf[ULongProgressionRelay]
    assert(prog.isEmpty())

  test("ULongProgression.getFirst() returns the start value"):
    val prog: ULongProgressionRelay = mkULP(5L, 20L, 1L).asInstanceOf[ULongProgressionRelay]
    assertEquals(prog.getFirst(), 5L)

  test("ULongProgression.getLast() returns the last value"):
    val prog: ULongProgressionRelay = mkULP(1L, 7L, 1L).asInstanceOf[ULongProgressionRelay]
    // For progression 1..7 step 1, last is 7
    assertEquals(prog.getLast(), 7L)

  test("ULongProgression.getStep() returns the step value"):
    val prog: ULongProgressionRelay = mkULP(1L, 10L, 2L).asInstanceOf[ULongProgressionRelay]
    assertEquals(prog.getStep(), 2L)

  test("ULongProgression.reversed() returns non-null ULongProgressionRelay"):
    val prog: ULongProgressionRelay = mkULP(1L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    val rev = prog.reversed()
    assert(rev != null)
    assert(rev.isInstanceOf[ULongProgressionRelay])

  test("ULongProgression.reversed() inverts first and last"):
    val prog: ULongProgressionRelay = mkULP(1L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    val rev = prog.reversed()
    // reversed() of 1..10 step 1 → 10 downTo 1 step 1
    assertEquals(rev.getFirst(), 10L)
    assertEquals(rev.getLast(), 1L)
    assertEquals(rev.getStep(), -1L)

  test("ULongProgression.reversed().reversed() has same first as original"):
    val prog: ULongProgressionRelay = mkULP(3L, 9L, 1L).asInstanceOf[ULongProgressionRelay]
    val revrev = prog.reversed().reversed()
    assertEquals(revrev.getFirst(), prog.getFirst())
    assertEquals(revrev.getLast(), prog.getLast())

  test("ULongProgression.step(2L) produces every-other-element progression"):
    val prog: ULongProgressionRelay = mkULP(1L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    val stepped = prog.step(2L)
    assertEquals(stepped.getStep(), 2L)
    assertEquals(stepped.getFirst(), 1L)

  test("ULongProgression.isEmpty() on single-element progression"):
    val prog: ULongProgressionRelay = mkULP(5L, 5L, 1L).asInstanceOf[ULongProgressionRelay]
    assert(!prog.isEmpty())

  test("ULongProgression.first() static extension returns first value"):
    val prog: ULongProgressionRelay = mkULP(3L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    assertEquals(prog.first(), 3L)

  test("ULongProgression.last() static extension returns last value"):
    val prog: ULongProgressionRelay = mkULP(3L, 10L, 1L).asInstanceOf[ULongProgressionRelay]
    assertEquals(prog.last(), 10L)

  // ── UIntProgression tests ────────────────────────────────────────────────────

  test("UIntProgression.isEmpty() returns false for non-empty progression"):
    val prog: UIntProgressionRelay = mkUIP(1, 10, 1).asInstanceOf[UIntProgressionRelay]
    assert(!prog.isEmpty())

  test("UIntProgression.isEmpty() returns true for empty progression"):
    val prog: UIntProgressionRelay = mkUIP(10, 1, 1).asInstanceOf[UIntProgressionRelay]
    assert(prog.isEmpty())

  test("UIntProgression.getFirst() returns the start value"):
    val prog: UIntProgressionRelay = mkUIP(7, 20, 1).asInstanceOf[UIntProgressionRelay]
    assertEquals(prog.getFirst(), 7)

  test("UIntProgression.getLast() returns the last value"):
    val prog: UIntProgressionRelay = mkUIP(1, 8, 1).asInstanceOf[UIntProgressionRelay]
    assertEquals(prog.getLast(), 8)

  test("UIntProgression.getStep() returns the step value"):
    val prog: UIntProgressionRelay = mkUIP(1, 10, 3).asInstanceOf[UIntProgressionRelay]
    assertEquals(prog.getStep(), 3)

  test("UIntProgression.reversed() returns non-null UIntProgressionRelay"):
    val prog: UIntProgressionRelay = mkUIP(1, 10, 1).asInstanceOf[UIntProgressionRelay]
    val rev = prog.reversed()
    assert(rev != null)

  test("UIntProgression.reversed() inverts first and last"):
    val prog: UIntProgressionRelay = mkUIP(1, 10, 1).asInstanceOf[UIntProgressionRelay]
    val rev = prog.reversed()
    assertEquals(rev.getFirst(), 10)
    assertEquals(rev.getLast(), 1)
    assertEquals(rev.getStep(), -1)

  test("UIntProgression.step(2) produces every-other-element progression"):
    val prog: UIntProgressionRelay = mkUIP(1, 10, 1).asInstanceOf[UIntProgressionRelay]
    val stepped = prog.step(2)
    assertEquals(stepped.getStep(), 2)

  test("UIntProgression.first() static extension returns first value"):
    val prog: UIntProgressionRelay = mkUIP(4, 10, 1).asInstanceOf[UIntProgressionRelay]
    assertEquals(prog.first(), 4)

  test("UIntProgression.last() static extension returns last value"):
    val prog: UIntProgressionRelay = mkUIP(4, 10, 1).asInstanceOf[UIntProgressionRelay]
    assertEquals(prog.last(), 10)

  // ── ULongRange tests ─────────────────────────────────────────────────────────

  test("ULongRange.isEmpty() returns false for non-empty range"):
    val range: ULongRangeRelay = mkULR(1L, 10L).asInstanceOf[ULongRangeRelay]
    assert(!range.isEmpty())

  test("ULongRange.isEmpty() returns true for empty range (start > endInclusive)"):
    val range: ULongRangeRelay = mkULR(10L, 1L).asInstanceOf[ULongRangeRelay]
    assert(range.isEmpty())

  test("ULongRange.getStart() returns the start value"):
    val range: ULongRangeRelay = mkULR(3L, 9L).asInstanceOf[ULongRangeRelay]
    assertEquals(range.getStart(), 3L)

  test("ULongRange.getEndInclusive() returns the end value"):
    val range: ULongRangeRelay = mkULR(1L, 7L).asInstanceOf[ULongRangeRelay]
    assertEquals(range.getEndInclusive(), 7L)

  test("ULongRange.contains(Long) returns true for in-range value"):
    val range: ULongRangeRelay = mkULR(1L, 10L).asInstanceOf[ULongRangeRelay]
    assert(range.contains(5L))

  test("ULongRange.contains(Long) returns false for out-of-range value"):
    val range: ULongRangeRelay = mkULR(1L, 10L).asInstanceOf[ULongRangeRelay]
    assert(!range.contains(11L))

  test("ULongRange.contains(Long) single-element: 5..5 contains 5"):
    val range: ULongRangeRelay = mkULR(5L, 5L).asInstanceOf[ULongRangeRelay]
    assert(range.contains(5L))
    assert(!range.contains(4L))
    assert(!range.contains(6L))

  test("ULongRange.getEndExclusive() equals getEndInclusive + 1"):
    val range: ULongRangeRelay = mkULR(1L, 9L).asInstanceOf[ULongRangeRelay]
    assertEquals(range.getEndExclusive(), range.getEndInclusive() + 1L)

  // ── UIntRange tests ──────────────────────────────────────────────────────────

  test("UIntRange.isEmpty() returns false for non-empty range"):
    val range: UIntRangeRelay = mkUIR(1, 10).asInstanceOf[UIntRangeRelay]
    assert(!range.isEmpty())

  test("UIntRange.isEmpty() returns true for empty range"):
    val range: UIntRangeRelay = mkUIR(10, 1).asInstanceOf[UIntRangeRelay]
    assert(range.isEmpty())

  test("UIntRange.getStart() returns the start value"):
    val range: UIntRangeRelay = mkUIR(4, 12).asInstanceOf[UIntRangeRelay]
    assertEquals(range.getStart(), 4)

  test("UIntRange.getEndInclusive() returns the end value"):
    val range: UIntRangeRelay = mkUIR(1, 8).asInstanceOf[UIntRangeRelay]
    assertEquals(range.getEndInclusive(), 8)

  test("UIntRange.contains(Int) returns true for in-range value"):
    val range: UIntRangeRelay = mkUIR(1, 10).asInstanceOf[UIntRangeRelay]
    assert(range.contains(5))

  test("UIntRange.contains(Int) returns false for out-of-range value"):
    val range: UIntRangeRelay = mkUIR(1, 10).asInstanceOf[UIntRangeRelay]
    assert(!range.contains(11))

  test("UIntRange.contains(Int) single-element: 5..5 contains 5"):
    val range: UIntRangeRelay = mkUIR(5, 5).asInstanceOf[UIntRangeRelay]
    assert(range.contains(5))
    assert(!range.contains(4))

  test("UIntRange.getEndExclusive() equals getEndInclusive + 1"):
    val range: UIntRangeRelay = mkUIR(1, 9).asInstanceOf[UIntRangeRelay]
    assertEquals(range.getEndExclusive(), range.getEndInclusive() + 1)

  // ── Edge cases ───────────────────────────────────────────────────────────────

  test("empty progression reversed is still empty"):
    val prog: ULongProgressionRelay = mkULP(10L, 1L, 1L).asInstanceOf[ULongProgressionRelay]
    assert(prog.isEmpty())
    val rev = prog.reversed()
    assert(rev.isEmpty())

  test("single-element ULongProgression: getFirst == getLast"):
    val prog: ULongProgressionRelay = mkULP(42L, 42L, 1L).asInstanceOf[ULongProgressionRelay]
    assert(!prog.isEmpty())
    assertEquals(prog.getFirst(), prog.getLast())

  test("ULongRange toString returns non-null String"):
    val range: ULongRangeRelay = mkULR(1L, 10L).asInstanceOf[ULongRangeRelay]
    assert(range.toString() != null)

  test("UIntRange toString returns non-null String"):
    val range: UIntRangeRelay = mkUIR(1, 10).asInstanceOf[UIntRangeRelay]
    assert(range.toString() != null)

  // ── CodeGenerator.scala constraint verification ──────────────────────────────

  test("CodeGenerator.scala unsupportedReceiverTypes does not contain ULong or UInt range types"):
    val codeGenPath = Paths.get(
      "plugin/src/main/scala/kotlininterop/CodeGenerator.scala"
    )
    assume(codeGenPath.toFile.exists, "CodeGenerator.scala must be present")
    val content = new String(Files.readAllBytes(codeGenPath))
    // Find the unsupportedReceiverTypes Set block
    val setBlock = content.linesIterator
      .dropWhile(!_.contains("private val unsupportedReceiverTypes"))
      .takeWhile(!_.trim.startsWith(")"))
      .mkString("\n")
    assert(
      !setBlock.contains("ULongProgression"),
      "ULongProgression must NOT be in unsupportedReceiverTypes (causes 194-test regression)"
    )
    assert(
      !setBlock.contains("UIntProgression"),
      "UIntProgression must NOT be in unsupportedReceiverTypes"
    )
    assert(
      !setBlock.contains("ULongRange"),
      "ULongRange must NOT be in unsupportedReceiverTypes"
    )
    assert(
      !setBlock.contains("UIntRange"),
      "UIntRange must NOT be in unsupportedReceiverTypes"
    )

  test("plugin source has zero changes (relay is runtime-only)"):
    import sys.process.*
    val diff = "git diff HEAD -- plugin/src/main".!!.trim
    assertEquals(diff, "", "plugin/src/main must have zero changes — relay is runtime-only")
