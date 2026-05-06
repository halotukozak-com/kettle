package kotlininterop.legacy

import kotlininterop.SkipReason

import java.io.File
import java.nio.file.Files

/**
 * Phase 41-01 (DUAL-02 foundation) RED→GREEN test for `SourceWriter.writeAll`.
 *
 * The Step 5 file-write block previously inlined in `GeneratorMain`
 * (`outputDir.mkdirs()` + per-file write loop + compile-failures.txt write/delete) is extracted
 * here so Plan 41-02 can branch on `EmitMode` cleanly.
 *
 * Smoke + edge cases:
 *   - empty failures → no compile-failures.txt
 *   - non-empty failures → compile-failures.txt written with fileName/defName/detail
 *   - stale compile-failures.txt deleted when failures clear
 *   - empty validatedFiles → nothing written
 */
class SourceWriterTest extends munit.FunSuite:

  private def withTempDir[A](body: File => A): A =
    val dir = Files.createTempDirectory("source-writer-test").toFile
    try body(dir)
    finally
      Option(dir.listFiles()).foreach(_.foreach(_.delete()))
      dir.delete()

  test("writeAll writes .scala files; no compile-failures.txt when failures empty"):
    withTempDir: dir =>
      SourceWriter.writeAll(dir, Map("Foo.scala" -> "package x\nobject Foo"), Nil)
      assert(File(dir, "Foo.scala").exists())
      assert(!File(dir, "compile-failures.txt").exists())

  test("writeAll writes compile-failures.txt when failures present"):
    withTempDir: dir =>
      val failures = List(("A.scala", "f", SkipReason.CompileTestFailure("boom")))
      SourceWriter.writeAll(dir, Map("A.scala" -> "package x\nobject A"), failures)
      val report = scala.io.Source.fromFile(File(dir, "compile-failures.txt")).mkString
      assert(report.contains("A.scala"), s"missing fileName: $report")
      assert(report.contains("f"), s"missing defName: $report")
      assert(report.contains("boom"), s"missing detail: $report")

  test("writeAll deletes stale compile-failures.txt when failures empty"):
    withTempDir: dir =>
      val stale = File(dir, "compile-failures.txt")
      dir.mkdirs()
      stale.createNewFile()
      assert(stale.exists())
      SourceWriter.writeAll(dir, Map("A.scala" -> "package x\nobject A"), Nil)
      assert(!stale.exists(), "stale compile-failures.txt should have been deleted")

  test("writeAll with empty validatedFiles writes nothing"):
    withTempDir: dir =>
      SourceWriter.writeAll(dir, Map.empty, Nil)
      val children = Option(dir.listFiles()).map(_.toList).getOrElse(Nil)
      assertEquals(children, Nil)
