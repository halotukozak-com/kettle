package kotlininterop

import scala.meta.*

class ComparisonConditionalIntegrationTest extends munit.FunSuite:

  test("decompileJar detects ComparisonConditional patterns in kotlin-stdlib"):
    val inlineBodies = InlineDecompiler.decompileJar(TestUtils.kotlinStdlibJar)
    val compCond = inlineBodies.filter:
      case (_, _: InlineDecompiler.BodyPattern.ComparisonConditional) => true
      case _                                                           => false
    println(s"ComparisonConditional patterns detected: ${compCond.size}")
    val examples = compCond.keys.take(5).toList
    println(s"Examples: $examples")
    assert(
      compCond.size >= 10,
      s"Expected at least 10 ComparisonConditional patterns, found ${compCond.size}",
    )

  test("ComparisonConditional bodies generate valid Scala terms"):
    val inlineBodies = InlineDecompiler.decompileJar(TestUtils.kotlinStdlibJar)
    val scanResult   = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    var generated    = 0
    var examples     = List.empty[String]
    for ext <- scanResult.functions do
      val key = (ext.containingClass, ext.name, ext.parameters.size + 1)
      inlineBodies.get(key) match
        case Some(pattern: InlineDecompiler.BodyPattern.ComparisonConditional) =>
          InlineDecompiler.generateBody(pattern, ext) match
            case Some(term) =>
              generated += 1
              if examples.size < 3 then examples = examples :+ s"${ext.name}: ${term.syntax}"
            case None => ()
        case _ => ()
    println(s"ComparisonConditional bodies generated: $generated")
    println(s"Examples: $examples")
    assert(
      generated >= 5,
      s"Expected at least 5 successfully generated ComparisonConditional bodies, found $generated",
    )

  test("comparison conditional decompilation increases verified inline count"):
    val scanResult = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val inlineBodies = InlineDecompiler.decompileJar(TestUtils.kotlinStdlibJar)

    val verifiedInline = scanResult.functions.filter: ext =>
      ext.isInline &&
        (inlineBodies
          .get((ext.containingClass, ext.name, ext.parameters.size + 1))
          .flatMap(InlineDecompiler.generateBody(_, ext))
          .isDefined)

    val inlineBodiesNoComp = inlineBodies.filter:
      case (_, _: InlineDecompiler.BodyPattern.ComparisonConditional) => false
      case _                                                           => true

    val verifiedInlineNoComp = scanResult.functions.filter: ext =>
      ext.isInline &&
        (inlineBodiesNoComp
          .get((ext.containingClass, ext.name, ext.parameters.size + 1))
          .flatMap(InlineDecompiler.generateBody(_, ext))
          .isDefined)

    val delta = verifiedInline.size - verifiedInlineNoComp.size
    println(
      s"Verified inline with ComparisonConditional: ${verifiedInline.size}, without: ${verifiedInlineNoComp.size}, delta: $delta",
    )
    // Research projected ~16 ComparisonConditional patterns in kotlin-stdlib.
    // Delta floor of 10 is calibrated conservatively — adjust after first empirical run.
    assert(
      delta >= 10,
      s"Expected comparison conditional decompilation to add >= 10 verified inline methods, actual delta: $delta",
    )

  test("generated ComparisonConditional terms produce valid Scala syntax"):
    val inlineBodies = InlineDecompiler.decompileJar(TestUtils.kotlinStdlibJar)
    val scanResult   = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    var checked      = 0
    var malformed    = List.empty[String]
    for ext <- scanResult.functions do
      val key = (ext.containingClass, ext.name, ext.parameters.size + 1)
      inlineBodies.get(key) match
        case Some(pattern: InlineDecompiler.BodyPattern.ComparisonConditional) =>
          InlineDecompiler.generateBody(pattern, ext) match
            case Some(term) =>
              checked += 1
              val reparsed = term.syntax.parse[Term]
              if reparsed.isInstanceOf[scala.meta.parsers.Parsed.Error] then
                malformed = malformed :+ s"${ext.name}: ${term.syntax}"
            case None => ()
        case _ => ()
    println(s"ComparisonConditional terms checked: $checked, malformed: ${malformed.size}")
    if malformed.nonEmpty then println(s"Malformed examples: ${malformed.take(3)}")
    assert(
      malformed.isEmpty,
      s"Expected all generated ComparisonConditional terms to re-parse cleanly, ${malformed.size} failed: ${malformed.take(3)}",
    )
