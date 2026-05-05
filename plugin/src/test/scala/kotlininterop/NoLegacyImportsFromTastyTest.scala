package kotlininterop

import java.nio.file.{Files, Path, Paths}
import scala.jdk.CollectionConverters.*

/**
 * Phase 39 (LEGACY-03) lint: fails the build if any file under
 * `plugin/src/main/scala/kotlininterop/tasty/` imports from `kotlininterop.legacy.*`
 * directly. Both emission paths must consume the shared layer (Model / MetadataReader /
 * TypeMapper / BytecodeVerifier / InlineDecompiler / SkipReason / ScalaBuiltins) instead.
 *
 * Substring scan (not parsed imports) — strict by design per 39-CONTEXT.md. Comments and string
 * literals are also forbidden — no false-negatives via stringification tricks.
 */
class NoLegacyImportsFromTastyTest extends munit.FunSuite:

  private val ForbiddenSubstring = "import kotlininterop.legacy"
  private val TastyDir = Paths.get("plugin/src/main/scala/kotlininterop/tasty")

  /**
   * Pure function under test: returns the list of files in `dir` whose contents contain the
   * forbidden substring. Returns Nil if `dir` does not exist or has no .scala files.
   */
  private def findOffenders(dir: Path): List[Path] =
    if !Files.exists(dir) then Nil
    else
      Files
        .walk(dir)
        .iterator
        .asScala
        .filter(p => Files.isRegularFile(p) && p.toString.endsWith(".scala"))
        .filter: p =>
          val content = Files.readString(p)
          content.contains(ForbiddenSubstring)
        .toList

  test("PRODUCTION: no file under kotlininterop/tasty/ imports kotlininterop.legacy"):
    val offenders = findOffenders(TastyDir)
    assert(
      offenders.isEmpty,
      s"NoLegacyImportsFromTastyTest: forbidden imports detected in ${offenders.mkString(", ")}. " +
        s"Files under kotlininterop.tasty.* must consume shared kotlininterop.* directly, not legacy.",
    )

  test("NEGATIVE: synthetic file with `import kotlininterop.legacy.*` is flagged"):
    val tmp = Files.createTempDirectory("lint-neg")
    val offender = tmp.resolve("Bad.scala")
    Files.writeString(offender, "package kotlininterop.tasty\nimport kotlininterop.legacy.*\nobject Bad")
    try
      val offenders = findOffenders(tmp)
      assertEquals(offenders.map(_.getFileName.toString), List("Bad.scala"))
    finally
      Files.deleteIfExists(offender)
      Files.deleteIfExists(tmp)

  test("EDGE: empty directory yields no offenders (does not fail)"):
    val tmp = Files.createTempDirectory("lint-empty")
    try assertEquals(findOffenders(tmp), Nil)
    finally Files.deleteIfExists(tmp)

  test("EDGE: comment containing the forbidden substring is also flagged (substring scan is strict)"):
    val tmp = Files.createTempDirectory("lint-comment")
    val offender = tmp.resolve("CommentOnly.scala")
    Files.writeString(
      offender,
      "package kotlininterop.tasty\n// import kotlininterop.legacy.* (intentional reference inside comment)\nobject CommentOnly",
    )
    try
      val offenders = findOffenders(tmp)
      assertEquals(offenders.map(_.getFileName.toString), List("CommentOnly.scala"))
    finally
      Files.deleteIfExists(offender)
      Files.deleteIfExists(tmp)
