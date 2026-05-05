package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

/**
 * Plan 19.1-02 — Avoidable skip fix-in-place verification.
 *
 * Tests that:
 * 1. StringsKt___StringsJvmKt methods with real JVM statics (toSortedSet, max, maxWith, min, minWith)
 *    are NO LONGER skipped after removing the over-broad skipContainingClasses entry.
 * 2. StringsKt___StringsJvmKt inline-only methods: elementAt now GENERATES (Phase 32-01 removed from
 *    missingJvmClassMethods; InlineDecompiler Delegation pattern handles it). sumOf now GENERATES
 *    via hand-template (Phase 32-02): verifiedHandTemplate injection + isSumOfHandTemplate branch.
 * 3. StringsKt__StringsJvmKt (single underscore — dead class) no longer appears in skipContainingClasses.
 * 4. OverloadConflict.isAvoidable is still false (DO-NOT-REOPEN).
 * 5. MissingFacadeMethod isAvoidable stays true; OperatorName reclassified to false (Phase 29); NullableReceiver reclassified to false (Phase 31).
 * 6. DeprecatedRemoved, FacadeReplacedByOrNull isAvoidable stays false (plan 19.1-03 territory).
 *
 * See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
 */
class SkipReasonReductionTest extends munit.FunSuite:

  // ---- helpers ----

  private def extFor(name: String, containingClass: String): KotlinExtensionFunction =
    KotlinExtensionFunction(
      name = name,
      receiverType = KotlinType("kotlin/CharSequence"),
      returnType = KotlinType("kotlin/Any"),
      parameters = Nil,
      containingClass = containingClass,
      facadeClass = None,
    )

  // ---- fix-in-place: real-static methods on StringsKt___StringsJvmKt must generate ----

  test("toSortedSet on StringsKt___StringsJvmKt is no longer skipped (fix-in-place)") {
    val ext = extFor("toSortedSet", "kotlin/text/StringsKt___StringsJvmKt")
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file for toSortedSet")
    val combined = code.values.mkString
    assert(combined.contains("toSortedSet"), s"Expected toSortedSet in generated output, got:\n$combined")
  }

  test("max on StringsKt___StringsJvmKt is no longer skipped (fix-in-place)") {
    val ext = extFor("max", "kotlin/text/StringsKt___StringsJvmKt")
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file for max")
    val combined = code.values.mkString
    assert(combined.contains("def max"), s"Expected def max in generated output, got:\n$combined")
  }

  test("maxWith on StringsKt___StringsJvmKt is no longer skipped (fix-in-place)") {
    val ext = extFor("maxWith", "kotlin/text/StringsKt___StringsJvmKt")
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file for maxWith")
    val combined = code.values.mkString
    assert(combined.contains("maxWith"), s"Expected maxWith in generated output, got:\n$combined")
  }

  test("min on StringsKt___StringsJvmKt is no longer skipped (fix-in-place)") {
    val ext = extFor("min", "kotlin/text/StringsKt___StringsJvmKt")
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file for min")
    val combined = code.values.mkString
    assert(combined.contains("def min"), s"Expected def min in generated output, got:\n$combined")
  }

  test("minWith on StringsKt___StringsJvmKt is no longer skipped (fix-in-place)") {
    val ext = extFor("minWith", "kotlin/text/StringsKt___StringsJvmKt")
    val code = CodeGenerator.generateFiles(List(ext))
    assert(code.nonEmpty, "Should generate at least one file for minWith")
    val combined = code.values.mkString
    assert(combined.contains("minWith"), s"Expected minWith in generated output, got:\n$combined")
  }

  // ---- inline-only methods on StringsKt___StringsJvmKt: Phase 32 changes elementAt to generated ----

  test("elementAt on StringsKt___StringsJvmKt now generates via InlineDecompiler (Phase 32-01 fix-in-place)") {
    // Phase 32-01 removed elementAt from missingJvmClassMethods — it now generates via InlineDecompiler
    // Delegation pattern (self.charAt(index)). Without inlineBodies, fallback body is emitted; the full
    // pipeline (with inlineBodies from decompileJar) emits the decompiled body. See MilestoneGateTest GATE-01d.
    val ext = extFor("elementAt", "kotlin/text/StringsKt___StringsJvmKt")
    val genResult = CodeGenerator.generateFilesFull(List(ext), Nil)
    val combined = genResult.files.values.mkString
    assert(
      combined.contains("def elementAt"),
      s"elementAt should generate (Phase 32-01 removed from missingJvmClassMethods), got:\n$combined",
    )
    // Should NOT be in skip list
    val skipped = genResult.skippedMethods
    val elementAtSkip = skipped.find(_._1.name == "elementAt")
    assert(
      elementAtSkip.isEmpty,
      s"elementAt must NOT be skipped after Phase 32-01 removal — was: ${elementAtSkip.map(_._2)}",
    )
    // Must NOT be MissingFacadeClass (guards against regression to the old skipContainingClasses behavior)
    elementAtSkip.foreach: (_, reason) =>
      assert(
        !reason.isInstanceOf[SkipReason.MissingFacadeClass],
        s"elementAt must NOT be MissingFacadeClass: $reason",
      )
  }

  test("sumOf on StringsKt___StringsJvmKt generates via hand-template (Phase 32-02 — no longer MissingFacadeMethod)") {
    // Phase 32-02 removed sumOf from missingJvmClassMethods and added isSumOfHandTemplate branch in
    // buildMethodDef. sumOf now generates with the while-loop hand-template body (BigDecimal.ZERO default).
    // See 32-RESEARCH.md Pitfall 1 (bytecode name mismatch) + CONTEXT.md locked body template.
    val ext = extFor("sumOf", "kotlin/text/StringsKt___StringsJvmKt")
    val genResult = CodeGenerator.generateFilesFull(List(ext), Nil)
    val combined = genResult.files.values.mkString
    assert(
      combined.contains("def sumOf"),
      s"sumOf must generate after Phase 32-02 hand-template injection, got:\n$combined",
    )
    val sumOfSkip = genResult.skippedMethods.find(_._1.name == "sumOf")
    assert(sumOfSkip.isEmpty, s"sumOf must NOT be skipped after Phase 32-02 removal, was: ${sumOfSkip.map(_._2)}")
  }

  // ---- dead entry: StringsKt__StringsJvmKt (single underscore) no longer blocks extension generation ----

  test("single-underscore StringsKt__StringsJvmKt is no longer in skipContainingClasses (dead-code removal)") {
    // A hypothetical method on the single-underscore class must not produce MissingFacadeClass
    // (because the class doesn't exist in the jar — removing the entry means the pipeline
    // simply does not encounter any extension from that class, so this is a guard that the
    // entry won't cause a MissingFacadeClass skip if somehow encountered).
    val ext = extFor("someMethod", "kotlin/text/StringsKt__StringsJvmKt")
    val genResult = CodeGenerator.generateFilesFull(List(ext), Nil)
    val skipped = genResult.skippedMethods
    val singleUnderscoreSkip = skipped.find(_._1.containingClass == "kotlin/text/StringsKt__StringsJvmKt")
    // If skipped, it should NOT be due to MissingFacadeClass from the dead skipContainingClasses entry
    singleUnderscoreSkip.foreach: (_, reason) =>
      assert(
        !reason.isInstanceOf[SkipReason.MissingFacadeClass],
        s"StringsKt__StringsJvmKt (single underscore) must not skip via MissingFacadeClass after dead entry removal. Got: $reason",
      )
  }

  // ---- isAvoidable invariants: DO-NOT-REOPEN + 19.1-03 territory ----

  test("OverloadConflict.isAvoidable is false (DO-NOT-REOPEN)") {
    val r: SkipReason = SkipReason.OverloadConflict("someMethod")
    assert(!r.isAvoidable, "OverloadConflict must remain non-avoidable (Phase 15-02 classification)")
  }

  test("DeprecatedRemoved.isAvoidable is true (plan 19.1-03: emitted as @deprecated redirects — flip applied)") {
    // Plan 19.1-03: flipped isAvoidable from false to true. Cases with a replacement are emitted as
    // @deprecated extension methods, so they are no longer inherent skips.
    val r: SkipReason = SkipReason.DeprecatedRemoved("cls", "method", "1.7", Some("methodOrNull"))
    assert(r.isAvoidable, "DeprecatedRemoved must be true after plan 19.1-03 flip")
  }

  test("FacadeReplacedByOrNull.isAvoidable is true (plan 19.1-03: emitted as @deprecated redirects — flip applied)") {
    // Plan 19.1-03: flipped isAvoidable from false to true. Cases are emitted as @deprecated extensions.
    val r: SkipReason = SkipReason.FacadeReplacedByOrNull("cls", "method", "methodOrNull")
    assert(r.isAvoidable, "FacadeReplacedByOrNull must be true after plan 19.1-03 flip")
  }

  test("NullableReceiver.isAvoidable is false (Phase 31: all 16 cases closed — 10 runtime shim + 4 UArray relay + 2 CharSequence emit)") {
    val r: SkipReason = SkipReason.NullableReceiver("contentEquals")
    assert(
      !r.isAvoidable,
      "NullableReceiver must be inherent (Phase 31 closed all 16 cases; isAvoidable flipped in Plan 31-03)",
    )
  }

  test("OperatorName.isAvoidable is false (Phase 29: all 13 UArray+Arrow cases handled by WrapperGenerator relay)") {
    val r: SkipReason = SkipReason.OperatorName("get-impl")
    assert(!r.isAvoidable, "OperatorName must be inherent (Phase 29 closed all 13 cases via WrapperGenerator relay)")
  }

  test("MissingFacadeMethod.isAvoidable is false (Phase 33 closed all production-scope cases via Function2 bridge + InlineDecompiler)") {
    val r: SkipReason = SkipReason.MissingFacadeMethod("kotlin/text/StringsKt___StringsKt", "zip", "reason")
    assert(
      !r.isAvoidable,
      "MissingFacadeMethod must be inherent (Phase 33: zip/zipWithNext closed via Function2 bridge; inputStream/elementAt/sumOf closed via InlineDecompiler in Phase 32)",
    )
  }

  test("MissingFacadeClass.isAvoidable is true (whole-category flip NOT applied in 19.1-02)") {
    val r: SkipReason = SkipReason.MissingFacadeClass("someClass", "reason")
    assert(r.isAvoidable, "MissingFacadeClass must stay avoidable (no whole-category flip per investigation)")
  }
