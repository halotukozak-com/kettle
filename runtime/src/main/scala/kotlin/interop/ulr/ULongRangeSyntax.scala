package kotlin.interop.ulr

/**
 * Scala-side extension syntax for Kotlin unsigned range/progression types.
 *
 * v2.2 Phase 19 added `kotlin/ranges/ULongProgression` and `kotlin/ranges/UIntProgression`
 * to `CodeGenerator.problematicReceivers`, suppressing those receiver extension blocks to
 * eliminate Dotty cyclic-reference compile errors. This file reinstates ≥ 20 methods for
 * all four unsigned range/progression types via a hand-written relay, following the same
 * pattern established by Phase 17 `DurationSyntax.scala`.
 *
 * ## Why type aliases?
 *
 * Scala 3 / Dotty's classfile reader triggers a cyclic-reference exception when a source
 * file references `kotlin.ranges.ULongProgression` as a receiver type — the compiler
 * follows the class hierarchy through `kotlin.ULong` (a `@JvmInline value class`) and
 * hits a bug. A plain `type` alias goes through a lighter resolution path that avoids
 * the full classfile metadata traversal, so `extension (self: ULongProgressionRelay)`
 * compiles cleanly whereas `extension (self: kotlin.ranges.ULongProgression)` does not.
 * (Confirmed by compile probes in Phase 23 Plan 01 spike; see ULR-RELAY-DECISION.md.)
 *
 * ## Method naming for range types
 *
 * `ULongRange` and `UIntRange` inherit `getStart()`, `getEndInclusive()`, `getEndExclusive()`
 * from `ClosedRange<ULong>`/`ClosedRange<UInt>`, returning `kotlin.ULong`/`kotlin.UInt`
 * (Dotty cyclic-ref on the return type). The mangled equivalents `getStart-s-VKNKU()` etc.
 * return raw `long`/`int` and are safe to use via reflection. To avoid extension-method
 * shadowing (Scala 3 prefers the instance member over an extension with the same name),
 * these are exposed under unique relay names:
 *   - `rawStart()` → `getStart-s-VKNKU`  (Long / Int)
 *   - `rawEndInclusive()` → `getEndInclusive-s-VKNKU`  (Long / Int)
 *   - `rawEndExclusive()` → `getEndExclusive-s-VKNKU`  (Long / Int)
 *   - `containsRaw(value)` → `contains-VKZWuLQ` / `contains-WZ4Q5Ns`  (Boolean)
 *
 * ## Usage
 *
 * {{{
 *   import kotlin.interop.ulr.*
 *   import kotlin.interop.ulr.ULongRangeSyntax.*
 *
 *   val prog: ULongProgressionRelay = /* obtained from Kotlin code */
 *   val rev: ULongProgressionRelay = prog.reversed()
 *   val first: Long = prog.getFirst()          // raw ULong as Long
 *   val isEmpty: Boolean = prog.isEmpty()      // direct instance call
 *
 *   val range: ULongRangeRelay = /* obtained from Kotlin code */
 *   val start: Long = range.rawStart()         // ULong raw start as Long
 *   val inRange: Boolean = range.containsRaw(42L)
 * }}}
 *
 * Zero generator involvement — this file is entirely hand-written and lives under the
 * `runtime` module, making it visible to all consumers.
 *
 * Plugin source diff: 0 lines (Option A — hand-written relay, no CodeGenerator modification).
 * `unsupportedReceiverTypes` (CodeGenerator.scala:33) is unchanged.
 * `problematicReceivers` (CodeGenerator.scala:61-64) remains intact — the relay is
 * complementary to the suppression, not a replacement of it.
 */

// ── Type aliases ─────────────────────────────────────────────────────────────
// These allow source-level naming of the ULR types without triggering the Dotty
// cyclic-reference exception in the classfile reader.
type ULongProgressionRelay = kotlin.ranges.ULongProgression
type UIntProgressionRelay = kotlin.ranges.UIntProgression
type ULongRangeRelay = kotlin.ranges.ULongRange
type UIntRangeRelay = kotlin.ranges.UIntRange

