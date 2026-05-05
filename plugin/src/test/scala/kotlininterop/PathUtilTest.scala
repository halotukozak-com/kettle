package kotlininterop

import munit.FunSuite

import java.nio.file.{Files, Path, Paths}

class PathUtilTest extends FunSuite:

  test("deletes shallow file"):
    val tmp = Files.createTempDirectory("pathutil-shallow-")
    val f = Files.writeString(tmp.resolve("x.txt"), "x")
    PathUtil.deleteDirRecursive(tmp)
    assert(!Files.exists(tmp), s"$tmp should be gone")
    assert(!Files.exists(f), s"$f should be gone")

  test("deletes nested directory tree"):
    val tmp = Files.createTempDirectory("pathutil-nested-")
    val a = Files.createDirectories(tmp.resolve("a"))
    val b = Files.createDirectories(a.resolve("b"))
    Files.writeString(b.resolve("c.txt"), "c")
    PathUtil.deleteDirRecursive(tmp)
    assert(!Files.exists(tmp), s"$tmp tree should be gone")

  test("non-existent path is no-op (does not throw)"):
    val ghost = Paths.get("/nonexistent-path-pathutil-12345")
    PathUtil.deleteDirRecursive(ghost) // assertion: does not throw

  test("idempotent — second call is no-op"):
    val tmp = Files.createTempDirectory("pathutil-idem-")
    Files.writeString(tmp.resolve("x.txt"), "x")
    PathUtil.deleteDirRecursive(tmp)
    PathUtil.deleteDirRecursive(tmp) // second call must not throw
    assert(!Files.exists(tmp))

  test("happy-path nested removal with file at depth-3"):
    val tmp = Files.createTempDirectory("pathutil-deep-")
    val deep = Files.createDirectories(tmp.resolve("a/b/c"))
    Files.writeString(deep.resolve("leaf.txt"), "leaf")
    PathUtil.deleteDirRecursive(tmp)
    assert(!Files.exists(tmp))
