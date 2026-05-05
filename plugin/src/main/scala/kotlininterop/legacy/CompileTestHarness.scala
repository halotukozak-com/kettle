package kotlininterop.legacy

import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{Diagnostic, SimpleReporter}
import kotlininterop.*
import scala.meta.*
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*
import scala.util.control.NonFatal

/**
 * Result of a compile-test validation pass.
 *
 * @param cleanedFiles The generated files after removing any defs that failed compilation.
 * @param failures     Each entry is (fileName, defName, SkipReason.CompileTestFailure(errorMessage)).
 * @param warning      Set if the compile-test infrastructure itself failed (ICE, missing driver, etc.).
 *                     In that case cleanedFiles == the original files passed in.
 */
case class CompileTestResult(
  cleanedFiles: Map[String, String],
  failures: List[(String, String, SkipReason)],
  warning: Option[String],
)

object CompileTestHarness:

  given Dialect = dialects.Scala3

  /**
   * Validate the generated Scala source files by invoking the Scala 3 compiler.
   *
   * - If `kettle.compileTest` system property is `"false"`, returns the original files
   *   unchanged without invoking the compiler.
   * - On infrastructure failure (ICE, Throwable from Driver), returns original files with
   *   a warning message.
   * - On compile errors, removes individual failing defs from the files and records each
   *   removal as a `SkipReason.CompileTestFailure`.
   *
   * @param files     Map of (fileName -> content) produced by CodeGenerator.
   * @param classpath The `-classpath` value to pass to the compiler.
   *                  Use `System.getProperty("java.class.path")` in GeneratorMain.
   */
  def validate(files: Map[String, String], classpath: String): CompileTestResult =
    // ── Disable check ──────────────────────────────────────────
    if System.getProperty("kettle.compileTest", "true") == "false" then CompileTestResult(files, Nil, None)
    else
      // ── Write files to temp dir ────────────────────────────────
      val tmpSrcDir = Files.createTempDirectory("kettle-compile-src")
      val tmpOutDir = Files.createTempDirectory("kettle-compile-out")
      try
        // Write all .scala files to the temp source dir
        val sourceFiles = files.toList.filter(_._1.endsWith(".scala")).map { (name, content) =>
          val path = tmpSrcDir.resolve(name)
          Files.createDirectories(path.getParent)
          Files.writeString(path, content)
          path
        }

        if sourceFiles.isEmpty then CompileTestResult(files, Nil, None)
        else
          // ── Compile all files at once ──────────────────────────────
          val errors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
          val reporter = new SimpleReporter:
            def report(d: Diagnostic): Unit =
              if d.level() == Diagnostic.ERROR then errors += d

          // Build the effective classpath: the passed classpath plus any jars discoverable
          // via the current thread's classloader (handles the sbt test environment where
          // scala3-library is loaded by the classloader but not always in java.class.path).
          val effectiveCp = buildEffectiveClasspath(classpath)

          val args = Array(
            "-classpath",
            effectiveCp,
            "-d",
            tmpOutDir.toString,
          ) ++ sourceFiles.map(_.toString)

          val infraFailure =
            try
              new Driver().process(args, reporter, null)
              None
            catch
              case t: Throwable =>
                Some(s"compile-test infrastructure failure: ${t.getMessage}; skipping validation")

          infraFailure match
            case Some(warning) =>
              CompileTestResult(files, Nil, Some(warning))
            case None if errors.isEmpty =>
              CompileTestResult(files, Nil, None)
            case None =>
              // ── Per-file failure analysis ──────────────────────────────
              // Group errors by source file path
              val errorsByFile: Map[String, List[Diagnostic]] = errors.toList
                .groupBy { d =>
                  if d.position().isPresent then d.position().get().source().path()
                  else ""
                }
                .filter(_._1.nonEmpty)

              var cleanedFiles = files
              val allFailures = scala.collection.mutable.ListBuffer.empty[(String, String, SkipReason)]

              for (absPath, fileDiagnostics) <- errorsByFile do
                // Map absolute temp path back to the logical file name
                val relName = files.keys
                  .find(k => absPath.endsWith(k) || absPath.endsWith(k.replace('/', java.io.File.separatorChar)))
                  .orElse {
                    // Fallback: match on basename
                    val base = absPath.split("[/\\\\]").lastOption.getOrElse("")
                    files.keys.find(k => k.endsWith(base))
                  }
                relName match
                  case None => // Cannot map back — skip
                  case Some(fileName) =>
                    val content = files(fileName)
                    val (cleaned, failures) = removeFailingDefs(fileName, content, fileDiagnostics)
                    cleanedFiles = cleanedFiles.updated(fileName, cleaned)
                    allFailures ++= failures

              CompileTestResult(cleanedFiles, allFailures.toList, None)

      finally
        // ── Cleanup temp dirs ──────────────────────────────────────
        deleteDirRecursive(tmpSrcDir)
        deleteDirRecursive(tmpOutDir)

  /**
   * Two-pass compilation: wrapper files compiled first, their class output added to classpath
   * for pass 2 extension file compilation. If a wrapper file fails compilation, substitutes
   * a type alias fallback and records a WrapperCompileFailed skip reason.
   *
   * - If `kettle.compileTest` is `"false"`, returns original merged files unchanged.
   * - If `wrapperFiles` is empty, runs a single pass on `extensionFiles` only.
   * - If `extensionFiles` is empty, runs a single pass on `wrapperFiles` only.
   *
   * @param wrapperFiles   Map of (fileName -> content) for opaque type wrapper files.
   * @param extensionFiles Map of (fileName -> content) produced by CodeGenerator.
   * @param classpath      The `-classpath` value to pass to the compiler.
   * @param inlineClasses  InlineClassInfo list; used to find the fallback content for a failing wrapper.
   */
  def validateWithWrappers(
    wrapperFiles: Map[String, String],
    extensionFiles: Map[String, String],
    classpath: String,
    inlineClasses: List[InlineClassInfo] = Nil,
    conflictingClassNames: Set[String] = Set.empty,
  ): CompileTestResult =
    // ── Disable check ──────────────────────────────────────────
    if System.getProperty("kettle.compileTest", "true") == "false" then
      CompileTestResult(wrapperFiles ++ extensionFiles, Nil, None)
    // ── Short-circuit: no wrapper files ────────────────────────
    else if wrapperFiles.isEmpty then validate(extensionFiles, classpath)
    // ── Short-circuit: no extension files ──────────────────────
    else if extensionFiles.isEmpty then validate(wrapperFiles, classpath)
    else
      val tmpWrappersSrc = Files.createTempDirectory("kettle-compile-wrappers-src")
      val tmpWrappersOut = Files.createTempDirectory("kettle-compile-wrappers-out")
      val tmpExtSrc = Files.createTempDirectory("kettle-compile-ext-src")
      val tmpExtOut = Files.createTempDirectory("kettle-compile-ext-out")
      try
        val effectiveCp = buildEffectiveClasspath(classpath)

        // ── Pass 1: compile wrapper files ──────────────────────
        val wrapperSourceFiles = wrapperFiles.toList.filter(_._1.endsWith(".scala")).map { (name, content) =>
          val path = tmpWrappersSrc.resolve(name)
          Files.createDirectories(path.getParent)
          Files.writeString(path, content)
          path
        }

        val wrapperErrors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
        val wrapperReporter = new SimpleReporter:
          def report(d: Diagnostic): Unit =
            if d.level() == Diagnostic.ERROR then wrapperErrors += d

        val wrapperArgs = Array(
          "-classpath",
          effectiveCp,
          "-d",
          tmpWrappersOut.toString,
        ) ++ wrapperSourceFiles.map(_.toString)

        val wrapperInfraFailure =
          try
            new Driver().process(wrapperArgs, wrapperReporter, null)
            None
          catch
            case t: Throwable =>
              Some(s"compile-test infrastructure failure: ${t.getMessage}; skipping validation")

        wrapperInfraFailure match
          case Some(warning) =>
            // ICE in pass 1 — return merged files with warning
            CompileTestResult(wrapperFiles ++ extensionFiles, Nil, Some(warning))

          case None =>
            // ── Handle wrapper compile errors (fallback substitution) ────
            val wrapperFailures = scala.collection.mutable.ListBuffer.empty[(String, String, SkipReason)]
            var currentWrapperFiles = wrapperFiles

            if wrapperErrors.nonEmpty then
              // Group errors by source file
              val errorsByFile: Map[String, List[Diagnostic]] = wrapperErrors.toList
                .groupBy { d =>
                  if d.position().isPresent then d.position().get().source().path()
                  else ""
                }
                .filter(_._1.nonEmpty)

              for (absPath, fileDiagnostics) <- errorsByFile do
                val relName = wrapperFiles.keys
                  .find(k => absPath.endsWith(k) || absPath.endsWith(k.replace('/', java.io.File.separatorChar)))
                  .orElse {
                    val base = absPath.split("[/\\\\]").lastOption.getOrElse("")
                    wrapperFiles.keys.find(k => k.endsWith(base))
                  }
                relName match
                  case None => // Cannot map back — skip
                  case Some(wrapperFileName) =>
                    // Find the matching InlineClassInfo for this wrapper file
                    val matchingIc = inlineClasses.find(ic => WrapperGenerator.fileNameFor(ic) == wrapperFileName)
                    matchingIc match
                      case None =>
                        // No matching IC — record generic failure, keep original
                        val errorMsg = fileDiagnostics.map(_.message()).mkString("; ")
                        wrapperFailures +=
                          ((wrapperFileName, "<unknown>", SkipReason.WrapperCompileFailed("<unknown>", errorMsg)))
                      case Some(ic) =>
                        val errorMsg = fileDiagnostics.map(_.message()).mkString("; ")
                        wrapperFailures +=
                          ((wrapperFileName, ic.className, SkipReason.WrapperCompileFailed(ic.className, errorMsg)))
                        // Substitute type alias fallback content
                        currentWrapperFiles =
                          currentWrapperFiles.updated(wrapperFileName, WrapperGenerator.renderTypeAliasFallback(ic))

              // Re-write substituted wrapper files and recompile
              val rewrittenFiles = currentWrapperFiles.toList.filter(_._1.endsWith(".scala")).map { (name, content) =>
                val path = tmpWrappersSrc.resolve(name)
                Files.createDirectories(path.getParent)
                Files.writeString(path, content)
                path
              }
              if rewrittenFiles.nonEmpty then
                val dummyReporter = new SimpleReporter:
                  def report(d: Diagnostic): Unit = ()
                val recompileArgs = Array(
                  "-classpath",
                  effectiveCp,
                  "-d",
                  tmpWrappersOut.toString,
                ) ++ rewrittenFiles.map(_.toString)
                try new Driver().process(recompileArgs, dummyReporter, null)
                catch case NonFatal(_) => ()

            // ── Pre-filter: strip extensions referencing failed wrapper types ───
            // Failed wrapper types use type alias fallbacks. In sbt single-pass compilation,
            // certain combinations of type alias fallback + generic type params cause ICE or
            // type mismatch errors that the two-pass harness does not trigger. We proactively
            // remove extension methods that reference known-failed types to avoid these issues.
            //
            // Conflicting Kotlin stdlib classes (UByte, UInt, UByteArray, etc.) also need pre-filtering:
            // their type alias wrappers compile fine in the two-pass harness (pass 1 succeeds), but
            // in sbt single-pass compilation the Kotlin stdlib classfile is on the classpath and causes
            // "Cyclic reference" errors when extension code references these types by name. We add
            // conflicting class names to the pre-filter set to strip such extensions proactively.
            val failedTypeNames: Set[String] =
              wrapperFailures.toList
                .collect:
                  case (_, className, _: SkipReason.WrapperCompileFailed) if className != "<unknown>" =>
                    className.replace('/', '.') // e.g. "arrow.core.NonEmptyList"
                .toSet ++
                // Kotlin root-package conflicting classes (e.g. kotlin.UByte, kotlin.UInt, kotlin.UByteArray)
                // cause "Cyclic reference" in sbt single-pass when referenced in extension type annotations,
                // because the Scala compiler tries to load both the type alias and the Kotlin classfile.
                // Classes in sub-packages (e.g. kotlin.time.Duration) do NOT have this issue.
                conflictingClassNames
                  .filter(cn =>
                    cn.startsWith("kotlin/") && !cn.startsWith("kotlin/time/") && !cn.startsWith("kotlin/ranges/") &&
                      cn.count(_ == '/') == 1,
                  )
                  .map(_.replace('/', '.')) // e.g. "kotlin.UByteArray"

            val preFilteredExtFiles =
              if failedTypeNames.isEmpty then extensionFiles
              else
                extensionFiles.map: (fileName, content) =>
                  val (filtered, _) = stripExtensionsReferencingTypes(fileName, content, failedTypeNames)
                  (fileName, filtered)

            // ── Pass 2: compile extension files with wrappers on classpath ──
            val extSourceFiles = preFilteredExtFiles.toList.filter(_._1.endsWith(".scala")).map { (name, content) =>
              val path = tmpExtSrc.resolve(name)
              Files.createDirectories(path.getParent)
              Files.writeString(path, content)
              path
            }

            val extErrors = scala.collection.mutable.ListBuffer.empty[Diagnostic]
            val extReporter = new SimpleReporter:
              def report(d: Diagnostic): Unit =
                if d.level() == Diagnostic.ERROR then extErrors += d

            val extCp = effectiveCp + java.io.File.pathSeparator + tmpWrappersOut.toString
            val extArgs = Array(
              "-classpath",
              extCp,
              "-d",
              tmpExtOut.toString,
            ) ++ extSourceFiles.map(_.toString)

            val extInfraFailure =
              try
                new Driver().process(extArgs, extReporter, null)
                None
              catch
                case t: Throwable =>
                  Some(s"compile-test infrastructure failure (pass 2): ${t.getMessage}; skipping validation")

            extInfraFailure match
              case Some(warning) =>
                // ICE in pass 2 — return current wrapper files + pre-filtered extension files with warning
                CompileTestResult(
                  currentWrapperFiles ++ preFilteredExtFiles,
                  wrapperFailures.toList,
                  Some(warning),
                )

              case None if extErrors.isEmpty =>
                // Both passes succeeded
                CompileTestResult(currentWrapperFiles ++ preFilteredExtFiles, wrapperFailures.toList, None)

              case None =>
                // ── Per-file failure analysis for extension files ────────────
                val errorsByFile: Map[String, List[Diagnostic]] = extErrors.toList
                  .groupBy { d =>
                    if d.position().isPresent then d.position().get().source().path()
                    else ""
                  }
                  .filter(_._1.nonEmpty)

                var cleanedExtFiles = preFilteredExtFiles
                val extFailures = scala.collection.mutable.ListBuffer.empty[(String, String, SkipReason)]

                for (absPath, fileDiagnostics) <- errorsByFile do
                  val relName = preFilteredExtFiles.keys
                    .find(k => absPath.endsWith(k) || absPath.endsWith(k.replace('/', java.io.File.separatorChar)))
                    .orElse {
                      val base = absPath.split("[/\\\\]").lastOption.getOrElse("")
                      preFilteredExtFiles.keys.find(k => k.endsWith(base))
                    }
                  relName match
                    case None => // Cannot map back — skip
                    case Some(fileName) =>
                      val content = preFilteredExtFiles(fileName)
                      val (cleaned, failures) = removeFailingDefs(fileName, content, fileDiagnostics)
                      cleanedExtFiles = cleanedExtFiles.updated(fileName, cleaned)
                      extFailures ++= failures

                CompileTestResult(
                  currentWrapperFiles ++ cleanedExtFiles,
                  wrapperFailures.toList ++ extFailures.toList,
                  None,
                )
      finally
        deleteDirRecursive(tmpWrappersSrc)
        deleteDirRecursive(tmpWrappersOut)
        deleteDirRecursive(tmpExtSrc)
        deleteDirRecursive(tmpExtOut)

  // ── Helpers ────────────────────────────────────────────────────────────────

  /**
   * Strip extension blocks and individual defs from generated Scala source that reference
   * any of the given fully-qualified type names (dot-separated). This is used before pass 2
   * compilation to remove extensions that rely on wrapper types that failed compilation,
   * avoiding ICE and type mismatch errors in sbt single-pass compilation.
   *
   * For each extension block in the object, if ANY def inside it references a failed type,
   * only that def is removed. If the entire receiver type matches a failed type, the whole
   * extension block is removed. After removal, empty extension blocks are cleaned up.
   *
   * @param failedTypeNames Set of dot-separated type names, e.g. "arrow.core.NonEmptyList"
   * @return (filteredContent, list of removed def names)
   */
  private[kotlininterop] def stripExtensionsReferencingTypes(
    fileName: String,
    content: String,
    failedTypeNames: Set[String],
  ): (String, List[String]) =
    if failedTypeNames.isEmpty then return (content, Nil)

    content.parse[Source] match
      case Parsed.Error(_, _, _) =>
        (content, Nil)
      case Parsed.Success(tree) =>
        // Find all Defn.Def nodes whose source text contains any of the failed type names
        val allDefs = collectDefs(tree)
        val failingDefs = allDefs.filter { d =>
          val defSource = content.slice(d.pos.start, d.pos.end)
          failedTypeNames.exists(typeName => defSource.contains(typeName))
        }

        if failingDefs.isEmpty then (content, Nil)
        else
          val rangesToRemove = failingDefs.map(d => (d.pos.start, d.pos.end))
          val sb = new java.lang.StringBuilder
          var cursor = 0
          val sorted = rangesToRemove.sortBy(_._1)
          for (start, end) <- sorted do
            if start > cursor then sb.append(content, cursor, start)
            cursor = end
          if cursor < content.length then sb.append(content, cursor, content.length)
          val cleaned = removeEmptyExtensionBlocks(sb.toString)
          val removedNames = failingDefs.map(_.name.value)
          (cleaned, removedNames)

  /**
   * Remove defs that triggered compile errors from the source content.
   * Uses scalameta to parse the file, find Defn.Def nodes whose range
   * overlaps with an error line, and reconstruct the source without them.
   *
   * @return (cleanedContent, list of (fileName, defName, SkipReason))
   */
  private def removeFailingDefs(
    fileName: String,
    content: String,
    diagnostics: List[Diagnostic],
  ): (String, List[(String, String, SkipReason)]) =

    val errorLines: Set[Int] = diagnostics
      .flatMap: d =>
        Option.when(d.position().isPresent)(d.position().get().startLine())
      .toSet

    // Parse with scalameta
    content.parse[Source] match
      case Parsed.Error(_, _, _) =>
        // Cannot parse — return original content, log generic failure
        val failures = diagnostics.map { d =>
          (fileName, "<unparseable>", SkipReason.CompileTestFailure(d.message()))
        }
        (content, failures)

      case Parsed.Success(tree) =>
        // Collect all top-level and nested Defn.Def nodes with their positions
        val allDefs: List[Defn.Def] = collectDefs(tree)

        // Find defs whose range covers an error line (0-based)
        val failingDefs = allDefs.filter { d =>
          val startLine = d.pos.startLine // 0-based in scalameta
          val endLine = d.pos.endLine
          errorLines.exists(el => el >= startLine && el <= endLine)
        }

        if failingDefs.isEmpty then
          // Errors exist but we cannot attribute them to specific defs
          val failures = diagnostics.map { d =>
            (fileName, "<unknown>", SkipReason.CompileTestFailure(d.message()))
          }
          (content, failures)
        else
          // Build a set of character ranges to delete
          val rangesToRemove = failingDefs.map(d => (d.pos.start, d.pos.end))

          // Reconstruct content by removing the failing defs
          val sb = new java.lang.StringBuilder
          var cursor = 0
          val sorted = rangesToRemove.sortBy(_._1)
          for (start, end) <- sorted do
            if start > cursor then sb.append(content, cursor, start)
            cursor = end
          if cursor < content.length then sb.append(content, cursor, content.length)

          val failures = failingDefs
            .zip(diagnostics)
            .map: (defn, diag) =>
              (fileName, defn.name.value, SkipReason.CompileTestFailure(diag.message()))
          // Also record any extra diagnostics not paired with a def
          val extraFailures =
            if diagnostics.size > failingDefs.size then
              diagnostics
                .drop(failingDefs.size)
                .map: d =>
                  (fileName, "<unknown>", SkipReason.CompileTestFailure(d.message()))
            else Nil

          // Clean up: remove empty extension blocks left behind after def removal.
          // An empty extension block looks like:   extension (...) {\n  \n}  or  extension (...) {}
          val cleaned = removeEmptyExtensionBlocks(sb.toString)

          (cleaned, failures ++ extraFailures)

  /**
   * Build an effective classpath by merging the passed classpath with any additional jars
   * accessible via the current classloader chain. This handles the sbt test environment
   * where scala3-library is loaded through the classloader hierarchy rather than via
   * `java.class.path`. In the production forked process, both are the same.
   */
  /**
   * Jar name patterns that must NOT be included in the classpath passed to the Scala 3 Driver.
   * These jars contain Scala 2.12 or sbt-internal classes that conflict with Scala 3 classfile
   * reading, causing "No RuntimeVisibleAnnotations in classfile with ScalaSignature" errors.
   */
  private val classpathExcludePatterns: Set[String] = Set(
    "sbt-launch.jar", // Scala 2.12 sbt launcher — conflicts with scala3-library
    "compiler-interface", // sbt zinc interface — Scala 2.12, not needed by Dotty Driver
    "util-interface", // sbt util interface — not needed by Dotty Driver
    "test-interface", // sbt test interface — not needed by Dotty Driver
  )

  private def buildEffectiveClasspath(explicitCp: String): String =
    val fromProperty = explicitCp.split(java.io.File.pathSeparatorChar).toSet.filter(_.nonEmpty)
    val fromLoader = collectClassloaderUrls(Thread.currentThread().getContextClassLoader)
    val all = (fromProperty ++ fromLoader).filter: entry =>
      !classpathExcludePatterns.exists(pat => entry.contains(pat))
    all.mkString(java.io.File.pathSeparator)

  private def collectClassloaderUrls(cl: ClassLoader | Null): Set[String] =
    if cl == null then Set.empty
    else
      val own: Set[String] = cl match
        case ucl: java.net.URLClassLoader =>
          ucl.getURLs.map(_.getFile).filter(_.nonEmpty).toSet
        case _ =>
          // Java 9+ module classloaders: try reflection for getURLs
          try
            val m = cl.getClass.getMethod("getURLs")
            m.invoke(cl).asInstanceOf[Array[java.net.URL]].map(_.getFile).filter(_.nonEmpty).toSet
          catch case NonFatal(_) => Set.empty
      own ++ collectClassloaderUrls(cl.getParent)

  /**
   * Remove extension blocks that became empty after def removal.
   * Matches patterns like `  extension ... {\n  \n  }` or `  extension ... {}`
   * with optional whitespace-only body. Uses a regex that handles both generic
   * and non-generic extension headers.
   */
  private def removeEmptyExtensionBlocks(content: String): String =
    // Match:  extension <optional type params> (self: ...) {<whitespace-only body>}
    // The block starts at the beginning of a line (optional spaces), spans to the closing }
    val emptyBlock = """(?m)^\s*extension\s+(?:\[[^\]]*\]\s*)?\([^)]*\)\s*\{\s*\}\s*$""".r
    // Also match multi-line empty blocks:  extension ... {\n   \n  }
    // We use a two-pass approach: first collapse whitespace-only block bodies
    val lines = content.split("\n", -1)
    val result = scala.collection.mutable.ListBuffer.empty[String]
    var i = 0
    while i < lines.length do
      val line = lines(i)
      // Detect extension block opening line
      if line.trim.startsWith("extension ") && line.trim.endsWith("{") then
        // Peek ahead: collect lines until the matching closing brace
        // Simple heuristic: find the next line that is just "  }" or "}"
        var j = i + 1
        var allWhitespace = true
        while j < lines.length && !(lines(j).trim == "}") do
          if lines(j).trim.nonEmpty then allWhitespace = false
          j += 1
        if allWhitespace && j < lines.length && lines(j).trim == "}" then
          // Skip the entire empty block (lines i through j inclusive)
          i = j + 1
        else
          result += line
          i += 1
      else
        result += line
        i += 1
    result.mkString("\n")

  /**
   * Recursively collect Defn.Def nodes from a scalameta tree.
   * Does NOT recurse into anonymous class bodies (Term.NewAnonymous),
   * because those contain inner `def invoke` methods that are implementation details of
   * lambda adapters and should never be independently removed by the harness.
   * Removing an inner `def invoke` would leave the outer def body syntactically broken.
   */
  private def collectDefs(tree: Tree): List[Defn.Def] =
    val buf = scala.collection.mutable.ListBuffer.empty[Defn.Def]
    def recurse(t: Tree): Unit =
      t match
        case _: Term.NewAnonymous =>
          // Stop recursion at anonymous class boundaries
          ()
        case d: Defn.Def =>
          buf += d
          d.children.foreach(recurse)
        case _ =>
          t.children.foreach(recurse)
    recurse(tree)
    buf.toList

  private def deleteDirRecursive(dir: Path): Unit =
    try
      Files
        .walk(dir)
        .sorted(java.util.Comparator.reverseOrder())
        .iterator()
        .asScala
        .foreach(p => Files.deleteIfExists(p))
    catch
      case NonFatal(_) => // best-effort cleanup
