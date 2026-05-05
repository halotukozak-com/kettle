package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}
import scala.io.Source

/**
 * Tests for ULR-02 receiver-extension fix (BRANCH D-hybrid).
 *
 *  Implementation: add kotlin/ranges/ULongProgression AND kotlin/ranges/UIntProgression
 *  to CodeGenerator.problematicReceivers. Both types trigger Dotty compile-time cyclic
 *  reference exceptions: ULongProgression via kotlin.ULong (@JvmInline), UIntProgression
 *  via kotlin.UInt (@JvmInline). On a clean compile both fail. The initial fix suppressed
 *  only ULongProgression (which unmasked UIntProgression), so both must be suppressed.
 *
 *  ULR-03 / ULR-05 SCOPE NOTE (DEFERRED): The ≥12 new-method requirement cannot be
 *  satisfied by the problematicReceivers fix — that fix SUPPRESSES the broken blocks,
 *  it does not add new methods. All 4 unsigned range/progression receiver blocks
 *  (ULongProgression, UIntProgression, ULongRange, UIntRange) are either suppressed or
 *  never generated. ULR-03/ULR-05 are DEFERRED to a follow-on plan pending a safe relay
 *  emission path. See ULR-DECISION.md Section 5 for deferral rationale.
 *
 *  What Plan 19-02 achieves: 0 compile errors (was 3) via targeted suppression.
 *
 *  Tests in this file:
 *    A  [RED → GREEN] ULongProgression extension block ABSENT (suppressed via problematicReceivers)
 *    B  [RED → GREEN] UIntProgression extension block ABSENT (also suppressed — clean compile reveals same failure)
 *    C  [INVARIANT]   unsupportedReceiverTypes does NOT contain ULongProgression/UIntProgression
 *    D  [INVARIANT]   unsigned inline class wrappers (UInt/ULong/UByte/UShort) still generate
 *    E  [RED → GREEN] problematicReceivers contains both suppressed types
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
    val genResult = CodeGenerator.generateFilesFull(scan.functions, scan.properties, scan.topLevelFunctions)
    genResult.files.getOrElse(
      "kotlin_ranges_extensions.scala",
      fail("Expected kotlin_ranges_extensions.scala in generated output"),
    )

  // ── Test A ──────────────────────────────────────────────────────────────────────
  // Pre-fix (RED): ULongProgression block IS emitted but causes compile error.
  // Post-fix (GREEN): ULongProgression block is ABSENT (suppressed via problematicReceivers).

  test(
    "ULR-02: ULongProgression extension block is absent (suppressed to prevent Dotty cyclic-reference compile error)",
  ):
    assert(
      !rangesFile.contains("extension (self: kotlin.ranges.ULongProgression)"),
      s"ULR-02 FAILED: expected ULongProgression extension block to be ABSENT. " +
        s"Dotty classfile reader fails on ULongProgression via kotlin.ULong (cyclic reference). " +
        s"Context: ${rangesFile.sliding(500).find(_.contains("ULongProgression")).getOrElse("<not found>")}",
    )

  // ── Test B ──────────────────────────────────────────────────────────────────────
  // Clean-compile revealed UIntProgression ALSO fails (cyclic via kotlin.UInt).
  // Post-fix (GREEN): UIntProgression block is also ABSENT (suppressed via problematicReceivers).

  test(
    "ULR-02: UIntProgression extension block is absent (also fails Dotty cyclic-reference — clean compile reveals UInt cyclic, same as ULong)",
  ):
    assert(
      !rangesFile.contains("extension (self: kotlin.ranges.UIntProgression)"),
      s"ULR-02 FAILED: expected UIntProgression extension block to be ABSENT. " +
        s"Dotty classfile reader fails on UIntProgression via kotlin.UInt (cyclic reference) on clean compile. " +
        s"Context: ${rangesFile.sliding(500).find(_.contains("UIntProgression")).getOrElse("<not found>")}",
    )

  // ── Test C ──────────────────────────────────────────────────────────────────────
  // Hard invariant: unsupportedReceiverTypes must not contain unsigned range/progression types.
  // Documented 194-test regression in ULR-02 — this invariant must ALWAYS pass.

  test("ULR-02 invariant: unsupportedReceiverTypes does NOT contain any unsigned range/progression type"):
    val src = Source.fromFile(
      "plugin/src/main/scala/kotlininterop/legacy/CodeGenerator.scala",
      "UTF-8",
    )
    val content =
      try src.mkString
      finally src.close()
    val startIdx = content.indexOf("unsupportedReceiverTypes = Set(")
    assert(startIdx >= 0, "Could not locate unsupportedReceiverTypes definition in CodeGenerator.scala")
    val endIdx = content.indexOf(")", startIdx)
    val block = content.substring(startIdx, endIdx)
    for forbidden <- List("ULongProgression", "UIntProgression", "ULongRange", "UIntRange") do
      assert(
        !block.contains(forbidden),
        s"ULR-02 VIOLATED: unsupportedReceiverTypes contains '$forbidden'. " +
          s"Documented 194-test regression — must use problematicReceivers per ULR-DECISION.md.",
      )

  // ── Test D ──────────────────────────────────────────────────────────────────────
  // Regression: unsigned inline class wrappers (UByte, UShort, UInt, ULong) still generate.
  // These types are @JvmInline and go through WrapperGenerator — problematicReceivers
  // affects extension RECEIVERS only, not inline class wrapper generation.

  test("ULR-04 regression: unsigned inline class wrappers still generate (UInt/ULong/UByte/UShort)"):
    val scan = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    val unsignedIcs = scan.inlineClasses.filter: ic =>
      Set("kotlin/UByte", "kotlin/UShort", "kotlin/UInt", "kotlin/ULong").contains(ic.className)
    assert(
      unsignedIcs.size == 4,
      s"Expected 4 unsigned inline classes in scan, got ${unsignedIcs.size}: ${unsignedIcs.map(_.className)}",
    )
    val wrapperResult = WrapperGenerator.generate(unsignedIcs, Map.empty)
    val wrappers = wrapperResult.wrapperFiles
    assert(wrappers.size == 4, s"Expected 4 wrapper files, got ${wrappers.size}")
    for ic <- unsignedIcs do
      val simpleName = ic.className.split('/').last
      val key = wrappers.keys
        .find(_.contains(simpleName))
        .getOrElse(
          fail(s"No wrapper file found for $simpleName in: ${wrappers.keys.toList.sorted}"),
        )
      assert(
        wrappers(key).contains(s"type $simpleName ="),
        s"Expected 'type $simpleName = ...' in wrapper for ${ic.className}. Got: ${wrappers(key).take(300)}",
      )

  // ── Test E ──────────────────────────────────────────────────────────────────────
  // Confirm both suppressed types are present in problematicReceivers.
  // Catches accidental reversion of the fix.

  test("ULR-02 fix present: problematicReceivers contains both ULongProgression and UIntProgression"):
    val src = Source.fromFile(
      "plugin/src/main/scala/kotlininterop/legacy/CodeGenerator.scala",
      "UTF-8",
    )
    val content =
      try src.mkString
      finally src.close()
    val startIdx = content.indexOf("problematicReceivers = ")
    assert(startIdx >= 0, "Could not locate problematicReceivers definition in CodeGenerator.scala")
    val snippet = content.substring(startIdx, math.min(startIdx + 400, content.length))
    assert(
      snippet.contains("kotlin/ranges/ULongProgression"),
      s"ULR-02 fix missing: 'kotlin/ranges/ULongProgression' not in problematicReceivers. Got: $snippet",
    )
    assert(
      snippet.contains("kotlin/ranges/UIntProgression"),
      s"ULR-02 fix missing: 'kotlin/ranges/UIntProgression' not in problematicReceivers. Got: $snippet",
    )
