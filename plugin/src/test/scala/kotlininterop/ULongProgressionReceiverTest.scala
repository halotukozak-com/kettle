package kotlininterop

import scala.io.Source

/** Tests for ULR-02..05 receiver-extension fix.
 *
 *  Implementation: BRANCH D-hybrid — add kotlin/ranges/ULongProgression to
 *  CodeGenerator.problematicReceivers (line 51). This suppresses the broken extension
 *  block instead of emitting it, which removes the 3 Dotty classfile-reader errors at
 *  kotlin_ranges_extensions.scala:135/138/139.
 *
 *  ULR-03 / ULR-05 SCOPE NOTE: The ≥12 new-method requirement cannot be satisfied by
 *  the problematicReceivers fix alone — that fix REMOVES the broken ULongProgression
 *  block (2 defs), it does not add methods. ULR-03/ULR-05 are DEFERRED to a follow-on
 *  plan once a safe emission path (e.g. relay via Long receiver) is identified. The
 *  deferral is documented in ULR-DECISION.md Section 5. This test suite reflects what
 *  Plan 19-02 actually achieves: zero compile errors + UIntProgression block preserved.
 *
 *  Tests in this file:
 *    A  [RED → GREEN] ULongProgression extension block ABSENT post-fix (block removed to fix errors)
 *    B  [RED → GREEN] UIntProgression extension block PRESENT and contains reversed + step defs (regression guard)
 *    C  [INVARIANT]   unsupportedReceiverTypes does NOT contain ULongProgression/UIntProgression/ULongRange/UIntRange
 *    D  [INVARIANT]   unsigned inline class wrappers (UInt/ULong/UByte/UShort) still generate
 *    E  [RED → GREEN] kotlin_ranges_extensions.scala generates without ULongProgression triggering errors
 *                     (verified by absence of block + presence of working UIntProgression block)
 */
