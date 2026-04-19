package kotlininterop

class ULongProgressionClassfileProbeTest extends munit.FunSuite:

  /** Probe a fully-qualified JVM class name via reflection.
   *  Returns (loadable, declaredMethodCount, errorDescription).
   *  This is a JVM-level runtime probe — distinct from the Scala 3 Dotty compile-time
   *  classfile reader. Success here means the class is present on the JVM classpath;
   *  it says nothing about whether the Scala 3 compiler can reference the type by name.
   */
  private def probe(fqn: String): (Boolean, Option[Int], Option[String]) =
    try
      val cls = Class.forName(fqn)
      (true, Some(cls.getDeclaredMethods.length), None)
    catch
      case t: Throwable => (false, None, Some(s"${t.getClass.getSimpleName}: ${t.getMessage}"))

  // ── Test 1: Positive control — must PASS or the probe infrastructure is broken ────────────

  test("ULR-01 PROBE: positive control — kotlin.ranges.IntProgression loads via Class.forName"):
    val (ok, methods, err) = probe("kotlin.ranges.IntProgression")
    assert(ok, s"Positive control failed — IntProgression did not load: $err")
    assert(methods.exists(_ >= 1), s"Expected >=1 declared method on IntProgression, got $methods")
    println(s"IntProgression: ok=$ok, methods=${methods.get}")

  // ── Test 2: UIntProgression — currently compiles in generated kotlin_ranges_extensions.scala ─

  test("ULR-01 PROBE: kotlin.ranges.UIntProgression (currently compiles in generated source at line 127)"):
    val (ok, methods, err) = probe("kotlin.ranges.UIntProgression")
    println(s"UIntProgression: ok=$ok, methods=$methods, err=$err")
    // DIAGNOSTIC only — records JVM loadability; compile-time outcome is separate.
    // Result is cited verbatim in ULR-DECISION.md Section 2.

  // ── Test 3: ULongProgression — currently fails compile at lines 135/138/139 ───────────────

  test("ULR-01 PROBE: kotlin.ranges.ULongProgression (Plan 19 target — currently fails compile at lines 135/138/139)"):
    val (ok, methods, err) = probe("kotlin.ranges.ULongProgression")
    println(s"ULongProgression: ok=$ok, methods=$methods, err=$err")
    // DIAGNOSTIC only — no invariant asserted.
    // The KEY QUESTION: does Class.forName succeed (runtime) even though Scala 3 compiler
    // fails at compile time? The answer distinguishes "missing from classpath" from
    // "Dotty classfile reader parse failure on ULong inline-class metadata".

  // ── Test 4: UIntRange ────────────────────────────────────────────────────────────────────

  test("ULR-01 PROBE: kotlin.ranges.UIntRange"):
    val (ok, methods, err) = probe("kotlin.ranges.UIntRange")
    println(s"UIntRange: ok=$ok, methods=$methods, err=$err")
    // DIAGNOSTIC only — records method count for ULR-DECISION.md comparison.

  // ── Test 5: ULongRange ───────────────────────────────────────────────────────────────────

  test("ULR-01 PROBE: kotlin.ranges.ULongRange"):
    val (ok, methods, err) = probe("kotlin.ranges.ULongRange")
    println(s"ULongRange: ok=$ok, methods=$methods, err=$err")
    // DIAGNOSTIC only.

  // ── Test 6: MetadataReader invariant — confirms scan sees ULong and UInt inline classes ──

  test("ULR-01 PROBE: MetadataReader.scanJarFull sees ULong and UInt inline classes"):
    val result = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    val names = result.inlineClasses.map(_.className).toSet
    assert(
      names.contains("kotlin/ULong"),
      s"Expected kotlin/ULong in inlineClasses, got: ${names.filter(_.startsWith("kotlin/U")).toList.sorted}",
    )
    assert(
      names.contains("kotlin/UInt"),
      s"Expected kotlin/UInt in inlineClasses, got: ${names.filter(_.startsWith("kotlin/U")).toList.sorted}",
    )
    // Key negative: ULongProgression and ULongRange are NOT in inlineClasses — they are regular classes.
    assert(
      !names.contains("kotlin/ranges/ULongProgression"),
      "ULongProgression should NOT be in inlineClasses (it is a regular class, not @JvmInline)",
    )
    assert(
      !names.contains("kotlin/ranges/UIntProgression"),
      "UIntProgression should NOT be in inlineClasses (it is a regular class, not @JvmInline)",
    )
    val uTypes = names.filter(_.startsWith("kotlin/U")).toList.sorted
    println(s"Inline classes containing 'U': $uTypes")
    println(s"Total inline classes: ${names.size}")
