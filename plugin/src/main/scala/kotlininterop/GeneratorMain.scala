package kotlininterop

import java.io.{File, PrintWriter}
import java.security.MessageDigest
import scala.util.Using
import scala.util.control.NonFatal
import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, SourceWriter, WrapperGenerator}
import kotlininterop.tasty.{DivergenceReport, EmitMode, TastyEmitter}

object GeneratorMain:

  def main(args: Array[String]): Unit =
    if args.length < 2 then
      System.err.println("Usage: GeneratorMain <output-dir> <kotlin-jar> [kotlin-jar...]")
      System.exit(1)

    // Phase 41-01 (DUAL-02): single-read of kotlinInteropEmitMode at run entry. No global mutable
    // state; emitMode is passed downstream as a parameter (preserves v2.5 STATE-01..07 invariant).
    // Plan 41-02 introduces the actual branch on emitMode; this plan only wires the read.
    val emitMode = EmitMode.parse(sys.props.get("kotlinInteropEmitMode"))
    System.err.println(s"[kotlin-interop] emit mode: $emitMode")

    val outputDir = File(args(0))
    val jarPaths = args.drop(1).toList

    // ── Cache check: skip if jars unchanged ──────────────────
    val cacheFile = File(outputDir, ".kotlin-interop-cache")
    val currentHash = computeHash(jarPaths)
    if cacheFile.exists() && scala.io.Source.fromFile(cacheFile).mkString.trim == currentHash then
      val existing = outputDir.listFiles().count(f => f.getName.endsWith(".scala"))
      if existing > 0 then
        System.err.println(s"[kotlin-interop] Cache hit - $existing files up to date, skipping generation")
        return

    System.err.println(s"Scanning ${jarPaths.size} jar(s)...")

    // ── Step 1: Read metadata ────────────────────────────────
    val scanResults = jarPaths.map { jar =>
      System.err.println(s"  Reading metadata: ${File(jar).getName}")
      try MetadataReader.scanJarFull(jar)
      catch
        case NonFatal(e) =>
          System.err.println(s"    Error: ${e.getMessage}")
          ScanResult(Nil, Nil)
    }
    val extensions = scanResults.flatMap(_.functions)
    val properties = scanResults.flatMap(_.properties)
    val topLevelFns = scanResults.flatMap(_.topLevelFunctions)
    val inlineClasses = scanResults.flatMap(_.inlineClasses)
    System.err.println(s"  Metadata: ${extensions.size} extension functions, ${properties.size} extension properties, ${topLevelFns.size} top-level inline found")

    // ── Step 1.5: Register inline classes ───────────────────
    if inlineClasses.nonEmpty then
      TypeMapper.registerInlineClasses(inlineClasses)
      BytecodeVerifier.registerInlineClasses(inlineClasses)
    System.err.println(s"  Inline classes: ${inlineClasses.size} detected")

    // ── Step 1.7: Generate wrapper files ────────────────────
    // Collect inline class member functions (-impl suffix, containingClass == receiverType.className)
    // so WrapperGenerator can add reflection-based proxy methods to the companion object.
    // These proxies allow extension bodies to reference `Duration.isFinite-impl(rawValue)` through
    // the Scala companion without the Java class name shadowing issue in sbt single-pass compilation.
    //
    // Phase 31 NULLARG-01..04: also collect contentEquals functions on UArray types from the
    // facade class (UArraysKt___UArraysKt). MetadataReader returns the Kotlin-metadata name
    // "contentEquals" (not the JVM-mangled "contentEquals-kV0jMPg"). We include them keyed by
    // receiverType so generateOpaqueOperatorRelays sees them in allFns for each UArray class.
    // The hardcoded ceqJvmNames table inside generateOpaqueOperatorRelays provides the correct
    // JVM-mangled name for the reflection dispatch body.
    val implMethodsByClass: Map[String, List[KotlinExtensionFunction]] =
      if inlineClasses.nonEmpty then
        val memberFns = extensions
          .filter(fn => fn.name.contains("-") && fn.containingClass == fn.receiverType.className)
          .groupBy(_.containingClass)
        val uArrayCeqFns = extensions
          .filter(fn => fn.name == "contentEquals" && fn.receiverType.className.startsWith("kotlin/U"))
          .groupBy(_.receiverType.className)
        memberFns ++ uArrayCeqFns.map: (cls, fns) =>
          cls -> (memberFns.getOrElse(cls, Nil) ++ fns)
      else Map.empty
    val wrapperResult: WrapperGenerator.WrapperResult =
      if inlineClasses.nonEmpty then WrapperGenerator.generate(inlineClasses, implMethodsByClass)
      else WrapperGenerator.WrapperResult.empty
    val wrapperFiles = wrapperResult.wrapperFiles
    if wrapperFiles.nonEmpty then
      System.err.println(s"  Wrapper files: ${wrapperFiles.size} opaque type wrappers generated")

    // ── Step 2: Verify bytecode ──────────────────────────────
    val staticMethods = jarPaths.flatMap { jar =>
      System.err.println(s"  Verifying bytecode: ${File(jar).getName}")
      try BytecodeVerifier.collectStaticMethods(jar)
      catch
        case NonFatal(e) =>
          System.err.println(s"    Error: ${e.getMessage}")
          Set.empty
    }.toSet
    System.err.println(s"  Bytecode: ${staticMethods.size} public static methods found")

    // ── Step 3: Decompile inline bodies ──────────────────────
    val inlineBodies = jarPaths.flatMap { jar =>
      System.err.println(s"  Decompiling inline bodies: ${File(jar).getName}")
      try InlineDecompiler.decompileJar(jar)
      catch
        case NonFatal(e) =>
          System.err.println(s"    Error: ${e.getMessage}")
          Map.empty
    }.toMap
    val inlineCount = extensions.count(_.isInline)
    val decompiledCount = extensions.count: ext =>
      ext.isInline && inlineBodies.contains((ext.containingClass, ext.name, ext.parameters.size + 1))
    System.err.println(s"  Inline: $inlineCount functions, $decompiledCount decompiled")

    // ── Step 4: Filter to verified ───────────────────────────
    val verificationResult = BytecodeVerifier.verify(
      extensions.filterNot(_.isInline),
      staticMethods,
      conflictingClasses = wrapperResult.conflictingClassProxyObjects.keySet,
    )
    val verifiedNonInline = verificationResult.verified
    val verifiedInline = extensions.filter { ext =>
      ext.isInline && {
        val key = (ext.containingClass, ext.name, ext.parameters.size + 1)
        inlineBodies.get(key).flatMap(InlineDecompiler.generateBody(_, ext)).isDefined
      }
    }
    // Also include reified inline functions — they get ClassTag-based bodies in CodeGenerator
    val verifiedReified = extensions.filter: ext =>
      ext.isInline && ext.typeParameters.exists(_.isReified) && !verifiedInline.contains(ext)

    // ── Step 4b: Hand-template inline functions (Phase 32-02) ─────────
    // sumOf overloads cannot use the inlineBodies path: bytecode method names
    // (sumOfBigDecimal / sumOfBigInteger) don't match Kotlin metadata name "sumOf",
    // so InlineDecompiler.decompileJar registers them under the wrong key. Both
    // overloads also share a single (class, name, paramCount) key — inlineBodies
    // can only store ONE BodyPattern per key. Solution: explicit allowlist of
    // (containingClass, methodName) tuples; CodeGenerator.buildMethodDef has a
    // matching `isSumOfHandTemplate` branch that emits the while-loop fold body
    // and selects BigDecimal.ZERO vs BigInteger.ZERO by fn.returnType.className.
    // See .planning/phases/32-inline-body-decomp-expansion/32-RESEARCH.md
    // and 32-CONTEXT.md (Decisions: sumOf body template) for the locked template.
    val handTemplateFns: List[(String, String)] = List(
      ("kotlin/text/StringsKt___StringsJvmKt", "sumOf"),
    )
    val verifiedHandTemplate = extensions.filter: ext =>
      handTemplateFns.contains((ext.containingClass, ext.name))
    System.err.println(
      s"  Hand-template: ${verifiedHandTemplate.size} functions injected (Phase 32-02 sumOf BigDecimal/BigInteger)",
    )

    // Phase 33: Function2 bridge inline functions — these have JVM statics accepting Function2 params.
    // They cannot use verifiedInline (no InlineDecompiler body decompiled for the transform overload)
    // or verifiedNonInline (BytecodeVerifier.verify skips isInline=true extensions).
    // JVM statics confirmed via javap (see 33-RESEARCH.md "JVM Static Signatures"):
    //   zip(CharSequence, CharSequence, Function2): both 2.1.20 + 2.1.21 statics present.
    //   zipWithNext(CharSequence, Function2): same.
    // Guard: ext.parameters.exists(_.paramType.isFunctionType) selects transform overloads only
    //   (the no-transform zip(CharSequence)/zipWithNext() are already in verifiedNonInline via
    //   BytecodeVerifier — they have no function-type params and isInline has no effect on them).
    val function2BridgeFns: List[(String, String)] = List(
      ("kotlin/text/StringsKt___StringsKt", "zip"), // zip(CharSequence, Function2) — FUNC2-02
      ("kotlin/text/StringsKt___StringsKt", "zipWithNext"), // zipWithNext(Function2) — FUNC2-03
    )
    val verifiedFunction2Bridge = extensions.filter: ext =>
      ext.isInline && function2BridgeFns.contains((ext.containingClass, ext.name)) &&
        ext.parameters.exists(_.paramType.isFunctionType)
    System.err.println(s"  Function2 bridge: ${verifiedFunction2Bridge.size} functions injected (Phase 33 zip + zipWithNext transform overloads)")

    val verified = verifiedNonInline ++ verifiedInline ++ verifiedReified ++ verifiedHandTemplate ++
      verifiedFunction2Bridge
    val verifiedProps = BytecodeVerifier.verifyProperties(properties, staticMethods)
    System.err.println(s"  Verified: ${verified.size} functions (${verifiedInline.size} from decompiled inline), ${verifiedProps.size} properties")
    val receiverTypeCount = verified.map(_.receiverType.className).distinct.size
    System.err.println(s"  Receiver types: $receiverTypeCount distinct types (no whitelist)")

    // ── Step 5: Generate ─────────────────────────────────────
    // Build set of verified top-level methods (public static, accessible)
    val verifiedTopLevel = staticMethods
      .map(m => (m.className, m.methodName, m.paramCount))
    val generationResult = CodeGenerator.generateFilesFull(
      verified,
      verifiedProps,
      topLevelFns,
      wrapperResult = wrapperResult,
      inlineBodies = inlineBodies,
      verifiedTopLevelMethods = verifiedTopLevel,
    )
    val files = generationResult.files
    System.err.println(s"Generated ${files.size} Scala files")

    // ── Step 5b: Compile-test validation ────────────────────
    val cp = System.getProperty("java.class.path")
    val compileResult =
      if wrapperFiles.nonEmpty then
        CompileTestHarness.validateWithWrappers(
          wrapperFiles,
          files,
          cp,
          inlineClasses,
          conflictingClassNames = wrapperResult.conflictingClassProxyObjects.keySet,
        )
      else CompileTestHarness.validate(files, cp)
    compileResult.warning.foreach(w => System.err.println(s"[kotlin-interop] $w"))
    val validatedFiles = compileResult.cleanedFiles

    // Collect compile-test failures as SkipReasons
    val compileTestSkips: List[SkipReason] = compileResult.failures.map(_._3)

    // Phase 41-02 (DUAL-01 + DUAL-04): branch on emitMode after Step 5b validation.
    // - Source: legacy file-write path (unchanged behavior)
    // - Tasty:  capture .tasty + .class via DriverEmissionHarness per file; no .scala files written
    // - Both:   sequential — legacy first, tasty second; print [KETTLE-DUAL-EMIT] divergence summary
    val outputRoot = outputDir.toPath
    // Plan 42-02 (WRAP-02): callbacks injected into TastyEmitter.emitAll. Boundary preservation —
    // tasty/* cannot import legacy.* (NoLegacyImportsFromTastyTest enforces). GeneratorMain (in
    // shared kotlininterop.* package) imports both; bridge the layer here via closures.
    val typeAliasFallback: InlineClassInfo => Option[String] =
      ic => Some(WrapperGenerator.renderTypeAliasFallback(ic))
    val wrapperFileNameFor: InlineClassInfo => String =
      ic => WrapperGenerator.fileNameFor(ic)
    emitMode match
      case EmitMode.Source =>
        SourceWriter.writeAll(outputDir, validatedFiles, compileResult.failures)
      case EmitMode.Tasty =>
        outputDir.mkdirs()
        val tastyResults = TastyEmitter.emitAll(
          files = validatedFiles,
          classpath = cp,
          outputRoot = outputRoot,
          inlineClasses = inlineClasses,
          typeAliasFallback = typeAliasFallback,
          wrapperFileNameFor = wrapperFileNameFor,
        )
        val relocated = relocateCaptures(tastyResults, outputDir)
        val tastyEmitted = tastyResults.count(_.isRight)
        val tastySkipped = tastyResults.size - tastyEmitted
        System.err.println(
          s"[kotlin-interop] TASTy mode: $tastyEmitted emitted, $tastySkipped skipped, ${relocated.size} files relocated to ${outputDir.getAbsolutePath}",
        )
      case EmitMode.Both =>
        SourceWriter.writeAll(outputDir, validatedFiles, compileResult.failures)
        val tastyResults = TastyEmitter.emitAll(
          files = validatedFiles,
          classpath = cp,
          outputRoot = outputRoot,
          inlineClasses = inlineClasses,
          typeAliasFallback = typeAliasFallback,
          wrapperFileNameFor = wrapperFileNameFor,
        )
        val relocated = relocateCaptures(tastyResults, outputDir)
        val report = DivergenceReport.format(
          sourceEmitCount = validatedFiles.size,
          sourceSkips = compileTestSkips,
          tastyResults = tastyResults,
        )
        System.err.println(report)
        System.err.println(
          s"[kotlin-interop] Both mode: ${relocated.size} TASTy files relocated to ${outputDir.getAbsolutePath}",
        )

    // ── Step 6: Data class extractors ──────────────────────
    val dataClasses = jarPaths.flatMap { jar =>
      try DataClassGenerator.scanJar(jar)
      catch case NonFatal(_) => Nil
    }
    val verifiedDataClasses = DataClassGenerator.verifyDataClasses(dataClasses, staticMethods)
    if verifiedDataClasses.nonEmpty then
      val extractorFiles = DataClassGenerator.generate(verifiedDataClasses)
      System.err.println(
        s"Generated ${extractorFiles.size} data class extractor files (${dataClasses.size} data classes)",
      )
      for (fileName, content) <- extractorFiles do writeFile(outputDir, fileName, content)

    // ── Step 7: Sealed class mirrors ──────────────────────────
    val sealedClasses = jarPaths.flatMap { jar =>
      try SealedClassGenerator.scanJar(jar)
      catch case NonFatal(_) => Nil
    }
    if sealedClasses.nonEmpty then
      val mirrorFiles = SealedClassGenerator.generate(sealedClasses)
      System.err.println(s"Generated ${mirrorFiles.size} mirror files (${sealedClasses.size} sealed classes)")
      for (fileName, content) <- mirrorFiles do writeFile(outputDir, fileName, content)

    // ── Step 7b: Conflicting class relay files ─────────────────
    // Generate test-safe relay files in package kotlin.interop for conflicting inline classes
    // (e.g. kotlin.time.Duration). These define extension methods on the underlying type (Long)
    // using embedded reflection, with NO source-level reference to the conflicting package.
    val relayResult: WrapperGenerator.RelayResult =
      if wrapperResult.conflictingClassProxyObjects.nonEmpty then
        WrapperGenerator.generateConflictingRelays(implMethodsByClass, wrapperResult)
      else WrapperGenerator.RelayResult(Map.empty, Nil)
    val relayFiles = relayResult.files
    if relayFiles.nonEmpty then
      System.err.println(s"  Relay files: ${relayFiles.size} conflicting class relay file(s) generated")
      for (fileName, content) <- relayFiles do writeFile(outputDir, fileName, content)

    // ── Step 7c: Opaque-receiver operator relay files (Phase 29) ─────
    // For UArray inline classes (UByteArray/UIntArray/ULongArray/UShortArray), emit a SECOND relay
    // file per class that exposes apply/update extensions on the opaque-wrapper receiver type
    // (e.g. _root_.kotlin.UByteArray) instead of the underlying Array[Byte]. This avoids
    // shadowing the Scala built-in Array[X].apply/update.
    val opaqueOpRelayResult: WrapperGenerator.RelayResult =
      if wrapperResult.conflictingClassProxyObjects.nonEmpty then
        WrapperGenerator.generateOpaqueOperatorRelays(implMethodsByClass, wrapperResult)
      else WrapperGenerator.RelayResult(Map.empty, Nil)
    val opaqueOpRelayFiles = opaqueOpRelayResult.files
    if opaqueOpRelayFiles.nonEmpty then
      System.err.println(s"  Opaque-op relay files: ${opaqueOpRelayFiles.size} UArray operator relay file(s) generated")
      for (fileName, content) <- opaqueOpRelayFiles do writeFile(outputDir, fileName, content)

    // ── Step 8: Auto-import convenience file ───────────────────
    // Export only the most commonly used packages to avoid name clashes
    val coreExports = List(
      "kotlin._ktInterop", // scope functions (let, also, run, apply, takeIf, takeUnless)
      "kotlin.text._ktInterop", // String extensions
      "kotlin.collections._ktInterop", // Collection extensions
      "kotlin.ranges._ktInterop", // Range builders (downTo, until)
      "kotlin.io._ktInterop", // File/IO extensions
    )
    // Add relay object exports for conflicting inline classes (e.g. kotlin.interop._durationInterop)
    // and opaque-receiver operator relay objects (e.g. kotlin.interop._uByteArrayOpsInterop)
    val relayExports = relayResult.relayObjectNames ++ opaqueOpRelayResult.relayObjectNames
    val allExports = coreExports ++ relayExports
    val reexports = allExports.map(pkg => s"  export $pkg.*").mkString("\n")
    val autoImport = s"""// Auto-generated: import kotlin.interop.all.* to get core Kotlin extensions
package kotlin.interop

object all {
$reexports
}
"""
    writeFile(outputDir, "kotlin_interop_all.scala", autoImport)

    // ── Skip report ──────────────────────────────────────────
    val allSkips = generationResult.skippedMethods.map(_._2) ++ verificationResult.ambiguousSkips.map(_._2) ++
      compileTestSkips
    formatSkipReport(allSkips).foreach(msg => System.err.println(s"[kotlin-interop] $msg"))

    // ── Write cache ──────────────────────────────────────────
    writeFile(outputDir, ".kotlin-interop-cache", currentHash)

  private val V2_0_BASELINE = 496

  private[kotlininterop] def formatSkipReport(skips: List[SkipReason]): Option[String] =
    if skips.isEmpty then None
    else
      val (avoidable, inherent) = skips.partition(_.isAvoidable)

      def formatSection(reasons: List[SkipReason]): String =
        reasons
          .groupBy(_.getClass.getSimpleName.stripSuffix("$"))
          .toList
          .sortBy(-_._2.size)
          .map: (category, items) =>
            val examples = items.map(_.exampleName).distinct.take(3).mkString(", ")
            s"  $category: ${items.size} — examples: $examples"
          .mkString("\n")

      val sb = StringBuilder()
      if avoidable.nonEmpty then
        sb.append("━━━ AVOIDABLE SKIPS (target: 0) ━━━\n")
        sb.append(formatSection(avoidable))
        sb.append("\n")
      if inherent.nonEmpty then
        sb.append("━━━ INHERENT SKIPS (documented) ━━━\n")
        sb.append(formatSection(inherent))
        sb.append("\n")

      val avoidableCount = avoidable.size
      val reduction =
        if V2_0_BASELINE > 0 then ((V2_0_BASELINE - avoidableCount).toDouble / V2_0_BASELINE * 100).toInt
        else 0
      sb.append(s"━━━ Avoidable skips: $avoidableCount / Baseline (v2.0): $V2_0_BASELINE / Reduction: $reduction% ━━━")
      Some(sb.toString)

  /**
   * Phase 41-03 (DUAL-03): copy captured .tasty + .class files from each successful Right(tempDir)
   * into outputDir, then delete the temp dirs. Failed (Left) results are skipped — their detail
   * already appears in the divergence-report (Both mode) or the TASTy-mode log line.
   *
   * Returns the list of FILES copied into outputDir (not the temp paths).
   */
  private def relocateCaptures(
    results: Seq[Either[SkipReason, java.nio.file.Path]],
    outputDir: File,
  ): List[File] =
    val copied = scala.collection.mutable.ListBuffer.empty[File]
    results.foreach:
      case Right(tempDir) =>
        if java.nio.file.Files.exists(tempDir) then
          val walker = java.nio.file.Files.walk(tempDir)
          try
            scala.jdk.CollectionConverters
              .IteratorHasAsScala(walker.iterator())
              .asScala
              .filter(java.nio.file.Files.isRegularFile(_))
              .foreach: src =>
                val relName = tempDir.relativize(src).toString
                val dest = File(outputDir, relName)
                Option(dest.getParentFile).foreach(_.mkdirs())
                java.nio.file.Files.copy(
                  src,
                  dest.toPath,
                  java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
                copied += dest
          finally walker.close()
          PathUtil.deleteDirRecursive(tempDir)
      case Left(_) => () // skip; failure already reported elsewhere
    copied.toList

  private def writeFile(dir: File, name: String, content: String): Unit =
    val file = File(dir, name)
    Using.resource(PrintWriter(file)): pw =>
      pw.write(content)
    if name.endsWith(".scala") then System.err.println(s"  Written: $name")

  private def computeHash(jarPaths: List[String]): String =
    val digest = MessageDigest.getInstance("SHA-256")
    jarPaths.sorted.foreach { path =>
      val file = File(path)
      if file.exists() then
        digest.update(file.getAbsolutePath.getBytes)
        digest.update(file.lastModified().toString.getBytes)
        digest.update(file.length().toString.getBytes)
    }
    digest.digest().map("%02x".format(_)).mkString