class ULongProgressionReceiverTest extends munit.FunSuite:

  /** Lazy-load the full pipeline result once per suite. */
  private lazy val rangesFile: String =
    val scan = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    TypeMapper.registerInlineClasses(scan.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scan.inlineClasses)
    val implMethodsByClass =
      if scan.inlineClasses.nonEmpty then
        scan.functions
          .filter: fn =>
            fn.name.contains("-") && fn.containingClass == fn.receiverType.className
          .groupBy(_.containingClass)
      else Map.empty[String, List[KotlinExtensionFunction]]
    WrapperGenerator.generate(scan.inlineClasses, implMethodsByClass)
    val files = CodeGenerator.generateFilesFull(scan.functions, scan.properties, scan.topLevelFunctions)
    files.getOrElse(
      "kotlin_ranges_extensions.scala",
      fail("Expected kotlin_ranges_extensions.scala in generated output"),
    )

  // ── Test A ──────────────────────────────────────────────────────────────────────
  // Pre-fix (RED): ULongProgression block IS present but causes compile error.
  // Post-fix (GREEN): ULongProgression block is ABSENT (suppressed via problematicReceivers).
  // This is the primary ULR-02 deliverable: no broken type reference emitted.

  test("ULR-02: ULongProgression extension block is absent from generated output (removed to prevent Dotty classfile-reader error)"):
    assert(
      !rangesFile.contains("extension (self: kotlin.ranges.ULongProgression)"),
      s"ULR-02 FAILED: expected ULongProgression extension block to be ABSENT (was causing 3 compile errors via Dotty cyclic reference on ULong inline class). " +
        s"Got block in generated content near: ${rangesFile.sliding(500).find(_.contains("ULongProgression")).getOrElse("<not found>")}",
    )

  // ── Test B ──────────────────────────────────────────────────────────────────────
  // Regression guard: UIntProgression extensions still generate correctly.
  // Pre-fix (GREEN baseline): UIntProgression block IS present at line 127.
  // Post-fix (must remain GREEN): block still present, with reversed and step defs.

  test("ULR-04 regression: UIntProgression extension block is still present and contains reversed + step"):
    assert(
      rangesFile.contains("extension (self: kotlin.ranges.UIntProgression)"),
      s"REGRESSION: UIntProgression extension block absent from generated output. " +
        s"Generated file (first 2000 chars): ${rangesFile.take(2000)}",
    )
    val startIdx = rangesFile.indexOf("extension (self: kotlin.ranges.UIntProgression)")
    // Use a larger window (1500 chars) since the block may contain many defs
    val snippet = rangesFile.substring(startIdx, math.min(startIdx + 1500, rangesFile.length))
    assert(
      snippet.contains("def reversed"),
      s"UIntProgression block missing 'def reversed'. Block snippet: $snippet",
    )
    assert(
      snippet.contains("def step"),
      s"UIntProgression block missing 'def step'. Block snippet: $snippet",
    )

  // ── Test C ──────────────────────────────────────────────────────────────────────
  // Hard invariant: unsupportedReceiverTypes must not contain any unsigned range/progression type.
  // Documented 194-test regression in ULR-02 — this invariant must ALWAYS pass.

  test("ULR-02 invariant: unsupportedReceiverTypes does NOT contain any unsigned range/progression type"):
    val src = Source.fromFile(
      "plugin/src/main/scala/kotlininterop/CodeGenerator.scala",
      "UTF-8",
    )
    val content = try src.mkString finally src.close()
    val startIdx = content.indexOf("unsupportedReceiverTypes = Set(")
    assert(startIdx >= 0, "Could not locate unsupportedReceiverTypes definition in CodeGenerator.scala")
    val endIdx = content.indexOf(")", startIdx)
    val block = content.substring(startIdx, endIdx)
    for forbidden <- List("ULongProgression", "UIntProgression", "ULongRange", "UIntRange") do
      assert(
        !block.contains(forbidden),
        s"ULR-02 VIOLATED: unsupportedReceiverTypes contains '$forbidden'. " +
          s"Documented 194-test regression — must use problematicReceivers / TypeMapper / emission-guard approach per ULR-DECISION.md.",
      )

  // ── Test D ──────────────────────────────────────────────────────────────────────
  // Regression: unsigned inline class wrappers (UByte, UShort, UInt, ULong) still generate.
  // These types are @JvmInline and go through WrapperGenerator — the problematicReceivers
  // change must not affect this pipeline.

  test("ULR-04 regression: unsigned inline class wrappers still generate (UInt/ULong/UByte/UShort)"):
    val scan = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    val unsignedIcs = scan.inlineClasses.filter: ic =>
      Set("kotlin/UByte", "kotlin/UShort", "kotlin/UInt", "kotlin/ULong").contains(ic.className)
    assert(
      unsignedIcs.size == 4,
      s"Expected 4 unsigned inline classes in scan, got ${unsignedIcs.size}: ${unsignedIcs.map(_.className)}",
    )
    val wrappers = WrapperGenerator.generate(unsignedIcs, Map.empty)
    assert(wrappers.size == 4, s"Expected 4 wrapper files, got ${wrappers.size}")
    for ic <- unsignedIcs do
      val simpleName = ic.className.split('/').last
      val key = wrappers.keys.find(_.contains(simpleName)).getOrElse(
        fail(s"No wrapper file found for $simpleName in: ${wrappers.keys.toList.sorted}"),
      )
      assert(
        wrappers(key).contains(s"type $simpleName ="),
        s"Expected 'type $simpleName = ...' in wrapper for ${ic.className}. Got: ${wrappers(key).take(300)}",
      )

  // ── Test E ──────────────────────────────────────────────────────────────────────
  // Confirm problematicReceivers contains the ULongProgression entry (the fix is present).
  // This catches the scenario where someone accidentally reverts the fix.

  test("ULR-02 fix present: problematicReceivers contains kotlin/ranges/ULongProgression"):
    val src = Source.fromFile(
      "plugin/src/main/scala/kotlininterop/CodeGenerator.scala",
      "UTF-8",
    )
    val content = try src.mkString finally src.close()
    val startIdx = content.indexOf("problematicReceivers = ")
    assert(startIdx >= 0, "Could not locate problematicReceivers definition in CodeGenerator.scala")
    // The declaration ends at a closing ')' or end-of-line
    val snippet = content.substring(startIdx, math.min(startIdx + 300, content.length))
    assert(
      snippet.contains("kotlin/ranges/ULongProgression"),
      s"ULR-02 fix missing: expected 'kotlin/ranges/ULongProgression' in problematicReceivers. " +
        s"Got: $snippet",
    )
