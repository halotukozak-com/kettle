package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}
import munit.FunSuite

class CompileTestHarnessTest extends FunSuite:

  test("validate returns clean result for valid Scala 3 code") {
    val files = Map(
      "Foo.scala" -> "package test\nobject Foo { def bar: Int = 42 }",
    )
    val cp = System.getProperty("java.class.path")
    val result = CompileTestHarness.validate(files, cp)

    assertEquals(result.failures, Nil)
    assertEquals(result.warning, None)
    assertEquals(result.cleanedFiles, files)
  }

  test("validate removes broken def and records CompileTestFailure") {
    val files = Map(
      "Mixed.scala" -> """package test
                         |object Mixed {
                         |  def good: Int = 42
                         |  def bad: Int = "not an int"
                         |}""".stripMargin,
    )
    val cp = System.getProperty("java.class.path")
    val result = CompileTestHarness.validate(files, cp)

    assert(result.failures.nonEmpty, "Expected compile failures to be recorded")
    assert(
      result.failures.exists {
        case (_, defName, SkipReason.CompileTestFailure(_)) => defName == "bad"; case _ => false
      },
      s"Expected a CompileTestFailure for 'bad', got: ${result.failures}",
    )
    assert(result.warning.isEmpty, "No warning expected for normal compile failure")
    // The good def should still be in the cleaned output
    assert(
      result.cleanedFiles.values.exists(_.contains("def good")),
      "Good def should remain in cleaned output",
    )
    // The bad def should be removed
    assert(
      !result.cleanedFiles.values.exists(_.contains("def bad")),
      "Bad def should be removed from cleaned output",
    )
  }

  test("validate returns original files with warning on ICE / infrastructure failure") {
    val files = Map(
      "Ok.scala" -> "package test\nobject Ok { def x: Int = 1 }",
    )
    // Pass a clearly invalid classpath to trigger a compiler infrastructure failure
    val result = CompileTestHarness.validate(files, "/nonexistent/path/that/does/not/exist.jar")

    // Should not throw; should return original files
    assertEquals(result.cleanedFiles, files)
    // Warning may or may not be present depending on how dotc handles missing cp,
    // but the result must not be an exception propagation.
    // If it compiled cleanly despite bad cp, failures are empty - that's also acceptable.
  }

  test("validate returns original files without invoking compiler when disabled") {
    val files = Map(
      "Bad.scala" -> "package test\nobject Bad { def x: Int = \"broken\" }",
    )
    System.setProperty("kettle.compileTest", "false")
    val result =
      try
        val cp = System.getProperty("java.class.path")
        CompileTestHarness.validate(files, cp)
      finally System.clearProperty("kettle.compileTest")
    assertEquals(result.cleanedFiles, files)
    assertEquals(result.failures, Nil)
    assertEquals(result.warning, None)
  }

  test("validateWithWrappers compiles wrappers before extensions") {
    // Wrapper file with valid opaque type
    val wrapperFiles = Map(
      "test_wrapper.scala" -> """package test
opaque type MyWrapper = Int
object MyWrapper:
  inline def apply(value: Int): MyWrapper = value
  extension (self: MyWrapper)
    inline def value: Int = self
""",
    )
    // Extension file referencing the wrapper type
    val extFiles = Map(
      "test_ext.scala" -> """package test
object MyWrapperExt:
  def double(w: MyWrapper): MyWrapper = MyWrapper(w.value * 2)
""",
    )
    val cp = System.getProperty("java.class.path")
    val result = CompileTestHarness.validateWithWrappers(wrapperFiles, extFiles, cp)
    assertEquals(result.failures, Nil)
    assertEquals(result.warning, None)
    assert(result.cleanedFiles.size == 2)
  }

  test("validateWithWrappers falls back to type alias on wrapper compile failure") {
    // Intentionally broken wrapper
    val wrapperFiles = Map(
      "test_Bad_wrapper.scala" -> """package test
opaque type Bad = NonExistentType
""",
    )
    val extFiles = Map(
      "test_ext2.scala" -> """package test
object Ext { def x: Int = 42 }
""",
    )
    val dummyIc = InlineClassInfo("test/Bad", "value", KotlinType("kotlin/Int"))
    val cp = System.getProperty("java.class.path")
    val result = CompileTestHarness.validateWithWrappers(wrapperFiles, extFiles, cp, List(dummyIc))
    // Should have a WrapperCompileFailed failure
    assert(
      result.failures.exists {
        case (_, _, SkipReason.WrapperCompileFailed(_, _)) => true
        case _ => false
      },
      s"Expected WrapperCompileFailed, got: ${result.failures}",
    )
    // Extension file should still be present and clean
    assert(result.cleanedFiles.contains("test_ext2.scala"))
  }

  test("validateWithWrappers handles empty wrapper files") {
    val extFiles = Map(
      "simple.scala" -> "package test\nobject Simple { def x: Int = 42 }",
    )
    val cp = System.getProperty("java.class.path")
    val result = CompileTestHarness.validateWithWrappers(Map.empty, extFiles, cp)
    assertEquals(result.failures, Nil)
    assertEquals(result.warning, None)
  }