object ULongRangeSyntax:

  // ── Reflected classes (lazy to avoid static-init ordering issues) ─────────────
  private lazy val _ulpCls: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.ranges.ULongProgression")
  private lazy val _uipCls: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.ranges.UIntProgression")
  private lazy val _ulrCls: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.ranges.ULongRange")
  private lazy val _uirCls: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.ranges.UIntRange")
  private lazy val _staticFacade: java.lang.Class[?] =
    java.lang.Class.forName("kotlin.ranges.URangesKt___URangesKt")

  // ── Reflection invocation helpers ─────────────────────────────────────────────

  /** Find a declared method by exact name — handles mangled `-`-containing names. */
  private def findDecl(cls: java.lang.Class[?], name: String): java.lang.reflect.Method =
    val m = cls.getDeclaredMethods
      .find(_.getName == name)
      .getOrElse(throw new NoSuchMethodException(s"${cls.getName}.$name"))
    m.setAccessible(true)
    m

  /** Find a public static method on a class by name and parameter types. */
  private def findStatic(
    cls: java.lang.Class[?],
    name: String,
    paramTypes: java.lang.Class[?]*,
  ): java.lang.reflect.Method =
    val m = cls.getMethod(name, paramTypes*)
    m.setAccessible(true)
    m

  // ── ULongProgression extensions (7 methods) ───────────────────────────────────
  // Methods present on ULongProgression:
  //   getFirst-s-VKNKU → unique relay name getFirst()
  //   getLast-s-VKNKU  → unique relay name getLast()
  //   getStep()        → accessible instance member (Long) — extension is harmless passthrough
  //   reversed()       → static facade URangesKt___URangesKt
  //   step(Long)       → static facade URangesKt___URangesKt
  //   first()          → static facade URangesKt___URangesKt
  //   last()           → static facade URangesKt___URangesKt

  extension (self: ULongProgressionRelay)

    /** Returns the first element of this progression as a raw Long (unsigned ULong value). */
    def getFirst(): Long =
      findDecl(_ulpCls, "getFirst-s-VKNKU")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns the last element of this progression as a raw Long (unsigned ULong value). */
    def getLast(): Long =
      findDecl(_ulpCls, "getLast-s-VKNKU")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns the step of this progression as a Long. */
    def getStep(): Long =
      findDecl(_ulpCls, "getStep")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns this progression reversed. Delegates to `URangesKt___URangesKt.reversed`. */
    def reversed(): ULongProgressionRelay =
      findStatic(_staticFacade, "reversed", _ulpCls)
        .invoke(null, self)
        .asInstanceOf[ULongProgressionRelay]

    /**
     * Returns a progression with the given step value.
     *  Delegates to `URangesKt___URangesKt.step`.
     */
    def step(s: Long): ULongProgressionRelay =
      findStatic(_staticFacade, "step", _ulpCls, classOf[Long])
        .invoke(null, self, s.asInstanceOf[AnyRef])
        .asInstanceOf[ULongProgressionRelay]

    /** Returns the first element (via URangesKt static). Throws NoSuchElementException if empty. */
    def first(): Long =
      findStatic(_staticFacade, "first", _ulpCls)
        .invoke(null, self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns the last element (via URangesKt static). Throws NoSuchElementException if empty. */
    def last(): Long =
      findStatic(_staticFacade, "last", _ulpCls)
        .invoke(null, self)
        .asInstanceOf[java.lang.Long]
        .longValue()

  // ── UIntProgression extensions (7 methods) ────────────────────────────────────

  extension (self: UIntProgressionRelay)

    /** Returns the first element of this progression as a raw Int (unsigned UInt value). */
    def getFirst(): Int =
      findDecl(_uipCls, "getFirst-pVg5ArA")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns the last element of this progression as a raw Int (unsigned UInt value). */
    def getLast(): Int =
      findDecl(_uipCls, "getLast-pVg5ArA")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns the step of this progression as an Int. */
    def getStep(): Int =
      findDecl(_uipCls, "getStep")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns this progression reversed. Delegates to `URangesKt___URangesKt.reversed`. */
    def reversed(): UIntProgressionRelay =
      findStatic(_staticFacade, "reversed", _uipCls)
        .invoke(null, self)
        .asInstanceOf[UIntProgressionRelay]

    /** Returns a progression with the given step value. */
    def step(s: Int): UIntProgressionRelay =
      findStatic(_staticFacade, "step", _uipCls, classOf[Int])
        .invoke(null, self, s.asInstanceOf[AnyRef])
        .asInstanceOf[UIntProgressionRelay]

    /** Returns the first element (via URangesKt static). Throws if empty. */
    def first(): Int =
      findStatic(_staticFacade, "first", _uipCls)
        .invoke(null, self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns the last element (via URangesKt static). Throws if empty. */
    def last(): Int =
      findStatic(_staticFacade, "last", _uipCls)
        .invoke(null, self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

  // ── ULongRange extensions (6 methods) ────────────────────────────────────────
  // ULongRange inherits all ULongProgression methods above, plus adds:
  //   rawStart()         → getStart-s-VKNKU    (safe raw Long; avoids shadow of getStart(): ULong)
  //   rawEndInclusive()  → getEndInclusive-s-VKNKU
  //   rawEndExclusive()  → getEndExclusive-s-VKNKU
  //   containsRaw(Long)  → contains-VKZWuLQ    (safe raw Long; avoids shadow of contains(T))
  // Note: isEmpty() and toString() are inherited public members — no extension needed.

  extension (self: ULongRangeRelay)

    /**
     * Returns the start of this range as a raw Long (unsigned ULong bit pattern).
     *  Named `rawStart` (not `getStart`) to avoid shadowing the inherited `getStart(): ULong`
     *  member from `ClosedRange<ULong>`.
     */
    def rawStart(): Long =
      findDecl(_ulrCls, "getStart-s-VKNKU")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns the end-inclusive of this range as a raw Long (unsigned ULong bit pattern). */
    def rawEndInclusive(): Long =
      findDecl(_ulrCls, "getEndInclusive-s-VKNKU")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns the end-exclusive of this range as a raw Long (unsigned ULong bit pattern). */
    def rawEndExclusive(): Long =
      findDecl(_ulrCls, "getEndExclusive-s-VKNKU")
        .invoke(self)
        .asInstanceOf[java.lang.Long]
        .longValue()

    /** Returns true if this range contains the given raw Long value (unsigned comparison). */
    def containsRaw(value: Long): Boolean =
      findDecl(_ulrCls, "contains-VKZWuLQ")
        .invoke(self, value.asInstanceOf[AnyRef])
        .asInstanceOf[java.lang.Boolean]
        .booleanValue()

    /**
     * Returns this range as a reversed progression.
     *  Delegates via ULongProgressionRelay extension (self IS a ULongProgression).
     */
    def reversed(): ULongProgressionRelay =
      findStatic(_staticFacade, "reversed", _ulpCls)
        .invoke(null, self)
        .asInstanceOf[ULongProgressionRelay]

    /** Returns a progression with the given step. */
    def step(s: Long): ULongProgressionRelay =
      findStatic(_staticFacade, "step", _ulpCls, classOf[Long])
        .invoke(null, self, s.asInstanceOf[AnyRef])
        .asInstanceOf[ULongProgressionRelay]

  // ── UIntRange extensions (6 methods) ─────────────────────────────────────────
  // Mirrors ULongRange pattern for Int-sized values.

  extension (self: UIntRangeRelay)

    /**
     * Returns the start of this range as a raw Int (unsigned UInt bit pattern).
     *  Named `rawStart` (not `getStart`) to avoid shadowing `getStart(): UInt`.
     */
    def rawStart(): Int =
      findDecl(_uirCls, "getStart-pVg5ArA")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns the end-inclusive of this range as a raw Int (unsigned UInt bit pattern). */
    def rawEndInclusive(): Int =
      findDecl(_uirCls, "getEndInclusive-pVg5ArA")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns the end-exclusive of this range as a raw Int (unsigned UInt bit pattern). */
    def rawEndExclusive(): Int =
      findDecl(_uirCls, "getEndExclusive-pVg5ArA")
        .invoke(self)
        .asInstanceOf[java.lang.Integer]
        .intValue()

    /** Returns true if this range contains the given raw Int value (unsigned comparison). */
    def containsRaw(value: Int): Boolean =
      findDecl(_uirCls, "contains-WZ4Q5Ns")
        .invoke(self, value.asInstanceOf[AnyRef])
        .asInstanceOf[java.lang.Boolean]
        .booleanValue()

    /** Returns this range as a reversed progression. */
    def reversed(): UIntProgressionRelay =
      findStatic(_staticFacade, "reversed", _uipCls)
        .invoke(null, self)
        .asInstanceOf[UIntProgressionRelay]

    /** Returns a progression with the given step. */
    def step(s: Int): UIntProgressionRelay =
      findStatic(_staticFacade, "step", _uipCls, classOf[Int])
        .invoke(null, self, s.asInstanceOf[AnyRef])
        .asInstanceOf[UIntProgressionRelay]
